/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.screens.profile

import com.metrolist.shared.ui.components.SubpageHeader
import androidx.compose.foundation.shape.CircleShape
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.playlistimport.AndroidPlaylistImportTransfer
import com.metrolist.android.playlistimport.preparePlaylistBatch
import com.metrolist.android.spotifyimport.SpotifyLoginScreen
import com.metrolist.android.spotifyimport.androidSpotifyImportManager
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.import_provider_spotify
import com.metrolist.shared.generated.resources.spotify_account_description
import com.metrolist.shared.generated.resources.spotify_account_title
import com.metrolist.shared.generated.resources.spotify_connect
import com.metrolist.shared.generated.resources.spotify_connected
import com.metrolist.shared.generated.resources.spotify_disconnect
import com.metrolist.shared.generated.resources.spotify_import_failed
import com.metrolist.shared.generated.resources.spotify_import_selected
import com.metrolist.shared.generated.resources.spotify_import_started
import com.metrolist.shared.generated.resources.spotify_loading_playlists
import com.metrolist.shared.generated.resources.spotify_no_playlists
import com.metrolist.shared.generated.resources.spotify_preparing_tracks
import com.metrolist.shared.generated.resources.spotify_select_hint
import com.metrolist.shared.generated.resources.spotify_sign_in_failed
import com.metrolist.shared.playlistimport.ImportSourceType
import com.metrolist.shared.playlistimport.PlaylistImportManager
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.icons.MetrolistIconsBrand
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import meow.nyx.spotlib.PlaylistMeta
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import com.metrolist.shared.ui.utils.ScrollReveal

/**
 * Connects a Spotify account through the official web session and imports the chosen playlists.
 * The heavy lifting reuses the existing import pipeline, which runs in a foreground service.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpotifyAccountScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val applicationScope: CoroutineScope = koinInject()
    val database: MusicDatabase = koinInject()
    val importManager = remember(database) { PlaylistImportManager(database, GlobalYouTubeRepository.instance) }
    val spotifyManager = androidSpotifyImportManager
    val bottomInset = LocalMiniPlayerBottomInset.current
    val importSource = stringResource(Res.string.import_provider_spotify)
    val signInFailed = stringResource(Res.string.spotify_sign_in_failed)
    val preparingLabel = stringResource(Res.string.spotify_preparing_tracks)

    var authenticated by remember { mutableStateOf(false) }
    var restoring by remember { mutableStateOf(true) }
    var authenticating by remember { mutableStateOf(false) }
    var authenticationError by remember { mutableStateOf<String?>(null) }
    var showLogin by remember { mutableStateOf(false) }
    var playlists by remember { mutableStateOf<List<PlaylistMeta>>(emptyList()) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var loadingPlaylists by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    suspend fun loadPlaylists() {
        loadingPlaylists = true
        try {
            playlists = withContext(Dispatchers.IO) { spotifyManager.loadPlaylists() }
            selected = selected.intersect(playlists.map { it.uri }.toSet())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Toast.makeText(context, signInFailed, Toast.LENGTH_LONG).show()
        } finally {
            loadingPlaylists = false
        }
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { spotifyManager.restorePersistedSession() }
        authenticated = spotifyManager.isAuthenticated
        restoring = false
        if (authenticated) loadPlaylists()
    }

    if (showLogin) {
        SpotifyLoginScreen(
            isAuthenticating = authenticating,
            authenticationError = authenticationError,
            onClearAuthenticationError = { authenticationError = null },
            onSessionCookie = { cookie ->
                authenticating = true
                applicationScope.launch {
                    try {
                        spotifyManager.authenticate(cookie)
                        authenticated = spotifyManager.isAuthenticated
                        if (authenticated) {
                            showLogin = false
                            loadPlaylists()
                        } else {
                            authenticationError = signInFailed
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        authenticationError = e.message?.takeIf { it.isNotBlank() } ?: signInFailed
                    } finally {
                        authenticating = false
                    }
                }
            },
            onNavigateBack = { showLogin = false },
        )
        return
    }

    fun importSelected() {
        val chosen = playlists.filter { it.uri in selected }
        if (chosen.isEmpty() || busy) return
        busy = true
        applicationScope.launch {
            try {
                val loaded =
                    withContext(Dispatchers.IO) {
                        spotifyManager.loadPlaylistsForImport(
                            playlists = chosen,
                            onProgress = { current, total ->
                                status = "$preparingLabel $current / $total"
                            },
                        )
                    }
                val imports = preparePlaylistBatch(loaded.playlists, importSource, ImportSourceType.SPOTIFY)
                if (imports.isEmpty()) {
                    Toast.makeText(context, getString(Res.string.spotify_no_playlists), Toast.LENGTH_LONG).show()
                    return@launch
                }
                Toast
                    .makeText(context, getString(Res.string.spotify_import_started, imports.size), Toast.LENGTH_SHORT)
                    .show()
                AndroidPlaylistImportTransfer
                    .startBatch(context, importManager, imports)
                    .onFailure {
                        Toast.makeText(context, getString(Res.string.spotify_import_failed), Toast.LENGTH_LONG).show()
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Toast.makeText(context, getString(Res.string.spotify_import_failed), Toast.LENGTH_LONG).show()
            } finally {
                busy = false
                status = null
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SubpageHeader(
                title = stringResource(Res.string.spotify_account_title),
                onBack = onNavigateBack,
                backContentDescription = stringResource(Res.string.back),
            )
        },
        bottomBar = {
            if (authenticated && playlists.isNotEmpty()) {
                Surface(color = MaterialTheme.colorScheme.surface) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        status?.let { Text(text = it, style = MaterialTheme.typography.bodySmall) }
                        Button(
                            onClick = { importSelected() },
                            enabled = selected.isNotEmpty() && !busy,
                            modifier = Modifier.fillMaxWidth(),
                            shapes = ButtonDefaults.shapes(),
                        ) {
                            Text(stringResource(Res.string.spotify_import_selected, selected.size))
                        }
                        Spacer(Modifier.height(bottomInset))
                    }
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding(),
                    bottom = innerPadding.calculateBottomPadding() + 24.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "description") {
                ScrollReveal {
                Text(
                    text = stringResource(Res.string.spotify_account_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                }
            }
            item(key = "status") {
                ScrollReveal {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFF1DB954).copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = MetrolistIconsBrand.Spotify,
                                contentDescription = null,
                                tint = Color(0xFF1DB954),
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                text =
                                    stringResource(
                                        if (authenticated) Res.string.spotify_connected else Res.string.spotify_account_title,
                                    ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(Res.string.spotify_select_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (authenticated) {
                            OutlinedButton(
                                onClick = {
                                    spotifyManager.logout()
                                    authenticated = false
                                    playlists = emptyList()
                                    selected = emptySet()
                                },
                                shapes = ButtonDefaults.shapes(),
                            ) {
                                Text(stringResource(Res.string.spotify_disconnect))
                            }
                        } else {
                            Button(
                                onClick = { showLogin = true },
                                enabled = !restoring,
                                shapes = ButtonDefaults.shapes(),
                            ) {
                                Text(stringResource(Res.string.spotify_connect))
                            }
                        }
                    }
                }
                }
            }
            if (restoring || loadingPlaylists) {
                item(key = "loading") {
                    ScrollReveal {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        LinearProgressIndicator(modifier = Modifier.weight(1f))
                        Text(
                            text = stringResource(Res.string.spotify_loading_playlists),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    }
                }
            } else if (authenticated && playlists.isEmpty()) {
                item(key = "empty") {
                    ScrollReveal {
                    Text(
                        text = stringResource(Res.string.spotify_no_playlists),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(8.dp),
                    )
                    }
                }
            }
            if (authenticated && playlists.isNotEmpty()) {
                items(playlists, key = { it.uri }) { playlist -> ScrollReveal {
                    val checked = playlist.uri in selected
                    Surface(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selected = if (checked) selected - playlist.uri else selected + playlist.uri
                                },
                        shape = RoundedCornerShape(18.dp),
                        color = if (checked) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (playlist.image != null) {
                                AsyncImage(
                                    model = playlist.image,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier =
                                        Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(12.dp)),
                                )
                            } else {
                                Box(
                                    modifier =
                                        Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = MetrolistIcons.Outlined.LibraryMusic,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = playlist.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = playlist.trackCount.toString(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    selected = if (isChecked) selected + playlist.uri else selected - playlist.uri
                                },
                            )
                        }
                    }
                    }
                }
            }
        }
    }
}
