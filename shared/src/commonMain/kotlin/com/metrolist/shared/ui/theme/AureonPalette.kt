package com.metrolist.shared.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Avyra Obsidian Liquid Glass palette.
 *
 * Primary accents now dynamically follow the currently playing track's artwork via
 * [androidx.compose.material3.MaterialTheme.colorScheme]; these tokens provide the
 * smoked obsidian glass surfaces, crisp hairline rims, and the emerald-neon fallback
 * accent when no artwork seed colour is active. Existing property names are kept for
 * source compatibility across call sites.
 */
object Aureon {
    /** Default emerald-neon accent used before artwork colours resolve. */
    val Peach = Color(0xFF20CE5E)
    val PeachDeep = Color(0xFF0FA84A)
    val OnPeach = Color(0xFF03130A)

    /** Secondary glass control fill (previous / next, share, like). */
    val Maroon = Color(0xFF1C1A1D)
    val MaroonDeep = Color(0xFF121013)
    val OnMaroon = Color.White

    /** Small round smoked-glass controls around the player (queue, sleep timer, more, …). */
    val ControlCircle = Color(0xFF141316)
    val ControlCircleBorder = Color(0x2EFFFFFF)

    /** Obsidian smoked-glass card tokens on pure OLED black. */
    val GlassSurface = Color(0xFF0B0B0D)
    val GlassSurfaceElevated = Color(0xFF141417)
    val GlassBorder = Color(0x29FFFFFF)
    val GlassRimHighlight = Color(0x4DFFFFFF)

    /** Cards on the black canvas. */
    val Card = Color(0xFF0D0D10)
    val CardElevated = Color(0xFF151519)
    val CardBorder = Color(0x24FFFFFF)

    val TextGrey = Color(0xFFA8ADB8)
    val TextDim = Color(0xFF6E7382)

    /** Section accents. */
    val Blue = Color(0xFF3E8BFF)
    val Indigo = Color(0xFF7C6CF0)
    val Green = Color(0xFF20CE5E)
    val Rose = Color(0xFFCB80A9)
    val RoseDeep = Color(0xFF9E2C52)
    val Amber = Color(0xFFF59E0B)
    val AmberLight = Color(0xFFFFD54F)

    /** Streak card background — deep obsidian emerald glass. */
    val StreakGradient: List<Color> = listOf(Color(0xFF0E2A1A), Color(0xFF0B1A12), Color(0xFF070A08))
    val StreakBrush: Brush = Brush.linearGradient(StreakGradient)
    val StreakBorder = Color(0xFF20CE5E)
}
