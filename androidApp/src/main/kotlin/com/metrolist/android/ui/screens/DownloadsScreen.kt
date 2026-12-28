@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.android.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.metrolist.android.playback.DownloadFailureCode
import com.metrolist.android.playback.DownloadQueueState
import com.metrolist.android.playback.DownloadRequest
import com.metrolist.android.playback.SongDownloadManager
import com.metrolist.android.playback.isRunnable
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.screens.settings.SettingsSubScreen
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.CachedAudioEntity
import com.metrolist.shared.db.entities.KIND_DOWNLOAD
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.continue_action
import com.metrolist.shared.generated.resources.dismiss
import com.metrolist.shared.generated.resources.download_cancel_all
import com.metrolist.shared.generated.resources.download_cancel_all_confirmation
import com.metrolist.shared.generated.resources.download_error_generic
import com.metrolist.shared.generated.resources.download_error_incomplete
import com.metrolist.shared.generated.resources.download_error_network
import com.metrolist.shared.generated.resources.download_error_storage_access
import com.metrolist.shared.generated.resources.download_error_storage_full
import com.metrolist.shared.generated.resources.download_pause_all
import com.metrolist.shared.generated.resources.download_paused
import com.metrolist.shared.generated.resources.download_queue_pending
import com.metrolist.shared.generated.resources.download_resume_all
import com.metrolist.shared.generated.resources.downloading
import com.metrolist.shared.generated.resources.downloads
import com.metrolist.shared.generated.resources.downloads_empty
import com.metrolist.shared.generated.resources.downloads_empty_hint
import com.metrolist.shared.generated.resources.downloads_failed_banner
import com.metrolist.shared.generated.resources.error
import com.metrolist.shared.generated.resources.pause
import com.metrolist.shared.generated.resources.queued
import com.metrolist.shared.generated.resources.remove
import com.metrolist.shared.generated.resources.retry
import com.metrolist.shared.generated.resources.see_all
import com.metrolist.shared.generated.resources.downloads_delete_body
import com.metrolist.shared.generated.resources.downloads_delete_title
import com.metrolist.shared.generated.resources.downloads_library_summary
import com.metrolist.shared.generated.resources.downloads_search_hint
import com.metrolist.shared.generated.resources.downloads_sort_date
import com.metrolist.shared.generated.resources.downloads_sort_name
import com.metrolist.shared.generated.resources.downloads_sort_size
import com.metrolist.shared.generated.resources.downloads_tab_library
import com.metrolist.shared.generated.resources.downloads_tab_queue
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.AvyraPageHeader
import com.metrolist.shared.ui.components.PopupVisibility
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.settings.StorageConfirmationDialog
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import com.metrolist.shared.ui.utils.ScrollReveal

@Composable
fun DownloadsScreen(
    onNavigateBack: () -> Unit,
    requestCancelAllConfirmation: Boolean = false,
    onCancelAllConfirmationShown: () -> Unit = {},
) {
    val manager: SongDownloadManager = koinInject()
    val requests by manager.requests.collectAsStateWithLifecycle()
    val visible = remember(requests) { requests.pendingDownloads() }
    val database: MusicDatabase = koinInject()
    val downloadedEntities by
        database.dao().cachedAudioByKind(KIND_DOWNLOAD).collectAsStateWithLifecycle(
            initialValue = emptyList(),
        )
    var hubTab by remember { mutableStateOf(DownloadsHubTab.QUEUE) }
    var downloadedQuery by remember { mutableStateOf("") }
    var downloadedSort by remember { mutableStateOf(DownloadsSort.NAME) }
    var pendingDelete by remember { mutableStateOf<CachedAudioEntity?>(null) }
    val hubScope = rememberCoroutineScope()
    val playerConnection = LocalPlayerConnection.current
    var showCancelAllDialog by remember { mutableStateOf(false) }
    LaunchedEffect(requestCancelAllConfirmation) {
        if (requestCancelAllConfirmation) {
            showCancelAllDialog = true
            onCancelAllConfirmationShown()
        }
    }
    SettingsSubScreen(
        title = stringResource(Res.string.downloads),
        onNavigateBack = onNavigateBack,
        contentScrollable = false,
        compactTopBar = true,
        actions = {
            if (visible.any { it.state.isRunnable }) {
                IconButton(onClick = manager::pauseAll, shapes = IconButtonDefaults.shapes()) {
                    Icon(MetrolistIcons.Filled.Pause, stringResource(Res.string.download_pause_all))
                }
            }
            if (visible.any { it.state == DownloadQueueState.PAUSED }) {
                IconButton(onClick = manager::resumeAll, shapes = IconButtonDefaults.shapes()) {
                    Icon(MetrolistIcons.Filled.PlayArrow, stringResource(Res.string.download_resume_all))
                }
            }
            if (visible.isNotEmpty()) {
                IconButton(onClick = { showCancelAllDialog = true }, shapes = IconButtonDefaults.shapes()) {
                    Icon(MetrolistIcons.Default.Close, stringResource(Res.string.download_cancel_all))
                }
            }
        },
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            AvyraPageHeader(title = stringResource(Res.string.downloads))
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = hubTab == DownloadsHubTab.QUEUE,
                    onClick = { hubTab = DownloadsHubTab.QUEUE },
                    label = { Text(stringResource(Res.string.downloads_tab_queue)) },
                )
                FilterChip(
                    selected = hubTab == DownloadsHubTab.LIBRARY,
                    onClick = { hubTab = DownloadsHubTab.LIBRARY },
                    label = { Text(stringResource(Res.string.downloads_tab_library)) },
                )
            }
            when (hubTab) {
                DownloadsHubTab.QUEUE -> {
                    if (visible.isEmpty()) {
                        DownloadsEmptyState()
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                            items(visible, key = { it.song.id }) { request -> ScrollReveal {
                                DownloadQueueRow(request, manager, Modifier.animateItem())
                                }
                            }
                        }
                    }
                }

                DownloadsHubTab.LIBRARY -> {
                    val searched =
                        if (downloadedQuery.isBlank()) {
                            downloadedEntities
                        } else {
                            downloadedEntities.filter { entity ->
                                entity.title.contains(downloadedQuery, ignoreCase = true) ||
                                    entity.artist.contains(downloadedQuery, ignoreCase = true)
                            }
                        }
                    val filtered =
                        when (downloadedSort) {
                            DownloadsSort.NAME -> searched.sortedBy { it.title.lowercase() }
                            DownloadsSort.DATE -> searched.sortedByDescending { it.cachedAt }
                            DownloadsSort.SIZE -> searched.sortedByDescending { it.fileSize }
                        }
                    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                        OutlinedTextField(
                            value = downloadedQuery,
                            onValueChange = { downloadedQuery = it },
                            placeholder = { Text(stringResource(Res.string.downloads_search_hint)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = downloadedSort == DownloadsSort.NAME,
                                onClick = { downloadedSort = DownloadsSort.NAME },
                                label = { Text(stringResource(Res.string.downloads_sort_name)) },
                            )
                            FilterChip(
                                selected = downloadedSort == DownloadsSort.DATE,
                                onClick = { downloadedSort = DownloadsSort.DATE },
                                label = { Text(stringResource(Res.string.downloads_sort_date)) },
                            )
                            FilterChip(
                                selected = downloadedSort == DownloadsSort.SIZE,
                                onClick = { downloadedSort = DownloadsSort.SIZE },
                                label = { Text(stringResource(Res.string.downloads_sort_size)) },
                            )
                        }
                        Text(
                            text =
                                stringResource(
                                    Res.string.downloads_library_summary,
                                    filtered.size,
                                    formatDownloadSize(filtered.sumOf { it.fileSize }),
                                ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                        if (filtered.isEmpty()) {
                            DownloadsEmptyState(modifier = Modifier.weight(1f))
                        } else {
                            LazyColumn(modifier = Modifier.weight(1f)) {
                                items(filtered, key = { it.songId }) { entity -> ScrollReveal {
                                    DownloadLibraryRow(
                                        entity = entity,
                                        onPlay = {
                                            playerConnection?.playQueue(
                                                songs = listOf(entity.toDownloadSongItem()),
                                                startIndex = 0,
                                                queueTitle = null,
                                                finite = true,
                                            )
                                        },
                                        onDelete = { pendingDelete = entity },
                                    )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { entity ->
        PopupVisibility(visible = true) {
            StorageConfirmationDialog(
                title = stringResource(Res.string.downloads_delete_title),
                message = stringResource(Res.string.downloads_delete_body),
                confirmLabel = stringResource(Res.string.remove),
                onDismiss = { pendingDelete = null },
                onConfirm = {
                    pendingDelete = null
                    hubScope.launch { manager.removeDownload(entity.toDownloadSongItem()) }
                },
            )
        }
    }

    PopupVisibility(visible = showCancelAllDialog) {
        StorageConfirmationDialog(
            title = stringResource(Res.string.download_cancel_all),
            message = stringResource(Res.string.download_cancel_all_confirmation),
            confirmLabel = stringResource(Res.string.download_cancel_all),
            onDismiss = { showCancelAllDialog = false },
            onConfirm = {
                showCancelAllDialog = false
                manager.cancelAll()
            },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DownloadsEmptyState(modifier: Modifier = Modifier) {
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val scale by animateFloatAsState(
        targetValue = if (appeared) 1f else 0.85f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>(),
        label = "downloadsEmptyScale",
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>(),
        label = "downloadsEmptyAlpha",
    )
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    alpha = contentAlpha
                },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.size(112.dp),
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        MetrolistIcons.Outlined.Download,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(52.dp),
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
            Text(
                text = stringResource(Res.string.downloads_empty),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(Res.string.downloads_empty_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 320.dp),
            )
        }
    }
}

@Composable
internal fun DownloadQueuePanel(
    manager: SongDownloadManager,
    onSeeAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val requests by manager.requests.collectAsStateWithLifecycle()
    val pending = remember(requests) { requests.pendingDownloads() }
    if (pending.isEmpty()) return
    val failedCount = pending.count { it.state == DownloadQueueState.FAILED }
    val waitingCount = pending.size - failedCount
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 16.dp, top = 12.dp, end = 4.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    if (waitingCount > 0) {
                        Text(
                            pluralStringResource(Res.plurals.download_queue_pending, waitingCount, waitingCount),
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                    if (failedCount > 0) {
                        Text(
                            pluralStringResource(Res.plurals.downloads_failed_banner, failedCount, failedCount),
                            style = if (waitingCount > 0) MaterialTheme.typography.bodySmall else MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                TextButton(onClick = onSeeAll, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.see_all)) }
            }
            pending.take(PANEL_ROWS).forEach { DownloadQueueRow(it, manager) }
            Row(Modifier.align(Alignment.End)) {
                if (failedCount > 0) {
                    TextButton(
                        onClick = manager::dismissFailed,
                        shapes = ButtonDefaults.shapes(),
                    ) { Text(stringResource(Res.string.dismiss)) }
                    TextButton(onClick = manager::retryFailed, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.retry)) }
                }
                when {
                    pending.any { it.state.isRunnable } -> {
                        TextButton(
                            onClick = manager::pauseAll,
                            shapes = ButtonDefaults.shapes(),
                        ) { Text(stringResource(Res.string.download_pause_all)) }
                    }

                    pending.any { it.state == DownloadQueueState.PAUSED } -> {
                        TextButton(
                            onClick = manager::resumeAll,
                            shapes = ButtonDefaults.shapes(),
                        ) { Text(stringResource(Res.string.download_resume_all)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadQueueRow(
    request: DownloadRequest,
    manager: SongDownloadManager,
    modifier: Modifier = Modifier,
) {
    val songId = request.song.id
    Row(modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                request.song.title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = if (Settings.shared.multilineSongTitles) 3 else 1,
                overflow = TextOverflow.Ellipsis,
            )
            val progress = request.totalBytes?.takeIf { it > 0 }?.let { (request.downloadedBytes.toFloat() / it).coerceIn(0f, 1f) }
            val status =
                when (request.state) {
                    DownloadQueueState.RUNNING -> {
                        stringResource(Res.string.downloading)
                    }

                    DownloadQueueState.QUEUED -> {
                        stringResource(Res.string.queued)
                    }

                    DownloadQueueState.PAUSED -> {
                        stringResource(Res.string.download_paused)
                    }

                    else -> {
                        stringResource(
                            when (request.lastError) {
                                DownloadFailureCode.STORAGE_FULL.name -> Res.string.download_error_storage_full
                                DownloadFailureCode.STORAGE_ACCESS.name -> Res.string.download_error_storage_access
                                DownloadFailureCode.NETWORK.name -> Res.string.download_error_network
                                DownloadFailureCode.INCOMPLETE.name -> Res.string.download_error_incomplete
                                else -> Res.string.download_error_generic
                            },
                        )
                    }
                }
            Text(
                status,
                style = MaterialTheme.typography.bodySmall,
                color =
                    if (request.state == DownloadQueueState.FAILED) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (request.state == DownloadQueueState.RUNNING) {
                if (progress == null) {
                    LinearWavyProgressIndicator(Modifier.fillMaxWidth())
                } else {
                    LinearWavyProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        when (request.state) {
            DownloadQueueState.RUNNING, DownloadQueueState.QUEUED -> {
                IconButton(onClick = { manager.pause(songId) }, shapes = IconButtonDefaults.shapes()) {
                    Icon(MetrolistIcons.Filled.Pause, stringResource(Res.string.pause))
                }
            }

            DownloadQueueState.PAUSED -> {
                IconButton(onClick = { manager.resume(songId) }, shapes = IconButtonDefaults.shapes()) {
                    Icon(MetrolistIcons.Filled.PlayArrow, stringResource(Res.string.continue_action))
                }
            }

            else -> {
                IconButton(onClick = { manager.retryFailed(songId) }, shapes = IconButtonDefaults.shapes()) {
                    Icon(MetrolistIcons.Filled.Refresh, stringResource(Res.string.retry))
                }
            }
        }
        IconButton(onClick = { manager.cancel(request.song) }, shapes = IconButtonDefaults.shapes()) {
            Icon(MetrolistIcons.Default.Close, stringResource(Res.string.remove))
        }
    }
}

private const val PANEL_ROWS = 3

private fun List<DownloadRequest>.pendingDownloads(): List<DownloadRequest> =
    filter { it.isPending }
        .sortedWith(compareBy({ it.state != DownloadQueueState.RUNNING }, { it.state.ordinal }, { it.enqueuedAt }))

private enum class DownloadsHubTab { QUEUE, LIBRARY }

private enum class DownloadsSort { NAME, DATE, SIZE }

private fun CachedAudioEntity.toDownloadSongItem(): SongItem =
    SongItem(
        id = songId,
        title = title,
        thumbnail = thumbnailUrl,
        artists = listOf(ArtistTiny(id = null, name = artist)),
        album = album?.let { AlbumTiny(id = null, name = it) },
    )

private fun formatDownloadSize(bytes: Long): String =
    when {
        bytes < 1_024L -> "$bytes B"
        bytes < 1_024L * 1_024 -> "${bytes / 1_024} KB"
        bytes < 1_024L * 1_024 * 1_024 -> "%.1f MB".format(bytes / 1_048_576f)
        else -> "%.1f GB".format(bytes / 1_073_741_824f)
    }

@Composable
private fun DownloadLibraryRow(
    entity: CachedAudioEntity,
    onPlay: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                model = entity.thumbnailUrl,
                contentDescription = null,
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)),
            )
            Column(
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
            ) {
                Text(
                    text = entity.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${entity.artist} • ${formatDownloadSize(entity.fileSize)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onPlay, shapes = IconButtonDefaults.shapes()) {
                Icon(MetrolistIcons.Filled.PlayArrow, contentDescription = null)
            }
            TextButton(onClick = onDelete, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(Res.string.remove))
            }
        }
    }
}
