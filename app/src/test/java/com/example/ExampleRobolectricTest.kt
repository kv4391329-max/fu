package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.ChallengeDayEntity
import com.example.data.local.FocusSessionEntity
import com.example.data.local.IdeaCategoryEntity
import com.example.data.local.IdeaEntity
import com.example.data.local.KnowledgeNoteEntity
import com.example.data.local.WeightEntryEntity
import com.example.data.repository.CommandCenterRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

    @Test
    fun appNameMatchesMainCharacter() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Main Character", appName)
    }

    @Test
    fun knowledgeGraphComputesWikilinksAndBacklinks() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = CommandCenterRepository(db)

        val n1 = KnowledgeNoteEntity(id = 1L, title = "Focus", content = "Link to [[Deep Work]] and [[Habits]]")
        val n2 = KnowledgeNoteEntity(id = 2L, title = "Deep Work", content = "Core system")
        val n3 = KnowledgeNoteEntity(id = 3L, title = "Habits", content = "Daily loop referencing [[Focus]]")

        val graph = repo.buildKnowledgeGraph(listOf(n1, n2, n3))
        assertEquals(2, graph.outgoingLinks[1L]?.size)
        assertEquals(1, graph.backlinks[2L]?.size)
        assertEquals("Focus", graph.backlinks[2L]?.first()?.title)
        assertEquals(1, graph.backlinks[1L]?.size)
        db.close()
    }

    @Test
    fun focusStatsAndChallengeStreakCalculateRealData() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = CommandCenterRepository(db)
        val today = LocalDate.now().toEpochDay()

        val sessions = listOf(
            FocusSessionEntity(1L, 1000L, 160000L, 600L, today, "graphite_lavender"),
            FocusSessionEntity(2L, 2000L, 120000L, 300L, today - 1, "aurora")
        )
        val stats = repo.computeFocusStats(sessions)
        assertEquals(600L, stats.todaySeconds)
        assertEquals(900L, stats.totalSeconds)
        assertEquals(2, stats.currentStreakDays)

        val chDays = listOf(
            ChallengeDayEntity(1L, 10L, today, true),
            ChallengeDayEntity(2L, 10L, today - 1, true),
            ChallengeDayEntity(3L, 10L, today - 2, true)
        )
        assertEquals(3, repo.calculateChallengeStreak(chDays, 10L))
        assertTrue(stats.last7DaysMinutes.size == 7)
        db.close()
    }

    @Test
    fun weightEntriesAndIdeaCategoryRenamePersistCorrectly() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = CommandCenterRepository(db)

        repo.upsertWeightEntry(WeightEntryEntity(weightKg = 78.4, recordedAtMillis = 1000L, note = "Утро"))
        repo.upsertWeightEntry(WeightEntryEntity(weightKg = 77.9, recordedAtMillis = 2000L, note = "После тренировки"))
        val weights = repo.weightEntries.first()
        assertEquals(2, weights.size)
        assertEquals(77.9, weights.first().weightKg, 0.01)

        val catId = repo.upsertIdeaCategory(IdeaCategoryEntity(name = "Спорт"))
        repo.upsertIdea(IdeaEntity(title = "План бега", body = "10 км", category = "Спорт"))
        val cat = repo.ideaCategories.first().first { it.id == catId }
        repo.renameIdeaCategory(cat, "Марафон")

        val updatedCats = repo.ideaCategories.first()
        val updatedIdeas = repo.ideas.first()
        assertEquals("Марафон", updatedCats.first().name)
        assertEquals("Марафон", updatedIdeas.first().category)

        repo.deleteIdeaCategory(updatedCats.first())
        assertEquals("Без категории", repo.ideas.first().first().category)
        db.close()
    }

    @Test
    fun playlistBackupRestoreAndDeXDetectionWorkCorrectly() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefs = com.example.data.preferences.UserPreferencesRepository(context)
        val repo = CommandCenterRepository(db)
        val backup = com.example.data.backup.BackupManager(context, db, prefs)

        val plId = repo.createPlaylist("Deep Focus Mix")
        repo.addTrackToPlaylist(plId, "content://media/external/audio/media/42")
        prefs.updateFocusSettings(
            com.example.core.model.FocusSettings(
                dailyGoalMinutes = 120,
                stopOnMinimize = false,
                gradientBrightness = 0.45f
            )
        )

        val snapshot = backup.buildFullJsonSnapshot()
        assertEquals(1, snapshot.getJSONArray("playlists").length())
        assertEquals(1, snapshot.getJSONArray("playlistTracks").length())

        db.musicDao().clearAllPlaylistTracks()
        db.musicDao().clearAllPlaylists()
        assertTrue(db.musicDao().getPlaylistsOnce().isEmpty())

        backup.restoreFromJson(snapshot)
        val restoredPlaylists = db.musicDao().getPlaylistsOnce()
        val restoredTracks = db.musicDao().getAllPlaylistTracksOnce()
        assertEquals(1, restoredPlaylists.size)
        assertEquals("Deep Focus Mix", restoredPlaylists.first().name)
        assertEquals(1, restoredTracks.size)
        assertEquals("content://media/external/audio/media/42", restoredTracks.first().trackUri)

        val deskConfig = android.content.res.Configuration(context.resources.configuration).apply {
            uiMode = (uiMode and android.content.res.Configuration.UI_MODE_TYPE_MASK.inv()) or
                android.content.res.Configuration.UI_MODE_TYPE_DESK
        }
        assertTrue(com.example.core.system.DeXModeDetector.isDeXConfiguration(deskConfig, null))
        assertEquals(0.15f, com.example.core.model.FocusSettings().gradientBrightness, 0.001f)

        val wideNormalConfig = android.content.res.Configuration(context.resources.configuration).apply {
            screenWidthDp = 400
            uiMode = (uiMode and android.content.res.Configuration.UI_MODE_TYPE_MASK.inv()) or
                android.content.res.Configuration.UI_MODE_TYPE_NORMAL
        }
        assertEquals(false, com.example.core.system.DeXModeDetector.isDeXConfiguration(wideNormalConfig, null))

        prefs.updateAtmosphere(
            com.example.core.model.AtmosphereConfig(
                forceDeXMode = true,
                musicGradientSharpness = 0.92f,
                musicAudioReactivity = 1.25f,
                graphSpacePhysicsEnabled = false
            )
        )
        prefs.updateFocusSettings(
            com.example.core.model.FocusSettings(
                dailyGoalMinutes = 120,
                stopOnMinimize = false,
                gradientBrightness = 0.45f,
                focusFlashBoostPercent = 140
            )
        )
        val snapWithDeX = backup.buildFullJsonSnapshot()
        val prefJson = snapWithDeX.getJSONObject("preferences")
        assertTrue(prefJson.getBoolean("atm_force_dex_mode"))
        assertEquals(0.92, prefJson.getDouble("atm_music_gradient_sharpness"), 0.01)
        assertEquals(false, prefJson.getBoolean("atm_graph_space_physics"))
        assertEquals(140, prefJson.getInt("focus_flash_boost_percent"))
        assertEquals(50, com.example.core.model.FocusSettings().focusFlashBoostPercent)
        db.close()
    }

    @Test
    fun migration3To4CreatesRemindersAndBackupRestoresReminders() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_3_4.db"
        context.deleteDatabase(dbName)

        val config = androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(3) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) = Unit
                override fun onUpgrade(
                    db: androidx.sqlite.db.SupportSQLiteDatabase,
                    oldVersion: Int,
                    newVersion: Int
                ) = Unit
            })
            .build()

        val helper = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory().create(config)
        val rawDb = helper.writableDatabase
        AppDatabase.MIGRATION_3_4.migrate(rawDb)
        rawDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='reminders'").use { c ->
            assertEquals(1, c.count)
        }
        rawDb.close()
        helper.close()
        context.deleteDatabase(dbName)

        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefs = com.example.data.preferences.UserPreferencesRepository(context)
        val repo = CommandCenterRepository(db)
        val backup = com.example.data.backup.BackupManager(context, db, prefs)

        repo.upsertReminder(
            com.example.data.local.ReminderEntity(
                title = "Сдать отчёт",
                notes = "Финальная проверка",
                dueEpochDay = LocalDate.now().toEpochDay(),
                priority = 2,
                isDone = false
            )
        )
        val snapshot = backup.buildFullJsonSnapshot()
        assertEquals(1, snapshot.getJSONArray("reminders").length())
        db.reminderDao().clearAll()
        assertTrue(db.reminderDao().getAllOnce().isEmpty())

        backup.restoreFromJson(snapshot)
        val restored = db.reminderDao().getAllOnce()
        assertEquals(1, restored.size)
        assertEquals("Сдать отчёт", restored.first().title)
        assertEquals(2, restored.first().priority)

        val aiSnapshot = com.example.core.ai.AiContextBuilder.build(
            profile = com.example.core.model.UserProfile(name = "Вова"),
            focusSettings = com.example.core.model.FocusSettings(),
            focusStats = com.example.data.repository.FocusProgressStats(todaySeconds = 1800L),
            projects = emptyList(),
            milestones = emptyList(),
            actions = emptyList(),
            reminders = restored,
            transactions = listOf(
                com.example.data.local.FinanceTransactionEntity(
                    title = "Фриланс",
                    amount = 25000.0,
                    currency = "RUB",
                    isIncome = true,
                    category = "Проекты"
                )
            ),
            challenges = emptyList(),
            challengeDays = emptyList(),
            weightEntries = emptyList(),
            ideas = emptyList(),
            knowledgeNotes = emptyList(),
            books = emptyList(),
            wishlist = emptyList(),
            whatIfScenarios = emptyList()
        )
        assertTrue(aiSnapshot.promptContext.contains("Сдать отчёт"))
        assertTrue(aiSnapshot.promptContext.contains("25000"))
        assertEquals(1, aiSnapshot.pendingRemindersCount)
        assertEquals(30, aiSnapshot.focusMinutesToday)
        db.close()
    }

    @Test
    fun migration2To3PreservesTimelineIdeasAndCreatesWhatIfTables() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_2_3.db"
        context.deleteDatabase(dbName)

        // Create v2 SQLite database directly using SupportSQLiteOpenHelper
        val config = androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(2) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `ideas` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `title` TEXT NOT NULL,
                            `body` TEXT NOT NULL,
                            `category` TEXT NOT NULL,
                            `imageUri` TEXT,
                            `linkUrl` TEXT NOT NULL,
                            `createdAtMillis` INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                }

                override fun onUpgrade(
                    db: androidx.sqlite.db.SupportSQLiteDatabase,
                    oldVersion: Int,
                    newVersion: Int
                ) = Unit
            })
            .build()

        val helper = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory().create(config)
        val rawDb = helper.writableDatabase
        val sampleMillis = 20_000L * 86_400_000L + 3600_000L
        rawDb.execSQL(
            "INSERT INTO ideas (id, title, body, category, imageUri, linkUrl, createdAtMillis) VALUES (1, 'Старт', 'Описание', 'Достижения', 'file:///data/user/0/com.example/files/idea_images/p1.jpg', 'https://example.com', ?)",
            arrayOf(sampleMillis)
        )
        AppDatabase.MIGRATION_2_3.migrate(rawDb)

        rawDb.query("SELECT title, eventEpochDay, photoPathsJson, location FROM ideas WHERE id = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Старт", c.getString(0))
            assertEquals(20_000L, c.getLong(1))
            assertTrue(c.getString(2).contains("p1.jpg"))
            assertEquals("", c.getString(3))
        }
        rawDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name IN ('what_if_scenarios', 'what_if_branches')").use { c ->
            assertEquals(2, c.count)
        }
        rawDb.close()
        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun timelinePhotoAndWhatIfBackupRestoreIsLossless() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefs = com.example.data.preferences.UserPreferencesRepository(context)
        val repo = CommandCenterRepository(db)
        val backup = com.example.data.backup.BackupManager(context, db, prefs)

        // Create a real local photo file in timeline_photos/
        val photoDir = java.io.File(context.filesDir, "timeline_photos").apply { mkdirs() }
        val photoFile = java.io.File(photoDir, "tl_test_photo.jpg")
        val originalBytes = byteArrayOf(10, 20, 30, 40, 50, 60)
        photoFile.writeBytes(originalBytes)

        val relRef = "timeline_photos/tl_test_photo.jpg"
        repo.upsertIdea(
            IdeaEntity(
                title = "Переезд в новый город",
                body = "Первый вечер",
                category = "Переезды",
                imageUri = relRef,
                photoPathsJson = com.example.data.local.LocalMediaStorage.encodePhotoRefs(listOf(relRef)),
                location = "Казань",
                eventEpochDay = 20_100L
            )
        )

        val scId = repo.upsertWhatIfScenario(
            com.example.data.local.WhatIfScenarioEntity(
                title = "Запуск продукта",
                horizonMonths = 6,
                initialMoney = 100_000.0,
                baselineMonthlyMoneyDelta = 20_000.0,
                freeTimeHoursPerWeek = 25.0,
                baselineEnergyPercent = 75
            )
        )
        repo.upsertWhatIfBranch(
            com.example.data.local.WhatIfBranchEntity(
                scenarioId = scId,
                title = "Покупка техники",
                startMonth = 1,
                durationMonths = 2,
                oneTimeMoneyDelta = -50_000.0,
                monthlyMoneyDelta = 15_000.0
            )
        )

        val snapshot = backup.buildFullJsonSnapshot(includePhotoBase64 = true)
        assertTrue(snapshot.has("mediaFiles"))

        // Wipe local photo and DB tables completely
        photoFile.delete()
        assertEquals(false, photoFile.exists())
        db.ideaDao().clearAll()
        db.whatIfDao().clearAllScenarios()

        backup.restoreFromJson(snapshot)

        assertTrue(photoFile.exists())
        assertTrue(photoFile.readBytes().contentEquals(originalBytes))
        val restoredIdea = db.ideaDao().getAllOnce().first()
        assertEquals("Переезд в новый город", restoredIdea.title)
        assertEquals("Казань", restoredIdea.location)
        assertEquals(20_100L, restoredIdea.eventEpochDay)
        val restoredScenarios = db.whatIfDao().getScenariosOnce()
        val restoredBranches = db.whatIfDao().getBranchesOnce()
        assertEquals(1, restoredScenarios.size)
        assertEquals("Запуск продукта", restoredScenarios.first().title)
        assertEquals(1, restoredBranches.size)
        photoFile.delete()
        db.close()
    }

    @Test
    fun whatIfSimulatorComputesTrajectoryWarningsAndDependencies() {
        val scenario = com.example.data.local.WhatIfScenarioEntity(
            id = 1L,
            title = "Тест пути",
            horizonMonths = 6,
            initialMoney = 50_000.0,
            baselineMonthlyMoneyDelta = 10_000.0,
            freeTimeHoursPerWeek = 20.0,
            baselineEnergyPercent = 65
        )
        val branchA = com.example.data.local.WhatIfBranchEntity(
            id = 10L,
            scenarioId = 1L,
            title = "Курс обучения",
            isEnabled = true,
            startMonth = 1,
            durationMonths = 2,
            oneTimeMoneyDelta = -70_000.0,
            monthlyMoneyDelta = 0.0,
            weeklyTimeHoursDelta = -22.0,
            energyDeltaPercent = -50
        )
        val branchBBlocked = com.example.data.local.WhatIfBranchEntity(
            id = 11L,
            scenarioId = 1L,
            title = "Премиум проект",
            isEnabled = true,
            startMonth = 3,
            durationMonths = 3,
            oneTimeMoneyDelta = 0.0,
            monthlyMoneyDelta = 50_000.0,
            dependsOnBranchId = 10L,
            requiredMinMoney = 500_000.0
        )

        val result = com.example.feature.whatif.WhatIfSimulatorEngine.simulate(
            scenario = scenario,
            branches = listOf(branchA, branchBBlocked)
        )

        // Baseline final: 50_000 + 6 * 10_000 = 110_000
        assertEquals(110_000.0, result.baselineFinalMoney, 0.01)
        // Scenario final: 50_000 - 70_000 (oneTime branchA) + 6 * 10_000 = 40_000 (branchB blocked by minMoney 500k)
        assertEquals(40_000.0, result.finalMoney, 0.01)
        assertTrue(result.branchStatuses[11L]?.isBlocked == true)
        assertTrue(result.warnings.any { it.type == com.example.feature.whatif.WhatIfRiskType.CASH_DEFICIT })
        assertTrue(result.warnings.any { it.type == com.example.feature.whatif.WhatIfRiskType.TIME_OVERLOAD })
        assertTrue(result.warnings.any { it.type == com.example.feature.whatif.WhatIfRiskType.ENERGY_BURNOUT })
        assertTrue(result.warnings.any { it.type == com.example.feature.whatif.WhatIfRiskType.BLOCKED_BRANCH })

        val scenarioB = scenario.copy(id = 2L, initialMoney = 120_000.0)
        val cmp = com.example.feature.whatif.WhatIfSimulatorEngine.compareScenarios(
            scenario, emptyList(),
            scenarioB, emptyList()
        )
        assertEquals(70_000.0, cmp.finalMoneyDiffBMinusA, 0.01)
    }

    @Test
    fun evaluateBetaAccessEnforcesUidActiveAndExpiry() {
        val now = 1_750_000_000_000L
        val uid = "tester_uid_123"
        val email = "tester@example.com"

        val granted = com.example.core.auth.evaluateBetaAccess(
            authUid = uid,
            email = email,
            parsed = com.example.core.auth.BetaAccessParsedDoc(
                docId = uid,
                exists = true,
                docUid = uid,
                active = true,
                expiresAtMillis = now + 3_600_000L
            ),
            nowMillis = now
        )
        assertTrue(granted is com.example.core.auth.BetaAccessStatus.Granted)

        val grantedManualConsoleDoc = com.example.core.auth.evaluateBetaAccess(
            authUid = uid,
            email = email,
            parsed = com.example.core.auth.BetaAccessParsedDoc(
                docId = uid,
                exists = true,
                docUid = null,
                active = true,
                expiresAtMillis = now + 1_000L
            ),
            nowMillis = now
        )
        assertTrue(grantedManualConsoleDoc is com.example.core.auth.BetaAccessStatus.Granted)

        val blockedInactive = com.example.core.auth.evaluateBetaAccess(
            authUid = uid,
            email = email,
            parsed = com.example.core.auth.BetaAccessParsedDoc(
                docId = uid,
                exists = true,
                docUid = uid,
                active = false,
                expiresAtMillis = now + 3_600_000L,
                reason = "Доступ отозван"
            ),
            nowMillis = now
        )
        assertTrue(blockedInactive is com.example.core.auth.BetaAccessStatus.Blocked)
        assertEquals("Доступ отозван", (blockedInactive as com.example.core.auth.BetaAccessStatus.Blocked).reason)

        val blockedUidMismatch = com.example.core.auth.evaluateBetaAccess(
            authUid = uid,
            email = email,
            parsed = com.example.core.auth.BetaAccessParsedDoc(
                docId = uid,
                exists = true,
                docUid = "another_uid",
                active = true,
                expiresAtMillis = now + 3_600_000L
            ),
            nowMillis = now
        )
        assertTrue(blockedUidMismatch is com.example.core.auth.BetaAccessStatus.Blocked)

        val expired = com.example.core.auth.evaluateBetaAccess(
            authUid = uid,
            email = email,
            parsed = com.example.core.auth.BetaAccessParsedDoc(
                docId = uid,
                exists = true,
                docUid = uid,
                active = true,
                expiresAtMillis = now - 1L
            ),
            nowMillis = now
        )
        assertTrue(expired is com.example.core.auth.BetaAccessStatus.Expired)

        val expiredMissingTimestamp = com.example.core.auth.evaluateBetaAccess(
            authUid = uid,
            email = email,
            parsed = com.example.core.auth.BetaAccessParsedDoc(
                docId = uid,
                exists = true,
                docUid = uid,
                active = true,
                expiresAtMillis = null
            ),
            nowMillis = now
        )
        assertTrue(expiredMissingTimestamp is com.example.core.auth.BetaAccessStatus.Expired)

        val noAccess = com.example.core.auth.evaluateBetaAccess(
            authUid = uid,
            email = email,
            parsed = com.example.core.auth.BetaAccessParsedDoc(
                docId = uid,
                exists = false
            ),
            nowMillis = now
        )
        assertTrue(noAccess is com.example.core.auth.BetaAccessStatus.NoAccess)

        val unauthenticated = com.example.core.auth.evaluateBetaAccess(
            authUid = " ",
            email = null,
            parsed = com.example.core.auth.BetaAccessParsedDoc(
                docId = uid,
                exists = true,
                active = true,
                expiresAtMillis = now + 1_000L
            ),
            nowMillis = now
        )
        assertTrue(unauthenticated is com.example.core.auth.BetaAccessStatus.Unauthenticated)
    }

    @Test
    fun evaluateBetaAccessSupportsEmailInvitesAndUidBlockOverride() {
        val now = 1_750_000_000_000L
        val uid = "tester_uid_999"
        val email = "Friend@Gmail.com"

        val grantedByInvite = com.example.core.auth.evaluateBetaAccess(
            authUid = uid,
            email = email,
            parsed = com.example.core.auth.BetaAccessParsedDoc(docId = uid, exists = false),
            nowMillis = now,
            inviteParsed = com.example.core.auth.BetaAccessParsedDoc(
                docId = "friend@gmail.com",
                exists = true,
                docEmail = "friend@gmail.com",
                active = true,
                expiresAtMillis = now + 60_000L
            )
        )
        assertTrue(grantedByInvite is com.example.core.auth.BetaAccessStatus.Granted)

        val blockedByUidOverride = com.example.core.auth.evaluateBetaAccess(
            authUid = uid,
            email = email,
            parsed = com.example.core.auth.BetaAccessParsedDoc(
                docId = uid,
                exists = true,
                docUid = uid,
                active = false,
                expiresAtMillis = now + 60_000L,
                reason = "UID заблокирован"
            ),
            nowMillis = now,
            inviteParsed = com.example.core.auth.BetaAccessParsedDoc(
                docId = "friend@gmail.com",
                exists = true,
                active = true,
                expiresAtMillis = now + 60_000L
            )
        )
        assertTrue(blockedByUidOverride is com.example.core.auth.BetaAccessStatus.Blocked)
        assertEquals("UID заблокирован", (blockedByUidOverride as com.example.core.auth.BetaAccessStatus.Blocked).reason)

        val expiredInvite = com.example.core.auth.evaluateBetaAccess(
            authUid = uid,
            email = email,
            parsed = com.example.core.auth.BetaAccessParsedDoc(docId = uid, exists = false),
            nowMillis = now,
            inviteParsed = com.example.core.auth.BetaAccessParsedDoc(
                docId = "friend@gmail.com",
                exists = true,
                active = true,
                expiresAtMillis = now - 10L
            )
        )
        assertTrue(expiredInvite is com.example.core.auth.BetaAccessStatus.Expired)
    }
}
