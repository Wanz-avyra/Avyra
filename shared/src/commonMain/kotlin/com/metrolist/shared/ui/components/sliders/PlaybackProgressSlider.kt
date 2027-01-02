/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components.sliders

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.SliderStyle
import com.metrolist.shared.ui.LocalIsTv
import com.metrolist.shared.ui.playback.retainPlaybackKeyFocus

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlaybackProgressSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    showThumb: Boolean = true,
    style: SliderStyle = Settings.shared.sliderStyle,
    colors: SliderColors = SliderDefaults.colors(),
    bufferedFraction: Float = 0f,
    bufferedFractionProvider: () -> Float = { bufferedFraction },
    animate: Boolean = true,
    trackThicknessDp: Float = Settings.shared.sliderTrackThicknessDp,
    valueProvider: (() -> Float)? = null,
    songId: String? = null,
    metroTransitionState: MetroProgressTransitionState = remember { MetroProgressTransitionState() },
    // iOS scrubber (Apple Music): slim rounded track, small knob that grows while dragging.
    iosPlain: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val sliderDragging by interactionSource.collectIsDraggedAsState()
    val sliderPressed by interactionSource.collectIsPressedAsState()

    val latestValue by rememberUpdatedState(value)
    val latestValueProvider by rememberUpdatedState(valueProvider)
    val initialValue =
        remember {
            Snapshot.withoutReadObservation {
                (valueProvider?.invoke() ?: value)
                    .takeIf { it.isFinite() }
                    ?.coerceIn(0f, 1f) ?: 0f
            }
        }
    val sliderState = rememberSliderState(value = initialValue)
    // Zero-slop overlay gesture (iosPlain below) owns the thumb while touching; the
    // provider sync must stay out of its way exactly like it does for Material drags.
    var gestureActive by remember { mutableStateOf(false) }
    val latestEnabled by rememberUpdatedState(enabled)
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)
    val latestRtl by rememberUpdatedState(LocalLayoutDirection.current == LayoutDirection.Rtl)
    LaunchedEffect(sliderState) {
        snapshotFlow { latestValueProvider?.invoke() ?: latestValue }.collect { position ->
            // iOS scrubber: while the finger owns the thumb, the gesture writes
            // sliderState directly -- writing the provider value over it here
            // would fight the drag and make the thumb lag behind the finger.
            // Sync resumes on release (and lands on the pending seek target).
            if (iosPlain && (sliderDragging || sliderPressed || gestureActive)) return@collect
            sliderState.value = position.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
        }
    }

    val focused by interactionSource.collectIsFocusedAsState()
    val isTv = LocalIsTv.current
    val focusColor = MaterialTheme.colorScheme.primary
    if (style == SliderStyle.DEFAULT_BUFFERED) {
        // The Default slider stays stock, so the buffered part only shows on this separate style.
        val bufferedTrack: @Composable (SliderState) -> Unit = { BufferedStockTrack(it, bufferedFractionProvider, colors, enabled) }
        val stockModifier =
            modifier
                .retainPlaybackKeyFocus()
                .fillMaxWidth()
                .then(if (isTv && focused) Modifier.border(3.dp, focusColor, RoundedCornerShape(8.dp)) else Modifier)
        if (!showThumb) {
            Slider(
                state = sliderState,
                modifier = stockModifier,
                enabled = enabled,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                colors = colors,
                interactionSource = interactionSource,
                thumb = { Spacer(Modifier.size(0.dp)) },
                track = bufferedTrack,
            )
        } else {
            Slider(
                state = sliderState,
                modifier = stockModifier,
                enabled = enabled,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                colors = colors,
                interactionSource = interactionSource,
                track = bufferedTrack,
            )
        }
        return
    }
    if (iosPlain) {
        // Custom iOS scrubber drawn in a single Canvas: the value is read only in the
        // draw phase and the gesture writes it directly, so a drag does no SliderLayout
        // measure pass, no competing Material draggable and no thumb-state morphing —
        // the thumb tracks the finger 1:1 with zero slop. Material Slider stays for
        // the other styles.
        var keyScrubbing by remember { mutableStateOf(false) }
        val thumbScale by animateFloatAsState(
            targetValue = if (gestureActive || keyScrubbing) 1.45f else 1f,
            animationSpec = if (animate) spring(dampingRatio = 0.9f, stiffness = 1200f, visibilityThreshold = 0.01f) else snap(),
            label = "iosThumbScale",
        )
        val activeColor = if (enabled) colors.activeTrackColor else colors.disabledActiveTrackColor
        val inactiveColor = if (enabled) colors.inactiveTrackColor else colors.disabledInactiveTrackColor
        Box(
            modifier =
                modifier
                    .retainPlaybackKeyFocus()
                    .fillMaxWidth()
                    .height(48.dp)
                    .focusable(enabled, interactionSource)
                    .onPreviewKeyEvent { event ->
                        if (!latestEnabled) {
                            false
                        } else {
                            val step = 0.02f
                            val delta =
                                when (event.key) {
                                    Key.DirectionRight -> if (latestRtl) -step else step
                                    Key.DirectionLeft -> if (latestRtl) step else -step
                                    else -> 0f
                                }
                            if (delta == 0f) {
                                false
                            } else if (event.type == KeyEventType.KeyDown) {
                                val next = (sliderState.value + delta).coerceIn(0f, 1f)
                                sliderState.value = next
                                latestOnValueChange(next)
                                keyScrubbing = true
                                true
                            } else if (event.type == KeyEventType.KeyUp && keyScrubbing) {
                                keyScrubbing = false
                                latestOnValueChangeFinished()
                                true
                            } else {
                                false
                            }
                        }
                    }
                    .semantics {
                        if (!enabled) disabled()
                        progressBarRangeInfo =
                            ProgressBarRangeInfo(
                                currentValue = sliderState.value.coerceIn(0f, 1f) * 100f,
                                range = 0f..100f,
                            )
                        setProgress { target ->
                            if (!latestEnabled) {
                                false
                            } else {
                                val coerced = target.coerceIn(0f, 1f)
                                sliderState.value = coerced
                                latestOnValueChange(coerced)
                                latestOnValueChangeFinished()
                                true
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val downEvent = awaitPointerEvent(PointerEventPass.Initial)
                                val downChange = downEvent.changes.firstOrNull() ?: continue
                                if (downEvent.type != PointerEventType.Press || !downChange.pressed) continue
                                if (!latestEnabled) continue
                                val insetPx = 9.dp.toPx()
                                val travelPx = (size.width.toFloat() - insetPx * 2f).coerceAtLeast(1f)
                                fun fraction(x: Float): Float {
                                    val f = (x - insetPx) / travelPx
                                    return (if (latestRtl) 1f - f else f).coerceIn(0f, 1f)
                                }
                                val pointerId = downChange.id
                                gestureActive = true
                                var finished = false
                                try {
                                    val initial = fraction(downChange.position.x)
                                    downChange.consume()
                                    sliderState.value = initial
                                    latestOnValueChange(initial)
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        val change = event.changes.firstOrNull { it.id == pointerId } ?: continue
                                        if (!change.pressed) {
                                            change.consume()
                                            break
                                        }
                                        val next = fraction(change.position.x)
                                        change.consume()
                                        if (next != sliderState.value) {
                                            sliderState.value = next
                                            latestOnValueChange(next)
                                        }
                                    }
                                    finished = true
                                    latestOnValueChangeFinished()
                                } finally {
                                    gestureActive = false
                                    if (!finished) latestOnValueChangeFinished()
                                }
                            }
                        }
                    }
                    .then(if (isTv && focused) Modifier.border(3.dp, focusColor, RoundedCornerShape(8.dp)) else Modifier),
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val raw = sliderState.value.coerceIn(0f, 1f)
                val rtl = layoutDirection == LayoutDirection.Rtl
                val thumbRadiusPx = 6.dp.toPx()
                // Travel inset fits the fully grown thumb (6dp x 1.45) so it never clips at the ends.
                val travelInsetPx = 9.dp.toPx()
                val travel = (size.width - travelInsetPx * 2f).coerceAtLeast(0f)
                val playX = if (rtl) size.width - travelInsetPx - travel * raw else travelInsetPx + travel * raw
                val buffered = bufferedFractionProvider().coerceIn(0f, 1f)
                val bufferedX = if (rtl) size.width - travelInsetPx - travel * buffered else travelInsetPx + travel * buffered
                val trackHeightPx = 5.dp.toPx()
                val trackTop = (size.height - trackHeightPx) / 2f
                val corner = CornerRadius(trackHeightPx / 2f, trackHeightPx / 2f)
                drawRoundRect(
                    color = inactiveColor,
                    topLeft = Offset(0f, trackTop),
                    size = Size(size.width, trackHeightPx),
                    cornerRadius = corner,
                )
                val bufStart = minOf(playX, bufferedX)
                val bufEnd = maxOf(playX, bufferedX)
                if (bufEnd > bufStart) {
                    drawRoundRect(
                        color = activeColor.copy(alpha = 0.28f),
                        topLeft = Offset(bufStart, trackTop),
                        size = Size(bufEnd - bufStart, trackHeightPx),
                        cornerRadius = corner,
                    )
                }
                val fillStart = if (rtl) playX else 0f
                val fillWidth = if (rtl) size.width - playX else playX
                if (fillWidth > 0f) {
                    drawRoundRect(
                        color = activeColor,
                        topLeft = Offset(fillStart, trackTop),
                        size = Size(fillWidth, trackHeightPx),
                        cornerRadius = corner,
                    )
                }
                if (showThumb) {
                    drawCircle(
                        color = if (enabled) colors.thumbColor else colors.disabledThumbColor,
                        radius = thumbRadiusPx * thumbScale,
                        center = Offset(playX, size.height / 2f),
                    )
                }
            }
        }
        return
    }
    if (style == SliderStyle.DEFAULT) {
        if (!showThumb) {
            Slider(
                state = sliderState,
                modifier =
                    modifier
                        .retainPlaybackKeyFocus()
                        .fillMaxWidth()
                        .then(if (isTv && focused) Modifier.border(3.dp, focusColor, RoundedCornerShape(8.dp)) else Modifier),
                enabled = enabled,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                colors = colors,
                interactionSource = interactionSource,
                thumb = { Spacer(Modifier.size(0.dp)) },
            )
        } else {
            Slider(
                state = sliderState,
                modifier =
                    modifier
                        .retainPlaybackKeyFocus()
                        .fillMaxWidth()
                        .then(if (isTv && focused) Modifier.border(3.dp, focusColor, RoundedCornerShape(8.dp)) else Modifier),
                enabled = enabled,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                colors = colors,
                interactionSource = interactionSource,
            )
        }
        return
    }

    val trackThickness = trackThicknessDp.coerceIn(2f, 10f).dp
    val dragging by interactionSource.collectIsDraggedAsState()
    val activeColor = if (enabled) colors.activeTrackColor else colors.disabledActiveTrackColor
    val inactiveColor = activeColor.copy(alpha = activeColor.alpha * (77f / 255f))
    val motionScale = rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
    val motionEnabled = animate && motionScale > 0f

    Slider(
        state = sliderState,
        modifier =
            modifier
                .retainPlaybackKeyFocus()
                .fillMaxWidth()
                .height(48.dp)
                .then(if (focused && !isTv) Modifier.border(1.dp, activeColor) else Modifier)
                .drawWithContent {
                    drawContent()
                    if (isTv && focused) {
                        val fraction = if (layoutDirection == LayoutDirection.Rtl) 1f - sliderState.value else sliderState.value
                        drawCircle(
                            color = focusColor,
                            radius = 12.dp.toPx(),
                            center = Offset(size.width * fraction, center.y),
                            style = Stroke(3.dp.toPx()),
                        )
                    }
                },
        enabled = enabled,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        colors = colors,
        interactionSource = interactionSource,
        thumb = { Spacer(Modifier.size(0.dp)) },
        track = { state ->
            when (style) {
                SliderStyle.METRO -> {
                    MetroProgress(
                        progress = { state.value },
                        bufferedFraction = bufferedFractionProvider,
                        color = activeColor,
                        isDragging = dragging,
                        animate = motionEnabled,
                        songId = songId,
                        transitionState = metroTransitionState,
                    )
                }

                SliderStyle.SQUIGGLY -> {
                    SquigglyProgress(
                        progress = { state.value },
                        bufferedFraction = bufferedFractionProvider,
                        color = activeColor,
                        isPlaying = isPlaying,
                        isDragging = dragging,
                        animate = motionEnabled,
                        thickness = trackThickness,
                        showThumb = showThumb,
                    )
                }

                SliderStyle.WAVY, SliderStyle.LINEAR_WAVY -> {
                    // Ported from Metrolist's WavySlider: spring amplitude and 8dp round thumb.
                    val amplitude by animateFloatAsState(
                        targetValue = if (isPlaying) 1f else 0f,
                        animationSpec = if (animate) ProgressIndicatorDefaults.ProgressAnimationSpec else snap(),
                        label = "amplitude",
                    )
                    val stroke = with(LocalDensity.current) { Stroke(width = trackThickness.toPx(), cap = StrokeCap.Round) }
                    val thumbRadius = maxOf(8.dp, trackThickness)
                    val waveHeight =
                        WavyProgressIndicatorDefaults.LinearContainerHeight *
                            (trackThickness / MaterialWavyStrokeWidth)
                    Box(
                        Modifier.fillMaxWidth().height(maxOf(waveHeight, thumbRadius * 2)),
                        contentAlignment = Alignment.Center,
                    ) {
                        WavyProgress(
                            progress = { state.value },
                            bufferedFraction = bufferedFractionProvider,
                            amplitude = amplitude,
                            color = activeColor,
                            trackColor = inactiveColor,
                            stroke = stroke,
                            gapSize = WavyProgressIndicatorDefaults.LinearIndicatorTrackGapSize + if (showThumb) thumbRadius else 0.dp,
                            moving = motionEnabled && isPlaying && !dragging,
                            thumbRadius = if (showThumb) thumbRadius else 0.dp,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (showThumb) {
                            Canvas(Modifier.fillMaxWidth().height(thumbRadius * 2)) {
                                val fraction = if (layoutDirection == LayoutDirection.Rtl) 1f - state.value else state.value
                                drawCircle(
                                    color = if (enabled) colors.thumbColor else colors.disabledThumbColor,
                                    radius = thumbRadius.toPx(),
                                    center = Offset(size.width * fraction, center.y),
                                )
                            }
                        }
                    }
                }

                else -> {
                    // Aureon: hairline track with a tall vertical scrub handle and a dot marking the track end.
                    val handleHeight = maxOf(trackThickness * 4.5f, 18.dp)
                    val handleWidth = 4.dp
                    Canvas(Modifier.fillMaxWidth().height(maxOf(handleHeight, trackThickness))) {
                        val playedX = size.width * state.value
                        val rawBuffered = bufferedFractionProvider().takeIf { it.isFinite() } ?: state.value
                        val bufferedX = size.width * rawBuffered.coerceIn(state.value, 1f)
                        val strokeWidth = trackThickness.toPx()
                        scale(scaleX = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f, scaleY = 1f) {
                            drawLine(inactiveColor, Offset(0f, center.y), Offset(size.width, center.y), strokeWidth, StrokeCap.Round)
                            if (bufferedX > playedX) {
                                drawLine(
                                    activeColor.copy(alpha = activeColor.alpha * 0.38f),
                                    Offset(0f, center.y),
                                    Offset(bufferedX, center.y),
                                    strokeWidth,
                                    StrokeCap.Round,
                                )
                            }
                            drawLine(activeColor, Offset(0f, center.y), Offset(playedX, center.y), strokeWidth, StrokeCap.Round)
                            if (showThumb) {
                                drawCircle(
                                    color = inactiveColor,
                                    radius = 3.dp.toPx(),
                                    center = Offset(size.width - 3.dp.toPx(), center.y),
                                )
                                drawRoundRect(
                                    color = activeColor,
                                    topLeft = Offset(playedX - handleWidth.toPx() / 2f, center.y - handleHeight.toPx() / 2f),
                                    size = Size(handleWidth.toPx(), handleHeight.toPx()),
                                    cornerRadius = CornerRadius(handleWidth.toPx() / 2f),
                                )
                            }
                        }
                    }
                }
            }
        },
    )
}

// Shades the buffered part of the stock track's inactive segment and leaves the rest of the stock slider unchanged.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BufferedStockTrack(
    state: SliderState,
    bufferedFraction: () -> Float,
    colors: SliderColors,
    enabled: Boolean,
) {
    val activeColor = if (enabled) colors.activeTrackColor else colors.disabledActiveTrackColor
    SliderDefaults.Track(
        sliderState = state,
        modifier =
            Modifier.drawWithContent {
                drawContent()
                val played = state.value.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
                val buffered = bufferedFraction().takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
                val start = size.width * played + StockThumbClearance.toPx()
                val end = size.width * buffered
                if (end <= start) return@drawWithContent
                val outline = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(size.height / 2f))) }
                scale(scaleX = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f, scaleY = 1f) {
                    clipPath(outline) {
                        drawRoundRect(
                            color = activeColor.copy(alpha = activeColor.alpha * 0.38f),
                            topLeft = Offset(start, 0f),
                            size = Size(end - start, size.height),
                            cornerRadius = CornerRadius(StockTrackInsideCorner.toPx()),
                        )
                    }
                }
            },
        enabled = enabled,
        colors = colors,
    )
}

// The stock track keeps half of its 4 dp thumb plus a 6 dp gap clear on each side of the thumb.
private val StockThumbClearance = 8.dp
private val StockTrackInsideCorner = 2.dp
