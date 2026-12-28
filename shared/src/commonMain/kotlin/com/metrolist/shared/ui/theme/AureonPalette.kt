package com.metrolist.shared.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Avyra Obsidian Liquid Glass palette.
 *
 * Primary accents now dynamically follow the currently playing track's artwork via
 * [androidx.compose.material3.MaterialTheme.colorScheme]; these tokens provide the
 * smoked obsidian glass surfaces, crisp hairline rims, and refined sapphire fallback
 * when no artwork seed colour is active. Existing property names are kept for source
 * compatibility across call sites.
 */
object Aureon {
    /** Default sapphire-silver accent used before artwork colours resolve. */
    val Peach = Color(0xFF93B4FF)
    val PeachDeep = Color(0xFF6B8FFF)
    val OnPeach = Color(0xFF0A1430)

    /** Secondary glass control fill (previous / next, share, like). */
    val Maroon = Color(0xFF1A1F2E)
    val MaroonDeep = Color(0xFF10131D)
    val OnMaroon = Color.White

    /** Small round smoked-glass controls around the player (queue, sleep timer, more, …). */
    val ControlCircle = Color(0xFF12151E)
    val ControlCircleBorder = Color(0x2EFFFFFF)

    /** Obsidian smoked-glass card tokens on pure OLED black. */
    val GlassSurface = Color(0xFF0E1017)
    val GlassSurfaceElevated = Color(0xFF151924)
    val GlassBorder = Color(0x29FFFFFF)
    val GlassRimHighlight = Color(0x4DFFFFFF)

    /** Cards on the black canvas. */
    val Card = Color(0xFF0F1118)
    val CardElevated = Color(0xFF161A25)
    val CardBorder = Color(0x24FFFFFF)

    val TextGrey = Color(0xFFA3A7B5)
    val TextDim = Color(0xFF6E7382)

    /** Section accents. */
    val Blue = Color(0xFF2563EB)
    val Indigo = Color(0xFF6366F1)
    val Green = Color(0xFF22C55E)
    val Amber = Color(0xFFF59E0B)
    val AmberLight = Color(0xFFFFD54F)

    /** Streak card background — deep obsidian sapphire glass. */
    val StreakGradient: List<Color> = listOf(Color(0xFF18223A), Color(0xFF101424), Color(0xFF090B12))
    val StreakBrush: Brush = Brush.linearGradient(StreakGradient)
    val StreakBorder = Color(0xFF93B4FF)
}
