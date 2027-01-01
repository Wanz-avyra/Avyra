/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.settings

import androidx.compose.runtime.Composable
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.dynamic_island
import com.metrolist.shared.generated.resources.dynamic_island_appearance
import com.metrolist.shared.generated.resources.dynamic_island_description
import com.metrolist.shared.generated.resources.dynamic_island_group_general
import com.metrolist.shared.generated.resources.dynamic_island_corner_radius
import com.metrolist.shared.generated.resources.dynamic_island_opacity
import com.metrolist.shared.generated.resources.dynamic_island_style
import com.metrolist.shared.generated.resources.dynamic_island_style_artwork
import com.metrolist.shared.generated.resources.dynamic_island_style_glass
import com.metrolist.shared.generated.resources.dynamic_island_style_ios
import com.metrolist.shared.generated.resources.dynamic_island_style_matte
import com.metrolist.shared.generated.resources.dynamic_island_style_sunset
import com.metrolist.shared.generated.resources.dynamic_island_page_subtitle
import com.metrolist.shared.generated.resources.dynamic_island_position
import com.metrolist.shared.generated.resources.dynamic_island_position_camera
import com.metrolist.shared.generated.resources.dynamic_island_position_camera_always
import com.metrolist.shared.generated.resources.dynamic_island_position_description
import com.metrolist.shared.generated.resources.dynamic_island_position_top_center
import com.metrolist.shared.generated.resources.dynamic_island_preview
import com.metrolist.shared.generated.resources.dynamic_island_preview_description
import com.metrolist.shared.generated.resources.dynamic_island_show_lyrics
import com.metrolist.shared.generated.resources.dynamic_island_effects
import com.metrolist.shared.generated.resources.dynamic_island_effect_enabled
import com.metrolist.shared.generated.resources.dynamic_island_effect_description
import com.metrolist.shared.generated.resources.dynamic_island_effect_style
import com.metrolist.shared.generated.resources.dynamic_island_effect_glow
import com.metrolist.shared.generated.resources.dynamic_island_effect_rim
import com.metrolist.shared.generated.resources.dynamic_island_effect_sparkles
import com.metrolist.shared.generated.resources.dynamic_island_effect_rings
import com.metrolist.shared.generated.resources.dynamic_island_effect_color
import com.metrolist.shared.generated.resources.dynamic_island_effect_color_artwork
import com.metrolist.shared.generated.resources.dynamic_island_effect_color_peach
import com.metrolist.shared.generated.resources.dynamic_island_effect_color_cyan
import com.metrolist.shared.generated.resources.dynamic_island_effect_color_violet
import com.metrolist.shared.generated.resources.dynamic_island_effect_color_pink
import com.metrolist.shared.generated.resources.dynamic_island_effect_color_gold
import com.metrolist.shared.generated.resources.dynamic_island_effect_color_rainbow
import com.metrolist.shared.generated.resources.dynamic_island_effect_intensity
import com.metrolist.shared.generated.resources.dynamic_island_effect_reach
import com.metrolist.shared.generated.resources.dynamic_island_effect_pulse
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt
import com.metrolist.shared.ui.icons.IosTabIcons

/** Dedicated Dynamic Island page: master switch, live position preview, and pill appearance. */
@Composable
internal fun SettingsUiRegistryBuilder.registerDynamicIslandSettings() {
    val settings = Settings.shared
    val styleChoices =
        listOf(
            SettingsChoice("0", stringResource(Res.string.dynamic_island_style_ios)),
            SettingsChoice("1", stringResource(Res.string.dynamic_island_style_glass)),
            SettingsChoice("2", stringResource(Res.string.dynamic_island_style_artwork)),
            SettingsChoice("3", stringResource(Res.string.dynamic_island_style_sunset)),
            SettingsChoice("4", stringResource(Res.string.dynamic_island_style_matte)),
        )
    val effectStyleChoices =
        listOf(
            SettingsChoice("0", stringResource(Res.string.dynamic_island_effect_glow)),
            SettingsChoice("1", stringResource(Res.string.dynamic_island_effect_rim)),
            SettingsChoice("2", stringResource(Res.string.dynamic_island_effect_sparkles)),
            SettingsChoice("3", stringResource(Res.string.dynamic_island_effect_rings)),
        )
    val positionChoices =
        listOf(
            SettingsChoice("0", stringResource(Res.string.dynamic_island_position_camera)),
            SettingsChoice("1", stringResource(Res.string.dynamic_island_position_top_center)),
            SettingsChoice("2", stringResource(Res.string.dynamic_island_position_camera_always)),
        )
    val effectColorChoices =
        listOf(
            SettingsChoice("0", stringResource(Res.string.dynamic_island_effect_color_artwork)),
            SettingsChoice("1", stringResource(Res.string.dynamic_island_effect_color_peach)),
            SettingsChoice("2", stringResource(Res.string.dynamic_island_effect_color_cyan)),
            SettingsChoice("3", stringResource(Res.string.dynamic_island_effect_color_violet)),
            SettingsChoice("4", stringResource(Res.string.dynamic_island_effect_color_pink)),
            SettingsChoice("5", stringResource(Res.string.dynamic_island_effect_color_gold)),
            SettingsChoice("6", stringResource(Res.string.dynamic_island_effect_color_rainbow)),
        )
    page(
        id = SettingsPageId.DYNAMIC_ISLAND,
        title = stringResource(Res.string.dynamic_island),
        subtitle = stringResource(Res.string.dynamic_island_page_subtitle),
        icon = IosTabIcons.Phone,
        tone = SettingsTone.PURPLE,
        searchTerms = listOf("dynamic island", "pill", "float", "overlay"),
    ) {
        group(
            id = "dynamicIslandGeneral",
            title = stringResource(Res.string.dynamic_island_group_general),
        ) {
            switch(
                id = "dynamicIsland",
                title = stringResource(Res.string.dynamic_island),
                description = stringResource(Res.string.dynamic_island_description),
                checked = settings.dynamicIsland,
            ) {
                settings.dynamicIsland = it
            }
            custom(
                id = "dynamicIslandPreview",
                title = stringResource(Res.string.dynamic_island_preview),
                description = stringResource(Res.string.dynamic_island_preview_description),
            ) { onSettingValueChanged ->
                DynamicIslandPreviewSetting(onSettingValueChanged)
            }
            choice(
                id = "dynamicIslandPositionMode",
                title = stringResource(Res.string.dynamic_island_position),
                description = stringResource(Res.string.dynamic_island_position_description),
                valueLabel =
                    positionChoices.firstOrNull {
                        it.id == settings.dynamicIslandPositionMode.toString()
                    }?.label,
                choices = positionChoices,
                selectedChoiceId = settings.dynamicIslandPositionMode.toString(),
                enabled = settings.dynamicIsland,
            ) {
                // Re-syncs the overlay from the settings change hook: the pill glides
                // to its new anchor (auto / fixed top centre / always at the camera cutout) right away.
                settings.dynamicIslandPositionMode = it.toIntOrNull() ?: 0
            }
        }
        group(
            id = "dynamicIslandAppearance",
            title = stringResource(Res.string.dynamic_island_appearance),
        ) {
            choice(
                id = "dynamicIslandStyle",
                title = stringResource(Res.string.dynamic_island_style),
                valueLabel =
                    styleChoices.firstOrNull { it.id == settings.dynamicIslandStyle.toString() }?.label,
                choices = styleChoices,
                selectedChoiceId = settings.dynamicIslandStyle.toString(),
                enabled = settings.dynamicIsland,
            ) {
                settings.dynamicIslandStyle = it.toIntOrNull() ?: 0
            }
            slider(
                id = "dynamicIslandOpacity",
                title = stringResource(Res.string.dynamic_island_opacity),
                valueLabel = "${settings.dynamicIslandOpacity}%",
                value = settings.dynamicIslandOpacity.toFloat(),
                range = 40f..100f,
                steps = 12,
                enabled = settings.dynamicIsland,
                valueFormatter = { "${it.roundToInt()}%" },
            ) {
                settings.dynamicIslandOpacity = it.roundToInt()
            }
            slider(
                id = "dynamicIslandCorner",
                title = stringResource(Res.string.dynamic_island_corner_radius),
                valueLabel = "${settings.dynamicIslandCornerDp} dp",
                value = settings.dynamicIslandCornerDp.toFloat(),
                range = 12f..36f,
                steps = 12,
                enabled = settings.dynamicIsland && settings.dynamicIslandStyle != 0,
                valueFormatter = { "${it.roundToInt()} dp" },
            ) {
                settings.dynamicIslandCornerDp = it.roundToInt()
            }
            switch(
                id = "dynamicIslandShowLyrics",
                title = stringResource(Res.string.dynamic_island_show_lyrics),
                checked = settings.dynamicIslandShowLyrics,
                enabled = settings.dynamicIsland,
            ) {
                settings.dynamicIslandShowLyrics = it
            }
        }
        group(
            id = "dynamicIslandEffects",
            title = stringResource(Res.string.dynamic_island_effects),
        ) {
            switch(
                id = "dynamicIslandEffectEnabled",
                title = stringResource(Res.string.dynamic_island_effect_enabled),
                description = stringResource(Res.string.dynamic_island_effect_description),
                checked = settings.dynamicIslandEffectEnabled,
                enabled = settings.dynamicIsland,
            ) {
                settings.dynamicIslandEffectEnabled = it
            }
            choice(
                id = "dynamicIslandEffectStyle",
                title = stringResource(Res.string.dynamic_island_effect_style),
                valueLabel =
                    effectStyleChoices.firstOrNull {
                        it.id == settings.dynamicIslandEffectStyle.toString()
                    }?.label,
                choices = effectStyleChoices,
                selectedChoiceId = settings.dynamicIslandEffectStyle.toString(),
                enabled = settings.dynamicIsland && settings.dynamicIslandEffectEnabled,
            ) {
                settings.dynamicIslandEffectStyle = it.toIntOrNull() ?: 0
            }
            choice(
                id = "dynamicIslandEffectColor",
                title = stringResource(Res.string.dynamic_island_effect_color),
                valueLabel =
                    effectColorChoices.firstOrNull {
                        it.id == settings.dynamicIslandEffectColor.toString()
                    }?.label,
                choices = effectColorChoices,
                selectedChoiceId = settings.dynamicIslandEffectColor.toString(),
                enabled = settings.dynamicIsland && settings.dynamicIslandEffectEnabled,
            ) {
                settings.dynamicIslandEffectColor = it.toIntOrNull() ?: 0
            }
            slider(
                id = "dynamicIslandEffectIntensity",
                title = stringResource(Res.string.dynamic_island_effect_intensity),
                valueLabel = "${settings.dynamicIslandEffectIntensity}%",
                value = settings.dynamicIslandEffectIntensity.toFloat(),
                range = 0f..100f,
                steps = 19,
                enabled = settings.dynamicIsland && settings.dynamicIslandEffectEnabled,
                valueFormatter = { "${it.roundToInt()}%" },
            ) {
                settings.dynamicIslandEffectIntensity = it.roundToInt()
            }
            slider(
                id = "dynamicIslandEffectReach",
                title = stringResource(Res.string.dynamic_island_effect_reach),
                valueLabel = "${settings.dynamicIslandEffectReachDp} dp",
                value = settings.dynamicIslandEffectReachDp.toFloat(),
                range = 4f..32f,
                steps = 13,
                enabled = settings.dynamicIsland && settings.dynamicIslandEffectEnabled,
                valueFormatter = { "${it.roundToInt()} dp" },
            ) {
                settings.dynamicIslandEffectReachDp = it.roundToInt()
            }
            switch(
                id = "dynamicIslandEffectPulse",
                title = stringResource(Res.string.dynamic_island_effect_pulse),
                checked = settings.dynamicIslandEffectPulse,
                enabled = settings.dynamicIsland && settings.dynamicIslandEffectEnabled,
            ) {
                settings.dynamicIslandEffectPulse = it
            }
        }
    }
}
