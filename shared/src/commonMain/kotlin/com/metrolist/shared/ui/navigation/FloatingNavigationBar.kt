@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ShortNavigationBarDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.christmas.snowCap
import com.metrolist.shared.ui.components.focusOutline
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch
import kotlin.math.abs

val LocalFloatingNavBar = compositionLocalOf { false }

// The floating bar refracts the content behind it, so the navigation scaffold provides the
// backdrop source while the bar is active. Null keeps the plain modifier for other layouts.
val LocalFloatingNavigationHaze = compositionLocalOf<HazeState?> { null }

@Composable
@Suppress("UNUSED_PARAMETER")
fun FloatingNavScrollEffect(listState: LazyListState) {
    // Scroll-linked navigation shrinking is intentionally disabled. Keeping this as a no-op
    // preserves the existing call sites without collecting scroll snapshots or starting animations.
}

@Composable
@Suppress("UNUSED_PARAMETER")
fun FloatingNavScrollEffect(gridState: LazyGridState) {
    // Grid scrolling uses the same fixed navigation bar behavior as list scrolling.
}

// One wide pill with labelled items; the lens wraps the whole item (icon and label). The bar
// stays low and close to the screen edges, with room for the lens to expand on interaction.
internal val FloatingBarHeight = 64.dp

/** Horizontal padding the bar row leaves on both sides, outside the pill itself. */
internal val FloatingBarOuterPadding = 16.dp

private val FloatingBarHorizontalPadding = 6.dp
private val FloatingLensHeight = 54.dp
private val FloatingLensInset = 3.dp
private val FloatingBarShape = RoundedCornerShape(percent = 50)
private val FloatingLensShape = RoundedCornerShape(percent = 50)

/**
 * When the second pill sits at either end of the bar it grows into the bar's own end cap: the 54dp lens
 * scales up until it is close to [FloatingBarHeight] tall, and because the capsule keeps its proportions
 * while scaling, its end arc approaches the 32dp radius of the main pill. The lens then
 * fills the corner completely instead of floating inside it with a ring of bar showing around it. The
 * growth is applied in the lens layer (uniform scale, no layout), and it ramps in over the last stretch
 * of travel so sliding to the end reads as the pill settling into the corner.
 */
private val EndCapScale = 1.10f

/** How close to an end the lens has to be before it starts growing into the corner. */
private val EndCapRamp = 26.dp


/**
 * Reflection-only paint for a clear-glass surface: one narrow diagonal specular band and thin
 * catch-lights on the top/bottom edges — like light bouncing off a real sheet of glass. There is
 * deliberately no fill and no broad highlight, so the surface never reads as white or frosted;
 * the backdrop shows through untouched between the streaks.
 */
private fun Modifier.navigationGlassReflection(): Modifier =
    drawWithContent {
        drawContent()
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@drawWithContent
        // Narrow diagonal specular band (only the middle stop is lit, everything else clear).
        drawRect(
            brush =
                Brush.linearGradient(
                    0f to Color.Transparent,
                    0.42f to Color.Transparent,
                    0.5f to Color.White.copy(alpha = 0.10f),
                    0.58f to Color.Transparent,
                    1f to Color.Transparent,
                    start = Offset(-w * 0.15f, 0f),
                    end = Offset(w * 0.65f, h),
                ),
        )
        val stroke = 1.dp.toPx()
        // Catch-light along the top edge.
        drawLine(
            color = Color.White.copy(alpha = 0.18f),
            start = Offset(w * 0.08f, stroke * 0.5f),
            end = Offset(w * 0.92f, stroke * 0.5f),
            strokeWidth = stroke,
        )
        // Fainter bounce along the bottom edge.
        drawLine(
            color = Color.White.copy(alpha = 0.07f),
            start = Offset(w * 0.12f, h - stroke * 0.5f),
            end = Offset(w * 0.88f, h - stroke * 0.5f),
            strokeWidth = stroke,
        )
    }

/**
 * The second pill's glass: CLEAR pane with a physically plausible set of reflections.
 *
 * Modelled the way light actually behaves on a glass capsule instead of one flat diagonal band:
 *  - a soft elliptical gloss riding the upper-left of the curve (the "window" reflection),
 *  - a double specular pair — a broad faint streak plus a narrower brighter one beside it, the way
 *    a thick glass tube shows two highlights,
 *  - a top rim highlight that fades out at both ends, a faint bounce along the bottom edge, and a
 *    thin inner shade so the capsule keeps thickness,
 *  - a clear body with only a whisper of white so nothing behind it is tinted.
 *
 * Every value derives from ONE eased progress ([zoomT] pushed through [morphEase]) and everything
 * is drawn in the draw phase, so the reflections slide and brighten smoothly and consistently with
 * the lens growing — no recomposition, no re-layout, and no value that can jump ahead of the rest.
 */
private fun Modifier.lensGlassReflection(zoomT: () -> Float): Modifier =
    drawWithContent {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@drawWithContent
        val t = morphEase(zoomT())

        // Clear body: a whisper of white, a touch stronger near both edges.
        drawRect(
            brush =
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = 0.11f + 0.05f * t),
                    0.30f to Color.White.copy(alpha = 0.035f),
                    0.66f to Color.White.copy(alpha = 0.015f),
                    1f to Color.White.copy(alpha = 0.045f + 0.03f * t),
                ),
        )

        // 1. Broad elliptical gloss riding the upper-left curve.
        val glossW = w * (0.66f + 0.08f * t)
        val glossH = h * (0.56f + 0.06f * t)
        val glossCenter = Offset(w * (0.30f + 0.05f * t), h * 0.20f)
        drawOval(
            brush =
                Brush.radialGradient(
                    0f to Color.White.copy(alpha = 0.24f + 0.10f * t),
                    0.45f to Color.White.copy(alpha = 0.07f),
                    1f to Color.Transparent,
                    center = glossCenter,
                    radius = maxOf(glossW, glossH) * 0.5f,
                ),
            topLeft = Offset(w * 0.10f, -h * 0.12f),
            size = Size(glossW, glossH),
        )

        // 2. Double specular: a broad faint streak and a narrow brighter companion beside it.
        val slide = w * (0.05f - 0.09f * t)
        fun streak(offset: Float, widthFraction: Float, alpha: Float) {
            drawRect(
                brush =
                    Brush.linearGradient(
                        0f to Color.Transparent,
                        (0.5f - widthFraction).coerceAtLeast(0f) to Color.Transparent,
                        0.5f to Color.White.copy(alpha = alpha),
                        (0.5f + widthFraction).coerceAtMost(1f) to Color.Transparent,
                        1f to Color.Transparent,
                        start = Offset(-w * 0.10f + slide + offset, 0f),
                        end = Offset(w * 0.70f + slide + offset, h),
                    ),
            )
        }
        // Same slant for both, so they read as one reflection split by the surface.
        streak(w * 0.02f, 0.20f, 0.13f + 0.08f * t)
        streak(w * 0.16f, 0.07f, 0.22f + 0.12f * t)

        // 3. Top rim highlight, fading out at both ends + faint bottom bounce.
        val stroke = 1.dp.toPx()
        drawLine(
            brush =
                Brush.horizontalGradient(
                    0f to Color.Transparent,
                    0.14f to Color.White.copy(alpha = 0.30f + 0.20f * t),
                    0.50f to Color.White.copy(alpha = 0.44f + 0.22f * t),
                    0.86f to Color.White.copy(alpha = 0.30f + 0.20f * t),
                    1f to Color.Transparent,
                ),
            start = Offset(0f, stroke * 0.6f),
            end = Offset(w, stroke * 0.6f),
            strokeWidth = stroke * 1.2f,
        )
        drawLine(
            brush =
                Brush.horizontalGradient(
                    0f to Color.Transparent,
                    0.18f to Color.White.copy(alpha = 0.10f + 0.06f * t),
                    0.50f to Color.White.copy(alpha = 0.14f + 0.08f * t),
                    0.82f to Color.White.copy(alpha = 0.10f + 0.06f * t),
                    1f to Color.Transparent,
                ),
            start = Offset(0f, h - stroke * 0.6f),
            end = Offset(w, h - stroke * 0.6f),
            strokeWidth = stroke,
        )

        // 4. Inner shade at the bottom: thickness, so the clear glass still has an edge.
        drawRect(
            brush =
                Brush.verticalGradient(
                    0.60f to Color.Transparent,
                    1f to Color.Black.copy(alpha = 0.09f),
                ),
        )
    }

@Composable
internal fun <T> FloatingNavigation(
    items: List<AdaptiveNavigationItem<T>>,
    selectedKey: T?,
    onSelect: (T) -> Unit,
    navigationVisible: Boolean,
    separateKey: T?,
    itemModifier: @Composable (T) -> Modifier,
    onBarHeightChanged: (Dp) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    // Snap like the classic bar: animating the size clips the pill and moves the mini player every frame.
    if (navigationVisible) {
        FloatingNavigationBar(
            items = items,
            selectedKey = selectedKey,
            onSelect = onSelect,
            separateKey = separateKey,
            itemModifier = itemModifier,
            modifier =
                modifier.onSizeChanged { size ->
                    onBarHeightChanged(with(density) { size.height.toDp() })
                },
        )
    }
}

@Composable
private fun <T> FloatingNavigationBar(
    items: List<AdaptiveNavigationItem<T>>,
    selectedKey: T?,
    onSelect: (T) -> Unit,
    separateKey: T?,
    itemModifier: @Composable (T) -> Modifier,
    modifier: Modifier = Modifier,
) {
    val pillItems = items.filter { it.key != separateKey }
    val separateItem = items.firstOrNull { it.key == separateKey }

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .windowInsetsPadding(ShortNavigationBarDefaults.windowInsets)
                .padding(
                    start = FloatingBarOuterPadding,
                    end = FloatingBarOuterPadding,
                    top = 6.dp,
                    bottom = 6.dp,
                ),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LiquidGlassNavigationPill(
            items = pillItems,
            selectedKey = selectedKey,
            onSelect = onSelect,
            itemModifier = itemModifier,
            modifier = Modifier.weight(1f),
        )

        if (separateItem != null) {
            val selected = separateItem.key == selectedKey
            val content =
                if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            val separateInteraction =
                remember { MutableInteractionSource() }
            Box(
                modifier =
                    Modifier
                        .size(FloatingBarHeight)
                        .then(itemModifier(separateItem.key))
                        // No hide layer of its own: as the rightmost element it leads the
                        // whole-bar right-to-left shrink in the scaffold. Black like the bar —
                        // glass stays exclusive to the selection lens.
                        .background(Color.Black, FloatingBarShape)
                        .border(1.dp, Color.White.copy(alpha = 0.12f), FloatingBarShape)
                        .clickable(
                            interactionSource = separateInteraction,
                            indication = ripple(),
                            onClick = { onSelect(separateItem.key) },
                        ),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Box(
                        modifier =
                            Modifier
                                .matchParentSize()
                                .border(
                                    1.2.dp,
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                                    FloatingBarShape,
                                ),
                    )
                }
                Icon(
                    imageVector = if (selected) separateItem.selectedIcon else separateItem.icon,
                    contentDescription = separateItem.label,
                    tint = content,
                )
            }
        }
    }
}

// The pill keeps three layers: the glass surface, the selection lens and the labelled items. The
// lens is itself liquid glass with a thin rim: at rest it keeps one fixed size, while a touch or
// drag swells it past the pill's own bounds, then it settles back without overshoot.
// The lens layer is deliberately unclipped so the glass capsule can pop out of the bar.
@Composable
private fun <T> LiquidGlassNavigationPill(
    items: List<AdaptiveNavigationItem<T>>,
    selectedKey: T?,
    onSelect: (T) -> Unit,
    itemModifier: @Composable (T) -> Modifier,
    modifier: Modifier = Modifier,
) {
    var wrapperOrigin by remember { mutableStateOf(Offset.Zero) }
    var wrapperWidth by remember { mutableFloatStateOf(0f) }
    val itemBounds = remember { mutableStateMapOf<T, Pair<Float, Float>>() }
    val density = LocalDensity.current
    // The lens is clear glass with a bright rim and a sheen at the top and bottom, like the bar
    // itself. The base material stays static (deriving it during composition recomposed the whole
    // pill every frame while pressing or dragging, which made slides feel choppy), but its light
    // comes alive in the draw phase: position and the scale/zoom state are read inside graphicsLayer,
    // so the reflection brightens while sliding with zero per-frame recomposition.
    // No backdrop blur on the lens: re-blurring a moving layer every frame is what made drags heavy.
    // Clear liquid glass: absolutely no fill — the lens body is fully transparent, and only the
    // theme-aware rim plus the reflection streaks below mark it as glass.
    val accent = MaterialTheme.colorScheme.primary
    val lensRim =
        remember(accent) {
            Brush.sweepGradient(
                0f to Color.White.copy(alpha = 0.50f),
                0.28f to accent.copy(alpha = 0.58f),
                0.55f to Color.White.copy(alpha = 0.16f),
                0.80f to Color.White.copy(alpha = 0.34f),
                1f to Color.White.copy(alpha = 0.50f),
            )
        }
    val barRim =
        remember(accent) {
            Brush.linearGradient(
                0f to Color.White.copy(alpha = 0.24f),
                0.35f to accent.copy(alpha = 0.20f),
                0.7f to Color.White.copy(alpha = 0.08f),
                1f to Color.White.copy(alpha = 0.16f),
            )
        }
    val barSheen =
        remember {
            Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.09f),
                0.4f to Color.White.copy(alpha = 0.02f),
                1f to Color.Transparent,
            )
        }
    val lensBodyBrush =
        remember(accent) {
            Brush.verticalGradient(
                0f to accent.copy(alpha = 0.30f),
                0.6f to accent.copy(alpha = 0.16f),
                1f to Color.White.copy(alpha = 0.08f),
            )
        }

    val insetPx = with(density) { FloatingLensInset.toPx() }
    val horizontalPaddingPx = with(density) { FloatingBarHorizontalPadding.toPx() }
    // Items share the pill width equally, so the lens has one width for every item.
    val itemWidthPx = ((wrapperWidth - horizontalPaddingPx * 2f) / items.size.coerceAtLeast(1)).coerceAtLeast(0f)
    val lensWidthPx = (itemWidthPx - insetPx * 2f).coerceAtLeast(0f)
    val lensWidth = with(density) { lensWidthPx.toDp() }
    // The lens centre stays between the first and the last item centre, inside the pill.
    fun clampLens(x: Float): Float {
        val min = insetPx + horizontalPaddingPx + lensWidthPx / 2f
        val max = maxOf(wrapperWidth - insetPx - horizontalPaddingPx - lensWidthPx / 2f, min)
        return x.coerceIn(min, max)
    }
    // How far into an end cap the lens is: 0 in the middle of the bar, 1 when it is resting on the
    // first or last item (where clampLens puts its centre on the end stop).
    val endCapRampPx = with(density) { EndCapRamp.toPx() }
    fun endCapFill(centre: Float): Float {
        if (lensWidthPx <= 0f) return 0f
        val min = insetPx + horizontalPaddingPx + lensWidthPx / 2f
        val max = maxOf(wrapperWidth - insetPx - horizontalPaddingPx - lensWidthPx / 2f, min)
        val atRight = ((centre - (max - endCapRampPx)) / endCapRampPx).coerceIn(0f, 1f)
        val atLeft = (((min + endCapRampPx) - centre) / endCapRampPx).coerceIn(0f, 1f)
        return maxOf(atRight, atLeft)
    }

    // Zero-lag 120Hz liquid-glass lens:
    //  - During active drag, `dragLensX` is updated synchronously on the UI thread (ZERO coroutine
    //    allocations per touch frame) and read strictly inside `graphicsLayer` (pure GPU transform).
    //  - `lensCenterAnim` is used ONLY for release snap and tap-to-slide spring transitions.
    //  - `rememberUpdatedState` keeps `pointerInput(Unit)` alive with zero gesture restarts.
    val scope = rememberCoroutineScope()
    val lensCenterAnim = remember { Animatable(-1f) }
    val lensZoomAnim = remember { Animatable(0f) }
    var dragLensX by remember { mutableFloatStateOf(-1f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragHoverKey by remember { mutableStateOf<T?>(null) }

    val latestItems by rememberUpdatedState(items)
    val latestSelectedKey by rememberUpdatedState(selectedKey)
    val latestOnSelect by rememberUpdatedState(onSelect)
    val latestLensWidthPx by rememberUpdatedState(lensWidthPx)
    val latestWrapperWidth by rememberUpdatedState(wrapperWidth)

    fun clampCurrentLens(x: Float): Float {
        val lw = latestLensWidthPx
        val ww = latestWrapperWidth
        val min = insetPx + horizontalPaddingPx + lw / 2f
        val max = maxOf(ww - insetPx - horizontalPaddingPx - lw / 2f, min)
        return x.coerceIn(min, max)
    }

    val selectedTargetCentre =
        itemBounds[selectedKey]?.first?.let { clampLens(it) }
    val latestSelectedCentre by rememberUpdatedState(selectedTargetCentre)

    fun nearestItemKey(x: Float): T? {
        if (itemBounds.isEmpty()) return latestSelectedKey
        return latestItems.minByOrNull { item ->
            val cx = itemBounds[item.key]?.first ?: Float.MAX_VALUE
            abs(cx - x)
        }?.key
    }

    LaunchedEffect(selectedTargetCentre, isDragging) {
        val target = selectedTargetCentre ?: return@LaunchedEffect
        if (isDragging) return@LaunchedEffect
        if (lensCenterAnim.value < 0f) {
            lensCenterAnim.snapTo(target)
        } else if (abs(lensCenterAnim.value - target) > 0.5f) {
            launch {
                lensZoomAnim.animateTo(
                    targetValue = 0.55f,
                    animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMedium),
                )
                lensZoomAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = 0.70f, stiffness = Spring.StiffnessMediumLow),
                )
            }
            lensCenterAnim.animateTo(
                targetValue = target,
                animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow),
            )
        }
    }

    Box(
        modifier =
            modifier
                .onGloballyPositioned {
                    val pos = it.positionInRoot()
                    val w = it.size.width.toFloat()
                    if (wrapperOrigin != pos) wrapperOrigin = pos
                    if (wrapperWidth != w) wrapperWidth = w
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { startOffset ->
                            if (latestItems.isEmpty() || latestLensWidthPx <= 0f) return@detectHorizontalDragGestures
                            isDragging = true
                            val startX = clampCurrentLens(startOffset.x)
                            dragLensX = startX
                            val hover = nearestItemKey(startX)
                            if (hover != dragHoverKey) dragHoverKey = hover
                            scope.launch {
                                lensCenterAnim.snapTo(startX)
                            }
                            scope.launch {
                                lensZoomAnim.animateTo(
                                    targetValue = 1f,
                                    animationSpec = spring(dampingRatio = 0.66f, stiffness = Spring.StiffnessMedium),
                                )
                            }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            if (!isDragging) return@detectHorizontalDragGestures
                            change.consume()
                            val base = if (dragLensX >= 0f) dragLensX else (latestSelectedCentre ?: 0f)
                            val nextX = clampCurrentLens(base + dragAmount)
                            dragLensX = nextX
                            val hover = nearestItemKey(nextX)
                            if (hover != dragHoverKey) dragHoverKey = hover
                        },
                        onDragEnd = {
                            if (!isDragging) return@detectHorizontalDragGestures
                            val finalX = if (dragLensX >= 0f) dragLensX else (latestSelectedCentre ?: 0f)
                            val targetKey = nearestItemKey(finalX)
                            val snapCentre =
                                targetKey?.let { itemBounds[it]?.first }?.let { clampCurrentLens(it) }
                                    ?: latestSelectedCentre
                            isDragging = false
                            dragHoverKey = null
                            if (targetKey != null && targetKey != latestSelectedKey) {
                                latestOnSelect(targetKey)
                            }
                            scope.launch {
                                lensCenterAnim.snapTo(finalX)
                                dragLensX = -1f
                                if (snapCentre != null) {
                                    lensCenterAnim.animateTo(
                                        targetValue = snapCentre,
                                        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                                    )
                                }
                            }
                            scope.launch {
                                lensZoomAnim.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow),
                                )
                            }
                        },
                        onDragCancel = {
                            if (!isDragging) return@detectHorizontalDragGestures
                            val finalX = if (dragLensX >= 0f) dragLensX else (latestSelectedCentre ?: 0f)
                            val snapCentre = latestSelectedCentre
                            isDragging = false
                            dragHoverKey = null
                            scope.launch {
                                lensCenterAnim.snapTo(finalX)
                                dragLensX = -1f
                                if (snapCentre != null) {
                                    lensCenterAnim.animateTo(
                                        targetValue = snapCentre,
                                        animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow),
                                    )
                                }
                            }
                            scope.launch {
                                lensZoomAnim.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(dampingRatio = 0.70f, stiffness = Spring.StiffnessMediumLow),
                                )
                            }
                        },
                    )
                },
    ) {
        // Main pill surface: smoked Obsidian Liquid Glass capsule with cached dynamic rim
        // and a soft snowy winter drift resting along the top edge.
        Box(
            modifier =
                Modifier
                    .matchParentSize()
                    .background(Color(0xFF0A0C12).copy(alpha = 0.84f), FloatingBarShape)
                    .background(barSheen, FloatingBarShape)
                    .border(1.dp, barRim, FloatingBarShape)
                    .snowCap(cornerRadius = 32.dp, snowHeight = 10.dp, seed = 5),
        )
        // Lens layer, deliberately unclipped so the glass capsule can swell smoothly past the pill
        // bounds while the finger drags across it. All motion runs inside graphicsLayer on the GPU.
        Box(
            modifier = Modifier.matchParentSize(),
        ) {
            if (lensWidth > 0.dp && (dragLensX >= 0f || lensCenterAnim.value >= 0f || selectedTargetCentre != null)) {
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.CenterStart)
                            .graphicsLayer {
                                val rawX =
                                    when {
                                        dragLensX >= 0f -> dragLensX
                                        lensCenterAnim.value >= 0f -> lensCenterAnim.value
                                        else -> selectedTargetCentre ?: 0f
                                    }
                                val currentX = clampLens(rawX)
                                val z = morphEase(lensZoomAnim.value)
                                val endFill = endCapFill(currentX)
                                val endPop = 1f + (EndCapScale - 1f) * endFill
                                scaleX = endPop * (1f + 0.07f * z)
                                scaleY = endPop * (1f + 0.14f * z)
                                translationX = currentX - lensWidthPx / 2f
                                clip = false
                            }.size(width = lensWidth, height = FloatingLensHeight)
                            .clip(FloatingLensShape)
                            .background(lensBodyBrush, FloatingLensShape)
                            .border(1.3.dp, lensRim, FloatingLensShape),
                ) {
                    // Live liquid-glass reflection read in the draw phase only.
                    Box(
                        modifier =
                            Modifier
                                .matchParentSize()
                                .lensGlassReflection { lensZoomAnim.value },
                    )
                }
            }
        }
        val activeHighlightKey = dragHoverKey ?: selectedKey
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(FloatingBarHeight)
                    .padding(horizontal = FloatingBarHorizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { item ->
                val isItemHighlighted = item.key == activeHighlightKey
                FloatingNavigationItem(
                    item = item,
                    selected = isItemHighlighted,
                    onClick = { onSelect(item.key) },
                    magnify = {
                        if (isItemHighlighted) {
                            1f + 0.08f * morphEase(lensZoomAnim.value)
                        } else {
                            1f
                        }
                    },
                    modifier =
                        itemModifier(item.key)
                            .weight(1f)
                            .fillMaxHeight()
                            .onGloballyPositioned { coords ->
                                val position = coords.positionInRoot()
                                val bounds =
                                    (position.x - wrapperOrigin.x + coords.size.width / 2f) to
                                        coords.size.width.toFloat()
                                if (itemBounds[item.key] != bounds) {
                                    itemBounds[item.key] = bounds
                                }
                            },
                )
            }
        }
    }
}


@Composable
private fun <T> FloatingNavigationItem(
    item: AdaptiveNavigationItem<T>,
    selected: Boolean,
    onClick: () -> Unit,
    magnify: (() -> Float)?,
    modifier: Modifier = Modifier,
) {
    val contentColor =
        if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier =
            modifier
                .then(
                    magnify?.let { magnify ->
                        Modifier.graphicsLayer {
                            // Only the item under the lens gets a layer; all other tabs stay flat.
                            val scale = magnify()
                            scaleX = scale
                            scaleY = scale
                        }
                    } ?: Modifier,
                )
                .padding(horizontal = FloatingLensInset)
                .height(FloatingLensHeight)
                .clip(FloatingLensShape)
                .focusOutline(FloatingLensShape)
                .selectable(
                    selected = selected,
                    onClick = onClick,
                    role = Role.Tab,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(),
                ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = if (selected) item.selectedIcon else item.icon,
            contentDescription = item.label,
            tint = contentColor,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = item.label,
            color = contentColor.copy(alpha = if (selected) 1f else 0.62f),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}


/** Eased progress used by the navigation lens while it follows pointer interaction. */
internal fun morphEase(raw: Float): Float {
    val p = raw.coerceIn(0f, 1f)
    return p * p * (3f - 2f * p)
}
