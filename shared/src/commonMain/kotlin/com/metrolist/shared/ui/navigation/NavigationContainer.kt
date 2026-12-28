package com.metrolist.shared.ui.navigation

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer

class NavigationContainerState {
    val input = NavigationInputState()
    var change by mutableStateOf<NavigationChange?>(null)
        internal set
    internal var pendingPageOrigin: TransformOrigin? = null
    internal var pendingAlbumArtworkSource: String? = null
    private val pageOrigins = mutableMapOf<Screen, TransformOrigin>()
    private val albumArtworkVisibilityChecks = mutableMapOf<String, () -> Boolean>()
    internal var activeAlbumArtworkKey by mutableStateOf<String?>(null)
        private set
    private var activeAlbumArtworkVisible by mutableStateOf(false)
    internal var pendingPopup: NavigationPopupOrigin? = null

    // How many pages are mid enter/exit animation right now. Non-zero means the app is moving a page, and
    // everything expensive (backdrop blur, per-frame decorative animation, the rotating liquid render) should
    // be on its cheap path: the moving page is a moving backdrop, so any live refraction of it has to be
    // re-sampled every frame, and the Haze source the bar / mini player / glass panels sample would be
    // re-captured every frame too. Exposed as a plain Boolean so consumers read one stable value.
    private var navigatingWork by mutableStateOf(0)
    internal val navigationBusy: Boolean
        get() = navigatingWork > 0

    internal fun beginNavigationWork() {
        navigatingWork++
    }

    internal fun endNavigationWork() {
        if (navigatingWork > 0) navigatingWork--
    }

    internal fun takePopupSource(): NavigationPopupOrigin? = pendingPopup.also { pendingPopup = null }

    internal fun registerAlbumArtworkVisibility(
        key: String,
        check: () -> Boolean,
    ) {
        albumArtworkVisibilityChecks[key] = check
        if (key == activeAlbumArtworkKey && !activeAlbumArtworkVisible) {
            activeAlbumArtworkVisible = check()
        }
    }

    internal fun unregisterAlbumArtworkVisibility(
        key: String,
        check: () -> Boolean,
        route: Screen?,
    ) {
        if (albumArtworkVisibilityChecks[key] === check) {
            albumArtworkVisibilityChecks.remove(key)
        }
        if (key == activeAlbumArtworkKey) {
            val openingAlbum = change?.takeUnless { it.isPop }?.destination as? Screen.Album
            val openingKey = openingAlbum?.artworkSource?.let { albumArtworkKey(openingAlbum.id, it) }
            if (change?.destination == route || openingKey != key) {
                activeAlbumArtworkVisible = false
            }
        }
    }

    internal fun updateActiveAlbumArtworkVisibility(
        key: String,
        visible: Boolean,
    ) {
        if (key == activeAlbumArtworkKey && activeAlbumArtworkVisible != visible) {
            activeAlbumArtworkVisible = visible
        }
    }

    internal fun navigate(
        change: NavigationChange,
        reuseOrigin: Boolean = false,
    ) {
        val gesturePop = change.isPop && input.backInProgress
        input.reset()
        val album = (if (change.isPop) change.source else change.destination) as? Screen.Album
        // A back gesture already moved the artwork with its page, so the rest of that pop must not morph it.
        val key = album?.artworkSource?.takeUnless { gesturePop }?.let { albumArtworkKey(album.id, it) }
        activeAlbumArtworkKey = key
        activeAlbumArtworkVisible =
            if (key == null || change.isPop) {
                false
            } else {
                albumArtworkVisibilityChecks[key]?.invoke() == true
            }
        if (!change.isPop && (!reuseOrigin || change.destination !in pageOrigins)) {
            pageOrigins[change.destination] = pendingPageOrigin ?: TransformOrigin.Center
        }
        pendingPageOrigin = null
        pendingAlbumArtworkSource = null
        pendingPopup = null
        this.change = change
    }

    fun pageOrigin(route: Screen?): TransformOrigin = pageOrigins[route] ?: TransformOrigin.Center

    fun pagePattern(
        source: Screen?,
        destination: Screen?,
    ): NavigationPattern = navigationPattern(source, destination)

    internal val elementPattern: NavigationPattern
        get() {
            // NavDisplay scales and fades the page during a back drag, but the overlay draws a shared element outside it.
            if (input.backInProgress) return NavigationPattern.Default
            val edge = change ?: return NavigationPattern.Default
            val album = (if (edge.isPop) edge.source else edge.destination) as? Screen.Album ?: return edge.pattern
            val key = album.artworkSource?.let { albumArtworkKey(album.id, it) }
            return edge.pattern.takeIf { key != null && key == activeAlbumArtworkKey && activeAlbumArtworkVisible }
                ?: NavigationPattern.Default
        }
}

val LocalNavigationContainerState = staticCompositionLocalOf<NavigationContainerState?> { null }
val LocalNavigationRoute = staticCompositionLocalOf<Screen?> { null }

/** Render-to-layer marker used while a page is sliding; see [NavigationDestination]. */
private val PageSlideLayer = Modifier.graphicsLayer { }

@Composable
fun NavigationDestination(
    route: Screen,
    visibility: AnimatedVisibilityScope,
    content: @Composable () -> Unit,
) {
    val container = LocalNavigationContainerState.current
    val input = container?.input
    val settled = visibility.transition.acceptsInput(EnterExitState.Visible)
    CompositionLocalProvider(
        LocalNavVisibilityScope provides visibility,
        LocalNavigationRoute provides route,
        LocalAlbumArtworkSource provides (route as? Screen.Album)?.artworkSource,
    ) {
        // Pages are transparent at rest; an opaque page while it animates keeps the other page from showing through
        // everything but this page's images during the crossfade. NavDisplay defers its transition during a
        // predictive back drag, so the transition states only diverge once the gesture commits.
        val animating = visibility.transition.currentState != visibility.transition.targetState || input?.backInProgress == true
        // Publish the page's animation window so the cheap render path is switched on for everything that is
        // drawn during the move (this page, the page it is sliding over, and the bar / mini player on top).
        DisposableEffect(container, animating) {
            if (animating) container?.beginNavigationWork()
            onDispose { if (animating) container?.endNavigationWork() }
        }
        // While the page is moving, the page itself is a moving backdrop for its own glass, so every blur
        // would be re-sampled per frame. Tell the heavy surfaces to use their cheap path for the duration
        // of the move (see LocalNavigationBusy).
        CompositionLocalProvider(LocalNavigationBusy provides animating) {
            Box(
                Modifier
                    .fillMaxSize()
                    // A page that is being moved is recorded into its own layer once and then only translated
                    // frame to frame. Without this, every frame of the slide re-records the whole page's draw
                    // commands (background, cards, gradients, text) on the CPU, twice — once for the page
                    // coming in and once for the page going out. The layer is dropped the moment the page
                    // settles, so nothing is left paying for it at rest.
                    .then(if (animating) Modifier.clipToBounds().then(PageSlideLayer) else Modifier)
                    .then(if (animating) Modifier.background(MaterialTheme.colorScheme.background) else Modifier)
                    .blockInput(!(input?.acceptsInput(settled) ?: settled)),
            ) { content() }
        }
    }
}
