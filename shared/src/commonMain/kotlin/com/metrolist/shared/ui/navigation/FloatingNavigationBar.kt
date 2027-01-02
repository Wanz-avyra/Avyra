@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ShortNavigationBarDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.input.pointer.PointerEventType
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
import com.metrolist.shared.ui.components.focusOutline
import com.metrolist.shared.ui.components.liquidGlass
import dev.chrisbanes.haze.HazeState
import kotlin.math.abs

val LocalFloatingNavBar = compositionLocalOf { false }

// The bar tray itself is opaque black and does not sample this backdrop; only the selected
// lens pill stays glass. The scaffold still provides the source for glass surfaces in content.
// Null keeps the plain modifier for other layouts.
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
internal val FloatingBarHeight = 52.dp

/** Compact floating width like the reference pill: the bar no longer stretches edge-to-edge. */
internal val FloatingBarMaxWidth = 320.dp

/** Horizontal padding the bar row leaves on both sides, outside the pill itself. */
internal val FloatingBarOuterPadding = 24.dp

private val FloatingBarHorizontalPadding = 6.dp
private val FloatingLensHeight = 44.dp
private val FloatingLensInset = 3.dp
private val FloatingBarShape = RoundedCornerShape(percent = 50)
private val FloatingLensShape = RoundedCornerShape(percent = 50)

/**
 * When the second pill sits at either end of the bar it grows into the bar's own end cap: the 44dp lens
 * scales up until it is close to [FloatingBarHeight] tall, and because the capsule keeps its proportions
 * while scaling, its end arc approaches the 26dp radius of the main pill. The lens then
 * fills the corner completely instead of floating inside it with a ring of bar showing around it. The
 * growth is applied in the lens layer (uniform scale, no layout), and it ramps in over the last stretch
 * of travel so sliding to the end reads as the pill settling into the corner.
 */
private val EndCapScale = 1.06f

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
 * The second pill's glass reflections, layered over the Haze frosted-glass body.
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

        // Soft vertical sheen over the frosted body, a touch stronger near both edges.
        drawRect(
            brush =
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = 0.16f + 0.07f * t),
                    0.30f to Color.White.copy(alpha = 0.05f),
                    0.66f to Color.White.copy(alpha = 0.02f),
                    1f to Color.White.copy(alpha = 0.07f + 0.04f * t),
                ),
        )

        // 1. Broad elliptical gloss riding the upper-left curve.
        val glossW = w * (0.66f + 0.08f * t)
        val glossH = h * (0.56f + 0.06f * t)
        val glossCenter = Offset(w * (0.30f + 0.05f * t), h * 0.20f)
        drawOval(
            brush =
                Brush.radialGradient(
                    0f to Color.White.copy(alpha = 0.34f + 0.12f * t),
                    0.45f to Color.White.copy(alpha = 0.10f),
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
        streak(w * 0.02f, 0.20f, 0.18f + 0.10f * t)
        streak(w * 0.16f, 0.07f, 0.32f + 0.16f * t)

        // 3. Top rim highlight, fading out at both ends + faint bottom bounce.
        val stroke = 1.dp.toPx()
        drawLine(
            brush =
                Brush.horizontalGradient(
                    0f to Color.Transparent,
                    0.14f to Color.White.copy(alpha = 0.40f + 0.22f * t),
                    0.50f to Color.White.copy(alpha = 0.58f + 0.24f * t),
                    0.86f to Color.White.copy(alpha = 0.40f + 0.22f * t),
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
                    0.18f to Color.White.copy(alpha = 0.16f + 0.08f * t),
                    0.50f to Color.White.copy(alpha = 0.22f + 0.22f * t),
                    0.82f to Color.White.copy(alpha = 0.16f + 0.08f * t),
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
                .widthIn(max = FloatingBarMaxWidth)
                .windowInsetsPadding(ShortNavigationBarDefaults.windowInsets)
                .padding(
                    start = FloatingBarOuterPadding,
                    end = FloatingBarOuterPadding,
                    top = 4.dp,
                    bottom = 4.dp,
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
            val separatePressed by separateInteraction.collectIsPressedAsState()
            val separateScale by animateFloatAsState(
                targetValue = if (separatePressed) 0.90f else 1f,
                animationSpec = spring(dampingRatio = 0.86f, stiffness = 1000f),
                label = "separateTabPress",
            )
            Box(
                modifier =
                    Modifier
                        .size(FloatingBarHeight)
                        .then(itemModifier(separateItem.key))
                        // Clear liquid-glass circle matching the tray; brightens
                        // slightly when it is the selected tab.
                        .clip(FloatingBarShape)
                        .liquidGlass(
                            shape = FloatingBarShape,
                            tintAlpha = if (selected) 0.4f else 0.24f,
                        )
                        .graphicsLayer {
                            scaleX = separateScale
                            scaleY = separateScale
                        }
                        .clickable(
                            interactionSource = separateInteraction,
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

// The pill keeps three layers: the clear liquid-glass tray surface, the glass selection lens and the
// labelled items. The lens is itself liquid glass with a thin rim: at rest it keeps one fixed size,
// while a touch or drag simply enlarges the whole capsule (fixed shape, uniform scale) past
// the pill's own bounds; on release it springs back to resting size.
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
    // The lens is the only glass element in the navbar: real Liquid Glass (Haze regular —
    // backdrop blur, clear veil and specular rim) over the clear tray, with the live
    // reflection layer on top for the drag sheen. The style is remembered/static, so pressing
    // and dragging only update the draw-phase graphicsLayer — no per-frame recomposition, and
    // the reflections still brighten while sliding.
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

    // Lens motion model (single-owner, cannot wedge mid-animation), iOS tab-bar style:
    //  - Press/drag: the lens keeps its FIXED capsule shape and is simply enlarged
    //    uniformly (pressScaleAnim 1.28 on both axes) while pressed or dragging, like the
    //    reference photo — it never elongates or bridges between tabs. The centre chases
    //    the finger through a stiff spring (slight elastic lag + velocity for the throw);
    //    past the end stops it rubber-bands instead of hitting a hard wall.
    //  - Release/tap: the enlargement springs back to 1f while the settle spring lands the
    //    centre onto the chosen item with a whisper of overshoot; zoom/stretch springs now
    //    only drive the reflection sheen. Every animatable retargets from its current
    //    value/velocity. Gesture handlers only publish state.
    //  - `rememberUpdatedState` keeps `pointerInput(Unit)` alive with zero gesture restarts.
    val lensCenterAnim = remember { Animatable(-1f) }
    val lensZoomAnim = remember { Animatable(0f) }
    val pressScaleAnim = remember { Animatable(1f) }
    val pressMorphAnim = remember { Animatable(0f) }
    var isPressed by remember { mutableStateOf(false) }
    var pressX by remember { mutableFloatStateOf(-1f) }
    var dragAnchorX by remember { mutableFloatStateOf(-1f) }
    var dragLensX by remember { mutableFloatStateOf(-1f) }
    var dragRawX by remember { mutableFloatStateOf(-1f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragHoverKey by remember { mutableStateOf<T?>(null) }
    // Stretch amount (0..0.30 of lens width) derived from drag velocity, smoothed per drag event.
    var dragStretch by remember { mutableFloatStateOf(0f) }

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

    // Elastic end stops while dragging: travel past the first/last centre is resisted
    // (35% follow, capped at 28dp) so the lens leans against the edge with the stretch
    // still applied, like an iOS scroll boundary, instead of slamming into a hard wall.
    fun rubberBandCurrentLens(x: Float): Float {
        val lw = latestLensWidthPx
        val ww = latestWrapperWidth
        val min = insetPx + horizontalPaddingPx + lw / 2f
        val max = maxOf(ww - insetPx - horizontalPaddingPx - lw / 2f, min)
        val maxOverPx = with(density) { 28.dp.toPx() }
        return when {
            x < min -> min - ((min - x) * 0.35f).coerceAtMost(maxOverPx)
            x > max -> max + ((x - max) * 0.35f).coerceAtMost(maxOverPx)
            else -> x
        }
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

    // Single owner for lens motion (kjmin-dev/xds MotionTokens: center 700/0.9, zoom 1400/0.9).
    // Keyed on every input that can move the target — selection, drag state, drag position and
    // bar width — so a restarted effect always re-drives both animatables to their targets
    // instead of leaving the pill frozen mid-travel.
    LaunchedEffect(selectedTargetCentre, isDragging, dragLensX, wrapperWidth) {
        val target = selectedTargetCentre ?: return@LaunchedEffect
        if (isDragging) {
            // iOS chase: re-aim a stiff spring at the finger on every move event. Cancelling
            // and retargeting from the live value/velocity leaves the glass a short elastic
            // lag behind the finger (and carrying velocity into the release throw) instead
            // of the old rigid 1:1 snap.
            val fingerX = dragLensX.takeIf { it >= 0f } ?: return@LaunchedEffect
            if (lensCenterAnim.value < 0f) {
                lensCenterAnim.snapTo(fingerX)
            } else if (abs(lensCenterAnim.value - fingerX) > 0.25f) {
                lensCenterAnim.animateTo(fingerX, spring(dampingRatio = 0.92f, stiffness = 1700f))
            }
        } else if (lensCenterAnim.value < 0f) {
            lensCenterAnim.snapTo(target)
        } else if (abs(lensCenterAnim.value - target) > 0.5f) {
            lensCenterAnim.animateTo(target, spring(dampingRatio = 0.85f, stiffness = 760f, visibilityThreshold = 0.5f))
        }
    }
    LaunchedEffect(isDragging) {
        lensZoomAnim.animateTo(if (isDragging) 1f else 0f, spring(dampingRatio = 0.9f, stiffness = 1400f, visibilityThreshold = 0.01f))
    }
    // Fixed-shape enlarge: pressed OR dragging -> uniform 1.28x (both axes, shape kept);
    // release -> spring back to 1f. Driven from touch-down, before drag slop resolves.
    LaunchedEffect(isPressed, isDragging) {
        if (isPressed || isDragging) {
            pressScaleAnim.animateTo(1.28f, spring(dampingRatio = 0.88f, stiffness = 1200f, visibilityThreshold = 0.01f))
        } else {
            pressScaleAnim.animateTo(1f, spring(dampingRatio = 0.80f, stiffness = 950f, visibilityThreshold = 0.01f))
        }
    }
    // Press/drag state for the reflection sheen: 1 while pressed/dragging, springs to 0 on
    // release. The drag anchor (no longer used for geometry) is cleared once this settles.
    LaunchedEffect(isPressed, isDragging) {
        val target = if (isPressed || isDragging) 1f else 0f
        pressMorphAnim.animateTo(target, spring(dampingRatio = 0.88f, stiffness = 1500f, visibilityThreshold = 0.01f))
        if (target == 0f) dragAnchorX = -1f
    }
    // Stretch relaxation on release: the velocity squash/stretch eases back on a spring
    // (the jelly tail) instead of the old instant snap to zero, which read as a glitch.
    LaunchedEffect(isDragging) {
        if (!isDragging && dragStretch > 0.001f) {
            val stretchAnim = Animatable(dragStretch)
            stretchAnim.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = 1200f, visibilityThreshold = 0.002f)) {
                val v = stretchAnim.value
                if (abs(v - dragStretch) > 0.003f) dragStretch = v
            }
            dragStretch = 0f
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
                    // Observe-only press tracking (never consumes): the lens compresses the
                    // moment the finger lands, before drag slop or a tap resolves.
                    awaitPointerEventScope {
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull() ?: continue
                                when (event.type) {
                                    PointerEventType.Press -> {
                                        isPressed = true
                                        pressX = change.position.x
                                        val hover = nearestItemKey(change.position.x)
                                        if (hover != dragHoverKey) dragHoverKey = hover
                                    }
                                    PointerEventType.Release,
                                    PointerEventType.Move -> {
                                        if (!change.pressed && isPressed) {
                                            isPressed = false
                                            if (!isDragging) dragHoverKey = null
                                        }
                                    }
                                    else -> {}
                                }
                            }
                        } finally {
                            isPressed = false
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { startOffset ->
                            if (latestItems.isEmpty() || latestLensWidthPx <= 0f) return@detectHorizontalDragGestures
                            isDragging = true
                            isPressed = true
                            dragRawX = startOffset.x
                            val startX = clampCurrentLens(startOffset.x)
                            dragLensX = startX
                            dragAnchorX = latestSelectedCentre ?: startX
                            pressX = startOffset.x
                            val hover = nearestItemKey(startX)
                            if (hover != dragHoverKey) dragHoverKey = hover
                            dragStretch = 0f
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            if (!isDragging) return@detectHorizontalDragGestures
                            change.consume()
                            val base =
                                when {
                                    dragRawX >= 0f -> dragRawX + dragAmount
                                    dragLensX >= 0f -> dragLensX + dragAmount
                                    else -> (latestSelectedCentre ?: 0f) + dragAmount
                                }
                            dragRawX = base
                            val nextX = rubberBandCurrentLens(base)
                            dragLensX = nextX
                            val lw = latestLensWidthPx
                            if (lw > 0f) {
                                val instant = (abs(dragAmount) / lw).coerceIn(0f, 0.30f)
                                dragStretch = dragStretch * 0.55f + instant * 0.45f
                            }
                            val hover = nearestItemKey(nextX)
                            if (hover != dragHoverKey) dragHoverKey = hover
                        },
                        onDragEnd = {
                            if (!isDragging) return@detectHorizontalDragGestures
                            val finalX = if (dragLensX >= 0f) dragLensX else (latestSelectedCentre ?: 0f)
                            val targetKey = nearestItemKey(finalX)
                            isDragging = false
                            isPressed = false
                            dragHoverKey = null
                            dragRawX = -1f
                            dragLensX = -1f
                            // dragStretch intentionally kept: the release effect springs it to 0.
                            if (targetKey != null && targetKey != latestSelectedKey) {
                                latestOnSelect(targetKey)
                            }
                        },
                        onDragCancel = {
                            if (!isDragging) return@detectHorizontalDragGestures
                            isDragging = false
                            isPressed = false
                            dragHoverKey = null
                            dragRawX = -1f
                            dragLensX = -1f
                            // dragStretch intentionally kept: the release effect springs it to 0.
                        },
                    )
                },
    ) {
        // Main pill surface: clear Liquid Glass tray — the backdrop blur diffuses behind a
        // faint veil so content ghosts through, while the brighter frosted lens remains the
        // most luminous glass element in the bar.
        Box(
            modifier =
                Modifier
                    .matchParentSize()
                    .clip(FloatingBarShape)
                    .liquidGlass(shape = FloatingBarShape, tintAlpha = 0.22f)
                    .navigationGlassReflection(),
        ) {
            // Resting state (photo 2): a dark frosted veil makes the tray buram --
            // near-opaque smoked glass. On press/drag it fades out (photo 1), leaving
            // the clear liquid-glass tray under the lifted lens. Alpha only, draw phase.
            Box(
                modifier =
                    Modifier
                        .matchParentSize()
                        .graphicsLayer { alpha = 0.58f * (1f - morphEase(pressMorphAnim.value)) }
                        .background(Color(0xFF05070B)),
            )
        }
        // Lens layer, deliberately unclipped so the glass capsule can swell smoothly past the pill
        // bounds while the finger drags across it. All motion runs inside graphicsLayer on the GPU.
        Box(
            modifier = Modifier.matchParentSize(),
        ) {
            // When the separate tab (search circle) is selected, no lens sits in the pill;
            // it returns as soon as a pill tab is tapped or the pill is dragged again.
            val selectedInPill = isDragging || selectedKey == null || items.any { it.key == selectedKey }
            if (lensWidth > 0.dp && selectedInPill && (dragLensX >= 0f || lensCenterAnim.value >= 0f || selectedTargetCentre != null)) {
                // Outer glass shell (photo): a larger capsule outline offset down-right
                // behind the lens, fading in while pressed/dragging — its dark fill reads
                // as the lifted lens's soft shadow and its rim as the glass thickness.
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.CenterStart)
                            .graphicsLayer {
                                val rawX =
                                    when {
                                        lensCenterAnim.value >= 0f && (isDragging || dragLensX < 0f) -> lensCenterAnim.value
                                        dragLensX >= 0f -> dragLensX
                                        lensCenterAnim.value >= 0f -> lensCenterAnim.value
                                        else -> selectedTargetCentre ?: 0f
                                    }
                                val minCentre = insetPx + horizontalPaddingPx + lensWidthPx / 2f
                                val maxCentre =
                                    maxOf(wrapperWidth - insetPx - horizontalPaddingPx - lensWidthPx / 2f, minCentre)
                                val loosePx = with(density) { 30.dp.toPx() }
                                val currentX = rawX.coerceIn(minCentre - loosePx, maxCentre + loosePx)
                                val echoT = morphEase(pressMorphAnim.value)
                                val endPop = 1f + (EndCapScale - 1f) * endCapFill(currentX)
                                val echoScale = (pressScaleAnim.value * endPop * 1.12f).coerceAtMost(1.55f)
                                alpha = echoT
                                scaleX = echoScale
                                scaleY = echoScale
                                translationX = currentX - lensWidthPx / 2f + with(density) { 3.dp.toPx() }
                                translationY = with(density) { 4.dp.toPx() }
                                clip = false
                            }.size(width = lensWidth, height = FloatingLensHeight)
                            .clip(FloatingLensShape)
                            .background(Color.Black.copy(alpha = 0.18f))
                            .border(1.dp, Color.White.copy(alpha = 0.38f), FloatingLensShape),
                )
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.CenterStart)
                            .graphicsLayer {
                                // While dragging, the chase animatable (not the raw finger) is
                                // the centre, so the spring lag/velocity shows; the finger
                                // position is only the fallback before the first snap.
                                val rawX =
                                    when {
                                        lensCenterAnim.value >= 0f && (isDragging || dragLensX < 0f) -> lensCenterAnim.value
                                        dragLensX >= 0f -> dragLensX
                                        lensCenterAnim.value >= 0f -> lensCenterAnim.value
                                        else -> selectedTargetCentre ?: 0f
                                    }
                                // Loose bounds only: rubber-band overtravel and settle-spring
                                // overshoot must survive the draw phase (resting targets still
                                // come from clampLens). Stretch/press are draw-phase too.
                                val minCentre = insetPx + horizontalPaddingPx + lensWidthPx / 2f
                                val maxCentre =
                                    maxOf(wrapperWidth - insetPx - horizontalPaddingPx - lensWidthPx / 2f, minCentre)
                                val loosePx = with(density) { 30.dp.toPx() }
                                // Fixed-shape enlarge (reference photo): the capsule keeps
                                // its resting proportions — centre follows the chase anim as a
                                // whole and the only size change is one uniform scale while
                                // pressed/dragging. No bridging/stretch between tabs.
                                val currentX = rawX.coerceIn(minCentre - loosePx, maxCentre + loosePx)
                                val endFill = endCapFill(currentX)
                                val endPop = 1f + (EndCapScale - 1f) * endFill
                                val uniformScale = (pressScaleAnim.value * endPop).coerceAtMost(1.4f)
                                scaleX = uniformScale
                                scaleY = uniformScale
                                translationX = currentX - lensWidthPx / 2f
                                clip = false
                            }.size(width = lensWidth, height = FloatingLensHeight)
                            .clip(FloatingLensShape)
                            .liquidGlass(shape = FloatingLensShape, tintAlpha = 0.34f),
                ) {
                    // Resting lens fill (photo 2): dark frosted capsule while idle,
                    // crossfading out as the pressed glass state (below) takes over.
                    Box(
                        modifier =
                            Modifier
                                .matchParentSize()
                                .graphicsLayer { alpha = 0.38f * (1f - morphEase(pressMorphAnim.value)) }
                                .clip(FloatingLensShape)
                                .background(Color(0xFF05070B)),
                    )
                    // Frosted fill that strengthens while pressed/dragging (photo: the
                    // lens interior turns milky over the tray). Alpha only, no extra blur.
                    Box(
                        modifier =
                            Modifier
                                .matchParentSize()
                                .graphicsLayer { alpha = 0.20f * morphEase(pressMorphAnim.value) }
                                .clip(FloatingLensShape)
                                .background(Color.White),
                    )
                    // Live liquid-glass reflection read in the draw phase only.
                    Box(
                        modifier =
                            Modifier
                                .matchParentSize()
                                .lensGlassReflection { lensZoomAnim.value + dragStretch * 1.6f + pressMorphAnim.value * 0.35f },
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
                            1f + 0.10f * morphEase(maxOf(lensZoomAnim.value, pressMorphAnim.value))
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
                ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // Icon-only like the reference photo: no text labels under the icons.
        Icon(
            imageVector = if (selected) item.selectedIcon else item.icon,
            contentDescription = item.label,
            tint = contentColor,
            modifier = Modifier.size(24.dp),
        )
    }
}


/** Eased progress used by the navigation lens while it follows pointer interaction. */
internal fun morphEase(raw: Float): Float {
    val p = raw.coerceIn(0f, 1f)
    return p * p * (3f - 2f * p)
}
