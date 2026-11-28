package com.example

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.ai.AiAssistantService
import com.example.core.ai.AiChatMessage
import com.example.core.ai.AiContextBuilder
import com.example.core.ai.AiContextSnapshot
import com.example.core.ai.AiGenerationState
import com.example.core.model.AiProviderMode
import com.example.core.model.ArchiveTimelineItem
import com.example.core.model.AtmosphereConfig
import com.example.core.model.FocusSettings
import com.example.core.model.NotificationSettings
import com.example.core.model.UserProfile
import com.example.data.local.AssetItemEntity
import com.example.data.local.AudioTrackEntity
import com.example.data.local.BookEntity
import com.example.data.local.ChallengeDayEntity
import com.example.data.local.ChallengeEntity
import com.example.data.local.FinanceTransactionEntity
import com.example.data.local.FocusSessionEntity
import com.example.data.local.HabitEntity
import com.example.data.local.HabitLogEntity
import com.example.data.local.IdeaCategoryEntity
import com.example.data.local.IdeaEntity
import com.example.data.local.KnowledgeNoteEntity
import com.example.data.local.LocalMediaStorage
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistTrackEntity
import com.example.data.local.ProjectActionEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectExpenseEntity
import com.example.data.local.ProjectMilestoneEntity
import com.example.data.local.ProjectNoteEntity
import com.example.data.local.ReminderEntity
import com.example.data.local.VideoTelegramDraftEntity
import com.example.data.local.WeightEntryEntity
import com.example.data.local.WhatIfBranchEntity
import com.example.data.local.WhatIfScenarioEntity
import com.example.data.local.WishlistItemEntity
import com.example.data.local.WorkInfoEntity
import com.example.data.music.MusicScanStatus
import com.example.data.repository.FocusProgressStats
import com.example.data.repository.KnowledgeLinkGraph
import com.example.notifications.ReminderScheduler
import com.example.widgets.WidgetUpdater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class MusicLibraryUiState(
    val tracks: List<AudioTrackEntity> = emptyList(),
    val hiddenTracks: List<AudioTrackEntity> = emptyList(),
    val playlists: List<PlaylistEntity> = emptyList(),
    val playlistTracks: List<PlaylistTrackEntity> = emptyList(),
    val activePlaylistId: Long = -1L,
    val scanStatus: MusicScanStatus = MusicScanStatus(false, 0, 0),
    val isScanning: Boolean = false
)

class MainViewModel(
    private val appContext: Context,
    private val container: AppContainer
) : ViewModel() {

    private val repo = container.repository
    private val prefs = container.preferences
    val musicController = container.musicController
    val focusManager = container.focusSessionManager

    val profile: StateFlow<UserProfile> = prefs.profileFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserProfile())

    val atmosphere: StateFlow<AtmosphereConfig> = prefs.atmosphereFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AtmosphereConfig())

    val focusSettings: StateFlow<FocusSettings> = prefs.focusSettingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FocusSettings())

    val notificationSettings: StateFlow<NotificationSettings> = prefs.notificationSettingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), NotificationSettings())

    val customExpenseCategories: StateFlow<Set<String>> = prefs.customExpenseCategoriesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val hideHomeBalance: StateFlow<Boolean> = prefs.hideHomeBalanceFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val appUpdateUrl: StateFlow<String> = prefs.appUpdateUrlFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val focusSessions: StateFlow<List<FocusSessionEntity>> = repo.focusSessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val focusStats: StateFlow<FocusProgressStats> = focusSessions
        .map { repo.computeFocusStats(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FocusProgressStats())

    val projects: StateFlow<List<ProjectEntity>> = repo.projects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val milestones: StateFlow<List<ProjectMilestoneEntity>> = repo.projectMilestones
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val actions: StateFlow<List<ProjectActionEntity>> = repo.projectActions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val projectNotes: StateFlow<List<ProjectNoteEntity>> = repo.projectNotes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val projectExpenses: StateFlow<List<ProjectExpenseEntity>> = repo.projectExpenses
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val ideas: StateFlow<List<IdeaEntity>> = repo.ideas
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val ideaCategories: StateFlow<List<IdeaCategoryEntity>> = repo.ideaCategories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val weightEntries: StateFlow<List<WeightEntryEntity>> = repo.weightEntries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val knowledgeNotes: StateFlow<List<KnowledgeNoteEntity>> = repo.knowledgeNotes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val knowledgeGraph: StateFlow<KnowledgeLinkGraph> = knowledgeNotes
        .map { repo.buildKnowledgeGraph(it) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            KnowledgeLinkGraph(emptyList(), emptyMap(), emptyMap())
        )

    val books: StateFlow<List<BookEntity>> = repo.books
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val wishlist: StateFlow<List<WishlistItemEntity>> = repo.wishlist
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val challenges: StateFlow<List<ChallengeEntity>> = repo.challenges
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val challengeDays: StateFlow<List<ChallengeDayEntity>> = repo.challengeDays
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val habits: StateFlow<List<HabitEntity>> = repo.habits
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val habitLogs: StateFlow<List<HabitLogEntity>> = repo.habitLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val transactions: StateFlow<List<FinanceTransactionEntity>> = repo.transactions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val assets: StateFlow<List<AssetItemEntity>> = repo.assets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val workInfo: StateFlow<List<WorkInfoEntity>> = repo.workInfo
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val videoDrafts: StateFlow<List<VideoTelegramDraftEntity>> = repo.videoDrafts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val whatIfScenarios: StateFlow<List<WhatIfScenarioEntity>> = repo.whatIfScenarios
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val whatIfBranches: StateFlow<List<WhatIfBranchEntity>> = repo.whatIfBranches
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reminders: StateFlow<List<ReminderEntity>> = repo.reminders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val archiveTimeline: StateFlow<List<ArchiveTimelineItem>> = repo.observeArchiveTimeline()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val aiProvider: StateFlow<AiProviderMode> = prefs.aiProviderFlow
        .map { id -> AiProviderMode.entries.find { it.id == id } ?: AiProviderMode.GEMINI }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AiProviderMode.GEMINI)

    val openAiApiKey: StateFlow<String> = prefs.openAiApiKeyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val openAiModel: StateFlow<String> = prefs.openAiModelFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "gpt-4o-mini")

    private val _aiMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val aiMessages: StateFlow<List<AiChatMessage>> = _aiMessages.asStateFlow()

    private val _aiGenerationState = MutableStateFlow<AiGenerationState>(AiGenerationState.Idle)
    val aiGenerationState: StateFlow<AiGenerationState> = _aiGenerationState.asStateFlow()

    private var aiJob: Job? = null

    fun buildAiContextSnapshot(): AiContextSnapshot {
        return AiContextBuilder.build(
            profile = profile.value,
            focusSettings = focusSettings.value,
            focusStats = focusStats.value,
            projects = projects.value,
            milestones = milestones.value,
            actions = actions.value,
            reminders = reminders.value,
            transactions = transactions.value,
            challenges = challenges.value,
            challengeDays = challengeDays.value,
            weightEntries = weightEntries.value,
            ideas = ideas.value,
            knowledgeNotes = knowledgeNotes.value,
            books = books.value,
            wishlist = wishlist.value,
            whatIfScenarios = whatIfScenarios.value
        )
    }

    private val _scanStatus = MutableStateFlow(MusicScanStatus(false, 0, 0))
    private val _isScanningMusic = MutableStateFlow(false)

    private val musicBaseCombine = combine(
        repo.audioTracks,
        prefs.hiddenTrackUrisFlow,
        repo.playlists,
        repo.playlistTracks,
        prefs.activePlaylistIdFlow
    ) { allTracks, hiddenUris, playlists, plTracks, activeId ->
        val visible = allTracks.filter { it.uri !in hiddenUris }
        val hidden = allTracks.filter { it.uri in hiddenUris }
        MusicLibraryUiState(
            tracks = visible,
            hiddenTracks = hidden,
            playlists = playlists,
            playlistTracks = plTracks,
            activePlaylistId = activeId
        )
    }

    val musicLibraryState: StateFlow<MusicLibraryUiState> = combine(
        musicBaseCombine,
        _scanStatus,
        _isScanningMusic
    ) { base, status, scanning ->
        base.copy(scanStatus = status, isScanning = scanning)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MusicLibraryUiState())

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    init {
        refreshMusicScanStatus()
        viewModelScope.launch {
            repo.audioTracks.collect { tracks ->
                musicController.updateKnownTracks(tracks)
            }
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun showBanner(msg: String) {
        _statusBanner.value = msg
    }

    fun refreshMusicScanStatus(forceRescan: Boolean = false) {
        viewModelScope.launch {
            val uris = prefs.musicTreeUrisFlow.first()
            val hasPerm = container.musicScanner.hasAudioPermission()
            val currentCount = repo.audioTracks.first().size
            _scanStatus.value = MusicScanStatus(hasPerm, uris.size, currentCount)
            if ((hasPerm || uris.isNotEmpty()) && (currentCount == 0 || forceRescan)) {
                scanMusicLibrary()
            }
        }
    }

    fun addSafMusicFolder(uri: Uri) {
        viewModelScope.launch {
            prefs.addMusicTreeUri(uri.toString())
            scanMusicLibrary()
        }
    }

    fun scanMusicLibrary() {
        if (_isScanningMusic.value) return
        viewModelScope.launch(Dispatchers.IO) {
            _isScanningMusic.value = true
            try {
                val uris = prefs.musicTreeUrisFlow.first()
                val existingByUri = repo.getAudioTracksOnce().associateBy { it.uri }
                val (tracks, status) = container.musicScanner.scanAllSources(uris, existingByUri)
                repo.saveScannedTracks(tracks)
                _scanStatus.value = status
            } finally {
                _isScanningMusic.value = false
            }
        }
    }

    fun hideAudioTrack(uri: String) = viewModelScope.launch {
        prefs.hideTrackUri(uri)
        _statusBanner.value = "Трек скрыт из библиотеки"
    }

    fun unhideAudioTrack(uri: String) = viewModelScope.launch {
        prefs.unhideTrackUri(uri)
        _statusBanner.value = "Трек возвращён в библиотеку"
    }

    fun unhideAllAudioTracks() = viewModelScope.launch {
        prefs.clearHiddenTracks()
        _statusBanner.value = "Все скрытые треки возвращены"
    }

    fun playAllTracks(startIndex: Int = 0) {
        viewModelScope.launch { prefs.setActivePlaylistId(-1L) }
        val tracks = musicLibraryState.value.tracks
        musicController.playTracks(tracks, startIndex)
    }

    fun playPlaylist(playlistId: Long, startTrackUri: String? = null) {
        val state = musicLibraryState.value
        val byUri = state.tracks.associateBy { it.uri }
        val ordered = state.playlistTracks
            .filter { it.playlistId == playlistId }
            .sortedBy { it.orderIndex }
            .mapNotNull { byUri[it.trackUri] }
        if (ordered.isNotEmpty()) {
            viewModelScope.launch { prefs.setActivePlaylistId(playlistId) }
            val idx = if (startTrackUri != null) {
                ordered.indexOfFirst { it.uri == startTrackUri }.coerceAtLeast(0)
            } else 0
            musicController.playTracks(ordered, idx)
        }
    }

    fun createPlaylist(name: String) = viewModelScope.launch {
        val trimmed = name.trim()
        if (trimmed.isNotBlank()) {
            repo.createPlaylist(trimmed)
            _statusBanner.value = "Плейлист «$trimmed» сохранён"
        }
    }

    fun deletePlaylist(playlist: PlaylistEntity) = viewModelScope.launch {
        repo.deletePlaylist(playlist)
        if (musicLibraryState.value.activePlaylistId == playlist.id) {
            prefs.setActivePlaylistId(-1L)
        }
    }

    fun addTrackToPlaylist(playlistId: Long, trackUri: String) = viewModelScope.launch {
        repo.addTrackToPlaylist(playlistId, trackUri)
    }

    fun removeTrackFromPlaylist(playlistTrackId: Long) = viewModelScope.launch {
        repo.removePlaylistTrack(playlistTrackId)
    }

    fun movePlaylistTrack(playlistId: Long, fromIndex: Int, toIndex: Int) = viewModelScope.launch {
        val items = musicLibraryState.value.playlistTracks
            .filter { it.playlistId == playlistId }
            .sortedBy { it.orderIndex }
            .toMutableList()
        if (fromIndex !in items.indices || toIndex !in items.indices) return@launch
        val moved = items.removeAt(fromIndex)
        items.add(toIndex, moved)
        repo.reorderPlaylistTracks(playlistId, items.map { it.id })
    }

    // Focus
    fun enterFocusMode() {
        focusManager.startFocus(atmosphere.value.presetId)
    }

    // Profile & Settings
    fun updateProfile(profile: UserProfile) = viewModelScope.launch {
        prefs.updateProfile(profile)
        WidgetUpdater.updateAllNow(appContext)
    }

    fun updateFocusSettings(settings: FocusSettings) = viewModelScope.launch {
        prefs.updateFocusSettings(settings)
        WidgetUpdater.updateAllNow(appContext)
    }

    fun updateAtmosphere(config: AtmosphereConfig) = viewModelScope.launch {
        prefs.updateAtmosphere(config)
        WidgetUpdater.updateAllNow(appContext)
    }

    fun updateNotifications(settings: NotificationSettings) = viewModelScope.launch {
        prefs.updateNotifications(settings)
        ReminderScheduler.scheduleDailyReminder(
            context = appContext,
            enabled = settings.enabled,
            hour = settings.reminderHour,
            minute = settings.reminderMinute
        )
    }

    fun toggleHideHomeBalance() = viewModelScope.launch {
        prefs.setHideHomeBalance(!hideHomeBalance.value)
    }

    fun setAppUpdateUrl(url: String) = viewModelScope.launch {
        prefs.setAppUpdateUrl(url)
    }

    // Projects CRUD
    fun upsertProject(project: ProjectEntity) = viewModelScope.launch {
        repo.upsertProject(project)
        WidgetUpdater.updateAllNow(appContext)
    }
    fun deleteProject(project: ProjectEntity) = viewModelScope.launch {
        repo.deleteProject(project)
        WidgetUpdater.updateAllNow(appContext)
    }
    fun upsertMilestone(item: ProjectMilestoneEntity) = viewModelScope.launch {
        repo.upsertMilestone(item)
        WidgetUpdater.updateAllNow(appContext)
    }
    fun deleteMilestone(item: ProjectMilestoneEntity) = viewModelScope.launch {
        repo.deleteMilestone(item)
        WidgetUpdater.updateAllNow(appContext)
    }
    fun upsertAction(item: ProjectActionEntity) = viewModelScope.launch { repo.upsertAction(item) }
    fun deleteAction(item: ProjectActionEntity) = viewModelScope.launch { repo.deleteAction(item) }
    fun upsertProjectNote(item: ProjectNoteEntity) = viewModelScope.launch { repo.upsertProjectNote(item) }
    fun deleteProjectNote(item: ProjectNoteEntity) = viewModelScope.launch { repo.deleteProjectNote(item) }
    fun upsertProjectExpense(item: ProjectExpenseEntity) = viewModelScope.launch { repo.upsertProjectExpense(item) }
    fun deleteProjectExpense(item: ProjectExpenseEntity) = viewModelScope.launch { repo.deleteProjectExpense(item) }

    // Timeline (My Timeline) & Custom Categories
    fun upsertIdea(idea: IdeaEntity) = viewModelScope.launch {
        repo.upsertIdea(idea)
        val allIdeas = repo.getIdeasOnce()
        launch(Dispatchers.IO) {
            LocalMediaStorage.cleanupOrphanedTimelinePhotos(appContext, allIdeas)
        }
        WidgetUpdater.updateAllNow(appContext)
    }

    fun deleteIdea(idea: IdeaEntity) = viewModelScope.launch {
        repo.deleteIdea(idea)
        val allIdeas = repo.getIdeasOnce()
        launch(Dispatchers.IO) {
            LocalMediaStorage.cleanupOrphanedTimelinePhotos(appContext, allIdeas)
        }
        WidgetUpdater.updateAllNow(appContext)
    }

    fun upsertIdeaCategory(category: IdeaCategoryEntity) = viewModelScope.launch {
        repo.upsertIdeaCategory(category)
    }
    fun renameIdeaCategory(category: IdeaCategoryEntity, newName: String) = viewModelScope.launch {
        repo.renameIdeaCategory(category, newName)
    }
    fun deleteIdeaCategory(category: IdeaCategoryEntity) = viewModelScope.launch {
        repo.deleteIdeaCategory(category)
    }

    // What If Simulator CRUD
    fun upsertWhatIfScenario(scenario: WhatIfScenarioEntity, onCreated: ((Long) -> Unit)? = null) = viewModelScope.launch {
        val id = repo.upsertWhatIfScenario(scenario.copy(updatedAtMillis = System.currentTimeMillis()))
        onCreated?.invoke(id)
    }

    fun deleteWhatIfScenario(scenario: WhatIfScenarioEntity) = viewModelScope.launch {
        repo.deleteWhatIfScenario(scenario)
    }

    fun upsertWhatIfBranch(branch: WhatIfBranchEntity) = viewModelScope.launch {
        repo.upsertWhatIfBranch(branch)
    }

    fun deleteWhatIfBranch(branch: WhatIfBranchEntity) = viewModelScope.launch {
        repo.deleteWhatIfBranch(branch)
    }

    fun toggleWhatIfBranch(branch: WhatIfBranchEntity) = viewModelScope.launch {
        repo.upsertWhatIfBranch(branch.copy(isEnabled = !branch.isEnabled))
    }

    // Health (Weight tracking)
    fun upsertWeightEntry(entry: WeightEntryEntity) = viewModelScope.launch {
        repo.upsertWeightEntry(entry)
    }
    fun deleteWeightEntry(entry: WeightEntryEntity) = viewModelScope.launch {
        repo.deleteWeightEntry(entry)
    }

    // Knowledge Base
    fun upsertKnowledgeNote(note: KnowledgeNoteEntity) = viewModelScope.launch { repo.upsertKnowledgeNote(note) }
    fun deleteKnowledgeNote(note: KnowledgeNoteEntity) = viewModelScope.launch { repo.deleteKnowledgeNote(note) }

    // Library & Wishlist
    fun upsertBook(book: BookEntity) = viewModelScope.launch { repo.upsertBook(book) }
    fun deleteBook(book: BookEntity) = viewModelScope.launch { repo.deleteBook(book) }
    fun upsertWishlist(item: WishlistItemEntity) = viewModelScope.launch { repo.upsertWishlist(item) }
    fun deleteWishlist(item: WishlistItemEntity) = viewModelScope.launch { repo.deleteWishlist(item) }

    // Challenges
    fun upsertChallenge(challenge: ChallengeEntity) = viewModelScope.launch {
        repo.upsertChallenge(challenge)
        WidgetUpdater.updateAllNow(appContext)
    }
    fun deleteChallenge(challenge: ChallengeEntity) = viewModelScope.launch {
        repo.deleteChallenge(challenge)
        WidgetUpdater.updateAllNow(appContext)
    }
    fun toggleChallengeDay(challengeId: Long, epochDay: Long, isCompleted: Boolean) = viewModelScope.launch {
        repo.toggleChallengeDay(challengeId, epochDay, isCompleted)
        WidgetUpdater.updateAllNow(appContext)
    }
    fun challengeStreak(challengeId: Long): Int =
        repo.calculateChallengeStreak(challengeDays.value, challengeId)

    // Life Ops
    fun upsertHabit(habit: HabitEntity) = viewModelScope.launch {
        repo.upsertHabit(habit)
        WidgetUpdater.updateAllNow(appContext)
    }
    fun deleteHabit(habit: HabitEntity) = viewModelScope.launch {
        repo.deleteHabit(habit)
        WidgetUpdater.updateAllNow(appContext)
    }
    fun toggleHabitDay(habitId: Long, epochDay: Long, isCompleted: Boolean) = viewModelScope.launch {
        repo.toggleHabitDay(habitId, epochDay, isCompleted)
        WidgetUpdater.updateAllNow(appContext)
    }

    fun upsertTransaction(tx: FinanceTransactionEntity) = viewModelScope.launch {
        repo.upsertTransaction(tx)
        WidgetUpdater.updateAllNow(appContext)
    }
    fun deleteTransaction(tx: FinanceTransactionEntity) = viewModelScope.launch {
        repo.deleteTransaction(tx)
        WidgetUpdater.updateAllNow(appContext)
    }
    fun addCustomExpenseCategory(cat: String) = viewModelScope.launch {
        prefs.addCustomExpenseCategory(cat)
    }

    fun upsertAsset(asset: AssetItemEntity) = viewModelScope.launch { repo.upsertAsset(asset) }
    fun deleteAsset(asset: AssetItemEntity) = viewModelScope.launch { repo.deleteAsset(asset) }
    fun upsertWorkInfo(work: WorkInfoEntity) = viewModelScope.launch { repo.upsertWorkInfo(work) }
    fun deleteWorkInfo(work: WorkInfoEntity) = viewModelScope.launch { repo.deleteWorkInfo(work) }
    fun upsertVideoDraft(draft: VideoTelegramDraftEntity) = viewModelScope.launch { repo.upsertVideoDraft(draft) }
    fun deleteVideoDraft(draft: VideoTelegramDraftEntity) = viewModelScope.launch { repo.deleteVideoDraft(draft) }

    // Reminders / To-Do
    fun upsertReminder(reminder: ReminderEntity) = viewModelScope.launch {
        repo.upsertReminder(reminder)
    }
    fun toggleReminderDone(reminder: ReminderEntity) = viewModelScope.launch {
        repo.toggleReminderDone(reminder)
    }
    fun deleteReminder(reminder: ReminderEntity) = viewModelScope.launch {
        repo.deleteReminder(reminder)
    }

    // AI Assistant
    fun setAiProvider(mode: AiProviderMode) = viewModelScope.launch {
        prefs.setAiProvider(mode.id)
        if (_aiGenerationState.value is AiGenerationState.Error) {
            _aiGenerationState.value = AiGenerationState.Idle
        }
    }

    fun setOpenAiConfig(apiKey: String, model: String) = viewModelScope.launch {
        prefs.setOpenAiApiKey(apiKey)
        prefs.setOpenAiModel(model)
    }

    fun clearAiChat() {
        aiJob?.cancel()
        _aiMessages.value = emptyList()
        _aiGenerationState.value = AiGenerationState.Idle
    }

    fun sendAiMessage(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty()) return

        aiJob?.cancel()
        val now = System.currentTimeMillis()
        val provider = aiProvider.value
        val previousHistory = _aiMessages.value
        val userMsg = AiChatMessage(
            id = now,
            isUser = true,
            text = clean,
            providerLabel = "Вы",
            timestampMillis = now
        )
        _aiMessages.value = previousHistory + userMsg
        _aiGenerationState.value = AiGenerationState.Streaming("")

        val contextSnapshot = buildAiContextSnapshot()
        val key = openAiApiKey.value
        val model = openAiModel.value

        aiJob = viewModelScope.launch {
            try {
                val replyText = AiAssistantService.streamReply(
                    provider = provider,
                    openAiApiKey = key,
                    openAiModel = model,
                    contextSummary = contextSnapshot.promptContext,
                    history = previousHistory,
                    userQuery = clean,
                    onPartialUpdate = { partial ->
                        _aiGenerationState.value = AiGenerationState.Streaming(partial)
                    }
                )
                val replyMsg = AiChatMessage(
                    id = System.currentTimeMillis() + 1L,
                    isUser = false,
                    text = replyText,
                    providerLabel = provider.label
                )
                _aiMessages.value = _aiMessages.value + replyMsg
                _aiGenerationState.value = AiGenerationState.Idle
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiGenerationState.value = AiGenerationState.Error(
                    e.message ?: "Не удалось получить ответ от ИИ"
                )
            }
        }
    }

    // Backup Export/Import
    fun exportBackup(uri: Uri) = viewModelScope.launch {
        val res = container.backupManager.exportToZipUri(uri)
        _statusBanner.value = res.getOrElse { it.message ?: "Ошибка экспорта" }
    }

    fun importBackup(uri: Uri) = viewModelScope.launch {
        val res = container.backupManager.importFromUri(uri)
        _statusBanner.value = res.getOrElse { it.message ?: "Ошибка импорта" }
        WidgetUpdater.updateAllNow(appContext)
    }

    fun daysRemainingText(targetEpochDay: Long?): String = repo.daysRemainingText(targetEpochDay)

    class Factory(private val app: MainCharacterApp) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(app.applicationContext, app.container) as T
        }
    }
}
