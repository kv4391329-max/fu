package com.example.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.model.AtmosphereConfig

val DisplayFontFamily = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.Medium),
    Font(R.font.space_grotesk, FontWeight.SemiBold),
    Font(R.font.space_grotesk, FontWeight.Bold)
)

val BodyFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

val MonoTabularFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.Bold)
)

@Immutable
data class McThemeTokens(
    val atmosphere: AtmosphereConfig,
    val cardSurface: Color,
    val cardSurfaceElevated: Color,
    val glassSurface: Color,
    val glassSurfaceElevated: Color,
    val cardBorder: Color,
    val glassBorder: Color,
    val glassGlow: Color,
    val cardCornerRadius: Dp,
    val accent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val success: Color,
    val warning: Color,
    val danger: Color
)

val LocalMcTheme = staticCompositionLocalOf {
    McThemeTokens(
        atmosphere = AtmosphereConfig(),
        cardSurface = Color(0xFF171A23),
        cardSurfaceElevated = Color(0xFF1F2430),
        glassSurface = Color(0xFF171A23),
        glassSurfaceElevated = Color(0xFF1F2430),
        cardBorder = Color(0x18FFFFFF),
        glassBorder = Color(0x18FFFFFF),
        glassGlow = Color(0x289D8CFF),
        cardCornerRadius = 24.dp,
        accent = Color(0xFFB8A9FF),
        textPrimary = Color(0xFFF5F6FA),
        textSecondary = Color(0xFFAEB4C4),
        textMuted = Color(0xFF777D8E),
        success = Color(0xFF5EEAD4),
        warning = Color(0xFFFCD34D),
        danger = Color(0xFFF87171)
    )
}

val McTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 48.sp,
        lineHeight = 52.sp,
        letterSpacing = (-1.0).sp,
        fontFeatureSettings = "tnum"
    ),
    displayMedium = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.3).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 27.sp
    ),
    titleLarge = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 20.sp
    ),
    labelLarge = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp
    ),
    labelMedium = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.3.sp
    ),
    labelSmall = TextStyle(
        fontFamily = MonoTabularFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontFeatureSettings = "tnum"
    )
)

@Composable
fun MainCharacterTheme(
    atmosphere: AtmosphereConfig = AtmosphereConfig(),
    content: @Composable () -> Unit
) {
    val preset = atmosphere.preset
    val accent = atmosphere.effectiveAccent
    val baseBg = atmosphere.effectiveBaseBg
    val cornerDp = atmosphere.cardCornerRadiusDp.coerceIn(14, 30).dp

    // Customizable card color, surface brightness (0..100%), border contrast & AMOLED OLED support
    val baseCardTint = atmosphere.cardColorArgb?.let { Color(it) } ?: preset.surfaceBg
    val brightness = atmosphere.cardBrightness.coerceIn(0f, 1f)
    val borderStrength = atmosphere.cardBorderIntensity.coerceIn(0f, 1f)

    val surfaceColor = when {
        atmosphere.amoledBlackEnabled && atmosphere.cardColorArgb == null -> {
            val amoledLift = if (atmosphere.highContrastCards) 0.16f else 0.08f
            lerp(Color(0xFF000000), baseCardTint, brightness * amoledLift)
        }
        brightness < 0.55f -> {
            val t = (brightness / 0.55f).coerceIn(0f, 1f)
            lerp(Color(0xFF040507), baseCardTint, t)
        }
        else -> {
            val t = ((brightness - 0.55f) / 0.45f).coerceIn(0f, 1f)
            val brightTarget = lerp(baseCardTint, Color.White, 0.22f)
            lerp(baseCardTint, brightTarget, t)
        }
    }.copy(alpha = if (atmosphere.highContrastCards || atmosphere.amoledBlackEnabled) 1f else 0.95f)

    val elevatedColor = when {
        atmosphere.amoledBlackEnabled && atmosphere.cardColorArgb == null -> {
            lerp(surfaceColor, baseCardTint, (0.20f + brightness * 0.25f).coerceIn(0f, 0.55f))
        }
        else -> lerp(surfaceColor, Color.White, 0.045f + brightness * 0.025f)
    }.copy(alpha = 0.98f)

    val baseBorderAlpha = (0.04f + borderStrength * 0.24f) + (if (atmosphere.highContrastCards) 0.08f else 0f)
    val borderCol = if (atmosphere.cardColorArgb != null) {
        lerp(Color.White, accent, 0.28f).copy(alpha = baseBorderAlpha.coerceIn(0.03f, 0.42f))
    } else {
        Color.White.copy(alpha = baseBorderAlpha.coerceIn(0.03f, 0.42f))
    }

    val tokens = McThemeTokens(
        atmosphere = atmosphere,
        cardSurface = surfaceColor,
        cardSurfaceElevated = elevatedColor,
        glassSurface = surfaceColor,
        glassSurfaceElevated = elevatedColor,
        cardBorder = borderCol,
        glassBorder = borderCol,
        glassGlow = preset.glassGlow,
        cardCornerRadius = cornerDp,
        accent = accent,
        textPrimary = Color(0xFFF5F6FA),
        textSecondary = Color(0xFFAEB4C4),
        textMuted = Color(0xFF7B8192),
        success = Color(0xFF5EEAD4),
        warning = Color(0xFFFCD34D),
        danger = Color(0xFFF87171)
    )

    val shapes = Shapes(
        small = RoundedCornerShape(14.dp),
        medium = RoundedCornerShape(cornerDp),
        large = RoundedCornerShape(cornerDp),
        extraLarge = RoundedCornerShape((cornerDp.value + 4).dp)
    )

    val colorScheme = darkColorScheme(
        primary = accent,
        onPrimary = Color(0xFF0A0B10),
        primaryContainer = accent.copy(alpha = 0.20f),
        onPrimaryContainer = Color(0xFFF5F6FA),
        secondary = preset.liquid3,
        onSecondary = Color(0xFF0A0B10),
        background = baseBg,
        onBackground = tokens.textPrimary,
        surface = surfaceColor,
        onSurface = tokens.textPrimary,
        surfaceVariant = elevatedColor,
        onSurfaceVariant = tokens.textSecondary,
        outline = borderCol,
        error = tokens.danger,
        onError = Color(0xFF140909)
    )

    CompositionLocalProvider(LocalMcTheme provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = McTypography,
            shapes = shapes,
            content = content
        )
    }
}
