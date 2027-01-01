@file:OptIn(ExperimentalMaterial3Api::class)

/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.shared.playback.LocalPlayerSession
import com.metrolist.shared.equalizer.EqualizerPreset
import com.metrolist.shared.equalizer.EqualizerProfiles
import com.metrolist.shared.equalizer.MAX_EQUALIZER_FREQUENCY
import com.metrolist.shared.equalizer.withAdjustedBand
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.sound_preset_bass
import com.metrolist.shared.generated.resources.sound_preset_boost
import com.metrolist.shared.generated.resources.sound_preset_clear
import com.metrolist.shared.generated.resources.sound_preset_concert
import com.metrolist.shared.generated.resources.sound_preset_fast
import com.metrolist.shared.generated.resources.sound_preset_hall
import com.metrolist.shared.generated.resources.sound_preset_lofi
import com.metrolist.shared.generated.resources.sound_preset_soft
import com.metrolist.shared.generated.resources.sound_preset_surround
import com.metrolist.shared.generated.resources.sound_shape_original
import com.metrolist.shared.generated.resources.sound_sheet_higher
import com.metrolist.shared.generated.resources.sound_sheet_lower
import com.metrolist.shared.generated.resources.sound_sheet_octave
import com.metrolist.shared.generated.resources.sound_sheet_pitch
import com.metrolist.shared.generated.resources.sound_sheet_reset
import com.metrolist.shared.generated.resources.sound_sheet_shape
import com.metrolist.shared.generated.resources.sound_sheet_space
import com.metrolist.shared.generated.resources.sound_sheet_space_of_style
import com.metrolist.shared.generated.resources.sound_sheet_speed
import com.metrolist.shared.generated.resources.sound_sheet_style
import com.metrolist.shared.generated.resources.sound_sheet_title
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.log
import kotlin.math.pow
import kotlin.math.roundToInt
import com.metrolist.shared.ui.components.GlassTextButton
import com.metrolist.shared.ui.components.GlassSlider
import com.metrolist.shared.ui.components.frostedSheetBackdrop
import com.metrolist.shared.ui.icons.IosTabIcons
import com.metrolist.shared.ui.components.obsidianGlassCard

private val SoundAccent = Color(0xFFCDD39B)

private val soundSpeedStops = listOf(0.5f, 0.63f, 0.8f, 1f, 1.25f, 1.6f, 2f)

private data class SoundStyleOption(
    val preset: EqualizerPreset,
    val labelRes: StringResource,
)

private fun soundStyleOptions() =
    listOf(
        SoundStyleOption(EqualizerPreset.BASS, Res.string.sound_preset_bass),
        SoundStyleOption(EqualizerPreset.TREBLE, Res.string.sound_preset_clear),
        SoundStyleOption(EqualizerPreset.ACOUSTIC, Res.string.sound_preset_soft),
        SoundStyleOption(EqualizerPreset.ROCK, Res.string.sound_preset_concert),
        SoundStyleOption(EqualizerPreset.COMMUTE, Res.string.sound_preset_surround),
        SoundStyleOption(EqualizerPreset.LO_FI, Res.string.sound_preset_lofi),
        SoundStyleOption(EqualizerPreset.HALL, Res.string.sound_preset_hall),
        SoundStyleOption(EqualizerPreset.FAST, Res.string.sound_preset_fast),
        SoundStyleOption(EqualizerPreset.BOOST, Res.string.sound_preset_boost),
    )

private fun formatSpeedLabel(value: Float): String {
    val scaled = (value * 100).roundToInt()
    val whole = scaled / 100
    val fraction = (scaled % 100).toString().padStart(2, '0').trimEnd('0')
    return if (fraction.isEmpty()) "$whole.0" else "$whole.$fraction"
}

/**
 * Quick voice controls from the player: style preset (equalizer), playback speed, pitch in
 * semitones plus octave, and how much of the style ("space") is applied. Everything persists
 * through the shared playback settings, and the detailed equalizer stays one tap away.
 */
@Composable
internal fun SoundSheet(
    onDismiss: () -> Unit,
    onOpenSoundShape: () -> Unit,
) {
    val session = LocalPlayerSession.current
    val originalLabel = stringResource(Res.string.sound_shape_original)
    val options = remember { soundStyleOptions() }
    val optionLabels =
        mapOf(
            EqualizerPreset.BASS to stringResource(Res.string.sound_preset_bass),
            EqualizerPreset.TREBLE to stringResource(Res.string.sound_preset_clear),
            EqualizerPreset.ACOUSTIC to stringResource(Res.string.sound_preset_soft),
            EqualizerPreset.ROCK to stringResource(Res.string.sound_preset_concert),
            EqualizerPreset.COMMUTE to stringResource(Res.string.sound_preset_surround),
            EqualizerPreset.LO_FI to stringResource(Res.string.sound_preset_lofi),
            EqualizerPreset.HALL to stringResource(Res.string.sound_preset_hall),
            EqualizerPreset.FAST to stringResource(Res.string.sound_preset_fast),
            EqualizerPreset.BOOST to stringResource(Res.string.sound_preset_boost),
        )

    var speedIndex by remember {
        mutableIntStateOf(
            soundSpeedStops.indexOfMinBy { kotlin.math.abs(it - Settings.shared.playbackSpeed) }.coerceAtLeast(0),
        )
    }
    val initialTotalSemis =
        (12 * log(Settings.shared.playbackPitch.toDouble().coerceAtLeast(0.01), 2.0)).roundToInt()
    var octaveIndex by remember {
        mutableIntStateOf(
            when {
                initialTotalSemis <= -9 -> 0
                initialTotalSemis >= 9 -> 2
                else -> 1
            },
        )
    }
    var pitchSemis by remember {
        mutableIntStateOf((initialTotalSemis - (octaveIndex - 1) * 12).coerceIn(-6, 6))
    }
    var spacePercent by remember { mutableIntStateOf(100) }
    var styleMenuOpen by remember { mutableStateOf(false) }
    var selectedPreset by remember {
        mutableStateOf(options.firstOrNull { it.preset.profileId == EqualizerProfiles.activeProfileId }?.preset)
    }

    fun applySpeed(index: Int) {
        speedIndex = index.coerceIn(soundSpeedStops.indices)
        session?.setPlaybackSpeed(soundSpeedStops[speedIndex])
    }

    fun applyPitch() {
        val totalSemis = pitchSemis + (octaveIndex - 1) * 12
        session?.setPlaybackPitch(2.0.pow(totalSemis / 12.0).toFloat())
    }

    fun applyStyle(preset: EqualizerPreset?) {
        selectedPreset = preset
        EqualizerProfiles.setEnabled(true)
        if (preset == null) {
            EqualizerProfiles.activatePreset(EqualizerPreset.FLAT, originalLabel)
            return
        }
        // Each style carries its own loudness so even subtle curve differences read as a
        // clearly different sound, not just a faint tone tweak.
        val outputGain =
            when (preset) {
                EqualizerPreset.BASS -> 1.5
                EqualizerPreset.BOOST -> 3.0
                EqualizerPreset.FAST -> 0.5
                EqualizerPreset.ACOUSTIC -> -0.5
                EqualizerPreset.LO_FI -> -1.5
                else -> 0.0
            }
        EqualizerProfiles.activatePreset(preset, optionLabels[preset] ?: preset.name, outputGain)
        if (spacePercent < 100) {
            val current = EqualizerProfiles.activeProfile ?: return
            var scaled = current
            val factor = spacePercent / 100.0
            current.bands.forEachIndexed { index, band ->
                scaled = scaled.withAdjustedBand(index, band.gain * factor, band.frequency, MAX_EQUALIZER_FREQUENCY)
            }
            EqualizerProfiles.editCurrent(scaled)
        }
    }

    fun resetAll() {
        spacePercent = 100
        applyStyle(null)
        applySpeed(soundSpeedStops.indexOf(1f))
        pitchSemis = 0
        octaveIndex = 1
        applyPitch()
    }

    val speedLabel = formatSpeedLabel(soundSpeedStops[speedIndex]) + "×"
    val totalSemis = pitchSemis + (octaveIndex - 1) * 12
    val pitchLabel = if (totalSemis == 0) originalLabel else "%+d".format(totalSemis)
    val selectedLabel = selectedPreset?.let { optionLabels[it] } ?: originalLabel

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.frostedSheetBackdrop(MaterialTheme.shapes.extraLarge),
        containerColor = Color.Transparent,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(Res.string.sound_sheet_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.weight(1f))
                GlassTextButton(onClick = ::resetAll) {
                    Text(
                        text = stringResource(Res.string.sound_sheet_reset),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = SoundAccent,
                    )
                }
            }

            // Voice style preset.
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(Res.string.sound_sheet_style),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.weight(1f))
                Box {
                    Row(
                        modifier =
                            Modifier
                                .obsidianGlassCard(shape = RoundedCornerShape(50))
                                .clickable { styleMenuOpen = true }
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = selectedLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Icon(
                            IosTabIcons.ChevronDown,
                            null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    DropdownMenu(expanded = styleMenuOpen, onDismissRequest = { styleMenuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(originalLabel) },
                            onClick = {
                                styleMenuOpen = false
                                applyStyle(null)
                            },
                        )
                        options.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(stringResource(option.labelRes)) },
                                onClick = {
                                    styleMenuOpen = false
                                    applyStyle(option.preset)
                                },
                            )
                        }
                    }
                }
            }

            // Speed.
            SheetSectionHeader(
                label = stringResource(Res.string.sound_sheet_speed),
                value = speedLabel,
            )
            GlassSlider(
                value = speedIndex.toFloat(),
                onValueChange = { applySpeed(it.roundToInt()) },
                valueRange = 0f..(soundSpeedStops.lastIndex).toFloat(),
                steps = soundSpeedStops.lastIndex - 1,
                colors = soundSliderColors(),
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                soundSpeedStops.forEachIndexed { index, stop ->
                    Text(
                        text = formatSpeedLabel(stop) + "×",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (index == speedIndex) FontWeight.SemiBold else FontWeight.Normal,
                        color =
                            if (index == speedIndex) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        modifier = Modifier.weight(1f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }

            // Pitch.
            SheetSectionHeader(
                label = stringResource(Res.string.sound_sheet_pitch),
                value = pitchLabel,
            )
            GlassSlider(
                value = pitchSemis.toFloat(),
                onValueChange = { newValue ->
                    pitchSemis = newValue.roundToInt().coerceIn(-6, 6)
                    applyPitch()
                },
                valueRange = -6f..6f,
                steps = 11,
                colors = soundSliderColors(),
            )
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                listOf(-6, -3, 0, 3, 6).forEach { semitone ->
                    val isCenter = semitone == 0
                    Text(
                        text = if (semitone > 0) "+$semitone" else semitone.toString(),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (isCenter) FontWeight.SemiBold else FontWeight.Normal,
                        color =
                            if (isCenter) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        modifier =
                            Modifier.offset(
                                x = maxWidth * ((semitone + 6) / 12f) - 8.dp,
                                y = 0.dp,
                            ),
                    )
                }
            }

            // Octave.
            SheetSectionHeader(label = stringResource(Res.string.sound_sheet_octave), value = null)
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .obsidianGlassCard(shape = RoundedCornerShape(50))
                        .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(
                    stringResource(Res.string.sound_sheet_lower),
                    originalLabel,
                    stringResource(Res.string.sound_sheet_higher),
                ).forEachIndexed { index, label ->
                    val selected = index == octaveIndex
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (selected) {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    } else {
                                        Color.Transparent
                                    },
                                ).clickable {
                                    octaveIndex = index
                                    applyPitch()
                                }.padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color =
                                if (selected) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                        )
                    }
                }
            }

            // Space (how much of the style is applied).
            SheetSectionHeader(
                label = stringResource(Res.string.sound_sheet_space),
                value = stringResource(Res.string.sound_sheet_space_of_style, spacePercent),
            )
            GlassSlider(
                value = spacePercent.toFloat(),
                onValueChange = { spacePercent = it.roundToInt().coerceIn(0, 100) },
                onValueChangeFinished = { selectedPreset?.let(::applyStyle) },
                valueRange = 0f..100f,
                colors = soundSliderColors(),
            )

            Spacer(Modifier.height(10.dp))
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)))
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable {
                            onDismiss()
                            onOpenSoundShape()
                        }.padding(vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(Res.string.sound_sheet_shape),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.weight(1f))
                Icon(
                    IosTabIcons.ChevronRight,
                    null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    IosTabIcons.SlidersHorizontal,
                    null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

private fun List<Float>.indexOfMinBy(selector: (Float) -> Float): Int {
    var bestIndex = 0
    var bestValue = selector(this[0])
    forEachIndexed { index, value ->
        val candidate = selector(value)
        if (candidate < bestValue) {
            bestValue = candidate
            bestIndex = index
        }
    }
    return bestIndex
}

@Composable
private fun SheetSectionHeader(
    label: String,
    value: String?,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.weight(1f))
        if (value != null) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun soundSliderColors() =
    SliderDefaults.colors(
        thumbColor = SoundAccent,
        activeTrackColor = SoundAccent,
        inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f),
        disabledThumbColor = SoundAccent,
        disabledActiveTrackColor = SoundAccent,
        disabledInactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f),
    )
