package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class PinArtThemePreset(val id: String, val label: String) {
    ELECTRIC_DARK("electric_dark", "Electric Dark"),
    MIDNIGHT_VIOLET("midnight_violet", "Midnight Violet"),
    OBSIDIAN_NEON("obsidian_neon", "Obsidian Neon"),
    LIGHT_STUDIO("light_studio", "Light Studio");

    companion object {
        fun fromId(id: String): PinArtThemePreset =
            entries.firstOrNull { it.id == id } ?: ELECTRIC_DARK
    }
}

enum class ThemeModeOption(val id: String, val label: String) {
    DARK("dark", "Dark"),
    LIGHT("light", "Light"),
    SYSTEM("system", "System");

    companion object {
        fun fromId(id: String): ThemeModeOption =
            entries.firstOrNull { it.id == id } ?: DARK
    }
}

private val ElectricDarkScheme = darkColorScheme(
    primary = ElectricPurple,
    onPrimary = Color.White,
    primaryContainer = DeepRoyalPurple,
    onPrimaryContainer = NeonVioletGlow,
    secondary = ElectricViolet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF2D1B4E),
    onSecondaryContainer = Color(0xFFE9D5FF),
    tertiary = CyberCyan,
    onTertiary = Color(0xFF042F2E),
    background = PinNearBlack,
    onBackground = TextPrimaryDark,
    surface = PinObsidian,
    onSurface = TextPrimaryDark,
    surfaceVariant = PinCharcoal,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLow = PinObsidian,
    surfaceContainer = PinCharcoal,
    surfaceContainerHigh = PinCharcoalElevated,
    surfaceContainerHighest = PinSurfaceHigh,
    outline = PinOutlineDark,
    outlineVariant = Color(0xFF252036),
    error = CrimsonError,
    onError = Color.White
)

private val MidnightVioletScheme = darkColorScheme(
    primary = MidnightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF4C1D95),
    onPrimaryContainer = Color(0xFFF3E8FF),
    secondary = NeonVioletGlow,
    onSecondary = Color(0xFF1E0B36),
    tertiary = Color(0xFFF472B6),
    onTertiary = Color.White,
    background = MidnightBase,
    onBackground = TextPrimaryDark,
    surface = MidnightSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = MidnightSurfaceHigh,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainer = MidnightSurface,
    surfaceContainerHigh = MidnightSurfaceHigh,
    outline = Color(0xFF3D2E6B),
    error = CrimsonError,
    onError = Color.White
)

private val ObsidianNeonScheme = darkColorScheme(
    primary = ObsidianPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF311B6B),
    onPrimaryContainer = Color(0xFFDDD6FE),
    secondary = ObsidianSecondary,
    onSecondary = Color(0xFF041C2C),
    tertiary = ElectricViolet,
    onTertiary = Color.White,
    background = ObsidianBase,
    onBackground = TextPrimaryDark,
    surface = ObsidianSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = Color(0xFF9CA3AF),
    surfaceContainer = ObsidianSurface,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    outline = Color(0xFF2B3142),
    error = CrimsonError,
    onError = Color.White
)

private val PinArtLightScheme = lightColorScheme(
    primary = StudioLightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE9FE),
    onPrimaryContainer = Color(0xFF3B0764),
    secondary = StudioLightSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF3E8FF),
    onSecondaryContainer = Color(0xFF4A044E),
    tertiary = Color(0xFF0891B2),
    onTertiary = Color.White,
    background = StudioLightBg,
    onBackground = TextPrimaryLight,
    surface = StudioLightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = StudioLightSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainer = StudioLightSurface,
    surfaceContainerHigh = StudioLightSurfaceVariant,
    outline = Color(0xFFD4CCE8),
    error = CrimsonError,
    onError = Color.White
)

val PinArtShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PinArtTheme(
    themePreset: PinArtThemePreset = PinArtThemePreset.ELECTRIC_DARK,
    themeMode: ThemeModeOption = ThemeModeOption.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeModeOption.DARK -> true
        ThemeModeOption.LIGHT -> false
        ThemeModeOption.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = when {
        !useDark || themePreset == PinArtThemePreset.LIGHT_STUDIO && themeMode != ThemeModeOption.DARK -> PinArtLightScheme
        themePreset == PinArtThemePreset.MIDNIGHT_VIOLET -> MidnightVioletScheme
        themePreset == PinArtThemePreset.OBSIDIAN_NEON -> ObsidianNeonScheme
        else -> ElectricDarkScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !useDark
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = PinArtTypography,
        shapes = PinArtShapes,
        content = content
    )
}
