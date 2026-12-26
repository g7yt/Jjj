package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class ThemeMode(val label: String) {
    OBSIDIAN("Obsidian Dark"),
    SLATE("Midnight Slate"),
    LIGHT("Clean Light")
}

data class ForgeColors(
    val borderSubtle: Color,
    val borderStrong: Color,
    val statusAvailable: Color,
    val statusAvailableBg: Color,
    val statusWarning: Color,
    val statusWarningBg: Color,
    val statusError: Color,
    val statusErrorBg: Color,
    val statusLocal: Color,
    val statusLocalBg: Color,
    val codeBackground: Color,
    val isDark: Boolean
)

private val DarkForgeColors = ForgeColors(
    borderSubtle = ObsidianBorder,
    borderStrong = ObsidianBorderStrong,
    statusAvailable = StatusAvailable,
    statusAvailableBg = StatusAvailableBg,
    statusWarning = StatusWarning,
    statusWarningBg = StatusWarningBg,
    statusError = StatusError,
    statusErrorBg = StatusErrorBg,
    statusLocal = StatusLocal,
    statusLocalBg = StatusLocalBg,
    codeBackground = Color(0xFF0D0D11),
    isDark = true
)

private val SlateForgeColors = DarkForgeColors.copy(
    borderSubtle = SlateBorder,
    borderStrong = Color(0xFF3A4E78),
    codeBackground = Color(0xFF080E1C)
)

private val LightForgeColors = ForgeColors(
    borderSubtle = LightBorder,
    borderStrong = Color(0xFFD4D4D8),
    statusAvailable = Color(0xFF059669),
    statusAvailableBg = Color(0xFFD1FAE5),
    statusWarning = Color(0xFFD97706),
    statusWarningBg = Color(0xFFFEF3C7),
    statusError = Color(0xFFE11D48),
    statusErrorBg = Color(0xFFFFE4E6),
    statusLocal = Color(0xFF0891B2),
    statusLocalBg = Color(0xFFCFFAFE),
    codeBackground = Color(0xFF18181B),
    isDark = false
)

val LocalForgeColors = staticCompositionLocalOf { DarkForgeColors }

private val ObsidianColorScheme = darkColorScheme(
    primary = ForgeViolet,
    onPrimary = TextPrimary,
    primaryContainer = ForgeVioletSoft,
    onPrimaryContainer = ForgeVioletGlow,
    secondary = ForgeBlue,
    onSecondary = TextPrimary,
    secondaryContainer = ForgeBlueSoft,
    onSecondaryContainer = ForgeBlueBright,
    tertiary = StatusLocal,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianPanel,
    onSurfaceVariant = TextMuted,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianPanel,
    surfaceContainerHigh = ObsidianPanelElevated,
    surfaceContainerHighest = ObsidianBorder,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorderStrong,
    error = StatusError,
    onError = TextPrimary,
    errorContainer = StatusErrorBg,
    onErrorContainer = Color(0xFFFDA4AF)
)

private val SlateColorScheme = darkColorScheme(
    primary = ForgeViolet,
    onPrimary = TextPrimary,
    primaryContainer = Color(0xFF281A5C),
    onPrimaryContainer = ForgeVioletGlow,
    secondary = ForgeBlue,
    onSecondary = TextPrimary,
    secondaryContainer = Color(0xFF132C5C),
    onSecondaryContainer = ForgeBlueBright,
    tertiary = StatusLocal,
    background = SlateBg,
    onBackground = TextPrimary,
    surface = SlateSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlatePanel,
    onSurfaceVariant = Color(0xFF94A3B8),
    surfaceContainerLowest = SlateBg,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlatePanel,
    surfaceContainerHigh = Color(0xFF1E2D4E),
    surfaceContainerHighest = SlateBorder,
    outline = SlateBorder,
    outlineVariant = Color(0xFF3A4E78),
    error = StatusError,
    onError = TextPrimary,
    errorContainer = StatusErrorBg,
    onErrorContainer = Color(0xFFFDA4AF)
)

private val CleanLightColorScheme = lightColorScheme(
    primary = LightViolet,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE9FE),
    onPrimaryContainer = Color(0xFF4C1D95),
    secondary = LightBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDBEAFE),
    onSecondaryContainer = Color(0xFF1E3A8A),
    tertiary = Color(0xFF0891B2),
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightPanel,
    onSurfaceVariant = LightTextMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightPanel,
    surfaceContainerHigh = Color(0xFFECECEE),
    surfaceContainerHighest = LightBorder,
    outline = LightBorder,
    outlineVariant = Color(0xFFD4D4D8),
    error = Color(0xFFE11D48),
    onError = Color.White,
    errorContainer = Color(0xFFFFE4E6),
    onErrorContainer = Color(0xFF881337)
)

val OpenForgeShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun OpenForgeTheme(
    themeMode: ThemeMode = ThemeMode.OBSIDIAN,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        ThemeMode.OBSIDIAN -> ObsidianColorScheme
        ThemeMode.SLATE -> SlateColorScheme
        ThemeMode.LIGHT -> CleanLightColorScheme
    }
    val forgeColors = when (themeMode) {
        ThemeMode.OBSIDIAN -> DarkForgeColors
        ThemeMode.SLATE -> SlateForgeColors
        ThemeMode.LIGHT -> LightForgeColors
    }
    CompositionLocalProvider(LocalForgeColors provides forgeColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = OpenForgeTypography,
            shapes = OpenForgeShapes,
            content = content
        )
    }
}
