package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FocusSessionDao {
    @Query("SELECT * FROM focus_sessions ORDER BY startTimeMillis DESC")
    fun observeAll(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions WHERE epochDay = :epochDay ORDER BY startTimeMillis DESC")
    fun observeByDay(epochDay: Long): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions")
    suspend fun getAllOnce(): List<FocusSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: FocusSessionEntity): Long

    @Query("DELETE FROM focus_sessions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM focus_sessions")
    suspend fun clearAll()
}

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY isArchived ASC, createdAtMillis DESC")
    fun observeProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM project_milestones ORDER BY orderIndex ASC, id ASC")
    fun observeMilestones(): Flow<List<ProjectMilestoneEntity>>

    @Query("SELECT * FROM project_actions ORDER BY isDone ASC, dueEpochDay ASC, id ASC")
    fun observeActions(): Flow<List<ProjectActionEntity>>

    @Query("SELECT * FROM project_notes ORDER BY updatedAtMillis DESC")
    fun observeNotes(): Flow<List<ProjectNoteEntity>>

    @Query("SELECT * FROM project_expenses ORDER BY createdAtMillis DESC")
    fun observeExpenses(): Flow<List<ProjectExpenseEntity>>

    @Query("SELECT * FROM projects")
    suspend fun getProjectsOnce(): List<ProjectEntity>

    @Query("SELECT * FROM project_milestones")
    suspend fun getMilestonesOnce(): List<ProjectMilestoneEntity>

    @Query("SELECT * FROM project_actions")
    suspend fun getActionsOnce(): List<ProjectActionEntity>

    @Query("SELECT * FROM project_notes")
    suspend fun getNotesOnce(): List<ProjectNoteEntity>

    @Query("SELECT * FROM project_expenses")
    suspend fun getExpensesOnce(): List<ProjectExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(project: ProjectEntity): Long

    @Delete
    suspend fun deleteProject(project: ProjectEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMilestone(item: ProjectMilestoneEntity): Long

    @Delete
    suspend fun deleteMilestone(item: ProjectMilestoneEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAction(item: ProjectActionEntity): Long

    @Delete
    suspend fun deleteAction(item: ProjectActionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(item: ProjectNoteEntity): Long

    @Delete
    suspend fun deleteNote(item: ProjectNoteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExpense(item: ProjectExpenseEntity): Long

    @Delete
    suspend fun deleteExpense(item: ProjectExpenseEntity)

    @Query("DELETE FROM projects")
    suspend fun clearAllProjects()
}

@Dao
interface IdeaDao {
    @Query("SELECT * FROM ideas ORDER BY CASE WHEN eventEpochDay > 0 THEN eventEpochDay ELSE createdAtMillis / 86400000 END DESC, createdAtMillis DESC")
    fun observeAll(): Flow<List<IdeaEntity>>

    @Query("SELECT * FROM ideas")
    suspend fun getAllOnce(): List<IdeaEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: IdeaEntity): Long

    @Delete
    suspend fun delete(item: IdeaEntity)

    @Query("UPDATE ideas SET category = :newCategory WHERE category = :oldCategory")
    suspend fun renameCategoryInIdeas(oldCategory: String, newCategory: String)

    @Query("DELETE FROM ideas")
    suspend fun clearAll()
}

@Dao
interface IdeaCategoryDao {
    @Query("SELECT * FROM idea_categories ORDER BY createdAtMillis ASC")
    fun observeAll(): Flow<List<IdeaCategoryEntity>>

    @Query("SELECT * FROM idea_categories")
    suspend fun getAllOnce(): List<IdeaCategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(category: IdeaCategoryEntity): Long

    @Delete
    suspend fun delete(category: IdeaCategoryEntity)

    @Query("DELETE FROM idea_categories")
    suspend fun clearAll()
}

@Dao
interface HealthDao {
    @Query("SELECT * FROM weight_entries ORDER BY recordedAtMillis DESC")
    fun observeWeightEntries(): Flow<List<WeightEntryEntity>>

    @Query("SELECT * FROM weight_entries")
    suspend fun getWeightEntriesOnce(): List<WeightEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWeight(entry: WeightEntryEntity): Long

    @Delete
    suspend fun deleteWeight(entry: WeightEntryEntity)

    @Query("DELETE FROM weight_entries")
    suspend fun clearAll()
}

@Dao
interface KnowledgeDao {
    @Query("SELECT * FROM knowledge_notes ORDER BY updatedAtMillis DESC")
    fun observeAll(): Flow<List<KnowledgeNoteEntity>>

    @Query("SELECT * FROM knowledge_notes")
    suspend fun getAllOnce(): List<KnowledgeNoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(note: KnowledgeNoteEntity): Long

    @Delete
    suspend fun delete(note: KnowledgeNoteEntity)

    @Query("DELETE FROM knowledge_notes")
    suspend fun clearAll()
}

@Dao
interface LibraryWishlistDao {
    @Query("SELECT * FROM books ORDER BY finishedEpochDay DESC, createdAtMillis DESC")
    fun observeBooks(): Flow<List<BookEntity>>

    @Query("SELECT * FROM wishlist_items ORDER BY isFulfilled ASC, createdAtMillis DESC")
    fun observeWishlist(): Flow<List<WishlistItemEntity>>

    @Query("SELECT * FROM books")
    suspend fun getBooksOnce(): List<BookEntity>

    @Query("SELECT * FROM wishlist_items")
    suspend fun getWishlistOnce(): List<WishlistItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBook(book: BookEntity): Long

    @Delete
    suspend fun deleteBook(book: BookEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWishlist(item: WishlistItemEntity): Long

    @Delete
    suspend fun deleteWishlist(item: WishlistItemEntity)

    @Query("DELETE FROM books")
    suspend fun clearAllBooks()

    @Query("DELETE FROM wishlist_items")
    suspend fun clearAllWishlist()
}

@Dao
interface ChallengeDao {
    @Query("SELECT * FROM challenges ORDER BY createdAtMillis DESC")
    fun observeChallenges(): Flow<List<ChallengeEntity>>

    @Query("SELECT * FROM challenge_days ORDER BY epochDay DESC")
    fun observeChallengeDays(): Flow<List<ChallengeDayEntity>>

    @Query("SELECT * FROM challenges")
    suspend fun getChallengesOnce(): List<ChallengeEntity>

    @Query("SELECT * FROM challenge_days")
    suspend fun getChallengeDaysOnce(): List<ChallengeDayEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChallenge(challenge: ChallengeEntity): Long

    @Delete
    suspend fun deleteChallenge(challenge: ChallengeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDay(day: ChallengeDayEntity): Long

    @Query("DELETE FROM challenge_days WHERE challengeId = :challengeId AND epochDay = :epochDay")
    suspend fun deleteDay(challengeId: Long, epochDay: Long)

    @Query("DELETE FROM challenges")
    suspend fun clearAllChallenges()
}

@Dao
interface LifeOpsDao {
    @Query("SELECT * FROM habits ORDER BY createdAtMillis ASC")
    fun observeHabits(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habit_logs ORDER BY epochDay DESC")
    fun observeHabitLogs(): Flow<List<HabitLogEntity>>

    @Query("SELECT * FROM finance_transactions ORDER BY timestampMillis DESC")
    fun observeTransactions(): Flow<List<FinanceTransactionEntity>>

    @Query("SELECT * FROM assets ORDER BY estimatedValue DESC, updatedAtMillis DESC")
    fun observeAssets(): Flow<List<AssetItemEntity>>

    @Query("SELECT * FROM work_info ORDER BY updatedAtMillis DESC")
    fun observeWorkInfo(): Flow<List<WorkInfoEntity>>

    @Query("SELECT * FROM video_telegram_drafts ORDER BY recordedAtMillis DESC")
    fun observeVideoDrafts(): Flow<List<VideoTelegramDraftEntity>>

    @Query("SELECT * FROM habits")
    suspend fun getHabitsOnce(): List<HabitEntity>

    @Query("SELECT * FROM habit_logs")
    suspend fun getHabitLogsOnce(): List<HabitLogEntity>

    @Query("SELECT * FROM finance_transactions")
    suspend fun getTransactionsOnce(): List<FinanceTransactionEntity>

    @Query("SELECT * FROM assets")
    suspend fun getAssetsOnce(): List<AssetItemEntity>

    @Query("SELECT * FROM work_info")
    suspend fun getWorkInfoOnce(): List<WorkInfoEntity>

    @Query("SELECT * FROM video_telegram_drafts")
    suspend fun getVideoDraftsOnce(): List<VideoTelegramDraftEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHabit(habit: HabitEntity): Long

    @Delete
    suspend fun deleteHabit(habit: HabitEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHabitLog(log: HabitLogEntity): Long

    @Query("DELETE FROM habit_logs WHERE habitId = :habitId AND epochDay = :epochDay")
    suspend fun deleteHabitLog(habitId: Long, epochDay: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransaction(tx: FinanceTransactionEntity): Long

    @Delete
    suspend fun deleteTransaction(tx: FinanceTransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAsset(asset: AssetItemEntity): Long

    @Delete
    suspend fun deleteAsset(asset: AssetItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkInfo(work: WorkInfoEntity): Long

    @Delete
    suspend fun deleteWorkInfo(work: WorkInfoEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVideoDraft(draft: VideoTelegramDraftEntity): Long

    @Delete
    suspend fun deleteVideoDraft(draft: VideoTelegramDraftEntity)

    @Query("DELETE FROM habits")
    suspend fun clearAllHabits()

    @Query("DELETE FROM finance_transactions")
    suspend fun clearAllTransactions()

    @Query("DELETE FROM assets")
    suspend fun clearAllAssets()

    @Query("DELETE FROM work_info")
    suspend fun clearAllWorkInfo()

    @Query("DELETE FROM video_telegram_drafts")
    suspend fun clearAllVideoDrafts()
}

@Dao
interface MusicDao {
    @Query("SELECT * FROM audio_tracks ORDER BY title COLLATE NOCASE ASC")
    fun observeTracks(): Flow<List<AudioTrackEntity>>

    @Query("SELECT * FROM audio_tracks ORDER BY title COLLATE NOCASE ASC")
    suspend fun getTracksOnce(): List<AudioTrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTracks(tracks: List<AudioTrackEntity>)

    @Query("DELETE FROM audio_tracks")
    suspend fun clearTracks()

    @Query("SELECT * FROM playlists ORDER BY createdAtMillis ASC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists ORDER BY createdAtMillis ASC")
    suspend fun getPlaylistsOnce(): List<PlaylistEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylist(playlist: PlaylistEntity): Long

    @Delete
    suspend fun deletePlaylist(playlist: PlaylistEntity)

    @Query("SELECT * FROM playlist_tracks ORDER BY orderIndex ASC, id ASC")
    fun observePlaylistTracks(): Flow<List<PlaylistTrackEntity>>

    @Query("SELECT * FROM playlist_tracks ORDER BY playlistId ASC, orderIndex ASC, id ASC")
    suspend fun getAllPlaylistTracksOnce(): List<PlaylistTrackEntity>

    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY orderIndex ASC, id ASC")
    suspend fun getTracksForPlaylistOnce(playlistId: Long): List<PlaylistTrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylistTracks(items: List<PlaylistTrackEntity>)

    @Query("DELETE FROM playlist_tracks WHERE id = :id")
    suspend fun deletePlaylistTrackById(id: Long)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun clearPlaylistTracks(playlistId: Long)

    @Query("DELETE FROM playlists")
    suspend fun clearAllPlaylists()

    @Query("DELETE FROM playlist_tracks")
    suspend fun clearAllPlaylistTracks()

    @Update
    suspend fun updatePlaylistTracks(items: List<PlaylistTrackEntity>)
}

@Dao
interface WhatIfDao {
    @Query("SELECT * FROM what_if_scenarios ORDER BY updatedAtMillis DESC, id DESC")
    fun observeScenarios(): Flow<List<WhatIfScenarioEntity>>

    @Query("SELECT * FROM what_if_branches ORDER BY startMonth ASC, id ASC")
    fun observeBranches(): Flow<List<WhatIfBranchEntity>>

    @Query("SELECT * FROM what_if_scenarios")
    suspend fun getScenariosOnce(): List<WhatIfScenarioEntity>

    @Query("SELECT * FROM what_if_branches")
    suspend fun getBranchesOnce(): List<WhatIfBranchEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertScenario(scenario: WhatIfScenarioEntity): Long

    @Delete
    suspend fun deleteScenario(scenario: WhatIfScenarioEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBranch(branch: WhatIfBranchEntity): Long

    @Delete
    suspend fun deleteBranch(branch: WhatIfBranchEntity)

    @Query("DELETE FROM what_if_scenarios")
    suspend fun clearAllScenarios()

    @Query("DELETE FROM what_if_branches")
    suspend fun clearAllBranches()
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY isDone ASC, priority DESC, CASE WHEN dueEpochDay IS NULL THEN 999999999 ELSE dueEpochDay END ASC, createdAtMillis DESC")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders")
    suspend fun getAllOnce(): List<ReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(reminder: ReminderEntity): Long

    @Delete
    suspend fun delete(reminder: ReminderEntity)

    @Query("DELETE FROM reminders")
    suspend fun clearAll()
}
