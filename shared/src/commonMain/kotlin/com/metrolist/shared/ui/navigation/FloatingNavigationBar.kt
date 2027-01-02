@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ShortNavigationBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.metrolist.shared.ui.components.focusOutline
import com.metrolist.shared.ui.components.liquidGlass
import com.metrolist.shared.ui.navigation.glassbar.DampedDragAnimation
import com.metrolist.shared.ui.navigation.glassbar.InteractiveHighlight
import dev.chrisbanes.haze.HazeState
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

val LocalFloatingNavBar = compositionLocalOf { false }

/**
 * Page backdrop (content behind the floating bar) recorded by the scaffold for the
 * full Kyant-style pill below: the panel and the lens sample and refract this layer,
 * exactly like the `backdrop` argument of Kyant0's `LiquidBottomTabs` sample.
 * Null in previews/tests falls back to an empty backdrop (flat tinted capsule).
 */
internal val LocalFloatingNavBackdrop = compositionLocalOf<LayerBackdrop?> { null }

/**
 * Screen-space origin of the box recorded into [LocalFloatingNavBackdrop], published by
 * the scaffold. Surfaces living in a Popup (dropdown menus) sit outside the recorded
 * node's layout tree, so the stock LayerBackdrop offset math cannot place the recorded
 * layer under them; popup glass remaps the layer through screen coordinates instead
 * (Compose HIG `rememberCupertinoDialogBackdrop` pattern). Null outside the scaffold.
 */
internal val LocalFloatingNavBackdropOrigin =
    compositionLocalOf<MutableState<LayoutCoordinates?>?> { null }

// The scaffold still provides the Haze source for glass surfaces in content and for the
// separate search circle; only the pill tray/lens moved to the Backdrop library.
val LocalFloatingNavigationHaze = compositionLocalOf<HazeState?> { null }

@Composable
@Suppress("UNUSED_PARAMETER")
fun FloatingNavScrollEffect(listState: LazyListState) {
    // Scroll-linked navigation shrinking is intentionally disabled. Keeping this as a no-op
    // preserves the existing call sites without collecting scroll snapshots or starting animations.
}

@Composable
@Suppress("UNUSED_PARAMETER")
fun FloatingNavScrollEffect(gridState: LazyGridState) {
    // Grid scrolling uses the same fixed navigation bar behavior as list scrolling.
}

// One wide pill with icon items; the lens wraps the whole item (icon). The bar stays low
// and close to the screen edges, with room for the lens to expand on interaction.
internal val FloatingBarHeight = 52.dp

/** Compact floating width like the reference pill: the bar no longer stretches edge-to-edge. */
internal val FloatingBarMaxWidth = 320.dp

/** Horizontal padding the bar row leaves on both sides, outside the pill itself. */
internal val FloatingBarOuterPadding = 24.dp

private val FloatingLensHeight = 44.dp
private val FloatingBarShape = androidx.compose.foundation.shape.RoundedCornerShape(percent = 50)
private val FloatingLensShape = androidx.compose.foundation.shape.RoundedCornerShape(percent = 50)

/**
 * Scale applied to tab content inside the hidden backdrop copy. Provided only around the
 * hidden row (1f -> 1.2f while pressed), so the lens refracts a magnified copy of the icons —
 * ported from Kyant0's `LiquidBottomTab` (`LocalLiquidBottomTabScale`).
 */
internal val LocalLiquidBottomTabScale = staticCompositionLocalOf { { 1f } }

@Composable
internal fun <T> FloatingNavigation(
    items: List<AdaptiveNavigationItem<T>>,
    selectedKey: T?,
    onSelect: (T) -> Unit,
    navigationVisible: Boolean,
    separateKey: T?,
    itemModifier: @Composable (T) -> Modifier,
    onBarHeightChanged: (Dp) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    // Snap like the classic bar: animating the size clips the pill and moves the mini player every frame.
    if (navigationVisible) {
        FloatingNavigationBar(
            items = items,
            selectedKey = selectedKey,
            onSelect = onSelect,
            separateKey = separateKey,
            itemModifier = itemModifier,
            modifier =
                modifier.onSizeChanged { size ->
                    onBarHeightChanged(with(density) { size.height.toDp() })
                },
        )
    }
}

@Composable
private fun <T> FloatingNavigationBar(
    items: List<AdaptiveNavigationItem<T>>,
    selectedKey: T?,
    onSelect: (T) -> Unit,
    separateKey: T?,
    itemModifier: @Composable (T) -> Modifier,
    modifier: Modifier = Modifier,
) {
    val pillItems = items.filter { it.key != separateKey }
    val separateItem = items.firstOrNull { it.key == separateKey }

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .widthIn(max = FloatingBarMaxWidth)
                .windowInsetsPadding(ShortNavigationBarDefaults.windowInsets)
                .padding(
                    start = FloatingBarOuterPadding,
                    end = FloatingBarOuterPadding,
                    top = 4.dp,
                    bottom = 4.dp,
                ),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LiquidGlassNavigationPill(
            items = pillItems,
            selectedKey = selectedKey,
            onSelect = onSelect,
            itemModifier = itemModifier,
            modifier = Modifier.weight(1f),
        )

        if (separateItem != null) {
            val selected = separateItem.key == selectedKey
            val content =
                if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            val separateInteraction =
                remember { MutableInteractionSource() }
            val separatePressed by separateInteraction.collectIsPressedAsState()
            val separateScale by animateFloatAsState(
                targetValue = if (separatePressed) 0.90f else 1f,
                animationSpec = spring(dampingRatio = 0.86f, stiffness = 1000f),
                label = "separateTabPress",
            )
            Box(
                modifier =
                    Modifier
                        .size(FloatingBarHeight)
                        .then(itemModifier(separateItem.key))
                        // Clear liquid-glass circle matching the tray; brightens
                        // slightly when it is the selected tab.
                        .clip(FloatingBarShape)
                        .liquidGlass(
                            shape = FloatingBarShape,
                            tintAlpha = if (selected) 0.4f else 0.24f,
                        )
                        .graphicsLayer {
                            scaleX = separateScale
                            scaleY = separateScale
                        }
                        .clickable(
                            interactionSource = separateInteraction,
                            onClick = { onSelect(separateItem.key) },
                        ),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Box(
                        modifier =
                            Modifier
                                .matchParentSize()
                                .border(
                                    1.2.dp,
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                                    FloatingBarShape,
                                ),
                    )
                }
                Icon(
                    imageVector = if (selected) separateItem.selectedIcon else separateItem.icon,
                    contentDescription = separateItem.label,
                    tint = content,
                )
            }
        }
    }
}

// The pill is a full port of Kyant0/AndroidLiquidGlass's `LiquidBottomTabs` sample
// (Apache-2.0; see ui/navigation/glassbar for the ported utils), adapted only where
// Avyra's shell differs: selection is key-driven instead of index-driven, tabs are
// icon-only items, the hidden copy is tinted with the theme's on-surface color instead
// of the sample's blue accent, the separate search circle stays outside the pill, and
// metrics keep Avyra's 52dp bar / 44dp lens (lens radii scaled by the same ratio).
// Structure, springs, gesture inspector and shader parameters are the source's:
//  1. glass panel — drawBackdrop(page): vibrancy -> blur -> lens, swells while pressed;
//  2. hidden copy of the tabs recorded into its own backdrop, icons scaled to 1.2x and
//     tinted, so the lens magnifies the tab it covers;
//  3. the lens — drawBackdrop(page + hidden copy) with chromatic lens refraction,
//     highlight/shadow/inner-shadow by press progress and velocity stretch in the layer.
@Composable
private fun <T> LiquidGlassNavigationPill(
    items: List<AdaptiveNavigationItem<T>>,
    selectedKey: T?,
    onSelect: (T) -> Unit,
    itemModifier: @Composable (T) -> Modifier,
    modifier: Modifier = Modifier,
) {
    val pageBackdrop: Backdrop = LocalFloatingNavBackdrop.current ?: emptyBackdrop()
    val isLightTheme = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val containerColor =
        if (isLightTheme) Color(0xFFFAFAFA).copy(0.4f) else Color(0xFF121212).copy(0.4f)
    val tintColor = MaterialTheme.colorScheme.onSurface
    val tabsCount = items.size.coerceAtLeast(1)

    val tabsBackdrop = rememberLayerBackdrop()
    val combinedBackdrop = rememberCombinedBackdrop(pageBackdrop, tabsBackdrop)

    BoxWithConstraints(
        modifier,
        contentAlignment = Alignment.CenterStart,
    ) {
        val density = LocalDensity.current
        val tabWidth = with(density) {
            (constraints.maxWidth.toFloat() - 8f.dp.toPx()) / tabsCount
        }

        val offsetAnimation = remember { Animatable(0f) }
        val panelOffset by remember(density) {
            derivedStateOf {
                val fraction = (offsetAnimation.value / constraints.maxWidth).fastCoerceIn(-1f, 1f)
                with(density) {
                    4f.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction))
                }
            }
        }

        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val animationScope = rememberCoroutineScope()
        var currentIndex by remember {
            mutableIntStateOf(items.indexOfFirst { it.key == selectedKey }.coerceAtLeast(0))
        }
        // Latest-value reads for the long-lived gesture callbacks below. The Kyant sample
        // captures first-composition values (its bar never resizes); Avyra's pill width and
        // item count change when the separate search circle toggles, so read current values.
        val latestTabWidth by rememberUpdatedState(tabWidth)
        val latestTabsCount by rememberUpdatedState(tabsCount)
        val latestIsLtr by rememberUpdatedState(isLtr)
        val latestItems by rememberUpdatedState(items)
        val latestOnSelect by rememberUpdatedState(onSelect)

        val dampedDragAnimation = remember(animationScope, tabsCount) {
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = currentIndex.toFloat(),
                valueRange = 0f..(tabsCount - 1).toFloat(),
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 78f / 56f,
                onDragStarted = {},
                onDragStopped = {
                    val targetIndex = targetValue.fastRoundToInt().fastCoerceIn(0, latestTabsCount - 1)
                    currentIndex = targetIndex
                    animateToValue(targetIndex.toFloat())
                    animationScope.launch {
                        offsetAnimation.animateTo(
                            0f,
                            spring(1f, 300f, 0.5f)
                        )
                    }
                },
                onDrag = { _, dragAmount ->
                    updateValue(
                        (targetValue + dragAmount.x / latestTabWidth * if (latestIsLtr) 1f else -1f)
                            .fastCoerceIn(0f, (latestTabsCount - 1).toFloat())
                    )
                    animationScope.launch {
                        offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x)
                    }
                }
            )
        }

        // External selection (taps, deep links, page swipes) drives the internal index;
        // the effect below then glides the lens and reports the selection back, exactly
        // like the sample's selectedTabIndex snapshotFlow pair.
        var indexSyncedExternally by remember { mutableStateOf(false) }
        LaunchedEffect(selectedKey, items) {
            val index = items.indexOfFirst { it.key == selectedKey }
            if (index >= 0 && index != currentIndex) {
                indexSyncedExternally = true
                currentIndex = index
            }
        }
        LaunchedEffect(dampedDragAnimation) {
            snapshotFlow { currentIndex }
                .drop(1)
                .collectLatest { index ->
                    dampedDragAnimation.animateToValue(index.toFloat())
                    if (indexSyncedExternally) {
                        // The Kyant sample reports every index change back, but Avyra's
                        // onSelect is navigate() (pop-to-root on reselect, scroll-to-top).
                        // Externally synced changes already navigated (tab tap, back-stack
                        // return), so they must only glide the lens, never re-navigate.
                        indexSyncedExternally = false
                    } else {
                        latestItems.getOrNull(index)?.let { latestOnSelect(it.key) }
                    }
                }
        }

        val interactiveHighlight = remember(animationScope) {
            InteractiveHighlight(
                animationScope = animationScope,
                position = { size, _ ->
                    Offset(
                        if (latestIsLtr) (dampedDragAnimation.value + 0.5f) * latestTabWidth + panelOffset
                        else size.width - (dampedDragAnimation.value + 0.5f) * latestTabWidth + panelOffset,
                        size.height / 2f
                    )
                }
            )
        }

        val tabContent: @Composable RowScope.() -> Unit = {
            items.forEachIndexed { index, item ->
                FloatingNavigationItem(
                    item = item,
                    selected = index == currentIndex,
                    onClick = { onSelect(item.key) },
                    modifier =
                        itemModifier(item.key)
                            .weight(1f)
                            .fillMaxHeight(),
                )
            }
        }

        // 1. Glass panel: blurred, slightly refracted copy of the page behind the bar.
        Row(
            Modifier
                .graphicsLayer {
                    translationX = panelOffset
                }
                .drawBackdrop(
                    backdrop = pageBackdrop,
                    shape = { FloatingBarShape },
                    effects = {
                        vibrancy()
                        blur(8f.dp.toPx())
                        lens(20f.dp.toPx(), 20f.dp.toPx())
                    },
                    layerBlock = {
                        val progress = dampedDragAnimation.pressProgress
                        val scale = lerp(1f, 1f + 16f.dp.toPx() / size.width, progress)
                        scaleX = scale
                        scaleY = scale
                    },
                    onDrawSurface = { drawRect(containerColor) }
                )
                .then(interactiveHighlight.modifier)
                .height(FloatingBarHeight)
                .fillMaxWidth()
                .padding(horizontal = 4f.dp, vertical = 4f.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = tabContent,
        )

        // 2. Hidden copy of the panel and tabs, recorded as a backdrop of its own.
        // Nothing shows it except the lens; icons upscale to 1.2x while pressed.
        CompositionLocalProvider(
            LocalLiquidBottomTabScale provides {
                lerp(1f, 1.2f, dampedDragAnimation.pressProgress)
            }
        ) {
            Row(
                Modifier
                    .clearAndSetSemantics {}
                    .alpha(0f)
                    .layerBackdrop(tabsBackdrop)
                    .graphicsLayer {
                        translationX = panelOffset
                    }
                    .drawBackdrop(
                        backdrop = pageBackdrop,
                        shape = { FloatingBarShape },
                        effects = {
                            val progress = dampedDragAnimation.pressProgress
                            vibrancy()
                            blur(8f.dp.toPx())
                            lens(
                                20f.dp.toPx() * progress,
                                20f.dp.toPx() * progress
                            )
                        },
                        highlight = {
                            val progress = dampedDragAnimation.pressProgress
                            Highlight.Default.copy(alpha = progress)
                        },
                        onDrawSurface = { drawRect(containerColor) }
                    )
                    .then(interactiveHighlight.modifier)
                    .height(FloatingLensHeight)
                    .fillMaxWidth()
                    .padding(horizontal = 4f.dp)
                    .graphicsLayer(colorFilter = ColorFilter.tint(tintColor)),
                verticalAlignment = Alignment.CenterVertically,
                content = tabContent,
            )
        }

        // 3. The lens. At rest it is a faint tinted capsule over the page and the hidden
        // copy; pressed, it enlarges (78/56), refracts with chromatic dispersion and
        // stretches a little along its velocity. Hidden while the separate tab is selected.
        val selectedInPill = items.any { it.key == selectedKey }
        if (selectedInPill) {
            Box(
                Modifier
                    .padding(horizontal = 4f.dp)
                    .graphicsLayer {
                        translationX =
                            if (isLtr) dampedDragAnimation.value * tabWidth + panelOffset
                            else size.width - (dampedDragAnimation.value + 1f) * tabWidth + panelOffset
                    }
                    .then(interactiveHighlight.gestureModifier)
                    .then(dampedDragAnimation.modifier)
                    .drawBackdrop(
                        backdrop = combinedBackdrop,
                        shape = { FloatingLensShape },
                        effects = {
                            val progress = dampedDragAnimation.pressProgress
                            lens(
                                10f.dp.toPx() * progress,
                                14f.dp.toPx() * progress,
                                chromaticAberration = true
                            )
                        },
                        highlight = {
                            val progress = dampedDragAnimation.pressProgress
                            Highlight.Default.copy(alpha = progress)
                        },
                        shadow = {
                            val progress = dampedDragAnimation.pressProgress
                            Shadow(alpha = progress)
                        },
                        innerShadow = {
                            val progress = dampedDragAnimation.pressProgress
                            InnerShadow(
                                radius = 8f.dp * progress,
                                alpha = progress
                            )
                        },
                        layerBlock = {
                            scaleX = dampedDragAnimation.scaleX
                            scaleY = dampedDragAnimation.scaleY
                            val velocity = dampedDragAnimation.velocity / 10f
                            scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                            scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                        },
                        onDrawSurface = {
                            val progress = dampedDragAnimation.pressProgress
                            drawRect(
                                if (isLightTheme) Color.Black.copy(0.1f)
                                else Color.White.copy(0.1f),
                                alpha = 1f - progress
                            )
                            drawRect(Color.Black.copy(alpha = 0.03f * progress))
                        }
                    )
                    .height(FloatingLensHeight)
                    .fillMaxWidth(1f / tabsCount)
            )
        }
    }
}

@Composable
private fun <T> FloatingNavigationItem(
    item: AdaptiveNavigationItem<T>,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentColor =
        if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
    val scale = LocalLiquidBottomTabScale.current
    Column(
        modifier
            .clip(FloatingLensShape)
            .focusOutline(FloatingLensShape)
            .clickable(
                interactionSource = null,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .graphicsLayer {
                val itemScale = scale()
                scaleX = itemScale
                scaleY = itemScale
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // Icon-only like the reference photo: no text labels under the icons.
        Icon(
            imageVector = if (selected) item.selectedIcon else item.icon,
            contentDescription = item.label,
            tint = contentColor,
            modifier = Modifier.size(24.dp),
        )
    }
}
