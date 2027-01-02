package com.metrolist.shared.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * iOS-style motion tokens, sourced from kjmin-dev/xds `MotionTokens` (tokens.g.dart):
 * durations fast 120ms / normal 200ms / slow 320ms (large surfaces), easings standard
 * Cubic(0.2, 0, 0, 1), enter Cubic(0, 0, 0, 1), exit Cubic(0.3, 0, 1, 1), press scale 0.97,
 * springDefault stiffness 700 / damping 0.9, springFast stiffness 1400 / damping 0.9.
 * Springs follow Apple's fluid-interface guidance (WWDC "Designing Fluid Interfaces"):
 * near-critically damped (no overshoot for plain UI, a little life only from momentum),
 * velocity-continuous and interruptible, so drags and programmatic animations blend.
 */
val IosEasingStandard = CubicBezierEasing(0.2f, 0f, 0f, 1f)
val IosEasingEnter = CubicBezierEasing(0f, 0f, 0f, 1f)
val IosEasingExit = CubicBezierEasing(0.3f, 0f, 1f, 1f)

const val IosDurationFastMs = 120
const val IosDurationNormalMs = 200
const val IosDurationSlowMs = 320

/**
 * App-wide [MotionScheme] replacing Material expressive: spatial motion is the token spring
 * (fast 1400 / default 700 / slow 300, damping 0.9 — the stiffness ladder from Compose
 * StandardMotionTokens with the xds damping), effects (alpha/color) are the cheap token
 * tweens, which never overshoot and cost nothing per frame beyond the fade itself.
 */
@Suppress("UNCHECKED_CAST")
object IosMotionScheme : MotionScheme {
    private val defaultSpatialSpec = spring<Any>(dampingRatio = 0.9f, stiffness = 700f)
    private val fastSpatialSpec = spring<Any>(dampingRatio = 0.9f, stiffness = 1400f)
    private val slowSpatialSpec = spring<Any>(dampingRatio = 0.9f, stiffness = 300f)
    private val defaultEffectsSpec = tween<Any>(IosDurationNormalMs, easing = IosEasingStandard)
    private val fastEffectsSpec = tween<Any>(IosDurationFastMs, easing = IosEasingStandard)
    private val slowEffectsSpec = tween<Any>(IosDurationSlowMs, easing = IosEasingStandard)

    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = defaultSpatialSpec as FiniteAnimationSpec<T>

    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = fastSpatialSpec as FiniteAnimationSpec<T>

    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = slowSpatialSpec as FiniteAnimationSpec<T>

    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = defaultEffectsSpec as FiniteAnimationSpec<T>

    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = fastEffectsSpec as FiniteAnimationSpec<T>

    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = slowEffectsSpec as FiniteAnimationSpec<T>
}

/**
 * iOS-style press feedback instead of the Material ripple: a soft highlight fade on
 * touch-down (token fast tween) that fades back out on release. No expanding circle,
 * no shader ripple pass — one full-rect alpha draw only while pressed.
 */
object IosFadeIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        IosFadeIndicationNode(interactionSource)

    override fun equals(other: Any?): Boolean = other is IosFadeIndication

    override fun hashCode(): Int = javaClass.hashCode()
}

/**
 * Collects press interactions only from [onAttach]: `Modifier.Node.coroutineScope`
 * requires an attached node, and the factory `create()` runs before this node is
 * inserted into the chain (from `AbstractClickableNode.onAttach`), so touching
 * `coroutineScope` in an `init` block crashes startup with
 * "Cannot obtain node coordinator. Is the Modifier.Node attached?".
 * Same pattern as `FocusOutlineIndicationNode`.
 */
private class IosFadeIndicationNode(
    private val interactionSource: InteractionSource,
) : Modifier.Node(), DrawModifierNode {
    private val overlayAlpha = Animatable(0f)
    private var collectJob: Job? = null

    override fun onAttach() {
        collectJob?.cancel()
        collectJob =
            coroutineScope.launch {
                overlayAlpha.snapTo(0f)
                interactionSource.interactions.collect { interaction ->
                    when (interaction) {
                        is PressInteraction.Press ->
                            overlayAlpha.animateTo(0.10f, tween(IosDurationFastMs, easing = IosEasingStandard))
                        is PressInteraction.Release, is PressInteraction.Cancel ->
                            overlayAlpha.animateTo(0f, tween(IosDurationFastMs, easing = IosEasingStandard))
                    }
                }
            }
    }

    override fun onDetach() {
        collectJob?.cancel()
        collectJob = null
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val alpha = overlayAlpha.value
        if (alpha > 0f) {
            drawRect(Color.White.copy(alpha = alpha))
        }
    }
}


/**
 * iOS activity indicator: twelve tapered spokes rotating clockwise with a fading trail,
 * replacing Material's circular arc spinner everywhere. Size comes from the caller's
 * modifier (24dp when unspecified); [strokeWidth] only thickens the spokes, for
 * compatibility with former CircularProgressIndicator call sites.
 */
@Composable
fun IosActivityIndicator(
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    strokeWidth: Dp = 3.dp,
) {
    val resolved = if (color == Color.Unspecified) LocalContentColor.current else color
    val transition = rememberInfiniteTransition(label = "iosActivityIndicator")
    val rotation by
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Restart),
            label = "iosSpinnerRotation",
        )
    Canvas(modifier.size(24.dp)) {
        val minDim = size.minDimension
        val w = (minDim * 0.11f).coerceAtLeast(strokeWidth.toPx() * 0.5f).coerceAtLeast(1.dp.toPx())
        val outerR = minDim / 2f - w / 2f
        val spokeLen = minDim * 0.30f
        val cx = size.width / 2f
        val cy = size.height / 2f
        for (i in 0 until 12) {
            val alpha = 0.12f + 0.88f * (i / 11f)
            rotate(rotation + i * 30f, pivot = center) {
                drawLine(
                    color = resolved.copy(alpha = resolved.alpha * alpha),
                    start = Offset(cx, cy - outerR),
                    end = Offset(cx, cy - outerR + spokeLen),
                    strokeWidth = w,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

/**
 * iOS-style determinate progress bar: a thin rounded track with a matching fill.
 * A null [progress] lambda is indeterminate and slides a segment across the track.
 */
@Composable
fun IosProgressBar(
    progress: (() -> Float)? = null,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    trackColor: Color = Color.Unspecified,
) {
    val resolvedColor = if (color == Color.Unspecified) MaterialTheme.colorScheme.primary else color
    val resolvedTrack =
        if (trackColor == Color.Unspecified) resolvedColor.copy(alpha = 0.18f) else trackColor
    val shape = RoundedCornerShape(50)
    Box(modifier.height(4.dp).clip(shape).background(resolvedTrack)) {
        if (progress != null) {
            val fraction = progress().coerceIn(0f, 1f)
            if (fraction > 0f) {
                Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(shape).background(resolvedColor))
            }
        } else {
            val transition = rememberInfiniteTransition(label = "iosProgressBar")
            val phase by
                transition.animateFloat(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec =
                        infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
                    label = "iosProgressBarPhase",
                )
            BoxWithConstraints(Modifier.fillMaxHeight().fillMaxWidth()) {
                val widthPx = constraints.maxWidth.toFloat()
                Box(
                    Modifier
                        .offset { IntOffset(((-0.35f + phase * 1.7f) * widthPx).toInt(), 0) }
                        .fillMaxWidth(0.35f)
                        .fillMaxHeight()
                        .clip(shape)
                        .background(resolvedColor),
                )
            }
        }
    }
}

/**
 * iOS-style determinate progress ring (thin stroke, round caps, starts at twelve o'clock),
 * replacing Material's wavy expressive ring. [animate] is accepted for call-site
 * compatibility; a determinate ring has no wave to freeze.
 */
@Composable
fun IosProgressRing(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    trackColor: Color = Color.Unspecified,
    animate: Boolean = true,
) {
    val resolvedColor = if (color == Color.Unspecified) MaterialTheme.colorScheme.primary else color
    val resolvedTrack =
        if (trackColor == Color.Unspecified) resolvedColor.copy(alpha = 0.25f) else trackColor
    Canvas(modifier) {
        val minDim = size.minDimension
        val w = (minDim * 0.09f).coerceAtLeast(1.5.dp.toPx())
        val arcSize = Size(minDim - w, minDim - w)
        val topLeft =
            Offset(
                (size.width - minDim) / 2f + w / 2f,
                (size.height - minDim) / 2f + w / 2f,
            )
        drawArc(
            color = resolvedTrack,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(w, cap = StrokeCap.Round),
        )
        val sweep = progress().coerceIn(0f, 1f) * 360f
        if (sweep > 0f) {
            drawArc(
                color = resolvedColor,
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(w, cap = StrokeCap.Round),
            )
        }
    }
}
