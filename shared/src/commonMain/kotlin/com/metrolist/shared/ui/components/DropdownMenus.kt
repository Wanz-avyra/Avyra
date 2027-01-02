@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.DropdownMenuPopupPositionProvider
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MenuAnchorPosition
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.window.PopupProperties
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.metrolist.shared.ui.navigation.LocalFloatingNavBackdrop
import com.metrolist.shared.ui.navigation.LocalFloatingNavBackdropOrigin
import com.metrolist.shared.ui.navigation.LocalFloatingNavigationHaze
import com.metrolist.shared.ui.navigation.LocalNavigationBusy
import com.metrolist.shared.ui.theme.currentAppearanceLocals
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.material3.DropdownMenu as MaterialDropdownMenu
import androidx.compose.material3.DropdownMenuPopup as MaterialDropdownMenuPopup

/** Opaque menu surface, kept as the no-backdrop fallback: the app's surfaceContainer tokens
 * are translucent glass (white at alpha 0.02-0.13), so menus drawn with them alone ghost
 * through to the page text behind. With a recorded page backdrop the glass panel below
 * replaces this; without one (previews, busy navigation) this near-opaque scrim keeps
 * items readable. */
@Composable
private fun menuContainerColor(): Color =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
        Color(0xF2171A21)
    } else {
        Color(0xF5FFFFFF)
    }

/**
 * Cross-popup page backdrop for menu glass, ported from Compose HIG's
 * `rememberCupertinoDialogBackdrop` + `backdropTransform` (Apache-2.0,
 * ienground/compose-hig, built on Kyant0's Backdrop library): a stock [LayerBackdrop]
 * only offsets correctly inside the recorded node's own layout tree, but menus live in
 * a Popup outside it. This wrapper draws the recorded page layer through a
 * screen-coordinate matrix, so the glass samples exactly the page area behind the
 * popup wherever it opened. Null outside the scaffold (no recorded page/origin).
 * The menu glass passes no layerBlock, so none is forwarded (same as the source).
 */
@Composable
private fun rememberPopupPageBackdrop(): Backdrop? {
    val backdrop = LocalFloatingNavBackdrop.current ?: return null
    val source = LocalFloatingNavBackdropOrigin.current ?: return null
    return remember(backdrop, source) {
        object : Backdrop {
            override val isCoordinatesDependent: Boolean = true

            override fun DrawScope.drawBackdrop(
                density: Density,
                coordinates: LayoutCoordinates?,
                layerBlock: (GraphicsLayerScope.() -> Unit)?,
            ) {
                val origin = source.value ?: return
                val target = coordinates ?: return
                if (!origin.isAttached || !target.isAttached) return
                val zero = target.screenToLocal(origin.localToScreen(Offset.Zero))
                val xAxis = target.screenToLocal(origin.localToScreen(Offset(1f, 0f))) - zero
                val yAxis = target.screenToLocal(origin.localToScreen(Offset(0f, 1f))) - zero
                if (!zero.x.isFinite() || !zero.y.isFinite()) return
                val matrix = Matrix().apply {
                    this[0, 0] = xAxis.x
                    this[0, 1] = xAxis.y
                    this[1, 0] = yAxis.x
                    this[1, 1] = yAxis.y
                    this[3, 0] = zero.x
                    this[3, 1] = zero.y
                }
                withTransform({ transform(matrix) }) {
                    drawLayer(backdrop.graphicsLayer)
                }
            }
        }
    }
}

/**
 * Liquid-glass panel for menus, following Compose HIG's CupertinoDropdownMenu glass
 * recipe on Kyant Backdrop (Apache-2.0): saturation 1.2 -> blur 30dp -> lens 6/10dp
 * (both clamped to the menu size, lens only for corner-based shapes), finished with a
 * translucent panel veil. The strong blur is what keeps small menu text readable over
 * a live page — whatever sits behind the menu dissolves into color, iOS-menu style —
 * while the veil carries Avyra's dark menu tone. No backdrop shadow: the menu
 * Surface/group already casts its elevation shadow. Falls back to the near-opaque
 * [menuContainerColor] scrim when no page backdrop is recorded or navigation is busy.
 */
@Composable
private fun Modifier.kyantMenuGlass(shape: Shape): Modifier {
    val backdrop = rememberPopupPageBackdrop()
    if (backdrop == null || LocalNavigationBusy.current) {
        return this.background(menuContainerColor(), shape)
    }
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val veil = if (dark) Color(0xFF171A21).copy(alpha = 0.78f) else Color.White.copy(alpha = 0.82f)
    return this.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            colorControls(saturation = 1.2f)
            blur(30f.dp.toPx())
            if (shape is CornerBasedShape) {
                lens(
                    6f.dp.toPx().coerceAtMost(size.minDimension / 4f),
                    10f.dp.toPx().coerceAtMost(size.minDimension / 2f),
                )
            }
        },
        shadow = null,
        onDrawSurface = { drawRect(veil) },
    )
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
    val menuBorderColor =
        if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color(0x1FFFFFFF) else Color(0x99FFFFFF)
    // Liquid glass by default: transparent menu Surface (its elevation shadow still
    // renders) with the Kyant glass panel on the content column, so the blurred page
    // shows through behind the items. An explicit caller containerColor keeps the
    // previous opaque-surface behavior untouched.
    val useGlass = containerColor == Color.Unspecified
    MaterialDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier =
            if (useGlass) {
                modifier.clip(shape).kyantMenuGlass(shape).border(1.dp, menuBorderColor, shape)
            } else {
                modifier.clip(shape).border(1.dp, menuBorderColor, shape)
            },
        offset = offset,
        scrollState = scrollState,
        properties = properties,
        shape = shape,
        containerColor = if (useGlass) Color.Transparent else containerColor,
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
        // Expressive menu groups fill with translucent container tokens in this theme;
        // the Kyant glass panel behind the group blurs the page and veils it, so page
        // text dissolves into color instead of ghosting through the items, while the
        // group's own translucent surface composites over the glass.
        modifier = modifier.kyantMenuGlass(RoundedCornerShape(28.dp)),
        popupPositionProvider = popupPositionProvider,
        properties = properties,
    ) {
        CompositionLocalProvider(*appearanceLocals) { content() }
    }
}
