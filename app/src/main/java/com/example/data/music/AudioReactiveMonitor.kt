package com.example.data.music

import androidx.annotation.OptIn
import androidx.compose.runtime.Immutable
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

@Immutable
data class AudioReactiveSample(
    val level: Float = 0f,
    val bass: Float = 0f,
    val beatPulse: Float = 0f
)

private data class QueuedVuFrame(
    val targetPlayMs: Long,
    val level: Float,
    val bass: Float,
    val beatPulse: Float
)

/**
 * Real-time speaker-synchronized VU volume indicator & transient beat monitor tapped into ExoPlayer
 * via TeeAudioProcessor. Compensates for AudioTrack playout buffer latency (~160 ms) and handles
 * both PCM_16BIT and PCM_FLOAT formats with adaptive AGC scaling so visual flashes track audible
 * music loudness rather than early decoder bursts.
 */
object AudioReactiveMonitor {

    // Typical ExoPlayer AudioTrack sink buffer latency between TeeAudioProcessor and speaker output.
    private const val SPEAKER_LATENCY_MS = 160L
    private const val QUEUE_CAPACITY = 64

    private val queueLock = Any()
    private val frameQueue = ArrayDeque<QueuedVuFrame>(QUEUE_CAPACITY)

    @Volatile
    private var formatEncoding: Int = C.ENCODING_PCM_16BIT

    @Volatile
    private var formatSampleRateHz: Int = 44100

    @Volatile
    private var formatChannelCount: Int = 2

    private var lpSample: Float = 0f
    private var agcPeakLevel: Float = 0.22f
    private var agcPeakBass: Float = 0.18f
    private var avgBassEnergy: Float = 0.06f
    private var lastBeatTimeMs: Long = 0L

    // UI-side VU ballistics (fast attack, crisp release synced to real frame dt)
    private var vuLevel: Float = 0f
    private var vuBass: Float = 0f
    private var vuBeat: Float = 0f
    private var lastSampleCallMs: Long = 0L

    @OptIn(UnstableApi::class)
    fun createTeeAudioProcessor(): TeeAudioProcessor {
        return TeeAudioProcessor(object : TeeAudioProcessor.AudioBufferSink {
            override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) {
                formatSampleRateHz = if (sampleRateHz > 0) sampleRateHz else 44100
                formatChannelCount = if (channelCount > 0) channelCount else 2
                formatEncoding = encoding
                lpSample = 0f
                agcPeakLevel = 0.22f
                agcPeakBass = 0.18f
                synchronized(queueLock) {
                    frameQueue.clear()
                }
            }

            override fun handleBuffer(buffer: ByteBuffer) {
                val remaining = buffer.remaining()
                if (remaining <= 0) return

                val dup = buffer.slice().order(ByteOrder.LITTLE_ENDIAN)
                val encoding = formatEncoding
                val channels = formatChannelCount.coerceAtLeast(1)

                var sumSq = 0.0
                var bassSumSq = 0.0
                var sampleCount = 0
                var lp = lpSample

                when (encoding) {
                    C.ENCODING_PCM_FLOAT -> {
                        val bytesPerFrame = 4 * channels
                        val totalFrames = remaining / bytesPerFrame
                        val stepFrames = if (totalFrames > 512) 2 else 1
                        var frame = 0
                        while (frame < totalFrames && dup.remaining() >= bytesPerFrame) {
                            var mono = 0f
                            for (c in 0 until channels) {
                                mono += dup.float
                            }
                            mono /= channels.toFloat()
                            lp = lp * 0.88f + mono * 0.12f
                            sumSq += (mono * mono).toDouble()
                            bassSumSq += (lp * lp).toDouble()
                            sampleCount++
                            if (stepFrames > 1) {
                                val skipBytes = (stepFrames - 1) * bytesPerFrame
                                if (dup.remaining() >= skipBytes) {
                                    dup.position(dup.position() + skipBytes)
                                } else break
                            }
                            frame += stepFrames
                        }
                    }
                    else -> {
                        // Standard PCM 16-bit
                        val bytesPerFrame = 2 * channels
                        val totalFrames = remaining / bytesPerFrame
                        val stepFrames = if (totalFrames > 512) 2 else 1
                        var frame = 0
                        while (frame < totalFrames && dup.remaining() >= bytesPerFrame) {
                            var mono = 0f
                            for (c in 0 until channels) {
                                mono += dup.short.toFloat() / 32768f
                            }
                            mono /= channels.toFloat()
                            lp = lp * 0.88f + mono * 0.12f
                            sumSq += (mono * mono).toDouble()
                            bassSumSq += (lp * lp).toDouble()
                            sampleCount++
                            if (stepFrames > 1) {
                                val skipBytes = (stepFrames - 1) * bytesPerFrame
                                if (dup.remaining() >= skipBytes) {
                                    dup.position(dup.position() + skipBytes)
                                } else break
                            }
                            frame += stepFrames
                        }
                    }
                }

                lpSample = lp
                if (sampleCount == 0) return

                val rms = sqrt(sumSq / sampleCount).toFloat().coerceIn(0f, 1f)
                val bassRms = sqrt(bassSumSq / sampleCount).toFloat().coerceIn(0f, 1f)

                // Adaptive peak follower ensures both quiet ambient tracks and loud mastered tracks
                // use the full dynamic VU scale cleanly without clipping or staying flat.
                agcPeakLevel = max(rms, agcPeakLevel * 0.992f).coerceIn(0.08f, 0.95f)
                agcPeakBass = max(bassRms, agcPeakBass * 0.991f).coerceIn(0.06f, 0.90f)

                val normLevel = (rms / agcPeakLevel).coerceIn(0f, 1f).pow(1.18f)
                val normBass = (bassRms / agcPeakBass).coerceIn(0f, 1f).pow(1.15f)

                val prevAvgBass = avgBassEnergy
                avgBassEnergy = (prevAvgBass * 0.88f + normBass * 0.12f).coerceAtLeast(0.04f)

                val now = System.currentTimeMillis()
                val bassDelta = normBass - prevAvgBass
                val onset = if (normBass > 0.22f && bassDelta > 0.08f && (now - lastBeatTimeMs) >= 120L) {
                    lastBeatTimeMs = now
                    (0.45f + bassDelta * 2.8f).coerceIn(0.45f, 1f)
                } else {
                    0f
                }

                // Stamp frame so UI consumes it when it actually reaches the speaker
                val frameTargetMs = now + SPEAKER_LATENCY_MS
                synchronized(queueLock) {
                    if (frameQueue.size >= QUEUE_CAPACITY) {
                        frameQueue.removeFirst()
                    }
                    frameQueue.addLast(
                        QueuedVuFrame(
                            targetPlayMs = frameTargetMs,
                            level = normLevel,
                            bass = normBass,
                            beatPulse = onset
                        )
                    )
                }
            }
        })
    }

    fun reset() {
        vuLevel = 0f
        vuBass = 0f
        vuBeat = 0f
        lastSampleCallMs = 0L
        synchronized(queueLock) {
            frameQueue.clear()
        }
    }

    fun sample(isPlaying: Boolean, playerVolume: Float): AudioReactiveSample {
        if (!isPlaying) {
            vuLevel = 0f
            vuBass = 0f
            vuBeat = 0f
            lastSampleCallMs = 0L
            return AudioReactiveSample()
        }

        val now = System.currentTimeMillis()
        val dtSec = if (lastSampleCallMs > 0L) {
            ((now - lastSampleCallMs) / 1000f).coerceIn(0.004f, 0.08f)
        } else 0.016f
        lastSampleCallMs = now

        var targetLevel = 0f
        var targetBass = 0f
        var triggerBeat = 0f
        var hadFrame = false

        synchronized(queueLock) {
            // Drop overly stale frames (> 450ms old) so queue stays tight
            while (frameQueue.isNotEmpty() && frameQueue.first().targetPlayMs < now - 450L) {
                frameQueue.removeFirst()
            }

            // Consume frames whose speaker playout timestamp has arrived
            var latestDue: QueuedVuFrame? = null
            while (frameQueue.isNotEmpty() && frameQueue.first().targetPlayMs <= now) {
                val f = frameQueue.removeFirst()
                latestDue = f
                triggerBeat = max(triggerBeat, f.beatPulse)
                hadFrame = true
            }

            if (latestDue != null) {
                targetLevel = latestDue.level
                targetBass = latestDue.bass
            } else if (frameQueue.isNotEmpty()) {
                // Early startup (~first 160ms): peek closest upcoming frame lightly blended so VU wakes smoothly
                val next = frameQueue.first()
                if (abs(next.targetPlayMs - now) <= SPEAKER_LATENCY_MS + 40L) {
                    targetLevel = next.level * 0.85f
                    targetBass = next.bass * 0.85f
                    hadFrame = true
                }
            }
        }

        // Real-time VU meter ballistics: snappy rise (60ms) + smooth release (170ms)
        val attackAlpha = (1f - kotlin.math.exp(-dtSec / 0.045f)).coerceIn(0.15f, 0.92f)
        val releaseAlpha = (1f - kotlin.math.exp(-dtSec / 0.145f)).coerceIn(0.05f, 0.70f)

        if (hadFrame) {
            val lAlpha = if (targetLevel > vuLevel) attackAlpha else releaseAlpha
            val bAlpha = if (targetBass > vuBass) attackAlpha else releaseAlpha
            vuLevel += (targetLevel - vuLevel) * lAlpha
            vuBass += (targetBass - vuBass) * bAlpha
        } else {
            vuLevel *= (1f - releaseAlpha)
            vuBass *= (1f - releaseAlpha)
        }

        // Beat flash decays strictly by elapsed frame dt (not irregular decoder buffer callbacks)
        val beatDecay = kotlin.math.exp(-dtSec / 0.16f)
        vuBeat = max(triggerBeat, vuBeat * beatDecay).coerceIn(0f, 1f)

        val volScale = (0.20f + 0.80f * playerVolume.coerceIn(0f, 1f))
        return AudioReactiveSample(
            level = (vuLevel * volScale).coerceIn(0f, 1f),
            bass = (vuBass * volScale).coerceIn(0f, 1f),
            beatPulse = (vuBeat * volScale).coerceIn(0f, 1f)
        )
    }
}
