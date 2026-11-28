package com.example.feature.focus

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.runtime.Immutable
import androidx.core.app.NotificationCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.example.R
import com.example.data.music.MusicController
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.CommandCenterRepository
import com.example.widgets.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class StopReason {
    USER_STOP,
    BACK_GESTURE,
    APP_BACKGROUNDED,
    SCREEN_LOCKED,
    TASK_REMOVED
}

@Immutable
data class FocusUiState(
    val isActive: Boolean = false,
    val startTimeMillis: Long = 0L,
    val elapsedSeconds: Long = 0L,
    val lastCompletionMessage: String? = null
)

class FocusSessionManager(
    private val context: Context,
    private val repository: CommandCenterRepository,
    private val preferences: UserPreferencesRepository,
    private val musicController: MusicController
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val checkpointPrefs = context.getSharedPreferences("focus_checkpoint", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(FocusUiState())
    val state: StateFlow<FocusUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private var timerJob: Job? = null
    private var activePresetId: String = "graphite_lavender"
    private var stopOnMinimize: Boolean = true
    private var screenOffRegistered = false

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF && _state.value.isActive) {
                stopFocus(StopReason.SCREEN_LOCKED)
            }
        }
    }

    init {
        scope.launch {
            preferences.focusSettingsFlow.collect { settings ->
                stopOnMinimize = settings.stopOnMinimize
            }
        }

        // ProcessLifecycleOwner ON_STOP hook: auto-stop focus when app moves to background
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) {
                if (_state.value.isActive && stopOnMinimize) {
                    stopFocus(StopReason.APP_BACKGROUNDED)
                }
            }
        })

        recoverUnfinishedSessionIfAny()
    }

    private fun recoverUnfinishedSessionIfAny() {
        val wasActive = checkpointPrefs.getBoolean(KEY_ACTIVE, false)
        if (!wasActive) return
        val startMs = checkpointPrefs.getLong(KEY_START_MS, 0L)
        val lastMs = checkpointPrefs.getLong(KEY_LAST_MS, 0L)
        val presetId = checkpointPrefs.getString(KEY_PRESET_ID, "graphite_lavender") ?: "graphite_lavender"
        clearCheckpoint()

        if (startMs > 0L && lastMs > startMs) {
            val elapsedSec = (lastMs - startMs) / 1000L
            if (elapsedSec >= 5L) {
                scope.launch(Dispatchers.IO) {
                    repository.recordFocusSession(
                        startTimeMillis = startMs,
                        endTimeMillis = lastMs,
                        durationSeconds = elapsedSec,
                        presetId = presetId
                    )
                    WidgetUpdater.enqueueImmediateUpdate(context)
                }
            }
        }
    }

    fun startFocus(presetId: String) {
        if (_state.value.isActive) return
        val now = System.currentTimeMillis()
        activePresetId = presetId
        saveCheckpoint(active = true, startMs = now, lastMs = now, presetId = presetId)

        _state.update {
            FocusUiState(
                isActive = true,
                startTimeMillis = now,
                elapsedSeconds = 0L,
                lastCompletionMessage = null
            )
        }

        runCatching { FocusForegroundService.start(context) }
        registerScreenOffReceiver()

        // Automatically start music on entering focus if tracks are available
        scope.launch {
            val tracks = repository.audioTracks.first()
            if (tracks.isNotEmpty()) {
                musicController.ensurePlayingIfPossible(tracks)
            }
        }

        timerJob?.cancel()
        timerJob = scope.launch {
            while (isActive && _state.value.isActive) {
                val curNow = System.currentTimeMillis()
                val elapsed = ((curNow - now) / 1000L).coerceAtLeast(0L)
                _state.update { it.copy(elapsedSeconds = elapsed) }
                saveCheckpoint(active = true, startMs = now, lastMs = curNow, presetId = activePresetId)
                delay(250L)
            }
        }
    }

    fun onHostLeavingForeground() {
        if (_state.value.isActive && stopOnMinimize) {
            stopFocus(StopReason.APP_BACKGROUNDED)
        }
    }

    fun stopFocus(reason: StopReason) {
        val snapshot = _state.value
        if (!snapshot.isActive) return

        val now = System.currentTimeMillis()
        val elapsedSec = ((now - snapshot.startTimeMillis) / 1000L).coerceAtLeast(0L)

        timerJob?.cancel()
        timerJob = null
        clearCheckpoint()
        unregisterScreenOffReceiver()
        runCatching { FocusForegroundService.stop(context) }

        // Mandatory: pause music upon stopping focus
        musicController.pause()

        val message = if (elapsedSec >= 5L) {
            val minutes = elapsedSec / 60L
            "Фокус завершён · $minutes мин записано"
        } else {
            "Сессия короче 5 сек не записана"
        }

        _state.update {
            FocusUiState(
                isActive = false,
                startTimeMillis = 0L,
                elapsedSeconds = 0L,
                lastCompletionMessage = message
            )
        }
        _events.tryEmit(message)

        if (elapsedSec >= 5L) {
            val presetSnapshot = activePresetId
            val startSnapshot = snapshot.startTimeMillis
            scope.launch(Dispatchers.IO) {
                repository.recordFocusSession(
                    startTimeMillis = startSnapshot,
                    endTimeMillis = now,
                    durationSeconds = elapsedSec,
                    presetId = presetSnapshot
                )
                WidgetUpdater.enqueueImmediateUpdate(context)
            }
            if (reason != StopReason.USER_STOP && reason != StopReason.BACK_GESTURE) {
                postCompletionNotification(message)
            }
        }
    }

    fun clearCompletionMessage() {
        _state.update { it.copy(lastCompletionMessage = null) }
    }

    private fun registerScreenOffReceiver() {
        if (!screenOffRegistered) {
            runCatching {
                context.registerReceiver(screenOffReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF))
                screenOffRegistered = true
            }
        }
    }

    private fun unregisterScreenOffReceiver() {
        if (screenOffRegistered) {
            runCatching { context.unregisterReceiver(screenOffReceiver) }
            screenOffRegistered = false
        }
    }

    private fun saveCheckpoint(active: Boolean, startMs: Long, lastMs: Long, presetId: String) {
        checkpointPrefs.edit()
            .putBoolean(KEY_ACTIVE, active)
            .putLong(KEY_START_MS, startMs)
            .putLong(KEY_LAST_MS, lastMs)
            .putString(KEY_PRESET_ID, presetId)
            .commit()
    }

    private fun clearCheckpoint() {
        checkpointPrefs.edit()
            .putBoolean(KEY_ACTIVE, false)
            .remove(KEY_START_MS)
            .remove(KEY_LAST_MS)
            .commit()
    }

    private fun postCompletionNotification(message: String) {
        runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                "focus_summary_channel",
                "Итоги фокуса",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            nm.createNotificationChannel(channel)
            val notif = NotificationCompat.Builder(context, "focus_summary_channel")
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle("MAIN CHARACTER")
                .setContentText(message)
                .setAutoCancel(true)
                .build()
            nm.notify(4002, notif)
        }
    }

    companion object {
        private const val KEY_ACTIVE = "active"
        private const val KEY_START_MS = "start_ms"
        private const val KEY_LAST_MS = "last_ms"
        private const val KEY_PRESET_ID = "preset_id"
    }
}
