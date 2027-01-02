package com.metrolist.shared.ui.navigation

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import com.metrolist.shared.ui.components.IosDurationFastMs
import com.metrolist.shared.ui.components.IosDurationNormalMs
import com.metrolist.shared.ui.components.IosDurationSlowMs
import com.metrolist.shared.ui.components.IosEasingEnter
import com.metrolist.shared.ui.components.IosEasingExit
import com.metrolist.shared.ui.components.IosEasingStandard
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.Dp

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalNavSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

class NavOverlayCoordinates {
    var coordinates: LayoutCoordinates? = null
    var contentCoordinates: LayoutCoordinates? = null

    val radii = mutableStateMapOf<String, Dp>()
}

val LocalNavOverlayCoordinates = staticCompositionLocalOf<NavOverlayCoordinates?> { null }

val LocalNavVisibilityScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

@Immutable
class NavigationMotion internal constructor(
    private val scheme: MotionScheme,
    val enabled: Boolean = true,
    val pageTransitionsEnabled: Boolean = false,
) {
    // Page moves stay physical but tight: a springy glide with almost no overshoot, so pages feel
    // light and settle fast instead of drifting.
    internal val effectsSpec: FiniteAnimationSpec<Float> = tween(IosDurationNormalMs, easing = IosEasingStandard)
    internal val spatialSpec: FiniteAnimationSpec<Float> = spring(dampingRatio = 0.9f, stiffness = 700f)
    // Page slides are position animations, so they need a spec for pixel offsets. A spring here started
    // abruptly and kept creeping at the end, which read as a jerk followed by a long tail; a single eased
    // tween glides in and settles on an exact frame, so the move feels smooth and finishes predictably.
    internal val slideSpec: FiniteAnimationSpec<IntOffset> =
        tween(durationMillis = SLIDE_DURATION_MS, easing = IosEasingStandard)

    private companion object {
        /** One page slide. Short enough to feel immediate, long enough to read as a clean glide. */
        const val SLIDE_DURATION_MS = IosDurationSlowMs
    }

    val popupEnter: EnterTransition
        get() = if (enabled) fadeIn(effectsSpec) + scaleIn(spatialSpec, initialScale = 0.8f) else EnterTransition.None
    val popupExit: ExitTransition
        get() = if (enabled) fadeOut(effectsSpec) else ExitTransition.None

    @Suppress("UNUSED_PARAMETER")
    fun transition(
        pattern: NavigationPattern = NavigationPattern.Default,
        isPop: Boolean = false,
        origin: TransformOrigin = TransformOrigin.Center,
        tabSwitch: Boolean = false,
        tabDirection: Int = 1,
    ): ContentTransform {
        // Album/playlist opens keep their shared-element flight: quickly clear the outgoing page
        // before bringing the destination in so the two screens never double-expose on top of each other.
        if (enabled && pattern == NavigationPattern.Expressive) {
            return fadeIn(tween(durationMillis = IosDurationNormalMs, delayMillis = 60, easing = IosEasingEnter)) togetherWith
                fadeOut(tween(durationMillis = IosDurationFastMs, easing = IosEasingExit))
        }
        if (!pageTransitionsEnabled) return EnterTransition.None togetherWith ExitTransition.None
        // Edge-to-edge side-by-side slide (100% in, -100% out on the exact same curve) so the two
        // pages travel next to each other like adjacent panels and NEVER overlap or stack.
        val direction =
            when {
                tabSwitch -> tabDirection.coerceIn(-1, 1).let { if (it == 0) 1 else it }
                isPop -> -1
                else -> 1
            }
        return slideInHorizontally(slideSpec) { fullWidth -> fullWidth * direction } togetherWith
            slideOutHorizontally(slideSpec) { fullWidth -> -fullWidth * direction }
    }

    fun predictiveBackTransition(
        pattern: NavigationPattern = NavigationPattern.Default,
        origin: TransformOrigin = TransformOrigin.Center,
    ): ContentTransform = transition(pattern, isPop = true, origin = origin)

    /**
     * Whether a page change with the given pattern animates: plain pages stay instant, while the
     * expressive album/playlist flight animates whenever motion itself is enabled.
     */
    fun animatesChange(pattern: NavigationPattern): Boolean =
        pageTransitionsEnabled || (enabled && pattern == NavigationPattern.Expressive)
}

@Composable
fun rememberNavigationMotion(): NavigationMotion {
    val scheme = MaterialTheme.motionScheme
    val scale = rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
    // Page entry/exit slides and shared-element flights (album artwork, artist photo) follow
    // the platform's animation scale, and popup and sheet motion does too. Slides run on the
    // cheap translate-only path (see NavigationDestination's layer + LocalNavigationBusy), so
    // they cost a layer translation per frame — safe to keep on for every page and tab move.
    return remember(scheme, scale) {
        NavigationMotion(
            scheme,
            enabled = scale > 0f,
            pageTransitionsEnabled = scale > 0f,
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun NavSharedTransitionLayout(
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable () -> Unit,
) {
    val parent = LocalNavSharedTransitionScope.current
    val parentOverlay = LocalNavOverlayCoordinates.current
    if (parent != null) {
        Box(modifier.onPlaced { parentOverlay?.contentCoordinates = it }, contentAlignment = contentAlignment) { content() }
        return
    }
    val overlay = remember { NavOverlayCoordinates() }
    // App-wide version of the page-animation window: while any page is moving, every surface in the app
    // (including the floating bar and the mini player, which live outside the pages) takes its cheap path.
    val navigationBusy = LocalNavigationContainerState.current?.navigationBusy == true
    SharedTransitionLayout(modifier) {
        CompositionLocalProvider(
            LocalNavSharedTransitionScope provides this,
            LocalNavOverlayCoordinates provides overlay,
            LocalNavigationBusy provides navigationBusy,
        ) {
            Box(
                Modifier.fillMaxSize().resetPopupSource(LocalNavigationContainerState.current).onPlaced { overlay.coordinates = it },
                contentAlignment = contentAlignment,
            ) { content() }
        }
    }
}

@Composable
fun NavigationTransition(
    route: Screen,
    content: @Composable (Screen) -> Unit,
) {
    val savedState = rememberSaveableStateHolder()
    val containers = LocalNavigationContainerState.current
    val navigator = LocalNavigator.current
    NavSharedTransitionLayout {
        PredictiveNavigationContent(
            targetState = route,
            previousState = navigator.previousRoute ?: route,
            backEnabled = navigator.canGoBack,
            onBack = { navigator.goBack() },
            modifier = Modifier.fillMaxSize(),
            isPop = containers?.change?.isPop == true,
            pattern = { source, destination -> containers?.pagePattern(source, destination) ?: navigationPattern(source, destination) },
            origin = { containers?.pageOrigin(it) ?: TransformOrigin.Center },
        ) { destination ->
            NavigationDestination(destination, this) {
                savedState.SaveableStateProvider(destination.toString()) { content(destination) }
            }
        }
    }
}

@Composable
fun NavigationContentProvider(
    vararg values: ProvidedValue<*>,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(*values) { NavSharedTransitionLayout(content = content) }
}
