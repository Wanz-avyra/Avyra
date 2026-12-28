package com.metrolist.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.metrolist.shared.ui.navigation.Screen

/**
 * Obsidian Liquid Glass ambient backdrop: pulls its tint dynamically from the active song's
 * artwork via [MaterialTheme.colorScheme.primary] and [MaterialTheme.colorScheme.tertiary],
 * fading smoothly into pure OLED black. Static vertical gradient with zero live blur so slide
 * transitions stay silky-smooth at 120 Hz.
 */
@Composable
fun PageAccentBackdrop(
    route: Screen?,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val isTopLevel =
        when (route) {
            Screen.Home, Screen.Search, Screen.Library, Screen.Profile -> true
            else -> false
        }
    val topAlpha = if (isTopLevel) 0.24f else 0.14f
    val midAlpha = if (isTopLevel) 0.10f else 0.05f
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to colors.primary.copy(alpha = topAlpha),
                        0.26f to colors.tertiary.copy(alpha = midAlpha),
                        0.56f to Color.Transparent,
                        1.0f to Color.Transparent,
                    ),
                ),
    ) {
        content()
    }
}
