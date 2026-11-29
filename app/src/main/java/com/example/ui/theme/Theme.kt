package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.dp
import com.example.data.local.ThemeMode

private val DarkColorScheme = darkColorScheme(
    primary = AcademyCyanDark,
    onPrimary = AcademyOnCyanDark,
    primaryContainer = AcademyCyanContainerDark,
    onPrimaryContainer = AcademyOnCyanContainerDark,
    secondary = SakuraRoseDark,
    onSecondary = SakuraOnRoseDark,
    secondaryContainer = SakuraRoseContainerDark,
    onSecondaryContainer = SakuraOnRoseContainerDark,
    tertiary = LanternGoldDark,
    onTertiary = LanternOnGoldDark,
    tertiaryContainer = LanternGoldContainerDark,
    onTertiaryContainer = LanternOnGoldContainerDark,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark,
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark
)

private val LightColorScheme = lightColorScheme(
    primary = AcademyCyanLight,
    onPrimary = AcademyOnCyanLight,
    primaryContainer = AcademyCyanContainerLight,
    onPrimaryContainer = AcademyOnCyanContainerLight,
    secondary = SakuraRoseLight,
    onSecondary = SakuraOnRoseLight,
    secondaryContainer = SakuraRoseContainerLight,
    onSecondaryContainer = SakuraOnRoseContainerLight,
    tertiary = LanternGoldLight,
    onTertiary = LanternOnGoldLight,
    tertiaryContainer = LanternGoldContainerLight,
    onTertiaryContainer = LanternOnGoldContainerLight,
    error = ErrorLight,
    onError = OnErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight,
    background = BackgroundLight,
    onBackground = OnBackgroundLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

val LocalIsDarkTheme = compositionLocalOf { false }

@Composable
fun HscMissionTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (isDark) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalIsDarkTheme provides isDark) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}
