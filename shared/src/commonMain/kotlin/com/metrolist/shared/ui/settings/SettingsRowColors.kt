package com.metrolist.shared.ui.settings

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

fun ColorScheme.settingsRowContainerColor(pressed: Boolean = false): Color {
    // Clear Liquid Glass tint: keeps the refracted backdrop visible instead of covering it
    // with an opaque dark fill. Pressed rows brighten slightly for feedback.
    return Color.White.copy(alpha = if (pressed) 0.14f else SettingsRowGlassAlpha)
}

/** Opacity of a resting settings row tint; pressed rows brighten for feedback. */
const val SettingsRowGlassAlpha = 0.06f

/**
 * Dynamic OLED glass backdrop behind settings rows: artwork-tinted ambient wash fading cleanly
 * into pure black so every settings page matches the Obsidian Liquid Glass aesthetic.
 */
@Composable
fun settingsGlassBackdrop(): Brush =
    Brush.verticalGradient(
        0.0f to MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
        0.24f to MaterialTheme.colorScheme.tertiary.copy(alpha = 0.08f),
        0.55f to MaterialTheme.colorScheme.surface,
        1.0f to MaterialTheme.colorScheme.surfaceContainerLowest,
    )

/** Solid iOS system color for a settings icon tile, keyed by SF glyph name. */
fun iosSettingsIconColor(icon: ImageVector?): Color =
    when (icon?.name?.substringAfterLast('.')) {
        "Gear", "SlidersVertical", "Lock", "LockFill" -> Color(0xFF8E8E93)
        "MusicNote", "MusicNoteList" -> Color(0xFFFA2D48)
        "Photo" -> Color(0xFF32ADE6)
        "Person", "PersonCircle", "PersonCircleFill", "Link" -> Color(0xFF0A84FF)
        "Headphones" -> Color(0xFFFF9F0A)
        "Trophy" -> Color(0xFFFFD60A)
        "Puzzle" -> Color(0xFFBF5AF2)
        "PlayFill", "Gauge", "ChartLineUp", "ChartBars" -> Color(0xFF30D158)
        "Download" -> Color(0xFF0A84FF)
        "Pencil", "Bell", "BellFill" -> Color(0xFFFF453A)
        "Moon", "MoonFill" -> Color(0xFF5E5CE6)
        "ListPlus" -> Color(0xFF64D2FF)
        "ChevronRight", "ChevronLeft", "ChevronUp", "ChevronDown" -> Color(0xFF8E8E93)
        "YouTubeMusic" -> Color(0xFFFF0000)
        "Spotify" -> Color(0xFF1DB954)
        else -> Color(0xFF0A84FF)
    }
