package com.example.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class SoundboxSkinColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val surfaceElevated: Color,
    val border: Color,
    val borderSubtle: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accentCyan: Color,
    val accentAmber: Color,
    val accentIndigo: Color,
    val accentLime: Color,
    val accentViolet: Color,
    val glassFill: Color,
    val glassFillElevated: Color,
    val glassBorder: Color,
    val glassHighlight: Color,
    val ambientOrbPrimary: Color,
    val ambientOrbSecondary: Color,
    val ambientOrbTertiary: Color,
    val topBarBackground: Color,
    val miniPlayerBackground: Color,
    val dialogBackground: Color
)

val SoundboxDarkSkin = SoundboxSkinColors(
    isDark = true,
    background = Color(0xFF060913),
    surface = Color(0x8C11192E),
    surfaceVariant = Color(0xA616213B),
    surfaceElevated = Color(0xCC1B2744),
    border = Color(0x38E0F2FE),
    borderSubtle = Color(0x1FE0F2FE),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFFCBD5E1),
    textMuted = Color(0xFF94A3B8),
    accentCyan = Color(0xFF38BDF8),
    accentAmber = Color(0xFF818CF8),
    accentIndigo = Color(0xFF818CF8),
    accentLime = Color(0xFF818CF8),
    accentViolet = Color(0xFFA78BFA),
    glassFill = Color(0x20FFFFFF),
    glassFillElevated = Color(0x2EFFFFFF),
    glassBorder = Color(0x38E0F2FE),
    glassHighlight = Color(0x4DFFFFFF),
    ambientOrbPrimary = Color(0x3D38BDF8),
    ambientOrbSecondary = Color(0x38818CF8),
    ambientOrbTertiary = Color(0x2DA78BFA),
    topBarBackground = Color(0x00060913),
    miniPlayerBackground = Color(0xC7131D36),
    dialogBackground = Color(0xEB111A30)
)

val SoundboxLightSkin = SoundboxSkinColors(
    isDark = false,
    background = Color(0xFFEEF4FC),
    surface = Color(0xA6FFFFFF),
    surfaceVariant = Color(0xB8E2ECFA),
    surfaceElevated = Color(0xD9FFFFFF),
    border = Color(0x80FFFFFF),
    borderSubtle = Color(0x4D94A3B8),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF334155),
    textMuted = Color(0xFF64748B),
    accentCyan = Color(0xFF0284C7),
    accentAmber = Color(0xFF4F46E5),
    accentIndigo = Color(0xFF4F46E5),
    accentLime = Color(0xFF4F46E5),
    accentViolet = Color(0xFF7C3AED),
    glassFill = Color(0x8CFFFFFF),
    glassFillElevated = Color(0xBAFFFFFF),
    glassBorder = Color(0xCCFFFFFF),
    glassHighlight = Color(0xFFFFFFFF),
    ambientOrbPrimary = Color(0x3838BDF8),
    ambientOrbSecondary = Color(0x2E818CF8),
    ambientOrbTertiary = Color(0x29A78BFA),
    topBarBackground = Color(0x00EEF4FC),
    miniPlayerBackground = Color(0xD9FFFFFF),
    dialogBackground = Color(0xF5F8FAFC)
)

val LocalSoundboxSkin = staticCompositionLocalOf { SoundboxDarkSkin }

object SoundboxTheme {
    val colors: SoundboxSkinColors
        @Composable
        get() = LocalSoundboxSkin.current
}

private val LightColors = lightColorScheme(
    primary = md_theme_light_primary,
    onPrimary = md_theme_light_onPrimary,
    primaryContainer = md_theme_light_primaryContainer,
    onPrimaryContainer = md_theme_light_onPrimaryContainer,
    secondary = md_theme_light_secondary,
    onSecondary = md_theme_light_onSecondary,
    secondaryContainer = md_theme_light_secondaryContainer,
    onSecondaryContainer = md_theme_light_onSecondaryContainer,
    tertiary = md_theme_light_tertiary,
    onTertiary = md_theme_light_onTertiary,
    background = md_theme_light_background,
    onBackground = md_theme_light_onBackground,
    surface = md_theme_light_surface,
    onSurface = md_theme_light_onSurface,
    surfaceVariant = md_theme_light_surfaceVariant,
    onSurfaceVariant = md_theme_light_onSurfaceVariant,
    outline = md_theme_light_outline,
    outlineVariant = md_theme_light_outlineVariant
)

private val DarkColors = darkColorScheme(
    primary = md_theme_dark_primary,
    onPrimary = md_theme_dark_onPrimary,
    primaryContainer = md_theme_dark_primaryContainer,
    onPrimaryContainer = md_theme_dark_onPrimaryContainer,
    secondary = md_theme_dark_secondary,
    onSecondary = md_theme_dark_onSecondary,
    secondaryContainer = md_theme_dark_secondaryContainer,
    onSecondaryContainer = md_theme_dark_onSecondaryContainer,
    tertiary = md_theme_dark_tertiary,
    onTertiary = md_theme_dark_onTertiary,
    background = md_theme_dark_background,
    onBackground = md_theme_dark_onBackground,
    surface = md_theme_dark_surface,
    onSurface = md_theme_dark_onSurface,
    surfaceVariant = md_theme_dark_surfaceVariant,
    onSurfaceVariant = md_theme_dark_onSurfaceVariant,
    outline = md_theme_dark_outline,
    outlineVariant = md_theme_dark_outlineVariant
)

object SoundboxDesignTokens {
    object Spacing {
        val xs = 4.dp
        val sm = 8.dp
        val md = 12.dp
        val lg = 16.dp
        val xl = 24.dp
        val xxl = 32.dp
    }

    object Heights {
        val miniPlayer = 68.dp
        val buttonStandard = 48.dp
        val buttonCompact = 40.dp
        val searchField = 52.dp
        val songRow = 72.dp
        val topAppBar = 64.dp
    }

    object IconSizes {
        val xs = 14.dp
        val sm = 18.dp
        val md = 22.dp
        val lg = 28.dp
        val xl = 40.dp
    }

    object Elevations {
        val none = 0.dp
        val low = 2.dp
        val medium = 6.dp
        val high = 12.dp
        val max = 24.dp
    }

    object Animations {
        const val fast = 150
        const val normal = 280
        const val slow = 500
    }
}

/**
 * Centralized Pill-Shaped Action Button System across all Soundbox screens.
 * Every button uses consistent full-pill geometry while glass cards use soft 20-28dp corners.
 */
object SoundboxButtonShapes {
    val Pill = CircleShape
    val SmallAction = CircleShape
    val CompactIcon = CircleShape
    val StandardAction = CircleShape
    val LargeAction = CircleShape
    val ProminentPlayback = CircleShape
    val CircularAction = CircleShape
    val GlassCard = RoundedCornerShape(22.dp)
    val GlassCardLarge = RoundedCornerShape(28.dp)
    val GlassSheet = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
}

val SamsungOneUiShapes = androidx.compose.material3.Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = CircleShape
)

val CircularPillShapes = SamsungOneUiShapes

@Composable
fun MyApplicationTheme(
    themeConfig: String = "DARK",
    fontConfig: String = "PLUS_JAKARTA_SANS",
    content: @Composable () -> Unit,
) {
    val skin = when (themeConfig) {
        "LIGHT" -> SoundboxLightSkin
        else -> SoundboxDarkSkin
    }

    val colorScheme = when (themeConfig) {
        "LIGHT" -> LightColors
        else -> DarkColors
    }

    val selectedFont = AppFont.fromId(fontConfig)
    val dynamicTypography = createAppTypography(selectedFont.fontFamily)

    CompositionLocalProvider(LocalSoundboxSkin provides skin) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = dynamicTypography,
            shapes = SamsungOneUiShapes,
            content = content
        )
    }
}
