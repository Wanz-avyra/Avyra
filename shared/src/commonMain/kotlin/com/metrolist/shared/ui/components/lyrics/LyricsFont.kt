/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components.lyrics

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.text.font.FontFamily

/**
 * Optional typeface override for player lyrics, kept separate from the UI font.
 * When `null`, lyrics follow the active UI font (`MaterialTheme.typography`).
 */
val LocalLyricsFontFamily = compositionLocalOf<FontFamily?> { null }
