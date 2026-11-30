package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// ============================================================================
// Emerald-Obsidian & Electric Lime — Warm Mint Daylight (Light Theme)
// ============================================================================
val AcademyLimeLight = Color(0xFF159922)
val AcademyOnLimeLight = Color(0xFFFFFFFF)
val AcademyLimeContainerLight = Color(0xFFDCFBDD)
val AcademyOnLimeContainerLight = Color(0xFF063D0D)

val EmeraldMintLight = Color(0xFF059669)
val EmeraldOnMintLight = Color(0xFFFFFFFF)
val EmeraldMintContainerLight = Color(0xFFD1FAE5)
val EmeraldOnMintContainerLight = Color(0xFF064E3B)

val LanternGoldLight = Color(0xFFD97706)
val LanternOnGoldLight = Color(0xFFFFFFFF)
val LanternGoldContainerLight = Color(0xFFFEF3C7)
val LanternOnGoldContainerLight = Color(0xFF78350F)

val ErrorLight = Color(0xFFDC2626)
val OnErrorLight = Color(0xFFFFFFFF)
val ErrorContainerLight = Color(0xFFFEE2E2)
val OnErrorContainerLight = Color(0xFF991B1B)

val BackgroundLight = Color(0xFFF2F6F3)
val OnBackgroundLight = Color(0xFF0B140E)
val SurfaceLight = Color(0xFFFFFFFF)
val OnSurfaceLight = Color(0xFF0B140E)
val SurfaceVariantLight = Color(0xFFE5EDE7)
val OnSurfaceVariantLight = Color(0xFF435749)
val OutlineLight = Color(0xFFB4C5B9)
val OutlineVariantLight = Color(0xFFD4E0D7)

// ============================================================================
// Emerald-Obsidian & Electric Lime (Reference Image 1 Dark Theme)
// ============================================================================
val AcademyLimeDark = Color(0xFF53F53B)
val AcademyOnLimeDark = Color(0xFF061508)
val AcademyLimeContainerDark = Color(0xFF153819)
val AcademyOnLimeContainerDark = Color(0xFFA7FF98)

val EmeraldMintDark = Color(0xFF34D399)
val EmeraldOnMintDark = Color(0xFF042218)
val EmeraldMintContainerDark = Color(0xFF103226)
val EmeraldOnMintContainerDark = Color(0xFFA7F3D0)

val LanternGoldDark = Color(0xFFFBBF24)
val LanternOnGoldDark = Color(0xFF361B00)
val LanternGoldContainerDark = Color(0xFF422C08)
val LanternOnGoldContainerDark = Color(0xFFFDE68A)

val ErrorDark = Color(0xFFFF6B81)
val OnErrorDark = Color(0xFF450A14)
val ErrorContainerDark = Color(0xFF4C1420)
val OnErrorContainerDark = Color(0xFFFFD8DF)

val BackgroundDark = Color(0xFF050A07)
val OnBackgroundDark = Color(0xFFF3F8F4)
val SurfaceDark = Color(0xFF101913)
val OnSurfaceDark = Color(0xFFF3F8F4)
val SurfaceVariantDark = Color(0xFF17241C)
val OnSurfaceVariantDark = Color(0xFF9CB0A3)
val OutlineDark = Color(0xFF314739)
val OutlineVariantDark = Color(0xFF213328)

// ============================================================================
// Semantic Emerald-Obsidian Tokens (Atmospheric Glows, Frosted Glass & Accents)
// ============================================================================
object AcademyColors {
    val electricLime = Color(0xFF53F53B)
    val limeInk = Color(0xFF061508)
    val cyanElectric = Color(0xFF53F53B)
    val sakuraGlow = Color(0xFF34D399)
    val lanternWarm = Color(0xFFFBBF24)
    val studioBezelDark = Color(0xFF000000)
    val onlineEmerald = Color(0xFF53F53B)
    val topGlowEmerald = Color(0xFF0B351C)
    val frostedCardOverlayDark = Color(0xD9101B14)
    val frostedCardOverlayLight = Color(0xEBEDF5EF)

    @Composable
    fun backdropBrush(isDark: Boolean = LocalIsDarkTheme.current): Brush {
        return if (isDark) {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF0C341D),
                    Color(0xFF071B10),
                    Color(0xFF050A07),
                    Color(0xFF050A07)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFE3F2E7),
                    Color(0xFFF2F6F3),
                    Color(0xFFF2F6F3)
                )
            )
        }
    }

    @Composable
    fun heroScrimBrush(isDark: Boolean = LocalIsDarkTheme.current): Brush {
        return if (isDark) {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0x33050A07),
                    Color(0xA608120C),
                    Color(0xEB0A140E)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0x38050A07),
                    Color(0xAD09140D),
                    Color(0xEB0C1A11)
                )
            )
        }
    }

    @Composable
    fun accentStripeBrush(isDark: Boolean = LocalIsDarkTheme.current): Brush {
        val c1 = if (isDark) AcademyLimeDark else AcademyLimeLight
        val c2 = if (isDark) EmeraldMintDark else EmeraldMintLight
        return Brush.verticalGradient(colors = listOf(c1, c2))
    }

    @Composable
    fun horizontalAccentBrush(isDark: Boolean = LocalIsDarkTheme.current): Brush {
        val c1 = if (isDark) AcademyLimeDark else AcademyLimeLight
        val c2 = if (isDark) EmeraldMintDark else EmeraldMintLight
        return Brush.horizontalGradient(colors = listOf(c1, c2, c1.copy(alpha = 0.7f)))
    }

    @Composable
    fun waifuRingBrush(isDark: Boolean = LocalIsDarkTheme.current): Brush {
        val lime = if (isDark) AcademyLimeDark else AcademyLimeLight
        val emerald = if (isDark) EmeraldMintDark else EmeraldMintLight
        return Brush.linearGradient(colors = listOf(lime, emerald))
    }

    @Composable
    fun glassBorderColor(isDark: Boolean = LocalIsDarkTheme.current): Color {
        return if (isDark) Color(0x2BFFFFFF) else Color(0xFFD2DFD5)
    }

    @Composable
    fun glassCardSurface(isDark: Boolean = LocalIsDarkTheme.current): Color {
        return if (isDark) Color(0xCC0D1811) else Color(0xF5FFFFFF)
    }

    @Composable
    fun glassElevatedSurface(isDark: Boolean = LocalIsDarkTheme.current): Color {
        return if (isDark) Color(0xE0132219) else Color(0xFFFFFFFF)
    }

    @Composable
    fun glassCircleContainer(isDark: Boolean = LocalIsDarkTheme.current): Color {
        return if (isDark) Color(0x26FFFFFF) else Color(0xD9FFFFFF)
    }

    @Composable
    fun sheetCardSurface(isDark: Boolean = LocalIsDarkTheme.current): Color {
        return if (isDark) Color(0xFF0E1812) else Color(0xFFFFFFFF)
    }

    @Composable
    fun bentoTileSurface(isDark: Boolean = LocalIsDarkTheme.current): Color {
        return if (isDark) Color(0xCC111E16) else Color(0xF5F7FBF8)
    }

    @Composable
    fun navBarContainer(isDark: Boolean = LocalIsDarkTheme.current): Color {
        return if (isDark) Color(0xF50B130E) else Color(0xF7FFFFFF)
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
        SubjectAccentOption("emerald", "Emerald", Color(0xFF159922), Color(0xFF53F53B)),
        SubjectAccentOption("indigo", "Indigo", Color(0xFF4F46E5), Color(0xFF818CF8)),
        SubjectAccentOption("amber", "Amber", Color(0xFFD97706), Color(0xFFFBBF24)),
        SubjectAccentOption("teal", "Teal", Color(0xFF0D9488), Color(0xFF34D399)),
        SubjectAccentOption("rose", "Rose", Color(0xFFE11D48), Color(0xFFFB7185))
    )

    fun colorFor(key: String, isDark: Boolean): Color {
        val found = options.firstOrNull { it.key == key } ?: options.first()
        return if (isDark) found.darkColor else found.lightColor
    }
}
