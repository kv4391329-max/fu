package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.model.AtmosphereConfig
import com.example.core.model.FocusSettings
import com.example.core.model.NotificationSettings
import com.example.core.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "main_character_prefs")

data class WidgetInstanceConfig(
    val appWidgetId: Int,
    val presetId: String = "graphite_lavender",
    val opacity: Float = 0.88f,
    val variant: String = "default",
    val selectedItemId: Long = -1L
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val PROFILE_NAME = stringPreferencesKey("profile_name")
        val PROFILE_WEIGHT = stringPreferencesKey("profile_weight")
        val PROFILE_TARGET_WEIGHT = stringPreferencesKey("profile_target_weight")
        val PROFILE_HEIGHT = stringPreferencesKey("profile_height")
        val PROFILE_AGE = stringPreferencesKey("profile_age")
        val PROFILE_GENDER = stringPreferencesKey("profile_gender")
        val PROFILE_TELEGRAM_CHANNEL = stringPreferencesKey("profile_telegram_channel")

        val FOCUS_DAILY_GOAL_MIN = intPreferencesKey("focus_daily_goal_min")
        val FOCUS_STOP_ON_MINIMIZE = booleanPreferencesKey("focus_stop_on_minimize")
        val FOCUS_GRADIENT_BRIGHTNESS = floatPreferencesKey("focus_gradient_brightness")
        val FOCUS_FLASH_BOOST_PERCENT = intPreferencesKey("focus_flash_boost_percent")

        val ATM_PRESET_ID = stringPreferencesKey("atm_preset_id")
        val ATM_CUSTOM_ACCENT = longPreferencesKey("atm_custom_accent")
        val ATM_BG_IMAGE_URI = stringPreferencesKey("atm_bg_image_uri")
        val ATM_FLUID_INTENSITY = floatPreferencesKey("atm_fluid_intensity")
        val ATM_FLUID_SPEED = floatPreferencesKey("atm_fluid_speed")
        val ATM_TOUCH_REACTION = booleanPreferencesKey("atm_touch_reaction")
        val ATM_TOUCH_FLASH_INTENSITY = floatPreferencesKey("atm_touch_flash_intensity")
        val ATM_GRAPH_TOUCH_FLASHES = booleanPreferencesKey("atm_graph_touch_flashes")
        val ATM_GYRO_PARALLAX = booleanPreferencesKey("atm_gyro_parallax")
        val ATM_ANIMATIONS = booleanPreferencesKey("atm_animations")
        val ATM_AMOLED = booleanPreferencesKey("atm_amoled")
        val ATM_CARD_CORNER_DP = intPreferencesKey("atm_card_corner_dp")
        val ATM_HIGH_CONTRAST_CARDS = booleanPreferencesKey("atm_high_contrast_cards")
        val ATM_SOFT_SHADOWS = booleanPreferencesKey("atm_soft_shadows")
        val ATM_CARD_COLOR = longPreferencesKey("atm_card_color")
        val ATM_CARD_BRIGHTNESS = floatPreferencesKey("atm_card_brightness")
        val ATM_CARD_BORDER_INTENSITY = floatPreferencesKey("atm_card_border_intensity")

        val ATM_MUSIC_PRESET_ID = stringPreferencesKey("atm_music_preset_id")
        val ATM_MUSIC_CUSTOM_ACCENT = longPreferencesKey("atm_music_custom_accent")
        val ATM_MUSIC_GRADIENT_ENABLED = booleanPreferencesKey("atm_music_gradient_enabled")
        val ATM_MUSIC_GRADIENT_INTENSITY = floatPreferencesKey("atm_music_gradient_intensity")
        val ATM_MUSIC_GRADIENT_SPEED = floatPreferencesKey("atm_music_gradient_speed")
        val ATM_MUSIC_GRADIENT_SHARPNESS = floatPreferencesKey("atm_music_gradient_sharpness")
        val ATM_MUSIC_AUDIO_REACTIVITY = floatPreferencesKey("atm_music_audio_reactivity")
        val ATM_MUSIC_AMOLED = booleanPreferencesKey("atm_music_amoled")
        val ATM_MUSIC_BG_IMAGE_URI = stringPreferencesKey("atm_music_bg_image_uri")

        val ATM_FOCUS_PRESET_ID = stringPreferencesKey("atm_focus_preset_id")
        val ATM_FOCUS_GRADIENT_ENABLED = booleanPreferencesKey("atm_focus_gradient_enabled")
        val ATM_FOCUS_GRADIENT_SPEED = floatPreferencesKey("atm_focus_gradient_speed")
        val ATM_FOCUS_AMOLED = booleanPreferencesKey("atm_focus_amoled")
        val ATM_FOCUS_BG_IMAGE_URI = stringPreferencesKey("atm_focus_bg_image_uri")
        val ATM_GRAPH_SPACE_PHYSICS = booleanPreferencesKey("atm_graph_space_physics")
        val ATM_WHAT_IF_ENABLED = booleanPreferencesKey("atm_what_if_enabled")
        val ATM_FORCE_DEX_MODE = booleanPreferencesKey("atm_force_dex_mode")

        val AI_PROVIDER = stringPreferencesKey("ai_provider")
        val OPENAI_API_KEY = stringPreferencesKey("openai_api_key")
        val OPENAI_MODEL = stringPreferencesKey("openai_model")

        val NOTIF_ENABLED = booleanPreferencesKey("notif_enabled")
        val NOTIF_HOUR = intPreferencesKey("notif_hour")
        val NOTIF_MINUTE = intPreferencesKey("notif_minute")
        val NOTIF_QUIET_START = intPreferencesKey("notif_quiet_start")
        val NOTIF_QUIET_END = intPreferencesKey("notif_quiet_end")
        val NOTIF_SOUND_URI = stringPreferencesKey("notif_sound_uri")

        val MUSIC_SAF_URIS = stringSetPreferencesKey("music_saf_uris")
        val MUSIC_HIDDEN_URIS = stringSetPreferencesKey("music_hidden_uris")
        val MUSIC_ACTIVE_PLAYLIST_ID = longPreferencesKey("music_active_playlist_id")
        val MUSIC_SHUFFLE = booleanPreferencesKey("music_shuffle")
        val MUSIC_REPEAT_MODE = intPreferencesKey("music_repeat_mode")
        val MUSIC_VOLUME = floatPreferencesKey("music_volume")
        val CUSTOM_EXPENSE_CATS = stringSetPreferencesKey("custom_expense_cats")
        val HIDE_HOME_BALANCE = booleanPreferencesKey("hide_home_balance")
        val APP_UPDATE_URL = stringPreferencesKey("app_update_url")
    }

    val profileFlow: Flow<UserProfile> = context.dataStore.data.map { p ->
        UserProfile(
            name = p[Keys.PROFILE_NAME] ?: "Вова",
            weightKg = p[Keys.PROFILE_WEIGHT] ?: "",
            targetWeightKg = p[Keys.PROFILE_TARGET_WEIGHT] ?: "",
            heightCm = p[Keys.PROFILE_HEIGHT] ?: "",
            age = p[Keys.PROFILE_AGE] ?: "",
            gender = p[Keys.PROFILE_GENDER] ?: "",
            telegramChannel = p[Keys.PROFILE_TELEGRAM_CHANNEL] ?: ""
        )
    }

    val focusSettingsFlow: Flow<FocusSettings> = context.dataStore.data.map { p ->
        FocusSettings(
            dailyGoalMinutes = p[Keys.FOCUS_DAILY_GOAL_MIN] ?: 90,
            stopOnMinimize = p[Keys.FOCUS_STOP_ON_MINIMIZE] ?: true,
            gradientBrightness = (p[Keys.FOCUS_GRADIENT_BRIGHTNESS] ?: 0.15f).coerceIn(0.05f, 1.0f),
            focusFlashBoostPercent = (p[Keys.FOCUS_FLASH_BOOST_PERCENT] ?: 50).coerceIn(0, 200)
        )
    }

    val atmosphereFlow: Flow<AtmosphereConfig> = context.dataStore.data.map { p ->
        AtmosphereConfig(
            presetId = p[Keys.ATM_PRESET_ID] ?: "graphite_lavender",
            customAccentArgb = p[Keys.ATM_CUSTOM_ACCENT],
            backgroundImageUri = p[Keys.ATM_BG_IMAGE_URI],
            fluidIntensity = (p[Keys.ATM_FLUID_INTENSITY] ?: 0.75f).coerceIn(0.05f, 1.0f),
            fluidSpeed = (p[Keys.ATM_FLUID_SPEED] ?: 0.85f).coerceIn(0.1f, 2.5f),
            touchReactionEnabled = p[Keys.ATM_TOUCH_REACTION] ?: true,
            touchFlashIntensity = (p[Keys.ATM_TOUCH_FLASH_INTENSITY] ?: 0.75f).coerceIn(0.05f, 1.0f),
            graphTouchFlashesEnabled = p[Keys.ATM_GRAPH_TOUCH_FLASHES] ?: true,
            gyroParallaxEnabled = p[Keys.ATM_GYRO_PARALLAX] ?: false,
            animationsEnabled = p[Keys.ATM_ANIMATIONS] ?: true,
            amoledBlackEnabled = p[Keys.ATM_AMOLED] ?: false,
            cardCornerRadiusDp = p[Keys.ATM_CARD_CORNER_DP] ?: 24,
            highContrastCards = p[Keys.ATM_HIGH_CONTRAST_CARDS] ?: false,
            softShadowsEnabled = p[Keys.ATM_SOFT_SHADOWS] ?: true,
            cardColorArgb = p[Keys.ATM_CARD_COLOR],
            cardBrightness = (p[Keys.ATM_CARD_BRIGHTNESS] ?: 0.55f).coerceIn(0f, 1f),
            cardBorderIntensity = (p[Keys.ATM_CARD_BORDER_INTENSITY] ?: 0.35f).coerceIn(0f, 1f),
            musicBgPresetId = p[Keys.ATM_MUSIC_PRESET_ID],
            musicCustomAccentArgb = p[Keys.ATM_MUSIC_CUSTOM_ACCENT],
            musicGradientEnabled = p[Keys.ATM_MUSIC_GRADIENT_ENABLED] ?: true,
            musicGradientIntensity = (p[Keys.ATM_MUSIC_GRADIENT_INTENSITY] ?: 0.85f).coerceIn(0.05f, 1.0f),
            musicGradientSpeed = (p[Keys.ATM_MUSIC_GRADIENT_SPEED] ?: 0.95f).coerceIn(0.1f, 2.5f),
            musicGradientSharpness = (p[Keys.ATM_MUSIC_GRADIENT_SHARPNESS] ?: 0.65f).coerceIn(0.1f, 1.0f),
            musicAudioReactivity = (p[Keys.ATM_MUSIC_AUDIO_REACTIVITY] ?: 0.85f).coerceIn(0.0f, 1.5f),
            musicAmoledBlack = p[Keys.ATM_MUSIC_AMOLED] ?: false,
            musicBgImageUri = p[Keys.ATM_MUSIC_BG_IMAGE_URI],
            focusBgPresetId = p[Keys.ATM_FOCUS_PRESET_ID],
            focusGradientEnabled = p[Keys.ATM_FOCUS_GRADIENT_ENABLED] ?: true,
            focusGradientSpeed = (p[Keys.ATM_FOCUS_GRADIENT_SPEED] ?: 0.65f).coerceIn(0.1f, 2.5f),
            focusAmoledBlack = p[Keys.ATM_FOCUS_AMOLED] ?: true,
            focusBgImageUri = p[Keys.ATM_FOCUS_BG_IMAGE_URI],
            graphSpacePhysicsEnabled = p[Keys.ATM_GRAPH_SPACE_PHYSICS] ?: true,
            whatIfEnabled = p[Keys.ATM_WHAT_IF_ENABLED] ?: true,
            forceDeXMode = p[Keys.ATM_FORCE_DEX_MODE] ?: false
        )
    }

    val aiProviderFlow: Flow<String> = context.dataStore.data.map { p ->
        p[Keys.AI_PROVIDER] ?: "GEMINI"
    }

    val openAiApiKeyFlow: Flow<String> = context.dataStore.data.map { p ->
        p[Keys.OPENAI_API_KEY] ?: ""
    }

    val openAiModelFlow: Flow<String> = context.dataStore.data.map { p ->
        p[Keys.OPENAI_MODEL] ?: "gpt-4o-mini"
    }

    val notificationSettingsFlow: Flow<NotificationSettings> = context.dataStore.data.map { p ->
        NotificationSettings(
            enabled = p[Keys.NOTIF_ENABLED] ?: false,
            reminderHour = p[Keys.NOTIF_HOUR] ?: 9,
            reminderMinute = p[Keys.NOTIF_MINUTE] ?: 0,
            quietStartHour = p[Keys.NOTIF_QUIET_START] ?: 23,
            quietEndHour = p[Keys.NOTIF_QUIET_END] ?: 7,
            soundUri = p[Keys.NOTIF_SOUND_URI]
        )
    }

    val musicTreeUrisFlow: Flow<Set<String>> = context.dataStore.data.map { p ->
        p[Keys.MUSIC_SAF_URIS] ?: emptySet()
    }

    val hiddenTrackUrisFlow: Flow<Set<String>> = context.dataStore.data.map { p ->
        p[Keys.MUSIC_HIDDEN_URIS] ?: emptySet()
    }

    val activePlaylistIdFlow: Flow<Long> = context.dataStore.data.map { p ->
        p[Keys.MUSIC_ACTIVE_PLAYLIST_ID] ?: -1L
    }

    val musicShuffleFlow: Flow<Boolean> = context.dataStore.data.map { p ->
        p[Keys.MUSIC_SHUFFLE] ?: false
    }

    val musicRepeatModeFlow: Flow<Int> = context.dataStore.data.map { p ->
        p[Keys.MUSIC_REPEAT_MODE] ?: 0
    }

    val musicVolumeFlow: Flow<Float> = context.dataStore.data.map { p ->
        p[Keys.MUSIC_VOLUME] ?: 1.0f
    }

    val customExpenseCategoriesFlow: Flow<Set<String>> = context.dataStore.data.map { p ->
        p[Keys.CUSTOM_EXPENSE_CATS] ?: emptySet()
    }

    val hideHomeBalanceFlow: Flow<Boolean> = context.dataStore.data.map { p ->
        p[Keys.HIDE_HOME_BALANCE] ?: false
    }

    val appUpdateUrlFlow: Flow<String> = context.dataStore.data.map { p ->
        p[Keys.APP_UPDATE_URL] ?: ""
    }

    suspend fun updateProfile(profile: UserProfile) {
        context.dataStore.edit { p ->
            p[Keys.PROFILE_NAME] = profile.name
            p[Keys.PROFILE_WEIGHT] = profile.weightKg
            p[Keys.PROFILE_TARGET_WEIGHT] = profile.targetWeightKg
            p[Keys.PROFILE_HEIGHT] = profile.heightCm
            p[Keys.PROFILE_AGE] = profile.age
            p[Keys.PROFILE_GENDER] = profile.gender
            p[Keys.PROFILE_TELEGRAM_CHANNEL] = profile.telegramChannel
        }
    }

    suspend fun updateFocusSettings(settings: FocusSettings) {
        context.dataStore.edit { p ->
            p[Keys.FOCUS_DAILY_GOAL_MIN] = settings.dailyGoalMinutes.coerceIn(5, 720)
            p[Keys.FOCUS_STOP_ON_MINIMIZE] = settings.stopOnMinimize
            p[Keys.FOCUS_GRADIENT_BRIGHTNESS] = settings.gradientBrightness.coerceIn(0.05f, 1.0f)
            p[Keys.FOCUS_FLASH_BOOST_PERCENT] = settings.focusFlashBoostPercent.coerceIn(0, 200)
        }
    }

    suspend fun setAiProvider(providerId: String) {
        context.dataStore.edit { p ->
            p[Keys.AI_PROVIDER] = providerId
        }
    }

    suspend fun setOpenAiApiKey(apiKey: String) {
        context.dataStore.edit { p ->
            val trimmed = apiKey.trim()
            if (trimmed.isEmpty()) p.remove(Keys.OPENAI_API_KEY)
            else p[Keys.OPENAI_API_KEY] = trimmed
        }
    }

    suspend fun setOpenAiModel(model: String) {
        context.dataStore.edit { p ->
            p[Keys.OPENAI_MODEL] = model.trim().ifBlank { "gpt-4o-mini" }
        }
    }

    suspend fun updateAtmosphere(config: AtmosphereConfig) {
        context.dataStore.edit { p ->
            p[Keys.ATM_PRESET_ID] = config.presetId
            if (config.customAccentArgb != null) {
                p[Keys.ATM_CUSTOM_ACCENT] = config.customAccentArgb
            } else {
                p.remove(Keys.ATM_CUSTOM_ACCENT)
            }
            if (!config.backgroundImageUri.isNullOrBlank()) {
                p[Keys.ATM_BG_IMAGE_URI] = config.backgroundImageUri
            } else {
                p.remove(Keys.ATM_BG_IMAGE_URI)
            }
            p[Keys.ATM_FLUID_INTENSITY] = config.fluidIntensity.coerceIn(0.05f, 1.0f)
            p[Keys.ATM_FLUID_SPEED] = config.fluidSpeed.coerceIn(0.1f, 2.5f)
            p[Keys.ATM_TOUCH_REACTION] = config.touchReactionEnabled
            p[Keys.ATM_TOUCH_FLASH_INTENSITY] = config.touchFlashIntensity.coerceIn(0.05f, 1.0f)
            p[Keys.ATM_GRAPH_TOUCH_FLASHES] = config.graphTouchFlashesEnabled
            p[Keys.ATM_GYRO_PARALLAX] = config.gyroParallaxEnabled
            p[Keys.ATM_ANIMATIONS] = config.animationsEnabled
            p[Keys.ATM_AMOLED] = config.amoledBlackEnabled
            p[Keys.ATM_CARD_CORNER_DP] = config.cardCornerRadiusDp
            p[Keys.ATM_HIGH_CONTRAST_CARDS] = config.highContrastCards
            p[Keys.ATM_SOFT_SHADOWS] = config.softShadowsEnabled

            if (config.cardColorArgb != null) p[Keys.ATM_CARD_COLOR] = config.cardColorArgb else p.remove(Keys.ATM_CARD_COLOR)
            p[Keys.ATM_CARD_BRIGHTNESS] = config.cardBrightness.coerceIn(0f, 1f)
            p[Keys.ATM_CARD_BORDER_INTENSITY] = config.cardBorderIntensity.coerceIn(0f, 1f)

            if (!config.musicBgPresetId.isNullOrBlank()) p[Keys.ATM_MUSIC_PRESET_ID] = config.musicBgPresetId else p.remove(Keys.ATM_MUSIC_PRESET_ID)
            if (config.musicCustomAccentArgb != null) p[Keys.ATM_MUSIC_CUSTOM_ACCENT] = config.musicCustomAccentArgb else p.remove(Keys.ATM_MUSIC_CUSTOM_ACCENT)
            p[Keys.ATM_MUSIC_GRADIENT_ENABLED] = config.musicGradientEnabled
            p[Keys.ATM_MUSIC_GRADIENT_INTENSITY] = config.musicGradientIntensity.coerceIn(0.05f, 1.0f)
            p[Keys.ATM_MUSIC_GRADIENT_SPEED] = config.musicGradientSpeed.coerceIn(0.1f, 2.5f)
            p[Keys.ATM_MUSIC_GRADIENT_SHARPNESS] = config.musicGradientSharpness.coerceIn(0.1f, 1.0f)
            p[Keys.ATM_MUSIC_AUDIO_REACTIVITY] = config.musicAudioReactivity.coerceIn(0.0f, 1.5f)
            p[Keys.ATM_MUSIC_AMOLED] = config.musicAmoledBlack
            if (!config.musicBgImageUri.isNullOrBlank()) p[Keys.ATM_MUSIC_BG_IMAGE_URI] = config.musicBgImageUri else p.remove(Keys.ATM_MUSIC_BG_IMAGE_URI)

            if (!config.focusBgPresetId.isNullOrBlank()) p[Keys.ATM_FOCUS_PRESET_ID] = config.focusBgPresetId else p.remove(Keys.ATM_FOCUS_PRESET_ID)
            p[Keys.ATM_FOCUS_GRADIENT_ENABLED] = config.focusGradientEnabled
            p[Keys.ATM_FOCUS_GRADIENT_SPEED] = config.focusGradientSpeed.coerceIn(0.1f, 2.5f)
            p[Keys.ATM_FOCUS_AMOLED] = config.focusAmoledBlack
            if (!config.focusBgImageUri.isNullOrBlank()) p[Keys.ATM_FOCUS_BG_IMAGE_URI] = config.focusBgImageUri else p.remove(Keys.ATM_FOCUS_BG_IMAGE_URI)
            p[Keys.ATM_GRAPH_SPACE_PHYSICS] = config.graphSpacePhysicsEnabled
            p[Keys.ATM_WHAT_IF_ENABLED] = config.whatIfEnabled
            p[Keys.ATM_FORCE_DEX_MODE] = config.forceDeXMode
        }
    }

    suspend fun updateNotifications(settings: NotificationSettings) {
        context.dataStore.edit { p ->
            p[Keys.NOTIF_ENABLED] = settings.enabled
            p[Keys.NOTIF_HOUR] = settings.reminderHour
            p[Keys.NOTIF_MINUTE] = settings.reminderMinute
            p[Keys.NOTIF_QUIET_START] = settings.quietStartHour
            p[Keys.NOTIF_QUIET_END] = settings.quietEndHour
            if (settings.soundUri != null) {
                p[Keys.NOTIF_SOUND_URI] = settings.soundUri
            } else {
                p.remove(Keys.NOTIF_SOUND_URI)
            }
        }
    }

    suspend fun addMusicTreeUri(uri: String) {
        context.dataStore.edit { p ->
            val current = p[Keys.MUSIC_SAF_URIS] ?: emptySet()
            p[Keys.MUSIC_SAF_URIS] = current + uri
        }
    }

    suspend fun hideTrackUri(uri: String) {
        context.dataStore.edit { p ->
            val current = p[Keys.MUSIC_HIDDEN_URIS] ?: emptySet()
            p[Keys.MUSIC_HIDDEN_URIS] = current + uri
        }
    }

    suspend fun unhideTrackUri(uri: String) {
        context.dataStore.edit { p ->
            val current = p[Keys.MUSIC_HIDDEN_URIS] ?: emptySet()
            p[Keys.MUSIC_HIDDEN_URIS] = current - uri
        }
    }

    suspend fun clearHiddenTracks() {
        context.dataStore.edit { p ->
            p.remove(Keys.MUSIC_HIDDEN_URIS)
        }
    }

    suspend fun setActivePlaylistId(playlistId: Long) {
        context.dataStore.edit { p ->
            p[Keys.MUSIC_ACTIVE_PLAYLIST_ID] = playlistId
        }
    }

    suspend fun setMusicPlaybackPrefs(shuffle: Boolean, repeatMode: Int, volume: Float) {
        context.dataStore.edit { p ->
            p[Keys.MUSIC_SHUFFLE] = shuffle
            p[Keys.MUSIC_REPEAT_MODE] = repeatMode
            p[Keys.MUSIC_VOLUME] = volume.coerceIn(0f, 1f)
        }
    }

    suspend fun restoreHiddenAndTreeUris(hiddenUris: Set<String>, treeUris: Set<String>) {
        context.dataStore.edit { p ->
            p[Keys.MUSIC_HIDDEN_URIS] = hiddenUris
            p[Keys.MUSIC_SAF_URIS] = treeUris
        }
    }

    suspend fun addCustomExpenseCategory(category: String) {
        val trimmed = category.trim()
        if (trimmed.isEmpty()) return
        context.dataStore.edit { p ->
            val cur = p[Keys.CUSTOM_EXPENSE_CATS] ?: emptySet()
            p[Keys.CUSTOM_EXPENSE_CATS] = cur + trimmed
        }
    }

    suspend fun restoreCustomExpenseCategories(categories: Set<String>) {
        context.dataStore.edit { p ->
            p[Keys.CUSTOM_EXPENSE_CATS] = categories
        }
    }

    suspend fun setHideHomeBalance(hidden: Boolean) {
        context.dataStore.edit { p ->
            p[Keys.HIDE_HOME_BALANCE] = hidden
        }
    }

    suspend fun setAppUpdateUrl(url: String) {
        context.dataStore.edit { p ->
            p[Keys.APP_UPDATE_URL] = url.trim()
        }
    }

    suspend fun saveWidgetConfig(config: WidgetInstanceConfig) {
        context.dataStore.edit { p ->
            p[stringPreferencesKey("w_${config.appWidgetId}_preset")] = config.presetId
            p[floatPreferencesKey("w_${config.appWidgetId}_opacity")] = config.opacity
            p[stringPreferencesKey("w_${config.appWidgetId}_variant")] = config.variant
            p[longPreferencesKey("w_${config.appWidgetId}_item")] = config.selectedItemId
        }
    }

    suspend fun getWidgetConfig(appWidgetId: Int): WidgetInstanceConfig {
        val p = context.dataStore.data.first()
        val globalPreset = p[Keys.ATM_PRESET_ID] ?: "graphite_lavender"
        return WidgetInstanceConfig(
            appWidgetId = appWidgetId,
            presetId = p[stringPreferencesKey("w_${appWidgetId}_preset")] ?: globalPreset,
            opacity = p[floatPreferencesKey("w_${appWidgetId}_opacity")] ?: 0.88f,
            variant = p[stringPreferencesKey("w_${appWidgetId}_variant")] ?: "default",
            selectedItemId = p[longPreferencesKey("w_${appWidgetId}_item")] ?: -1L
        )
    }

    suspend fun getSnapshotForExport(): Map<String, Any?> {
        val p = context.dataStore.data.first()
        return mapOf(
            "profile_name" to (p[Keys.PROFILE_NAME] ?: "Вова"),
            "profile_weight" to (p[Keys.PROFILE_WEIGHT] ?: ""),
            "profile_target_weight" to (p[Keys.PROFILE_TARGET_WEIGHT] ?: ""),
            "profile_height" to (p[Keys.PROFILE_HEIGHT] ?: ""),
            "profile_age" to (p[Keys.PROFILE_AGE] ?: ""),
            "profile_gender" to (p[Keys.PROFILE_GENDER] ?: ""),
            "profile_telegram_channel" to (p[Keys.PROFILE_TELEGRAM_CHANNEL] ?: ""),
            "focus_daily_goal_min" to (p[Keys.FOCUS_DAILY_GOAL_MIN] ?: 90),
            "focus_stop_on_minimize" to (p[Keys.FOCUS_STOP_ON_MINIMIZE] ?: true),
            "focus_gradient_brightness" to (p[Keys.FOCUS_GRADIENT_BRIGHTNESS] ?: 0.15f),
            "focus_flash_boost_percent" to (p[Keys.FOCUS_FLASH_BOOST_PERCENT] ?: 50),
            "atm_preset_id" to (p[Keys.ATM_PRESET_ID] ?: "graphite_lavender"),
            "atm_custom_accent" to p[Keys.ATM_CUSTOM_ACCENT],
            "atm_fluid_intensity" to (p[Keys.ATM_FLUID_INTENSITY] ?: 0.75f),
            "atm_fluid_speed" to (p[Keys.ATM_FLUID_SPEED] ?: 0.85f),
            "atm_touch_reaction" to (p[Keys.ATM_TOUCH_REACTION] ?: true),
            "atm_touch_flash_intensity" to (p[Keys.ATM_TOUCH_FLASH_INTENSITY] ?: 0.75f),
            "atm_graph_touch_flashes" to (p[Keys.ATM_GRAPH_TOUCH_FLASHES] ?: true),
            "atm_gyro_parallax" to (p[Keys.ATM_GYRO_PARALLAX] ?: false),
            "atm_animations" to (p[Keys.ATM_ANIMATIONS] ?: true),
            "atm_amoled" to (p[Keys.ATM_AMOLED] ?: false),
            "atm_card_corner_dp" to (p[Keys.ATM_CARD_CORNER_DP] ?: 24),
            "atm_high_contrast_cards" to (p[Keys.ATM_HIGH_CONTRAST_CARDS] ?: false),
            "atm_soft_shadows" to (p[Keys.ATM_SOFT_SHADOWS] ?: true),
            "atm_card_color" to p[Keys.ATM_CARD_COLOR],
            "atm_card_brightness" to (p[Keys.ATM_CARD_BRIGHTNESS] ?: 0.55f),
            "atm_card_border_intensity" to (p[Keys.ATM_CARD_BORDER_INTENSITY] ?: 0.35f),
            "atm_bg_image_uri" to p[Keys.ATM_BG_IMAGE_URI],
            "atm_music_preset_id" to p[Keys.ATM_MUSIC_PRESET_ID],
            "atm_music_custom_accent" to p[Keys.ATM_MUSIC_CUSTOM_ACCENT],
            "atm_music_gradient_enabled" to (p[Keys.ATM_MUSIC_GRADIENT_ENABLED] ?: true),
            "atm_music_gradient_intensity" to (p[Keys.ATM_MUSIC_GRADIENT_INTENSITY] ?: 0.85f),
            "atm_music_gradient_speed" to (p[Keys.ATM_MUSIC_GRADIENT_SPEED] ?: 0.95f),
            "atm_music_gradient_sharpness" to (p[Keys.ATM_MUSIC_GRADIENT_SHARPNESS] ?: 0.65f),
            "atm_music_audio_reactivity" to (p[Keys.ATM_MUSIC_AUDIO_REACTIVITY] ?: 0.85f),
            "atm_music_amoled" to (p[Keys.ATM_MUSIC_AMOLED] ?: false),
            "atm_music_bg_image_uri" to p[Keys.ATM_MUSIC_BG_IMAGE_URI],
            "atm_focus_preset_id" to p[Keys.ATM_FOCUS_PRESET_ID],
            "atm_focus_gradient_enabled" to (p[Keys.ATM_FOCUS_GRADIENT_ENABLED] ?: true),
            "atm_focus_gradient_speed" to (p[Keys.ATM_FOCUS_GRADIENT_SPEED] ?: 0.65f),
            "atm_focus_amoled" to (p[Keys.ATM_FOCUS_AMOLED] ?: true),
            "atm_focus_bg_image_uri" to p[Keys.ATM_FOCUS_BG_IMAGE_URI],
            "atm_graph_space_physics" to (p[Keys.ATM_GRAPH_SPACE_PHYSICS] ?: true),
            "atm_what_if_enabled" to (p[Keys.ATM_WHAT_IF_ENABLED] ?: true),
            "atm_force_dex_mode" to (p[Keys.ATM_FORCE_DEX_MODE] ?: false),
            "ai_provider" to (p[Keys.AI_PROVIDER] ?: "GEMINI"),
            "openai_model" to (p[Keys.OPENAI_MODEL] ?: "gpt-4o-mini"),
            "notif_enabled" to (p[Keys.NOTIF_ENABLED] ?: false),
            "notif_hour" to (p[Keys.NOTIF_HOUR] ?: 9),
            "notif_minute" to (p[Keys.NOTIF_MINUTE] ?: 0),
            "notif_quiet_start" to (p[Keys.NOTIF_QUIET_START] ?: 23),
            "notif_quiet_end" to (p[Keys.NOTIF_QUIET_END] ?: 7),
            "notif_sound_uri" to p[Keys.NOTIF_SOUND_URI],
            "custom_expense_cats" to (p[Keys.CUSTOM_EXPENSE_CATS]?.toList() ?: emptyList<String>()),
            "music_active_playlist_id" to (p[Keys.MUSIC_ACTIVE_PLAYLIST_ID] ?: -1L),
            "music_shuffle" to (p[Keys.MUSIC_SHUFFLE] ?: false),
            "music_repeat_mode" to (p[Keys.MUSIC_REPEAT_MODE] ?: 0),
            "music_volume" to (p[Keys.MUSIC_VOLUME] ?: 1.0f),
            "music_hidden_uris" to (p[Keys.MUSIC_HIDDEN_URIS]?.toList() ?: emptyList<String>()),
            "music_saf_uris" to (p[Keys.MUSIC_SAF_URIS]?.toList() ?: emptyList<String>()),
            "hide_home_balance" to (p[Keys.HIDE_HOME_BALANCE] ?: false),
            "app_update_url" to (p[Keys.APP_UPDATE_URL] ?: "")
        )
    }
}
