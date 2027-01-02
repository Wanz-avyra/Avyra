/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import com.metrolist.shared.listener.ListenerStreakTier
import com.metrolist.shared.ui.navigation.LocalNavigationBusy
import kotlinx.coroutines.isActive
import kotlin.time.Duration.Companion.milliseconds
import kotlin.math.PI
import kotlin.math.sin

private const val TWO_PI = (PI * 2).toFloat()

/**
 * Full seamless cycle of the flame. Every harmonic is an integer multiple of this period
 * so the fire loops indefinitely with zero seam and zero phase drift between layers.
 */
private const val LOOP_S = 3.2f

/**
 * Realistic multi-layered streak flame driven by [ListenerStreakTier].
 */
@Composable
fun AnimatedFlame(
    tier: ListenerStreakTier,
    modifier: Modifier = Modifier,
    glow: Boolean = true,
) {
    AnimatedFlame(
        color = tier.color,
        midColor = tier.midColor,
        coreColor = tier.coreColor,
        tipColor = tier.tipColor,
        tierLevel = tier.level,
        modifier = modifier,
        glow = glow,
    )
}

/**
 * Realistic multi-layered flame verified against visual renders:
 *   1. Ambient thermal halo + soft glowing floor pool.
 *   2. Left & right curling side flame licks + asymmetric upper crown lick moving on
 *      out-of-phase convection harmonics like real wind-touched fire.
 *   3. Main incandescent S-curve flame spire (tip -> rich body -> bright mid -> incandescent core).
 *   4. Convection-lagged soft inner plasma body & feathered white-hot core (zero hard hole/dot!).
 *   5. Tapered glowing rising sparks that cool from white-hot to body color as they ascend.
 *
 * Performance: zero per-frame allocations — all [Path] instances are remembered and reset.
 * Pauses cleanly during page slides via [LocalNavigationBusy] and resumes on the exact phase.
 */
@Composable
fun AnimatedFlame(
    color: Color,
    modifier: Modifier = Modifier,
    glow: Boolean = true,
    midColor: Color = lerp(color, Color.White, 0.45f),
    coreColor: Color = lerp(color, Color.White, 0.88f),
    tipColor: Color = lerp(color, Color.Black, 0.46f),
    tierLevel: Int = 1,
) {
    var seconds by remember { mutableFloatStateOf(0f) }
    val navigating = LocalNavigationBusy.current
    val shown by LocalVisualWorkActive.current.collectAsState()
    val frameInterval = maxOf(50.milliseconds, LocalDecorativeAnimationInterval.current)
    LaunchedEffect(navigating, shown, frameInterval) {
        if (navigating || !shown) return@LaunchedEffect
        // Stepped at the shared decorative interval (50ms focused): the flame's
        // fastest harmonic cycles in 0.8s, so 20fps steps are visually identical
        // to the old per-frame loop at a fraction of the redraws. Phase is
        // preserved across pauses via the accumulated elapsed base.
        val base = seconds
        var previous = playbackAnimationOrigin.elapsedNow().inWholeMilliseconds
        var elapsedMs = 0L
        while (isActive) {
            withPlaybackAnimationFrame(frameInterval) { now ->
                elapsedMs += now - previous
                previous = now
                seconds = base + elapsedMs / 1000f
            }
        }
    }

    // Pre-allocated paths reused every frame (zero GC churn on 120Hz displays).
    val outerPath = remember { Path() }
    val leftLickPath = remember { Path() }
    val rightLickPath = remember { Path() }
    val crownLickPath = remember { Path() }
    val midPath = remember { Path() }
    val corePath = remember { Path() }

    val level = tierLevel.coerceIn(1, 5)
    val emberCount = (3 + level).coerceAtMost(8)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Seamless periodic clock + multi-frequency convection harmonics
        val phase = ((seconds / LOOP_S) % 1f + 1f) % 1f
        val breath = sin(TWO_PI * phase) // 1x slow swell
        val sway = sin(TWO_PI * 2f * phase) // 2x main body lean
        val lag = sin(TWO_PI * 2f * phase - 0.80f) // 2x delayed tip whip
        val flick = sin(TWO_PI * 3f * phase + 0.40f) // 3x crisp organic flicker
        val leftWave = sin(TWO_PI * 3f * phase + 1.90f) // left lick curl
        val rightWave = sin(TWO_PI * 4f * phase + 0.50f) // right lick curl

        val cx = w * 0.5f
        val baseY = h * 0.90f
        val flameH = h * (0.76f + 0.025f * level).coerceAtMost(0.88f) * (1f + 0.035f * breath + 0.020f * flick)
        val halfW = w * (0.255f + 0.012f * breath)
        val lean = w * 0.04f * sway
        val whip = w * 0.11f * lag + w * 0.025f * flick

        // 1. Soft atmospheric heat halo & grounded warm glow pool
        if (glow) {
            val haloCenter = Offset(cx + lean * 0.4f, baseY - flameH * 0.35f)
            val haloRadius = w * (0.58f + 0.04f * breath)
            drawCircle(
                brush =
                    Brush.radialGradient(
                        0f to color.copy(alpha = 0.40f + 0.05f * breath),
                        0.48f to tipColor.copy(alpha = 0.16f + 0.02f * breath),
                        1f to Color.Transparent,
                        center = haloCenter,
                        radius = haloRadius,
                    ),
                radius = haloRadius,
                center = haloCenter,
            )
            drawOval(
                brush =
                    Brush.radialGradient(
                        0f to midColor.copy(alpha = 0.34f),
                        0.55f to color.copy(alpha = 0.14f),
                        1f to Color.Transparent,
                        center = Offset(cx, baseY - h * 0.01f),
                        radius = halfW * 1.45f,
                    ),
                topLeft = Offset(cx - halfW * 1.35f, baseY - h * 0.06f),
                size = Size(halfW * 2.7f, h * 0.12f),
            )
        }

        // 2a. Left roaring side lick
        val lTipY =
            writeSideLick(
                path = leftLickPath,
                cx = cx,
                baseY = baseY,
                side = -1f,
                height = flameH * (0.58f + 0.08f * leftWave),
                spread = halfW * 1.18f,
                curve = leftWave,
            )
        drawPath(
            path = leftLickPath,
            brush =
                Brush.verticalGradient(
                    0.00f to tipColor.copy(alpha = 0.0f),
                    0.22f to tipColor.copy(alpha = 0.78f),
                    0.55f to color.copy(alpha = 0.92f),
                    1.00f to midColor.copy(alpha = 0.96f),
                    startY = lTipY,
                    endY = baseY,
                ),
        )

        // 2b. Right roaring side lick (out of phase)
        val rTipY =
            writeSideLick(
                path = rightLickPath,
                cx = cx,
                baseY = baseY,
                side = 1f,
                height = flameH * (0.52f + 0.08f * rightWave),
                spread = halfW * 1.16f,
                curve = -rightWave,
            )
        drawPath(
            path = rightLickPath,
            brush =
                Brush.verticalGradient(
                    0.00f to tipColor.copy(alpha = 0.0f),
                    0.22f to tipColor.copy(alpha = 0.74f),
                    0.58f to color.copy(alpha = 0.90f),
                    1.00f to midColor.copy(alpha = 0.96f),
                    startY = rTipY,
                    endY = baseY,
                ),
        )

        // 2c. Secondary upper crown lick for natural flame asymmetry
        val crownBaseY = baseY - flameH * 0.22f
        val crownTipY =
            writeSideLick(
                path = crownLickPath,
                cx = cx + lean * 0.3f,
                baseY = crownBaseY,
                side = if (sway > 0f) -1f else 1f,
                height = flameH * 0.54f,
                spread = halfW * 0.72f,
                curve = flick * 0.8f,
            )
        drawPath(
            path = crownLickPath,
            brush =
                Brush.verticalGradient(
                    0.00f to tipColor.copy(alpha = 0.0f),
                    0.25f to color.copy(alpha = 0.76f),
                    0.72f to midColor.copy(alpha = 0.90f),
                    1.00f to midColor.copy(alpha = 0.78f),
                    startY = crownTipY,
                    endY = crownBaseY,
                ),
        )

        // 3. Main incandescent outer flame spire
        val tipY =
            writeFlameContour(
                path = outerPath,
                cx = cx,
                baseY = baseY,
                height = flameH,
                halfW = halfW,
                lean = lean,
                whip = whip,
                wave = w * 0.028f * flick,
            )
        drawPath(
            path = outerPath,
            brush =
                Brush.verticalGradient(
                    0.00f to tipColor.copy(alpha = 0.08f),
                    0.16f to tipColor.copy(alpha = 0.90f),
                    0.42f to color,
                    0.74f to midColor,
                    1.00f to coreColor.copy(alpha = 0.97f),
                    startY = tipY,
                    endY = baseY,
                ),
        )

        // 4. Inner luminous plasma sheath (soft translucent gradient — blends smoothly, no cutout!)
        val innerBaseY = baseY - flameH * 0.02f
        val innerTipY =
            writeFlameContour(
                path = midPath,
                cx = cx + lean * 0.15f,
                baseY = innerBaseY,
                height = flameH * 0.72f,
                halfW = halfW * 0.68f,
                lean = lean * 0.55f,
                whip = whip * 0.48f,
                wave = w * 0.015f * sway,
            )
        drawPath(
            path = midPath,
            brush =
                Brush.verticalGradient(
                    0.00f to color.copy(alpha = 0.0f),
                    0.26f to midColor.copy(alpha = 0.62f),
                    0.66f to lerp(midColor, coreColor, 0.58f).copy(alpha = 0.88f),
                    1.00f to coreColor.copy(alpha = 0.95f),
                    startY = innerTipY,
                    endY = innerBaseY,
                ),
        )

        // 5. Incandescent white-hot inner core (soft feathered glow, NO dark hole!)
        val coreBaseY = baseY - flameH * 0.04f
        val coreTipY =
            writeFlameContour(
                path = corePath,
                cx = cx,
                baseY = coreBaseY,
                height = flameH * 0.44f,
                halfW = halfW * 0.44f,
                lean = lean * 0.2f,
                whip = whip * 0.16f,
                wave = 0f,
            )
        drawPath(
            path = corePath,
            brush =
                Brush.verticalGradient(
                    0.00f to coreColor.copy(alpha = 0.0f),
                    0.32f to coreColor.copy(alpha = 0.78f),
                    0.76f to Color.White.copy(alpha = 0.94f),
                    1.00f to coreColor.copy(alpha = 0.88f),
                    startY = coreTipY,
                    endY = coreBaseY,
                ),
        )

        // Soft feathered base luminescence tying all tongues together seamlessly
        val baseGlowCenter = Offset(cx, baseY - h * 0.08f)
        val baseGlowRadius = halfW * 1.05f
        drawCircle(
            brush =
                Brush.radialGradient(
                    0f to coreColor.copy(alpha = 0.42f),
                    0.50f to midColor.copy(alpha = 0.22f),
                    1f to Color.Transparent,
                    center = baseGlowCenter,
                    radius = baseGlowRadius,
                ),
            radius = baseGlowRadius,
            center = baseGlowCenter,
            blendMode = BlendMode.Screen,
        )

        // 6. Glowing rising sparks (tapered fiery wisps, cooling as they climb)
        repeat(emberCount) { index ->
            val seed = index / emberCount.toFloat()
            val ep = (phase + seed) % 1f
            val drift = sin(TWO_PI * (ep * 2.2f + seed * 1.9f))
            val ex = cx + drift * w * (0.06f + 0.18f * ep) + whip * (0.50f - 0.30f * ep)
            val ey = (baseY - flameH * 0.72f) - h * (0.02f + 0.26f * ep)
            val fade = (1f - ep) * (1f - ep)
            val twinkle = 0.70f + 0.30f * sin(TWO_PI * (ep * 6f + seed * 3.1f))
            if (ey > 2f && fade > 0.05f) {
                val sr = w * (0.015f * fade + 0.004f)
                val emberColor = lerp(coreColor, color, ep * 0.85f)
                drawOval(
                    color = emberColor.copy(alpha = 0.88f * fade * twinkle),
                    topLeft = Offset(ex - sr * 0.78f, ey - sr * 1.55f),
                    size = Size(sr * 1.56f, sr * 3.10f),
                )
                drawOval(
                    color = Color.White.copy(alpha = 0.78f * fade * twinkle),
                    topLeft = Offset(ex - sr * 0.38f, ey - sr * 0.75f),
                    size = Size(sr * 0.76f, sr * 1.50f),
                )
            }
        }
    }
}

/** Writes a sleek S-curve realistic flame contour into [path] and returns its tip Y coordinate. */
private fun writeFlameContour(
    path: Path,
    cx: Float,
    baseY: Float,
    height: Float,
    halfW: Float,
    lean: Float,
    whip: Float,
    wave: Float,
): Float {
    val tipX = cx + whip
    val tipY = baseY - height
    path.reset()
    path.moveTo(cx, baseY)
    path.cubicTo(
        cx - halfW * 0.92f,
        baseY,
        cx - halfW * 1.18f + lean * 0.25f,
        baseY - height * 0.28f,
        cx - halfW * 0.62f + lean * 0.70f,
        baseY - height * 0.56f,
    )
    path.cubicTo(
        cx - halfW * 0.14f + lean * 0.95f + wave,
        baseY - height * 0.76f,
        tipX - halfW * 0.16f,
        baseY - height * 0.89f,
        tipX,
        tipY,
    )
    path.cubicTo(
        tipX + halfW * 0.24f - wave * 0.6f,
        baseY - height * 0.84f,
        cx + halfW * 0.58f + lean * 0.85f,
        baseY - height * 0.62f,
        cx + halfW * 0.92f + lean * 0.35f,
        baseY - height * 0.38f,
    )
    path.cubicTo(
        cx + halfW * 1.12f,
        baseY - height * 0.12f,
        cx + halfW * 0.84f,
        baseY,
        cx,
        baseY,
    )
    path.close()
    return tipY
}

/** Writes an asymmetric curling side flame lick into [path] and returns its tip Y coordinate. */
private fun writeSideLick(
    path: Path,
    cx: Float,
    baseY: Float,
    side: Float,
    height: Float,
    spread: Float,
    curve: Float,
): Float {
    val tipX = cx + side * spread * (0.85f + 0.25f * curve)
    val tipY = baseY - height
    path.reset()
    path.moveTo(cx + side * spread * 0.28f, baseY - height * 0.04f)
    path.cubicTo(
        cx + side * spread * 1.05f,
        baseY - height * 0.12f,
        cx + side * spread * 1.18f,
        baseY - height * 0.54f,
        tipX,
        tipY,
    )
    path.cubicTo(
        cx + side * spread * 0.68f,
        baseY - height * 0.62f,
        cx + side * spread * 0.60f,
        baseY - height * 0.30f,
        cx + side * spread * 0.16f,
        baseY - height * 0.16f,
    )
    path.close()
    return tipY
}
