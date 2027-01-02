package com.metrolist.shared.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.material3.MotionScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.ContentDrawScope
import androidx.compose.ui.draw.DrawModifierNode
import androidx.compose.ui.graphics.Color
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
    override fun create(interactionSource: InteractionSource) =
        object : Modifier.Node(), DrawModifierNode {
            private val overlayAlpha = Animatable(0f)

            init {
                coroutineScope.launch {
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

            override fun ContentDrawScope.draw() {
                drawContent()
                val alpha = overlayAlpha.value
                if (alpha > 0f) {
                    drawRect(Color.White.copy(alpha = alpha))
                }
            }
        }

    override fun equals(other: Any?): Boolean = other is IosFadeIndication

    override fun hashCode(): Int = javaClass.hashCode()
}
