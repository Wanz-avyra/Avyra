/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.settings

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.dynamic_island_length
import com.metrolist.shared.generated.resources.dynamic_island_offset_x
import com.metrolist.shared.generated.resources.dynamic_island_offset_y
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.christmas.ChristmasTheme
import com.metrolist.shared.ui.christmas.candyCaneBorder
import com.metrolist.shared.ui.christmas.snowCap
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/**
 * Live preview of the floating Dynamic Island pill on a mock phone with a centred punch-hole
 * front camera. At zero offsets the pill is centred on that camera, exactly like the real
 * overlay pill is centred on the device cutout, plus sliders for pill length and offsets.
 */
@Composable
internal fun DynamicIslandPreviewSetting(onSettingValueChanged: () -> Unit) {
    val settings = Settings.shared
    val previewAlpha = settings.dynamicIslandOpacity.coerceIn(40, 100) / 100f
    var widthDp by remember { mutableIntStateOf(settings.dynamicIslandWidthDp.coerceIn(160, 320)) }
    var xOffset by remember { mutableIntStateOf(settings.dynamicIslandXOffsetDp.coerceIn(-120, 120)) }
    var yOffset by remember { mutableIntStateOf(settings.dynamicIslandYOffsetDp.coerceIn(-10, 80)) }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 8.dp),
    ) {
        val pillShape =
            if (settings.dynamicIslandStyle == 0) {
                RoundedCornerShape(50)
            } else {
                RoundedCornerShape(settings.dynamicIslandCornerDp.coerceIn(12, 36).dp)
            }
        val pillBackground: Brush =
            when (settings.dynamicIslandStyle.coerceIn(0, 4)) {
                1 ->
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.30f * previewAlpha),
                            Color(0xFFB9D2F2).copy(alpha = 0.20f * previewAlpha),
                        ),
                    )

                2 ->
                    Brush.linearGradient(
                        listOf(
                            Color(0xFF8E5CF6).copy(alpha = previewAlpha),
                            Color(0xFFFF5E8A).copy(alpha = previewAlpha),
                        ),
                    )

                3 ->
                    Brush.linearGradient(
                        listOf(
                            Color(0xFF8E5CF6).copy(alpha = previewAlpha),
                            Color(0xFFFF5E8A).copy(alpha = previewAlpha),
                            Color(0xFFFF9E64).copy(alpha = previewAlpha),
                        ),
                    )

                4 -> SolidColor(Color(0xFF0F0F15).copy(alpha = 0.94f * previewAlpha))
                else -> SolidColor(Color.Black.copy(alpha = previewAlpha))
            }
        // The mock camera stays under the pill; its top edge is flush with the status bar.
        val cameraCenterY = 21.dp
        val pillHeight = 42.dp
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(184.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color(0xFF232A4D),
                                Color(0xFF4A2E66),
                                Color(0xFF8E3A63),
                            ),
                        ),
                    )
                    .border(2.dp, Color.Black.copy(alpha = 0.45f), RoundedCornerShape(26.dp)),
        ) {
            // Faint home-screen dock so the floating pill sits over a phone-like screen.
            Row(
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                listOf(
                    Color(0xFF3FAE6A),
                    Color(0xFF3B82C4),
                    Color(0xFFE8B04B),
                    Color(0xFF8E6CC8),
                ).forEach { iconColor ->
                    Box(
                        modifier =
                            Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(iconColor.copy(alpha = 0.75f), iconColor.copy(alpha = 0.45f)),
                                    ),
                                ),
                    )
                }
            }
            Box(
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 5.dp)
                        .width(110.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.55f)),
            )
            // Status bar: clock on the left, signal bars and battery on the right.
            Row(
                modifier =
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "9:41",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        listOf(4, 6, 8, 10).forEach { barHeight ->
                            Box(
                                modifier =
                                    Modifier
                                        .width(3.dp)
                                        .height(barHeight.dp)
                                        .clip(RoundedCornerShape(1.dp))
                                        .background(Color.White),
                            )
                        }
                    }
                    Box(
                        modifier =
                            Modifier
                                .size(width = 22.dp, height = 11.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(3.dp)),
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .align(Alignment.CenterStart)
                                    .offset(x = 1.5.dp)
                                    .size(width = 14.dp, height = 7.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color.White.copy(alpha = 0.85f)),
                        )
                    }
                }
            }
            // The phone's punch-hole front camera, centred at the top. It is drawn under
            // the pill, so opaque pill styles cover it like on a real device while the
            // clear Liquid Glass style lets it show through.
            Box(
                modifier =
                    Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = cameraCenterY - 6.dp)
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(Color.Black)
                        .border(0.5.dp, Color(0xFF39415A), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0D1622))
                            .border(0.5.dp, Color(0xFF1E2A3A), CircleShape),
                )
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.TopStart)
                            .offset(x = 2.5.dp, y = 2.5.dp)
                            .size(2.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.75f)),
                )
            }
            // Side effects preview: glow halo / sparkles / pulse rings around the
            // pill (the neon rim is drawn as a border on the pill itself below).
            val effectEnabled = settings.dynamicIslandEffectEnabled
            val effectStyle = settings.dynamicIslandEffectStyle.coerceIn(0, 3)
            val effectColorMode = settings.dynamicIslandEffectColor.coerceIn(0, 6)
            val effectIntensity = settings.dynamicIslandEffectIntensity.coerceIn(0, 100) / 100f
            val effectReach = settings.dynamicIslandEffectReachDp.coerceIn(4, 32)
            val effectPulseTransition = rememberInfiniteTransition(label = "previewEffectPulse")
            val effectPulse by effectPulseTransition.animateFloat(
                initialValue = 0.82f,
                targetValue = 1f,
                animationSpec =
                    infiniteRepeatable(
                        animation = tween(durationMillis = 1_150),
                        repeatMode = RepeatMode.Reverse,
                    ),
                label = "previewEffectPulseValue",
            )
            val effectPulseFactor = if (settings.dynamicIslandEffectPulse) effectPulse else 1f
            val effectBaseColor =
                when (effectColorMode) {
                    1 -> MaterialTheme.colorScheme.primary
                    2 -> Color(0xFF6FE3FF)
                    3 -> Color(0xFF8E5CF6)
                    4 -> Color(0xFFFF5E8A)
                    5 -> Color(0xFFFFC456)
                    else -> Color(0xFFBF5FAF)
                }
            fun effectBrush(alpha: Float): Brush =
                if (effectColorMode == 6) {
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFFFF5E5E),
                            Color(0xFFFFB84D),
                            Color(0xFFFFE066),
                            Color(0xFF6FE38B),
                            Color(0xFF6FE3FF),
                            Color(0xFF8E7CF6),
                            Color(0xFFFF5E8A),
                        ).map { it.copy(alpha = alpha) },
                    )
                } else {
                    SolidColor(effectBaseColor.copy(alpha = alpha))
                }
            val effectCorner =
                if (settings.dynamicIslandStyle == 0) {
                    21f
                } else {
                    settings.dynamicIslandCornerDp.coerceIn(12, 36).toFloat()
                }
            val pillTop = yOffset.dp
            if (effectEnabled) {
                when (effectStyle) {
                    0 -> {
                        // Layered translucent halos approximate the blurred glow.
                        listOf(1f, 0.62f, 0.34f).forEach { scale ->
                            val inflate = effectReach * scale
                            Box(
                                modifier =
                                    Modifier
                                        .align(Alignment.TopCenter)
                                        .offset(x = xOffset.dp, y = pillTop - (inflate / 2).dp)
                                        .width((widthDp + inflate).dp)
                                        .height((42 + inflate).dp)
                                        .clip(RoundedCornerShape((effectCorner + inflate / 2).dp))
                                        .background(
                                            effectBrush(effectIntensity * 0.16f * effectPulseFactor),
                                        ),
                            )
                        }
                    }

                    2 -> {
                        Box(
                            modifier =
                                Modifier
                                    .align(Alignment.TopCenter)
                                    .offset(x = xOffset.dp, y = pillTop)
                                    .width(widthDp.dp)
                                    .height(42.dp),
                        ) {
                            listOf(
                                Triple(-10, 8, 3),
                                Triple(18, -9, 2),
                                Triple(64, 40, 3),
                                Triple(120, -6, 2),
                                Triple(170, 38, 3),
                                Triple(210, 2, 2),
                                Triple(40, 46, 2),
                                Triple(150, 48, 2),
                                Triple(96, -11, 3),
                                Triple(230, 30, 2),
                            ).forEach { (sx, sy, size) ->
                                Box(
                                    modifier =
                                        Modifier
                                            .align(Alignment.TopStart)
                                            .offset(x = sx.dp, y = sy.dp)
                                            .size(size.dp)
                                            .clip(CircleShape)
                                            .background(
                                                effectBaseColor.copy(
                                                    alpha = effectIntensity * effectPulseFactor,
                                                ),
                                            ),
                                )
                            }
                        }
                    }

                    3 -> {
                        listOf(effectReach / 2 + 4, effectReach + 10).forEachIndexed { index, inflate ->
                            Box(
                                modifier =
                                    Modifier
                                        .align(Alignment.TopCenter)
                                        .offset(x = xOffset.dp, y = pillTop - inflate.dp)
                                        .width((widthDp + inflate * 2).dp)
                                        .height((42 + inflate * 2).dp)
                                        .clip(RoundedCornerShape((effectCorner + inflate).dp))
                                        .border(
                                            1.5.dp,
                                            effectBaseColor.copy(
                                                alpha =
                                                    effectIntensity *
                                                        (if (index == 0) 0.55f else 0.3f) *
                                                        effectPulseFactor,
                                            ),
                                            RoundedCornerShape((effectCorner + inflate).dp),
                                        ),
                                )
                        }
                    }
                }
            }
            // The pill preview itself, centred on the front camera at zero offsets.
            Box(
                modifier =
                    Modifier
                        .align(Alignment.TopCenter)
                        .offset(
                            x = xOffset.dp,
                            y = pillTop,
                        )
                        .width(widthDp.dp)
                        .height(pillHeight)
                        .then(
                            if (ChristmasTheme.ENABLED) {
                                Modifier.snowCap(cornerRadius = effectCorner.dp, snowHeight = 8.dp, seed = 9)
                            } else {
                                Modifier
                            },
                        )
                        .clip(pillShape)
                        .background(pillBackground)
                        .then(
                            when {
                                ChristmasTheme.ENABLED ->
                                    Modifier.candyCaneBorder(
                                        cornerRadius = effectCorner.dp,
                                        strokeWidth = 1.9.dp,
                                        alpha = 0.94f,
                                    )

                                effectEnabled && effectStyle == 1 ->
                                    Modifier.border(
                                        (1.6f + effectReach / 32f * 2.6f).dp,
                                        effectBaseColor.copy(
                                            alpha = effectIntensity * effectPulseFactor,
                                        ),
                                        pillShape,
                                    )

                                settings.dynamicIslandStyle == 1 ->
                                    Modifier.border(
                                        1.dp,
                                        Color.White.copy(alpha = 0.6f * previewAlpha),
                                        pillShape,
                                    )

                                else -> Modifier
                            },
                        ),
            ) {
                if (settings.dynamicIslandStyle == 1) {
                    // Liquid-glass reflections: top sheen, bottom shade, diagonal streak.
                    Box(
                        modifier =
                            Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .height(18.dp)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.White.copy(alpha = 0.35f * previewAlpha),
                                            Color.Transparent,
                                        ),
                                    ),
                                ),
                    )
                    Box(
                        modifier =
                            Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(12.dp)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Transparent,
                                            Color.Black.copy(alpha = 0.25f * previewAlpha),
                                        ),
                                    ),
                                ),
                    )
                    Box(
                        modifier =
                            Modifier
                                .align(Alignment.TopStart)
                                .offset(x = 34.dp, y = (-28).dp)
                                .width(46.dp)
                                .height(110.dp)
                                .rotate(-18f)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color.Transparent,
                                            Color.White.copy(alpha = 0.20f * previewAlpha),
                                            Color.Transparent,
                                        ),
                                    ),
                                ),
                    )
                }
                Row(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(start = 6.dp, top = 6.dp, end = 10.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Round spinning cover, mirroring the real pill's vinyl disc.
                    val coverTransition = rememberInfiniteTransition(label = "previewCoverSpin")
                    val coverRotation by coverTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = 360f,
                        animationSpec =
                            infiniteRepeatable(
                                animation = tween(durationMillis = 9_000, easing = LinearEasing),
                                repeatMode = RepeatMode.Restart,
                            ),
                        label = "previewCoverRotation",
                    )
                    Box(
                        modifier =
                            Modifier
                                .size(30.dp)
                                .clip(CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .graphicsLayer { rotationZ = coverRotation }
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFF8E5CF6), Color(0xFFFF5E8A)),
                                        ),
                                    ),
                        )
                        Icon(
                            imageVector = MetrolistIcons.Outlined.MusicNote,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Judul Lagu",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style =
                                TextStyle(
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    shadow =
                                        Shadow(
                                            color = Color.Black.copy(alpha = 0.5f),
                                            offset = Offset(0f, 1f),
                                            blurRadius = 3f,
                                        ),
                                ),
                        )
                        if (settings.dynamicIslandShowLyrics) {
                            Text(
                                text =
                                    buildAnnotatedString {
                                        withStyle(SpanStyle(color = Color.White)) { append("Kita berlari ") }
                                        withStyle(SpanStyle(color = Color(0xFFECECEE))) { append("mengejar") }
                                        withStyle(SpanStyle(color = Color(0xFF98989F))) { append(" cahaya…") }
                                    },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style =
                                    TextStyle(
                                        fontSize = 10.sp,
                                        shadow =
                                            Shadow(
                                                color = Color.Black.copy(alpha = 0.5f),
                                                offset = Offset(0f, 1f),
                                                blurRadius = 3f,
                                            ),
                                    ),
                            )
                        } else {
                            Text(
                                text = "Artis",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style =
                                    TextStyle(
                                        color = Color(0xFF98989F),
                                        fontSize = 10.sp,
                                        shadow =
                                            Shadow(
                                                color = Color.Black.copy(alpha = 0.5f),
                                                offset = Offset(0f, 1f),
                                                blurRadius = 3f,
                                            ),
                                    ),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    DynamicIslandPreviewEqualizer(
                        barColor =
                            if (settings.dynamicIslandStyle == 1) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                Color.White
                            },
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        IslandPreviewSliderRow(
            label = stringResource(Res.string.dynamic_island_length),
            value = widthDp,
            valueRange = 160f..320f,
        ) { value ->
            widthDp = value
            settings.dynamicIslandWidthDp = value
            onSettingValueChanged()
        }
        IslandPreviewSliderRow(
            label = stringResource(Res.string.dynamic_island_offset_x),
            value = xOffset,
            valueRange = -120f..120f,
        ) { value ->
            xOffset = value
            settings.dynamicIslandXOffsetDp = value
            onSettingValueChanged()
        }
        IslandPreviewSliderRow(
            label = stringResource(Res.string.dynamic_island_offset_y),
            value = yOffset,
            valueRange = -10f..80f,
        ) { value ->
            yOffset = value
            settings.dynamicIslandYOffsetDp = value
            onSettingValueChanged()
        }
    }
}

@Composable
private fun IslandPreviewSliderRow(
    label: String,
    value: Int,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Int) -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                text = "$value dp",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.24f), RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 3.dp),
            )
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt()) },
            valueRange = valueRange,
            colors =
                SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    activeTickColor = Color.Transparent,
                    inactiveTickColor = Color.Transparent,
                ),
        )
    }
}

@Composable
private fun DynamicIslandPreviewEqualizer(barColor: Color) {
    val transition = rememberInfiniteTransition(label = "dynamicIslandPreviewEqualizer")
    Row(
        modifier =
            Modifier
                .width(17.dp)
                .height(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(4) { index ->
            val level by transition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec =
                    infiniteRepeatable(
                        animation = tween(durationMillis = 420 + index * 130),
                        repeatMode = RepeatMode.Reverse,
                        initialStartOffset = StartOffset(index * 90),
                    ),
                label = "previewEq$index",
            )
            Box(
                modifier =
                    Modifier
                        .width(2.5.dp)
                        .height((3 + 10 * level).dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            if (ChristmasTheme.ENABLED) {
                                ChristmasTheme.EqualizerColors[index % ChristmasTheme.EqualizerColors.size]
                            } else {
                                barColor
                            },
                        ),
            )
        }
    }
}
