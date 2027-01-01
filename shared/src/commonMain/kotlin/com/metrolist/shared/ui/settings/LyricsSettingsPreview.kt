@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.loading
import com.metrolist.shared.generated.resources.local
import com.metrolist.shared.generated.resources.lyrics_auto_scroll_btn
import com.metrolist.shared.generated.resources.lyrics_not_found
import com.metrolist.shared.generated.resources.lyrics_provided_by
import com.metrolist.shared.generated.resources.preview
import com.metrolist.shared.generated.resources.retry
import com.metrolist.shared.model.AgentInfo
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.LyricsProviderResult
import com.metrolist.shared.playback.PlaybackSeekSource
import com.metrolist.shared.repository.LYRICS_PREVIEW_DURATION_MS
import com.metrolist.shared.repository.LYRICS_PREVIEW_VIDEO_ID
import com.metrolist.shared.repository.LyricsRepository
import com.metrolist.shared.repository.isLocalLyricsProvider
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.lyrics.LyricsView
import com.metrolist.shared.ui.components.withPlaybackAnimationFrame
import com.metrolist.shared.viewmodels.PlayerViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.StateFlow
import org.jetbrains.compose.resources.stringResource
import org.koin.mp.KoinPlatform
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource
import com.metrolist.shared.ui.components.GlassTextButton

internal fun useCurrentLyricsForPreview(
    songId: String?,
    isPlaying: Boolean,
    lyrics: List<LyricsEntry>,
): Boolean = isPlaying && !songId.isNullOrBlank() && lyrics.any { it.text.isNotBlank() }

@Composable
fun PlayerLyricsSettingsPreview(
    viewModel: PlayerViewModel,
    modifier: Modifier = Modifier,
    isCasting: Boolean = false,
    isBuffering: Boolean = false,
) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(
        state.currentSong?.id,
        state.isPlaying,
        Settings.shared.lyricsProviderOrder,
        Settings.shared.lyricsEnabledProviders,
        Settings.shared.lyricsYoutubeCaptionsEnabled,
        Settings.shared.preferWordSyncedLyrics,
    ) {
        if (state.isPlaying) state.currentSong?.let { viewModel.loadLyrics(it) }
    }
    LyricsSettingsPreview(
        modifier = modifier,
        songId = state.currentSong?.id,
        currentLyrics = state.lyrics,
        currentAgents = state.lyricsAgents,
        currentSongwriters = state.lyricsSongwriters,
        currentProvider = state.lyricsProvider,
        currentPosition = viewModel.currentPosition,
        positionReader = viewModel::currentPositionMs,
        playbackSpeed = viewModel.playbackSpeed.collectAsState().value,
        timingOffsetMs = state.lyricsOffsetMs,
        lyricsRetimed = state.mvLyricsRetimed,
        isPlaying = state.isPlaying,
        isCasting = isCasting,
        isBuffering = isBuffering,
        onSeek = viewModel::seekToPosition,
    )
}

@Composable
fun LyricsSettingsPreview(
    modifier: Modifier = Modifier,
    songId: String? = null,
    currentLyrics: List<LyricsEntry> = emptyList(),
    currentAgents: Map<String, AgentInfo> = emptyMap(),
    currentSongwriters: List<String> = emptyList(),
    currentProvider: String? = null,
    currentPosition: StateFlow<Long>? = null,
    positionReader: (() -> Long)? = null,
    playbackSpeed: Float = Settings.shared.playbackSpeed,
    timingOffsetMs: Int = 0,
    lyricsRetimed: Boolean = false,
    isPlaying: Boolean = false,
    isCasting: Boolean = false,
    isBuffering: Boolean = false,
    onSeek: (Long, PlaybackSeekSource) -> Unit = { _, _ -> },
) {
    val useCurrentLyrics = useCurrentLyricsForPreview(songId, isPlaying, currentLyrics)
    val repository = remember { KoinPlatform.getKoin().get<LyricsRepository>() }
    var result by remember { mutableStateOf<LyricsProviderResult?>(null) }
    var loading by remember { mutableStateOf(true) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(repository, attempt, useCurrentLyrics, Settings.shared.lyricsYoutubeCaptionsEnabled) {
        if (useCurrentLyrics) return@LaunchedEffect
        loading = true
        try {
            val preview = repository.getPreviewLyrics()
            ensureActive()
            result = preview
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            result = null
        } finally {
            loading = false
        }
    }
    val document = remember(result) { result?.let { LyricsUtils.parseMlxDocument(it.lyrics) } }
    val lyrics = remember(result, document) { document?.lines ?: result?.let { LyricsUtils.parseLyrics(it.lyrics) }.orEmpty() }
    val duration = maxOf(LYRICS_PREVIEW_DURATION_MS, document?.song?.durationMs ?: 0L, lyrics.maxOfOrNull { it.endTime ?: it.time } ?: 0L)
    var seekPosition by remember(result) { mutableLongStateOf(lyrics.firstOrNull { it.text.isNotBlank() }?.time ?: 0L) }
    var position by remember(result) { mutableLongStateOf(seekPosition) }
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val frameInterval = 50.milliseconds
    var previewPlaying by remember { mutableStateOf(false) }
    LaunchedEffect(result, seekPosition, duration, lifecycleState, frameInterval, useCurrentLyrics) {
        if (useCurrentLyrics || result == null || lifecycleState != Lifecycle.State.RESUMED) return@LaunchedEffect
        val started = TimeSource.Monotonic.markNow()
        previewPlaying = true
        try {
            do {
                withPlaybackAnimationFrame(frameInterval) {
                    position = (seekPosition + started.elapsedNow().inWholeMilliseconds).coerceAtMost(duration)
                }
            } while (position < duration)
        } finally {
            previewPlaying = false
        }
    }
    val noLyrics = stringResource(Res.string.lyrics_not_found)
    val autoScroll = stringResource(Res.string.lyrics_auto_scroll_btn)
    val provider = if (useCurrentLyrics) currentProvider else result?.providerName
    val displayedProvider = if (isLocalLyricsProvider(provider)) stringResource(Res.string.local) else provider
    val providerText = displayedProvider?.let { stringResource(Res.string.lyrics_provided_by, it) }.orEmpty()
    val loadingText = stringResource(Res.string.loading)
    // Layered 3D scene: a dark stage fills the whole preview and the actual lyric card
    // floats IN FRONT of it — the real lyric content is dimly visible behind and around
    // the card, and the card casts a soft shadow onto the stage. The tilt applies to the
    // whole scene, so the depth comes from the layers, not from one thin rotated sheet.
    Box(
        modifier =
            modifier.graphicsLayer {
                rotationX = 12f
                rotationY = -20f
                cameraDistance = 16f * density
            },
    ) {
        // Backdrop: the dark glass room with a soft top glow and ghost lyric lines.
        Box(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF141419),
                            Color(0xFF0C0C10),
                        ),
                    ),
                )
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(24.dp)),
        ) {
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.radialGradient(
                            0f to Color.White.copy(alpha = 0.10f),
                            0.6f to Color.White.copy(alpha = 0.03f),
                            1f to Color.Transparent,
                            center = androidx.compose.ui.geometry.Offset(180f, 70f),
                            radius = 900f,
                        ),
                    ),
            )
            // "Isi di belakang": the same lyric content, oversized and dimmed, sitting
            // behind the floating preview card.
            val ghostLines =
                remember(lyrics) {
                    lyrics.map { it.text }.filter { it.isNotBlank() }.take(3)
                }
            if (ghostLines.isNotEmpty()) {
                Column(
                    modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ghostLines.forEachIndexed { index, text ->
                        Text(
                            text = text,
                            style =
                                MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = (30 - index * 4).sp,
                                ),
                            color = Color.White.copy(alpha = 0.12f - index * 0.02f),
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // The preview card floating in front of the stage, casting a soft shadow on it.
        Surface(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(16.dp)
                    .shadow(22.dp, RoundedCornerShape(20.dp), clip = false),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
        ) {
            Column {
                Text(stringResource(Res.string.preview), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 10.dp))
                Box(
                    Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xFF141419),
                                    Color(0xFF0C0C10),
                                ),
                            ),
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp)),
                ) {
                    Box(
                        Modifier
                            .matchParentSize()
                            .background(
                                Brush.radialGradient(
                                    0f to Color.White.copy(alpha = 0.10f),
                                    0.6f to Color.White.copy(alpha = 0.03f),
                                    1f to Color.Transparent,
                                    center = androidx.compose.ui.geometry.Offset(180f, 70f),
                                    radius = 900f,
                                ),
                            ),
                    )
                    when {
                        !useCurrentLyrics && loading -> {
                            Column(
                                Modifier.fillMaxSize().padding(24.dp).semantics { contentDescription = loadingText },
                                verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
                            ) {
                                repeat(3) { index ->
                                    Box(
                                        Modifier
                                            .fillMaxWidth(if (index == 1) 0.6f else 0.85f)
                                            .height(24.dp)
                                            .clip(MaterialTheme.shapes.small)
                                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                    )
                                }
                            }
                        }

                        !useCurrentLyrics && result == null -> {
                            Column(
                                Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(noLyrics, color = Color.White)
                                GlassTextButton(onClick = { attempt++ }) { Text(stringResource(Res.string.retry)) }
                            }
                        }

                        else -> {
                            key(
                                Settings.shared.lyricsAutoScroll,
                                Settings.shared.lyricsNeutralColor,
                                Settings.shared.lyricsAnimationStyle,
                                if (useCurrentLyrics) songId else LYRICS_PREVIEW_VIDEO_ID,
                            ) {
                                LyricsView(
                                    noLyricsText = noLyrics,
                                    autoScrollText = autoScroll,
                                    lyricsProvidedBy = { providerText },
                                    lyrics = if (useCurrentLyrics) currentLyrics else lyrics,
                                    agents = if (useCurrentLyrics) currentAgents else document?.agents.orEmpty(),
                                    songwriters = if (useCurrentLyrics) currentSongwriters else document?.song?.songwriters.orEmpty(),
                                    provider = displayedProvider,
                                    currentPosition = position,
                                    currentPositionFlow = if (useCurrentLyrics) currentPosition else null,
                                    positionReader = if (useCurrentLyrics) positionReader else null,
                                    playbackSpeed = if (useCurrentLyrics) playbackSpeed else 1f,
                                    timingOffsetMs = if (useCurrentLyrics) timingOffsetMs else 0,
                                    isPlaying = if (useCurrentLyrics) isPlaying else previewPlaying,
                                    isCasting = useCurrentLyrics && isCasting,
                                    isBuffering = useCurrentLyrics && isBuffering,
                                    isVisible = lifecycleState == Lifecycle.State.RESUMED,
                                    lyricsRetimed = useCurrentLyrics && lyricsRetimed,
                                    onSeek = { positionMs, source ->
                                        if (useCurrentLyrics) {
                                            if (Settings.shared.lyricsClickToSeek) onSeek(positionMs, source)
                                        } else {
                                            seekPosition = positionMs
                                        }
                                    },
                                    textColor = Color.White,
                                    songId = if (useCurrentLyrics) songId else LYRICS_PREVIEW_VIDEO_ID,
                                    modifier = Modifier.fillMaxSize(),
                                    isLiquidBackground = false,
                                )
                            }
                        }
                    }
                    // Bottom vignette so the lyrics land softly on the dark stage.
                    Box(
                        Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    0.55f to Color.Transparent,
                                    1f to Color.Black.copy(alpha = 0.40f),
                                ),
                            ),
                    )
                }
            }
        }
    }
}
