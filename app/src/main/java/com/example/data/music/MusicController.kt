package com.example.data.music

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.core.model.RepeatMode
import com.example.data.local.AudioTrackEntity
import com.example.widgets.WidgetUpdater
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Immutable
data class MusicPlayerState(
    val isConnected: Boolean = false,
    val isPlaying: Boolean = false,
    val currentUri: String? = null,
    val title: String = "Нет активного трека",
    val artist: String = "Выберите композицию",
    val artPath: String? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val volume: Float = 1.0f,
    val queueCount: Int = 0
)

class MusicController(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null

    private val trackLookup = mutableMapOf<String, AudioTrackEntity>()

    private var pendingTracks: List<AudioTrackEntity>? = null
    private var pendingStartIndex: Int = 0

    private val _state = MutableStateFlow(MusicPlayerState())
    val state: StateFlow<MusicPlayerState> = _state.asStateFlow()

    init {
        connectIfNeeded()
        startProgressTicker()
    }

    fun updateKnownTracks(tracks: List<AudioTrackEntity>) {
        tracks.forEach { trackLookup[it.uri] = it }
        mediaController?.let { syncStateFromPlayer(it) }
    }

    private fun connectIfNeeded() {
        if (controllerFuture != null) return
        val token = SessionToken(context, ComponentName(context, MusicPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching {
                    val controller = future.get()
                    mediaController = controller
                    controller.addListener(playerListener)
                    val queued = pendingTracks
                    if (!queued.isNullOrEmpty()) {
                        pendingTracks = null
                        applyMediaItemsAndPlay(controller, queued, pendingStartIndex)
                    } else {
                        syncStateFromPlayer(controller)
                    }
                    _state.update { it.copy(isConnected = true) }
                }.onFailure {
                    controllerFuture = null
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            mediaController?.let { syncStateFromPlayer(it) }
            WidgetUpdater.enqueueImmediateUpdate(context)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            mediaController?.let { syncStateFromPlayer(it) }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            mediaController?.let { syncStateFromPlayer(it) }
            WidgetUpdater.enqueueImmediateUpdate(context)
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            mediaController?.let { syncStateFromPlayer(it) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            mediaController?.let { syncStateFromPlayer(it) }
        }
    }

    private fun syncStateFromPlayer(player: MediaController) {
        val currentItem = player.currentMediaItem
        val uri = currentItem?.mediaId ?: currentItem?.localConfiguration?.uri?.toString()
        val entity = uri?.let { trackLookup[it] }
        val metadata = currentItem?.mediaMetadata
        val repeat = when (player.repeatMode) {
            Player.REPEAT_MODE_ONE -> RepeatMode.ONE
            Player.REPEAT_MODE_ALL -> RepeatMode.ALL
            else -> RepeatMode.OFF
        }
        val rawDuration = player.duration
        val resolvedDuration = if (rawDuration > 0L && rawDuration != androidx.media3.common.C.TIME_UNSET) {
            rawDuration
        } else {
            entity?.durationMs ?: 0L
        }
        _state.update { prev ->
            prev.copy(
                isConnected = true,
                isPlaying = player.isPlaying,
                currentUri = uri,
                title = entity?.title
                    ?: metadata?.title?.toString()?.takeIf { it.isNotBlank() }
                    ?: "Нет активного трека",
                artist = entity?.artist
                    ?: metadata?.artist?.toString()?.takeIf { it.isNotBlank() }
                    ?: "Выберите композицию",
                artPath = entity?.artCachePath ?: prev.artPath.takeIf { uri == prev.currentUri },
                positionMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = resolvedDuration.coerceAtLeast(0L),
                shuffleEnabled = player.shuffleModeEnabled,
                repeatMode = repeat,
                volume = player.volume,
                queueCount = player.mediaItemCount
            )
        }
    }

    private fun startProgressTicker() {
        scope.launch {
            while (isActive) {
                delay(450L)
                val player = mediaController
                if (player != null && player.isPlaying) {
                    val dur = player.duration
                    _state.update {
                        it.copy(
                            positionMs = player.currentPosition.coerceAtLeast(0L),
                            durationMs = if (dur > 0L && dur != androidx.media3.common.C.TIME_UNSET) dur else it.durationMs
                        )
                    }
                }
            }
        }
    }

    fun playTracks(tracks: List<AudioTrackEntity>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        tracks.forEach { trackLookup[it.uri] = it }
        connectIfNeeded()
        val player = mediaController
        if (player != null) {
            applyMediaItemsAndPlay(player, tracks, startIndex)
        } else {
            pendingTracks = tracks
            pendingStartIndex = startIndex
            val first = tracks[startIndex.coerceIn(0, tracks.lastIndex)]
            _state.update {
                it.copy(
                    currentUri = first.uri,
                    title = first.title,
                    artist = first.artist,
                    artPath = first.artCachePath,
                    durationMs = first.durationMs,
                    queueCount = tracks.size
                )
            }
        }
    }

    private fun applyMediaItemsAndPlay(
        player: MediaController,
        tracks: List<AudioTrackEntity>,
        startIndex: Int
    ) {
        val mediaItems = tracks.map { track ->
            val metadataBuilder = MediaMetadata.Builder()
                .setTitle(track.title)
                .setArtist(track.artist)
                .setAlbumTitle(track.album)
            track.artCachePath?.let { path ->
                val f = java.io.File(path)
                if (f.exists()) metadataBuilder.setArtworkUri(Uri.fromFile(f))
            }
            MediaItem.Builder()
                .setMediaId(track.uri)
                .setUri(Uri.parse(track.uri))
                .setMediaMetadata(metadataBuilder.build())
                .build()
        }
        val safeIndex = startIndex.coerceIn(0, mediaItems.lastIndex)
        player.setMediaItems(mediaItems, safeIndex, 0L)
        player.prepare()
        player.play()
        syncStateFromPlayer(player)
    }

    fun ensurePlayingIfPossible(fallbackTracks: List<AudioTrackEntity>) {
        val player = mediaController
        if (player != null && player.mediaItemCount > 0) {
            if (!player.isPlaying) {
                if (player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED) {
                    player.prepare()
                }
                player.play()
            }
        } else if (fallbackTracks.isNotEmpty()) {
            playTracks(fallbackTracks, 0)
        }
    }

    fun togglePlayPause() {
        val player = mediaController ?: run {
            connectIfNeeded()
            return
        }
        if (player.isPlaying) {
            player.pause()
        } else if (player.mediaItemCount > 0) {
            if (player.playbackState == Player.STATE_IDLE) player.prepare()
            player.play()
        }
    }

    fun pause() {
        mediaController?.pause()
    }

    fun next() {
        mediaController?.let {
            if (it.mediaItemCount == 0) return@let
            if (it.hasNextMediaItem()) {
                it.seekToNext()
            } else if (it.mediaItemCount > 1) {
                it.seekToDefaultPosition(0)
            }
            if (!it.isPlaying) it.play()
            syncStateFromPlayer(it)
        }
    }

    fun previous() {
        mediaController?.let {
            if (it.mediaItemCount == 0) return@let
            if (it.currentPosition > 3000L) {
                it.seekTo(0L)
            } else if (it.hasPreviousMediaItem()) {
                it.seekToPrevious()
            } else {
                it.seekTo(0L)
            }
            syncStateFromPlayer(it)
        }
    }

    fun seekTo(positionMs: Long) {
        mediaController?.seekTo(positionMs.coerceAtLeast(0L))
        _state.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
    }

    fun toggleShuffle() {
        val player = mediaController ?: return
        player.shuffleModeEnabled = !player.shuffleModeEnabled
        syncStateFromPlayer(player)
    }

    fun cycleRepeatMode() {
        val player = mediaController ?: return
        player.repeatMode = when (player.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        syncStateFromPlayer(player)
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        mediaController?.volume = clamped
        _state.update { it.copy(volume = clamped) }
    }
}
