/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@file:Suppress("FunctionName", "ktlint:standard:no-wildcard-imports")

package com.metrolist.shared.ui.settings

import com.metrolist.shared.ui.christmas.candyCaneBorder
import com.metrolist.shared.ui.christmas.snowCap
import com.metrolist.shared.ui.components.lyrics.LyricVideoStudioController
import com.metrolist.shared.ui.components.SubpageHeader
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.round
import com.metrolist.shared.generated.resources.*
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.playlistimport.PlaylistImportProgressIndicator
import com.metrolist.shared.ui.LocalIsTv
import com.metrolist.shared.ui.components.CollapsingTopAppBar
import com.metrolist.shared.ui.components.ExpressiveSwitch
import com.metrolist.shared.ui.components.RefreshIndicator
import com.metrolist.shared.ui.components.SwipeBackLayout
import com.metrolist.shared.ui.components.focusOutline
import com.metrolist.shared.ui.components.liquidGlass
import com.metrolist.shared.ui.components.singleLineMarquee
import com.metrolist.shared.ui.equalizer.SoundShapeScreen
import com.metrolist.shared.ui.haptics.rememberMetrolistHaptics
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.ExpressiveSelectionMenu
import com.metrolist.shared.ui.menu.trackPressPosition
import com.metrolist.shared.ui.navigation.AdaptivePanes
import com.metrolist.shared.ui.navigation.AdaptiveWidthBreakpoint
import com.metrolist.shared.ui.navigation.PredictiveNavigationContent
import com.metrolist.shared.ui.navigation.rememberHingeSplitState
import com.metrolist.shared.ui.navigation.rememberNavigationMotion
import com.metrolist.shared.ui.navigation.widthBreakpoint
import com.metrolist.shared.ui.utils.DragScrollableColumn
import com.metrolist.shared.ui.utils.desktopArrowScroll
import com.metrolist.shared.utils.isPullToRefreshSupported
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import kotlin.math.absoluteValue
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun SharedSettingsScreen(
    host: SharedSettingsHost,
    modifier: Modifier = Modifier,
) {
    val settingsHost =
        host.copy(
            availablePages = host.availablePages + SettingsPageId.EQUALIZER,
            pageContent = { page, onBack, onNavigate ->
                if (page == SettingsPageId.EQUALIZER) {
                    SoundShapeScreen(
                        rememberProfilePicker = host.rememberMetroEqProfilePicker,
                        isAudioProcessingAvailable = host.isAudioProcessingAvailable,
                    )
                } else if (page == SettingsPageId.LYRICS_AI_SETUP) {
                    AiTranslationSetup(host.hostChoices[SettingsHostChoice.LYRICS_TARGET_LANGUAGE].orEmpty(), onBack)
                } else {
                    host.pageContent(page, onBack, onNavigate)
                }
            },
        )
    SharedSettingsRegistryScreen(settingsHost, modifier) { settingsRevision ->
        rememberMetrolistSettingsRegistry(settingsHost, settingsRevision)
    }
}

private fun SharedSettingsHost.pageRefresh(pageId: SettingsPageId): (() -> Unit)? =
    if (pageId in refreshablePages) ({ onPageRefresh(pageId) }) else null

val LocalSettingsPageBottomPadding = compositionLocalOf { 0.dp }

val LocalSettingsPageHasTopBar = compositionLocalOf { false }

@Composable
fun rememberSettingsPageScrollBehavior(compactTopBar: Boolean = false): TopAppBarScrollBehavior? =
    if (LocalSettingsPageHasTopBar.current || compactTopBar) {
        null
    } else {
        TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    }

@Composable
internal fun SharedSettingsRegistryScreen(
    host: SharedSettingsHost,
    modifier: Modifier = Modifier,
    registryFactory: @Composable (Int) -> SettingsUiRegistry,
) {
    var settingsRevision by remember { mutableIntStateOf(0) }
    var pageStack by rememberSaveable {
        mutableStateOf(host.initialPage?.let { listOf(it.name) }.orEmpty())
    }
    var highlightedItemId by rememberSaveable { mutableStateOf<String?>(null) }
    val registry = registryFactory(settingsRevision)
    LaunchedEffect(host.initialPage, registry) {
        val initialPage = host.initialPage
        if (initialPage != null && pageStack == listOf(initialPage.name)) {
            pageStack = registry.settingsPageStack(initialPage)
        }
    }
    val selectedPageName = pageStack.lastOrNull()
    val selectedPageId = selectedPageName?.let { runCatching { SettingsPageId.valueOf(it) }.getOrNull() }
    SideEffect { host.onPageChanged(selectedPageId) }
    val navigationMotion = rememberNavigationMotion()
    val compactStateHolder = rememberSaveableStateHolder()
    val homeListState = rememberLazyListState()
    val pageListStates = registry.pages.associate { page -> key(page.id) { page.id to rememberLazyListState() } }

    fun openPage(
        pageId: SettingsPageId,
        parentPageId: SettingsPageId? = null,
        highlightedId: String? = null,
    ) {
        if (registry[pageId] == null) return
        val nextStack = registry.settingsPageStackOnNavigate(pageStack, pageId, parentPageId, host.externalPages)
        if (nextStack == null) {
            host.onOpenPage(pageId)
        } else {
            highlightedItemId = highlightedId
            pageStack = nextStack
        }
    }

    fun closePage() {
        highlightedItemId = null
        pageStack = pageStack.dropLast(1)
    }

    var containerWidth by remember { mutableIntStateOf(0) }
    val hingeSplit = rememberHingeSplitState()
    val expanded =
        !host.singlePane &&
            (
                with(LocalDensity.current) { containerWidth.toDp() }.widthBreakpoint >= AdaptiveWidthBreakpoint.EXPANDED ||
                    hingeSplit.splitsPanes
            )
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .onSizeChanged { containerWidth = it.width }
                .then(hingeSplit.modifier),
    ) {
        val previousPageId = pageStack.dropLast(1).lastOrNull()?.let { runCatching { SettingsPageId.valueOf(it) }.getOrNull() }
        if (expanded) {
            val detailPageId = selectedPageId ?: registry.pages.firstOrNull { !it.custom }?.id
            AdaptivePanes(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surface)
                        .windowInsetsPadding(WindowInsets.safeDrawing),
                spacing = 0.dp,
                firstPane = {
                    SettingsNavigationPane(
                        registry = registry,
                        selectedPageId = registry.pages.firstOrNull { it.id.name == pageStack.firstOrNull() }?.id ?: detailPageId,
                        bottomContentPadding = host.bottomContentPadding,
                        onPageSelected = { openPage(it) },
                        onSearchResultSelected = { pageId, itemId ->
                            openPage(pageId, highlightedId = itemId)
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                },
                secondPane = {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(end = 12.dp, bottom = 12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().height(80.dp).padding(start = 32.dp, end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (canNavigateBackFromSettings(pageStack, expanded = true)) {
                                IconButton(onClick = ::closePage, shapes = IconButtonDefaults.shapes()) {
                                    Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.back))
                                }
                            }
                            AnimatedContent(
                                targetState = detailPageId,
                                transitionSpec = { navigationMotion.transition() },
                                contentAlignment = Alignment.CenterStart,
                                label = "desktopSettingsTitle",
                                modifier = Modifier.weight(1f),
                            ) { pageId ->
                                Text(
                                    text = pageId?.let(registry::get)?.title.orEmpty(),
                                    style = MaterialTheme.typography.headlineMediumEmphasized,
                                    maxLines = 1,
                                    modifier = Modifier.singleLineMarquee(),
                                )
                            }
                            if (host.platform == SettingsPlatform.DESKTOP) {
                                PlaylistImportProgressIndicator()
                            }
                            IconButton(onClick = host.onClose, shapes = IconButtonDefaults.shapes()) {
                                Icon(MetrolistIcons.Default.Close, stringResource(Res.string.close))
                            }
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth().weight(1f).background(settingsGlassBackdrop(), RoundedCornerShape(28.dp)),
                            shape = RoundedCornerShape(28.dp),
                            color = Color.Transparent,
                        ) {
                            PredictiveNavigationContent(
                                targetState = detailPageId,
                                previousState = previousPageId ?: registry.pages.firstOrNull { !it.custom }?.id,
                                backEnabled = canNavigateBackFromSettings(pageStack, expanded = true),
                                onBack = ::closePage,
                                modifier = Modifier.fillMaxSize(),
                            ) { pageId ->
                                Box(Modifier.fillMaxSize()) {
                                    pageId?.let(registry::get)?.let { page ->
                                        SettingsDetailPane(
                                            page = page,
                                            listState = pageListStates.getValue(page.id),
                                            host = host,
                                            onBack = ::closePage,
                                            highlightedItemId = highlightedItemId,
                                            onNavigate = { openPage(it, parentPageId = page.id) },
                                            onSettingValueChanged = { settingsRevision++ },
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
            )
        } else {
            val compactContent: @Composable (SettingsPageId?, String?) -> Unit = { pageId, itemId ->
                if (pageId == null) {
                    CompactSettingsHome(
                        registry = registry,
                        listState = homeListState,
                        host = host,
                        onPageSelected = { openPage(it) },
                        onSearchResultSelected = { resultPageId, resultItemId ->
                            openPage(resultPageId, highlightedId = resultItemId)
                        },
                    )
                } else {
                    registry[pageId]?.let { page ->
                        CompactSettingsDetail(
                            page = page,
                            listState = pageListStates.getValue(page.id),
                            bottomContentPadding = host.bottomContentPadding,
                            pageContent = host.pageContent,
                            lyricsPreview = host.lyricsPreview,
                            highlightedItemId = itemId,
                            onBack = ::closePage,
                            onNavigate = { openPage(it, parentPageId = page.id) },
                            onSettingValueChanged = { settingsRevision++ },
                            onRefresh = host.pageRefresh(page.id),
                            platform = host.platform,
                        )
                    }
                }
            }
            val previousContent: @Composable () -> Unit = {
                compactContent(previousPageId, null)
            }
            PredictiveNavigationContent(
                targetState = selectedPageId,
                previousState = previousPageId,
                backEnabled = canNavigateBackFromSettings(pageStack, expanded = false),
                onBack = ::closePage,
                modifier = Modifier.fillMaxSize(),
            ) { pageId ->
                compactStateHolder.SaveableStateProvider(pageId?.name ?: "settingsRoot") {
                    if (pageId == null) {
                        compactContent(null, highlightedItemId)
                    } else {
                        SwipeBackLayout(
                            enabled = host.platform == SettingsPlatform.IOS,
                            onBack = ::closePage,
                            previousContent = previousContent,
                        ) {
                            compactContent(pageId, highlightedItemId)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactSettingsHome(
    registry: SettingsUiRegistry,
    listState: LazyListState,
    host: SharedSettingsHost,
    onPageSelected: (SettingsPageId) -> Unit,
    onSearchResultSelected: (SettingsPageId, String?) -> Unit,
) {
    val isTv = LocalIsTv.current
    val contentFocusRequester = remember { FocusRequester() }
    Scaffold(
        modifier = Modifier.background(settingsGlassBackdrop()),
        containerColor = Color.Transparent,
        topBar = {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(TopAppBarDefaults.windowInsets)
                        .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (host.platform != SettingsPlatform.DESKTOP) {
                    Box(
                        modifier =
                            Modifier
                                .size(42.dp)
                                .focusProperties {
                                    if (isTv) down = contentFocusRequester
                                }.clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(50))
                                .clickable(onClick = host.onClose),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                            stringResource(Res.string.back),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                if (host.platform == SettingsPlatform.ANDROID && host.appVersion != null) {
                    Text(
                        text = stringResource(Res.string.settings_dashboard_version, host.appVersion),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
                if (host.platform == SettingsPlatform.DESKTOP) {
                    PlaylistImportProgressIndicator()
                    IconButton(onClick = host.onClose, shapes = IconButtonDefaults.shapes()) {
                        Icon(MetrolistIcons.Default.Close, stringResource(Res.string.close))
                    }
                }
            }
        },
    ) { padding ->
        Box(if (isTv) Modifier.focusRequester(contentFocusRequester).focusGroup() else Modifier) {
            SettingsHomeList(
                registry = registry,
                listState = listState,
                customPageIcons = host.customPageIcons,
                onPageSelected = onPageSelected,
                onSearchResultSelected = onSearchResultSelected,
                bigTitle = host.title ?: stringResource(Res.string.settings),
                accountName = Settings.shared.accountName.takeIf { it.isNotBlank() },
                accountHandle =
                    Settings.shared.accountChannelHandle.takeIf { it.isNotBlank() }?.let { "@" + it.trimStart('@') }
                        ?: Settings.shared.accountEmail.takeIf { it.isNotBlank() },
                onAccountClick = host.onOpenAccount,
                dashboard = host.platform == SettingsPlatform.ANDROID,
                updateSummary = host.updateSummary,
                contentPadding =
                    PaddingValues(
                        top = padding.calculateTopPadding() + 12.dp,
                        bottom = 24.dp + host.bottomContentPadding,
                    ),
            )
        }
    }
}

@Composable
internal fun SettingsPageScreen(
    page: SettingsPageRegistration,
    onNavigateBack: () -> Unit,
    bottomContentPadding: Dp = 0.dp,
) {
    CompactSettingsDetail(
        page = page,
        listState = rememberLazyListState(),
        bottomContentPadding = bottomContentPadding,
        pageContent = { _, _, _ -> },
        highlightedItemId = null,
        onBack = onNavigateBack,
        onNavigate = {},
        onSettingValueChanged = {},
    )
}

@Composable
private fun CompactSettingsDetail(
    page: SettingsPageRegistration,
    listState: LazyListState,
    bottomContentPadding: Dp,
    pageContent: @Composable (SettingsPageId, () -> Unit, (SettingsPageId) -> Unit) -> Unit,
    lyricsPreview: @Composable (Modifier) -> Unit = { LyricsSettingsPreview(it) },
    highlightedItemId: String?,
    onBack: () -> Unit,
    onNavigate: (SettingsPageId) -> Unit,
    onSettingValueChanged: () -> Unit,
    onRefresh: (() -> Unit)? = null,
    platform: SettingsPlatform? = null,
) {
    val isTv = LocalIsTv.current
    val contentFocusRequester = remember { FocusRequester() }
    Scaffold(
        modifier = Modifier.background(settingsGlassBackdrop()),
        containerColor = Color.Transparent,
        topBar = {
            SubpageHeader(
                title = page.title,
                onBack = onBack,
                backContentDescription = stringResource(Res.string.back),
                actions = {
                    if (platform == SettingsPlatform.DESKTOP) {
                        PlaylistImportProgressIndicator()
                    }
                },
            )
        },
    ) { padding ->
        Box(if (isTv) Modifier.focusRequester(contentFocusRequester).focusGroup() else Modifier) {
            if (page.custom) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(top = padding.calculateTopPadding()),
                ) {
                    CompositionLocalProvider(
                        LocalSettingsPageBottomPadding provides bottomContentPadding,
                        LocalSettingsPageHasTopBar provides true,
                    ) {
                        pageContent(page.id, onBack, onNavigate)
                    }
                }
            } else {
                SettingsPageList(
                    page = page,
                    listState = listState,
                    lyricsPreview = lyricsPreview,
                    highlightedItemId = highlightedItemId,
                    onNavigate = onNavigate,
                    onSettingValueChanged = onSettingValueChanged,
                    contentPadding =
                        PaddingValues(
                            top = padding.calculateTopPadding() + 12.dp,
                            bottom = 24.dp + bottomContentPadding,
                        ),
                    onRefresh = onRefresh,
                )
            }
        }
    }
}

@Composable
private fun SettingsNavigationPane(
    registry: SettingsUiRegistry,
    selectedPageId: SettingsPageId?,
    bottomContentPadding: Dp,
    onPageSelected: (SettingsPageId) -> Unit,
    onSearchResultSelected: (SettingsPageId, String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
        var query by rememberSaveable { mutableStateOf("") }
        SettingsSearchField(query = query, onQueryChange = { query = it })
        Spacer(Modifier.height(16.dp))
        if (query.isBlank()) {
            val navigationListState = rememberLazyListState()
            DragScrollableColumn(
                state = navigationListState,
                modifier = Modifier.fillMaxSize().desktopArrowScroll(navigationListState),
                contentPadding = PaddingValues(bottom = bottomContentPadding),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                registry.rootGroups.filter { it.pages.isNotEmpty() }.forEach { group ->
                    item(group.title) {
                        Text(
                            text = group.title,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
                        )
                    }
                    items(group.pages.size, key = { group.pages[it].name }) { index ->
                        val pageId = group.pages[index]
                        registry[pageId]?.let { page ->
                            NavigationPaneItem(
                                page = page,
                                selected = pageId == selectedPageId,
                                first = index == 0,
                                last = index == group.pages.lastIndex,
                                onClick = { onPageSelected(pageId) },
                            )
                        }
                    }
                }
            }
        } else {
            SettingsSearchResults(
                registry = registry,
                query = query,
                onResultSelected = onSearchResultSelected,
                compact = true,
                contentPadding = PaddingValues(bottom = bottomContentPadding),
            )
        }
    }
}

@Composable
private fun SettingsAccountSection(
    name: String,
    handle: String?,
    onClick: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(Res.string.settings_account_section),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 8.dp),
        )
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .liquidGlass(RoundedCornerShape(20.dp), tintAlpha = 0.30f)
                    .clickable(onClick = onClick)
                    .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFF35A6DC)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = name.trim().firstOrNull()?.uppercase() ?: "A",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                if (!handle.isNullOrBlank()) {
                    Text(
                        text = handle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            Icon(
                MetrolistIcons.Outlined.ChevronRight,
                null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SettingsHomeList(
    registry: SettingsUiRegistry,
    listState: LazyListState,
    customPageIcons: Map<SettingsPageId, @Composable (Color) -> Unit>,
    onPageSelected: (SettingsPageId) -> Unit,
    onSearchResultSelected: (SettingsPageId, String?) -> Unit,
    contentPadding: PaddingValues,
    bigTitle: String? = null,
    accountName: String? = null,
    accountHandle: String? = null,
    onAccountClick: (() -> Unit)? = null,
    dashboard: Boolean = false,
    updateSummary: String? = null,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val searchResults = rememberSettingsSearchResults(registry, query)
    DragScrollableColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().desktopArrowScroll(listState),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(if (query.isBlank()) 16.dp else 4.dp),
    ) {
        if (query.isBlank() && bigTitle != null) {
            item("bigTitle") {
                if (dashboard) {
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 2.dp)) {
                        Text(
                            text = bigTitle,
                            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(Res.string.settings_dashboard_subtitle),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Text(
                        text = bigTitle,
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            brush = Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)),
                        ),
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 6.dp),
                    )
                }
            }
        }
        if (query.isBlank() && dashboard) {
            registry[SettingsPageId.UPDATES]?.let { page ->
                item("updates") {
                    SettingsDashboardUpdate(page, updateSummary, onPageSelected)
                }
            }
        }
        if (query.isBlank() && !dashboard && onAccountClick != null && !accountName.isNullOrBlank()) {
            item("accountSection") {
                SettingsAccountSection(
                    name = accountName,
                    handle = accountHandle,
                    onClick = onAccountClick,
                )
            }
        }
        item("search") {
            SettingsSearchField(
                query = query,
                onQueryChange = { query = it },
                modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = if (query.isBlank()) 0.dp else 12.dp),
            )
        }
        if (query.isBlank()) {
            item("lyric_video_studio_entry") {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .snowCap(cornerRadius = 22.dp, snowHeight = 8.dp, seed = 11)
                            .candyCaneBorder(cornerRadius = 22.dp, strokeWidth = 1.6.dp, alpha = 0.85f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color(0xFF1A1610),
                                        Color(0xFF131622),
                                    ),
                                ),
                            )
                            .clickable { LyricVideoStudioController.open() }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(Color(0xFFE8C678).copy(alpha = 0.18f))
                                .border(1.dp, Color(0xFFE8C678).copy(alpha = 0.55f), RoundedCornerShape(13.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = MetrolistIcons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = Color(0xFFE8C678),
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Studio Video Lirik",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                            )
                            Box(
                                modifier =
                                    Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(Color(0xFFE8C678))
                                        .padding(horizontal = 7.dp, vertical = 1.dp),
                            ) {
                                Text(
                                    text = "BARU",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF161108),
                                )
                            }
                        }
                        Text(
                            text = "Full lagu · 11 gaya · pilih durasi & lirik putih sinkron",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.68f),
                            maxLines = 1,
                        )
                    }
                    Icon(
                        imageVector = MetrolistIcons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = Color(0xFFE8C678),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        if (query.isBlank() && dashboard) {
            item("categories") {
                SettingsDashboardCategories(registry, customPageIcons, onPageSelected)
            }
            registry[SettingsPageId.APPEARANCE]?.let { page ->
                item("personalize") {
                    SettingsDashboardPersonalize(page, customPageIcons[page.id], onPageSelected)
                }
            }
            val applicationPages = listOf(
                SettingsPageId.BACKUP_RESTORE,
                SettingsPageId.ANDROID_AUTO,
                SettingsPageId.SUPPORTED_LINKS,
                SettingsPageId.ABOUT,
                SettingsPageId.DEVTOOLS,
            ).filter { registry[it] != null }
            if (applicationPages.isNotEmpty()) {
                item("dashboard_application") {
                    SettingsRootGroup(
                        SettingsRootGroupRegistration(stringResource(Res.string.settings_application_about), applicationPages),
                        registry,
                        customPageIcons,
                        onPageSelected,
                    )
                }
            }
        } else if (query.isBlank()) {
            registry.rootGroups.filter { it.pages.isNotEmpty() }.forEach { group ->
                item(group.title) {
                    SettingsRootGroup(group, registry, customPageIcons, onPageSelected)
                }
            }
        } else if (searchResults.isNotEmpty()) {
            items(searchResults.size, key = { "${searchResults[it].page.id}:${searchResults[it].item?.id}" }) { index ->
                Box(Modifier.padding(horizontal = 16.dp)) {
                    SearchResultRow(searchResults[index], query, index == 0, index == searchResults.lastIndex, onSearchResultSelected)
                }
            }
        } else {
            item("results") {
                SettingsSearchResults(
                    registry = registry,
                    query = query,
                    onResultSelected = onSearchResultSelected,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun SettingsDetailPane(
    page: SettingsPageRegistration,
    listState: LazyListState,
    host: SharedSettingsHost,
    onBack: () -> Unit,
    highlightedItemId: String?,
    onNavigate: (SettingsPageId) -> Unit,
    onSettingValueChanged: () -> Unit,
) {
    if (page.custom) {
        Box(Modifier.fillMaxSize()) {
            CompositionLocalProvider(
                LocalSettingsPageBottomPadding provides host.bottomContentPadding,
                LocalSettingsPageHasTopBar provides true,
            ) {
                host.pageContent(page.id, onBack, onNavigate)
            }
        }
    } else {
        SettingsPageList(
            page = page,
            listState = listState,
            lyricsPreview = host.lyricsPreview,
            highlightedItemId = highlightedItemId,
            onNavigate = onNavigate,
            onSettingValueChanged = onSettingValueChanged,
            contentPadding = PaddingValues(top = 28.dp, bottom = 28.dp + host.bottomContentPadding),
            onRefresh = host.pageRefresh(page.id),
        )
    }
}

@Composable
private fun SettingsPageList(
    page: SettingsPageRegistration,
    lyricsPreview: @Composable (Modifier) -> Unit,
    listState: LazyListState,
    highlightedItemId: String?,
    onNavigate: (SettingsPageId) -> Unit,
    onSettingValueChanged: () -> Unit,
    contentPadding: PaddingValues,
    onRefresh: (() -> Unit)? = null,
) {
    var dialogItem by remember { mutableStateOf<SettingsItemRegistration?>(null) }
    val groups = page.groups.filter { it.items.isNotEmpty() }
    val mainSwitch =
        groups
            .firstOrNull()
            ?.items
            ?.singleOrNull()
            ?.takeIf { it.control == SettingsControl.MAIN_SWITCH }
    val highlightedGroupIndex =
        groups.indexOfFirst { group -> group.items.any { it.id == highlightedItemId } }.let { index ->
            when {
                index < 0 -> {
                    -1
                }

                mainSwitch?.checked == false -> {
                    1
                }

                else -> {
                    1 + groups.take(index).sumOf { it.items.size + 1 } + 1 +
                        groups[index].items.indexOfFirst { it.id == highlightedItemId } +
                        if (mainSwitch != null && index > 0) 1 else 0
                }
            }
        }
    LaunchedEffect(page.id, highlightedItemId, highlightedGroupIndex) {
        if (highlightedGroupIndex >= 0) listState.scrollToItem(highlightedGroupIndex)
    }
    val hasPreview = page.id == SettingsPageId.LYRICS
    val fixedPreview = hasPreview && !LocalIsTv.current
    val effectiveOnRefresh = onRefresh.takeIf { isPullToRefreshSupported && !LocalIsTv.current }
    BoxWithConstraints(Modifier.fillMaxSize().padding(top = if (fixedPreview) contentPadding.calculateTopPadding() else 0.dp)) {
        val previewHeight = minOf(300.dp, maxHeight * 0.4f)
        val listContent: LazyListScope.() -> Unit = {
            item("page_intro", contentType = "page_intro") {
                SettingsPageIntro(page)
            }
            groups.forEachIndexed { groupIndex, group ->
                item("heading_${group.id}", contentType = "heading") {
                    AnimatedVisibility(
                        visible = mainSwitch?.checked != false || groupIndex == 0,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Box(
                            Modifier.padding(
                                top =
                                    if (group.title.isBlank()) {
                                        0.dp
                                    } else if (groupIndex == 0) {
                                        8.dp
                                    } else {
                                        24.dp
                                    },
                            ),
                        ) {
                            SettingsItemGroup(group.copy(items = emptyList()), highlightedItemId, onSettingValueChanged, {})
                        }
                    }
                }
                items(
                    group.items.size,
                    key = { "${group.id}:${group.items[it].id}" },
                    contentType = { group.items[it].control },
                ) { index ->
                    val item = group.items[index]
                    AnimatedVisibility(
                        visible = mainSwitch?.checked != false || groupIndex == 0,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Box(
                            Modifier
                                .padding(horizontal = 16.dp)
                                .padding(bottom = if (index == group.items.lastIndex) 0.dp else 3.dp),
                        ) {
                            SettingsItemRow(
                                item =
                                    if (group.enabled &&
                                        (mainSwitch?.checked != false || groupIndex == 0)
                                    ) {
                                        item
                                    } else {
                                        item.copy(enabled = false)
                                    },
                                first = index == 0,
                                last = index == group.items.lastIndex,
                                highlighted = item.id == highlightedItemId,
                                onSettingValueChanged = onSettingValueChanged,
                                onClick = {
                                    when (item.control) {
                                        SettingsControl.SWITCH, SettingsControl.MAIN_SWITCH -> {
                                            item.onCheckedChange?.invoke(item.checked != true)
                                            onSettingValueChanged()
                                        }

                                        SettingsControl.SLIDER, SettingsControl.TEXT -> {
                                            dialogItem = item
                                        }

                                        SettingsControl.CHOICE -> {
                                        }

                                        SettingsControl.NAVIGATION -> {
                                            item.destination?.let(onNavigate)
                                        }

                                        SettingsControl.ACTION -> {
                                            if (item.confirmationMessage == null) {
                                                item.onClick?.invoke()
                                                onSettingValueChanged()
                                            } else {
                                                dialogItem = item
                                            }
                                        }

                                        SettingsControl.CUSTOM -> {
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
                if (groupIndex == 0 && mainSwitch != null) {
                    item("integration_description") {
                        AnimatedVisibility(
                            visible = mainSwitch.checked == false,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut(),
                        ) {
                            Text(
                                text = mainSwitch.description.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                }
            }
            if (hasPreview && !fixedPreview) {
                item("lyrics_preview") {
                    lyricsPreview(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp)
                            .height(previewHeight)
                            .padding(horizontal = 16.dp),
                    )
                }
            }
        }
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(if (fixedPreview) 16.dp else 0.dp)) {
            if (fixedPreview) {
                lyricsPreview(Modifier.fillMaxWidth().height(previewHeight).padding(horizontal = 16.dp))
            }
            if (effectiveOnRefresh != null) {
                SettingsPullToRefreshPageList(
                    effectiveOnRefresh,
                    listState,
                    contentPadding =
                        if (fixedPreview) {
                            PaddingValues(
                                bottom = contentPadding.calculateBottomPadding(),
                            )
                        } else {
                            contentPadding
                        },
                    content = listContent,
                )
            } else {
                DragScrollableColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth().desktopArrowScroll(listState),
                    contentPadding =
                        if (fixedPreview) {
                            PaddingValues(
                                bottom = contentPadding.calculateBottomPadding(),
                            )
                        } else {
                            contentPadding
                        },
                    content = listContent,
                )
            }
        }
    }

    val activeDialogItem =
        dialogItem?.let { dialog ->
            groups
                .firstOrNull { group -> group.enabled && group.items.any { it.id == dialog.id && it.enabled } }
                ?.items
                ?.firstOrNull { it.id == dialog.id }
                ?.takeUnless { mainSwitch?.checked == false }
        }
    LaunchedEffect(activeDialogItem) { if (activeDialogItem == null) dialogItem = null }
    activeDialogItem?.let { item ->
        when (item.control) {
            SettingsControl.SLIDER -> {
                SettingsSliderDialog(
                    item,
                    onDismiss = { dialogItem = null },
                    onSettingValueChanged = onSettingValueChanged,
                )
            }

            SettingsControl.TEXT -> {
                SettingsTextDialog(
                    item,
                    onDismiss = { dialogItem = null },
                    onSettingValueChanged = onSettingValueChanged,
                )
            }

            SettingsControl.ACTION -> {
                SettingsConfirmationDialog(
                    item,
                    onDismiss = { dialogItem = null },
                    onSettingValueChanged = onSettingValueChanged,
                )
            }

            else -> {
            }
        }
    }
}

@Composable
private fun SettingsPageIntro(page: SettingsPageRegistration) {
    val colors = MaterialTheme.colorScheme
    val accent = when (page.tone) {
        SettingsTone.CYAN, SettingsTone.GREEN -> colors.secondary
        SettingsTone.PURPLE, SettingsTone.ROSE -> colors.tertiary
        SettingsTone.NEUTRAL -> colors.onSurfaceVariant
        else -> colors.primary
    }
    val shape = RoundedCornerShape(26.dp)
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.22f), accent.copy(alpha = 0.08f), colors.surfaceContainerHigh.copy(alpha = 0.75f))), shape)
            .border(1.dp, accent.copy(alpha = 0.34f), shape)
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier.size(56.dp).background(Brush.linearGradient(listOf(accent.copy(alpha = 0.24f), accent.copy(alpha = 0.10f))), RoundedCornerShape(18.dp))
                .border(1.dp, accent.copy(alpha = 0.34f), RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(page.icon, null, tint = accent, modifier = Modifier.size(27.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(page.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = colors.onSurface)
            page.subtitle?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SettingsPullToRefreshPageList(
    onRefresh: () -> Unit,
    listState: LazyListState,
    contentPadding: PaddingValues,
    content: LazyListScope.() -> Unit,
) {
    val pullToRefreshState = rememberPullToRefreshState()
    var refreshing by remember { mutableStateOf(false) }
    LaunchedEffect(refreshing) {
        if (!refreshing) return@LaunchedEffect
        delay(700.milliseconds)
        refreshing = false
    }
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = {
            refreshing = true
            onRefresh()
        },
        state = pullToRefreshState,
        indicator = {
            // Keep the indicator below the top bar, which overlays the box on compact screens.
            RefreshIndicator(
                state = pullToRefreshState,
                isRefreshing = refreshing,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = contentPadding.calculateTopPadding()),
            )
        },
        modifier = Modifier.fillMaxSize(),
    ) {
        DragScrollableColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().desktopArrowScroll(listState),
            contentPadding = contentPadding,
            content = content,
        )
    }
}

private val SettingsDashboardTileIds = setOf(
    SettingsPageId.PLAYER,
    SettingsPageId.LYRICS,
    SettingsPageId.APPEARANCE,
    SettingsPageId.DYNAMIC_ISLAND,
    SettingsPageId.CONTENT,
    SettingsPageId.EQUALIZER,
    SettingsPageId.PRIVACY,
    SettingsPageId.STORAGE,
)

@Composable
private fun SettingsDashboardUpdate(
    page: SettingsPageRegistration,
    summary: String?,
    onPageSelected: (SettingsPageId) -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), shape)
            .clickable { onPageSelected(page.id) }.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
            Text(stringResource(Res.string.app_name).take(2).uppercase(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(summary ?: page.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(stringResource(Res.string.settings_updates_overview), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(page.icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun SettingsDashboardCategories(
    registry: SettingsUiRegistry,
    customPageIcons: Map<SettingsPageId, @Composable (Color) -> Unit>,
    onPageSelected: (SettingsPageId) -> Unit,
) {
    val categories = SettingsDashboardTileIds.mapNotNull { registry[it] }
    if (categories.isEmpty()) return
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(Res.string.settings_dashboard_categories), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
        categories.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { page ->
                    val shape = RoundedCornerShape(18.dp)
                    Column(
                        modifier = Modifier.weight(1f).height(92.dp).clip(shape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh, shape)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), shape)
                            .clickable { onPageSelected(page.id) }.padding(horizontal = 3.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        val tint = MaterialTheme.colorScheme.onSurface
                        if (customPageIcons[page.id] != null) customPageIcons[page.id]?.invoke(tint) else Icon(page.icon, null, tint = tint, modifier = Modifier.size(25.dp))
                        Spacer(Modifier.height(8.dp))
                        Text(page.title, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = tint, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun SettingsDashboardPersonalize(
    page: SettingsPageRegistration,
    customIcon: (@Composable (Color) -> Unit)?,
    onPageSelected: (SettingsPageId) -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), shape)
            .clickable { onPageSelected(page.id) }.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
            if (customIcon != null) customIcon(MaterialTheme.colorScheme.onPrimaryContainer) else Icon(page.icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(stringResource(Res.string.settings_dashboard_personalize), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(stringResource(Res.string.settings_dashboard_personalize_description), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(MetrolistIcons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingsRootGroup(
    group: SettingsRootGroupRegistration,
    registry: SettingsUiRegistry,
    customPageIcons: Map<SettingsPageId, @Composable (Color) -> Unit>,
    onPageSelected: (SettingsPageId) -> Unit,
    excluded: Set<SettingsPageId> = emptySet(),
) {
    val pages = group.pages.filter { it !in excluded && registry[it] != null }
    if (pages.isEmpty()) return
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = group.title.uppercase(),
            style = MaterialTheme.typography.titleSmall.copy(letterSpacing = 1.2.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 8.dp),
        )
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .liquidGlass(RoundedCornerShape(20.dp), tintAlpha = 0.28f),
        ) {
            var renderedAny = false
            pages.forEachIndexed { index, pageId ->
                registry[pageId]?.let { page ->
                    if (renderedAny) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(start = 76.dp, end = 16.dp)
                                    .height(1.dp)
                                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        )
                    }
                    renderedAny = true
                    SettingsNavigationRow(
                        title = page.title,
                        icon = page.icon,
                        customIcon = customPageIcons[pageId],
                        first = index == 0,
                        last = index == pages.lastIndex,
                        grouped = true,
                        onClick = { onPageSelected(pageId) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun SettingsNavigationRow(
    title: String,
    icon: ImageVector,
    first: Boolean,
    last: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    customIcon: (@Composable (Color) -> Unit)? = null,
    iconSize: Dp = 21.dp,
    iconTint: Color? = null,
    titleFontSize: TextUnit = TextUnit.Unspecified,
    trailingContent: (@Composable () -> Unit)? = {
        Icon(MetrolistIcons.Outlined.ChevronRight, null, tint = iconTint ?: MaterialTheme.colorScheme.onSurfaceVariant)
    },
    focusModifier: @Composable (Shape) -> Modifier = { Modifier },
    grouped: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shape = if (grouped) RoundedCornerShape(0.dp) else SettingsCardShape
    val containerColor by animateColorAsState(
        if (pressed) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerHigh,
        label = "settingsRootRow",
    )
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = if (grouped) 60.dp else 68.dp)
                .then(focusModifier(shape))
                .clip(shape)
                .background(if (grouped) Color.Transparent else containerColor)
                .border(if (grouped) 0.dp else SettingsCardOutline, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), shape)
                .focusOutline(shape)
                .clickable(interactionSource = interactionSource, indication = ripple(), onClick = onClick)
                .padding(horizontal = 16.dp, vertical = if (grouped) 12.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val resolvedIconTint = iconTint ?: MaterialTheme.colorScheme.primary
        Box(
            modifier =
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.24f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (customIcon != null) {
                customIcon(resolvedIconTint)
            } else {
                Icon(icon, null, tint = resolvedIconTint, modifier = Modifier.size(iconSize))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                fontSize = titleFontSize,
            )
            subtitle?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        trailingContent?.let {
            Spacer(Modifier.width(12.dp))
            it()
        }
    }
}

@Composable
internal fun SettingsItemGroup(
    group: SettingsGroupRegistration,
    highlightedItemId: String?,
    onSettingValueChanged: () -> Unit,
    onItemClick: (SettingsItemRegistration) -> Unit,
    horizontalPadding: Dp = 16.dp,
    showHeading: Boolean = true,
) {
    Column(modifier = Modifier.fillMaxWidth().alpha(if (group.enabled) 1f else 0.6f)) {
        if (showHeading && group.title.isNotBlank()) {
            Column(
                modifier = Modifier.padding(start = horizontalPadding + 4.dp, end = horizontalPadding * 2, bottom = 9.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(width = 4.dp, height = 14.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
                    Text(
                        text = group.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                }
                group.description?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        val groupedCard = group.items.none { it.control == SettingsControl.MAIN_SWITCH }
        if (groupedCard && group.items.isNotEmpty()) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPadding)
                        .snowCap(cornerRadius = 26.dp, snowHeight = 9.dp, seed = 6)
                        .candyCaneBorder(cornerRadius = 26.dp, strokeWidth = 1.6.dp, alpha = 0.78f)
                        .clip(RoundedCornerShape(26.dp))
                        .background(MaterialTheme.colorScheme.settingsRowContainerColor()),
            ) {
                group.items.forEachIndexed { index, item ->
                    SettingsItemRow(
                        item = if (group.enabled) item else item.copy(enabled = false),
                        first = index == 0,
                        last = index == group.items.lastIndex,
                        highlighted = item.id == highlightedItemId,
                        onSettingValueChanged = onSettingValueChanged,
                        onClick = { onItemClick(item) },
                        grouped = true,
                    )
                    if (index < group.items.lastIndex) {
                        HorizontalDivider(
                            modifier =
                                Modifier.padding(
                                    start = if (group.items.any { it.icon != null }) 72.dp else 16.dp,
                                    end = 16.dp,
                                ),
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.20f),
                        )
                    }
                }
            }
        } else if (group.items.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = horizontalPadding),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                group.items.forEachIndexed { index, item ->
                    SettingsItemRow(
                        item = if (group.enabled) item else item.copy(enabled = false),
                        first = index == 0,
                        last = index == group.items.lastIndex,
                        highlighted = item.id == highlightedItemId,
                        onSettingValueChanged = onSettingValueChanged,
                        onClick = { onItemClick(item) },
                    )
                }
            }
        }
        group.footer?.let { footer ->
            Text(
                footer,
                modifier = Modifier.padding(horizontal = horizontalPadding * 2, vertical = 12.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SettingsItemRow(
    item: SettingsItemRegistration,
    first: Boolean,
    last: Boolean,
    highlighted: Boolean,
    onSettingValueChanged: () -> Unit,
    onClick: () -> Unit,
    grouped: Boolean = false,
) {
    val haptics = rememberMetrolistHaptics()
    if (item.control == SettingsControl.MAIN_SWITCH) {
        SettingsMainSwitch(
            title = item.title,
            checked = item.checked == true,
            enabled = item.enabled,
            onCheckedChange = {
                item.onCheckedChange?.invoke(it)
                onSettingValueChanged()
            },
        )
        return
    }
    if (item.control == SettingsControl.CUSTOM) {
        Surface(
            modifier =
                if (grouped) {
                    Modifier.fillMaxWidth()
                } else {
                    Modifier.fillMaxWidth().clip(SettingsCardShape).background(MaterialTheme.colorScheme.surfaceContainerHigh, SettingsCardShape)
                },
            shape = if (grouped) RoundedCornerShape(0.dp) else SettingsCardShape,
            color = Color.Transparent,
        ) {
            Box(Modifier.alpha(if (item.enabled) 1f else 0.38f)) {
                item.customContent?.invoke(onSettingValueChanged)
            }
        }
        return
    }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shape = if (grouped) RoundedCornerShape(0.dp) else connectedShape(first, last, 24.dp, 8.dp)
    val background by animateColorAsState(
        targetValue =
            if (highlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.settingsRowContainerColor(pressed),
        label = "settingsItemRow",
    )
    val titleColor by animateColorAsState(
        if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        label = "settingsItemTitle",
    )
    val descriptionColor by animateColorAsState(
        if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "settingsItemDescription",
    )
    val valueColor by animateColorAsState(
        if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
        label = "settingsItemValue",
    )
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    LaunchedEffect(highlighted) {
        if (highlighted) {
            delay(50.milliseconds)
            bringIntoViewRequester.bringIntoView()
        }
    }
    val interactive = item.enabled && item.control != SettingsControl.CUSTOM
    var choiceMenuExpanded by remember(item.id) { mutableStateOf(false) }
    var choiceMenuOffset by remember(item.id) { mutableStateOf(IntOffset.Zero) }
    Box(modifier = Modifier.fillMaxWidth().trackPressPosition { choiceMenuOffset = it.round() }) {
        Row(
            modifier =
                Modifier
                    .bringIntoViewRequester(bringIntoViewRequester)
                    .fillMaxWidth()
                    .heightIn(min = if (grouped) 60.dp else 72.dp)
                    .clip(shape)
                    .background(if (grouped && !highlighted) Color.Transparent else background)
                    .border(if (grouped) 0.dp else SettingsCardOutline, if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.48f), shape)
                    .focusOutline(shape)
                    .then(
                        if (item.control == SettingsControl.SWITCH && item.checked != null) {
                            Modifier.toggleable(
                                value = item.checked,
                                enabled = interactive,
                                role = Role.Switch,
                                interactionSource = interactionSource,
                                indication = ripple(),
                                onValueChange = {
                                    haptics.toggle(it)
                                    item.onCheckedChange?.invoke(it)
                                    onSettingValueChanged()
                                },
                            )
                        } else {
                            Modifier.clickable(
                                enabled = interactive,
                                interactionSource = interactionSource,
                                indication = ripple(),
                                onClick =
                                    if (item.control == SettingsControl.CHOICE) {
                                        { choiceMenuExpanded = true }
                                    } else {
                                        onClick
                                    },
                            )
                        },
                    ).padding(horizontal = 16.dp, vertical = if (grouped) 11.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            item.icon?.let { icon ->
                Box(
                    modifier =
                        Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.10f),
                                    ),
                                ),
                            )
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.24f), RoundedCornerShape(15.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp))
                }
                Spacer(Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        item.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color =
                            if (item.enabled) {
                                titleColor
                            } else {
                                titleColor.copy(alpha = 0.38f)
                            },
                        modifier = Modifier.weight(1f),
                    )
                }
                (item.annotatedDescription ?: item.description?.let(::AnnotatedString))?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = descriptionColor.copy(alpha = if (item.enabled) 1f else 0.38f),
                    )
                }
            }
            Spacer(Modifier.width(16.dp))
            when (item.control) {
                SettingsControl.SWITCH, SettingsControl.MAIN_SWITCH -> {
                    ExpressiveSwitch(checked = item.checked == true, onCheckedChange = null, enabled = item.enabled)
                }

                SettingsControl.CHOICE, SettingsControl.SLIDER, SettingsControl.TEXT -> {
                    item.valueLabel?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.labelLarge,
                            color =
                                if (item.enabled) {
                                    valueColor
                                } else {
                                    titleColor.copy(alpha = 0.38f)
                                },
                            textAlign = TextAlign.End,
                            modifier = Modifier.settingsValueWidth(),
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Icon(
                        imageVector =
                            if (item.control == SettingsControl.CHOICE) {
                                if (choiceMenuExpanded) {
                                    MetrolistIcons.Outlined.KeyboardArrowUp
                                } else {
                                    MetrolistIcons.Outlined.KeyboardArrowDown
                                }
                            } else {
                                MetrolistIcons.Outlined.ChevronRight
                            },
                        contentDescription = null,
                        tint = descriptionColor.copy(alpha = if (item.enabled) 1f else 0.38f),
                    )
                }

                SettingsControl.NAVIGATION -> {
                    item.valueLabel?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.labelLarge,
                            color = valueColor,
                            textAlign = TextAlign.End,
                            modifier = Modifier.settingsValueWidth(),
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Icon(MetrolistIcons.Outlined.ChevronRight, null, tint = descriptionColor)
                }

                SettingsControl.ACTION -> {
                    item.valueLabel?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.labelLarge,
                            color = valueColor,
                            textAlign = TextAlign.End,
                            modifier = Modifier.settingsValueWidth(),
                        )
                    }
                }

                SettingsControl.CUSTOM -> {}
            }
        }
        if (item.control == SettingsControl.CHOICE) {
            ExpressiveSelectionMenu(
                expanded = choiceMenuExpanded,
                onDismissRequest = { choiceMenuExpanded = false },
                anchorOffset = choiceMenuOffset,
                options = item.choices,
                selectedOption = item.choices.find { it.id == item.selectedChoiceId },
                optionLabel = { it.label },
                optionIcon = { it.preview?.invoke() },
                onOptionSelected = { choice ->
                    item.onChoiceSelected?.invoke(choice.id)
                    onSettingValueChanged()
                },
            )
        }
    }
}

@Composable
private fun NavigationPaneItem(
    page: SettingsPageRegistration,
    selected: Boolean,
    first: Boolean,
    last: Boolean,
    onClick: () -> Unit,
) {
    val background by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        label = "settingsNavigationItem",
    )
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .clip(connectedShape(first, last, outer = 20.dp, inner = 5.dp))
                .background(background)
                .selectable(selected = selected, role = Role.Tab, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(32.dp), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = page.icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                page.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            )
            page.subtitle?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// Settings rows are individual outlined cards, like the reference design, not connected segments.
private val SettingsCardShape = RoundedCornerShape(22.dp)
private val SettingsCardOutline = 1.dp

internal fun connectedShape(
    first: Boolean,
    last: Boolean,
    outer: Dp,
    inner: Dp,
) = RoundedCornerShape(
    topStart = if (first) outer else inner,
    topEnd = if (first) outer else inner,
    bottomStart = if (last) outer else inner,
    bottomEnd = if (last) outer else inner,
)

// Value labels are measured before the weighted title, so cap them to a share of the row to keep titles readable at high density.
private fun Modifier.settingsValueWidth() =
    layout { measurable, constraints ->
        val cap = 128.dp.roundToPx()
        val maxWidth = if (constraints.hasBoundedWidth) minOf(cap, (constraints.maxWidth * 0.4f).toInt()) else cap
        val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = maxWidth))
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
