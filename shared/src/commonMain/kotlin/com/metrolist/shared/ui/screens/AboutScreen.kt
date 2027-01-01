/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.screens

import com.metrolist.shared.ui.components.SubpageHeader
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.BuildConfig
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.about_play_favorite_song
import com.metrolist.shared.generated.resources.app_name
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.build_type_debug
import com.metrolist.shared.generated.resources.build_type_release
import com.metrolist.shared.generated.resources.devmode_already_active
import com.metrolist.shared.generated.resources.devtools_enabled
import com.metrolist.shared.generated.resources.metro_easter_egg_disabled
import com.metrolist.shared.generated.resources.metro_easter_egg_enabled
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.stands_with_palestine
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.SliderStyle
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.utils.toPolygonShape
import com.metrolist.shared.ui.utils.verticalScrollWithDrag
import com.metrolist.shared.utils.getAppArchitecture
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import com.metrolist.shared.ui.icons.IosTabIcons

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    logo: Painter,
    modifier: Modifier = Modifier,
    appName: String = "",
    version: String = BuildConfig.APP_VERSION,
    architecture: String = remember { getAppArchitecture().uppercase() },
    isDebug: Boolean = BuildConfig.DEBUG,
    colorScheme: ColorScheme = MaterialTheme.colorScheme,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    bottomInset: Dp = 0.dp,
    onNavigateBack: (() -> Unit)? = null,
    onOpenCommunityLink: ((AboutCommunityLink) -> Unit)? = null,
    onDevtoolsUnlocked: () -> Unit = {},
    onPlayFavoriteSong: ((videoId: String) -> Unit)? = null,
) {
    var logoClickCount by rememberSaveable { mutableIntStateOf(0) }
    var showClickCount by rememberSaveable { mutableIntStateOf(0) }
    var devtoolsUnlocked by remember { mutableStateOf(Settings.shared.devtoolsUnlocked) }
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val text = rememberAboutScreenText()
    val devtoolsEnabledMessage = stringResource(Res.string.devtools_enabled)
    val devmodeAlreadyActiveMessage = stringResource(Res.string.devmode_already_active)
    val metroEnabledMessage = stringResource(Res.string.metro_easter_egg_enabled)
    val metroDisabledMessage = stringResource(Res.string.metro_easter_egg_disabled)
    val playFavoriteMessage = stringResource(Res.string.about_play_favorite_song)
    val playLabel = stringResource(Res.string.play)
    val uriHandler = LocalUriHandler.current
    var selectedContributor by remember { mutableStateOf<AboutContributor?>(null) }
    val openCommunityLink =
        onOpenCommunityLink ?: { link: AboutCommunityLink ->
            val _ = runCatching { uriHandler.openUri(link.url) }
            Unit
        }

    val onContributorLongClick: ((AboutContributor) -> Unit)? =
        onPlayFavoriteSong?.let { play ->
            { contributor ->
                contributor.favoriteSongVideoId?.let { videoId ->
                    coroutineScope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        if (snackbarHostState.showSnackbar(playFavoriteMessage, playLabel) == SnackbarResult.ActionPerformed) play(videoId)
                    }
                }
            }
        }

    fun handleShowProfileClick(): Boolean {
        if (++showClickCount >= 7) {
            showClickCount = 0
            val enableMetro = Settings.shared.sliderStyle != SliderStyle.METRO
            Settings.shared.sliderStyle = if (enableMetro) SliderStyle.METRO else SliderStyle.DEFAULT
            Settings.shared.metroEasterEggUnlocked = true
            selectedContributor = null
            coroutineScope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(if (enableMetro) metroEnabledMessage else metroDisabledMessage)
            }
            return true
        }
        return false
    }

    fun handleLogoClick() {
        if (devtoolsUnlocked) {
            coroutineScope.launch { snackbarHostState.showSnackbar(devmodeAlreadyActiveMessage) }
        } else if (++logoClickCount >= 3) {
            logoClickCount = 0
            devtoolsUnlocked = true
            Settings.shared.devtoolsUnlocked = true
            onDevtoolsUnlocked()
            coroutineScope.launch { snackbarHostState.showSnackbar(devtoolsEnabledMessage) }
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = if (onNavigateBack == null) Color.Transparent else colorScheme.surface,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            if (onNavigateBack != null) {
                SubpageHeader(
                    title = text.title,
                    onBack = onNavigateBack,
                    backContentDescription = stringResource(Res.string.back),
                )
            }
        },
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = bottomInset),
            )
        },
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize().padding(paddingValues), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier =
                Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .verticalScrollWithDrag(rememberScrollState())
                    .padding(contentPadding)
                    .padding(bottom = bottomInset),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            AppHeaderCard(
                logo = logo,
                appName = appName,
                version = version,
                architecture = architecture,
                isDebug = isDebug,
                colorScheme = colorScheme,
                onLogoClick = ::handleLogoClick,
            )

            CommunitySection(
                text = text,
                onOpenLink = openCommunityLink,
            )

            CollaboratorsList(
                contributors = listOf(AboutContributors.lead),
                text = text,
                title = text.creatorSection,
                avatarSize = 64.dp,
                colorScheme = colorScheme,
                onContributorClick = { selectedContributor = it },
                onContributorLongClick = onContributorLongClick,
            )

            CollaboratorsList(
                contributors = AboutContributors.leads,
                text = text,
                title = text.leadsSection,
                avatarSize = 64.dp,
                colorScheme = colorScheme,
                onContributorClick = { selectedContributor = it },
                onContributorLongClick = onContributorLongClick,
            )

            CollaboratorsList(
                contributors = AboutContributors.collaborators,
                text = text,
                colorScheme = colorScheme,
                onContributorClick = { contributor ->
                    val unlockedNow = isShowProfile(contributor) && handleShowProfileClick()
                    if (!unlockedNow) {
                        selectedContributor = contributor
                    }
                },
                onContributorLongClick = onContributorLongClick,
            )

            Surface(
                modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = text.license) { openCommunityLink(aboutLicenseLink) },
                shape = RoundedCornerShape(22.dp),
                color = colorScheme.surfaceContainerHigh,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(modifier = Modifier.size(38.dp).background(colorScheme.primary.copy(alpha = 0.14f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                        Icon(IosTabIcons.InfoFill, null, tint = colorScheme.primary, modifier = Modifier.size(21.dp))
                    }
                    Text(
                        text = text.licenseDescription,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(IosTabIcons.ChevronRight, null, tint = colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
            }

            Text(
                text = stringResource(Res.string.stands_with_palestine),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = colorScheme.onSurfaceVariant,
            )
        }
        }
    }

    selectedContributor?.let { contributor ->
        AuthorInfoSheet(
            contributor = contributor,
            colorScheme = colorScheme,
            onDismiss = { selectedContributor = null },
            onOpenUrl = { url -> val _ = runCatching { uriHandler.openUri(url) } },
            onProfileClick =
                if (isShowProfile(contributor)) {
                    { handleShowProfileClick() }
                } else {
                    null
                },
        )
    }
}

private fun isShowProfile(contributor: AboutContributor): Boolean =
    contributor.githubHandle.equals("showtc", ignoreCase = true) ||
        contributor.name.equals("Show", ignoreCase = true)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun contributorShape(contributor: AboutContributor): Shape =
    when (contributor.avatarShape) {
        AboutAvatarShape.COOKIE_4_SIDED -> MaterialShapes.Cookie4Sided.toPolygonShape()
        AboutAvatarShape.COOKIE_6_SIDED -> MaterialShapes.Cookie6Sided.toPolygonShape()
        AboutAvatarShape.COOKIE_9_SIDED -> MaterialShapes.Cookie9Sided.toPolygonShape()
        AboutAvatarShape.BURST -> MaterialShapes.Cookie12Sided.toPolygonShape()
        AboutAvatarShape.PUFFY_DIAMOND -> MaterialShapes.Cookie4Sided.toPolygonShape()
        AboutAvatarShape.SUNNY -> MaterialShapes.Cookie9Sided.toPolygonShape()
        AboutAvatarShape.GEM -> MaterialShapes.Cookie12Sided.toPolygonShape()
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppHeaderCard(
    logo: Painter,
    appName: String,
    version: String,
    architecture: String,
    isDebug: Boolean,
    colorScheme: ColorScheme,
    onLogoClick: () -> Unit,
) {
    val shape = RoundedCornerShape(32.dp)
    Card(
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth().border(1.dp, colorScheme.primary.copy(alpha = 0.30f), shape),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().background(
                Brush.linearGradient(listOf(colorScheme.primary.copy(alpha = 0.18f), colorScheme.surfaceContainerHigh, colorScheme.tertiary.copy(alpha = 0.15f))),
            ),
        ) {
            Box(Modifier.align(Alignment.TopEnd).offset(x = 62.dp, y = (-48).dp).size(190.dp).border(1.dp, colorScheme.primary.copy(alpha = 0.24f), CircleShape))
            Box(Modifier.align(Alignment.TopEnd).offset(x = 38.dp, y = (-23).dp).size(140.dp).border(1.dp, colorScheme.tertiary.copy(alpha = 0.28f), CircleShape))
            Box(Modifier.align(Alignment.BottomStart).offset(x = (-42).dp, y = 48.dp).size(132.dp).border(1.dp, colorScheme.primary.copy(alpha = 0.18f), CircleShape))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 30.dp),
            ) {
                Box(modifier = Modifier.size(108.dp).border(1.dp, colorScheme.primary.copy(alpha = 0.42f), CircleShape), contentAlignment = Alignment.Center) {
                    Surface(
                        onClick = onLogoClick,
                        shape = RoundedCornerShape(28.dp),
                        // Transparent tile: the logo floats on the card gradient with no
                        // light background plate behind it.
                        color = Color.Transparent,
                        modifier = Modifier.size(88.dp),
                    ) {
                        Image(
                            painter = logo,
                            contentDescription = stringResource(Res.string.app_name),
                            colorFilter = ColorFilter.tint(colorScheme.onSurface, BlendMode.SrcIn),
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = appName.ifBlank { stringResource(Res.string.app_name) },
                    style = MaterialTheme.typography.headlineLarge.copy(brush = Brush.horizontalGradient(listOf(colorScheme.primary, colorScheme.tertiary))),
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(14.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    InfoBadge(version, colorScheme.surfaceContainerHighest, colorScheme.onSurface)
                    InfoBadge(architecture, colorScheme.surfaceContainerHighest, colorScheme.onSurfaceVariant)
                    InfoBadge(
                        stringResource(if (isDebug) Res.string.build_type_debug else Res.string.build_type_release),
                        colorScheme.secondaryContainer,
                        colorScheme.onSecondaryContainer,
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoBadge(
    label: String,
    containerColor: Color,
    contentColor: Color,
) {
    Surface(shape = RoundedCornerShape(16.dp), color = containerColor, contentColor = contentColor) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun ContributorAvatar(
    contributor: AboutContributor,
    size: Dp,
    colorScheme: ColorScheme,
) {
    val shape = contributorShape(contributor)
    Surface(
        modifier = Modifier.size(size),
        shape = shape,
        color = colorScheme.primaryContainer,
        tonalElevation = 4.dp,
    ) {
        AsyncImage(
            url = contributor.avatarUrl,
            contentDescription = null,
            shape = shape,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun CollaboratorsList(
    contributors: List<AboutContributor>,
    text: AboutScreenText,
    colorScheme: ColorScheme,
    onContributorClick: (AboutContributor) -> Unit,
    onContributorLongClick: ((AboutContributor) -> Unit)?,
    title: String? = text.collaborators,
    avatarSize: Dp = 48.dp,
) {
    if (contributors.isEmpty()) return
    Column(Modifier.fillMaxWidth()) {
        title?.let {
            Row(modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(width = 4.dp, height = 14.dp).background(colorScheme.primary, CircleShape))
                Text(
                    text = it,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            contributors.forEachIndexed { index, contributor ->
                val shape =
                    RoundedCornerShape(
                        topStart = if (index == 0) 24.dp else 8.dp,
                        topEnd = if (index == 0) 24.dp else 8.dp,
                        bottomStart = if (index == contributors.lastIndex) 24.dp else 8.dp,
                        bottomEnd = if (index == contributors.lastIndex) 24.dp else 8.dp,
                    )
                Surface(
                    modifier = Modifier.fillMaxWidth().border(1.dp, colorScheme.outlineVariant.copy(alpha = 0.42f), shape),
                    shape = shape,
                    color = colorScheme.surfaceContainerHigh,
                ) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onLongClick =
                                        onContributorLongClick
                                            ?.takeIf { contributor.favoriteSongVideoId != null }
                                            ?.let { { it(contributor) } },
                                    onClick = { onContributorClick(contributor) },
                                ).padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ContributorAvatar(
                            contributor = contributor,
                            size = avatarSize,
                            colorScheme = colorScheme,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = contributor.name,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = colorScheme.onSurface,
                            )
                            Text(
                                text = text.roleLabel(contributor.role),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                        Box(modifier = Modifier.size(30.dp).background(colorScheme.surfaceContainerHighest, CircleShape), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = IosTabIcons.ChevronRight,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
