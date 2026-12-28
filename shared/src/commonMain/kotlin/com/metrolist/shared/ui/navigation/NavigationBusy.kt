package com.metrolist.shared.ui.navigation

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * True while the page around it is entering or leaving (a page change, or a predictive-back drag).
 *
 * Page changes are a full-width slide, so both pages are on screen and redrawn every frame. The expensive
 * parts of a page are its blurred backdrops: every liquid-glass panel refracts the page behind it, which
 * means the blur has to be re-sampled for the moving content on every frame of the animation. That is what
 * made transitions drop frames on weaker GPUs. Every heavy surface reads this flag and falls back to a
 * cheap equivalent (a plain veil instead of a live refraction, a frozen decorative frame instead of a
 * running animation) for the duration of the move, then goes back to the full-quality rendering the moment
 * the page settles. The difference is invisible mid-slide and saves most of the per-frame cost.
 */
val LocalNavigationBusy = staticCompositionLocalOf { false }
