/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.navigation.LocalFloatingNavigationHaze
import com.metrolist.shared.ui.navigation.LocalNavigationBusy
import com.metrolist.shared.ui.theme.Aureon
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.HazePerformanceMode
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.hazeGlass
import dev.chrisbanes.haze.glass.OpticalSizePoint
import dev.chrisbanes.haze.glass.OpticalSizeValue

/**
 * Avyra Liquid Glass — clear glass with a real blurred, refracting backdrop.
 *
 * Uses Haze 2's `hazeGlass` over the shared `hazeSource` provided by the navigation scaffold,
 * so content behind the surface is softly diffused and optically bent near the edges while the
 * center stays clear and readable. `GlassStyle.regular` diffuses the backdrop more on larger surfaces (frosted),
 * which keeps labels legible over busy content; specular highlights trace the rim. When no Haze source is available (previews /
 * alternate layouts), a lightweight translucent approximation is used instead.
 *
 * Shape convention: capsule/pill (50%) and circle shapes are ONLY for controls — buttons, chips,
 * badges, icon buttons and the navbar selection lens. Cards, grouped lists, sheets and panels
 * keep ordinary rounded-rectangle shapes (typically 14-24dp) supplied by their callers; a card
 * must never be given a pill shape.
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape,
    tintAlpha: Float = 0.45f,
    blur: Boolean = true,
    rim: Boolean = true,
    /** True for surfaces inside the registered hazeSource content; false for overlays above it. */
    useBackdrop: Boolean = true,
    /** Dark-tinted variant (lockscreen preview chips) instead of the clear white veil. */
    dark: Boolean = false,
    /** Fixed optics overrides for large surfaces (sheets) that must stay cheap to render. */
    blurRadiusOverride: Dp? = null,
    depthOverride: Float? = null,
): Modifier {
    val hazeState = LocalFloatingNavigationHaze.current
    val accent = MaterialTheme.colorScheme.primary
    val tint =
        if (dark) {
            Color(0xFF05060A).copy(alpha = (0.06f + tintAlpha * 0.30f).coerceIn(0.08f, 0.42f))
        } else {
            // Clear liquid glass: only a faint veil -- the blurred backdrop and
            // specular rim carry the glass look, not a milky/smoked tint.
            Color.White.copy(alpha = (0.03f + tintAlpha * 0.24f).coerceIn(0.05f, 0.36f))
        }
    val glassStyle =
        remember(shape, tint, rim, blurRadiusOverride, depthOverride) {
            GlassStyle.regular
                .then {
                    when (val glassShape = shape) {
                        is RoundedCornerShape -> shape(glassShape)
                        else -> shape(RoundedCornerShape(50))
                    }
                    tint(tint)
                    optics {
                        copy(
                            blurRadius =
                                blurRadiusOverride?.let { OpticalSizeValue.Fixed(it) }
                                    ?: OpticalSizeValue.Responsive(
                                        OpticalSizePoint(64.dp, 26.dp),
                                        OpticalSizePoint(176.dp, 34.dp),
                                        OpticalSizePoint(220.dp, 36.dp),
                                    ),
                            depth =
                                depthOverride?.let { OpticalSizeValue.Fixed(it) }
                                    ?: OpticalSizeValue.Responsive(
                                        OpticalSizePoint(64.dp, 0.85f),
                                        OpticalSizePoint(176.dp, 1f),
                                        OpticalSizePoint(220.dp, 1f),
                                    ),
                        )
                    }
                    specularIntensity(if (rim) 0.85f else 0.45f)
                }
        }
    // While a page is moving (LocalNavigationBusy), the backdrop itself is translating, so
    // live refraction would re-sample the whole page every frame for an invisible gain.
    // Fall back to the cheap gradient veil for the duration of the move (see NavigationBusy).
    val navigationBusy = LocalNavigationBusy.current
    if (hazeState != null && blur && !navigationBusy) {
        val input =
            if (useBackdrop) HazeInput.Backdrop(hazeState) else HazeInput.Sources(hazeState)
        return this
            .hazeGlass(
                input = input,
                style = glassStyle,
                performanceMode = if (blurRadiusOverride != null) HazePerformanceMode.Fixed(0.25f) else null,
            )
            .border(1.dp, Color.White.copy(alpha = 0.26f), shape)
    }
    return this
        .background(
            Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.18f),
                1f to Color(0xFF05070C).copy(alpha = 0.30f),
            ),
            shape,
        )
        .clip(shape)
        .border(
            width = 1.dp,
            brush =
                Brush.linearGradient(
                    0f to Color.White.copy(alpha = 0.34f),
                    0.4f to accent.copy(alpha = 0.28f),
                    1f to Color.White.copy(alpha = 0.14f),
                ),
            shape = shape,
        )
        .glassReflection()
}

/**
 * Liquid Glass surface for cards, panels, settings rows and banners.
 * Clear glass with a soft depth blur and bright rim; body copy stays on the opaque content
 * layer above it so text remains legible over any backdrop.
 */
@Composable
fun Modifier.obsidianGlassCard(
    shape: Shape,
    accent: Color = MaterialTheme.colorScheme.primary,
    borderWidth: Dp = 1.dp,
    elevated: Boolean = false,
): Modifier {
    val hazeState = LocalFloatingNavigationHaze.current
    val tint = Color.White.copy(alpha = if (elevated) 0.17f else 0.12f)
    val glassStyle =
        remember(shape, tint, accent) {
            GlassStyle.regular
                .then {
                    when (val glassShape = shape) {
                        is RoundedCornerShape -> shape(glassShape)
                        else -> shape(RoundedCornerShape(50))
                    }
                    tint(tint)
                    optics {
                        copy(
                            blurRadius =
                                OpticalSizeValue.Responsive(
                                    OpticalSizePoint(64.dp, 18.dp),
                                    OpticalSizePoint(176.dp, 24.dp),
                                    OpticalSizePoint(220.dp, 26.dp),
                                ),
                            depth =
                                OpticalSizeValue.Responsive(
                                    OpticalSizePoint(64.dp, 0.4f),
                                    OpticalSizePoint(176.dp, 0.55f),
                                    OpticalSizePoint(220.dp, 0.55f),
                                ),
                        )
                    }
                    specularIntensity(if (elevated) 0.95f else 0.80f)
                }
        }
    val navigationBusy = LocalNavigationBusy.current
    if (hazeState != null && !navigationBusy) {
        return this.hazeGlass(
            input = HazeInput.Backdrop(hazeState),
            style = glassStyle,
            performanceMode = HazePerformanceMode.Performance,
        )
            .border(width = borderWidth, color = Color.White.copy(alpha = 0.24f), shape = shape)
    }
    val base = if (elevated) Aureon.GlassSurfaceElevated else Aureon.GlassSurface
    return this
        .clip(shape)
        .background(
            Brush.verticalGradient(
                0f to base.copy(alpha = 0.52f),
                1f to Color(0xFF07080D).copy(alpha = 0.60f),
            ),
            shape,
        )
        .border(
            width = borderWidth,
            brush =
                Brush.linearGradient(
                    0f to Color.White.copy(alpha = 0.30f),
                    0.38f to accent.copy(alpha = 0.28f),
                    0.75f to Color.White.copy(alpha = 0.10f),
                    1f to Color.White.copy(alpha = 0.18f),
                ),
            shape = shape,
        )
}

/** Opacity of menu sheets, which sit in their own window and show the dimmed page through them. */
const val GlassSheetAlpha = 0.88f

/**
 * Frosted sheet surface for sheets in their own window (Material3 modal sheets, custom
 * menu sheets): the documented Haze dialog pattern — mark the page as a haze source, then
 * blur it behind the sheet with [HazeInput.Sources] (cross-window alignment handled by
 * Haze), finished with the clear ("bening") variant of the kjmin-dev/xds glass stack
 * ([sheetGlassStyle]): no black scrim tint and only a light veil, so the blurred page or
 * artwork colors dominate the panel instead of a smoked dark tint. Without a Haze source
 * the sheet falls back to the opaque glass fallback color.
 */
@Composable
fun Modifier.frostedSheetBackdrop(shape: Shape): Modifier {
    val hazeState = LocalFloatingNavigationHaze.current
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val fallback = if (dark) Color(0xFF222228) else Color(0xFFFFFFFF)
    val borderColor = if (dark) Color(0x1FFFFFFF) else Color(0x99FFFFFF)
    if (hazeState == null || LocalNavigationBusy.current) {
        return this.clip(shape).background(fallback, shape).border(1.dp, borderColor, shape)
    }
    val style = sheetGlassStyle(dark, fallback, bening = true)
    return this
        .clip(shape)
        .hazeBlur(HazeInput.Sources(hazeState), style, performanceMode = HazePerformanceMode.Performance)
        .border(1.dp, borderColor, shape)
}

/**
 * Same-window variant of [frostedSheetBackdrop] for the morphing player/queue sheet: the
 * shared BottomSheet draws this behind its content, clipped by the morph container outline
 * and faded in with expansion progress. The scrim stays a separate full-screen layer. Uses
 * the same clear ("bening") style as separate-window sheets: no black scrim tint, light veil
 * only, so the blurred artwork behind the queue dominates the panel.
 */
@Composable
fun Modifier.sheetGlassBackdrop(blurEnabled: Boolean = true): Modifier {
    val hazeState = LocalFloatingNavigationHaze.current
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val fallback = if (dark) Color(0xFF222228) else Color(0xFFFFFFFF)
    if (hazeState == null || !blurEnabled || LocalNavigationBusy.current) {
        return this.background(fallback)
    }
    val style = sheetGlassStyle(dark, fallback, bening = true)
    return this.hazeBlur(HazeInput.Backdrop(hazeState), style, performanceMode = HazePerformanceMode.Performance)
}

/**
 * Kyant0 "Glass Bottom Sheet" tutorial recipe (kyant.gitbook.io/backdrop/tutorials/
 * glass-bottom-sheet) ported verbatim: the recorded background backdrop is drawn through
 * vibrancy -> blur(4dp) -> lens(24dp, 48dp, depth effect), finished with the tutorial's
 * translucent surface veil. Dark theme swaps the tutorial's white 0.5 veil for Kyant's
 * dark glass tint (#121212 @ 0.45, from the glass bottom bar tutorial) so saturated
 * artwork behind the sheet is muted into frosted glass instead of flooding the panel
 * orange (the Haze style's saturation-1.8 pass did exactly that on the queue sheet).
 *
 * Same-window sheets only — a separate-window modal cannot sample a backdrop recorded
 * in another window, so [frostedSheetBackdrop] keeps the Haze dialog pattern there.
 * Falls back to the opaque sheet color while the navigation busy gate is active.
 */
@Composable
fun Modifier.kyantSheetGlass(backdrop: Backdrop): Modifier {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    if (LocalNavigationBusy.current) {
        val fallback = if (dark) Color(0xFF222228) else Color(0xFFFFFFFF)
        return this.background(fallback)
    }
    return this.drawBackdrop(
        backdrop = backdrop,
        shape = { RoundedCornerShape(28.dp) },
        effects = {
            vibrancy()
            blur(4f.dp.toPx())
            lens(24f.dp.toPx(), 48f.dp.toPx(), true)
        },
        onDrawSurface = {
            drawRect(
                if (dark) Color(0xFF121212).copy(alpha = 0.45f) else Color.White.copy(alpha = 0.5f),
            )
        },
    )
}

/** kjmin-dev/xds sheet glass style, tokens verbatim: scrims `0x80000000`, blurRadius from the
 * `glass.blur` token (12), saturation 1.8, strong tint (xds tokens `0xEB222228`/`0xEBFFFFFF`, alpha lowered to ~0.52 to match
 * the reference photo translucency). */
@Composable
private fun sheetGlassStyle(dark: Boolean, fallback: Color, bening: Boolean = false): HazeBlurStyle {
    val scrim = Color(0x80000000)
    val tintStrong = if (dark) Color(0x8512141A) else Color(0x8AFFFFFF)
    // Clear veil for separate-window sheets: xds glassTint hues verbatim, alpha lowered to ~0.24
    // so the blurred backdrop colors dominate (reference-photo look) instead of a smoked tint.
    val tintBening = if (dark) Color(0x3D222228) else Color(0x3DFFFFFF)
    val highlight = if (dark) Color(0x14FFFFFF) else Color(0x80FFFFFF)
    return remember(scrim, tintStrong, tintBening, highlight, fallback, bening) {
        HazeBlurStyle {
            blurRadius((12.dp - 0.5.dp) / 0.57735f)
            noiseFactor(0f)
            backgroundColor(fallback)
            colorEffects(
                buildList {
                    // The source is in the page behind the sheet, below its scrim. The clear
                    // variant skips the black scrim tint entirely: panel body comes from the
                    // blur itself plus the light veil, never from darkening the backdrop.
                    if (!bening) add(HazeColorEffect.tint(scrim))
                    add(
                        HazeColorEffect.colorFilter(
                            ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.8f) }),
                        ),
                    )
                    add(HazeColorEffect.tint(if (bening) tintBening else tintStrong))
                    add(HazeColorEffect.tint(Brush.verticalGradient(0f to highlight, 0.5f to Color.Transparent)))
                },
            )
            fallbackColorEffect(HazeColorEffect.tint(fallback))
        }
    }
}

/**
 * Sheen for glass that cannot refract the app behind it because it lives in a separate window,
 * such as menu sheets: a soft highlight along the top edge and a thin bright rim all around.
 */
fun Modifier.glassSheetSheen(): Modifier =
    this.drawWithCache {
        val sheen = size.minDimension * 0.06f
        val sheenBrush =
            Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.12f), Color.Transparent),
                startY = 0f,
                endY = sheen,
            )
        onDrawWithContent {
            drawContent()
            drawRect(brush = sheenBrush)
        }
    }

/**
 * Glass reflection painted over the fallback panel: top catchlight, soft diagonal specular streak
 * and faint bottom bounce. Fully static (the animated sweep had zero callers and kept an
 * infinite transition alive for nothing).
 */
@Composable
private fun Modifier.glassReflection(): Modifier {
    return this.drawWithCache {
        val w = size.width
        val h = size.height
        val verticalSheen =
            Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.14f),
                0.30f to Color.White.copy(alpha = 0.03f),
                0.72f to Color.Transparent,
                1f to Color.White.copy(alpha = 0.05f),
            )
        val diagStreak =
            Brush.linearGradient(
                0f to Color.White.copy(alpha = 0.0f),
                0.10f to Color.White.copy(alpha = 0.10f),
                0.30f to Color.White.copy(alpha = 0.02f),
                0.55f to Color.Transparent,
                start = Offset(-w * 0.15f, 0f),
                end = Offset(w * 0.75f, h),
            )
        val topCatchlight =
            Brush.horizontalGradient(
                0f to Color.Transparent,
                0.2f to Color.White.copy(alpha = 0.36f),
                0.8f to Color.White.copy(alpha = 0.28f),
                1f to Color.Transparent,
            )
        val topStrokeY = 1.dp.toPx() * 0.5f
        val topStrokeW = 1.2.dp.toPx()
        val lineStart = Offset(w * 0.06f, topStrokeY)
        val lineEnd = Offset(w * 0.94f, topStrokeY)
        onDrawWithContent {
            drawContent()
            drawRect(brush = verticalSheen)
            drawRect(brush = diagStreak)
            drawLine(
                brush = topCatchlight,
                start = lineStart,
                end = lineEnd,
                strokeWidth = topStrokeW,
            )
        }
    }
}

/** Shared backdrop sampled by every glass button; registered by the navigation scaffold on its ambient layer. */
val LocalLiquidBackdrop = compositionLocalOf<LayerBackdrop?> { null }

/**
 * True iOS 26 liquid glass for controls, following Kyant0's Backdrop sample (LiquidButton):
 * vibrancy -> blur -> lens refraction over the shared backdrop, with a translucent surface
 * tint drawn above the sampled backdrop. Falls back to the Haze-based [liquidGlass] when no
 * backdrop is provided (overlays outside the scaffold, previews and tests).
 *
 * The lens shader only supports corner-based shapes, so non-corner shapes (circles, custom
 * shapes) are normalized to a capsule, which is visually identical for controls.
 */
@Composable
fun Modifier.liquidGlassButton(
    shape: Shape,
    surface: Color,
    tintAlpha: Float = 0.45f,
    /**
     * Lens refraction is a per-pixel runtime shader: costly on every button and it makes a
     * doubled/ghosted rim over bright backdrops, so flat blur is the default; opt in per call.
     */
    useLens: Boolean = false,
): Modifier {
    val backdrop = LocalLiquidBackdrop.current
    // One normalized shape for every layer: CircleShape on a wide pill is an ellipse,
    // while the glass layers use the stadium — mixing them draws a second offset
    // outline. Normalizing here fixes the backdrop path and the fallback alike.
    val glassShape = (shape as? CornerBasedShape) ?: RoundedCornerShape(50)
    if (backdrop != null && !LocalNavigationBusy.current) {
        return this.drawBackdrop(
            backdrop = backdrop,
            shape = { glassShape },
            effects = {
                vibrancy()
                // Frosted/diffuse glass: heavier blur than the stock sample's clear 2dp.
                blur(10f.dp.toPx())
                if (useLens) lens(12f.dp.toPx(), 24f.dp.toPx())
            },
            // No default drop shadow: Kyant's draws a second pill offset 4dp behind
            // every control — the "doubled button" ghost. The rim highlight stays.
            shadow = null,
            onDrawSurface = { drawRect(surface) },
        )
    }
    return this.liquidGlass(shape = glassShape, tintAlpha = tintAlpha, rim = false, depthOverride = 0f)
}
