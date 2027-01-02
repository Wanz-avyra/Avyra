@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenuPopupPositionProvider
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MenuAnchorPosition
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.window.PopupProperties
import com.metrolist.shared.ui.navigation.LocalFloatingNavigationHaze
import com.metrolist.shared.ui.theme.currentAppearanceLocals
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.material3.DropdownMenu as MaterialDropdownMenu
import androidx.compose.material3.DropdownMenuPopup as MaterialDropdownMenuPopup

/** Opaque menu surface: the app's surfaceContainer tokens are translucent glass (white at
 * alpha 0.02-0.13), so menus drawn with them ghost through to the page text behind. A near-
 * opaque scrim over the frosted backdrop keeps items readable while the blur still softens
 * the page edges at the menu border. */
@Composable
private fun menuContainerColor(): Color =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
        Color(0xF2171A21)
    } else {
        Color(0xF5FFFFFF)
    }

@Composable
fun DropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset.Zero,
    scrollState: ScrollState = rememberScrollState(),
    properties: PopupProperties = MenuDefaults.DefaultMenuProperties,
    shape: Shape = RoundedCornerShape(20.dp),
    containerColor: Color = Color.Unspecified,
    tonalElevation: Dp = 0.dp,
    shadowElevation: Dp = MenuDefaults.ShadowElevation,
    border: BorderStroke? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val appearanceLocals = currentAppearanceLocals()
    val floatingHaze = LocalFloatingNavigationHaze.current
    val resolvedContainerColor = if (containerColor == Color.Unspecified) menuContainerColor() else containerColor
    val menuBorderColor =
        if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color(0x1FFFFFFF) else Color(0x99FFFFFF)
    MaterialDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        // No live backdrop capture for menus: the near-opaque container above makes any blur
        // behind it invisible, so capturing the page every frame (open/scroll) was pure GPU
        // cost. Clip + hairline border over the caller's modifier gives the same edge definition.
        modifier = modifier.clip(shape).border(1.dp, menuBorderColor, shape),
        offset = offset,
        scrollState = scrollState,
        properties = properties,
        shape = shape,
        containerColor = resolvedContainerColor,
        tonalElevation = tonalElevation,
        shadowElevation = shadowElevation,
        border = border,
    ) {
        CompositionLocalProvider(
            *appearanceLocals,
            LocalFloatingNavigationHaze provides floatingHaze,
        ) {
            content()
        }
    }
}

@Composable
fun DropdownMenuPopup(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    popupPositionProvider: DropdownMenuPopupPositionProvider =
        MenuDefaults.rememberDropdownMenuPopupPositionProvider(MenuAnchorPosition.Below),
    properties: PopupProperties = MenuDefaults.DefaultMenuProperties,
    content: @Composable ColumnScope.() -> Unit,
) {
    val appearanceLocals = currentAppearanceLocals()
    MaterialDropdownMenuPopup(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        // Expressive menu groups fill with translucent container tokens in this theme, so
        // page text ghosts through the items. Paint a near-opaque scrim (menu corner radius)
        // behind the group; the group's own translucent surface composites over it.
        modifier = modifier.background(menuContainerColor(), RoundedCornerShape(28.dp)),
        popupPositionProvider = popupPositionProvider,
        properties = properties,
    ) {
        CompositionLocalProvider(*appearanceLocals) { content() }
    }
}
