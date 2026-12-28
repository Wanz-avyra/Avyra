/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.screens.profile

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.listener_celebration_hint
import com.metrolist.shared.generated.resources.listener_level_up_body
import com.metrolist.shared.generated.resources.listener_level_up_title
import com.metrolist.shared.generated.resources.listener_rank_up_body
import com.metrolist.shared.generated.resources.listener_rank_up_title
import com.metrolist.shared.generated.resources.ok
import com.metrolist.shared.listener.ListenerLevels
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.theme.Aureon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.cos
import kotlin.math.sin

private data class CelebrationParticle(
    val angleRad: Float,
    val distFactor: Float,
    val delay: Float,
    val size: Float,
    val colorShift: Int,
)

/**
 * Full-screen celebration shown when the listener level rose since the last profile visit.
 * A rank (title tier) increase gets the new emblem, an old-to-new transition line, and the
 * rank-up wording; a plain level increase celebrates with the current tier's emblem.
 */
@Composable
internal fun LevelUpCelebration(
    level: Int,
    fromLevel: Int,
    onDismiss: () -> Unit,
) {
    val newTier = ListenerLevels.titleIndex(level)
    val oldTier = ListenerLevels.titleIndex(fromLevel)
    val isRankUp = newTier > oldTier
    val style = ListenerTierStyles[newTier]
    val tierColor = style.color
    val haptics = LocalHapticFeedback.current

    val enter = remember { Animatable(0f) }
    val emblemEnter = remember { Animatable(0f) }
    val burst = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        launch { enter.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow)) }
        // The emblem flips in with a springy overshoot, like a medallion being struck.
        launch { emblemEnter.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessLow)) }
        launch { burst.animateTo(1f, tween(durationMillis = 1800, easing = FastOutSlowInEasing)) }
        delay(6000)
        onDismiss()
    }

    val transition = rememberInfiniteTransition(label = "levelUpCelebration")
    val pulse by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 1200), RepeatMode.Reverse),
        label = "pulse",
    )
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 18000, easing = LinearEasing), RepeatMode.Restart),
        label = "spin",
    )
    // Glass shine band that sweeps across the emblem, then rests before the next pass.
    val shine by transition.animateFloat(
        initialValue = -1.3f,
        targetValue = 2.3f,
        animationSpec =
            infiniteRepeatable(
                keyframes {
                    durationMillis = 3400
                    -1.3f at 0
                    2.3f at 1500 with FastOutSlowInEasing
                    2.3f at 3400
                },
                RepeatMode.Restart,
            ),
        label = "shine",
    )
    val sway by transition.animateFloat(
        initialValue = -2.2f,
        targetValue = 2.2f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 2600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "sway",
    )
    val particles =
        remember {
            List(28) { i ->
                val angle = Math.toRadians(((i * 137.508f) % 360f).toDouble()).toFloat()
                CelebrationParticle(
                    angleRad = angle,
                    distFactor = 0.55f + ((i * 37) % 10) / 22f,
                    delay = ((i * 13) % 10) / 40f,
                    size = 2.5f + ((i * 7) % 4),
                    colorShift = i % 3,
                )
            }
        }

    fun stagger(start: Float): Float = ((enter.value - start) / (1f - start).coerceAtLeast(0.01f)).coerceIn(0f, 1f)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = true, dismissOnClickOutside = true),
    ) {
        Box(
            modifier = Modifier.fillMaxSize().clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.74f)))
            Canvas(modifier = Modifier.size(360.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxR = size.minDimension / 2f
                // Pulsing tier-colored glow
                drawCircle(
                    brush =
                        Brush.radialGradient(
                            colors = listOf(tierColor.copy(alpha = 0.32f * pulse), Color.Transparent),
                            center = center,
                            radius = maxR * 0.98f,
                        ),
                    radius = maxR * 0.98f,
                    center = center,
                )
                // Slowly rotating light rays
                rotate(degrees = spin, pivot = center) {
                    for (i in 0 until 12) {
                        val ang = (i * (Math.PI / 6)).toFloat()
                        val len = if (i % 2 == 0) maxR * 0.98f else maxR * 0.70f
                        val inner = maxR * 0.44f
                        drawLine(
                            color = tierColor.copy(alpha = 0.16f),
                            start = Offset(center.x + cos(ang) * inner, center.y + sin(ang) * inner),
                            end = Offset(center.x + cos(ang) * len, center.y + sin(ang) * len),
                            strokeWidth = 2f * density,
                            cap = StrokeCap.Round,
                        )
                    }
                }
                // Counter-rotating arc ring framing the emblem
                val ringR = maxR * 0.64f
                rotate(degrees = -spin * 0.6f, pivot = center) {
                    drawArc(
                        color = tierColor.copy(alpha = 0.55f),
                        startAngle = 20f,
                        sweepAngle = 140f,
                        useCenter = false,
                        topLeft = Offset(center.x - ringR, center.y - ringR),
                        size = Size(ringR * 2f, ringR * 2f),
                        style = Stroke(width = 2.5f * density, cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = tierColor.copy(alpha = 0.35f),
                        startAngle = 200f,
                        sweepAngle = 120f,
                        useCenter = false,
                        topLeft = Offset(center.x - ringR, center.y - ringR),
                        size = Size(ringR * 2f, ringR * 2f),
                        style = Stroke(width = 2.5f * density, cap = StrokeCap.Round),
                    )
                }
                // Particle burst riding the entrance burst progress
                val burstValue = burst.value
                for (particle in particles) {
                    val t = ((burstValue - particle.delay) / (1f - particle.delay).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
                    if (t <= 0f || t >= 1f) continue
                    val eased = 1f - (1f - t) * (1f - t)
                    val dist = maxR * particle.distFactor * eased
                    val pos =
                        Offset(
                            center.x + cos(particle.angleRad) * dist,
                            center.y + sin(particle.angleRad) * dist - t * maxR * 0.18f,
                        )
                    val col =
                        when (particle.colorShift) {
                            0 -> tierColor
                            1 -> Color.White
                            else -> tierColor.copy(alpha = 0.72f)
                        }
                    drawCircle(
                        color = col.copy(alpha = (1f - t) * 0.9f),
                        radius = particle.size * density * (1f - 0.4f * t),
                        center = pos,
                    )
                }
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.padding(horizontal = 32.dp),
            ) {
                if (isRankUp) {
                    val oldStyle = ListenerTierStyles[oldTier]
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier =
                            Modifier.graphicsLayer {
                                alpha = stagger(0.05f)
                                translationY = (1f - stagger(0.05f)) * 20f
                            },
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .alpha(0.75f),
                        ) {
                            Image(
                                painterResource(oldStyle.emblemRes),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Icon(
                            MetrolistIcons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = tierColor,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "${stringResource(Res.string.listener_level_up_title, fromLevel.coerceAtLeast(1))} · " +
                                stringResource(LevelTitles[oldTier]),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.65f),
                        )
                    }
                }
                val density = LocalDensity.current
                Box(
                    modifier =
                        Modifier
                            .size(168.dp)
                            .graphicsLayer {
                                val e = emblemEnter.value
                                val s = e.coerceAtLeast(0.001f) * pulse
                                scaleX = s
                                scaleY = s
                                rotationY = (1f - e.coerceIn(0f, 1f)) * -78f
                                rotationZ = sway * e.coerceIn(0f, 1f)
                                cameraDistance = 14f * density.density
                                alpha = e.coerceIn(0f, 1f)
                            }.clip(RoundedCornerShape(34.dp))
                            .border(2.dp, tierColor.copy(alpha = 0.8f), RoundedCornerShape(34.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isRankUp) {
                        // The old emblem flips away as the new one flips in: a true morph.
                        val oldStyle = ListenerTierStyles[oldTier]
                        val morph = emblemEnter.value.coerceIn(0f, 1f)
                        Image(
                            painter = painterResource(oldStyle.emblemRes),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .padding(12.dp)
                                    .graphicsLayer {
                                        alpha = (1f - morph).coerceIn(0f, 1f)
                                        scaleX = 1f - morph * 0.35f
                                        scaleY = 1f - morph * 0.35f
                                        rotationY = morph * 70f
                                        cameraDistance = 14f * density.density
                                    },
                        )
                    }
                    Image(
                        painter = painterResource(style.emblemRes),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(12.dp),
                    )
                    // Shine band sweeping across the chrome emblem.
                    Box(
                        modifier =
                            Modifier
                                .width(56.dp)
                                .fillMaxHeight()
                                .graphicsLayer {
                                    translationX = with(density) { (shine * 95f).dp.toPx() }
                                    rotationZ = 18f
                                }
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.30f), Color.Transparent),
                                    ),
                                ),
                    )
                }
                Text(
                    text =
                        if (isRankUp) {
                            stringResource(Res.string.listener_rank_up_title)
                        } else {
                            stringResource(Res.string.listener_level_up_title, level)
                        },
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isRankUp) tierColor else Color.White,
                    modifier =
                        Modifier.graphicsLayer {
                            alpha = stagger(0.25f)
                            translationY = (1f - stagger(0.25f)) * 26f
                        },
                )
                Text(
                    text =
                        if (isRankUp) {
                            stringResource(Res.string.listener_rank_up_body, stringResource(LevelTitles[newTier]))
                        } else {
                            stringResource(Res.string.listener_level_up_body, stringResource(LevelTitles[newTier]))
                        },
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.85f),
                    modifier =
                        Modifier.graphicsLayer {
                            alpha = stagger(0.45f)
                            translationY = (1f - stagger(0.45f)) * 26f
                        },
                )
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(50),
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    modifier =
                        Modifier.graphicsLayer {
                            alpha = stagger(0.65f)
                            translationY = (1f - stagger(0.65f)) * 26f
                        },
                ) {
                    Text(stringResource(Res.string.ok), fontWeight = FontWeight.Bold)
                }
                Text(
                    text = stringResource(Res.string.listener_celebration_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.45f),
                    modifier =
                        Modifier.graphicsLayer {
                            alpha = stagger(0.75f)
                        },
                )
            }
        }
    }
}
