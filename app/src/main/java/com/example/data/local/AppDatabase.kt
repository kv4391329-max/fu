package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        FocusSessionEntity::class,
        ProjectEntity::class,
        ProjectMilestoneEntity::class,
        ProjectActionEntity::class,
        ProjectNoteEntity::class,
        ProjectExpenseEntity::class,
        IdeaEntity::class,
        IdeaCategoryEntity::class,
        KnowledgeNoteEntity::class,
        BookEntity::class,
        WishlistItemEntity::class,
        ChallengeEntity::class,
        ChallengeDayEntity::class,
        HabitEntity::class,
        HabitLogEntity::class,
        FinanceTransactionEntity::class,
        AssetItemEntity::class,
        WorkInfoEntity::class,
        VideoTelegramDraftEntity::class,
        AudioTrackEntity::class,
        PlaylistEntity::class,
        PlaylistTrackEntity::class,
        WeightEntryEntity::class,
        WhatIfScenarioEntity::class,
        WhatIfBranchEntity::class,
        ReminderEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun projectDao(): ProjectDao
    abstract fun ideaDao(): IdeaDao
    abstract fun ideaCategoryDao(): IdeaCategoryDao
    abstract fun healthDao(): HealthDao
    abstract fun knowledgeDao(): KnowledgeDao
    abstract fun libraryWishlistDao(): LibraryWishlistDao
    abstract fun challengeDao(): ChallengeDao
    abstract fun lifeOpsDao(): LifeOpsDao
    abstract fun musicDao(): MusicDao
    abstract fun whatIfDao(): WhatIfDao
    abstract fun reminderDao(): ReminderDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `weight_entries` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `weightKg` REAL NOT NULL, `recordedAtMillis` INTEGER NOT NULL, `note` TEXT NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `idea_categories` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL)"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `ideas` ADD COLUMN `eventEpochDay` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE `ideas` SET `eventEpochDay` = CAST(`createdAtMillis` / 86400000 AS INTEGER) WHERE `eventEpochDay` = 0 AND `createdAtMillis` > 0")
                db.execSQL("ALTER TABLE `ideas` ADD COLUMN `photoPathsJson` TEXT NOT NULL DEFAULT '[]'")
                db.execSQL(
                    """UPDATE `ideas` SET `photoPathsJson` = ('["' || replace(replace(`imageUri`, '\', '\\'), '"', '\"') || '"]') WHERE `imageUri` IS NOT NULL AND `imageUri` != '' AND `photoPathsJson` = '[]'"""
                )
                db.execSQL("ALTER TABLE `ideas` ADD COLUMN `location` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `ideas` ADD COLUMN `updatedAtMillis` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE `ideas` SET `updatedAtMillis` = `createdAtMillis` WHERE `updatedAtMillis` = 0")

                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `what_if_scenarios` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `description` TEXT NOT NULL, `horizonMonths` INTEGER NOT NULL, `initialMoney` REAL NOT NULL, `baselineMonthlyMoneyDelta` REAL NOT NULL, `freeTimeHoursPerWeek` REAL NOT NULL, `baselineEnergyPercent` INTEGER NOT NULL, `createdAtMillis` INTEGER NOT NULL, `updatedAtMillis` INTEGER NOT NULL)"""
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `what_if_branches` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `scenarioId` INTEGER NOT NULL, `title` TEXT NOT NULL, `notes` TEXT NOT NULL, `isEnabled` INTEGER NOT NULL, `startMonth` INTEGER NOT NULL, `durationMonths` INTEGER NOT NULL, `oneTimeMoneyDelta` REAL NOT NULL, `monthlyMoneyDelta` REAL NOT NULL, `weeklyTimeHoursDelta` REAL NOT NULL, `energyDeltaPercent` INTEGER NOT NULL, `dependsOnBranchId` INTEGER, `requiredMinMoney` REAL, FOREIGN KEY(`scenarioId`) REFERENCES `what_if_scenarios`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"""
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_what_if_branches_scenarioId` ON `what_if_branches` (`scenarioId`)"
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `reminders` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `notes` TEXT NOT NULL, `dueEpochDay` INTEGER, `priority` INTEGER NOT NULL, `isDone` INTEGER NOT NULL, `createdAtMillis` INTEGER NOT NULL, `completedAtMillis` INTEGER)"""
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "main_character.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
