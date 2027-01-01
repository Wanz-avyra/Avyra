/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.equalizer

import com.metrolist.shared.ui.components.GlassSlider

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.metrolist.shared.equalizer.EqualizerPreset
import com.metrolist.shared.equalizer.EqualizerProfiles
import com.metrolist.shared.equalizer.MAX_EQUALIZER_FREQUENCY
import com.metrolist.shared.equalizer.currentAudioOutputSummary
import com.metrolist.shared.equalizer.withAdjustedBand
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.equalizer_stream_unavailable
import com.metrolist.shared.generated.resources.sound_preset_bass
import com.metrolist.shared.generated.resources.sound_preset_boost
import com.metrolist.shared.generated.resources.sound_preset_clear
import com.metrolist.shared.generated.resources.sound_preset_concert
import com.metrolist.shared.generated.resources.sound_preset_fast
import com.metrolist.shared.generated.resources.sound_preset_hall
import com.metrolist.shared.generated.resources.sound_preset_lofi
import com.metrolist.shared.generated.resources.sound_preset_soft
import com.metrolist.shared.generated.resources.sound_preset_surround
import com.metrolist.shared.generated.resources.sound_shape_advanced
import com.metrolist.shared.generated.resources.sound_shape_choose
import com.metrolist.shared.generated.resources.sound_shape_custom_name
import com.metrolist.shared.generated.resources.sound_shape_manual
import com.metrolist.shared.generated.resources.sound_shape_original
import com.metrolist.shared.generated.resources.sound_shape_original_sub
import com.metrolist.shared.generated.resources.sound_shape_output
import com.metrolist.shared.generated.resources.sound_shape_reset_all
import com.metrolist.shared.generated.resources.sound_shape_save
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import com.metrolist.shared.ui.icons.IosTabIcons

private data class SoundShapePreset(
    val preset: EqualizerPreset,
    val label: StringResource,
)

private val soundShapePresets =
    listOf(
        SoundShapePreset(EqualizerPreset.BASS, Res.string.sound_preset_bass),
        SoundShapePreset(EqualizerPreset.TREBLE, Res.string.sound_preset_clear),
        SoundShapePreset(EqualizerPreset.ACOUSTIC, Res.string.sound_preset_soft),
        SoundShapePreset(EqualizerPreset.ROCK, Res.string.sound_preset_concert),
        SoundShapePreset(EqualizerPreset.COMMUTE, Res.string.sound_preset_surround),
        SoundShapePreset(EqualizerPreset.LO_FI, Res.string.sound_preset_lofi),
        SoundShapePreset(EqualizerPreset.HALL, Res.string.sound_preset_hall),
        SoundShapePreset(EqualizerPreset.FAST, Res.string.sound_preset_fast),
        SoundShapePreset(EqualizerPreset.BOOST, Res.string.sound_preset_boost),
    )

/**
 * Sound shape: one-tap listening presets over the parametric equalizer engine, a save/reset
 * pair, the current output device, and per-band manual sliders. The full parametric editor
 * stays one tap away at the bottom.
 */
@Composable
fun SoundShapeScreen(
    rememberProfilePicker: (@Composable (onPicked: (fileName: String, content: String) -> Unit) -> () -> Unit)? = null,
    isAudioProcessingAvailable: Boolean = true,
) {
    var showAdvanced by remember { mutableStateOf(false) }
    if (showAdvanced) {
        MetroEqScreen(
            rememberProfilePicker = rememberProfilePicker,
            isAudioProcessingAvailable = isAudioProcessingAvailable,
        )
        return
    }

    if (!isAudioProcessingAvailable) {
        Text(
            stringResource(Res.string.equalizer_stream_unavailable),
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            color = MaterialTheme.colorScheme.error,
        )
        return
    }

    LaunchedEffect(Unit) {
        EqualizerProfiles.ensureDefaultProfile()
        EqualizerProfiles.setEnabled(true)
    }

    val activeProfile = EqualizerProfiles.activeProfile
    val activeProfileId = EqualizerProfiles.activeProfileId
    val hasUnsavedChanges = EqualizerProfiles.hasUnsavedChanges
    var dragGains by remember(activeProfile?.id, activeProfile?.bands) {
        mutableStateOf(activeProfile?.bands?.map { it.gain } ?: emptyList())
    }
    val outputSummary = remember { currentAudioOutputSummary() }

    val originalLabel = stringResource(Res.string.sound_shape_original)
    val customName = stringResource(Res.string.sound_shape_custom_name)

    fun applyPreset(preset: EqualizerPreset, name: String) {
        EqualizerProfiles.setEnabled(true)
        EqualizerProfiles.activatePreset(preset, name)
    }

    fun applyGain(index: Int, gain: Float) {
        val current = EqualizerProfiles.activeProfile ?: return
        if (index !in current.bands.indices) return
        val updated =
            current.withAdjustedBand(
                index,
                gain.toDouble(),
                current.bands[index].frequency,
                MAX_EQUALIZER_FREQUENCY,
            )
        if (updated != current) EqualizerProfiles.editCurrent(updated)
    }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        SoundShapeSectionLabel(stringResource(Res.string.sound_shape_choose), first = true)

        // Original (flat) as a full-width row.
        val flatSelected = activeProfileId == EqualizerPreset.FLAT.profileId && !hasUnsavedChanges
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth().clickable { applyPreset(EqualizerPreset.FLAT, originalLabel) },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    contentAlignment = Alignment.Center,
                ) {
                    PresetCurve(
                        gains = EqualizerPreset.FLAT.gains,
                        selected = flatSelected,
                        modifier = Modifier.width(24.dp).height(16.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = originalLabel,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = stringResource(Res.string.sound_shape_original_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (flatSelected) {
                    Icon(
                        IosTabIcons.Check,
                        null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Preset tiles, three per row.
        soundShapePresets.chunked(3).forEach { rowPresets ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowPresets.forEach { shapePreset ->
                    val label = stringResource(shapePreset.label)
                    val selected =
                        activeProfileId == shapePreset.preset.profileId && !hasUnsavedChanges
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier =
                            Modifier
                                .weight(1f)
                                .height(108.dp)
                                .clickable { applyPreset(shapePreset.preset, label) },
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.Top) {
                                Box(
                                    modifier =
                                        Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(13.dp))
                                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    PresetCurve(
                                        gains = shapePreset.preset.gains,
                                        selected = selected,
                                        modifier = Modifier.width(30.dp).height(20.dp),
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                                if (selected) {
                                    Icon(
                                        IosTabIcons.Check,
                                        null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                            )
                        }
                    }
                }
                repeat(3 - rowPresets.size) { Spacer(Modifier.weight(1f)) }
            }
            Spacer(Modifier.height(10.dp))
        }

        // Save / reset pair.
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SoundShapeActionTile(
                modifier = Modifier.weight(1f),
                symbol = "+",
                label = stringResource(Res.string.sound_shape_save),
                onClick = { EqualizerProfiles.saveCurrent(customName, saveAs = true) },
            )
            SoundShapeActionTile(
                modifier = Modifier.weight(1f),
                symbol = "−",
                label = stringResource(Res.string.sound_shape_reset_all),
                onClick = { applyPreset(EqualizerPreset.FLAT, originalLabel) },
            )
        }

        if (outputSummary != null) {
            SoundShapeSectionLabel(stringResource(Res.string.sound_shape_output))
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            IosTabIcons.Headphones,
                            null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = outputSummary.title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                        if (outputSummary.subtitle.isNotBlank()) {
                            Text(
                                text = outputSummary.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        SoundShapeSectionLabel(stringResource(Res.string.sound_shape_manual))

        val bands = activeProfile?.bands.orEmpty()
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                bands.forEachIndexed { index, band ->
                    val gain = dragGains.getOrElse(index) { band.gain }.toFloat()
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = formatBandFrequency(band.frequency),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(62.dp),
                            maxLines = 1,
                        )
                        GlassSlider(
                            value = gain,
                            onValueChange = { newGain ->
                                dragGains =
                                    dragGains.toMutableList().also { gains ->
                                        while (gains.size <= index) gains += 0.0
                                        gains[index] = newGain.toDouble()
                                    }
                            },
                            onValueChangeFinished = { applyGain(index, gain) },
                            valueRange = -12f..12f,
                            steps = 47,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = formatGain(gain),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.width(52.dp),
                            textAlign = TextAlign.End,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth().clickable { showAdvanced = true },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        IosTabIcons.SlidersHorizontal,
                        null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = stringResource(Res.string.sound_shape_advanced),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    IosTabIcons.ChevronRight,
                    null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SoundShapeSectionLabel(
    text: String,
    first: Boolean = false,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = if (first) 0.dp else 22.dp, bottom = 10.dp),
    )
}

@Composable
private fun SoundShapeActionTile(
    modifier: Modifier = Modifier,
    symbol: String,
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.height(116.dp).clickable(onClick = onClick),
    ) {
        Column(Modifier.padding(12.dp)) {
            Box(
                modifier =
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = symbol,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun PresetCurve(
    gains: List<Double>,
    selected: Boolean,
    modifier: Modifier = Modifier,
) {
    val barColor =
        if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
    Canvas(modifier) {
        val count = 10
        val barWidth = size.width / (count * 2 - 1)
        for (index in 0 until count) {
            val gain = gains.getOrElse(index) { 0.0 }
            val fraction = ((gain + 12.0) / 24.0).coerceIn(0.15, 1.0).toFloat()
            val barHeight = size.height * fraction
            drawRoundRect(
                color = barColor,
                topLeft = Offset(index * barWidth * 2, size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2, barWidth / 2),
            )
        }
    }
}

private fun formatBandFrequency(hz: Double): String =
    when {
        hz < 1000.0 -> "${hz.roundToInt()} Hz"
        hz < 10_000.0 -> {
            val tenths = (hz / 100.0).roundToInt()
            "${tenths / 10}.${tenths % 10} kHz"
        }
        else -> "${(hz / 1000.0).roundToInt()} kHz"
    }

private fun formatGain(gain: Float): String {
    val rounded = gain.roundToInt()
    return if (rounded > 0) "+$rounded" else rounded.toString()
}
