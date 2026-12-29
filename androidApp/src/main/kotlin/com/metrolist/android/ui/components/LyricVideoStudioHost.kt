/**
 * Global Android host for Avyra Studio Video Lirik.
 * Observes [LyricVideoStudioController.isOpen] so any screen (Player toolbar, Lyrics Menu,
 * or Settings) opens the full-song editor with real artwork, complete synced lyrics,
 * and H.264/AAC MP4 export.
 */

package com.metrolist.android.ui.components

import android.graphics.Bitmap
import android.os.Build
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.metrolist.android.playback.PlayerConnection
import com.metrolist.android.utils.exportLyricStoryVideo
import com.metrolist.shared.ui.components.lyrics.LyricVideoStudioController
import com.metrolist.shared.ui.components.lyrics.LyricVideoStudioDialog
import com.metrolist.shared.ui.components.lyrics.LyricsStoryVideoRequest
import com.metrolist.shared.ui.components.lyrics.lyricsFullSongDurationMs
import com.metrolist.shared.viewmodels.PlayerViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LyricVideoStudioHost(
    playerViewModel: PlayerViewModel,
    playerConnection: PlayerConnection,
) {
    val isOpen by LyricVideoStudioController.isOpen.collectAsState()
    if (!isOpen) return

    val context = LocalContext.current
    val uiState by playerViewModel.uiState.collectAsState()
    val playerDurationMs by playerConnection.duration.collectAsState()
    val isAudioPlaying by playerConnection.isPlaying.collectAsState()
    val song = uiState.currentSong

    if (song == null) {
        LaunchedEffect(Unit) {
            Toast.makeText(
                context,
                "Putar lagu terlebih dulu untuk membuka Studio Video Lirik",
                Toast.LENGTH_SHORT,
            ).show()
            LyricVideoStudioController.close()
        }
        return
    }

    // Automatically start/resume playback when Studio opens so the user immediately hears the song
    // and sees the white vocal-synced flowing lyrics moving in real time!
    LaunchedEffect(song.id) {
        runCatching {
            if (!playerConnection.isPlaying.value) {
                playerConnection.resumePlayback()
            }
        }
    }

    var artwork by remember(song.id) { mutableStateOf<ImageBitmap?>(null) }
    var busy by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(song.id, song.displayThumbnail) {
        val url = song.displayThumbnail ?: return@LaunchedEffect
        artwork =
            withContext(Dispatchers.IO) {
                runCatching {
                    val result =
                        context.imageLoader.execute(
                            ImageRequest.Builder(context)
                                .data(url)
                                .size(720, 720)
                                .allowHardware(false)
                                .build(),
                        )
                    val rawBitmap = (result as? SuccessResult)?.image?.toBitmap()
                    val safeBitmap =
                        if (rawBitmap != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && rawBitmap.config == Bitmap.Config.HARDWARE) {
                            rawBitmap.copy(Bitmap.Config.ARGB_8888, false)
                        } else {
                            rawBitmap
                        }
                    safeBitmap?.asImageBitmap()
                }.getOrNull()
            }
    }

    val songDurationMs =
        remember(song.id, song.duration, playerDurationMs, uiState.lyrics) {
            val baseMs =
                when {
                    playerDurationMs > 0L -> playerDurationMs
                    (song.duration ?: 0L) > 0L -> song.duration ?: 0L
                    else -> 0L
                }
            lyricsFullSongDurationMs(uiState.lyrics, baseMs)
        }

    LyricVideoStudioDialog(
        title = song.title,
        artist = song.artists.joinToString { it.name },
        entries = uiState.lyrics,
        artwork = artwork,
        fullSongDurationMs = songDurationMs,
        initialStartMs = 0L,
        initialEndMs = songDurationMs,
        busy = busy,
        errorText = errorText,
        positionProvider = {
            runCatching { (playerConnection.currentPosition.value + uiState.lyricsOffsetMs).coerceAtLeast(0L) }
                .getOrDefault(0L)
        },
        isAudioPlaying = isAudioPlaying,
        onToggleAudioPlay = { runCatching { playerConnection.togglePlayPause() } },
        onSeekAudio = { targetMs ->
            runCatching { playerConnection.seekTo((targetMs - uiState.lyricsOffsetMs).coerceAtLeast(0L)) }
        },
        onRender = { chosenStyle, startMs, endMs, chosenAspect, chosenFps, chosenIntro, chosenHighRes ->
            busy = true
            errorText = null
            scope.launch {
                try {
                    val ok =
                        exportLyricStoryVideo(
                            context = context,
                            song = song.toSongItem(),
                            request =
                                LyricsStoryVideoRequest(
                                    title = song.title,
                                    artist = song.artists.joinToString { it.name },
                                    entries = uiState.lyrics,
                                    artwork = artwork,
                                    blurredArtwork = artwork,
                                    startMs = startMs,
                                    endMs = endMs,
                                    style = chosenStyle,
                                    aspect = chosenAspect,
                                    fps = chosenFps,
                                    showIntro = chosenIntro,
                                    highRes = chosenHighRes,
                                ),
                        ) {
                            playerConnection.getCurrentPlaybackResource()
                        }
                    if (ok) {
                        LyricVideoStudioController.close()
                    } else {
                        errorText = "Gagal merender video. Pastikan lagu sudah terputar atau terunduh lalu coba lagi."
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    errorText = "Terjadi kendala saat merender MP4. Coba durasi lebih pendek atau coba lagi."
                } finally {
                    busy = false
                }
            }
        },
        onDismiss = {
            if (!busy) LyricVideoStudioController.close()
        },
    )
}
