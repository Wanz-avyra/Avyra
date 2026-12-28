/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.christmas.ChristmasTheme
import com.metrolist.shared.ui.navigation.LocalNavigationBusy
import com.metrolist.shared.ui.theme.Aureon

/**
 * Obsidian Liquid Glass without a live backdrop blur: a smoked dark-glass body tinted slightly
 * with white froth keeps OLED contrast razor-sharp while a dynamic artwork-matched iridescent
 * rim and crisp top catchlight give it physical glass depth. `shimmer` sweeps a subtle highlight
 * across focal controls and stays frozen during screen transitions.
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape,
    tintAlpha: Float = 0.45f,
    blur: Boolean = true,
    rim: Boolean = true,
    shimmer: Boolean = false,
): Modifier {
    val navigating = LocalNavigationBusy.current
    val accent = MaterialTheme.colorScheme.primary
    val darkBodyAlpha = (0.58f + tintAlpha * 0.24f).coerceIn(0.46f, 0.86f)
    val frothAlpha = (tintAlpha * 0.14f).coerceIn(0.03f, 0.12f)
    val rimModifier = if (rim) Modifier.glassRim(shape, accent) else Modifier
    return this
        .background(Aureon.GlassSurface.copy(alpha = darkBodyAlpha), shape)
        .background(Color.White.copy(alpha = frothAlpha), shape)
        .clip(shape)
        .then(rimModifier)
        .glassReflection(shimmer && !navigating)
}

/**
 * Reusable Obsidian Liquid Glass surface for cards across Home, Search, Library, Profile and
 * Settings. Uses a translucent smoked base so surfaces stay distinct even in pure-black OLED mode,
 * paired with a subtle dynamic artwork rim and crisp top catchlight.
 */
@Composable
fun Modifier.obsidianGlassCard(
    shape: Shape,
    accent: Color = MaterialTheme.colorScheme.primary,
    borderWidth: Dp = 1.dp,
    elevated: Boolean = false,
): Modifier {
    val base = if (elevated) Aureon.GlassSurfaceElevated else Aureon.GlassSurface
    val bodyAlpha = if (elevated) 0.86f else 0.78f
    return this
        .clip(shape)
        .background(
            Brush.verticalGradient(
                0f to base.copy(alpha = bodyAlpha),
                1f to Color(0xFF07080D).copy(alpha = bodyAlpha + 0.08f),
            ),
            shape,
        )
        .border(
            width = borderWidth,
            brush =
                if (ChristmasTheme.ENABLED) {
                    Brush.linearGradient(
                        0f to ChristmasTheme.CandyRed.copy(alpha = 0.42f),
                        0.32f to Color.White.copy(alpha = 0.28f),
                        0.68f to ChristmasTheme.IceBlue.copy(alpha = 0.26f),
                        1f to ChristmasTheme.PineLight.copy(alpha = 0.34f),
                    )
                } else {
                    Brush.linearGradient(
                        0f to Color.White.copy(alpha = 0.24f),
                        0.38f to accent.copy(alpha = 0.28f),
                        0.75f to Color.White.copy(alpha = 0.08f),
                        1f to Color.White.copy(alpha = 0.14f),
                    )
                },
            shape = shape,
        )
        .drawWithCache {
            val w = size.width
            val topBrush =
                Brush.horizontalGradient(
                    0f to Color.Transparent,
                    0.25f to Color.White.copy(alpha = 0.22f),
                    0.65f to accent.copy(alpha = 0.20f),
                    1f to Color.Transparent,
                )
            val strokePx = 1.dp.toPx()
            val halfStroke = strokePx * 0.5f
            val start = Offset(0f, halfStroke)
            val end = Offset(w, halfStroke)
            onDrawWithContent {
                drawContent()
                if (w > 0f) {
                    drawLine(
                        brush = topBrush,
                        start = start,
                        end = end,
                        strokeWidth = strokePx,
                    )
                }
            }
        }
}

/**
 * Dynamic iridescent glass rim: crisp specular white drifting through the currently playing
 * artwork's accent colour and a whisper of cool silver-ice sheen.
 */
private fun Modifier.glassRim(
    shape: Shape,
    accent: Color,
): Modifier =
    this.border(
        width = 1.dp,
        brush =
            Brush.sweepGradient(
                0f to Color.White.copy(alpha = 0.42f),
                0.24f to accent.copy(alpha = 0.46f),
                0.5f to Color.White.copy(alpha = 0.10f),
                0.76f to Color.White.copy(alpha = 0.26f),
                1f to Color.White.copy(alpha = 0.42f),
            ),
        shape = shape,
    )

/**
 * Glass reflection painted over the panel: top catchlight, soft diagonal specular streak and
 * faint bottom bounce. With `shimmer`, a highlight slowly sweeps across the surface.
 */
@Composable
private fun Modifier.glassReflection(shimmer: Boolean): Modifier {
    val sweep =
        if (shimmer) {
            val transition = rememberInfiniteTransition(label = "glassShimmer")
            transition.animateFloat(
                initialValue = 0f,
                targetValue = 1.6f,
                animationSpec = infiniteRepeatable(tween(4600, easing = LinearEasing), RepeatMode.Restart),
                label = "glassShimmerX",
            )
        } else {
            null
        }
    return this.drawWithCache {
        val w = size.width
        val h = size.height
        val verticalSheen =
            Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.14f),
                0.30f to Color.White.copy(alpha = 0.03f),
                0.72f to Color.Transparent,
                1f to Color.White.copy(alpha = 0.05f),
            )
        val diagStreak =
            Brush.linearGradient(
                0f to Color.White.copy(alpha = 0.0f),
                0.10f to Color.White.copy(alpha = 0.10f),
                0.30f to Color.White.copy(alpha = 0.02f),
                0.55f to Color.Transparent,
                start = Offset(-w * 0.15f, 0f),
                end = Offset(w * 0.75f, h),
            )
        val topCatchlight =
            Brush.horizontalGradient(
                0f to Color.Transparent,
                0.2f to Color.White.copy(alpha = 0.36f),
                0.8f to Color.White.copy(alpha = 0.28f),
                1f to Color.Transparent,
            )
        val topStrokeY = 1.dp.toPx() * 0.5f
        val topStrokeW = 1.2.dp.toPx()
        val lineStart = Offset(w * 0.06f, topStrokeY)
        val lineEnd = Offset(w * 0.94f, topStrokeY)
        onDrawWithContent {
            drawContent()
            drawRect(brush = verticalSheen)
            drawRect(brush = diagStreak)
            drawLine(
                brush = topCatchlight,
                start = lineStart,
                end = lineEnd,
                strokeWidth = topStrokeW,
            )
            sweep?.let { x ->
                val start = Offset(-w * 0.6f + w * 1.9f * x.value, 0f)
                drawRect(
                    brush =
                        Brush.linearGradient(
                            0f to Color.Transparent,
                            0.5f to Color.White.copy(alpha = 0.10f),
                            1f to Color.Transparent,
                            start = start,
                            end = Offset(start.x + w * 0.38f, h),
                        ),
                )
            }
        }
    }
}

/** Opacity of menu sheets, which sit in their own window and show the dimmed page through them. */
const val GlassSheetAlpha = 0.88f

/**
 * Sheen for glass that cannot refract the app behind it because it lives in a separate window,
 * such as menu sheets: a soft highlight along the top edge and a thin bright rim all around.
 */
fun Modifier.glassSheetSheen(): Modifier =
    this.drawWithCache {
        val sheen = size.minDimension * 0.06f
        val sheenBrush =
            Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.12f), Color.Transparent),
                startY = 0f,
                endY = sheen,
            )
        onDrawWithContent {
            drawContent()
            drawRect(brush = sheenBrush)
        }
    }
