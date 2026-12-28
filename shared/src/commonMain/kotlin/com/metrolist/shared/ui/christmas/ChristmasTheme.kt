/**
 * Avyra Christmas Winterland Theme & Animations (Performance-Optimized)
 *
 * Shared Kotlin Multiplatform Compose visuals designed for 60/120fps zero-jank rendering:
 * - Zero per-frame Path / Brush / List allocations across all effects
 * - GPU-cached static display lists for the Winterland banner, fairy lights, snowcaps & borders
 * - Single-draw-call TileMode.Repeated LinearGradient candy-cane borders (zero PathOperation.Difference)
 * - Auto-pauses decorative loops during page slide transitions (LocalNavigationBusy) or when obscured
 */

package com.metrolist.shared.ui.christmas

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.ui.navigation.LocalContentObscured
import com.metrolist.shared.ui.navigation.LocalNavigationBusy
import com.metrolist.shared.ui.navigation.LocalRootContentActive
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

object ChristmasTheme {
    /** Enabled by default to give Avyra the festive Winterland look. */
    const val ENABLED: Boolean = true

    val SkyTop = Color(0xFF071024)
    val SkyMid = Color(0xFF13264A)
    val SkyBottom = Color(0xFF203A66)
    val AuroraMint = Color(0xFF3EF2C0)
    val AuroraBlue = Color(0xFF4FB3FF)
    val MoonCream = Color(0xFFFFF8E2)
    val SnowLight = Color(0xFFF9FCFF)
    val SnowMid = Color(0xFFDDE7F5)
    val SnowShadow = Color(0xFFB4C8E4)
    val CandyRed = Color(0xFFE53935)
    val CandyWhite = Color(0xFFFFFBF4)
    val PineDark = Color(0xFF0B4D2F)
    val PineMid = Color(0xFF157A49)
    val PineLight = Color(0xFF28A463)
    val Gold = Color(0xFFFFD54F)
    val GoldWarm = Color(0xFFFFAB2E)
    val IceBlue = Color(0xFF7CD4FF)
    val GarlandPink = Color(0xFFFF5C8D)
    val BulbColors = listOf(CandyRed, Gold, PineLight, IceBlue, GarlandPink)
    val EqualizerColors = listOf(Color(0xFFFF5252), Color.White, Color(0xFF34D399), Gold)
}

@Composable
private fun rememberHolidayLoopPhase(
    label: String,
    durationMillis: Int,
    targetValue: Float,
    fallback: Float = 0f,
): State<Float> {
    val active =
        !LocalNavigationBusy.current &&
            !LocalContentObscured.current &&
            LocalRootContentActive.current
    val staticState = remember { mutableFloatStateOf(fallback) }
    if (!active) return staticState
    val infinite = rememberInfiniteTransition(label = label)
    return infinite.animateFloat(
        initialValue = 0f,
        targetValue = targetValue,
        animationSpec = infiniteRepeatable(tween(durationMillis = durationMillis, easing = LinearEasing), RepeatMode.Restart),
        label = "${label}_phase",
    )
}

@Immutable
private data class SnowParticleSpec(
    val xSeed: Float,
    val yOffset: Float,
    val speed: Float,
    val radiusDp: Float,
    val swayAmpDp: Float,
    val swayFreq: Float,
    val alpha: Float,
    val kind: Int, // 0 = dot, 1 = star snowflake, 2 = gold sparkle, 3 = candy cane
    val spinSpeed: Float,
    val initialAngle: Float,
)

private val GlobalParticles: List<SnowParticleSpec> by lazy {
    val count = 28
    val list = ArrayList<SnowParticleSpec>(count)
    for (i in 0 until count) {
        val h1 = fract(sin((i + 1) * 12.9898f) * 43758.5453f)
        val h2 = fract(sin((i + 7) * 78.233f) * 24634.6345f)
        val h3 = fract(sin((i + 13) * 39.425f) * 19531.1234f)
        val kind =
            when {
                i == 3 || i == 10 || i == 17 || i == 24 -> 3 // 4 tumbling candy canes
                i % 6 == 0 -> 1 // 5 six-point star snowflakes
                i % 5 == 2 -> 2 // 5 warm golden sparkles
                else -> 0 // crisp snow dots
            }
        list.add(
            SnowParticleSpec(
                xSeed = h1,
                yOffset = h2,
                speed =
                    when (kind) {
                        3 -> 0.14f + h3 * 0.08f
                        1 -> 0.18f + h3 * 0.12f
                        2 -> 0.12f + h3 * 0.09f
                        else -> 0.22f + h3 * 0.20f
                    },
                radiusDp =
                    when (kind) {
                        3 -> 7.5f + h3 * 2.8f
                        1 -> 4.0f + h3 * 2.4f
                        2 -> 2.1f + h3 * 1.4f
                        else -> 1.4f + h3 * 2.1f
                    },
                swayAmpDp = 6f + h3 * 12f,
                swayFreq = 1f + (i % 3).toFloat(),
                alpha =
                    when (kind) {
                        3 -> 0.90f
                        1 -> 0.56f + h2 * 0.34f
                        2 -> 0.45f + h2 * 0.45f
                        else -> 0.36f + h2 * 0.46f
                    },
                kind = kind,
                spinSpeed = if (i % 2 == 0) 1f else -1f,
                initialAngle = h3 * 360f,
            ),
        )
    }
    list
}

@Immutable
private data class BannerStarSpec(
    val xFrac: Float,
    val yFrac: Float,
    val rDp: Float,
    val isFourPoint: Boolean,
    val phaseOffset: Float,
)

private val BannerStars: List<BannerStarSpec> by lazy {
    List(22) { i ->
        BannerStarSpec(
            xFrac = fract(sin((i + 1) * 19.31f) * 43758.5f),
            yFrac = fract(sin((i + 5) * 47.17f) * 24634.6f) * 0.56f,
            rDp = 1.0f + (i % 3) * 0.52f,
            isFourPoint = i % 5 == 0,
            phaseOffset = i * 0.9f,
        )
    }
}

@Immutable
private data class BannerSnowSpec(
    val xFrac: Float,
    val yFrac: Float,
    val speed: Float,
    val rDp: Float,
    val alpha: Float,
    val phase: Float,
)

private val BannerFlakes: List<BannerSnowSpec> by lazy {
    List(18) { i ->
        BannerSnowSpec(
            xFrac = fract(sin((i + 3) * 12.9898f) * 43758.5f),
            yFrac = fract(sin((i + 11) * 78.233f) * 19283.4f),
            speed = 0.7f + (i % 4) * 0.32f,
            rDp = 1.0f + (i % 3) * 0.8f,
            alpha = 0.52f + (i % 3) * 0.14f,
            phase = i.toFloat(),
        )
    }
}

private val TreeOrnamentOffsets =
    listOf(
        Offset(-0.18f, 0.28f),
        Offset(0.14f, 0.30f),
        Offset(-0.02f, 0.25f),
        Offset(-0.22f, 0.46f),
        Offset(0.06f, 0.44f),
        Offset(0.20f, 0.48f),
        Offset(-0.12f, 0.61f),
        Offset(0.10f, 0.63f),
        Offset(-0.04f, 0.75f),
        Offset(0.06f, 0.79f),
    )

private val GarlandRows = floatArrayOf(0.32f, 0.50f, 0.68f)

private fun fract(v: Float): Float = v - kotlin.math.floor(v)

/**
 * Full-screen non-blocking snowfall + star snowflakes + golden sparkles + falling candy canes.
 * Zero per-frame allocations (reusable Paths + cached dash effect) and zero recomposition.
 */
@Composable
fun ChristmasSnowAndCandyOverlay(modifier: Modifier = Modifier) {
    if (!ChristmasTheme.ENABLED) return
    val particles = GlobalParticles
    val phaseState = rememberHolidayLoopPhase(
        label = "christmas_snow_global",
        durationMillis = 36_000,
        targetValue = 1f,
    )
    val scratchStarPath = remember { Path() }
    val scratchCanePath = remember { Path() }
    val dashDensity = androidx.compose.ui.platform.LocalDensity.current.density
    val candyDashEffect =
        remember(dashDensity) {
            PathEffect.dashPathEffect(floatArrayOf(3.8f * dashDensity, 3.8f * dashDensity), 0f)
        }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { },
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val masterPhase = phaseState.value
        val tau = (2.0 * PI).toFloat()
        val dpPx = density
        val topPad = 28f * dpPx
        val totalSpanH = h + 56f * dpPx

        for (i in particles.indices) {
            val p = particles[i]
            val progress = fract(p.yOffset + masterPhase * (p.speed * 10f))
            val sway = sin((masterPhase * tau * p.swayFreq * 2f) + p.xSeed * tau) * p.swayAmpDp * dpPx
            val x = p.xSeed * w + sway
            val y = -topPad + progress * totalSpanH
            val r = p.radiusDp * dpPx

            when (p.kind) {
                0 -> {
                    drawCircle(
                        color = ChristmasTheme.SnowLight,
                        radius = r,
                        center = Offset(x, y),
                        alpha = p.alpha,
                    )
                }

                1 -> {
                    val angle = p.initialAngle + masterPhase * 360f * p.spinSpeed * 2f
                    drawSnowflakeZeroAlloc(
                        center = Offset(x, y),
                        radius = r,
                        color = ChristmasTheme.SnowLight,
                        alpha = p.alpha,
                        rotationDeg = angle,
                    )
                }

                2 -> {
                    val twinkle = 0.45f + 0.55f * abs(sin(masterPhase * tau * 8f + p.xSeed * 19f))
                    drawFourPointStarReusable(
                        path = scratchStarPath,
                        center = Offset(x, y),
                        radius = r * (0.85f + 0.35f * twinkle),
                        color = ChristmasTheme.Gold,
                        alpha = p.alpha * twinkle,
                    )
                }

                3 -> {
                    val angle = p.initialAngle + masterPhase * 360f * p.spinSpeed * 3f
                    drawMiniCandyCaneReusable(
                        path = scratchCanePath,
                        dashEffect = candyDashEffect,
                        center = Offset(x, y),
                        sizePx = r,
                        rotationDeg = angle,
                        alpha = p.alpha,
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawSnowflakeZeroAlloc(
    center: Offset,
    radius: Float,
    color: Color,
    alpha: Float,
    rotationDeg: Float,
) {
    val stroke = (radius * 0.22f).coerceAtLeast(1f)
    val branchStroke = stroke * 0.75f
    val branchPos = 0.58f
    val branchLen = radius * 0.34f
    rotate(degrees = rotationDeg, pivot = center) {
        for (a in 0 until 3) {
            val rad = (a * 60.0 * PI / 180.0).toFloat()
            val c = cos(rad)
            val s = sin(rad)
            val dx = c * radius
            val dy = s * radius
            drawLine(
                color = color,
                start = Offset(center.x - dx, center.y - dy),
                end = Offset(center.x + dx, center.y + dy),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
                alpha = alpha,
            )
            for (d in -1..1 step 2) {
                val df = d.toFloat()
                val bx = center.x + dx * branchPos * df
                val by = center.y + dy * branchPos * df
                for (sg in -1..1 step 2) {
                    val brRad = rad + sg.toFloat() * 0.78f
                    drawLine(
                        color = color,
                        start = Offset(bx, by),
                        end = Offset(bx - cos(brRad) * branchLen * df, by - sin(brRad) * branchLen * df),
                        strokeWidth = branchStroke,
                        cap = StrokeCap.Round,
                        alpha = alpha,
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawFourPointStarReusable(
    path: Path,
    center: Offset,
    radius: Float,
    color: Color,
    alpha: Float = 1f,
) {
    val inner = radius * 0.28f
    path.reset()
    path.moveTo(center.x, center.y - radius)
    path.lineTo(center.x + inner, center.y - inner)
    path.lineTo(center.x + radius, center.y)
    path.lineTo(center.x + inner, center.y + inner)
    path.lineTo(center.x, center.y + radius)
    path.lineTo(center.x - inner, center.y + inner)
    path.lineTo(center.x - radius, center.y)
    path.lineTo(center.x - inner, center.y - inner)
    path.close()
    drawPath(path, color = color, alpha = alpha)
}

private fun DrawScope.drawMiniCandyCaneReusable(
    path: Path,
    dashEffect: PathEffect,
    center: Offset,
    sizePx: Float,
    rotationDeg: Float,
    alpha: Float,
) {
    rotate(degrees = rotationDeg, pivot = center) {
        val stemW = (sizePx * 0.34f).coerceAtLeast(2f)
        path.reset()
        path.moveTo(center.x - sizePx * 0.14f, center.y + sizePx * 0.78f)
        path.lineTo(center.x - sizePx * 0.14f, center.y - sizePx * 0.36f)
        path.cubicTo(
            center.x - sizePx * 0.14f,
            center.y - sizePx * 0.86f,
            center.x + sizePx * 0.56f,
            center.y - sizePx * 0.86f,
            center.x + sizePx * 0.56f,
            center.y - sizePx * 0.30f,
        )
        drawPath(
            path = path,
            color = ChristmasTheme.CandyWhite,
            style = Stroke(width = stemW, cap = StrokeCap.Round, join = StrokeJoin.Round),
            alpha = alpha,
        )
        drawPath(
            path = path,
            color = ChristmasTheme.CandyRed,
            style =
                Stroke(
                    width = stemW,
                    cap = StrokeCap.Butt,
                    join = StrokeJoin.Round,
                    pathEffect = dashEffect,
                ),
            alpha = alpha,
        )
    }
}

/**
 * Draped festive fairy string lights garland with twinkling colored bulbs & GPU-cached halos.
 */
@Composable
fun ChristmasStringLights(
    modifier: Modifier = Modifier,
    bulbCount: Int = 11,
    sagDp: Dp = 10.dp,
) {
    if (!ChristmasTheme.ENABLED) return
    val twinkleState = rememberHolidayLoopPhase(
        label = "christmas_garland",
        durationMillis = 3800,
        targetValue = (2.0 * PI).toFloat(),
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { }
            .drawWithCache {
                val w = size.width
                val sag = sagDp.toPx()
                val topY = 2.dp.toPx()
                val count = bulbCount.coerceAtLeast(4)
                val wireStroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                val wireColor = Color(0xFF212633).copy(alpha = 0.88f)
                val socketColor = Color(0xFF2D3342)
                val glowRadius = 13.dp.toPx()
                val socketW = 3.2.dp.toPx()
                val socketH = 3.6.dp.toPx()
                val bulbW = 5.2.dp.toPx()
                val bulbH = 6.8.dp.toPx()
                val bulbOffsetY = 5.2.dp.toPx()
                val filRadius = 1.25.dp.toPx()
                val filDx = 0.6.dp.toPx()
                val filDy = 0.6.dp.toPx()

                val wirePath = Path().apply {
                    if (w > 0f) {
                        moveTo(0f, topY)
                        quadraticTo(w * 0.25f, topY + sag * 1.35f, w * 0.5f, topY + sag * 0.35f)
                        quadraticTo(w * 0.75f, topY + sag * 1.45f, w, topY + sag * 0.15f)
                    }
                }

                val xs = FloatArray(count)
                val ys = FloatArray(count)
                val bulbYs = FloatArray(count)
                val halos = Array(count) { i ->
                    val t = (i + 0.5f) / count
                    val bx = t * w
                    val by =
                        if (t <= 0.5f) {
                            val u = t / 0.5f
                            (1 - u) * (1 - u) * topY + 2 * (1 - u) * u * (topY + sag * 1.35f) + u * u * (topY + sag * 0.35f)
                        } else {
                            val u = (t - 0.5f) / 0.5f
                            (1 - u) * (1 - u) * (topY + sag * 0.35f) + 2 * (1 - u) * u * (topY + sag * 1.45f) + u * u * (topY + sag * 0.15f)
                        }
                    xs[i] = bx
                    ys[i] = by
                    bulbYs[i] = by + bulbOffsetY
                    val baseColor = ChristmasTheme.BulbColors[i % ChristmasTheme.BulbColors.size]
                    Brush.radialGradient(
                        0f to baseColor.copy(alpha = 0.58f),
                        0.45f to baseColor.copy(alpha = 0.18f),
                        1f to Color.Transparent,
                        center = Offset(bx, bulbYs[i]),
                        radius = glowRadius,
                    )
                }

                onDrawBehind {
                    if (w <= 0f) return@onDrawBehind
                    val twinklePhase = twinkleState.value
                    drawPath(wirePath, color = wireColor, style = wireStroke)
                    for (i in 0 until count) {
                        val bx = xs[i]
                        val by = ys[i]
                        val bulbY = bulbYs[i]
                        val baseColor = ChristmasTheme.BulbColors[i % ChristmasTheme.BulbColors.size]
                        val pulse = 0.52f + 0.48f * sin(twinklePhase + i * 1.15f)

                        // Cached halo brush — alpha applied on GPU, zero allocation!
                        drawCircle(
                            brush = halos[i],
                            radius = glowRadius,
                            center = Offset(bx, bulbY),
                            alpha = pulse,
                        )
                        drawRect(
                            color = socketColor,
                            topLeft = Offset(bx - socketW * 0.5f, by - 0.8.dp.toPx()),
                            size = Size(socketW, socketH),
                        )
                        drawOval(
                            color = baseColor,
                            topLeft = Offset(bx - bulbW * 0.5f, by + 2.2.dp.toPx()),
                            size = Size(bulbW, bulbH),
                            alpha = 0.72f + 0.28f * pulse,
                        )
                        drawCircle(
                            color = Color.White,
                            radius = filRadius,
                            center = Offset(bx - filDx, bulbY - filDy),
                            alpha = 0.65f * pulse,
                        )
                    }
                }
            },
    )
}

/**
 * Single-GPU-draw-call candy-cane striped border using a repeating diagonal LinearGradient stroke.
 * Eliminates PathOperation.Difference and per-stripe Path loops for silky-smooth scrolling.
 */
fun Modifier.candyCaneBorder(
    cornerRadius: Dp = 16.dp,
    strokeWidth: Dp = 2.dp,
    alpha: Float = 0.92f,
): Modifier {
    if (!ChristmasTheme.ENABLED) return this
    return drawWithCache {
        val sw = strokeWidth.toPx()
        val half = sw * 0.5f
        val r = cornerRadius.toPx().coerceAtMost(minOf(size.width, size.height) * 0.5f)
        val innerW = (size.width - sw).coerceAtLeast(0f)
        val innerH = (size.height - sw).coerceAtLeast(0f)
        val period = 10.dp.toPx()
        val red = ChristmasTheme.CandyRed.copy(alpha = alpha)
        val white = ChristmasTheme.CandyWhite.copy(alpha = alpha)
        val stripeBrush =
            Brush.linearGradient(
                0.00f to red,
                0.48f to red,
                0.50f to white,
                0.98f to white,
                1.00f to red,
                start = Offset.Zero,
                end = Offset(period, period),
                tileMode = TileMode.Repeated,
            )
        val stroke = Stroke(width = sw)
        val topLeft = Offset(half, half)
        val rectSize = Size(innerW, innerH)
        val cr = CornerRadius((r - half).coerceAtLeast(0f), (r - half).coerceAtLeast(0f))

        onDrawWithContent {
            drawContent()
            if (innerW > 0f && innerH > 0f) {
                drawRoundRect(
                    brush = stripeBrush,
                    topLeft = topLeft,
                    size = rectSize,
                    cornerRadius = cr,
                    style = stroke,
                )
            }
        }
    }
}

/**
 * Draws a fluffy layered snowdrift resting across the top rim of a rounded pill/card/navbar.
 * Cached via drawWithCache so scrolling incurs zero Path or Brush allocations.
 */
fun Modifier.snowCap(
    cornerRadius: Dp = 24.dp,
    snowHeight: Dp = 10.dp,
    seed: Int = 1,
): Modifier {
    if (!ChristmasTheme.ENABLED) return this
    return drawWithCache {
        val w = size.width
        val h = size.height
        val valid = w > 0f && h > 0f
        val drift = Path()
        val shadowOffsetY = 1.8.dp.toPx()
        val shadowColor = Color(0xFF0A1426).copy(alpha = 0.32f)
        val sh = snowHeight.toPx()
        val topY = -sh * 0.36f

        if (valid) {
            val inset = (cornerRadius.toPx() * 0.36f).coerceIn(6.dp.toPx(), 26.dp.toPx())
            val startX = inset
            val endX = (w - inset).coerceAtLeast(startX + 12f)
            val span = endX - startX
            val segments = 6
            val segW = span / segments

            drift.moveTo(startX, sh * 0.30f)
            drift.quadraticTo(startX + segW * 0.15f, topY * 0.4f, startX + segW * 0.4f, topY * 0.7f)
            for (i in 0 until segments) {
                val x0 = startX + i * segW
                val xMid = x0 + segW * 0.5f
                val x1 = x0 + segW
                val bump = 0.75f + 0.35f * abs(sin((i + seed * 1.7f) * 2.1f))
                val droop = sh * (0.28f + 0.25f * abs(cos((i + seed * 2.3f) * 1.9f)))
                if (i < segments - 1) {
                    drift.quadraticTo(xMid, topY - sh * 0.42f * bump, x1, topY * 0.3f + droop * 0.15f)
                } else {
                    drift.quadraticTo(xMid, topY - sh * 0.38f * bump, endX, sh * 0.28f)
                }
            }
            for (i in segments - 1 downTo 0) {
                val x0 = startX + i * segW
                val xMid = x0 + segW * 0.5f
                val drip = sh * (0.34f + 0.42f * abs(sin((i + seed * 3.1f) * 2.7f)))
                drift.quadraticTo(xMid, drip, x0, sh * 0.26f)
            }
            drift.close()
        }

        val snowBrush =
            Brush.verticalGradient(
                0f to ChristmasTheme.SnowLight,
                0.65f to ChristmasTheme.SnowMid,
                1f to ChristmasTheme.SnowShadow,
                startY = topY - sh * 0.5f,
                endY = sh * 0.9f,
            )

        onDrawWithContent {
            drawContent()
            if (valid) {
                withTransform({ translate(0f, shadowOffsetY) }) {
                    drawPath(drift, color = shadowColor)
                }
                drawPath(drift, brush = snowBrush)
            }
        }
    }
}

/**
 * Animated festive Winterland Hero Banner for HomeScreen & ProfileScreen.
 * Split into a GPU-cached static scenery layer + ultra-lightweight zero-allocation dynamic layer.
 */
@Composable
fun ChristmasWinterlandBanner(
    modifier: Modifier = Modifier,
    showHeadlineText: Boolean = true,
) {
    val sleighState = rememberHolidayLoopPhase(
        label = "winterland_sleigh",
        durationMillis = 15_000,
        targetValue = 1f,
        fallback = 0.34f,
    )
    val twinkleState = rememberHolidayLoopPhase(
        label = "winterland_twinkle",
        durationMillis = 3_600,
        targetValue = (2.0 * PI).toFloat(),
        fallback = 0.8f,
    )
    val scratchPath = remember { Path() }
    val scratchPath2 = remember { Path() }
    val scratchStar = remember { Path() }

    Box(modifier = modifier.fillMaxSize()) {
        // LAYER 1: Static Winterland scenery cached once per layout size (zero per-frame cost!)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { }
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val skyBrush =
                        Brush.verticalGradient(
                            0f to ChristmasTheme.SkyTop,
                            0.55f to ChristmasTheme.SkyMid,
                            1f to ChristmasTheme.SkyBottom,
                        )
                    val moonCenter = Offset(w * 0.705f, h * 0.22f)
                    val moonR = (minOf(w, h) * 0.072f).coerceIn(11.dp.toPx(), 18.dp.toPx())
                    val moonHalo =
                        Brush.radialGradient(
                            0f to ChristmasTheme.MoonCream.copy(alpha = 0.42f),
                            0.45f to ChristmasTheme.IceBlue.copy(alpha = 0.14f),
                            1f to Color.Transparent,
                            center = moonCenter,
                            radius = moonR * 3.1f,
                        )
                    val farHill =
                        Path().apply {
                            moveTo(0f, h * 0.72f)
                            cubicTo(w * 0.26f, h * 0.57f, w * 0.52f, h * 0.74f, w * 0.78f, h * 0.62f)
                            cubicTo(w * 0.89f, h * 0.57f, w * 0.96f, h * 0.63f, w, h * 0.64f)
                            lineTo(w, h)
                            lineTo(0f, h)
                            close()
                        }
                    val farHillBrush = Brush.verticalGradient(
                        listOf(Color(0xFF28426D), Color(0xFF182A49)),
                        startY = h * 0.58f,
                        endY = h,
                    )
                    val nearHill =
                        Path().apply {
                            moveTo(0f, h * 0.76f)
                            cubicTo(w * 0.24f, h * 0.70f, w * 0.50f, h * 0.83f, w * 0.76f, h * 0.73f)
                            cubicTo(w * 0.88f, h * 0.69f, w * 0.95f, h * 0.73f, w, h * 0.75f)
                            lineTo(w, h)
                            lineTo(0f, h)
                            close()
                        }
                    val nearHillBrush =
                        Brush.verticalGradient(
                            0f to Color.White,
                            0.42f to ChristmasTheme.SnowLight,
                            1f to Color(0xFFB3C7E6),
                            startY = h * 0.70f,
                            endY = h,
                        )
                    val scrimBrush =
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.12f),
                            0.28f to Color.Transparent,
                            0.78f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.22f),
                        )

                    onDrawBehind {
                        if (w <= 0f || h <= 0f) return@onDrawBehind
                        drawRect(brush = skyBrush)
                        drawCircle(moonHalo, radius = moonR * 3.1f, center = moonCenter)
                        drawCircle(ChristmasTheme.MoonCream, moonR, moonCenter)
                        drawCircle(Color(0xFFE7DCB9).copy(alpha = 0.45f), moonR * 0.24f, moonCenter + Offset(-moonR * 0.25f, -moonR * 0.16f))
                        drawCircle(Color(0xFFE7DCB9).copy(alpha = 0.35f), moonR * 0.15f, moonCenter + Offset(moonR * 0.22f, moonR * 0.24f))

                        drawPath(farHill, farHillBrush)
                        drawMiniPine(Offset(w * 0.07f, h * 0.72f), h * 0.20f, Color(0xFF132E3B), snowTip = true)
                        drawMiniPine(Offset(w * 0.14f, h * 0.74f), h * 0.14f, Color(0xFF153644), snowTip = true)
                        drawMiniPine(Offset(w * 0.56f, h * 0.72f), h * 0.16f, Color(0xFF132E3B), snowTip = true)
                        drawMiniPine(Offset(w * 0.64f, h * 0.70f), h * 0.22f, Color(0xFF173D47), snowTip = true)
                        drawMiniPine(Offset(w * 0.94f, h * 0.73f), h * 0.19f, Color(0xFF132E3B), snowTip = true)

                        drawPath(nearHill, nearHillBrush)
                        drawCozyCabinBody(Offset(w * 0.44f, h * 0.72f), h * 0.11f)
                        drawDecoratedTreeStatic(Offset(w * 0.83f, h * 0.86f), h * 0.56f)
                        drawRect(brush = scrimBrush)
                    }
                },
        )

        // LAYER 2: Lightweight animated overlay (sleigh, aurora, twinkling stars/lights, snowmen, snow)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { },
        ) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas
            val sleighProgress = sleighState.value
            val twinkle = twinkleState.value
            val tau = (2.0 * PI).toFloat()

            // Subtle breathing aurora ribbon
            val auroraShift = sin(twinkle) * w * 0.04f
            scratchPath.reset()
            scratchPath.moveTo(0f, h * 0.34f)
            scratchPath.cubicTo(w * 0.28f + auroraShift, h * 0.14f, w * 0.56f - auroraShift, h * 0.36f, w, h * 0.18f)
            scratchPath.lineTo(w, h * 0.34f)
            scratchPath.cubicTo(w * 0.58f - auroraShift, h * 0.48f, w * 0.30f + auroraShift, h * 0.26f, 0f, h * 0.46f)
            scratchPath.close()
            drawPath(scratchPath, color = ChristmasTheme.AuroraMint, alpha = 0.085f)
            drawPath(scratchPath, color = ChristmasTheme.AuroraBlue, alpha = 0.075f)

            // Twinkling stars (precomputed specs, zero alloc)
            for (i in BannerStars.indices) {
                val st = BannerStars[i]
                val pulse = 0.35f + 0.65f * abs(sin(twinkle + st.phaseOffset))
                val sr = st.rDp.dp.toPx()
                val sx = st.xFrac * w
                val sy = st.yFrac * h
                if (st.isFourPoint) {
                    drawFourPointStarReusable(scratchStar, Offset(sx, sy), sr * 1.9f, Color.White, 0.78f * pulse)
                } else {
                    drawCircle(Color.White, sr, Offset(sx, sy), alpha = 0.75f * pulse)
                }
            }

            // Flying Santa sleigh + 2 reindeer + golden stardust trail
            val sleighX = -w * 0.22f + sleighProgress * (w * 1.48f)
            val sleighY = h * 0.22f + sin(sleighProgress * tau * 2.5f) * h * 0.032f
            drawSantaSleighAndReindeer(
                origin = Offset(sleighX, sleighY),
                scale = (h / 230.dp.toPx()).coerceIn(0.75f, 1.35f),
                stridePhase = twinkle * 2.2f,
                runnerPath = scratchPath,
                bodyPath = scratchPath2,
            )

            // Warm flickering cabin window glow
            val cabBase = Offset(w * 0.44f, h * 0.72f)
            val cabSize = h * 0.11f
            val cw = cabSize * 1.45f
            val ch = cabSize * 0.82f
            val flicker = 0.82f + 0.18f * sin(twinkle * 2.4f)
            val winCenter = Offset(cabBase.x + cw * 0.12f, cabBase.y - ch * 0.45f)
            drawCircle(ChristmasTheme.Gold, cabSize * 0.44f, winCenter, alpha = 0.18f * flicker)
            drawCircle(ChristmasTheme.Gold, cabSize * 0.24f, winCenter, alpha = 0.32f * flicker)
            drawRect(ChristmasTheme.Gold, Offset(cabBase.x + cw * 0.01f, cabBase.y - ch * 0.60f), Size(cw * 0.22f, ch * 0.28f), alpha = 0.92f * flicker)

            // Two waving snowmen
            drawSnowmanAnimated(
                base = Offset(w * 0.545f, h * 0.84f),
                heightPx = h * 0.25f,
                scarfColor = ChristmasTheme.CandyRed,
                beanie = true,
                wavePhase = twinkle,
                scratchPath = scratchPath,
            )
            drawSnowmanAnimated(
                base = Offset(w * 0.655f, h * 0.83f),
                heightPx = h * 0.29f,
                scarfColor = ChristmasTheme.PineLight,
                beanie = false,
                wavePhase = twinkle + 1.8f,
                scratchPath = scratchPath,
            )

            // Animated tree ornaments & pulsing star topper
            drawDecoratedTreeLights(
                base = Offset(w * 0.83f, h * 0.86f),
                heightPx = h * 0.56f,
                twinkle = twinkle,
                starPath = scratchStar,
            )

            // Banner snowfall flurry (precomputed specs)
            for (i in BannerFlakes.indices) {
                val fl = BannerFlakes[i]
                val fy = fract(fl.yFrac + sleighProgress * fl.speed * 5f) * (h + 16f) - 8f
                val fx = fract(fl.xFrac + sin(sleighProgress * 12f + fl.phase) * 0.025f) * w
                drawCircle(Color.White, fl.rDp.dp.toPx(), Offset(fx, fy), alpha = fl.alpha)
            }
        }

        if (showHeadlineText) {
            Column(
                modifier =
                    Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 18.dp, top = 4.dp, bottom = 14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "❄",
                        color = ChristmasTheme.IceBlue,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "WINTERLAND",
                        color = ChristmasTheme.IceBlue.copy(alpha = 0.92f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.SansSerif,
                        letterSpacing = 2.0.sp,
                    )
                }
                Spacer(Modifier.height(1.dp))
                Text(
                    text = "Selamat Natal",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.SansSerif,
                    letterSpacing = (-0.5).sp,
                )
                Text(
                    text = "Lagu hangat di musim dingin",
                    color = Color.White.copy(alpha = 0.82f),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = FontFamily.SansSerif,
                )
            }
        }
    }
}

private fun DrawScope.drawSantaSleighAndReindeer(
    origin: Offset,
    scale: Float,
    stridePhase: Float,
    runnerPath: Path,
    bodyPath: Path,
) {
    val s = 1.dp.toPx() * scale
    for (i in 1..10) {
        val tx = origin.x - (16f + i * 9.5f) * s
        val ty = origin.y + sin(stridePhase + i * 0.7f) * (2.6f + i * 0.25f) * s
        val fade = (1f - i / 11f).coerceAtLeast(0f)
        drawCircle(
            color = ChristmasTheme.Gold,
            radius = (1.1f + (1f - fade) * 0.55f) * s,
            center = Offset(tx, ty),
            alpha = 0.65f * fade,
        )
    }

    val sleighFront = Offset(origin.x + 8f * s, origin.y + 1f * s)
    val r1Pos = Offset(origin.x + 28f * s, origin.y - 1f * s + sin(stridePhase) * 1.4f * s)
    val r2Pos = Offset(origin.x + 48f * s, origin.y - 3f * s + sin(stridePhase + 1.2f) * 1.6f * s)
    drawLine(ChristmasTheme.GoldWarm, sleighFront, r1Pos, strokeWidth = 0.9f * s, alpha = 0.7f)
    drawLine(ChristmasTheme.GoldWarm, r1Pos, r2Pos, strokeWidth = 0.9f * s, alpha = 0.7f)

    runnerPath.reset()
    runnerPath.moveTo(origin.x - 17f * s, origin.y + 7f * s)
    runnerPath.lineTo(origin.x + 7f * s, origin.y + 7f * s)
    runnerPath.quadraticTo(origin.x + 12f * s, origin.y + 7f * s, origin.x + 11f * s, origin.y + 2.5f * s)
    drawPath(runnerPath, ChristmasTheme.Gold, style = Stroke(width = 1.6f * s, cap = StrokeCap.Round))

    bodyPath.reset()
    bodyPath.moveTo(origin.x - 15f * s, origin.y - 1f * s)
    bodyPath.lineTo(origin.x - 13f * s, origin.y + 5f * s)
    bodyPath.lineTo(origin.x + 7f * s, origin.y + 5f * s)
    bodyPath.quadraticTo(origin.x + 10f * s, origin.y + 1f * s, origin.x + 6f * s, origin.y - 2f * s)
    bodyPath.lineTo(origin.x - 2f * s, origin.y - 2f * s)
    bodyPath.lineTo(origin.x - 8f * s, origin.y + 1f * s)
    bodyPath.close()
    drawPath(bodyPath, ChristmasTheme.CandyRed)

    drawCircle(Color(0xFFD93025), 3.4f * s, Offset(origin.x - 8f * s, origin.y - 3.6f * s))
    drawCircle(Color(0xFFFFE0BD), 2.3f * s, Offset(origin.x - 7.8f * s, origin.y - 7.2f * s))
    drawCircle(Color.White, 1.3f * s, Offset(origin.x - 12.2f * s, origin.y - 8.8f * s))
    drawCircle(Color(0xFF9E5A28), 3.6f * s, Offset(origin.x - 13f * s, origin.y - 3.2f * s))

    drawMiniReindeer(r1Pos, s, stridePhase, isRudolph = false)
    drawMiniReindeer(r2Pos, s, stridePhase + 1.2f, isRudolph = true)
}

private fun DrawScope.drawMiniReindeer(
    pos: Offset,
    s: Float,
    phase: Float,
    isRudolph: Boolean,
) {
    val brown = Color(0xFF8E5B32)
    val darkBrown = Color(0xFF5A371C)
    val swing = sin(phase) * 3.0f * s
    drawLine(darkBrown, pos + Offset(-3f * s, 1f * s), pos + Offset(-5f * s - swing, 6f * s), 1.3f * s, StrokeCap.Round)
    drawLine(darkBrown, pos + Offset(3f * s, 1f * s), pos + Offset(6f * s + swing, 5.5f * s), 1.3f * s, StrokeCap.Round)
    drawOval(brown, topLeft = Offset(pos.x - 5.5f * s, pos.y - 2.5f * s), size = Size(11f * s, 5.2f * s))
    drawLine(brown, pos + Offset(4f * s, -1f * s), pos + Offset(7.2f * s, -4.8f * s), 2.6f * s, StrokeCap.Round)
    drawCircle(brown, 2.3f * s, pos + Offset(8.2f * s, -5.0f * s))
    drawLine(darkBrown, pos + Offset(7.5f * s, -6.5f * s), pos + Offset(5.2f * s, -10.8f * s), 1.0f * s, StrokeCap.Round)
    drawLine(darkBrown, pos + Offset(6.5f * s, -8.5f * s), pos + Offset(8.8f * s, -10.4f * s), 0.9f * s, StrokeCap.Round)
    if (isRudolph) {
        val nose = pos + Offset(10.6f * s, -4.8f * s)
        drawCircle(Color(0xFFFF3B30), 4.2f * s, nose, alpha = 0.22f)
        drawCircle(Color(0xFFFF3B30), 2.5f * s, nose, alpha = 0.42f)
        drawCircle(Color(0xFFFF453A), 1.3f * s, nose)
    }
}

private fun DrawScope.drawMiniPine(
    base: Offset,
    heightPx: Float,
    color: Color,
    snowTip: Boolean,
) {
    val w = heightPx * 0.56f
    for (tier in 0..2) {
        val ty = base.y - heightPx * (0.28f + tier * 0.25f)
        val tw = w * (1f - tier * 0.22f)
        val th = heightPx * 0.42f
        val p =
            Path().apply {
                moveTo(base.x, ty - th * 0.65f)
                lineTo(base.x - tw * 0.5f, ty + th * 0.35f)
                lineTo(base.x + tw * 0.5f, ty + th * 0.35f)
                close()
            }
        drawPath(p, color)
        if (snowTip) {
            val s =
                Path().apply {
                    moveTo(base.x, ty - th * 0.65f)
                    lineTo(base.x - tw * 0.19f, ty - th * 0.26f)
                    lineTo(base.x + tw * 0.19f, ty - th * 0.26f)
                    close()
                }
            drawPath(s, ChristmasTheme.SnowMid.copy(alpha = 0.65f))
        }
    }
}

private fun DrawScope.drawCozyCabinBody(
    base: Offset,
    sizePx: Float,
) {
    val w = sizePx * 1.45f
    val h = sizePx * 0.82f
    drawRect(Color(0xFF4A2E1B), Offset(base.x - w * 0.5f, base.y - h), Size(w, h))
    val roof =
        Path().apply {
            moveTo(base.x, base.y - h - sizePx * 0.52f)
            lineTo(base.x - w * 0.62f, base.y - h + sizePx * 0.06f)
            lineTo(base.x + w * 0.62f, base.y - h + sizePx * 0.06f)
            close()
        }
    drawPath(roof, ChristmasTheme.SnowMid)
}

private fun DrawScope.drawSnowmanAnimated(
    base: Offset,
    heightPx: Float,
    scarfColor: Color,
    beanie: Boolean,
    wavePhase: Float,
    scratchPath: Path,
) {
    val rBot = heightPx * 0.27f
    val rMid = heightPx * 0.20f
    val rHead = heightPx * 0.145f
    val sway = sin(wavePhase) * heightPx * 0.018f

    drawOval(
        Color(0xFF6B85AE).copy(alpha = 0.35f),
        topLeft = Offset(base.x - rBot * 1.15f, base.y - rBot * 0.22f),
        size = Size(rBot * 2.3f, rBot * 0.45f),
    )
    val cBot = Offset(base.x, base.y - rBot * 0.88f)
    val cMid = Offset(base.x + sway * 0.4f, cBot.y - rBot * 0.78f - rMid * 0.65f)
    val cHead = Offset(base.x + sway, cMid.y - rMid * 0.78f - rHead * 0.75f)

    // Layered soft shading (zero per-frame RadialGradient allocations!)
    val armAngle = sin(wavePhase * 1.4f) * heightPx * 0.07f
    val twigColor = Color(0xFF5D3A21)
    drawLine(twigColor, cMid + Offset(-rMid * 0.8f, -rMid * 0.15f), cMid + Offset(-rMid * 1.85f, -rMid * 0.65f - armAngle), 1.6.dp.toPx(), StrokeCap.Round)
    drawLine(twigColor, cMid + Offset(rMid * 0.8f, -rMid * 0.15f), cMid + Offset(rMid * 1.85f, -rMid * 0.65f + armAngle), 1.6.dp.toPx(), StrokeCap.Round)

    drawSnowball(cBot, rBot)
    drawSnowball(cMid, rMid)
    drawSnowball(cHead, rHead)

    val btnR = (heightPx * 0.025f).coerceAtLeast(1.2.dp.toPx())
    drawCircle(Color(0xFF1A202C), btnR, cMid + Offset(0f, -rMid * 0.22f))
    drawCircle(Color(0xFF1A202C), btnR, cMid + Offset(0f, rMid * 0.26f))

    val scarfY = cHead.y + rHead * 0.78f
    drawRoundRect(
        color = scarfColor,
        topLeft = Offset(cHead.x - rHead * 1.05f, scarfY - heightPx * 0.04f),
        size = Size(rHead * 2.1f, heightPx * 0.085f),
        cornerRadius = CornerRadius(4f, 4f),
    )
    scratchPath.reset()
    scratchPath.moveTo(cHead.x + rHead * 0.45f, scarfY)
    scratchPath.lineTo(cHead.x + rHead * 0.95f + sway * 1.4f, scarfY + heightPx * 0.18f)
    scratchPath.lineTo(cHead.x + rHead * 0.40f + sway * 1.1f, scarfY + heightPx * 0.17f)
    scratchPath.close()
    drawPath(scratchPath, scarfColor)

    val eyeR = (heightPx * 0.021f).coerceAtLeast(1.0.dp.toPx())
    drawCircle(Color(0xFF141820), eyeR, cHead + Offset(-rHead * 0.36f, -rHead * 0.18f))
    drawCircle(Color(0xFF141820), eyeR, cHead + Offset(rHead * 0.36f, -rHead * 0.18f))

    scratchPath.reset()
    scratchPath.moveTo(cHead.x, cHead.y + rHead * 0.02f)
    scratchPath.lineTo(cHead.x + rHead * 0.78f, cHead.y + rHead * 0.16f)
    scratchPath.lineTo(cHead.x, cHead.y + rHead * 0.28f)
    scratchPath.close()
    drawPath(scratchPath, Color(0xFFFF7A1A))

    if (beanie) {
        drawArc(
            color = ChristmasTheme.CandyRed,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(cHead.x - rHead * 1.02f, cHead.y - rHead * 1.42f),
            size = Size(rHead * 2.04f, rHead * 1.55f),
        )
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(cHead.x - rHead * 1.06f, cHead.y - rHead * 0.78f),
            size = Size(rHead * 2.12f, rHead * 0.30f),
            cornerRadius = CornerRadius(4f, 4f),
        )
        drawCircle(Color.White, rHead * 0.28f, cHead + Offset(0f, -rHead * 1.52f))
    } else {
        drawRoundRect(
            color = Color(0xFF1B202C),
            topLeft = Offset(cHead.x - rHead * 1.18f, cHead.y - rHead * 0.86f),
            size = Size(rHead * 2.36f, rHead * 0.26f),
            cornerRadius = CornerRadius(3f, 3f),
        )
        drawRoundRect(
            color = Color(0xFF1B202C),
            topLeft = Offset(cHead.x - rHead * 0.72f, cHead.y - rHead * 1.88f),
            size = Size(rHead * 1.44f, rHead * 1.12f),
            cornerRadius = CornerRadius(3f, 3f),
        )
        drawRect(
            color = ChristmasTheme.CandyRed,
            topLeft = Offset(cHead.x - rHead * 0.72f, cHead.y - rHead * 1.08f),
            size = Size(rHead * 1.44f, rHead * 0.22f),
        )
    }
}

private fun DrawScope.drawSnowball(center: Offset, radius: Float) {
    drawCircle(Color(0xFFB8CDE8), radius, center)
    drawCircle(ChristmasTheme.SnowMid, radius * 0.94f, center + Offset(-radius * 0.05f, -radius * 0.06f))
    drawCircle(Color.White, radius * 0.62f, center + Offset(-radius * 0.20f, -radius * 0.22f))
}

private fun DrawScope.drawDecoratedTreeStatic(
    base: Offset,
    heightPx: Float,
) {
    val maxW = heightPx * 0.74f
    drawOval(
        Color(0xFF5F7AA3).copy(alpha = 0.36f),
        topLeft = Offset(base.x - maxW * 0.52f, base.y - heightPx * 0.045f),
        size = Size(maxW * 1.04f, heightPx * 0.11f),
    )

    val trunkW = maxW * 0.17f
    val trunkH = heightPx * 0.14f
    drawRoundRect(
        color = Color(0xFF5D3A21),
        topLeft = Offset(base.x - trunkW * 0.5f, base.y - trunkH),
        size = Size(trunkW, trunkH),
        cornerRadius = CornerRadius(3f, 3f),
    )

    val tiers = 4
    for (t in 0 until tiers) {
        val ratio = t / (tiers - 1f)
        val tierBottom = base.y - trunkH * 0.8f - heightPx * (ratio * 0.56f)
        val tierTop = tierBottom - heightPx * (0.34f - ratio * 0.05f)
        val tierW = maxW * (1f - ratio * 0.54f)
        val tierPath =
            Path().apply {
                moveTo(base.x, tierTop)
                lineTo(base.x - tierW * 0.5f, tierBottom)
                quadraticTo(base.x, tierBottom + heightPx * 0.03f, base.x + tierW * 0.5f, tierBottom)
                close()
            }
        drawPath(
            tierPath,
            brush =
                Brush.horizontalGradient(
                    0f to ChristmasTheme.PineDark,
                    0.5f to ChristmasTheme.PineMid,
                    1f to ChristmasTheme.PineLight,
                    startX = base.x - tierW * 0.5f,
                    endX = base.x + tierW * 0.5f,
                ),
        )
        drawLine(
            color = ChristmasTheme.SnowLight.copy(alpha = 0.55f),
            start = Offset(base.x - tierW * 0.45f, tierBottom),
            end = Offset(base.x - tierW * 0.16f, tierBottom - heightPx * 0.015f),
            strokeWidth = 2.2.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawLine(
            color = ChristmasTheme.SnowLight.copy(alpha = 0.55f),
            start = Offset(base.x + tierW * 0.18f, tierBottom - heightPx * 0.01f),
            end = Offset(base.x + tierW * 0.45f, tierBottom),
            strokeWidth = 2.2.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }

    val garlandStroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
    for (idx in GarlandRows.indices) {
        val y = base.y - heightPx * GarlandRows[idx]
        val gw = maxW * (0.36f - idx * 0.08f)
        val swag =
            Path().apply {
                moveTo(base.x - gw, y - heightPx * 0.03f)
                quadraticTo(base.x, y + heightPx * 0.06f, base.x + gw, y - heightPx * 0.02f)
            }
        drawPath(swag, ChristmasTheme.Gold.copy(alpha = 0.72f), style = garlandStroke)
    }

    drawGiftBox(Offset(base.x - maxW * 0.28f, base.y + heightPx * 0.01f), heightPx * 0.13f, ChristmasTheme.CandyRed, ChristmasTheme.Gold)
    drawGiftBox(Offset(base.x + maxW * 0.24f, base.y + heightPx * 0.02f), heightPx * 0.115f, ChristmasTheme.IceBlue, Color.White)
    drawGiftBox(Offset(base.x + maxW * 0.05f, base.y + heightPx * 0.03f), heightPx * 0.095f, ChristmasTheme.Gold, ChristmasTheme.CandyRed)
}

private fun DrawScope.drawDecoratedTreeLights(
    base: Offset,
    heightPx: Float,
    twinkle: Float,
    starPath: Path,
) {
    val maxW = heightPx * 0.74f
    val or = (heightPx * 0.030f).coerceAtLeast(2.dp.toPx())
    for (i in TreeOrnamentOffsets.indices) {
        val off = TreeOrnamentOffsets[i]
        val c = Offset(base.x + off.x * maxW, base.y - off.y * heightPx)
        val col = ChristmasTheme.BulbColors[i % ChristmasTheme.BulbColors.size]
        val pulse = 0.58f + 0.42f * sin(twinkle * 1.4f + i * 1.05f)
        drawCircle(col, or * 2.2f, c, alpha = 0.18f * pulse)
        drawCircle(col, or * 1.45f, c, alpha = 0.28f * pulse)
        drawCircle(col, or, c)
        drawCircle(Color.White, or * 0.32f, c + Offset(-or * 0.3f, -or * 0.3f), alpha = 0.75f * pulse)
    }

    val starCenter = Offset(base.x, base.y - heightPx * 0.94f)
    val starPulse = 0.80f + 0.20f * sin(twinkle * 1.8f)
    val starR = (heightPx * 0.115f).coerceAtLeast(7.dp.toPx())
    drawCircle(ChristmasTheme.Gold, starR * 2.1f, starCenter, alpha = 0.16f * starPulse)
    drawCircle(ChristmasTheme.Gold, starR * 1.35f, starCenter, alpha = 0.28f * starPulse)
    drawFivePointStarReusable(starPath, starCenter, starR * starPulse, ChristmasTheme.Gold)
    drawFivePointStarReusable(starPath, starCenter, starR * 0.55f * starPulse, Color(0xFFFFF8D6))
}

private fun DrawScope.drawFivePointStarReusable(
    path: Path,
    center: Offset,
    outerR: Float,
    color: Color,
) {
    val innerR = outerR * 0.44f
    path.reset()
    for (i in 0 until 10) {
        val angle = (-90.0 + i * 36.0) * PI / 180.0
        val r = if (i % 2 == 0) outerR else innerR
        val x = center.x + (cos(angle) * r).toFloat()
        val y = center.y + (sin(angle) * r).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color)
}

private fun DrawScope.drawGiftBox(
    bottomCenter: Offset,
    sizePx: Float,
    boxColor: Color,
    ribbonColor: Color,
) {
    val w = sizePx * 1.15f
    val h = sizePx * 0.88f
    val left = bottomCenter.x - w * 0.5f
    val top = bottomCenter.y - h
    drawRoundRect(boxColor, Offset(left, top), Size(w, h), CornerRadius(2.dp.toPx(), 2.dp.toPx()))
    drawRect(ribbonColor, Offset(bottomCenter.x - w * 0.10f, top), Size(w * 0.20f, h))
    drawRect(ribbonColor, Offset(left, top + h * 0.34f), Size(w, h * 0.16f))
    drawOval(ribbonColor, Offset(bottomCenter.x - w * 0.28f, top - h * 0.20f), Size(w * 0.28f, h * 0.24f))
    drawOval(ribbonColor, Offset(bottomCenter.x, top - h * 0.20f), Size(w * 0.28f, h * 0.24f))
}
