package com.example.core.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class AtmospherePreset(
    val id: String,
    val name: String,
    val baseBg: Color,
    val surfaceBg: Color,
    val liquid1: Color,
    val liquid2: Color,
    val liquid3: Color,
    val accent: Color,
    val glassHighlight: Color,
    val glassGlow: Color,
    val motionSpeed: Float
)

@Immutable
data class AtmosphereConfig(
    val presetId: String = "graphite_lavender",
    val customAccentArgb: Long? = null,
    val backgroundImageUri: String? = null,
    val fluidIntensity: Float = 0.75f,
    val fluidSpeed: Float = 0.85f,
    val touchReactionEnabled: Boolean = true,
    val touchFlashIntensity: Float = 0.75f,
    val graphTouchFlashesEnabled: Boolean = true,
    val gyroParallaxEnabled: Boolean = false,
    val animationsEnabled: Boolean = true,
    val amoledBlackEnabled: Boolean = false,
    // Flexible UI visualization & card customization
    val cardCornerRadiusDp: Int = 24,
    val highContrastCards: Boolean = false,
    val softShadowsEnabled: Boolean = true,
    val cardColorArgb: Long? = null,
    val cardBrightness: Float = 0.55f,
    val cardBorderIntensity: Float = 0.35f,
    // Customizable Music mode background & gradient light
    val musicBgPresetId: String? = null,
    val musicCustomAccentArgb: Long? = null,
    val musicGradientEnabled: Boolean = true,
    val musicGradientIntensity: Float = 0.85f,
    val musicGradientSpeed: Float = 0.95f,
    val musicGradientSharpness: Float = 0.65f,
    val musicAudioReactivity: Float = 0.85f,
    val musicAmoledBlack: Boolean = false,
    val musicBgImageUri: String? = null,
    // Customizable Focus mode background
    val focusBgPresetId: String? = null,
    val focusGradientEnabled: Boolean = true,
    val focusGradientSpeed: Float = 0.65f,
    val focusAmoledBlack: Boolean = true,
    val focusBgImageUri: String? = null,
    // Knowledge Graph space physics & What If simulator
    val graphSpacePhysicsEnabled: Boolean = true,
    val whatIfEnabled: Boolean = true,
    // Manual override for Samsung DeX Special mode
    val forceDeXMode: Boolean = false
) {
    val preset: AtmospherePreset
        get() = AtmospherePresets.byId(presetId)

    val effectiveAccent: Color
        get() = customAccentArgb?.let { Color(it) } ?: preset.accent

    val effectiveBaseBg: Color
        get() = if (amoledBlackEnabled) Color(0xFF000000) else preset.baseBg

    val musicPreset: AtmospherePreset
        get() = AtmospherePresets.byId(musicBgPresetId ?: presetId)

    val effectiveMusicAccent: Color
        get() = musicCustomAccentArgb?.let { Color(it) }
            ?: if (musicBgPresetId != null) musicPreset.accent else effectiveAccent

    val focusPreset: AtmospherePreset
        get() = AtmospherePresets.byId(focusBgPresetId ?: presetId)

    val effectiveFocusAccent: Color
        get() = if (focusBgPresetId != null) focusPreset.accent else effectiveAccent
}

object AtmospherePresets {
    val all: List<AtmospherePreset> = listOf(
        AtmospherePreset(
            id = "graphite_lavender",
            name = "Graphite Lavender",
            baseBg = Color(0xFF0E1016),
            surfaceBg = Color(0xFF181C26),
            liquid1 = Color(0xFF4F467A),
            liquid2 = Color(0xFF282D42),
            liquid3 = Color(0xFF8C7AE6),
            accent = Color(0xFFB8A9FF),
            glassHighlight = Color(0x22DDD6FF),
            glassGlow = Color(0x289D8CFF),
            motionSpeed = 1.0f
        ),
        AtmospherePreset(
            id = "midnight_violet",
            name = "Midnight Violet",
            baseBg = Color(0xFF0C0A14),
            surfaceBg = Color(0xFF171326),
            liquid1 = Color(0xFF5A2D82),
            liquid2 = Color(0xFF1F173B),
            liquid3 = Color(0xFF9E5CF6),
            accent = Color(0xFFC59EFF),
            glassHighlight = Color(0x22E0C8FF),
            glassGlow = Color(0x2EA162F7),
            motionSpeed = 0.9f
        ),
        AtmospherePreset(
            id = "aurora",
            name = "Aurora",
            baseBg = Color(0xFF091115),
            surfaceBg = Color(0xFF132026),
            liquid1 = Color(0xFF176B6B),
            liquid2 = Color(0xFF2A4073),
            liquid3 = Color(0xFF4AD9B1),
            accent = Color(0xFF72F2CE),
            glassHighlight = Color(0x22B9FFEE),
            glassGlow = Color(0x264AD9B1),
            motionSpeed = 1.1f
        ),
        AtmospherePreset(
            id = "ember",
            name = "Ember",
            baseBg = Color(0xFF130C0B),
            surfaceBg = Color(0xFF211513),
            liquid1 = Color(0xFF7A2E1E),
            liquid2 = Color(0xFF3A1A18),
            liquid3 = Color(0xFFE0704A),
            accent = Color(0xFFFF9B73),
            glassHighlight = Color(0x22FFD3C2),
            glassGlow = Color(0x28E0704A),
            motionSpeed = 1.0f
        ),
        AtmospherePreset(
            id = "deep_ocean",
            name = "Deep Ocean",
            baseBg = Color(0xFF080E16),
            surfaceBg = Color(0xFF121D29),
            liquid1 = Color(0xFF144B73),
            liquid2 = Color(0xFF11263D),
            liquid3 = Color(0xFF3E94D1),
            accent = Color(0xFF7CC6FF),
            glassHighlight = Color(0x22C7E7FF),
            glassGlow = Color(0x263E94D1),
            motionSpeed = 0.85f
        ),
        AtmospherePreset(
            id = "rose_quartz",
            name = "Rose Quartz",
            baseBg = Color(0xFF140E12),
            surfaceBg = Color(0xFF21171D),
            liquid1 = Color(0xFF753B56),
            liquid2 = Color(0xFF341E2B),
            liquid3 = Color(0xFFD685A5),
            accent = Color(0xFFF5B5CE),
            glassHighlight = Color(0x22FFE0EC),
            glassGlow = Color(0x26D685A5),
            motionSpeed = 0.9f
        ),
        AtmospherePreset(
            id = "forest_mist",
            name = "Forest Mist",
            baseBg = Color(0xFF0B110E),
            surfaceBg = Color(0xFF15201A),
            liquid1 = Color(0xFF285943),
            liquid2 = Color(0xFF182E24),
            liquid3 = Color(0xFF60A884),
            accent = Color(0xFF93D9B5),
            glassHighlight = Color(0x22CEF5E0),
            glassGlow = Color(0x2460A884),
            motionSpeed = 0.8f
        ),
        AtmospherePreset(
            id = "solar_gold",
            name = "Solar Gold",
            baseBg = Color(0xFF13110B),
            surfaceBg = Color(0xFF201C12),
            liquid1 = Color(0xFF6E531E),
            liquid2 = Color(0xFF332812),
            liquid3 = Color(0xFFD4A346),
            accent = Color(0xFFF7CE77),
            glassHighlight = Color(0x22FFEDBE),
            glassGlow = Color(0x26D4A346),
            motionSpeed = 0.95f
        ),
        AtmospherePreset(
            id = "nebula",
            name = "Nebula",
            baseBg = Color(0xFF0E0B15),
            surfaceBg = Color(0xFF1A1426),
            liquid1 = Color(0xFF5D2C6E),
            liquid2 = Color(0xFF253263),
            liquid3 = Color(0xFFC45EB3),
            accent = Color(0xFFEB98DE),
            glassHighlight = Color(0x22FAD4F4),
            glassGlow = Color(0x2AC45EB3),
            motionSpeed = 1.15f
        ),
        AtmospherePreset(
            id = "monochrome",
            name = "Monochrome",
            baseBg = Color(0xFF0D0D10),
            surfaceBg = Color(0xFF18191E),
            liquid1 = Color(0xFF3E4048),
            liquid2 = Color(0xFF212228),
            liquid3 = Color(0xFF838794),
            accent = Color(0xFFE4E6ED),
            glassHighlight = Color(0x22FFFFFF),
            glassGlow = Color(0x1EFFFFFF),
            motionSpeed = 0.75f
        ),
        AtmospherePreset(
            id = "sunset_glass",
            name = "Sunset Glass",
            baseBg = Color(0xFF140C11),
            surfaceBg = Color(0xFF23161E),
            liquid1 = Color(0xFF80344E),
            liquid2 = Color(0xFF59311E),
            liquid3 = Color(0xFFDB7A58),
            accent = Color(0xFFFFAF8A),
            glassHighlight = Color(0x22FFE0D1),
            glassGlow = Color(0x28DB7A58),
            motionSpeed = 1.0f
        ),
        AtmospherePreset(
            id = "arctic",
            name = "Arctic",
            baseBg = Color(0xFF0A1015),
            surfaceBg = Color(0xFF141F28),
            liquid1 = Color(0xFF2A586E),
            liquid2 = Color(0xFF1A2F3D),
            liquid3 = Color(0xFF7BB8D4),
            accent = Color(0xFFB8E4FA),
            glassHighlight = Color(0x22E0F4FF),
            glassGlow = Color(0x267BB8D4),
            motionSpeed = 0.88f
        )
    )

    fun byId(id: String): AtmospherePreset = all.find { it.id == id } ?: all.first()
}
