package com.metrolist.shared.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import coil3.BitmapImage
import coil3.Image
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import coil3.size.Precision
import com.metrolist.shared.ui.navigation.LocalNavigationBusy
import com.metrolist.shared.ui.player.LocalPlayerTrackArtwork
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.cos
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds

internal data class LayerArt(
    val painter: Painter,
    val pixelWidth: Float?,
    val pixelHeight: Float?,
    val image: Image? = null,
)

@Composable
internal expect fun PlatformLiquidBackgroundCanvas(
    modifier: Modifier,
    activeArt: LayerArt,
    previousArt: LayerArt?,
    crossfadeAlpha: () -> Float,
    rotationTimeMs: () -> Long,
    isLightTheme: Boolean,
)

private val liquidArtCache = mutableMapOf<String, LayerArt>()
private var lastRenderedArt: LayerArt? = null
private var globalLiquidRotationTimeMs = 0L

private fun cacheLiquidArt(
    key: String,
    art: LayerArt,
) {
    if (liquidArtCache.size >= 8) {
        val firstKey = liquidArtCache.keys.firstOrNull()
        if (firstKey != null) liquidArtCache.remove(firstKey)
    }
    liquidArtCache[key] = art
}

internal fun clearLiquidBackgroundArtCache() {
    liquidArtCache.clear()
    lastRenderedArt = null
}

@Composable
fun LiquidBackground(
    artworkUrl: String?,
    modifier: Modifier = Modifier,
    isLyricsVisible: Boolean = false,
    animate: Boolean = true,
    isPlaying: Boolean = true,
    visible: Boolean = true,
) {
    val isLightTheme = MaterialTheme.colorScheme.surface.luminance() >= 0.5f
    val prepared = LocalPlayerTrackArtwork.current?.takeIf { it.url == artworkUrl }
    val context = LocalPlatformContext.current
    val request =
        remember(artworkUrl, context) {
            ImageRequest
                .Builder(context)
                .data(artworkUrl)
                .size(256, 256)
                .precision(Precision.INEXACT)
                .build()
        }
    val painterState =
        if (prepared == null) {
            val painter = key(artworkUrl) { rememberAsyncImagePainter(model = request) }
            val state by painter.state.collectAsState()
            state
        } else {
            null
        }
    val incomingArt =
        remember(prepared, painterState) {
            if (prepared != null) {
                prepared.bitmap?.let { LayerArt(BitmapPainter(it), it.width.toFloat(), it.height.toFloat(), prepared.image) }
            } else {
                (painterState as? AsyncImagePainter.State.Success)?.let { state ->
                    val bitmapImage = state.result.image as? BitmapImage
                    LayerArt(state.painter, bitmapImage?.width?.toFloat(), bitmapImage?.height?.toFloat(), state.result.image)
                }
            }
        }

    var activeArt by remember {
        mutableStateOf(if (prepared != null) incomingArt else artworkUrl?.let { liquidArtCache[it] })
    }
    var previousArt by remember {
        mutableStateOf(if (prepared == null && !artworkUrl.isNullOrBlank() && activeArt == null) lastRenderedArt else null)
    }
    val crossfadeAlpha =
        remember {
            Animatable(if (activeArt != null && previousArt != null) 0f else 1f)
        }

    LaunchedEffect(artworkUrl, painterState, prepared, incomingArt) {
        if (artworkUrl.isNullOrBlank() || painterState is AsyncImagePainter.State.Error) {
            activeArt = null
            previousArt = null
            lastRenderedArt = null
            crossfadeAlpha.snapTo(1f)
        } else if (incomingArt != null) {
            val newArt = incomingArt
            if (prepared == null) {
                cacheLiquidArt(artworkUrl, newArt)
                lastRenderedArt = newArt
            }

            val prev = activeArt ?: previousArt
            if (prev != null && (prev.painter != newArt.painter || prev.image != newArt.image)) {
                previousArt = prev
                activeArt = newArt
                crossfadeAlpha.snapTo(0f)
                crossfadeAlpha.animateTo(1f, tween(1000))
                previousArt = null
            } else {
                previousArt = null
                activeArt = newArt
                crossfadeAlpha.snapTo(1f)
            }
        }
    }

    val rotationTimeMs = remember { mutableLongStateOf(globalLiquidRotationTimeMs) }
    val visibility = LocalVisualWorkActive.current
    val frameInterval = maxOf(50.milliseconds, LocalDecorativeAnimationInterval.current)
    // Steps no longer wait on the frame clock, which was what paused them on Android once stopped.
    val started =
        LocalLifecycleOwner.current.lifecycle
            .currentStateAsState()
            .value
            .isAtLeast(Lifecycle.State.STARTED)
    // A page change moves the whole backdrop, so the rotating liquid render (which re-runs its blurred
    // layers every frame) would be drawn twice over while both pages are on screen. Freeze the rotation for
    // the length of the move: nothing is invalidated per frame, and it resumes from the same phase.
    val navigating = LocalNavigationBusy.current
    val rotationEnabled = animate && isPlaying && visible && started && !navigating
    LaunchedEffect(rotationEnabled, visibility, frameInterval) {
        if (!rotationEnabled) return@LaunchedEffect
        visibility.collectLatest { shown ->
            if (!shown) return@collectLatest
            val origin = playbackAnimationOrigin.elapsedNow().inWholeMilliseconds - rotationTimeMs.longValue
            while (true) {
                withPlaybackAnimationFrame(frameInterval) {
                    val cur = it - origin
                    rotationTimeMs.longValue = cur
                    globalLiquidRotationTimeMs = cur
                }
            }
        }
    }
    val readRotation = remember { { rotationTimeMs.longValue } }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .clipToBounds(),
    ) {
        val hasActive = activeArt != null
        val currentActive =
            if ((prepared != null && incomingArt == null) || artworkUrl.isNullOrBlank() ||
                painterState is AsyncImagePainter.State.Error
            ) {
                null
            } else {
                activeArt ?: previousArt
            }
        val currentPrev = if (hasActive) previousArt else null

        if (currentActive != null) {
            PlatformLiquidBackgroundCanvas(
                modifier = Modifier.fillMaxSize(),
                activeArt = currentActive,
                previousArt = currentPrev,
                crossfadeAlpha = { if (hasActive) crossfadeAlpha.value else 1f },
                rotationTimeMs = readRotation,
                isLightTheme = isLightTheme,
            )
        } else {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(
                            if (isLightTheme) {
                                Brush.verticalGradient(listOf(Color.White, Color(0xFFE9ECF3)))
                            } else {
                                Brush.verticalGradient(listOf(Color(0xFF12151F), Color(0xFF090B10), Color.Black))
                            },
                        ),
            )
        }

        // Modern "alive" finish over the liquid artwork: slow-drifting light
        // glows and a faint diagonal sheen give the glass surfaces above
        // (pill bar, mini player, menus, cards) living colour to refract,
        // while soft top/bottom shades keep status text and the pill legible.
        // The phase rides the same rotation clock as the artwork layers, so
        // the overlay freezes with them during page transitions for free.
        Canvas(modifier = Modifier.fillMaxSize()) {
            val t = readRotation().toFloat()
            val w = size.width
            val h = size.height
            val maxDim = maxOf(w, h)
            if (!isLightTheme) {
                val a1 = t * 0.00013369f // ~47s period
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.17f), Color.Transparent),
                        center = Offset(w * (0.24f + 0.08f * sin(a1)), h * (0.18f + 0.05f * cos(a1 * 0.83f))),
                        radius = maxDim * 0.55f,
                    ),
                )
                val a2 = t * 0.00016109f // ~39s period
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.10f), Color.Transparent),
                        center = Offset(w * (0.82f + 0.07f * cos(a2)), h * (0.62f + 0.06f * sin(a2))),
                        radius = maxDim * 0.50f,
                    ),
                )
                // Diagonal sheen sweeping slowly across the upper half.
                val sheenX = w * (0.55f + 0.35f * sin(t * 0.00010301f)) // ~61s period
                drawRect(
                    Brush.linearGradient(
                        colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.07f), Color.Transparent),
                        start = Offset(sheenX - w * 0.35f, 0f),
                        end = Offset(sheenX + w * 0.35f, h * 0.55f),
                    ),
                )
            }
            // Legibility shades: gentle at the very top (status bar) and
            // pooling at the bottom behind the floating pill/mini player.
            drawRect(
                Brush.verticalGradient(
                    colors = listOf(Color.Black.copy(alpha = if (isLightTheme) 0.10f else 0.22f), Color.Transparent),
                    startY = 0f,
                    endY = h * 0.18f,
                ),
            )
            drawRect(
                Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = if (isLightTheme) 0.12f else 0.20f)),
                    startY = h * 0.70f,
                    endY = h,
                ),
            )
        }
    }
}
