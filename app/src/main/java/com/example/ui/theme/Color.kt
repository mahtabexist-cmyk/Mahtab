package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// ============================================================================
// Neo-Tokyo Academy — Warm Washi Daylight (Light Theme)
// ============================================================================
val AcademyCyanLight = Color(0xFF0284C7)
val AcademyOnCyanLight = Color(0xFFFFFFFF)
val AcademyCyanContainerLight = Color(0xFFE0F2FE)
val AcademyOnCyanContainerLight = Color(0xFF075985)

val SakuraRoseLight = Color(0xFFE11D48)
val SakuraOnRoseLight = Color(0xFFFFFFFF)
val SakuraRoseContainerLight = Color(0xFFFFE4E6)
val SakuraOnRoseContainerLight = Color(0xFF9F1239)

val LanternGoldLight = Color(0xFFD97706)
val LanternOnGoldLight = Color(0xFFFFFFFF)
val LanternGoldContainerLight = Color(0xFFFEF3C7)
val LanternOnGoldContainerLight = Color(0xFF92400E)

val ErrorLight = Color(0xFFDC2626)
val OnErrorLight = Color(0xFFFFFFFF)
val ErrorContainerLight = Color(0xFFFEE2E2)
val OnErrorContainerLight = Color(0xFF991B1B)

val BackgroundLight = Color(0xFFFAF7F2)
val OnBackgroundLight = Color(0xFF0F172A)
val SurfaceLight = Color(0xFFFFFFFF)
val OnSurfaceLight = Color(0xFF0F172A)
val SurfaceVariantLight = Color(0xFFF1ECE4)
val OnSurfaceVariantLight = Color(0xFF475569)
val OutlineLight = Color(0xFFC8BFB2)
val OutlineVariantLight = Color(0xFFE2DBD0)

// ============================================================================
// Neo-Tokyo Academy — Midnight Ink (Dark Theme)
// ============================================================================
val AcademyCyanDark = Color(0xFF38BDF8)
val AcademyOnCyanDark = Color(0xFF031926)
val AcademyCyanContainerDark = Color(0xFF0C3652)
val AcademyOnCyanContainerDark = Color(0xFFB8EAFF)

val SakuraRoseDark = Color(0xFFFB7185)
val SakuraOnRoseDark = Color(0xFF3F0714)
val SakuraRoseContainerDark = Color(0xFF4C1223)
val SakuraOnRoseContainerDark = Color(0xFFFFD6DD)

val LanternGoldDark = Color(0xFFFBBF24)
val LanternOnGoldDark = Color(0xFF361B00)
val LanternGoldContainerDark = Color(0xFF472C04)
val LanternOnGoldContainerDark = Color(0xFFFDE68A)

val ErrorDark = Color(0xFFFF6B81)
val OnErrorDark = Color(0xFF450A14)
val ErrorContainerDark = Color(0xFF5A1623)
val OnErrorContainerDark = Color(0xFFFFD8DF)

val BackgroundDark = Color(0xFF080B14)
val OnBackgroundDark = Color(0xFFF1F5F9)
val SurfaceDark = Color(0xFF101626)
val OnSurfaceDark = Color(0xFFF1F5F9)
val SurfaceVariantDark = Color(0xFF172036)
val OnSurfaceVariantDark = Color(0xFF94A3B8)
val OutlineDark = Color(0xFF33415F)
val OutlineVariantDark = Color(0xFF24304D)

// ============================================================================
// Semantic Neo-Tokyo Academy Tokens (Gradients, Scrims & Glass Hairlines)
// ============================================================================
object AcademyColors {
    val cyanElectric = Color(0xFF22D3EE)
    val sakuraGlow = Color(0xFFFB7185)
    val lanternWarm = Color(0xFFFBBF24)
    val studioBezelDark = Color(0xFF060911)
    val onlineEmerald = Color(0xFF34D399)

    @Composable
    fun heroScrimBrush(isDark: Boolean = LocalIsDarkTheme.current): Brush {
        return if (isDark) {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xB8080B14),
                    Color(0xD90D1426),
                    Color(0xF5101626)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xA60F172A),
                    Color(0xCF142038),
                    Color(0xEB182640)
                )
            )
        }
    }

    @Composable
    fun accentStripeBrush(isDark: Boolean = LocalIsDarkTheme.current): Brush {
        val c1 = if (isDark) AcademyCyanDark else AcademyCyanLight
        val c2 = if (isDark) SakuraRoseDark else SakuraRoseLight
        return Brush.verticalGradient(colors = listOf(c1, c2))
    }

    @Composable
    fun horizontalAccentBrush(isDark: Boolean = LocalIsDarkTheme.current): Brush {
        val c1 = if (isDark) AcademyCyanDark else AcademyCyanLight
        val c2 = if (isDark) cyanElectric else Color(0xFF0EA5E9)
        val c3 = if (isDark) SakuraRoseDark else SakuraRoseLight
        return Brush.horizontalGradient(colors = listOf(c1, c2, c3))
    }

    @Composable
    fun waifuRingBrush(isDark: Boolean = LocalIsDarkTheme.current): Brush {
        val rose = if (isDark) SakuraRoseDark else SakuraRoseLight
        val cyan = if (isDark) AcademyCyanDark else AcademyCyanLight
        return Brush.linearGradient(colors = listOf(rose, cyan))
    }

    @Composable
    fun glassBorderColor(isDark: Boolean = LocalIsDarkTheme.current): Color {
        return if (isDark) Color(0xFF2B3A5C) else Color(0xFFDCD3C6)
    }

    @Composable
    fun navBarContainer(isDark: Boolean = LocalIsDarkTheme.current): Color {
        return if (isDark) Color(0xF2101626) else Color(0xF5FFFFFF)
    }
}

data class SubjectAccentOption(
    val key: String,
    val label: String,
    val lightColor: Color,
    val darkColor: Color
)

object SubjectAccents {
    val options = listOf(
        SubjectAccentOption("blue", "Blue", Color(0xFF0284C7), Color(0xFF38BDF8)),
        SubjectAccentOption("emerald", "Emerald", Color(0xFF059669), Color(0xFF34D399)),
        SubjectAccentOption("indigo", "Indigo", Color(0xFF4F46E5), Color(0xFF818CF8)),
        SubjectAccentOption("amber", "Amber", Color(0xFFD97706), Color(0xFFFBBF24)),
        SubjectAccentOption("teal", "Teal", Color(0xFF0E7490), Color(0xFF22D3EE)),
        SubjectAccentOption("rose", "Rose", Color(0xFFE11D48), Color(0xFFFB7185))
    )

    fun colorFor(key: String, isDark: Boolean): Color {
        val found = options.firstOrNull { it.key == key } ?: options.first()
        return if (isDark) found.darkColor else found.lightColor
    }
}
