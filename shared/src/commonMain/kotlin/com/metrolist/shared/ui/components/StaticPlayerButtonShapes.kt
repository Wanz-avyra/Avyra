@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.metrolist.shared.ui.theme.Aureon
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.player.asStaticShape

internal fun ToggleButtonShapes.withStaticCorners(): ToggleButtonShapes =
    copy(
        shape = shape.asStaticShape(),
        pressedShape = pressedShape.asStaticShape(),
        checkedShape = checkedShape.asStaticShape(),
    )

/**
 * Connected-group corners that turn fully round when checked; a lone button is always round. The shapes stay
 * corner based so ToggleButton morphs between them.
 */
@Composable
internal fun playerGroupButtonShapes(
    leading: Boolean,
    trailing: Boolean,
): ToggleButtonShapes =
    when {
        leading && trailing -> {
            ButtonGroupDefaults.connectedLeadingButtonShapes(
                shape = CircleShape,
                pressedShape = CircleShape,
                checkedShape = CircleShape,
            )
        }

        leading -> {
            ButtonGroupDefaults.connectedLeadingButtonShapes()
        }

        trailing -> {
            ButtonGroupDefaults.connectedTrailingButtonShapes()
        }

        else -> {
            ButtonGroupDefaults.connectedMiddleButtonShapes()
        }
    }

/** Width of an icon-only button in a player group of the given height. */
internal fun playerGroupButtonWidth(height: Dp): Dp = height + 8.dp

/**
 * One button of the player's connected button groups (queue, lyrics, like, more and so on). Android and desktop both
 * use it so every group in the player has the same shape and tonal colours.
 */
@Composable
fun PlayerGroupToggleButton(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    leading: Boolean,
    trailing: Boolean,
    height: Dp,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    glass: Boolean = true,
    // iOS toolbar: no container at all -- plain glyph, iOS-pink when active.
    iosPlain: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val monochrome = usesAdaptiveMonochromePlayerControls()
    val colorSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val glassShape: Shape = RoundedCornerShape(50)
    val solidShape = RoundedCornerShape(14.dp)
    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary
    val containerColor by animateColorAsState(
        targetValue =
            when {
                iosPlain -> Color.Transparent
                !glass && checked -> if (monochrome) playerAccentContainerColor() else accent
                !glass -> if (monochrome) (if (adaptiveBackdropIsDark()) Color(0xFF262626) else Color(0xFFE6E6E6)) else Aureon.GlassSurfaceElevated.copy(alpha = 0.80f)
                !checked -> Color.Transparent
                monochrome -> Color.White.copy(alpha = 0.2f)
                else -> accent.copy(alpha = 0.26f)
            },
        animationSpec = colorSpec,
    )
    val contentColor by animateColorAsState(
        targetValue =
            when {
                iosPlain && checked ->
                    if (monochrome) {
                        adaptivePlayerControlContentColor()
                    } else if (Settings.shared.monochromePlayerControls) {
                        accent
                    } else {
                        Color(0xFFFF375F) // iOS system pink, Apple Music active tint
                    }

                iosPlain ->
                    if (monochrome) {
                        adaptivePlayerControlContentColor()
                    } else {
                        playerControlContentColor()
                    }

                !glass && checked -> if (monochrome) playerOnAccentContentColor() else onAccent
                !glass -> if (monochrome) adaptivePlayerControlContentColor() else MaterialTheme.colorScheme.onSurface
                !checked -> if (monochrome) adaptivePlayerControlContentColor() else Color.White
                monochrome -> adaptivePlayerControlContentColor()
                else -> accent
            },
        animationSpec = colorSpec,
    )
    // Material's shape morph extrapolates past its target, so retargeting it mid-flight when the group moves this
    // button to another position can produce negative corners and crash. A new position starts a fresh morph.
    key(leading, trailing) {
        ToggleButton(
            checked = checked,
            onCheckedChange = onCheckedChange,
            // A fixed height: the button's 40dp minimum would overflow a shorter group and be clipped by the blend layer.
            modifier = (if (glass && !iosPlain) Modifier.liquidGlass(glassShape, tintAlpha = 0.55f, blur = false) else Modifier).then(modifier.height(height)),
            enabled = enabled,
            shapes =
                if (iosPlain) {
                    ToggleButtonShapes(shape = CircleShape, pressedShape = CircleShape, checkedShape = CircleShape)
                } else if (glass) {
                    playerGroupButtonShapes(leading, trailing)
                } else {
                    playerGroupButtonShapes(leading, trailing).copy(shape = solidShape, pressedShape = RoundedCornerShape(10.dp), checkedShape = solidShape)
                },
            colors =
                ToggleButtonDefaults.colors(
                    containerColor = containerColor,
                    contentColor = contentColor,
                    checkedContainerColor = containerColor,
                    checkedContentColor = contentColor,
                ),
            contentPadding = contentPadding,
            interactionSource = interactionSource,
            content = content,
        )
    }
}
