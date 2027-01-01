/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.draw.clip
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.PaddingValues
import com.metrolist.shared.ui.theme.Aureon
import androidx.compose.foundation.background

/**
 * Shared press behaviour for glass buttons: the button settles slightly under the finger and a highlight
 * sweeps across the glass, so every tap has a soft, visible response.
 */
@Composable
private fun Modifier.glassPress(source: InteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.955f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "glassPressScale",
    )
    val sweep = remember { Animatable(0f) }
    LaunchedEffect(pressed) {
        if (pressed) {
            sweep.snapTo(0f)
            sweep.animateTo(1f, tween(durationMillis = 620, easing = FastOutSlowInEasing))
        }
    }
    return this
        .scale(scale)
        .drawWithContent {
            drawContent()
            val x = sweep.value
            if (x > 0f && x < 1f) {
                val start = -size.width * 0.4f + size.width * 1.8f * x
                drawRect(
                    brush =
                        Brush.linearGradient(
                            0f to Color.Transparent,
                            0.5f to Color.White.copy(alpha = 0.2f),
                            1f to Color.Transparent,
                            start = Offset(start, 0f),
                            end = Offset(start + size.width * 0.42f, size.height),
                        ),
                )
            }
        }
}

/** Primary glass button: smoked obsidian fill with dynamic artwork rim and accent label. */
@Composable
fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(50),
    accent: Color = MaterialTheme.colorScheme.primary,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: InteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val ownInteractionSource = remember { MutableInteractionSource() }
    val interactionSource = interactionSource ?: ownInteractionSource
    Button(
        onClick = onClick,
        modifier = modifier.glassPress(interactionSource).liquidGlass(shape = shape, tintAlpha = 0.55f, rim = false),
        enabled = enabled,
        shape = shape,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.58f)),
        colors =
            ButtonDefaults.buttonColors(
                containerColor = accent.copy(alpha = 0.18f),
                contentColor = Color.White,
                disabledContainerColor = Color.White.copy(alpha = 0.05f),
                disabledContentColor = Color.White.copy(alpha = 0.38f),
            ),
        contentPadding = contentPadding,
        interactionSource = interactionSource,
        content = content,
    )
}

/** Secondary glass text button: smoked obsidian fill, crisp frosted rim and white label. */
@Composable
fun GlassTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(50),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: InteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val ownInteractionSource = remember { MutableInteractionSource() }
    val interactionSource = interactionSource ?: ownInteractionSource
    TextButton(
        onClick = onClick,
        modifier = modifier.glassPress(interactionSource).liquidGlass(shape = shape, tintAlpha = 0.35f, rim = false),
        enabled = enabled,
        shape = shape,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
        colors =
            ButtonDefaults.textButtonColors(
                containerColor = Color.Transparent,
                contentColor = Color.White,
                disabledContentColor = Color.White.copy(alpha = 0.4f),
            ),
        contentPadding = contentPadding,
        interactionSource = interactionSource,
        content = content,
    )
}

/** Round glass icon button for back arrows, visibility toggles and similar small actions. */
@Composable
fun GlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: InteractionSource? = null,
    content: @Composable () -> Unit,
) {
    val ownInteractionSource = remember { MutableInteractionSource() }
    val interactionSource = interactionSource ?: ownInteractionSource
    IconButton(
        onClick = onClick,
        modifier = modifier.glassPress(interactionSource).liquidGlass(shape = RoundedCornerShape(50), tintAlpha = 0.45f),
        enabled = enabled,
        colors = IconButtonDefaults.iconButtonColors(contentColor = Color.White),
        interactionSource = interactionSource,
        content = content,
    )
}

/** Turns any floating action button into a sleek Obsidian Liquid Glass pill with dynamic rim. */
@Composable
fun Modifier.glassFab(shape: Shape = RoundedCornerShape(50)): Modifier =
    this.liquidGlass(shape = shape, tintAlpha = 0.65f, shimmer = false)
