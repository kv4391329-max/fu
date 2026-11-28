package com.example.data.repository

import com.example.core.model.ArchiveItemType
import com.example.core.model.ArchiveTimelineItem
import com.example.data.local.AppDatabase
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class KnowledgeLinkGraph(
    val notes: List<KnowledgeNoteEntity>,
    val outgoingLinks: Map<Long, List<KnowledgeNoteEntity>>,
    val backlinks: Map<Long, List<KnowledgeNoteEntity>>
)

data class FocusProgressStats(
    val todaySeconds: Long = 0,
    val weekSeconds: Long = 0,
    val monthSeconds: Long = 0,
    val totalSeconds: Long = 0,
    val totalSessions: Int = 0,
    val bestSessionSeconds: Long = 0,
    val currentStreakDays: Int = 0,
    val last7DaysMinutes: List<Pair<LocalDate, Long>> = emptyList(),
    val last84DaysMinutes: Map<LocalDate, Long> = emptyMap()
)

class CommandCenterRepository(private val db: AppDatabase) {
    private val focusDao = db.focusSessionDao()
    private val projectDao = db.projectDao()
    private val ideaDao = db.ideaDao()
    private val ideaCategoryDao = db.ideaCategoryDao()
    private val healthDao = db.healthDao()
    private val knowledgeDao = db.knowledgeDao()
    private val libraryDao = db.libraryWishlistDao()
    private val challengeDao = db.challengeDao()
    private val lifeDao = db.lifeOpsDao()
    private val musicDao = db.musicDao()
    private val whatIfDao = db.whatIfDao()
    private val reminderDao = db.reminderDao()

    val focusSessions: Flow<List<FocusSessionEntity>> = focusDao.observeAll()
    val projects: Flow<List<ProjectEntity>> = projectDao.observeProjects()
    val projectMilestones: Flow<List<ProjectMilestoneEntity>> = projectDao.observeMilestones()
    val projectActions: Flow<List<ProjectActionEntity>> = projectDao.observeActions()
    val projectNotes: Flow<List<ProjectNoteEntity>> = projectDao.observeNotes()
    val projectExpenses: Flow<List<ProjectExpenseEntity>> = projectDao.observeExpenses()
    val ideas: Flow<List<IdeaEntity>> = ideaDao.observeAll()
    val ideaCategories: Flow<List<IdeaCategoryEntity>> = ideaCategoryDao.observeAll()
    val weightEntries: Flow<List<WeightEntryEntity>> = healthDao.observeWeightEntries()
    val knowledgeNotes: Flow<List<KnowledgeNoteEntity>> = knowledgeDao.observeAll()
    val books: Flow<List<BookEntity>> = libraryDao.observeBooks()
    val wishlist: Flow<List<WishlistItemEntity>> = libraryDao.observeWishlist()
    val challenges: Flow<List<ChallengeEntity>> = challengeDao.observeChallenges()
    val challengeDays: Flow<List<ChallengeDayEntity>> = challengeDao.observeChallengeDays()
    val habits: Flow<List<HabitEntity>> = lifeDao.observeHabits()
    val habitLogs: Flow<List<HabitLogEntity>> = lifeDao.observeHabitLogs()
    val transactions: Flow<List<FinanceTransactionEntity>> = lifeDao.observeTransactions()
    val assets: Flow<List<AssetItemEntity>> = lifeDao.observeAssets()
    val workInfo: Flow<List<WorkInfoEntity>> = lifeDao.observeWorkInfo()
    val videoDrafts: Flow<List<VideoTelegramDraftEntity>> = lifeDao.observeVideoDrafts()
    val audioTracks: Flow<List<AudioTrackEntity>> = musicDao.observeTracks()
    val playlists: Flow<List<PlaylistEntity>> = musicDao.observePlaylists()
    val playlistTracks: Flow<List<PlaylistTrackEntity>> = musicDao.observePlaylistTracks()
    val whatIfScenarios: Flow<List<WhatIfScenarioEntity>> = whatIfDao.observeScenarios()
    val whatIfBranches: Flow<List<WhatIfBranchEntity>> = whatIfDao.observeBranches()
    val reminders: Flow<List<ReminderEntity>> = reminderDao.observeAll()

    // Focus
    suspend fun recordFocusSession(
        startTimeMillis: Long,
        endTimeMillis: Long,
        durationSeconds: Long,
        presetId: String
    ): Long {
        val epochDay = Instant.ofEpochMilli(startTimeMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .toEpochDay()
        return focusDao.insert(
            FocusSessionEntity(
                startTimeMillis = startTimeMillis,
                endTimeMillis = endTimeMillis,
                durationSeconds = durationSeconds,
                epochDay = epochDay,
                presetId = presetId
            )
        )
    }

    suspend fun deleteFocusSession(id: Long) = focusDao.deleteById(id)

    fun computeFocusStats(sessions: List<FocusSessionEntity>): FocusProgressStats {
        if (sessions.isEmpty()) {
            val today = LocalDate.now()
            return FocusProgressStats(
                last7DaysMinutes = (6L downTo 0L).map { today.minusDays(it) to 0L }
            )
        }
        val today = LocalDate.now()
        val todayEpoch = today.toEpochDay()
        val weekStartEpoch = today.minusDays(6).toEpochDay()
        val monthStartEpoch = today.withDayOfMonth(1).toEpochDay()

        val byDaySeconds = sessions.groupBy { it.epochDay }
            .mapValues { (_, list) -> list.sumOf { it.durationSeconds } }

        val todaySec = byDaySeconds[todayEpoch] ?: 0L
        val weekSec = sessions.filter { it.epochDay >= weekStartEpoch }.sumOf { it.durationSeconds }
        val monthSec = sessions.filter { it.epochDay >= monthStartEpoch }.sumOf { it.durationSeconds }
        val totalSec = sessions.sumOf { it.durationSeconds }
        val bestSec = sessions.maxOfOrNull { it.durationSeconds } ?: 0L

        var streak = 0
        var cursor = if ((byDaySeconds[todayEpoch] ?: 0L) > 0L) today else today.minusDays(1)
        while ((byDaySeconds[cursor.toEpochDay()] ?: 0L) > 0L) {
            streak++
            cursor = cursor.minusDays(1)
        }

        val last7 = (6L downTo 0L).map { offset ->
            val day = today.minusDays(offset)
            day to ((byDaySeconds[day.toEpochDay()] ?: 0L) / 60L)
        }

        val last84 = (83L downTo 0L).associate { offset ->
            val day = today.minusDays(offset)
            day to ((byDaySeconds[day.toEpochDay()] ?: 0L) / 60L)
        }

        return FocusProgressStats(
            todaySeconds = todaySec,
            weekSeconds = weekSec,
            monthSeconds = monthSec,
            totalSeconds = totalSec,
            totalSessions = sessions.size,
            bestSessionSeconds = bestSec,
            currentStreakDays = streak,
            last7DaysMinutes = last7,
            last84DaysMinutes = last84
        )
    }

    // Projects
    suspend fun upsertProject(project: ProjectEntity): Long = projectDao.upsertProject(project)
    suspend fun deleteProject(project: ProjectEntity) = projectDao.deleteProject(project)
    suspend fun upsertMilestone(item: ProjectMilestoneEntity): Long = projectDao.upsertMilestone(item)
    suspend fun deleteMilestone(item: ProjectMilestoneEntity) = projectDao.deleteMilestone(item)
    suspend fun upsertAction(item: ProjectActionEntity): Long = projectDao.upsertAction(item)
    suspend fun deleteAction(item: ProjectActionEntity) = projectDao.deleteAction(item)
    suspend fun upsertProjectNote(item: ProjectNoteEntity): Long = projectDao.upsertNote(item)
    suspend fun deleteProjectNote(item: ProjectNoteEntity) = projectDao.deleteNote(item)
    suspend fun upsertProjectExpense(item: ProjectExpenseEntity): Long = projectDao.upsertExpense(item)
    suspend fun deleteProjectExpense(item: ProjectExpenseEntity) = projectDao.deleteExpense(item)

    // Timeline (Ideas table) & Custom Categories
    suspend fun getIdeasOnce(): List<IdeaEntity> = ideaDao.getAllOnce()
    suspend fun upsertIdea(idea: IdeaEntity): Long = ideaDao.upsert(idea)
    suspend fun deleteIdea(idea: IdeaEntity) = ideaDao.delete(idea)

    // What If scenarios & branches
    suspend fun upsertWhatIfScenario(scenario: WhatIfScenarioEntity): Long = whatIfDao.upsertScenario(scenario)
    suspend fun deleteWhatIfScenario(scenario: WhatIfScenarioEntity) = whatIfDao.deleteScenario(scenario)
    suspend fun upsertWhatIfBranch(branch: WhatIfBranchEntity): Long = whatIfDao.upsertBranch(branch)
    suspend fun deleteWhatIfBranch(branch: WhatIfBranchEntity) = whatIfDao.deleteBranch(branch)

    suspend fun upsertIdeaCategory(category: IdeaCategoryEntity): Long =
        ideaCategoryDao.upsert(category.copy(name = category.name.trim()))

    suspend fun renameIdeaCategory(category: IdeaCategoryEntity, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        val oldName = category.name
        ideaCategoryDao.upsert(category.copy(name = trimmed))
        if (oldName != trimmed) {
            ideaDao.renameCategoryInIdeas(oldName, trimmed)
        }
    }

    suspend fun deleteIdeaCategory(category: IdeaCategoryEntity) {
        ideaCategoryDao.delete(category)
        ideaDao.renameCategoryInIdeas(category.name, "Без категории")
    }

    // Health (Weight tracking)
    suspend fun upsertWeightEntry(entry: WeightEntryEntity): Long = healthDao.upsertWeight(entry)
    suspend fun deleteWeightEntry(entry: WeightEntryEntity) = healthDao.deleteWeight(entry)

    // Knowledge Base with [[Wikilinks]] & backlinks
    suspend fun upsertKnowledgeNote(note: KnowledgeNoteEntity): Long = knowledgeDao.upsert(note)
    suspend fun deleteKnowledgeNote(note: KnowledgeNoteEntity) = knowledgeDao.delete(note)

    fun buildKnowledgeGraph(notes: List<KnowledgeNoteEntity>): KnowledgeLinkGraph {
        val byTitleLower = notes.associateBy { it.title.trim().lowercase() }
        val linkRegex = Regex("\\[\\[([^\\]]+)]]")
        val outgoing = mutableMapOf<Long, MutableList<KnowledgeNoteEntity>>()
        val backlinks = mutableMapOf<Long, MutableList<KnowledgeNoteEntity>>()

        notes.forEach { note ->
            val targets = linkRegex.findAll(note.content)
                .mapNotNull { match ->
                    val targetTitle = match.groupValues[1].trim().lowercase()
                    byTitleLower[targetTitle]
                }
                .filter { it.id != note.id }
                .distinctBy { it.id }
                .toList()
            outgoing[note.id] = targets.toMutableList()
            targets.forEach { target ->
                backlinks.getOrPut(target.id) { mutableListOf() }.add(note)
            }
        }
        return KnowledgeLinkGraph(notes, outgoing, backlinks)
    }

    // Library & Wishlist
    suspend fun upsertBook(book: BookEntity): Long = libraryDao.upsertBook(book)
    suspend fun deleteBook(book: BookEntity) = libraryDao.deleteBook(book)
    suspend fun upsertWishlist(item: WishlistItemEntity): Long = libraryDao.upsertWishlist(item)
    suspend fun deleteWishlist(item: WishlistItemEntity) = libraryDao.deleteWishlist(item)

    // Challenges
    suspend fun upsertChallenge(challenge: ChallengeEntity): Long = challengeDao.upsertChallenge(challenge)
    suspend fun deleteChallenge(challenge: ChallengeEntity) = challengeDao.deleteChallenge(challenge)
    suspend fun toggleChallengeDay(challengeId: Long, epochDay: Long, currentlyCompleted: Boolean) {
        if (currentlyCompleted) {
            challengeDao.deleteDay(challengeId, epochDay)
        } else {
            challengeDao.upsertDay(
                ChallengeDayEntity(
                    challengeId = challengeId,
                    epochDay = epochDay,
                    isCompleted = true
                )
            )
        }
    }

    fun calculateChallengeStreak(days: List<ChallengeDayEntity>, challengeId: Long): Int {
        val completedDays = days
            .filter { it.challengeId == challengeId && it.isCompleted }
            .map { it.epochDay }
            .toSet()
        if (completedDays.isEmpty()) return 0
        val today = LocalDate.now().toEpochDay()
        var cursor = if (today in completedDays) today else today - 1
        var streak = 0
        while (cursor in completedDays) {
            streak++
            cursor--
        }
        return streak
    }

    // Habits, Finances, Assets, Work, Video->Telegram
    suspend fun upsertHabit(habit: HabitEntity): Long = lifeDao.upsertHabit(habit)
    suspend fun deleteHabit(habit: HabitEntity) = lifeDao.deleteHabit(habit)
    suspend fun toggleHabitDay(habitId: Long, epochDay: Long, currentlyCompleted: Boolean) {
        if (currentlyCompleted) {
            lifeDao.deleteHabitLog(habitId, epochDay)
        } else {
            lifeDao.upsertHabitLog(
                HabitLogEntity(
                    habitId = habitId,
                    epochDay = epochDay,
                    isCompleted = true
                )
            )
        }
    }

    suspend fun upsertTransaction(tx: FinanceTransactionEntity): Long = lifeDao.upsertTransaction(tx)
    suspend fun deleteTransaction(tx: FinanceTransactionEntity) = lifeDao.deleteTransaction(tx)
    suspend fun upsertAsset(asset: AssetItemEntity): Long = lifeDao.upsertAsset(asset)
    suspend fun deleteAsset(asset: AssetItemEntity) = lifeDao.deleteAsset(asset)
    suspend fun upsertWorkInfo(work: WorkInfoEntity): Long = lifeDao.upsertWorkInfo(work)
    suspend fun deleteWorkInfo(work: WorkInfoEntity) = lifeDao.deleteWorkInfo(work)
    suspend fun upsertVideoDraft(draft: VideoTelegramDraftEntity): Long = lifeDao.upsertVideoDraft(draft)
    suspend fun deleteVideoDraft(draft: VideoTelegramDraftEntity) = lifeDao.deleteVideoDraft(draft)

    // Reminders / To-Do List
    suspend fun upsertReminder(reminder: ReminderEntity): Long = reminderDao.upsert(reminder)
    suspend fun toggleReminderDone(reminder: ReminderEntity) {
        val nextDone = !reminder.isDone
        reminderDao.upsert(
            reminder.copy(
                isDone = nextDone,
                completedAtMillis = if (nextDone) System.currentTimeMillis() else null
            )
        )
    }
    suspend fun deleteReminder(reminder: ReminderEntity) = reminderDao.delete(reminder)

    // Music library & playlists
    suspend fun getAudioTracksOnce(): List<AudioTrackEntity> = musicDao.getTracksOnce()

    suspend fun saveScannedTracks(tracks: List<AudioTrackEntity>) {
        musicDao.clearTracks()
        if (tracks.isNotEmpty()) musicDao.upsertTracks(tracks)
    }

    suspend fun createPlaylist(name: String): Long =
        musicDao.upsertPlaylist(PlaylistEntity(name = name.trim()))

    suspend fun deletePlaylist(playlist: PlaylistEntity) {
        musicDao.clearPlaylistTracks(playlist.id)
        musicDao.deletePlaylist(playlist)
    }

    suspend fun addTrackToPlaylist(playlistId: Long, trackUri: String) {
        val existing = musicDao.getTracksForPlaylistOnce(playlistId)
        if (existing.any { it.trackUri == trackUri }) return
        val nextIndex = (existing.maxOfOrNull { it.orderIndex } ?: -1) + 1
        musicDao.upsertPlaylistTracks(
            listOf(
                PlaylistTrackEntity(
                    playlistId = playlistId,
                    trackUri = trackUri,
                    orderIndex = nextIndex
                )
            )
        )
    }

    suspend fun removePlaylistTrack(id: Long) = musicDao.deletePlaylistTrackById(id)

    suspend fun reorderPlaylistTracks(playlistId: Long, orderedIds: List<Long>) {
        val existing = musicDao.getTracksForPlaylistOnce(playlistId).associateBy { it.id }
        val updated = orderedIds.mapIndexedNotNull { idx, id ->
            existing[id]?.copy(orderIndex = idx)
        }
        if (updated.isNotEmpty()) {
            musicDao.updatePlaylistTracks(updated)
        }
    }

    // Unified Archive chronological feed
    fun observeArchiveTimeline(): Flow<List<ArchiveTimelineItem>> {
        val group1 = combine(focusSessions, projects, ideas) { sessions, proj, ideaList ->
            val items = mutableListOf<ArchiveTimelineItem>()
            sessions.forEach { s ->
                val min = s.durationSeconds / 60
                val sec = s.durationSeconds % 60
                items.add(
                    ArchiveTimelineItem(
                        id = "focus_${s.id}",
                        type = ArchiveItemType.FOCUS,
                        title = "Фокус-сессия · ${min}м ${sec}с",
                        subtitle = if (s.note.isNotBlank()) s.note else "Пресет: ${s.presetId}",
                        timestampMillis = s.startTimeMillis
                    )
                )
            }
            proj.forEach { p ->
                items.add(
                    ArchiveTimelineItem(
                        id = "project_${p.id}",
                        type = ArchiveItemType.PROJECT,
                        title = p.title,
                        subtitle = "${p.category}${if (p.isArchived) " · Завершён" else ""}",
                        timestampMillis = p.createdAtMillis
                    )
                )
            }
            ideaList.forEach { i ->
                val itemTs = if (i.eventEpochDay > 0L) {
                    LocalDate.ofEpochDay(i.eventEpochDay)
                        .atStartOfDay(ZoneId.systemDefault())
                        .toInstant()
                        .toEpochMilli()
                } else {
                    i.createdAtMillis
                }
                items.add(
                    ArchiveTimelineItem(
                        id = "idea_${i.id}",
                        type = ArchiveItemType.IDEA,
                        title = i.title,
                        subtitle = if (i.location.isNotBlank()) "${i.category} · ${i.location}" else i.category,
                        timestampMillis = itemTs
                    )
                )
            }
            items
        }
        val group2 = combine(knowledgeNotes, challenges, books, wishlist) { notes, ch, bks, wish ->
            val items = mutableListOf<ArchiveTimelineItem>()
            notes.forEach { n ->
                items.add(
                    ArchiveTimelineItem(
                        id = "note_${n.id}",
                        type = ArchiveItemType.NOTE,
                        title = n.title,
                        subtitle = "База знаний",
                        timestampMillis = n.updatedAtMillis
                    )
                )
            }
            ch.forEach { c ->
                items.add(
                    ArchiveTimelineItem(
                        id = "challenge_${c.id}",
                        type = ArchiveItemType.CHALLENGE,
                        title = c.title,
                        subtitle = "${c.totalDays} дн · ${c.dailyTarget}",
                        timestampMillis = c.createdAtMillis
                    )
                )
            }
            bks.forEach { b ->
                items.add(
                    ArchiveTimelineItem(
                        id = "book_${b.id}",
                        type = ArchiveItemType.BOOK,
                        title = b.title,
                        subtitle = "${b.author} · ${b.rating}/5",
                        timestampMillis = b.createdAtMillis
                    )
                )
            }
            wish.filter { it.isFulfilled }.forEach { w ->
                items.add(
                    ArchiveTimelineItem(
                        id = "ach_${w.id}",
                        type = ArchiveItemType.ACHIEVEMENT,
                        title = w.title,
                        subtitle = "Исполнено · ${w.type}",
                        timestampMillis = w.fulfilledAtMillis ?: w.createdAtMillis
                    )
                )
            }
            items
        }
        return combine(group1, group2) { a, b ->
            (a + b).sortedByDescending { it.timestampMillis }
        }
    }

    fun daysRemainingText(targetEpochDay: Long?): String {
        if (targetEpochDay == null) return "Без срока"
        val today = LocalDate.now().toEpochDay()
        val diff = ChronoUnit.DAYS.between(LocalDate.ofEpochDay(today), LocalDate.ofEpochDay(targetEpochDay))
        return when {
            diff > 0 -> "Осталось $diff дн."
            diff == 0L -> "Срок сегодня"
            else -> "Просрочено на ${-diff} дн."
        }
    }
}

object DailyThoughtsProvider {
    private val thoughts = listOf(
        "Дисциплина — это решение, которое ты принимаешь один раз, а не каждый день заново.",
        "Главный герой управляет вниманием раньше, чем обстоятельства начнут управлять им.",
        "Маленькое действие сегодня сильнее идеального плана на следующую неделю.",
        "Тишина ума начинается там, где исчезает лишний шум и остаются только приоритеты.",
        "Сложные проекты строятся не рывком, а спокойной серией законченных шагов.",
        "Собирай идеи, проверяй их делом и фиксируй опыт — так формируется собственная система.",
        "Сила привычки в том, что она работает даже в дни без вдохновения.",
        "Точность в мелочах создаёт уверенность на длинной дистанции."
    )

    fun thoughtForDate(date: LocalDate = LocalDate.now()): String {
        val index = Math.floorMod(date.toEpochDay().toInt(), thoughts.size)
        return thoughts[index]
    }

    fun greetingForHour(hour: Int): String = when (hour) {
        in 5..11 -> "Доброе утро"
        in 12..17 -> "Добрый день"
        in 18..22 -> "Добрый вечер"
        else -> "Ночная смена"
    }
}
