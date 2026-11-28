package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val durationSeconds: Long,
    val epochDay: Long,
    val presetId: String,
    val note: String = ""
)

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val category: String = "Основной",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val targetEpochDay: Long? = null,
    val budgetNeeded: Double = 0.0,
    val budgetInvested: Double = 0.0,
    val currency: String = "RUB",
    val isArchived: Boolean = false
)

@Entity(
    tableName = "project_milestones",
    foreignKeys = [ForeignKey(
        entity = ProjectEntity::class,
        parentColumns = ["id"],
        childColumns = ["projectId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("projectId")]
)
data class ProjectMilestoneEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val title: String,
    val isDone: Boolean = false,
    val orderIndex: Int = 0
)

@Entity(
    tableName = "project_actions",
    foreignKeys = [ForeignKey(
        entity = ProjectEntity::class,
        parentColumns = ["id"],
        childColumns = ["projectId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("projectId")]
)
data class ProjectActionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val title: String,
    val dueEpochDay: Long? = null,
    val isDone: Boolean = false
)

@Entity(
    tableName = "project_notes",
    foreignKeys = [ForeignKey(
        entity = ProjectEntity::class,
        parentColumns = ["id"],
        childColumns = ["projectId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("projectId")]
)
data class ProjectNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val title: String,
    val content: String,
    val materialLink: String = "",
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "project_expenses",
    foreignKeys = [ForeignKey(
        entity = ProjectEntity::class,
        parentColumns = ["id"],
        childColumns = ["projectId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("projectId")]
)
data class ProjectExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val title: String,
    val amount: Double,
    val category: String = "Материалы",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "ideas")
data class IdeaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String = "",
    val category: String = "Важные события",
    val imageUri: String? = null,
    val linkUrl: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val eventEpochDay: Long = 0L,
    val photoPathsJson: String = "[]",
    val location: String = "",
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "knowledge_notes")
data class KnowledgeNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val content: String,
    val sources: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val author: String,
    val rating: Int = 5,
    val finishedEpochDay: Long,
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "wishlist_items")
data class WishlistItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val type: String,
    val notes: String = "",
    val isFulfilled: Boolean = false,
    val fulfilledAtMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "challenges")
data class ChallengeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val totalDays: Int = 30,
    val dailyTarget: String = "",
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "challenge_days",
    foreignKeys = [ForeignKey(
        entity = ChallengeEntity::class,
        parentColumns = ["id"],
        childColumns = ["challengeId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index(value = ["challengeId", "epochDay"], unique = true)]
)
data class ChallengeDayEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val challengeId: Long,
    val epochDay: Long,
    val isCompleted: Boolean = true,
    val note: String = ""
)

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String = "Дисциплина",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "habit_logs",
    foreignKeys = [ForeignKey(
        entity = HabitEntity::class,
        parentColumns = ["id"],
        childColumns = ["habitId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index(value = ["habitId", "epochDay"], unique = true)]
)
data class HabitLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: Long,
    val epochDay: Long,
    val isCompleted: Boolean = true
)

@Entity(tableName = "finance_transactions")
data class FinanceTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val amount: Double,
    val currency: String = "RUB",
    val isIncome: Boolean = false,
    val category: String = "Еда",
    val note: String = "",
    val timestampMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "assets")
data class AssetItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: String = "Техника",
    val estimatedValue: Double = 0.0,
    val currency: String = "RUB",
    val note: String = "",
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "work_info")
data class WorkInfoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workplace: String,
    val roleFormat: String,
    val scheduleText: String,
    val note: String = "",
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "video_telegram_drafts")
data class VideoTelegramDraftEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val recordedAtMillis: Long = System.currentTimeMillis(),
    val notes: String = "",
    val isSent: Boolean = false
)

@Entity(tableName = "audio_tracks")
data class AudioTrackEntity(
    @PrimaryKey val uri: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val artCachePath: String? = null,
    val addedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_tracks",
    foreignKeys = [ForeignKey(
        entity = PlaylistEntity::class,
        parentColumns = ["id"],
        childColumns = ["playlistId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("playlistId"), Index("trackUri")]
)
data class PlaylistTrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val playlistId: Long,
    val trackUri: String,
    val orderIndex: Int
)

@Entity(tableName = "weight_entries")
data class WeightEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val weightKg: Double,
    val recordedAtMillis: Long = System.currentTimeMillis(),
    val note: String = ""
)

@Entity(tableName = "idea_categories")
data class IdeaCategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "what_if_scenarios")
data class WhatIfScenarioEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val horizonMonths: Int = 12,
    val initialMoney: Double = 0.0,
    val baselineMonthlyMoneyDelta: Double = 0.0,
    val freeTimeHoursPerWeek: Double = 24.0,
    val baselineEnergyPercent: Int = 70,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "what_if_branches",
    foreignKeys = [ForeignKey(
        entity = WhatIfScenarioEntity::class,
        parentColumns = ["id"],
        childColumns = ["scenarioId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("scenarioId")]
)
data class WhatIfBranchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val scenarioId: Long,
    val title: String,
    val notes: String = "",
    val isEnabled: Boolean = true,
    val startMonth: Int = 1,
    val durationMonths: Int = 6,
    val oneTimeMoneyDelta: Double = 0.0,
    val monthlyMoneyDelta: Double = 0.0,
    val weeklyTimeHoursDelta: Double = 0.0,
    val energyDeltaPercent: Int = 0,
    val dependsOnBranchId: Long? = null,
    val requiredMinMoney: Double? = null
)

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val notes: String = "",
    val dueEpochDay: Long? = null,
    val priority: Int = 1, // 0 = Низкий, 1 = Обычный, 2 = Высокий
    val isDone: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val completedAtMillis: Long? = null
)
