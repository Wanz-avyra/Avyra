/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.haptics.rememberMetrolistHaptics

/**
 * iOS-style Liquid Glass switch: 52×32dp pill track with a spring-animated white thumb,
 * emerald-green when on and neutral graphite when off. Used across all settings pages.
 *
 * When [onCheckedChange] is null the switch is display-only: no toggle gesture is attached,
 * so taps on the pill fall through to the enclosing toggleable/clickable row (the settings
 * rows pass null and handle the toggle themselves). Attaching a gesture with a null callback
 * would swallow those taps and make the switch itself a dead spot.
 */
@Composable
fun ExpressiveSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val haptics = rememberMetrolistHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val springSpec = spring<Float>(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium)
    val trackColor by
        animateColorAsState(
            targetValue = if (checked) Color(0xFF30D158) else Color(0xFF3A3A3C),
            animationSpec = spring(),
            label = "iosSwitchTrack",
        )
    val thumbProgress by
        androidx.compose.animation.core.animateFloatAsState(
            targetValue = if (checked) 1f else 0f,
            animationSpec = springSpec,
            label = "iosSwitchThumb",
        )
    Box(
        modifier =
            modifier
                .size(width = 52.dp, height = 32.dp)
                .background(trackColor, CircleShape)
                .then(
                    if (onCheckedChange != null) {
                        Modifier.toggleable(
                            value = checked,
                            enabled = enabled,
                            role = Role.Switch,
                            interactionSource = interactionSource,
                            indication = null,
                            onValueChange = { value ->
                                haptics.toggle(value)
                                onCheckedChange?.invoke(value)
                            },
                        )
                    } else {
                        Modifier
                    },
                ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier =
                Modifier
                    .size(28.dp)
                    .graphicsLayer { translationX = thumbProgress * 20.dp.toPx() }
                    .shadow(
                        2.dp,
                        CircleShape,
                        ambientColor = Color.Black.copy(alpha = 0.28f),
                        spotColor = Color.Black.copy(alpha = 0.18f),
                    ).background(Color.White, CircleShape),
        )
    }
}
