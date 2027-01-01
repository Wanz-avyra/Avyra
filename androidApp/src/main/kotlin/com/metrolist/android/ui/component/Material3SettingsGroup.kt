/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.update_available_title
import com.metrolist.shared.ui.components.focusOutline
import com.metrolist.shared.ui.components.liquidGlass
import com.metrolist.shared.ui.haptics.HapticEvent
import com.metrolist.shared.ui.haptics.rememberMetrolistHaptics
import com.metrolist.shared.ui.settings.settingsRowContainerColor
import com.metrolist.shared.ui.utils.segmentedGroupShape
import org.jetbrains.compose.resources.stringResource
import timber.log.Timber

@Composable
fun Material3SettingsGroup(
    title: String? = null,
    items: List<Material3SettingsItem>,
    horizontalPadding: Dp = 16.dp,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
    ) {
        title?.let {
            Row(
                modifier =
                    Modifier.padding(
                        bottom = 7.dp,
                        top = 20.dp,
                        start = horizontalPadding + 16.dp,
                        end = 24.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    // iOS grouped sections use sentence case, small regular secondary-label text.
                    text = it,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                    fontWeight = FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.semantics { heading() },
                )
            }
        }

        AnimatedContent(
            targetState = items,
            transitionSpec = {
                fadeIn(tween(300)) togetherWith fadeOut(tween(300))
            },
            label = "itemsTransition",
        ) { currentItems ->
            if (currentItems.isNotEmpty()) {
                // One opaque inset-grouped card per section, like iOS Settings: content surfaces
                // stay solid, glass is reserved for controls and navigation.
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .border(
                                0.5.dp,
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
                                RoundedCornerShape(10.dp),
                            ),
                ) {
                    currentItems.forEachIndexed { index, item ->
                        if (index > 0) {
                            HorizontalDivider(
                                // Hairline separator inset to the row text, like iOS grouped lists.
                                modifier =
                                    Modifier.padding(
                                        start =
                                            horizontalPadding +
                                                if (currentItems[index].icon != null || currentItems[index].leadingContent != null) {
                                                    57.dp
                                                } else {
                                                    16.dp
                                                },
                                    ),
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                            )
                        }
                        AnimatedVisibility(
                            visible = true,
                            enter = fadeIn(tween(300)) + expandVertically(tween(300)),
                            exit = fadeOut(tween(300)) + shrinkVertically(tween(300)),
                        ) {
                            Material3SettingsItemRow(
                                item = item,
                                isFirst = index == 0,
                                isLast = index == currentItems.lastIndex,
                                horizontalPadding = horizontalPadding,
                                flat = true,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun Material3SettingsItemRow(
    item: Material3SettingsItem,
    isFirst: Boolean = false,
    isLast: Boolean = false,
    horizontalPadding: Dp = 16.dp,
    flat: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val shape =
        if (flat) {
            // Press feedback follows the grouped card: rounded only on the section's outer corners.
            RoundedCornerShape(
                topStart = if (isFirst) 10.dp else 0.dp,
                topEnd = if (isFirst) 10.dp else 0.dp,
                bottomStart = if (isLast) 10.dp else 0.dp,
                bottomEnd = if (isLast) 10.dp else 0.dp,
            )
        } else {
            segmentedGroupShape(isFirst, isLast, isPressed, outer = 26.dp, inner = 10.dp)
        }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val hapticManager = rememberMetrolistHaptics()
    val bringIntoViewRequester = remember { BringIntoViewRequester() }

    LaunchedEffect(isFocused) {
        if (isFocused) bringIntoViewRequester.bringIntoView()
    }

    val backgroundColor by animateColorAsState(
        targetValue =
            if (flat) {
                // Inside the unified card the resting row is transparent; only the press
                // highlight lights up, so the section reads as one continuous surface.
                if (isPressed) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent
            } else {
                MaterialTheme.colorScheme.settingsRowContainerColor(isPressed)
            },
        label = "backgroundColor",
    )
    val badgeDescription = item.badgeDescription ?: stringResource(Res.string.update_available_title)

    Row(
        modifier =
            item.modifier
                .fillMaxWidth()
                .bringIntoViewRequester(bringIntoViewRequester)
                .padding(horizontal = horizontalPadding)
                .clip(shape)
                .background(color = backgroundColor)
                .then(
                    if (!flat) {
                        Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f), shape)
                    } else {
                        Modifier
                    },
                )
                .focusOutline(shape)
                .then(
                    if (item.checked != null) {
                        Modifier.toggleable(
                            value = item.checked,
                            enabled = item.enabled && item.onClick != null,
                            role = Role.Switch,
                            interactionSource = interactionSource,
                            indication = null,
                            onValueChange = {
                                hapticManager.toggle(it)
                                item.onClick?.invoke()
                            },
                        )
                    } else {
                        Modifier.clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            enabled = item.enabled && item.onClick != null,
                            onClickLabel = item.onClickLabel,
                            onClick = {
                                Timber.tag("Haptics").d("Trigger Material3SettingsGroup item click")
                                hapticManager.perform(HapticEvent.PRESS)
                                item.onClick?.invoke()
                            },
                        )
                    },
                ).semantics {
                    if (item.showBadge) {
                        stateDescription = badgeDescription
                    }
                }.padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (item.leadingContent != null) {
            item.leadingContent.invoke()
            Spacer(modifier = Modifier.width(12.dp))
        } else if (item.icon != null) {
            // iOS Settings icon tile: small solid system-color rounded square, white glyph.
            Box(
                modifier =
                    Modifier
                        .size(29.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(settingsIconTileColor(item.icon, item.iconTint, item.enabled)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    item.icon,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = if (item.enabled) 1f else 0.7f),
                    modifier = Modifier.size(17.dp),
                )
            }

            Spacer(modifier = Modifier.width(12.dp))
        }

        Column(
            modifier = Modifier.weight(1f),
        ) {
            ProvideTextStyle(
                MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Normal,
                    color =
                        if (!item.enabled) {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                ),
            ) {
                item.title()
            }
            item.description?.let { description ->
                ProvideTextStyle(
                    MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.sp,
                        color =
                            if (!item.enabled) {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                    ),
                ) {
                    description()
                }
            }
        }

        item.trailingContent?.let { trailing ->
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

/** Solid iOS system colors for settings icon tiles, keyed by SF glyph name. */
private fun settingsIconTileColor(
    icon: ImageVector?,
    tint: Color?,
    enabled: Boolean,
): Color {
    val base =
        if (tint != null && tint != Color.Unspecified) {
            tint
        } else {
            when (icon?.name?.substringAfterLast('.')) {
                "Gear", "SlidersVertical", "Lock", "LockFill" -> Color(0xFF8E8E93)
                "MusicNote", "MusicNoteList" -> Color(0xFFFA2D48)
                "Photo" -> Color(0xFF32ADE6)
                "Person", "PersonCircle", "PersonCircleFill", "Link" -> Color(0xFF0A84FF)
                "Headphones" -> Color(0xFFFF9F0A)
                "Trophy" -> Color(0xFFFFD60A)
                "Puzzle" -> Color(0xFFBF5AF2)
                "PlayFill", "Gauge", "ChartLineUp", "ChartBars" -> Color(0xFF30D158)
                "Download" -> Color(0xFF0A84FF)
                "Pencil", "Bell", "BellFill" -> Color(0xFFFF453A)
                "Moon", "MoonFill" -> Color(0xFF5E5CE6)
                "ListPlus" -> Color(0xFF64D2FF)
                "ChevronRight", "ChevronLeft", "ChevronUp", "ChevronDown" -> Color(0xFF8E8E93)
                "YouTubeMusic" -> Color(0xFFFF0000)
                "Spotify" -> Color(0xFF1DB954)
                else -> Color(0xFF0A84FF)
            }
        }
    return if (enabled) base else base.copy(alpha = 0.35f)
}

data class Material3SettingsItem(
    val icon: ImageVector? = null,
    val leadingContent: (@Composable () -> Unit)? = null,
    val title: @Composable () -> Unit,
    val description: (@Composable () -> Unit)? = null,
    val trailingContent: (@Composable () -> Unit)? = null,
    val showBadge: Boolean = false,
    val badgeDescription: String? = null,
    val isHighlighted: Boolean = false,
    val enabled: Boolean = true,
    val iconTint: Color? = null,
    val searchTitle: String? = null,
    val searchDescription: String? = null,
    val modifier: Modifier = Modifier,
    val checked: Boolean? = null,
    val onClickLabel: String? = null,
    val onClick: (() -> Unit)? = null,
)
