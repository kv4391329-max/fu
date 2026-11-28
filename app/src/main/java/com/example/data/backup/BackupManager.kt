package com.example.data.backup

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.room.withTransaction
import com.example.core.model.AtmosphereConfig
import com.example.core.model.FocusSettings
import com.example.core.model.NotificationSettings
import com.example.core.model.UserProfile
import com.example.data.local.AppDatabase
import com.example.data.local.AssetItemEntity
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
import com.example.data.preferences.UserPreferencesRepository
import com.example.notifications.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class BackupManager(
    private val context: Context,
    private val db: AppDatabase,
    private val prefs: UserPreferencesRepository
) {
    suspend fun exportToZipUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val snapshot = buildFullJsonSnapshot(includePhotoBase64 = false)
            val jsonBytes = snapshot.toString(2).toByteArray(Charsets.UTF_8)
            val mediaFiles = collectAllLocalMediaFiles(snapshot)
            var totalBytes = 0L

            context.contentResolver.openOutputStream(uri)?.use { rawOut ->
                ZipOutputStream(rawOut.buffered()).use { zos ->
                    zos.putNextEntry(ZipEntry("main_character_backup.json"))
                    zos.write(jsonBytes)
                    zos.closeEntry()
                    totalBytes += jsonBytes.size

                    mediaFiles.forEach { (relPath, file) ->
                        if (file.exists() && file.isFile) {
                            zos.putNextEntry(ZipEntry(relPath))
                            file.inputStream().buffered().use { input ->
                                totalBytes += input.copyTo(zos)
                            }
                            zos.closeEntry()
                        }
                    }
                }
            } ?: error("Не удалось открыть файл для записи")

            "Экспорт завершён (${totalBytes / 1024 + 1} КБ, фото: ${mediaFiles.size})"
        }
    }

    suspend fun importFromUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("Не удалось прочитать файл")
            val isZip = rawBytes.size >= 2 && rawBytes[0] == 0x50.toByte() && rawBytes[1] == 0x4B.toByte()
            val jsonText = if (isZip) {
                var extractedJson: String? = null
                ZipInputStream(rawBytes.inputStream()).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory) {
                            val name = entry.name
                            if (name.endsWith(".json", ignoreCase = true) && !name.contains('/')) {
                                extractedJson = zis.readBytes().toString(Charsets.UTF_8)
                            } else {
                                val safeRel = LocalMediaStorage.sanitizeBackupRelativePath(name)
                                if (safeRel != null) {
                                    val dest = File(context.filesDir, safeRel)
                                    dest.parentFile?.mkdirs()
                                    FileOutputStream(dest).use { fos ->
                                        zis.copyTo(fos)
                                    }
                                }
                            }
                        }
                        entry = zis.nextEntry
                    }
                }
                extractedJson ?: error("В ZIP-архиве нет JSON-файла резервной копии")
            } else {
                rawBytes.toString(Charsets.UTF_8)
            }
            restoreFromJson(JSONObject(jsonText))
            "Данные и фотографии успешно восстановлены"
        }
    }

    private fun collectAllLocalMediaFiles(snapshot: JSONObject): Map<String, File> {
        val collected = LinkedHashMap<String, File>()
        snapshot.optJSONArray("ideas")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val refs = LocalMediaStorage.parsePhotoRefs(
                    o.optString("photoPathsJson", "[]"),
                    if (o.isNull("imageUri")) null else o.optString("imageUri")
                )
                refs.forEach { ref ->
                    val rel = LocalMediaStorage.toExportRelativePath(context, ref) ?: return@forEach
                    val file = LocalMediaStorage.resolveStoredFile(context, ref) ?: return@forEach
                    if (file.exists()) collected[rel] = file
                }
            }
        }
        snapshot.optJSONObject("preferences")?.let { p ->
            listOf("atm_bg_image_uri", "atm_music_bg_image_uri", "atm_focus_bg_image_uri").forEach { key ->
                val ref = if (p.isNull(key)) null else p.optString(key)
                val rel = LocalMediaStorage.toExportRelativePath(context, ref)
                val file = LocalMediaStorage.resolveStoredFile(context, ref)
                if (rel != null && file != null && file.exists()) {
                    collected[rel] = file
                }
            }
        }
        return collected
    }

    suspend fun buildFullJsonSnapshot(includePhotoBase64: Boolean = true): JSONObject {
        val root = JSONObject()
        root.put("schemaVersion", 4)
        root.put("exportedAtMillis", System.currentTimeMillis())

        val prefMap = prefs.getSnapshotForExport()
        root.put("preferences", JSONObject().apply {
            prefMap.forEach { (k, v) ->
                val normalizedVal = if (k == "atm_bg_image_uri" || k == "atm_music_bg_image_uri" || k == "atm_focus_bg_image_uri") {
                    (v as? String)?.let { LocalMediaStorage.toExportRelativePath(context, it) ?: it }
                } else v
                when (normalizedVal) {
                    null -> put(k, JSONObject.NULL)
                    is Collection<*> -> put(k, JSONArray(normalizedVal.toList()))
                    else -> put(k, normalizedVal)
                }
            }
        })

        root.put("focusSessions", JSONArray().apply {
            db.focusSessionDao().getAllOnce().forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id)
                    put("startTimeMillis", s.startTimeMillis)
                    put("endTimeMillis", s.endTimeMillis)
                    put("durationSeconds", s.durationSeconds)
                    put("epochDay", s.epochDay)
                    put("presetId", s.presetId)
                    put("note", s.note)
                })
            }
        })

        root.put("projects", JSONArray().apply {
            db.projectDao().getProjectsOnce().forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("title", p.title)
                    put("description", p.description)
                    put("category", p.category)
                    put("createdAtMillis", p.createdAtMillis)
                    put("targetEpochDay", p.targetEpochDay ?: JSONObject.NULL)
                    put("budgetNeeded", p.budgetNeeded)
                    put("budgetInvested", p.budgetInvested)
                    put("currency", p.currency)
                    put("isArchived", p.isArchived)
                })
            }
        })

        root.put("projectMilestones", JSONArray().apply {
            db.projectDao().getMilestonesOnce().forEach { m ->
                put(JSONObject().apply {
                    put("id", m.id)
                    put("projectId", m.projectId)
                    put("title", m.title)
                    put("isDone", m.isDone)
                    put("orderIndex", m.orderIndex)
                })
            }
        })

        root.put("projectActions", JSONArray().apply {
            db.projectDao().getActionsOnce().forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id)
                    put("projectId", a.projectId)
                    put("title", a.title)
                    put("dueEpochDay", a.dueEpochDay ?: JSONObject.NULL)
                    put("isDone", a.isDone)
                })
            }
        })

        root.put("projectNotes", JSONArray().apply {
            db.projectDao().getNotesOnce().forEach { n ->
                put(JSONObject().apply {
                    put("id", n.id)
                    put("projectId", n.projectId)
                    put("title", n.title)
                    put("content", n.content)
                    put("materialLink", n.materialLink)
                    put("updatedAtMillis", n.updatedAtMillis)
                })
            }
        })

        root.put("projectExpenses", JSONArray().apply {
            db.projectDao().getExpensesOnce().forEach { e ->
                put(JSONObject().apply {
                    put("id", e.id)
                    put("projectId", e.projectId)
                    put("title", e.title)
                    put("amount", e.amount)
                    put("category", e.category)
                    put("createdAtMillis", e.createdAtMillis)
                })
            }
        })

        root.put("ideas", JSONArray().apply {
            db.ideaDao().getAllOnce().forEach { i ->
                val refs = LocalMediaStorage.parsePhotoRefs(i.photoPathsJson, i.imageUri)
                    .map { ref -> LocalMediaStorage.toExportRelativePath(context, ref) ?: ref }
                val primary = refs.firstOrNull()
                put(JSONObject().apply {
                    put("id", i.id)
                    put("title", i.title)
                    put("body", i.body)
                    put("category", i.category)
                    put("imageUri", primary ?: JSONObject.NULL)
                    put("photoPathsJson", LocalMediaStorage.encodePhotoRefs(refs))
                    put("linkUrl", i.linkUrl)
                    put("location", i.location)
                    put("eventEpochDay", i.eventEpochDay)
                    put("createdAtMillis", i.createdAtMillis)
                    put("updatedAtMillis", i.updatedAtMillis)
                })
            }
        })

        root.put("ideaCategories", JSONArray().apply {
            db.ideaCategoryDao().getAllOnce().forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("createdAtMillis", c.createdAtMillis)
                })
            }
        })

        root.put("weightEntries", JSONArray().apply {
            db.healthDao().getWeightEntriesOnce().forEach { w ->
                put(JSONObject().apply {
                    put("id", w.id)
                    put("weightKg", w.weightKg)
                    put("recordedAtMillis", w.recordedAtMillis)
                    put("note", w.note)
                })
            }
        })

        root.put("knowledgeNotes", JSONArray().apply {
            db.knowledgeDao().getAllOnce().forEach { n ->
                put(JSONObject().apply {
                    put("id", n.id)
                    put("title", n.title)
                    put("content", n.content)
                    put("sources", n.sources)
                    put("createdAtMillis", n.createdAtMillis)
                    put("updatedAtMillis", n.updatedAtMillis)
                })
            }
        })

        root.put("books", JSONArray().apply {
            db.libraryWishlistDao().getBooksOnce().forEach { b ->
                put(JSONObject().apply {
                    put("id", b.id)
                    put("title", b.title)
                    put("author", b.author)
                    put("rating", b.rating)
                    put("finishedEpochDay", b.finishedEpochDay)
                    put("notes", b.notes)
                    put("createdAtMillis", b.createdAtMillis)
                })
            }
        })

        root.put("wishlist", JSONArray().apply {
            db.libraryWishlistDao().getWishlistOnce().forEach { w ->
                put(JSONObject().apply {
                    put("id", w.id)
                    put("title", w.title)
                    put("type", w.type)
                    put("notes", w.notes)
                    put("isFulfilled", w.isFulfilled)
                    put("fulfilledAtMillis", w.fulfilledAtMillis ?: JSONObject.NULL)
                    put("createdAtMillis", w.createdAtMillis)
                })
            }
        })

        root.put("challenges", JSONArray().apply {
            db.challengeDao().getChallengesOnce().forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("title", c.title)
                    put("description", c.description)
                    put("totalDays", c.totalDays)
                    put("dailyTarget", c.dailyTarget)
                    put("reminderEnabled", c.reminderEnabled)
                    put("reminderHour", c.reminderHour)
                    put("reminderMinute", c.reminderMinute)
                    put("createdAtMillis", c.createdAtMillis)
                })
            }
        })

        root.put("challengeDays", JSONArray().apply {
            db.challengeDao().getChallengeDaysOnce().forEach { d ->
                put(JSONObject().apply {
                    put("id", d.id)
                    put("challengeId", d.challengeId)
                    put("epochDay", d.epochDay)
                    put("isCompleted", d.isCompleted)
                    put("note", d.note)
                })
            }
        })

        root.put("habits", JSONArray().apply {
            db.lifeOpsDao().getHabitsOnce().forEach { h ->
                put(JSONObject().apply {
                    put("id", h.id)
                    put("title", h.title)
                    put("category", h.category)
                    put("createdAtMillis", h.createdAtMillis)
                })
            }
        })

        root.put("habitLogs", JSONArray().apply {
            db.lifeOpsDao().getHabitLogsOnce().forEach { l ->
                put(JSONObject().apply {
                    put("id", l.id)
                    put("habitId", l.habitId)
                    put("epochDay", l.epochDay)
                    put("isCompleted", l.isCompleted)
                })
            }
        })

        root.put("transactions", JSONArray().apply {
            db.lifeOpsDao().getTransactionsOnce().forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id)
                    put("title", t.title)
                    put("amount", t.amount)
                    put("currency", t.currency)
                    put("isIncome", t.isIncome)
                    put("category", t.category)
                    put("note", t.note)
                    put("timestampMillis", t.timestampMillis)
                })
            }
        })

        root.put("assets", JSONArray().apply {
            db.lifeOpsDao().getAssetsOnce().forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id)
                    put("name", a.name)
                    put("category", a.category)
                    put("estimatedValue", a.estimatedValue)
                    put("currency", a.currency)
                    put("note", a.note)
                    put("updatedAtMillis", a.updatedAtMillis)
                })
            }
        })

        root.put("workInfo", JSONArray().apply {
            db.lifeOpsDao().getWorkInfoOnce().forEach { w ->
                put(JSONObject().apply {
                    put("id", w.id)
                    put("workplace", w.workplace)
                    put("roleFormat", w.roleFormat)
                    put("scheduleText", w.scheduleText)
                    put("note", w.note)
                    put("updatedAtMillis", w.updatedAtMillis)
                })
            }
        })

        root.put("videoDrafts", JSONArray().apply {
            db.lifeOpsDao().getVideoDraftsOnce().forEach { v ->
                put(JSONObject().apply {
                    put("id", v.id)
                    put("title", v.title)
                    put("recordedAtMillis", v.recordedAtMillis)
                    put("notes", v.notes)
                    put("isSent", v.isSent)
                })
            }
        })

        root.put("playlists", JSONArray().apply {
            db.musicDao().getPlaylistsOnce().forEach { pl ->
                put(JSONObject().apply {
                    put("id", pl.id)
                    put("name", pl.name)
                    put("createdAtMillis", pl.createdAtMillis)
                })
            }
        })

        root.put("playlistTracks", JSONArray().apply {
            db.musicDao().getAllPlaylistTracksOnce().forEach { pt ->
                put(JSONObject().apply {
                    put("id", pt.id)
                    put("playlistId", pt.playlistId)
                    put("trackUri", pt.trackUri)
                    put("orderIndex", pt.orderIndex)
                })
            }
        })

        root.put("whatIfScenarios", JSONArray().apply {
            db.whatIfDao().getScenariosOnce().forEach { sc ->
                put(JSONObject().apply {
                    put("id", sc.id)
                    put("title", sc.title)
                    put("description", sc.description)
                    put("horizonMonths", sc.horizonMonths)
                    put("initialMoney", sc.initialMoney)
                    put("baselineMonthlyMoneyDelta", sc.baselineMonthlyMoneyDelta)
                    put("freeTimeHoursPerWeek", sc.freeTimeHoursPerWeek)
                    put("baselineEnergyPercent", sc.baselineEnergyPercent)
                    put("createdAtMillis", sc.createdAtMillis)
                    put("updatedAtMillis", sc.updatedAtMillis)
                })
            }
        })

        root.put("whatIfBranches", JSONArray().apply {
            db.whatIfDao().getBranchesOnce().forEach { br ->
                put(JSONObject().apply {
                    put("id", br.id)
                    put("scenarioId", br.scenarioId)
                    put("title", br.title)
                    put("notes", br.notes)
                    put("isEnabled", br.isEnabled)
                    put("startMonth", br.startMonth)
                    put("durationMonths", br.durationMonths)
                    put("oneTimeMoneyDelta", br.oneTimeMoneyDelta)
                    put("monthlyMoneyDelta", br.monthlyMoneyDelta)
                    put("weeklyTimeHoursDelta", br.weeklyTimeHoursDelta)
                    put("energyDeltaPercent", br.energyDeltaPercent)
                    put("dependsOnBranchId", br.dependsOnBranchId ?: JSONObject.NULL)
                    put("requiredMinMoney", br.requiredMinMoney ?: JSONObject.NULL)
                })
            }
        })

        root.put("reminders", JSONArray().apply {
            db.reminderDao().getAllOnce().forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id)
                    put("title", r.title)
                    put("notes", r.notes)
                    put("dueEpochDay", r.dueEpochDay ?: JSONObject.NULL)
                    put("priority", r.priority)
                    put("isDone", r.isDone)
                    put("createdAtMillis", r.createdAtMillis)
                    put("completedAtMillis", r.completedAtMillis ?: JSONObject.NULL)
                })
            }
        })

        if (includePhotoBase64) {
            val mediaFiles = collectAllLocalMediaFiles(root)
            if (mediaFiles.isNotEmpty()) {
                root.put("mediaFiles", JSONArray().apply {
                    mediaFiles.forEach { (relPath, file) ->
                        val bytes = runCatching { file.readBytes() }.getOrNull()
                        if (bytes != null) {
                            put(JSONObject().apply {
                                put("path", relPath)
                                put("base64", Base64.encodeToString(bytes, Base64.NO_WRAP))
                            })
                        }
                    }
                })
            }
        }
        return root
    }

    suspend fun restoreFromJson(root: JSONObject) {
        // Restore any embedded Base64 media files first
        root.optJSONArray("mediaFiles")?.let { mediaArr ->
            for (i in 0 until mediaArr.length()) {
                val o = mediaArr.getJSONObject(i)
                val relPath = LocalMediaStorage.sanitizeBackupRelativePath(o.optString("path", ""))
                val b64 = o.optString("base64", "")
                if (relPath != null && b64.isNotEmpty()) {
                    runCatching {
                        val decoded = Base64.decode(b64, Base64.DEFAULT)
                        val dest = File(context.filesDir, relPath)
                        dest.parentFile?.mkdirs()
                        dest.writeBytes(decoded)
                    }
                }
            }
        }

        root.optJSONObject("preferences")?.let { p ->
            prefs.updateProfile(
                UserProfile(
                    name = p.optString("profile_name", "Вова"),
                    weightKg = p.optString("profile_weight", ""),
                    targetWeightKg = p.optString("profile_target_weight", ""),
                    heightCm = p.optString("profile_height", ""),
                    age = p.optString("profile_age", ""),
                    gender = p.optString("profile_gender", ""),
                    telegramChannel = p.optString("profile_telegram_channel", "")
                )
            )
            prefs.updateFocusSettings(
                FocusSettings(
                    dailyGoalMinutes = p.optInt("focus_daily_goal_min", 90),
                    stopOnMinimize = p.optBoolean("focus_stop_on_minimize", true),
                    gradientBrightness = p.optDouble("focus_gradient_brightness", 0.15).toFloat().coerceIn(0.05f, 1.0f),
                    focusFlashBoostPercent = p.optInt("focus_flash_boost_percent", 50).coerceIn(0, 200)
                )
            )
            prefs.updateAtmosphere(
                AtmosphereConfig(
                    presetId = p.optString("atm_preset_id", "graphite_lavender"),
                    customAccentArgb = if (p.isNull("atm_custom_accent")) null else p.optLong("atm_custom_accent"),
                    backgroundImageUri = if (p.isNull("atm_bg_image_uri")) null else LocalMediaStorage.normalizeRestoredRef(context, p.optString("atm_bg_image_uri")),
                    fluidIntensity = p.optDouble("atm_fluid_intensity", 0.75).toFloat().coerceIn(0.05f, 1.0f),
                    fluidSpeed = p.optDouble("atm_fluid_speed", 0.85).toFloat().coerceIn(0.1f, 2.5f),
                    touchReactionEnabled = p.optBoolean("atm_touch_reaction", true),
                    touchFlashIntensity = p.optDouble("atm_touch_flash_intensity", 0.75).toFloat().coerceIn(0.05f, 1.0f),
                    graphTouchFlashesEnabled = p.optBoolean("atm_graph_touch_flashes", true),
                    gyroParallaxEnabled = p.optBoolean("atm_gyro_parallax", false),
                    animationsEnabled = p.optBoolean("atm_animations", true),
                    amoledBlackEnabled = p.optBoolean("atm_amoled", false),
                    cardCornerRadiusDp = p.optInt("atm_card_corner_dp", 24),
                    highContrastCards = p.optBoolean("atm_high_contrast_cards", false),
                    softShadowsEnabled = p.optBoolean("atm_soft_shadows", true),
                    cardColorArgb = if (p.isNull("atm_card_color")) null else p.optLong("atm_card_color"),
                    cardBrightness = p.optDouble("atm_card_brightness", 0.55).toFloat().coerceIn(0f, 1f),
                    cardBorderIntensity = p.optDouble("atm_card_border_intensity", 0.35).toFloat().coerceIn(0f, 1f),
                    musicBgPresetId = if (p.isNull("atm_music_preset_id")) null else p.optString("atm_music_preset_id").ifBlank { null },
                    musicCustomAccentArgb = if (p.isNull("atm_music_custom_accent")) null else p.optLong("atm_music_custom_accent"),
                    musicGradientEnabled = p.optBoolean("atm_music_gradient_enabled", true),
                    musicGradientIntensity = p.optDouble("atm_music_gradient_intensity", 0.85).toFloat().coerceIn(0.05f, 1.0f),
                    musicGradientSpeed = p.optDouble("atm_music_gradient_speed", 0.95).toFloat().coerceIn(0.1f, 2.5f),
                    musicGradientSharpness = p.optDouble("atm_music_gradient_sharpness", 0.65).toFloat().coerceIn(0.1f, 1.0f),
                    musicAudioReactivity = p.optDouble("atm_music_audio_reactivity", 0.85).toFloat().coerceIn(0.0f, 1.5f),
                    musicAmoledBlack = p.optBoolean("atm_music_amoled", false),
                    musicBgImageUri = if (p.isNull("atm_music_bg_image_uri")) null else LocalMediaStorage.normalizeRestoredRef(context, p.optString("atm_music_bg_image_uri")),
                    focusBgPresetId = if (p.isNull("atm_focus_preset_id")) null else p.optString("atm_focus_preset_id").ifBlank { null },
                    focusGradientEnabled = p.optBoolean("atm_focus_gradient_enabled", true),
                    focusGradientSpeed = p.optDouble("atm_focus_gradient_speed", 0.65).toFloat().coerceIn(0.1f, 2.5f),
                    focusAmoledBlack = p.optBoolean("atm_focus_amoled", true),
                    focusBgImageUri = if (p.isNull("atm_focus_bg_image_uri")) null else LocalMediaStorage.normalizeRestoredRef(context, p.optString("atm_focus_bg_image_uri")),
                    graphSpacePhysicsEnabled = p.optBoolean("atm_graph_space_physics", true),
                    whatIfEnabled = p.optBoolean("atm_what_if_enabled", true),
                    forceDeXMode = p.optBoolean("atm_force_dex_mode", false)
                )
            )
            if (p.has("ai_provider")) {
                prefs.setAiProvider(p.optString("ai_provider", "GEMINI"))
            }
            if (p.has("openai_model")) {
                prefs.setOpenAiModel(p.optString("openai_model", "gpt-4o-mini"))
            }
            if (p.has("notif_enabled")) {
                val restoredNotif = NotificationSettings(
                    enabled = p.optBoolean("notif_enabled", false),
                    reminderHour = p.optInt("notif_hour", 9),
                    reminderMinute = p.optInt("notif_minute", 0),
                    quietStartHour = p.optInt("notif_quiet_start", 23),
                    quietEndHour = p.optInt("notif_quiet_end", 7),
                    soundUri = if (p.isNull("notif_sound_uri")) null else p.optString("notif_sound_uri").ifBlank { null }
                )
                prefs.updateNotifications(restoredNotif)
                ReminderScheduler.scheduleDailyReminder(
                    context = context,
                    enabled = restoredNotif.enabled,
                    hour = restoredNotif.reminderHour,
                    minute = restoredNotif.reminderMinute
                )
            }
            p.optJSONArray("custom_expense_cats")?.let { arr ->
                val catSet = mutableSetOf<String>()
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i).trim()
                    if (v.isNotEmpty()) catSet += v
                }
                prefs.restoreCustomExpenseCategories(catSet)
            }
            prefs.setActivePlaylistId(p.optLong("music_active_playlist_id", -1L))
            prefs.setMusicPlaybackPrefs(
                shuffle = p.optBoolean("music_shuffle", false),
                repeatMode = p.optInt("music_repeat_mode", 0),
                volume = p.optDouble("music_volume", 1.0).toFloat().coerceIn(0f, 1f)
            )
            val hiddenSet = mutableSetOf<String>()
            p.optJSONArray("music_hidden_uris")?.let { arr ->
                for (i in 0 until arr.length()) hiddenSet += arr.optString(i)
            }
            val treeSet = mutableSetOf<String>()
            p.optJSONArray("music_saf_uris")?.let { arr ->
                for (i in 0 until arr.length()) treeSet += arr.optString(i)
            }
            prefs.restoreHiddenAndTreeUris(hiddenSet, treeSet)
            prefs.setHideHomeBalance(p.optBoolean("hide_home_balance", false))
            val restoredUpdateUrl = p.optString("app_update_url", "")
            if (restoredUpdateUrl.isNotBlank()) {
                prefs.setAppUpdateUrl(restoredUpdateUrl)
            }
        }

        db.withTransaction {
            db.focusSessionDao().clearAll()
            root.optJSONArray("focusSessions")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    db.focusSessionDao().insert(
                        FocusSessionEntity(
                            id = o.optLong("id"),
                            startTimeMillis = o.getLong("startTimeMillis"),
                            endTimeMillis = o.getLong("endTimeMillis"),
                            durationSeconds = o.getLong("durationSeconds"),
                            epochDay = o.getLong("epochDay"),
                            presetId = o.optString("presetId", "graphite_lavender"),
                            note = o.optString("note", "")
                        )
                    )
                }
            }

            db.projectDao().clearAllProjects()
            root.optJSONArray("projects")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    db.projectDao().upsertProject(
                        ProjectEntity(
                            id = o.optLong("id"),
                            title = o.getString("title"),
                            description = o.optString("description", ""),
                            category = o.optString("category", "Основной"),
                            createdAtMillis = o.optLong("createdAtMillis"),
                            targetEpochDay = if (o.isNull("targetEpochDay")) null else o.optLong("targetEpochDay"),
                            budgetNeeded = o.optDouble("budgetNeeded", 0.0),
                            budgetInvested = o.optDouble("budgetInvested", 0.0),
                            currency = o.optString("currency", "RUB"),
                            isArchived = o.optBoolean("isArchived", false)
                        )
                    )
                }
            }
            root.optJSONArray("projectMilestones")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    db.projectDao().upsertMilestone(
                        ProjectMilestoneEntity(
                            id = o.optLong("id"),
                            projectId = o.getLong("projectId"),
                            title = o.getString("title"),
                            isDone = o.optBoolean("isDone", false),
                            orderIndex = o.optInt("orderIndex", 0)
                        )
                    )
                }
            }
            root.optJSONArray("projectActions")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    db.projectDao().upsertAction(
                        ProjectActionEntity(
                            id = o.optLong("id"),
                            projectId = o.getLong("projectId"),
                            title = o.getString("title"),
                            dueEpochDay = if (o.isNull("dueEpochDay")) null else o.optLong("dueEpochDay"),
                            isDone = o.optBoolean("isDone", false)
                        )
                    )
                }
            }
            root.optJSONArray("projectNotes")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    db.projectDao().upsertNote(
                        ProjectNoteEntity(
                            id = o.optLong("id"),
                            projectId = o.getLong("projectId"),
                            title = o.getString("title"),
                            content = o.optString("content", ""),
                            materialLink = o.optString("materialLink", ""),
                            updatedAtMillis = o.optLong("updatedAtMillis")
                        )
                    )
                }
            }
            root.optJSONArray("projectExpenses")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    db.projectDao().upsertExpense(
                        ProjectExpenseEntity(
                            id = o.optLong("id"),
                            projectId = o.getLong("projectId"),
                            title = o.getString("title"),
                            amount = o.optDouble("amount", 0.0),
                            category = o.optString("category", "Материалы"),
                            createdAtMillis = o.optLong("createdAtMillis")
                        )
                    )
                }
            }

            db.ideaDao().clearAll()
            root.optJSONArray("ideas")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val createdAt = o.optLong("createdAtMillis", System.currentTimeMillis())
                    val legacyImg = if (o.isNull("imageUri")) null else LocalMediaStorage.normalizeRestoredRef(context, o.optString("imageUri"))
                    val parsedRefs = LocalMediaStorage.parsePhotoRefs(
                        o.optString("photoPathsJson", "[]"),
                        legacyImg
                    ).mapNotNull { LocalMediaStorage.normalizeRestoredRef(context, it) }
                    val epochDay = o.optLong("eventEpochDay", 0L).let {
                        if (it > 0L) it else (createdAt / 86_400_000L)
                    }
                    db.ideaDao().upsert(
                        IdeaEntity(
                            id = o.optLong("id"),
                            title = o.getString("title"),
                            body = o.optString("body", ""),
                            category = o.optString("category", "Личные заметки"),
                            imageUri = parsedRefs.firstOrNull(),
                            linkUrl = o.optString("linkUrl", ""),
                            createdAtMillis = createdAt,
                            eventEpochDay = epochDay,
                            photoPathsJson = LocalMediaStorage.encodePhotoRefs(parsedRefs),
                            location = o.optString("location", ""),
                            updatedAtMillis = o.optLong("updatedAtMillis", createdAt)
                        )
                    )
                }
            }

            db.ideaCategoryDao().clearAll()
            root.optJSONArray("ideaCategories")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    db.ideaCategoryDao().upsert(
                        IdeaCategoryEntity(
                            id = o.optLong("id"),
                            name = o.getString("name"),
                            createdAtMillis = o.optLong("createdAtMillis")
                        )
                    )
                }
            }

            db.healthDao().clearAll()
            root.optJSONArray("weightEntries")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    db.healthDao().upsertWeight(
                        WeightEntryEntity(
                            id = o.optLong("id"),
                            weightKg = o.getDouble("weightKg"),
                            recordedAtMillis = o.optLong("recordedAtMillis"),
                            note = o.optString("note", "")
                        )
                    )
                }
            }

            db.knowledgeDao().clearAll()
            root.optJSONArray("knowledgeNotes")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    db.knowledgeDao().upsert(
                        KnowledgeNoteEntity(
                            id = o.optLong("id"),
                            title = o.getString("title"),
                            content = o.optString("content", ""),
                            sources = o.optString("sources", ""),
                            createdAtMillis = o.optLong("createdAtMillis"),
                            updatedAtMillis = o.optLong("updatedAtMillis")
                        )
                    )
                }
            }

            db.libraryWishlistDao().clearAllBooks()
            root.optJSONArray("books")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    db.libraryWishlistDao().upsertBook(
                        BookEntity(
                            id = o.optLong("id"),
                            title = o.getString("title"),
                            author = o.optString("author", ""),
                            rating = o.optInt("rating", 5),
                            finishedEpochDay = o.optLong("finishedEpochDay"),
                            notes = o.optString("notes", ""),
                            createdAtMillis = o.optLong("createdAtMillis")
                        )
                    )
                }
            }

            db.libraryWishlistDao().clearAllWishlist()
            root.optJSONArray("wishlist")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    db.libraryWishlistDao().upsertWishlist(
                        WishlistItemEntity(
                            id = o.optLong("id"),
                            title = o.getString("title"),
                            type = o.optString("type", "TRAVEL"),
                            notes = o.optString("notes", ""),
                            isFulfilled = o.optBoolean("isFulfilled", false),
                            fulfilledAtMillis = if (o.isNull("fulfilledAtMillis")) null else o.optLong("fulfilledAtMillis"),
                            createdAtMillis = o.optLong("createdAtMillis")
                        )
                    )
                }
            }

            db.challengeDao().clearAllChallenges()
            root.optJSONArray("challenges")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    db.challengeDao().upsertChallenge(
                        ChallengeEntity(
                            id = o.optLong("id"),
                            title = o.getString("title"),
                            description = o.optString("description", ""),
                            totalDays = o.optInt("totalDays", 30),
                            dailyTarget = o.optString("dailyTarget", ""),
                            reminderEnabled = o.optBoolean("reminderEnabled", false),
                            reminderHour = o.optInt("reminderHour", 20),
                            reminderMinute = o.optInt("reminderMinute", 0),
                            createdAtMillis = o.optLong("createdAtMillis")
                        )
                    )
                }
            }
            root.optJSONArray("challengeDays")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    db.challengeDao().upsertDay(
                        ChallengeDayEntity(
                            id = o.optLong("id"),
                            challengeId = o.getLong("challengeId"),
                            epochDay = o.getLong("epochDay"),
                            isCompleted = o.optBoolean("isCompleted", true),
                            note = o.optString("note", "")
                        )
                    )
                }
            }

            db.lifeOpsDao().clearAllHabits()
            root.optJSONArray("habits")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    db.lifeOpsDao().upsertHabit(
                        HabitEntity(
                            id = o.optLong("id"),
                            title = o.getString("title"),
                            category = o.optString("category", "Дисциплина"),
                            createdAtMillis = o.optLong("createdAtMillis")
                        )
                    )
                }
            }
            root.optJSONArray("habitLogs")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    db.lifeOpsDao().upsertHabitLog(
                        HabitLogEntity(
                            id = o.optLong("id"),
                            habitId = o.getLong("habitId"),
                            epochDay = o.getLong("epochDay"),
                            isCompleted = o.optBoolean("isCompleted", true)
                        )
                    )
                }
            }

            db.lifeOpsDao().clearAllTransactions()
            root.optJSONArray("transactions")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    db.lifeOpsDao().upsertTransaction(
                        FinanceTransactionEntity(
                            id = o.optLong("id"),
                            title = o.getString("title"),
                            amount = o.optDouble("amount", 0.0),
                            currency = o.optString("currency", "RUB"),
                            isIncome = o.optBoolean("isIncome", false),
                            category = o.optString("category", "Еда"),
                            note = o.optString("note", ""),
                            timestampMillis = o.optLong("timestampMillis")
                        )
                    )
                }
            }

            db.lifeOpsDao().clearAllAssets()
            root.optJSONArray("assets")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    db.lifeOpsDao().upsertAsset(
                        AssetItemEntity(
                            id = o.optLong("id"),
                            name = o.getString("name"),
                            category = o.optString("category", "Техника"),
                            estimatedValue = o.optDouble("estimatedValue", 0.0),
                            currency = o.optString("currency", "RUB"),
                            note = o.optString("note", ""),
                            updatedAtMillis = o.optLong("updatedAtMillis")
                        )
                    )
                }
            }

            db.lifeOpsDao().clearAllWorkInfo()
            root.optJSONArray("workInfo")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    db.lifeOpsDao().upsertWorkInfo(
                        WorkInfoEntity(
                            id = o.optLong("id"),
                            workplace = o.getString("workplace"),
                            roleFormat = o.optString("roleFormat", ""),
                            scheduleText = o.optString("scheduleText", ""),
                            note = o.optString("note", ""),
                            updatedAtMillis = o.optLong("updatedAtMillis")
                        )
                    )
                }
            }

            db.lifeOpsDao().clearAllVideoDrafts()
            root.optJSONArray("videoDrafts")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    db.lifeOpsDao().upsertVideoDraft(
                        VideoTelegramDraftEntity(
                            id = o.optLong("id"),
                            title = o.getString("title"),
                            recordedAtMillis = o.optLong("recordedAtMillis"),
                            notes = o.optString("notes", ""),
                            isSent = o.optBoolean("isSent", false)
                        )
                    )
                }
            }

            if (root.has("playlists")) {
                db.musicDao().clearAllPlaylists()
                root.optJSONArray("playlists")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.musicDao().upsertPlaylist(
                            PlaylistEntity(
                                id = o.optLong("id"),
                                name = o.getString("name"),
                                createdAtMillis = o.optLong("createdAtMillis")
                            )
                        )
                    }
                }
            }
            if (root.has("playlistTracks")) {
                db.musicDao().clearAllPlaylistTracks()
                val restoredTracks = mutableListOf<PlaylistTrackEntity>()
                root.optJSONArray("playlistTracks")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        restoredTracks += PlaylistTrackEntity(
                            id = o.optLong("id"),
                            playlistId = o.getLong("playlistId"),
                            trackUri = o.getString("trackUri"),
                            orderIndex = o.optInt("orderIndex", i)
                        )
                    }
                }
                if (restoredTracks.isNotEmpty()) {
                    db.musicDao().upsertPlaylistTracks(restoredTracks)
                }
            }

            if (root.has("whatIfScenarios")) {
                db.whatIfDao().clearAllScenarios()
                root.optJSONArray("whatIfScenarios")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.whatIfDao().upsertScenario(
                            WhatIfScenarioEntity(
                                id = o.optLong("id"),
                                title = o.getString("title"),
                                description = o.optString("description", ""),
                                horizonMonths = o.optInt("horizonMonths", 12),
                                initialMoney = o.optDouble("initialMoney", 0.0),
                                baselineMonthlyMoneyDelta = o.optDouble("baselineMonthlyMoneyDelta", 0.0),
                                freeTimeHoursPerWeek = o.optDouble("freeTimeHoursPerWeek", 24.0),
                                baselineEnergyPercent = o.optInt("baselineEnergyPercent", 70),
                                createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
                                updatedAtMillis = o.optLong("updatedAtMillis", System.currentTimeMillis())
                            )
                        )
                    }
                }
            }
            if (root.has("whatIfBranches")) {
                db.whatIfDao().clearAllBranches()
                root.optJSONArray("whatIfBranches")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.whatIfDao().upsertBranch(
                            WhatIfBranchEntity(
                                id = o.optLong("id"),
                                scenarioId = o.getLong("scenarioId"),
                                title = o.getString("title"),
                                notes = o.optString("notes", ""),
                                isEnabled = o.optBoolean("isEnabled", true),
                                startMonth = o.optInt("startMonth", 1),
                                durationMonths = o.optInt("durationMonths", 6),
                                oneTimeMoneyDelta = o.optDouble("oneTimeMoneyDelta", 0.0),
                                monthlyMoneyDelta = o.optDouble("monthlyMoneyDelta", 0.0),
                                weeklyTimeHoursDelta = o.optDouble("weeklyTimeHoursDelta", 0.0),
                                energyDeltaPercent = o.optInt("energyDeltaPercent", 0),
                                dependsOnBranchId = if (o.isNull("dependsOnBranchId")) null else o.optLong("dependsOnBranchId"),
                                requiredMinMoney = if (o.isNull("requiredMinMoney")) null else o.optDouble("requiredMinMoney")
                            )
                        )
                    }
                }
            }
            if (root.has("reminders")) {
                db.reminderDao().clearAll()
                root.optJSONArray("reminders")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        db.reminderDao().upsert(
                            ReminderEntity(
                                id = o.optLong("id"),
                                title = o.getString("title"),
                                notes = o.optString("notes", ""),
                                dueEpochDay = if (o.isNull("dueEpochDay")) null else o.optLong("dueEpochDay"),
                                priority = o.optInt("priority", 1),
                                isDone = o.optBoolean("isDone", false),
                                createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
                                completedAtMillis = if (o.isNull("completedAtMillis")) null else o.optLong("completedAtMillis")
                            )
                        )
                    }
                }
            }
        }
    }
}
