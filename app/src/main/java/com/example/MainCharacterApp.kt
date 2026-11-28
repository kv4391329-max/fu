package com.example

import android.app.Application
import com.example.data.backup.BackupManager
import com.example.data.local.AppDatabase
import com.example.data.music.MusicController
import com.example.data.music.MusicScanner
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.CommandCenterRepository
import com.example.feature.focus.FocusSessionManager
import com.example.notifications.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    val database: AppDatabase by lazy { AppDatabase.getInstance(application) }
    val preferences: UserPreferencesRepository by lazy { UserPreferencesRepository(application) }
    val repository: CommandCenterRepository by lazy { CommandCenterRepository(database) }
    val musicScanner: MusicScanner by lazy { MusicScanner(application) }
    val musicController: MusicController by lazy { MusicController(application) }
    val focusSessionManager: FocusSessionManager by lazy {
        FocusSessionManager(
            context = application,
            repository = repository,
            preferences = preferences,
            musicController = musicController
        )
    }
    val backupManager: BackupManager by lazy {
        BackupManager(
            context = application,
            db = database,
            prefs = preferences
        )
    }
}

class MainCharacterApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Defer non-critical background initialization off the main thread for <1s cold start
        appScope.launch {
            ReminderScheduler.schedulePeriodicWidgetRefresh(this@MainCharacterApp)
        }
    }
}
