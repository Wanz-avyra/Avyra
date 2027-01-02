/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.draw.clip
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import com.metrolist.shared.ui.icons.IosTabIcons
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.PaddingValues
import com.metrolist.shared.ui.theme.Aureon
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics

/**
 * Shared press behaviour for glass buttons: the button settles slightly under the finger and a highlight
 * sweeps across the glass, so every tap has a soft, visible response.
 */
@Composable
private fun Modifier.glassPress(source: InteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    // iOS-style press feedback (kjmin-dev/xds MotionTokens: pressScale 0.97, springFast 1400/0.9):
    // one quick critically-damped settle — no bounce, and no sweep shader pass while pressing.
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 1400f),
        label = "glassPressScale",
    )
    return this.scale(scale)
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
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val ownInteractionSource = remember { MutableInteractionSource() }
    val interactionSource = interactionSource ?: ownInteractionSource
    // CircleShape on a wide pill is an ellipse, while the glass layer normalizes
    // non-corner shapes to a stadium — mixing them leaves a doubled outline.
    val buttonShape = if (shape == CircleShape) RoundedCornerShape(50) else shape
    // Material pads the visual surface inside a 48dp minimum touch target; the glass
    // layer draws at the outer layout bounds, leaving a second shell peeking around
    // the real button. Disable the invisible padding so both layers share bounds
    // (the button content itself still enforces its 40dp minimum height).
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
        Button(
            onClick = onClick,
            modifier = modifier.glassPress(interactionSource).liquidGlassButton(shape = buttonShape, surface = Color.White.copy(alpha = 0.10f), tintAlpha = 0.55f),
            enabled = enabled,
            shape = buttonShape,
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
}

/** Secondary glass text button: smoked obsidian fill, crisp frosted rim and white label. */
@Composable
fun GlassTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(50),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val ownInteractionSource = remember { MutableInteractionSource() }
    val interactionSource = interactionSource ?: ownInteractionSource
    // See GlassButton: keep the Material shape in sync with the glass-layer stadium.
    val buttonShape = if (shape == CircleShape) RoundedCornerShape(50) else shape
    // See GlassButton: share the layout bounds with the glass layer (no 48dp inset shell).
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
        TextButton(
            onClick = onClick,
            modifier = modifier.glassPress(interactionSource).liquidGlassButton(shape = buttonShape, surface = Color.White.copy(alpha = 0.08f), tintAlpha = 0.35f),
            enabled = enabled,
            shape = buttonShape,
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
}

/** Round glass icon button for back arrows, visibility toggles and similar small actions. */
@Composable
fun GlassIconButton(
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    checked: Boolean? = null,
    onCheckedChange: ((Boolean) -> Unit)? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit,
) {
    val ownInteractionSource = remember { MutableInteractionSource() }
    val interactionSource = interactionSource ?: ownInteractionSource
    val glassModifier = modifier.glassPress(interactionSource).liquidGlassButton(shape = RoundedCornerShape(50), surface = Color.White.copy(alpha = 0.12f), tintAlpha = 0.45f)
    if (checked != null && onCheckedChange != null) {
        IconToggleButton(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = glassModifier,
            enabled = enabled,
            colors =
                IconButtonDefaults.iconToggleButtonColors(
                    contentColor = Color.White,
                    checkedContentColor = Color.White,
                ),
            interactionSource = interactionSource,
            content = content,
        )
        return
    }
    IconButton(
        onClick = onClick,
        modifier = glassModifier,
        enabled = enabled,
        colors = IconButtonDefaults.iconButtonColors(contentColor = Color.White),
        interactionSource = interactionSource,
        content = content,
    )
}

/** Toggle glass button: luminous accent tint when checked, smoked glass at rest (segmented controls, chips, player toggles). */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GlassToggleButton(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(50),
    accent: Color = MaterialTheme.colorScheme.primary,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
    // Optional Material toggle shapes. Callers that need a fixed outline (e.g. round
    // 40dp icon buttons) pass the same shape for every state so the button does not
    // morph into a squarer rect when checked/pressed and look clipped.
    toggleShapes: ToggleButtonShapes? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val ownInteractionSource = remember { MutableInteractionSource() }
    val interactionSource = interactionSource ?: ownInteractionSource
    val toggleGlassShape = if (shape == CircleShape) RoundedCornerShape(50) else shape
    // See GlassButton: no invisible 48dp touch-target inset around the visual surface.
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
        ToggleButton(
            checked = checked,
            onCheckedChange = onCheckedChange,
            shapes = toggleShapes ?: ToggleButtonDefaults.shapesFor(ToggleButtonDefaults.size),
        modifier =
            modifier
                .glassPress(interactionSource)
                .liquidGlassButton(shape = toggleGlassShape, surface = Color.White.copy(alpha = if (checked) 0.16f else 0.10f), tintAlpha = if (checked) 0.55f else 0.3f)
                .border(BorderStroke(1.dp, if (checked) accent.copy(alpha = 0.58f) else Color.White.copy(alpha = 0.22f)), toggleGlassShape),
        enabled = enabled,
        colors =
            ToggleButtonDefaults.colors(
                containerColor = Color.Transparent,
                contentColor = Color.White,
                checkedContainerColor = accent.copy(alpha = 0.18f),
                checkedContentColor = Color.White,
            ),
            contentPadding = contentPadding,
            interactionSource = interactionSource,
            content = content,
        )
    }
}

/** Glass filter chip: luminous pill when selected, smoked glass at rest. Minimum 44dp touch target. */
@Composable
fun GlassChip(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(50),
    label: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val chipShape = if (shape == CircleShape) RoundedCornerShape(50) else shape
    Row(
        modifier =
            modifier
                .heightIn(min = 44.dp)
                .glassPress(interactionSource)
                .liquidGlassButton(shape = chipShape, surface = Color.White.copy(alpha = if (selected) 0.16f else 0.10f), tintAlpha = if (selected) 0.55f else 0.3f)
                .border(BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.58f) else Color.White.copy(alpha = 0.22f)), chipShape)
                .clickable(interactionSource = interactionSource, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
                .semantics { this.selected = selected }
                .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        content = {
            CompositionLocalProvider(
                LocalContentColor provides if (enabled) Color.White else Color.White.copy(alpha = 0.4f),
            ) { label() }
        },
    )
}

/** iOS-style glass checkbox: rounded square that fills with accent + white checkmark when on, minus when indeterminate. */
@Composable
fun GlassCheckbox(
    checked: Boolean?,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val isChecked = checked == true
    val boxShape = RoundedCornerShape(8.dp)
    Box(
        modifier =
            modifier
                .size(44.dp)
                .then(
                    if (onCheckedChange != null) {
                        Modifier.toggleable(
                            value = isChecked,
                            enabled = enabled,
                            role = Role.Checkbox,
                            interactionSource = interactionSource,
                            indication = null,
                            onValueChange = onCheckedChange,
                        )
                    } else {
                        Modifier
                    },
                ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .size(26.dp)
                    .glassPress(interactionSource)
                    .liquidGlassButton(shape = boxShape, surface = Color.White.copy(alpha = if (isChecked) 0.16f else 0.10f), tintAlpha = if (isChecked) 0.55f else 0.3f)
                    .border(
                        BorderStroke(1.dp, if (isChecked) MaterialTheme.colorScheme.primary.copy(alpha = 0.58f) else Color.White.copy(alpha = 0.35f)),
                        boxShape,
                    )
                    .background(if (isChecked) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent, boxShape),
            contentAlignment = Alignment.Center,
        ) {
            when {
                checked == null ->
                    androidx.compose.material3.Icon(
                        IosTabIcons.Minus,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(15.dp),
                    )
                isChecked ->
                    androidx.compose.material3.Icon(
                        IosTabIcons.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
            }
        }
    }
}

/** iOS-style glass radio button: glass ring with a white centre dot when selected. */
@Composable
fun GlassRadioButton(
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    Box(
        modifier =
            modifier
                .size(44.dp)
                .then(
                    if (onClick != null) {
                        Modifier.selectable(
                            selected = selected,
                            enabled = enabled,
                            role = Role.RadioButton,
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = onClick,
                        )
                    } else {
                        Modifier
                    },
                ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .size(26.dp)
                    .glassPress(interactionSource)
                    .liquidGlassButton(shape = CircleShape, surface = Color.White.copy(alpha = if (selected) 0.16f else 0.10f), tintAlpha = if (selected) 0.55f else 0.3f)
                    .border(
                        BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.35f)),
                        CircleShape,
                    ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(Modifier.size(12.dp).background(Color.White, CircleShape))
            }
        }
    }
}

/** Turns any floating action button into a sleek Obsidian Liquid Glass pill with dynamic rim. */
@Composable
fun Modifier.glassFab(shape: Shape = RoundedCornerShape(50)): Modifier =
    this.liquidGlassButton(shape = shape, surface = Color.White.copy(alpha = 0.20f), tintAlpha = 0.65f)
