/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Liquid-glass slider adapted from Kyant0's Backdrop sample ("LiquidSlider"): a slim capsule
 * track with an accent fill and a wide glass thumb that sits frosted and opaque at rest, then
 * turns into refracting lens glass with a springy pressed scale while dragging. The thumb
 * position follows a damped spring toward the value, taps on the track jump to the tapped
 * value, and discrete [steps] snap like Material sliders (tick dots are never drawn).
 *
 * [colors] only contributes its active track color as the fill accent; the track and thumb
 * always use the glass treatment above.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: SliderColors? = null,
) {
    val accent = colors?.activeTrackColor ?: MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f)
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val ambientBackdrop = LocalLiquidBackdrop.current
    val trackBackdrop = rememberLayerBackdrop()

    val rangeStart = valueRange.start
    val rangeEnd = valueRange.endInclusive
    val span = (rangeEnd - rangeStart).takeIf { it > 0f } ?: 1f

    fun snapToSteps(
        raw: Float,
        from: Float,
        rangeSpan: Float,
        stepCount: Int,
    ): Float {
        val clamped = raw.coerceIn(from, from + rangeSpan)
        if (stepCount <= 0) return clamped
        val stops = stepCount + 2
        val fraction = ((clamped - from) / rangeSpan).coerceIn(0f, 1f)
        val snappedFraction = (fraction * (stops - 1)).roundToInt().toFloat() / (stops - 1)
        return from + snappedFraction * rangeSpan
    }

    val visibilityThreshold = (span * 0.001f).coerceAtLeast(0.0001f)
    val valueAnim = remember(valueRange) { Animatable(value.coerceIn(valueRange), visibilityThreshold) }
    val pressAnim = remember { Animatable(0f, 0.001f) }
    val scaleXAnim = remember { Animatable(1f, 0.001f) }
    val scaleYAnim = remember { Animatable(1f, 0.001f) }
    val animationScope = rememberCoroutineScope()
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnFinished by rememberUpdatedState(onValueChangeFinished)
    val latestRangeStart by rememberUpdatedState(rangeStart)
    val latestSpan by rememberUpdatedState(span)
    val latestSteps by rememberUpdatedState(steps)
    val latestIsLtr by rememberUpdatedState(isLtr)

    LaunchedEffect(value, valueRange) {
        val target = value.coerceIn(valueRange)
        if (valueAnim.targetValue != target) {
            valueAnim.animateTo(target, spring(1f, 1000f, visibilityThreshold))
        }
    }

    fun press() {
        animationScope.launch {
            launch { pressAnim.animateTo(1f, spring(1f, 1000f, 0.001f)) }
            launch { scaleXAnim.animateTo(1.5f, spring(0.6f, 250f, 0.001f)) }
            launch { scaleYAnim.animateTo(1.5f, spring(0.7f, 250f, 0.001f)) }
        }
    }

    fun release() {
        animationScope.launch {
            launch { pressAnim.animateTo(0f, spring(1f, 1000f, 0.001f)) }
            launch { scaleXAnim.animateTo(1f, spring(0.6f, 250f, 0.001f)) }
            launch { scaleYAnim.animateTo(1f, spring(0.7f, 250f, 0.001f)) }
        }
    }

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(44.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(value.coerceIn(valueRange), valueRange)
                role = Role.Slider
                if (!enabled) disabled()
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        val trackWidthPx = constraints.maxWidth.toFloat()
        val latestTrackWidth by rememberUpdatedState(trackWidthPx)
        val progress = ((valueAnim.value - rangeStart) / span).coerceIn(0f, 1f)

        val draggableState =
            rememberDraggableState { deltaPx ->
                val width = latestTrackWidth
                if (width <= 0f) return@rememberDraggableState
                val delta = latestSpan * (deltaPx / width)
                val base = valueAnim.targetValue
                val signedDelta = if (latestIsLtr) delta else -delta
                val next =
                    snapToSteps(
                        raw = base + signedDelta,
                        from = latestRangeStart,
                        rangeSpan = latestSpan,
                        stepCount = latestSteps,
                    )
                if (next != valueAnim.targetValue) latestOnValueChange(next)
            }

        Box(
            Modifier
                .layerBackdrop(trackBackdrop)
                .align(Alignment.CenterStart)
                .fillMaxWidth()
                .height(44.dp)
                .pointerInput(enabled, trackWidthPx, valueRange, steps, isLtr) {
                    if (!enabled) return@pointerInput
                    detectTapGestures { position ->
                        val fraction = (position.x / trackWidthPx).coerceIn(0f, 1f)
                        val raw =
                            if (isLtr) rangeStart + fraction * span else rangeEnd - fraction * span
                        val next = snapToSteps(raw, rangeStart, span, steps)
                        press()
                        latestOnValueChange(next)
                        animationScope.launch {
                            valueAnim.animateTo(next, spring(1f, 1000f, visibilityThreshold))
                        }
                        release()
                        latestOnFinished?.invoke()
                    }
                }
                .draggable(
                    state = draggableState,
                    orientation = Orientation.Horizontal,
                    enabled = enabled,
                    onDragStarted = { press() },
                    onDragStopped = {
                        release()
                        latestOnFinished?.invoke()
                    },
                ),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(trackColor)
                    .height(6.dp)
                    .fillMaxWidth(),
            )
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(accent)
                    .height(6.dp)
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        val width = (constraints.maxWidth * progress).roundToInt().coerceAtLeast(0)
                        layout(width, placeable.height) { placeable.place(0, 0) }
                    },
            )
        }

        val thumbBackdrop =
            if (ambientBackdrop != null) {
                rememberCombinedBackdrop(
                    ambientBackdrop,
                    rememberBackdrop(trackBackdrop) { drawBackdrop ->
                        val p = pressAnim.value
                        scale(lerp(2f / 3f, 1f, p), lerp(0f, 1f, p)) { drawBackdrop() }
                    },
                )
            } else {
                trackBackdrop
            }

        Box(
            Modifier
                .align(Alignment.CenterStart)
                .graphicsLayer {
                    translationX =
                        (-size.width / 2f + trackWidthPx * progress)
                            .coerceIn(-size.width / 4f, trackWidthPx - size.width * 3f / 4f) * if (isLtr) 1f else -1f
                }
                .drawBackdrop(
                    backdrop = thumbBackdrop,
                    shape = { RoundedCornerShape(50) },
                    effects = {
                        val p = pressAnim.value
                        blur(10f.dp.toPx() * (1f - p))
                        lens(10f.dp.toPx() * p, 14f.dp.toPx() * p, chromaticAberration = true)
                    },
                    highlight = {
                        val p = pressAnim.value
                        Highlight.Ambient.copy(
                            width = Highlight.Ambient.width / 1.5f,
                            blurRadius = Highlight.Ambient.blurRadius / 1.5f,
                            alpha = p,
                        )
                    },
                    shadow = {
                        Shadow(radius = 4f.dp, color = Color.Black.copy(alpha = 0.05f))
                    },
                    innerShadow = {
                        InnerShadow(radius = 4f.dp * pressAnim.value, alpha = pressAnim.value)
                    },
                    layerBlock = {
                        scaleX = scaleXAnim.value
                        scaleY = scaleYAnim.value
                    },
                    onDrawSurface = {
                        drawRect(Color.White.copy(alpha = 1f - pressAnim.value))
                    },
                )
                .size(40.dp, 24.dp),
        )
    }
}

/** [GlassSlider] backed by a Material3 [SliderState], keeping the caller's state plumbing intact. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GlassSlider(
    state: SliderState,
    onValueChange: ((Float) -> Unit)? = null,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: SliderColors? = null,
) {
    com.metrolist.shared.ui.components.GlassSlider(
        value = state.value,
        onValueChange = { newValue ->
            state.value = newValue
            onValueChange?.invoke(newValue)
        },
        modifier = modifier,
        enabled = enabled,
        valueRange = state.trackRange,
        steps = state.steps,
        onValueChangeFinished = onValueChangeFinished,
        colors = colors,
    )
}
