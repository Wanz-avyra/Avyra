package com.metrolist.shared.ui.player

import androidx.compose.ui.unit.Density
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.Modifier
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import coil3.compose.AsyncImagePainter
import com.metrolist.shared.ui.utils.toImageBitmap
import com.metrolist.shared.utils.bucketedArtworkUrl
import com.metrolist.shared.utils.videoArtworkFallbackUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext

internal class PlayerArtworkHandoff {
    var url by mutableStateOf<String?>(null)
        private set
    val artwork = MutableStateFlow<PlayerTrackArtwork?>(null)

    fun expect(url: String?) {
        if (this.url != url) {
            this.url = url
            artwork.value = null
        }
    }

    fun publish(artwork: PlayerTrackArtwork) {
        // Bucketed match, not exact string equality: the mini player loads the
        // preview thumbnail URL while the presentation expects the display
        // thumbnail — same image, different size parameters. Exact equality
        // silently dropped every publish, leaving the morph without a bitmap.
        if (miniPlayerArtworkMatches(artwork.url, url)) this.artwork.value = artwork
    }
}

internal val LocalPlayerArtworkHandoff = compositionLocalOf<PlayerArtworkHandoff?> { null }

@Composable
internal fun ShareMiniPlayerArtwork(
    url: String?,
    painter: AsyncImagePainter,
) {
    val handoff = LocalPlayerArtworkHandoff.current ?: return
    if (url == null) return
    val expectsUrl = remember(handoff, url) { derivedStateOf { handoff.url == url } }.value
    if (!expectsUrl) return
    val state by painter.state.collectAsState()
    val result = (state as? AsyncImagePainter.State.Success)?.result ?: return
    LaunchedEffect(handoff, url, result) {
        if (miniPlayerArtworkMatches(url, result.request.data as? String)) {
            val image = result.image
            val artwork = withContext(Dispatchers.IO) { PlayerTrackArtwork(url, image, image.toImageBitmap()) }
            handoff.publish(artwork)
        }
    }
}

internal fun miniPlayerArtworkMatches(
    url: String?,
    loadedUrl: String?,
): Boolean =
    url != null && loadedUrl != null &&
        bucketedArtworkUrl(videoArtworkFallbackUrl(url) ?: url, 1) == bucketedArtworkUrl(videoArtworkFallbackUrl(loadedUrl) ?: loadedUrl, 1)

internal fun Flow<PlayerTrackPresentation>.withMiniPlayerArtwork(previews: Flow<PlayerTrackArtwork?>): Flow<PlayerTrackPresentation> =
    combine(previews) { presentation, preview ->
        if (presentation.artwork.bitmap == null && presentation.artwork.image == null &&
            preview != null && miniPlayerArtworkMatches(preview.url, presentation.song?.displayThumbnail)
        ) {
            presentation.copy(artwork = preview)
        } else {
            presentation
        }
    }

/**
 * Shared-element style cover morph between the mini player and the expanded player.
 *
 * Both sides register their artwork bounds (in sheet-local pixels) plus corner radius;
 * the BottomSheet overlay then interpolates one rect between them while the sheet
 * progress runs 0 -> 1, drawing the already-loaded mini-player bitmap. The mini side
 * fades out early, the full-size side fades in at the tail, so the cover appears to
 * grow continuously out of the mini player whichever way the sheet is dragged.
 */
class PlayerArtworkMorphState {
    var sheetCoordinates: LayoutCoordinates? = null

    // Bounds are stored in ROOT coordinates at registration time and converted to
    // sheet-local coordinates at draw time. Registering used to require
    // sheetCoordinates to already be set, but the overlay that sets it is composed
    // after both artwork elements, so first-layout registrations raced it, stored
    // null, and never fired again during a drag (sheet translation is a
    // graphicsLayer, which does not re-trigger onGloballyPositioned) — the cover
    // morph silently never drew. Root rects are layout-space constants for a given
    // layout, and the sheet origin is subtracted at draw time, so the result is
    // unchanged while the morph runs.
    var miniRootBounds by mutableStateOf<Rect?>(null)
        private set
    var fullRootBounds by mutableStateOf<Rect?>(null)
        private set
    var miniCornerPx by mutableFloatStateOf(0f)
        private set
    var fullCornerPx by mutableFloatStateOf(0f)
        private set
    var progressProvider: (() -> Float)? = null

    fun progress(): Float = progressProvider?.invoke() ?: 0f

    fun registerMini(
        coordinates: LayoutCoordinates,
        shape: Shape,
        density: Density,
    ) {
        miniRootBounds = rootBounds(coordinates)
        miniCornerPx = cornerRadiusPx(shape, coordinates.size.width.toFloat(), coordinates.size.height.toFloat(), density)
    }

    fun registerFull(
        coordinates: LayoutCoordinates,
        shape: Shape,
        density: Density,
    ) {
        fullRootBounds = rootBounds(coordinates)
        fullCornerPx = cornerRadiusPx(shape, coordinates.size.width.toFloat(), coordinates.size.height.toFloat(), density)
    }

    fun miniLocalBounds(): Rect? = sheetLocalBounds(miniRootBounds)

    fun fullLocalBounds(): Rect? = sheetLocalBounds(fullRootBounds)

    private fun rootBounds(coordinates: LayoutCoordinates): Rect {
        val position = coordinates.positionInRoot()
        return Rect(
            position.x,
            position.y,
            position.x + coordinates.size.width,
            position.y + coordinates.size.height,
        )
    }

    private fun sheetLocalBounds(root: Rect?): Rect? {
        val sheet = sheetCoordinates ?: return null
        val origin = sheet.positionInRoot()
        return root?.let {
            Rect(it.left - origin.x, it.top - origin.y, it.right - origin.x, it.bottom - origin.y)
        }
    }

    private fun cornerRadiusPx(
        shape: Shape,
        width: Float,
        height: Float,
        density: Density,
    ): Float {
        val minDimension = minOf(width, height)
        if (minDimension <= 0f) return 0f
        val radius =
            when (shape) {
                CircleShape -> minDimension / 2f
                is RoundedCornerShape -> {
                    shape.topStart.toPx(Size(width, height), density)
                }
                else -> minDimension * 0.06f
            }
        return radius.coerceIn(0f, minDimension / 2f)
    }
}

val LocalPlayerArtworkMorph = compositionLocalOf<PlayerArtworkMorphState?> { null }

/** Mini-player side of the cover morph: registers bounds and fades the artwork out as the morph lands. */
fun Modifier.artworkMorphMini(
    morph: PlayerArtworkMorphState?,
    shape: Shape,
    density: Density,
): Modifier {
    if (morph == null) return this
    return this.onGloballyPositioned { morph.registerMini(it, shape, density) }
        .graphicsLayer {
            val p = morph.progress().coerceIn(0f, 1f)
            alpha = 1f - (p / 0.3f).coerceIn(0f, 1f)
        }
}

/** Full-player side of the cover morph: registers bounds and fades in only at the tail of the morph. */
fun Modifier.artworkMorphFull(
    morph: PlayerArtworkMorphState?,
    shape: Shape,
    density: Density,
): Modifier {
    if (morph == null) return this
    return this.onGloballyPositioned { morph.registerFull(it, shape, density) }
        .graphicsLayer {
            val p = morph.progress().coerceIn(0f, 1f)
            alpha = if (p >= 0.999f) 1f else ((p - 0.68f) / 0.32f).coerceIn(0f, 1f)
        }
}
