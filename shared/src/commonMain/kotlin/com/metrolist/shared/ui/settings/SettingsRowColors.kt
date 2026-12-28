package com.metrolist.shared.ui.settings

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.metrolist.shared.ui.theme.Aureon

fun ColorScheme.settingsRowContainerColor(pressed: Boolean = false): Color {
    // Smoked Obsidian Liquid Glass rows stay visibly distinct even when pureBlack collapses
    // Material surface containers to #000000.
    val base = if (pressed) Aureon.GlassSurfaceElevated else Aureon.GlassSurface
    return base.copy(alpha = if (pressed) 0.94f else SettingsRowGlassAlpha)
}

/** Opacity of a resting settings row; pressed rows turn more solid for feedback. */
const val SettingsRowGlassAlpha = 0.72f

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
