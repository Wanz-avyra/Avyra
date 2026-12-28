package com.metrolist.shared.ui.utils

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Compatibility wrapper for existing ScrollReveal call sites.
 *
 * The scroll-reveal animation is intentionally disabled. Content is composed immediately and
 * the caller's modifier is preserved, but no visibility state, animation, or graphics layer is
 * created. Page state such as lazy-list scroll position and saveable UI state belongs to the
 * page itself and is not affected by this wrapper.
 */
@Composable
fun ScrollReveal(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier) {
        content()
    }
}
