/**
 * Avyra Studio Video Lirik (Redesigned Obsidian Liquid Glass × Gold Edition)
 *
 * Full-screen interactive editor using the FULL song & ALL synced lyrics:
 * - Selectable export duration (15d / 30d / 60d / Full Lagu) + Start & Duration sliders
 * - 9:16 Story & 16:9 HD aspect ratio toggle matching real MP4 output
 * - Vocal-synced flowing WHITE karaoke fill animation across every word/syllable
 * - 11 distinct visual styles with live animated preview + scrub bar
 * - Sticky bottom Cancel / Render MP4 bar with live progress state
 */

package com.metrolist.shared.ui.components.lyrics

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

private val StudioBg = Color(0xFF07080B)
private val StudioSurface = Color(0xFF12141B)
private val StudioGlass = Color(0xFF181C26).copy(alpha = 0.88f)
private val StudioCardBorder = Color.White.copy(alpha = 0.11f)
private val StudioGold = Color(0xFFE8C678)
private val StudioGoldSoft = Color(0xFFE8C678).copy(alpha = 0.18f)
private val StudioGoldDark = Color(0xFF161108)
private val StudioIce = Color(0xFF8FB8FF)

@Immutable
private data class DurationPreset(
    val id: String,
    val label: String,
    val durationMs: Long?, // null = Full Lagu
)

private val DurationPresets =
    listOf(
        DurationPreset("15", "15d", 15_000L),
        DurationPreset("30", "30d", 30_000L),
        DurationPreset("60", "60d", 60_000L),
        DurationPreset("full", "Full Lagu", null),
    )

@Composable
fun LyricVideoStudioDialog(
    title: String,
    artist: String,
    entries: List<LyricsEntry>,
    artwork: ImageBitmap?,
    fullSongDurationMs: Long,
    initialStartMs: Long = 0L,
    initialEndMs: Long = 0L,
    initialStyle: LyricVideoStyle = LyricVideoStyle.SMOOTH_3D_FLOAT,
    initialAspect: LyricVideoAspect = LyricVideoAspect.PORTRAIT_9_16,
    busy: Boolean,
    errorText: String? = null,
    positionProvider: (() -> Long)? = null,
    isAudioPlaying: Boolean = false,
    onToggleAudioPlay: (() -> Unit)? = null,
    onSeekAudio: ((Long) -> Unit)? = null,
    onRender: (LyricVideoStyle, Long, Long, LyricVideoAspect) -> Unit,
    onDismiss: () -> Unit,
) {
    val hasLiveAudio = positionProvider != null && onToggleAudioPlay != null && onSeekAudio != null

    val rawEntries =
        remember(entries) {
            entries.filter { it.text.isNotBlank() && !it.isBackground && it.time in 0L..14_400_000L }
        }
    val totalSongMs =
        remember(rawEntries, fullSongDurationMs) {
            lyricsFullSongDurationMs(rawEntries, fullSongDurationMs)
        }
    // If the song only has plain (untimed) lyrics where every line has time == 0,
    // distribute timestamps evenly across the full track so the preview & video always flow!
    val cleanEntries =
        remember(rawEntries, totalSongMs) {
            val sorted = rawEntries.sortedBy { it.time }
            val hasRealTiming = sorted.size > 1 && sorted.any { it.time > 0L }
            if (hasRealTiming || sorted.isEmpty()) {
                sorted
            } else {
                val leadInMs = minOf(2_000L, totalSongMs / 10L)
                val usableMs = (totalSongMs - leadInMs).coerceAtLeast(sorted.size * 2_000L)
                val stepMs = usableMs / sorted.size.coerceAtLeast(1)
                sorted.mapIndexed { idx, entry ->
                    val start = leadInMs + idx * stepMs
                    entry.copy(time = start, endTime = start + (stepMs * 9L / 10L))
                }
            }
        }
    val minClipMs = remember(totalSongMs) { minOf(5_000L, totalSongMs) }

    var selectedStyle by remember { mutableStateOf(initialStyle) }
    var selectedAspect by remember { mutableStateOf(initialAspect) }
    var localPreviewPlaying by remember { mutableStateOf(true) }
    val isPreviewPlaying = if (hasLiveAudio) isAudioPlaying else localPreviewPlaying

    // Default to FULL song so users can preview & export any portion or the complete track.
    var selectedPreset by remember {
        mutableStateOf(
            if (initialEndMs > initialStartMs && (initialEndMs - initialStartMs) < totalSongMs - 2_000L) {
                "custom"
            } else {
                "full"
            },
        )
    }
    var clipStartMs by remember(totalSongMs) {
        mutableLongStateOf(
            if (initialStartMs in 0L until (totalSongMs - minClipMs)) initialStartMs else 0L,
        )
    }
    var clipDurationMs by remember(totalSongMs) {
        mutableLongStateOf(
            if (initialEndMs > initialStartMs && (initialEndMs - initialStartMs) <= totalSongMs) {
                (initialEndMs - initialStartMs).coerceIn(minClipMs, totalSongMs - clipStartMs)
            } else {
                totalSongMs
            },
        )
    }

    val safeStartMs = clipStartMs.coerceIn(0L, (totalSongMs - minClipMs).coerceAtLeast(0L))
    val maxDurationFromStart = (totalSongMs - safeStartMs).coerceAtLeast(minClipMs)
    val safeDurationMs = clipDurationMs.coerceIn(minClipMs, maxDurationFromStart)
    val safeEndMs = (safeStartMs + safeDurationMs).coerceAtMost(totalSongMs)
    val durationSec = ((safeDurationMs + 500L) / 1_000L).coerceAtLeast(1L)

    // Start directly at the current song position (if playing inside the clip) or at the first lyric
    // line so the preview moves immediately instead of sitting silently in an empty intro!
    var previewOffsetMs by remember {
        val currentLive = positionProvider?.invoke()?.coerceAtLeast(0L) ?: -1L
        val firstLyricMs = cleanEntries.firstOrNull()?.time ?: 0L
        val initialAbsMs =
            when {
                currentLive in safeStartMs until safeEndMs -> currentLive
                firstLyricMs in safeStartMs until safeEndMs -> firstLyricMs
                else -> safeStartMs
            }
        mutableLongStateOf((initialAbsMs - safeStartMs).coerceIn(0L, (safeDurationMs - 1L).coerceAtLeast(0L)))
    }
    var userScrubbing by remember { mutableStateOf(false) }

    LaunchedEffect(safeStartMs, safeEndMs) {
        if (previewOffsetMs >= safeDurationMs) {
            previewOffsetMs = 0L
        }
    }

    // Smooth 60fps real-time clock synced directly to the live audio player when available.
    LaunchedEffect(hasLiveAudio, isAudioPlaying, localPreviewPlaying, safeStartMs, safeEndMs, safeDurationMs, userScrubbing, busy) {
        if (userScrubbing || busy) return@LaunchedEffect
        var lastFrameMs = withFrameMillis { it }
        var lastSampledPlayerMs = positionProvider?.invoke() ?: (safeStartMs + previewOffsetMs)
        var lastPlayerChangeWallMs = lastFrameMs
        var lastLoopSeekWallMs = 0L
        while (isActive) {
            val nowFrameMs = withFrameMillis { it }
            val dtMs = (nowFrameMs - lastFrameMs).coerceIn(0L, 250L)
            lastFrameMs = nowFrameMs

            if (hasLiveAudio && positionProvider != null) {
                val rawPlayerMs = positionProvider.invoke().coerceAtLeast(0L)
                if (rawPlayerMs != lastSampledPlayerMs) {
                    lastSampledPlayerMs = rawPlayerMs
                    lastPlayerChangeWallMs = nowFrameMs
                }
                val smoothAbsMs =
                    if (isAudioPlaying) {
                        val interp = (nowFrameMs - lastPlayerChangeWallMs).coerceIn(0L, 350L)
                        lastSampledPlayerMs + interp
                    } else {
                        lastSampledPlayerMs
                    }
                if (isAudioPlaying && smoothAbsMs >= safeEndMs && nowFrameMs - lastLoopSeekWallMs > 600L) {
                    lastLoopSeekWallMs = nowFrameMs
                    onSeekAudio?.invoke(safeStartMs)
                    previewOffsetMs = 0L
                } else {
                    previewOffsetMs = (smoothAbsMs - safeStartMs).coerceIn(0L, safeDurationMs)
                }
            } else if (localPreviewPlaying) {
                previewOffsetMs = (previewOffsetMs + dtMs) % safeDurationMs.coerceAtLeast(1_000L)
            }
        }
    }

    val currentPreviewMs = safeStartMs + previewOffsetMs
    val rawActiveIdx =
        remember(cleanEntries, currentPreviewMs) {
            if (cleanEntries.isEmpty()) -1 else cleanEntries.indexOfLast { it.time <= currentPreviewMs }
        }
    val inIntroBeforeFirstLyric = rawActiveIdx < 0 && cleanEntries.isNotEmpty()
    val activeIdx = rawActiveIdx.coerceAtLeast(0)
    val prevLine = if (inIntroBeforeFirstLyric) null else cleanEntries.getOrNull(activeIdx - 1)
    val activeLine = if (inIntroBeforeFirstLyric) null else cleanEntries.getOrNull(activeIdx)
    val nextLine = if (inIntroBeforeFirstLyric) cleanEntries.getOrNull(0) else cleanEntries.getOrNull(activeIdx + 1)
    val nextNextLine = if (inIntroBeforeFirstLyric) cleanEntries.getOrNull(1) else cleanEntries.getOrNull(activeIdx + 2)
    val introCountdownSec =
        if (inIntroBeforeFirstLyric) {
            (((cleanEntries.first().time - currentPreviewMs).coerceAtLeast(0L) + 999L) / 1_000L).toInt()
        } else {
            0
        }
    val activeLineEndMs =
        remember(cleanEntries, activeIdx, totalSongMs) {
            val cur = cleanEntries.getOrNull(activeIdx)
            val nxt = cleanEntries.getOrNull(activeIdx + 1)?.time
            cur?.endTime ?: nxt ?: ((cur?.time ?: 0L) + 4_500L).coerceAtMost(totalSongMs)
        }

    val isFullSong = safeStartMs == 0L && abs(safeDurationMs - totalSongMs) < 1_500L
    val durationLabel = if (isFullSong) "Full (${formatStudioTime(safeDurationMs)})" else "${durationSec}d"

    val togglePreviewPlay: () -> Unit = {
        if (hasLiveAudio) {
            // If current playback position sits outside the chosen segment, jump to start first.
            val cur = positionProvider?.invoke() ?: safeStartMs
            if (!isAudioPlaying && (cur < safeStartMs || cur >= safeEndMs - 300L)) {
                onSeekAudio?.invoke(safeStartMs)
                previewOffsetMs = 0L
            }
            onToggleAudioPlay?.invoke()
        } else {
            localPreviewPlaying = !localPreviewPlaying
        }
    }

    val seekPreviewOffset: (Long) -> Unit = { offsetMs ->
        val clamped = offsetMs.coerceIn(0L, safeDurationMs)
        previewOffsetMs = clamped
        if (hasLiveAudio) {
            onSeekAudio?.invoke(safeStartMs + clamped)
        }
    }

    val haptics = LocalHapticFeedback.current
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Gaya, 1 = Durasi, 2 = Lirik
    var tapFeedbackToken by remember { mutableIntStateOf(0) }
    var tapFeedbackVisible by remember { mutableStateOf(false) }
    val selectedAccent by animateColorAsState(
        targetValue = studioStyleAccent(selectedStyle),
        animationSpec = tween(420),
        label = "studio_accent",
    )
    val styleRowState = rememberLazyListState()
    val lyricsListState = rememberLazyListState()

    LaunchedEffect(tapFeedbackToken) {
        if (tapFeedbackToken > 0) {
            tapFeedbackVisible = true
            delay(650L)
            tapFeedbackVisible = false
        }
    }
    LaunchedEffect(selectedStyle) {
        val idx = LyricVideoStyle.entries.indexOf(selectedStyle).coerceAtLeast(0)
        styleRowState.animateScrollToItem((idx - 1).coerceAtLeast(0))
    }
    LaunchedEffect(activeTab, activeIdx) {
        if (activeTab == 2 && cleanEntries.isNotEmpty() && !userScrubbing) {
            lyricsListState.animateScrollToItem((activeIdx - 1).coerceAtLeast(0))
        }
    }

    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(StudioBg)
                    .statusBarsPadding()
                    .navigationBarsPadding(),
        ) {
            // Soft ambient aura tinted dynamically to the active preset's signature color
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (size.width <= 1f || size.height <= 1f) return@Canvas
                drawCircle(
                    brush =
                        Brush.radialGradient(
                            0f to selectedAccent.copy(alpha = 0.22f),
                            0.48f to selectedAccent.copy(alpha = 0.07f),
                            1f to Color.Transparent,
                            center = Offset(size.width * 0.5f, size.height * 0.34f),
                            radius = size.width * 0.92f,
                        ),
                    radius = size.width * 0.92f,
                    center = Offset(size.width * 0.5f, size.height * 0.34f),
                )
            }

            Column(modifier = Modifier.fillMaxSize()) {
                // ── 1. Compact Pinned Studio Header (saves ~70dp for a larger live preview!) ──
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 14.dp, top = 10.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(0.8.dp, StudioCardBorder, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (artwork != null) {
                            Image(
                                bitmap = artwork,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(MetrolistIcons.Filled.MusicNote, null, tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(18.dp))
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Studio Video Lirik",
                                color = Color.White,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.3).sp,
                                maxLines = 1,
                            )
                            Box(
                                modifier =
                                    Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(StudioGoldSoft)
                                        .border(0.7.dp, StudioGold.copy(alpha = 0.50f), RoundedCornerShape(50))
                                        .padding(horizontal = 6.dp, vertical = 1.5.dp),
                            ) {
                                Text(
                                    text = if (cleanEntries.isNotEmpty()) "${cleanEntries.size} BARIS" else "NO LYRICS",
                                    color = StudioGold,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.5.sp,
                                )
                            }
                        }
                        Text(
                            text = "${title.ifBlank { "Putar lagu terlebih dulu" }} · ${artist.ifBlank { "Avyra Music" }}",
                            color = Color.White.copy(alpha = 0.58f),
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        modifier =
                            Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(0.9.dp, StudioCardBorder, CircleShape)
                                .clickable(enabled = !busy, onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = MetrolistIcons.Filled.Close,
                            contentDescription = "Tutup",
                            tint = Color.White,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }

                // ── 2. Pinned Hero Live Preview Stage (ALWAYS visible while switching presets!) ──
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.Black.copy(alpha = 0.42f))
                                .border(0.8.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(50))
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (isPreviewPlaying) Color(0xFF34D399) else StudioGold),
                        )
                        Text(
                            text =
                                when {
                                    isPreviewPlaying && hasLiveAudio -> "AUDIO LIVE"
                                    isPreviewPlaying -> "PRATINJAU LIVE"
                                    else -> "DIJEDA"
                                },
                            color = Color.White.copy(alpha = 0.88f),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                        )
                    }
                    Row(
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.Black.copy(alpha = 0.48f))
                                .border(0.8.dp, StudioCardBorder, RoundedCornerShape(50))
                                .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        LyricVideoAspect.entries.forEach { aspect ->
                            val selected = aspect == selectedAspect
                            Box(
                                modifier =
                                    Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(if (selected) StudioGold else Color.Transparent)
                                        .clickable(enabled = !busy) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            selectedAspect = aspect
                                        }
                                        .padding(horizontal = 10.dp, vertical = 3.5.dp),
                            ) {
                                Text(
                                    text = aspect.id,
                                    color = if (selected) StudioGoldDark else Color.White.copy(alpha = 0.72f),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }
                }

                BoxWithConstraints(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val availW = maxWidth.coerceAtLeast(1.dp)
                    val availH = maxHeight.coerceAtLeast(1.dp)
                    val targetRatio =
                        if (selectedAspect == LyricVideoAspect.PORTRAIT_9_16) {
                            9f / 16f
                        } else {
                            16f / 9f
                        }
                    val computedW =
                        if (availW / availH > targetRatio) {
                            (availH * targetRatio).coerceAtLeast(1.dp)
                        } else {
                            availW
                        }
                    val computedH = (computedW / targetRatio).coerceAtLeast(1.dp)
                    val viewportMod = Modifier.size(width = computedW, height = computedH)
                    Box(
                        modifier =
                            viewportMod
                                .shadow(
                                    elevation = 20.dp,
                                    shape = RoundedCornerShape(20.dp),
                                    ambientColor = selectedAccent.copy(alpha = 0.45f),
                                    spotColor = selectedAccent.copy(alpha = 0.55f),
                                )
                                .clip(RoundedCornerShape(20.dp))
                                .border(1.2.dp, selectedAccent.copy(alpha = 0.48f), RoundedCornerShape(20.dp))
                                .clickable {
                                    togglePreviewPlay()
                                    tapFeedbackToken++
                                },
                        contentAlignment = Alignment.Center,
                    ) {
                        AnimatedContent(
                            targetState = selectedStyle,
                            transitionSpec = {
                                (fadeIn(tween(220)) + scaleIn(initialScale = 0.97f, animationSpec = tween(220)))
                                    .togetherWith(fadeOut(tween(160)))
                            },
                            label = "studio_preset_transition",
                        ) { stageStyle ->
                            StudioLivePreviewStage(
                                style = stageStyle,
                                title = title,
                                artist = artist,
                                artwork = artwork,
                                prevText = prevLine?.text.orEmpty(),
                                activeEntry = activeLine,
                                activeLineEndMs = activeLineEndMs,
                                nextText = nextLine?.text.orEmpty(),
                                nextNextText = nextNextLine?.text.orEmpty(),
                                currentMs = currentPreviewMs,
                                clipStartMs = safeStartMs,
                                clipEndMs = safeEndMs,
                                isPlaying = isPreviewPlaying,
                                isPortrait = selectedAspect == LyricVideoAspect.PORTRAIT_9_16,
                                inIntroBeforeFirstLyric = inIntroBeforeFirstLyric,
                                introCountdownSec = introCountdownSec,
                                hasLyrics = cleanEntries.isNotEmpty(),
                                activeIndex = activeIdx,
                            )
                        }
                        // Transient tap-to-play/pause glass glyph
                        androidx.compose.animation.AnimatedVisibility(
                            visible = tapFeedbackVisible,
                            enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.85f),
                            exit = fadeOut(tween(240)) + scaleOut(targetScale = 1.08f),
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(54.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.58f))
                                        .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (isPreviewPlaying) MetrolistIcons.Filled.PlayArrow else MetrolistIcons.Filled.Pause,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
                    }
                }

                // ── 3. Compact Transport & Timeline Scrub Bar ──
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .height(34.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.07f))
                                .border(0.7.dp, StudioCardBorder, RoundedCornerShape(50))
                                .clickable { seekPreviewOffset(previewOffsetMs - 5_000L) }
                                .padding(horizontal = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("-5d", color = Color.White.copy(alpha = 0.80f), fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Box(
                        modifier =
                            Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(Color(0xFFF6D98B), StudioGold)))
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    togglePreviewPlay()
                                },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isPreviewPlaying) MetrolistIcons.Filled.Pause else MetrolistIcons.Filled.PlayArrow,
                            contentDescription = if (isPreviewPlaying) "Jeda" else "Putar",
                            tint = StudioGoldDark,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Box(
                        modifier =
                            Modifier
                                .height(34.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.07f))
                                .border(0.7.dp, StudioCardBorder, RoundedCornerShape(50))
                                .clickable { seekPreviewOffset(previewOffsetMs + 5_000L) }
                                .padding(horizontal = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("+5d", color = Color.White.copy(alpha = 0.80f), fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Slider(
                            value = previewOffsetMs.toFloat().coerceIn(0f, safeDurationMs.toFloat()),
                            onValueChange = {
                                userScrubbing = true
                                previewOffsetMs = it.toLong().coerceIn(0L, safeDurationMs)
                            },
                            onValueChangeFinished = {
                                seekPreviewOffset(previewOffsetMs)
                                userScrubbing = false
                            },
                            valueRange = 0f..safeDurationMs.toFloat().coerceAtLeast(1_000f),
                            colors =
                                SliderDefaults.colors(
                                    thumbColor = Color.White,
                                    activeTrackColor = selectedAccent,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.18f),
                                ),
                            modifier = Modifier.height(20.dp),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = formatStudioTime(currentPreviewMs),
                                color = Color.White.copy(alpha = 0.88f),
                                fontSize = 9.8.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "${formatStudioTime(safeStartMs)} – ${formatStudioTime(safeEndMs)}",
                                color = StudioGold,
                                fontSize = 9.8.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                // ── 4. Error Banner (if render failed) ──
                if (!errorText.isNullOrBlank()) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF42161A))
                                .border(1.dp, Color(0xFFFF6B7A).copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = errorText,
                            color = Color(0xFFFFB3BC),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // ── 5. Sleek Tabbed Editor Dock (Gaya / Durasi / Lirik) ──
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(StudioGlass)
                            .border(0.9.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(22.dp))
                            .padding(vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Tab selector pills
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val tabs = listOf("Gaya (${LyricVideoStyle.entries.size})", "Durasi", "Lirik")
                        tabs.forEachIndexed { idx, label ->
                            val selected = activeTab == idx
                            Box(
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (selected) StudioGold.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.04f))
                                        .border(
                                            width = if (selected) 1.dp else 0.7.dp,
                                            color = if (selected) StudioGold.copy(alpha = 0.75f) else StudioCardBorder,
                                            shape = RoundedCornerShape(12.dp),
                                        )
                                        .clickable {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            activeTab = idx
                                        }
                                        .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) StudioGold else Color.White.copy(alpha = 0.70f),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    // Active dock body
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(138.dp),
                    ) {
                        when (activeTab) {
                            0 -> {
                                // Tab 0: Horizontal visual preset swatch cards (live stage stays visible above!)
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    LazyRow(
                                        state = styleRowState,
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                                    ) {
                                        items(LyricVideoStyle.entries, key = { it.id }) { style ->
                                            StudioStyleChipCard(
                                                style = style,
                                                selected = style == selectedStyle,
                                                onClick = {
                                                    if (!busy) {
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        selectedStyle = style
                                                    }
                                                },
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "${selectedStyle.title} — ${selectedStyle.subtitle}",
                                            color = Color.White.copy(alpha = 0.64f),
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }

                            1 -> {
                                // Tab 1: Duration presets + Start & Length sliders
                                Column(
                                    modifier =
                                        Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 12.dp),
                                    verticalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                                    ) {
                                        DurationPresets.forEach { preset ->
                                            val isSelected = selectedPreset == preset.id
                                            Box(
                                                modifier =
                                                    Modifier
                                                        .weight(1f)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(if (isSelected) StudioGold else Color.White.copy(alpha = 0.06f))
                                                        .border(
                                                            0.9.dp,
                                                            if (isSelected) StudioGold else StudioCardBorder,
                                                            RoundedCornerShape(10.dp),
                                                        )
                                                        .clickable(enabled = !busy) {
                                                            selectedPreset = preset.id
                                                            val nextStart: Long
                                                            if (preset.durationMs == null) {
                                                                nextStart = 0L
                                                                clipStartMs = 0L
                                                                clipDurationMs = totalSongMs
                                                            } else {
                                                                val d = preset.durationMs.coerceAtMost(totalSongMs)
                                                                nextStart =
                                                                    if (clipStartMs + d > totalSongMs) {
                                                                        (totalSongMs - d).coerceAtLeast(0L)
                                                                    } else {
                                                                        clipStartMs
                                                                    }
                                                                clipStartMs = nextStart
                                                                clipDurationMs = d
                                                            }
                                                            previewOffsetMs = 0L
                                                            if (hasLiveAudio) onSeekAudio?.invoke(nextStart)
                                                        }
                                                        .padding(vertical = 6.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = preset.label,
                                                    color = if (isSelected) StudioGoldDark else Color.White.copy(alpha = 0.88f),
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                    val startMax = (totalSongMs - minClipMs).coerceAtLeast(0L).toFloat()
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text("Mulai", color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp, modifier = Modifier.width(46.dp))
                                        Slider(
                                            value = safeStartMs.toFloat().coerceIn(0f, startMax),
                                            enabled = !busy && startMax > 0f,
                                            onValueChange = { v ->
                                                val nextStart = v.toLong().coerceIn(0L, (totalSongMs - minClipMs).coerceAtLeast(0L))
                                                clipStartMs = nextStart
                                                val cap = (totalSongMs - nextStart).coerceAtLeast(minClipMs)
                                                if (clipDurationMs > cap) clipDurationMs = cap
                                                selectedPreset = "custom"
                                                previewOffsetMs = 0L
                                            },
                                            onValueChangeFinished = { if (hasLiveAudio) onSeekAudio?.invoke(safeStartMs) },
                                            valueRange = 0f..startMax.coerceAtLeast(1f),
                                            colors = SliderDefaults.colors(thumbColor = StudioGold, activeTrackColor = StudioGold, inactiveTrackColor = Color.White.copy(alpha = 0.16f)),
                                            modifier = Modifier.weight(1f).height(24.dp),
                                        )
                                        Text(formatStudioTime(safeStartMs), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text("Durasi", color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp, modifier = Modifier.width(46.dp))
                                        Slider(
                                            value = safeDurationMs.toFloat().coerceIn(minClipMs.toFloat(), maxDurationFromStart.toFloat()),
                                            enabled = !busy && maxDurationFromStart > minClipMs,
                                            onValueChange = { v ->
                                                clipDurationMs = v.toLong().coerceIn(minClipMs, maxDurationFromStart)
                                                selectedPreset = if (safeStartMs == 0L && abs(clipDurationMs - totalSongMs) < 1_500L) "full" else "custom"
                                            },
                                            valueRange = minClipMs.toFloat()..maxDurationFromStart.toFloat().coerceAtLeast(minClipMs.toFloat() + 1f),
                                            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color.White.copy(alpha = 0.16f)),
                                            modifier = Modifier.weight(1f).height(24.dp),
                                        )
                                        Text(formatStudioTime(safeDurationMs), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                    Text(
                                        text = "Output: MP4 H.264 (${selectedAspect.width}×${selectedAspect.height}) · audio AAC asli · seamless loop",
                                        color = Color.White.copy(alpha = 0.48f),
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            else -> {
                                // Tab 2: Interactive synced lyric jumper (tap line to jump, or set clip start!)
                                if (cleanEntries.isEmpty()) {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text("Belum ada lirik sinkron untuk lagu ini", color = Color.White.copy(alpha = 0.55f), fontSize = 12.sp)
                                    }
                                } else {
                                    LazyColumn(
                                        state = lyricsListState,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        itemsIndexed(cleanEntries, key = { i, e -> "$i-${e.time}" }) { idx, entry ->
                                            val isCurrentLine = !inIntroBeforeFirstLyric && idx == activeIdx
                                            Row(
                                                modifier =
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(if (isCurrentLine) StudioGold.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.03f))
                                                        .border(
                                                            0.7.dp,
                                                            if (isCurrentLine) StudioGold.copy(alpha = 0.55f) else Color.Transparent,
                                                            RoundedCornerShape(10.dp),
                                                        )
                                                        .clickable {
                                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            val target = entry.time.coerceIn(0L, totalSongMs)
                                                            if (target !in safeStartMs..safeEndMs) {
                                                                val nextStart = (target - 500L).coerceIn(0L, (totalSongMs - minClipMs).coerceAtLeast(0L))
                                                                clipStartMs = nextStart
                                                                val cap = (totalSongMs - nextStart).coerceAtLeast(minClipMs)
                                                                if (clipDurationMs > cap) clipDurationMs = cap
                                                                selectedPreset = "custom"
                                                                previewOffsetMs = (target - nextStart).coerceIn(0L, safeDurationMs)
                                                                if (hasLiveAudio) onSeekAudio?.invoke(target)
                                                            } else {
                                                                seekPreviewOffset((target - safeStartMs).coerceIn(0L, safeDurationMs))
                                                            }
                                                        }
                                                        .padding(horizontal = 9.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Text(
                                                    text = formatStudioTime(entry.time),
                                                    color = if (isCurrentLine) StudioGold else Color.White.copy(alpha = 0.45f),
                                                    fontSize = 10.sp,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                Text(
                                                    text = entry.text,
                                                    color = if (isCurrentLine) Color.White else Color.White.copy(alpha = 0.72f),
                                                    fontSize = 11.8.sp,
                                                    fontWeight = if (isCurrentLine) FontWeight.Bold else FontWeight.Normal,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Text(
                                                    text = "Mulai",
                                                    color = StudioGold.copy(alpha = 0.85f),
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier =
                                                        Modifier
                                                            .clip(RoundedCornerShape(6.dp))
                                                            .background(StudioGold.copy(alpha = 0.14f))
                                                            .clickable(enabled = !busy) {
                                                                val ns = entry.time.coerceIn(0L, (totalSongMs - minClipMs).coerceAtLeast(0L))
                                                                clipStartMs = ns
                                                                val cap = (totalSongMs - ns).coerceAtLeast(minClipMs)
                                                                if (clipDurationMs > cap) clipDurationMs = cap
                                                                selectedPreset = "custom"
                                                                previewOffsetMs = 0L
                                                                if (hasLiveAudio) onSeekAudio?.invoke(ns)
                                                            }
                                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // ── 6. Obsidian Liquid Glass Sticky Bottom Render Bar ──
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF0A0C12))
                            .border(0.8.dp, Color.White.copy(alpha = 0.08f))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier =
                            Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(15.dp))
                                .background(Color.White.copy(alpha = 0.07f))
                                .border(0.9.dp, StudioCardBorder, RoundedCornerShape(15.dp))
                                .clickable(enabled = !busy, onClick = onDismiss)
                                .padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Batal",
                            color = Color.White.copy(alpha = 0.88f),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .height(48.dp)
                                .shadow(
                                    elevation = if (busy || cleanEntries.isEmpty()) 0.dp else 12.dp,
                                    shape = RoundedCornerShape(15.dp),
                                    ambientColor = StudioGold.copy(alpha = 0.45f),
                                    spotColor = StudioGold.copy(alpha = 0.55f),
                                )
                                .clip(RoundedCornerShape(15.dp))
                                .background(
                                    if (busy || cleanEntries.isEmpty()) {
                                        Brush.horizontalGradient(listOf(StudioGold.copy(alpha = 0.42f), StudioGold.copy(alpha = 0.34f)))
                                    } else {
                                        Brush.horizontalGradient(listOf(Color(0xFFF6D98B), StudioGold, Color(0xFFD8A64B)))
                                    },
                                )
                                .clickable(enabled = !busy && cleanEntries.isNotEmpty()) {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    if (hasLiveAudio && isAudioPlaying) {
                                        onToggleAudioPlay?.invoke()
                                    }
                                    onRender(selectedStyle, safeStartMs, safeEndMs, selectedAspect)
                                },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (busy) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                CircularProgressIndicator(
                                    color = StudioGoldDark,
                                    strokeWidth = 2.4.dp,
                                    modifier = Modifier.size(17.dp),
                                )
                                Text(
                                    text = "Merender video...",
                                    color = StudioGoldDark,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "Render MP4 · $durationLabel",
                                    color = StudioGoldDark,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    lineHeight = 16.sp,
                                )
                                Text(
                                    text = "${selectedAspect.id} · ${selectedStyle.title}",
                                    color = StudioGoldDark.copy(alpha = 0.78f),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = 11.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun studioStyleAccent(style: LyricVideoStyle): Color =
    when (style) {
        LyricVideoStyle.CASSETTE_CD -> Color(0xFFFF7A2E)
        LyricVideoStyle.NORMAL -> StudioIce
        LyricVideoStyle.CODE_STYLE -> Color(0xFF4ADE80)
        LyricVideoStyle.CYBER_ORBIT -> Color(0xFF00E5FF)
        LyricVideoStyle.GOOGLE_LYRICS -> Color(0xFF7C4DFF)
        LyricVideoStyle.MULTI_APP_KINETIC -> Color(0xFFFB7185)
        LyricVideoStyle.GOOGLE_TRANSLATE_3D -> Color(0xFF60A5FA)
        LyricVideoStyle.BRAT_LYRIC -> Color(0xFF8ACE00)
        LyricVideoStyle.RAIN_AND_GLASS -> Color(0xFF7DD3FC)
        LyricVideoStyle.SMOOTH_3D_FLOAT -> StudioGold
        LyricVideoStyle.MOTION_POSTER -> Color(0xFFF472B6)
    }

private fun studioStyleBgPair(style: LyricVideoStyle): Pair<Color, Color> =
    when (style) {
        LyricVideoStyle.CASSETTE_CD -> Color(0xFF2B140C) to Color(0xFF0E0908)
        LyricVideoStyle.NORMAL -> Color(0xFF1A2844) to Color(0xFF090D16)
        LyricVideoStyle.CODE_STYLE -> Color(0xFF0B241A) to Color(0xFF070C12)
        LyricVideoStyle.CYBER_ORBIT -> Color(0xFF082436) to Color(0xFF120B24)
        LyricVideoStyle.GOOGLE_LYRICS -> Color(0xFF251A48) to Color(0xFF0E101E)
        LyricVideoStyle.MULTI_APP_KINETIC -> Color(0xFF2A1426) to Color(0xFF0B1424)
        LyricVideoStyle.GOOGLE_TRANSLATE_3D -> Color(0xFF0B2A63) to Color(0xFF060B18)
        LyricVideoStyle.BRAT_LYRIC -> Color(0xFF8ACE00) to Color(0xFF5D9200)
        LyricVideoStyle.RAIN_AND_GLASS -> Color(0xFF102A3E) to Color(0xFF08121E)
        LyricVideoStyle.SMOOTH_3D_FLOAT -> Color(0xFF2E2414) to Color(0xFF090B12)
        LyricVideoStyle.MOTION_POSTER -> Color(0xFF3E1038) to Color(0xFF1A0814)
    }

@Composable
private fun StudioStyleChipCard(
    style: LyricVideoStyle,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val accent = studioStyleAccent(style)
    val (bgTop, bgBot) = studioStyleBgPair(style)
    val isLight = style == LyricVideoStyle.BRAT_LYRIC
    Box(
        modifier =
            Modifier
                .width(88.dp)
                .height(106.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(Brush.verticalGradient(listOf(bgTop, bgBot)))
                .border(
                    width = if (selected) 2.dp else 0.9.dp,
                    color = if (selected) StudioGold else Color.White.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(15.dp),
                )
                .clickable(onClick = onClick)
                .padding(7.dp),
    ) {
        // Subtle glow dot matching preset accent
        Canvas(modifier = Modifier.fillMaxSize()) {
                if (size.width <= 1f || size.height <= 1f) return@Canvas
            drawCircle(
                color = accent.copy(alpha = if (isLight) 0.25f else 0.32f),
                radius = size.minDimension * 0.48f,
                center = Offset(size.width * 0.5f, size.height * 0.36f),
            )
            // Mini stylized lyric bars silhouette inside swatch
            val barColor = if (isLight) Color(0xFF0A0B0E).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.78f)
            drawRoundRect(barColor, Offset(size.width * 0.14f, size.height * 0.32f), Size(size.width * 0.72f, 4.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()))
            drawRoundRect(barColor.copy(alpha = 0.45f), Offset(size.width * 0.24f, size.height * 0.44f), Size(size.width * 0.52f, 3.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()))
        }
        // Top badge + checkmark
        Row(
            modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = style.badge ?: "✦",
                color = if (isLight) Color(0xFF0A0B0E) else accent,
                fontSize = 8.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
            )
            if (selected) {
                Box(
                    modifier = Modifier.size(16.dp).clip(CircleShape).background(StudioGold),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(MetrolistIcons.Filled.Check, null, tint = StudioGoldDark, modifier = Modifier.size(10.dp))
                }
            }
        }
        // Bottom preset title
        Text(
            text = style.title,
            color = if (isLight) Color(0xFF0A0B0E) else Color.White,
            fontSize = 9.8.sp,
            fontWeight = FontWeight.ExtraBold,
            lineHeight = 11.5.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart),
        )
    }
}

/**
 * Live vocal-synced flowing WHITE lyric fill:
 * Uses word-level timestamps when available, or smoothly sweeps across the line duration
 * when only line-level timestamps exist — unsung words stay soft translucent white,
 * the active word fills left-to-right with glowing pure white, and sung words stay crisp white.
 */
@Composable
private fun WhiteFlowingLyricLine(
    entry: LyricsEntry?,
    lineEndMs: Long,
    currentMs: Long,
    fontSize: TextUnit,
    textAlign: TextAlign = TextAlign.Center,
    maxLines: Int = 3,
    darkTextMode: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val text = entry?.text.orEmpty()
    if (text.isBlank()) return
    val annotated =
        remember(entry, lineEndMs, currentMs, darkTextMode) {
            buildWhiteFlowingLyric(
                entry = entry,
                lineEndMs = lineEndMs,
                currentMs = currentMs,
                darkTextMode = darkTextMode,
            )
        }
    Text(
        text = annotated,
        fontSize = fontSize,
        fontWeight = FontWeight.ExtraBold,
        lineHeight = fontSize * 1.18f,
        textAlign = textAlign,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        style = TextStyle.Default,
        modifier = modifier,
    )
}

private fun buildWhiteFlowingLyric(
    entry: LyricsEntry?,
    lineEndMs: Long,
    currentMs: Long,
    darkTextMode: Boolean,
): AnnotatedString {
    val text = entry?.text.orEmpty()
    if (text.isEmpty() || entry == null) return AnnotatedString(text)
    val sungColor = if (darkTextMode) Color(0xFF0A0B0E) else Color.White
    val flowColor = if (darkTextMode) Color(0xFF2B2F3A) else Color(0xFFFFFFFF)
    val unsungColor = if (darkTextMode) Color(0xFF0A0B0E).copy(alpha = 0.25f) else Color.White.copy(alpha = 0.34f)
    val sungGlow = if (darkTextMode) null else Shadow(color = Color.White.copy(alpha = 0.55f), offset = Offset.Zero, blurRadius = 12f)

    // Check if entry carries real word-by-word timestamps.
    val validWords = entry.words?.filter { !it.isBackground && !it.isLineTimed && it.startTime.isFinite() && it.endTime.isFinite() }.orEmpty()
    if (validWords.isNotEmpty()) {
        val firstWordMs = (validWords.first().startTime * 1000.0).toLong()
        val delta = entry.time - firstWordMs
        if (abs(delta) <= 5_000L) {
            return buildAnnotatedString {
                append(text)
                addStyle(SpanStyle(color = unsungColor), 0, text.length)
                var cursor = 0
                for (w in validWords) {
                    val core = w.text.trim()
                    if (core.isEmpty()) continue
                    val at = text.indexOf(core, cursor)
                    if (at < 0) continue
                    val wStart = (w.startTime * 1000.0).toLong() + delta
                    val wEnd = maxOf((w.endTime * 1000.0).toLong() + delta, wStart + 180L)
                    val progress = ((currentMs - wStart).toFloat() / (wEnd - wStart)).coerceIn(0f, 1f)
                    if (progress >= 1f) {
                        addStyle(SpanStyle(color = sungColor, shadow = sungGlow), at, at + core.length)
                    } else if (progress > 0f) {
                        val split = at + (core.length * progress).toInt()
                        if (split > at) addStyle(SpanStyle(color = sungColor, shadow = sungGlow), at, split)
                        val partial = (core.length * progress) - (split - at)
                        if (split < at + core.length) {
                            addStyle(SpanStyle(color = lerpStudioColor(unsungColor, flowColor, partial)), split, split + 1)
                        }
                    }
                    cursor = at + core.length
                }
            }
        }
    }

    // Smooth fallback interpolation across the full line duration when only line-level timing exists.
    val startMs = entry.time
    val spanMs = (lineEndMs - startMs).coerceAtLeast(800L)
    val lineProgress = ((currentMs - startMs).toFloat() / spanMs).coerceIn(0f, 1f)
    val charFloat = text.length * lineProgress
    val fullChars = floor(charFloat).toInt().coerceIn(0, text.length)
    val frac = (charFloat - fullChars).coerceIn(0f, 1f)

    return buildAnnotatedString {
        append(text)
        addStyle(SpanStyle(color = unsungColor), 0, text.length)
        if (fullChars > 0) addStyle(SpanStyle(color = sungColor, shadow = sungGlow), 0, fullChars)
        if (fullChars < text.length && frac > 0.01f) {
            addStyle(SpanStyle(color = lerpStudioColor(unsungColor, flowColor, frac)), fullChars, fullChars + 1)
        }
    }
}

private fun lerpStudioColor(
    a: Color,
    b: Color,
    t: Float,
): Color {
    val k = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * k,
        green = a.green + (b.green - a.green) * k,
        blue = a.blue + (b.blue - a.blue) * k,
        alpha = a.alpha + (b.alpha - a.alpha) * k,
    )
}

@Composable
private fun StudioLivePreviewStage(
    style: LyricVideoStyle,
    title: String,
    artist: String,
    artwork: ImageBitmap?,
    prevText: String,
    activeEntry: LyricsEntry?,
    activeLineEndMs: Long,
    nextText: String,
    nextNextText: String,
    currentMs: Long,
    clipStartMs: Long,
    clipEndMs: Long,
    isPlaying: Boolean,
    isPortrait: Boolean,
    inIntroBeforeFirstLyric: Boolean = false,
    introCountdownSec: Int = 0,
    hasLyrics: Boolean = true,
    activeIndex: Int = 0,
) {
    val infinite = rememberInfiniteTransition(label = "studio_preview_v4")
    val spinDeg by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(16_000, easing = LinearEasing), RepeatMode.Restart),
        label = "spin",
    )
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(8_000, easing = LinearEasing), RepeatMode.Restart),
        label = "pulse",
    )
    val activeAngle = if (isPlaying) spinDeg else 28f
    val activePulse = if (isPlaying) pulse else 0.9f
    // Smooth 0..1 sine wave with zero-velocity turnaround (eliminates harsh abs(sin) kinks)
    fun smoothWave(rad: Float): Float = 0.5f - 0.5f * cos(rad)
    val progressFrac =
        if (clipEndMs > clipStartMs) {
            ((currentMs - clipStartMs).toFloat() / (clipEndMs - clipStartMs)).coerceIn(0f, 1f)
        } else {
            0f
        }
    val headlineSize = if (isPortrait) 15.5.sp else 17.sp
    val displayTitle = title.ifBlank { "Avyra Track" }
    val displayArtist = artist.ifBlank { "Avyra Music" }
    val fallbackStatusText =
        when {
            inIntroBeforeFirstLyric -> "♪ Intro · masuk ${introCountdownSec}d"
            !hasLyrics -> "Belum ada lirik sinkron"
            else -> displayTitle
        }

    when (style) {
        LyricVideoStyle.CASSETTE_CD -> {
            Box(modifier = Modifier.fillMaxSize().background(Color(0xFF120C0A))) {
                if (artwork != null) {
                    Image(artwork, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().alpha(0.32f))
                }
                // Warm tungsten ambient backlight glow
                Canvas(modifier = Modifier.fillMaxSize()) {
                if (size.width <= 1f || size.height <= 1f) return@Canvas
                    drawCircle(
                        brush = Brush.radialGradient(
                            0f to Color(0xFFFF7A2E).copy(alpha = 0.38f),
                            0.55f to Color(0xFFFF3D00).copy(alpha = 0.14f),
                            1f to Color.Transparent,
                            center = Offset(size.width * 0.72f, size.height * 0.25f),
                            radius = size.width * 0.90f,
                        ),
                        radius = size.width * 0.90f,
                        center = Offset(size.width * 0.72f, size.height * 0.25f),
                    )
                }
                // Iridescent Holographic Laser CD peeking behind cassette deck
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = if (isPortrait) 18.dp else 8.dp)
                            .size(if (isPortrait) 118.dp else 86.dp)
                            .graphicsLayer {
                                translationX = if (isPortrait) 40f else 56f
                                rotationZ = activeAngle
                            }
                            .clip(CircleShape)
                            .background(
                                Brush.sweepGradient(
                                    listOf(
                                        Color(0xFFFF5E9C),
                                        Color(0xFFFFE066),
                                        Color(0xFF5CE1E6),
                                        Color(0xFFA78BFA),
                                        Color(0xFFFF7A2E),
                                        Color(0xFFFF5E9C),
                                    ),
                                ),
                            )
                            .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                if (size.width <= 1f || size.height <= 1f) return@Canvas
                        for (fr in floatArrayOf(0.84f, 0.72f, 0.60f)) {
                            drawCircle(Color.White.copy(alpha = 0.26f), size.minDimension * fr * 0.5f, style = Stroke(0.8.dp.toPx()))
                        }
                        drawArc(Color.White.copy(alpha = 0.30f), -35f, 36f, true)
                    }
                    if (artwork != null) {
                        Image(artwork, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().padding(10.dp).clip(CircleShape).alpha(0.75f))
                    }
                    Box(Modifier.size(24.dp).clip(CircleShape).background(Color(0xFF141112)).border(2.dp, Color.White, CircleShape), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(9.dp).clip(CircleShape).background(Color(0xFF0A0809)))
                    }
                }

                Column(
                    modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 12.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Slight 3D-tilted Acrylic Cassette Deck with extruded edge, rivets, toothed reels & 10-bar VU meter
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth(0.95f)
                                .graphicsLayer {
                                    rotationZ = -2.2f
                                    rotationX = 6f
                                    cameraDistance = (10f * density).coerceAtLeast(8f)
                                },
                    ) {
                        // Dark extruded chassis backing slab
                        Box(
                            modifier =
                                Modifier
                                    .matchParentSize()
                                    .graphicsLayer { translationX = 5f; translationY = 6f }
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFF0D0A0A)),
                        )
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Brush.verticalGradient(listOf(Color(0xFF2B2224), Color(0xFF161214))))
                                    .border(1.5.dp, Color(0xFFFF8A3D).copy(alpha = 0.88f), RoundedCornerShape(14.dp))
                                    .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            // Cream vintage tape label with orange stripe
                            Column(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFFF4E8D1)),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 3.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("SIDE A • C-90", color = Color(0xFFC2410C), fontSize = 7.5.sp, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace)
                                    Text("AVYRA HI-FI", color = Color(0xFF1E191B), fontSize = 7.2.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.5.sp)
                                }
                                Box(Modifier.fillMaxWidth().height(2.5.dp).background(Color(0xFFEA580C)))
                            }
                            // Recessed glass tape window with dual toothed reels, brown tape strip & 10-bar stereo VU meter
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF0B090A))
                                        .border(0.8.dp, Color(0xFFFFB454).copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                repeat(2) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFF421E10)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Canvas(
                                            modifier = Modifier.size(24.dp).graphicsLayer { rotationZ = activeAngle },
                                        ) {
                                            drawCircle(Color(0xFF2A2226))
                                            drawCircle(Color(0xFFFFB454), style = Stroke(2.dp.toPx()))
                                            val r = size.minDimension * 0.5f
                                            for (k in 0 until 6) {
                                                val a = k * 60f * PI.toFloat() / 180f
                                                drawLine(
                                                    Color(0xFFFFD28C),
                                                    Offset(center.x + cos(a) * r * 0.35f, center.y + sin(a) * r * 0.35f),
                                                    Offset(center.x + cos(a) * r * 0.85f, center.y + sin(a) * r * 0.85f),
                                                    strokeWidth = 1.6.dp.toPx(),
                                                )
                                            }
                                            drawCircle(Color(0xFFFF7A2E), r * 0.32f)
                                        }
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("▶ ${formatStudioTime(currentMs)}", color = Color(0xFFFFB454), fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace)
                                    Row(horizontalArrangement = Arrangement.spacedBy(1.8.dp)) {
                                        repeat(10) { b ->
                                            val lit = b < (3 + (smoothWave(activePulse * 2f - b * 0.48f) * 6.5f).toInt())
                                            val c = if (b < 5) Color(0xFF34D399) else if (b < 8) Color(0xFFFBBF24) else Color(0xFFEF4444)
                                            Box(Modifier.size(width = 3.2.dp, height = 6.dp).clip(RoundedCornerShape(1.dp)).background(if (lit) c else c.copy(alpha = 0.18f)))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (activeEntry != null) {
                        WhiteFlowingLyricLine(activeEntry, activeLineEndMs, currentMs, headlineSize, TextAlign.Center)
                    } else {
                        Text(fallbackStatusText, color = Color(0xFFFFB454), fontSize = 13.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    }
                    if (nextText.isNotBlank()) {
                        Text(nextText, color = Color(0xFFFFD8B0).copy(alpha = 0.48f), fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                StudioStageBottomStrip(displayTitle, displayArtist, progressFrac, isLight = false, modifier = Modifier.align(Alignment.BottomCenter))
            }
            return
        }

        LyricVideoStyle.CODE_STYLE -> {
            val activeText = activeEntry?.text ?: fallbackStatusText
            val lineStart = activeEntry?.time ?: currentMs
            val typedCount =
                if (activeEntry != null) {
                    val span = (activeLineEndMs - lineStart).coerceAtLeast(1_200L)
                    val p = ((currentMs - lineStart).toFloat() / (span * 0.72f)).coerceIn(0f, 1f)
                    (activeText.length * p).roundToInt().coerceIn(0, activeText.length)
                } else {
                    activeText.length
                }
            val cursor = if (((activePulse / (2f * PI.toFloat()) * 8f).toInt() % 2) == 0 || !isPlaying) "▋" else " "
            Box(modifier = Modifier.fillMaxSize().background(Color(0xFF090D14))) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                if (size.width <= 1f || size.height <= 1f) return@Canvas
                    drawCircle(
                        brush = Brush.radialGradient(
                            0f to Color(0xFF34D399).copy(alpha = 0.18f),
                            0.55f to Color(0xFF38BDF8).copy(alpha = 0.10f),
                            1f to Color.Transparent,
                            center = Offset(size.width * 0.5f, size.height * 0.45f),
                            radius = size.width * 0.9f,
                        ),
                        radius = size.width * 0.9f,
                        center = Offset(size.width * 0.5f, size.height * 0.45f),
                    )
                    // Subtle cyber dot matrix grid
                    val step = 18.dp.toPx()
                    var gx = step * 0.6f
                    while (gx < size.width) {
                        var gy = step * 0.6f
                        while (gy < size.height) {
                            drawCircle(Color(0xFF94A3B8).copy(alpha = 0.12f), 0.9.dp.toPx(), Offset(gx, gy))
                            gy += step
                        }
                        gx += step
                    }
                }
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .matchParentSize()
                                .graphicsLayer { translationX = 4f; translationY = 6f }
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.Black.copy(alpha = 0.55f)),
                    )
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF161B22))
                                .border(1.dp, Color(0xFF30363D), RoundedCornerShape(14.dp)),
                    ) {
                        // Multi-tab bar
                        Row(
                            modifier = Modifier.fillMaxWidth().background(Color(0xFF0D1117)).padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFFFF5F56)))
                            Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFFFFBD2E)))
                            Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFF27C93F)))
                            Spacer(Modifier.width(4.dp))
                            Column(
                                modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(Color(0xFF161B22)),
                            ) {
                                Box(Modifier.fillMaxWidth().height(1.5.dp).background(Color(0xFF38BDF8)))
                                Text("lyrics.kt", color = Color(0xFFE6EDF3), fontSize = 7.8.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                            }
                            Text("beat.ts", color = Color(0xFF7D8590), fontSize = 7.6.sp, fontFamily = FontFamily.Monospace)
                        }
                        // Code area with numbered gutter & highlighted active vocal execution block
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text("01  import { vocal } from 'avyra'", color = Color(0xFFD2A8FF), fontSize = 7.8.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("02  // $displayTitle · $displayArtist", color = Color(0xFF8B949E), fontSize = 7.6.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("03  const bpm = 128; // Hi-Res", color = Color(0xFF79C0FF), fontSize = 7.8.sp, fontFamily = FontFamily.Monospace, maxLines = 1)
                            if (prevText.isNotBlank()) {
                                Text("04  // prev: $prevText", color = Color(0xFF6E7681), fontSize = 7.4.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFF1F6FEB).copy(alpha = 0.24f))
                                        .border(0.8.dp, Color(0xFF38BDF8).copy(alpha = 0.55f), RoundedCornerShape(6.dp)),
                            ) {
                                Box(Modifier.width(2.5.dp).height(54.dp).background(Color(0xFF38BDF8)))
                                Text(
                                    text = "05  vocal.sing(\n      \"${activeText.take(typedCount)}$cursor\"\n    );",
                                    color = Color(0xFF7EE787),
                                    fontSize = if (isPortrait) 11.4.sp else 12.2.sp,
                                    lineHeight = 14.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 5,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                                )
                            }
                            if (nextText.isNotBlank()) {
                                Text("06  // next → \"$nextText\"", color = Color(0xFFF2CC60).copy(alpha = 0.72f), fontSize = 7.6.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        // VS Code Status Bar
                        Row(
                            modifier = Modifier.fillMaxWidth().background(Color(0xFF1F6FEB)).padding(horizontal = 8.dp, vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("⎇ main*  ● LIVE SYNC", color = Color.White, fontSize = 6.8.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                            Text("UTF-8  Kotlin  60fps", color = Color.White.copy(alpha = 0.92f), fontSize = 6.8.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
                StudioStageBottomStrip(displayTitle, displayArtist, progressFrac, isLight = false, modifier = Modifier.align(Alignment.BottomCenter))
            }
            return
        }

        LyricVideoStyle.CYBER_ORBIT -> {
            Box(modifier = Modifier.fillMaxSize().background(Color(0xFF030712))) {
                if (artwork != null) {
                    Image(artwork, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().alpha(0.24f))
                }
                Canvas(modifier = Modifier.fillMaxSize()) {
                if (size.width <= 1f || size.height <= 1f) return@Canvas
                    // Perspective cyber floor grid at bottom horizon
                    val horizonY = size.height * 0.68f
                    for (i in -5..5) {
                        drawLine(
                            Color(0xFF00E5FF).copy(alpha = 0.22f),
                            Offset(size.width * 0.5f + i * 14f, horizonY),
                            Offset(size.width * 0.5f + i * 68f, size.height),
                            strokeWidth = 0.8.dp.toPx(),
                        )
                    }
                    for (r in 0..4) {
                        val fy = horizonY + r * r * 6.5f
                        drawLine(Color(0xFF00E5FF).copy(alpha = 0.14f + r * 0.05f), Offset(0f, fy), Offset(size.width, fy), strokeWidth = 0.8.dp.toPx())
                    }
                    // Neon nebula glow
                    val cx = size.width / 2f
                    val cy = size.height * 0.34f
                    val r = minOf(size.width, size.height) * 0.25f
                    drawCircle(
                        brush = Brush.radialGradient(
                            0f to Color(0xFF00E5FF).copy(alpha = 0.28f),
                            0.5f to Color(0xFFD946EF).copy(alpha = 0.14f),
                            1f to Color.Transparent,
                            center = Offset(cx, cy),
                            radius = size.width * 0.8f,
                        ),
                        radius = size.width * 0.8f,
                        center = Offset(cx, cy),
                    )
                    // 36 radial degree tick marks
                    for (t in 0 until 36) {
                        val a = (t * 10f) * PI.toFloat() / 180f
                        val rIn = r * 1.18f
                        val rOut = if (t % 3 == 0) r * 1.34f else r * 1.25f
                        drawLine(
                            color = if (t % 3 == 0) Color(0xFF00E5FF) else Color(0xFF00E5FF).copy(alpha = 0.36f),
                            start = Offset(cx + cos(a) * rIn, cy + sin(a) * rIn),
                            end = Offset(cx + cos(a) * rOut, cy + sin(a) * rOut),
                            strokeWidth = if (t % 3 == 0) 1.8.dp.toPx() else 0.8.dp.toPx(),
                        )
                    }
                    // Radar sweep cone arc
                    drawArc(
                        Color(0xFF00E5FF).copy(alpha = 0.22f),
                        activeAngle - 48f,
                        48f,
                        true,
                        Offset(cx - r * 1.3f, cy - r * 1.3f),
                        Size(r * 2.6f, r * 2.6f),
                    )
                    // Counter-rotating segmented orbital rings + 2 glowing satellites
                    drawCircle(Color.White.copy(alpha = 0.24f), r * 0.92f, Offset(cx, cy), style = Stroke(0.8.dp.toPx()))
                    drawArc(Color(0xFF00E5FF), activeAngle, 125f, false, Offset(cx - r * 1.08f, cy - r * 1.08f), Size(r * 2.16f, r * 2.16f), style = Stroke(2.8.dp.toPx()))
                    drawArc(Color(0xFF00E5FF), activeAngle + 195f, 70f, false, Offset(cx - r * 1.08f, cy - r * 1.08f), Size(r * 2.16f, r * 2.16f), style = Stroke(2.2.dp.toPx()))
                    drawArc(Color(0xFFD946EF), -activeAngle, 110f, false, Offset(cx - r * 1.42f, cy - r * 1.42f), Size(r * 2.84f, r * 2.84f), style = Stroke(2.dp.toPx()))
                    val rad1 = activeAngle * PI.toFloat() / 180f
                    val s1 = Offset(cx + cos(rad1) * r * 1.08f, cy + sin(rad1) * r * 1.08f)
                    drawCircle(Color(0xFF00E5FF).copy(alpha = 0.35f), 8.dp.toPx(), s1)
                    drawCircle(Color.White, 3.2.dp.toPx(), s1)
                    val rad2 = -activeAngle * PI.toFloat() / 180f
                    val s2 = Offset(cx + cos(rad2) * r * 1.42f, cy + sin(rad2) * r * 1.42f)
                    drawCircle(Color(0xFFD946EF).copy(alpha = 0.35f), 7.dp.toPx(), s2)
                    drawCircle(Color(0xFFF472B6), 3.dp.toPx(), s2)
                    // Sharp corner HUD reticle brackets
                    val m = 9.dp.toPx()
                    val bl = 15.dp.toPx()
                    val hc = Color(0xFF00E5FF)
                    drawLine(hc, Offset(m, m), Offset(m + bl, m), 2.dp.toPx())
                    drawLine(hc, Offset(m, m), Offset(m, m + bl), 2.dp.toPx())
                    drawLine(hc, Offset(size.width - m, m), Offset(size.width - m - bl, m), 2.dp.toPx())
                    drawLine(hc, Offset(size.width - m, m), Offset(size.width - m, m + bl), 2.dp.toPx())
                    drawLine(hc, Offset(m, size.height - m), Offset(m + bl, size.height - m), 2.dp.toPx())
                    drawLine(hc, Offset(m, size.height - m), Offset(m, size.height - m - bl), 2.dp.toPx())
                    drawLine(hc, Offset(size.width - m, size.height - m), Offset(size.width - m - bl, size.height - m), 2.dp.toPx())
                    drawLine(hc, Offset(size.width - m, size.height - m), Offset(size.width - m, size.height - m - bl), 2.dp.toPx())
                }
                Row(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("● SYNC 99.8%", color = Color(0xFF00E5FF), fontSize = 7.2.sp, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace)
                    Text("48kHz • BPM 128", color = Color(0xFFE879F9), fontSize = 7.2.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                }
                Column(
                    modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 14.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (artwork != null) {
                        Box(
                            modifier =
                                Modifier
                                    .size(if (isPortrait) 64.dp else 52.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(1.8.dp, Color(0xFF00E5FF), RoundedCornerShape(14.dp)),
                        ) {
                            Image(artwork, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.5.dp), verticalAlignment = Alignment.CenterVertically) {
                        repeat(13) { b ->
                            val h = (4f + 9f * smoothWave(activePulse * 2f - abs(b - 6) * 0.55f)).dp
                            Box(Modifier.width(2.2.dp).height(h).clip(RoundedCornerShape(2.dp)).background(if (b % 2 == 0) Color(0xFF00E5FF) else Color(0xFFD946EF)))
                        }
                    }
                    if (activeEntry != null) {
                        WhiteFlowingLyricLine(activeEntry, activeLineEndMs, currentMs, headlineSize, TextAlign.Center)
                    } else {
                        Text(fallbackStatusText, color = Color(0xFF00E5FF), fontSize = 13.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    }
                }
                StudioStageBottomStrip(displayTitle, displayArtist, progressFrac, isLight = false, modifier = Modifier.align(Alignment.BottomCenter))
            }
            return
        }

        LyricVideoStyle.GOOGLE_LYRICS -> {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                0f to Color(0xFF7C3AED),
                                0.55f to Color(0xFF4C1D95),
                                1f to Color(0xFF1E1B4B),
                            ),
                        ),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                if (size.width <= 1f || size.height <= 1f) return@Canvas
                    drawCircle(
                        brush = Brush.radialGradient(
                            0f to Color(0xFFEC4899).copy(alpha = 0.34f),
                            1f to Color.Transparent,
                            center = Offset(size.width * 0.85f, size.height * 0.16f),
                            radius = size.width * 0.65f,
                        ),
                        radius = size.width * 0.65f,
                        center = Offset(size.width * 0.85f, size.height * 0.16f),
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            0f to Color(0xFF38BDF8).copy(alpha = 0.28f),
                            1f to Color.Transparent,
                            center = Offset(size.width * 0.12f, size.height * 0.84f),
                            radius = size.width * 0.55f,
                        ),
                        radius = size.width * 0.55f,
                        center = Offset(size.width * 0.12f, size.height * 0.84f),
                    )
                }
                Column(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 11.dp, vertical = 11.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // Authentic Google Search Pill with 4-color circular G emblem + mic/lens dots
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(50))
                                .background(Color.White)
                                .padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Canvas(modifier = Modifier.size(13.dp)) {
                            val sw = 2.6.dp.toPx()
                            drawArc(Color(0xFFEA4335), 200f, 110f, false, style = Stroke(sw))
                            drawArc(Color(0xFFFBBC05), 120f, 80f, false, style = Stroke(sw))
                            drawArc(Color(0xFF34A853), 35f, 85f, false, style = Stroke(sw))
                            drawArc(Color(0xFF4285F4), -25f, 60f, false, style = Stroke(sw))
                            drawLine(Color(0xFF4285F4), center, Offset(size.width, center.y), strokeWidth = sw)
                        }
                        Text(
                            text = "$displayTitle lyrics",
                            color = Color(0xFF202124),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Box(Modifier.size(5.dp).clip(CircleShape).background(Color(0xFF34A853)))
                        Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFF4285F4)))
                    }
                    // Authentic Material You tab strip with active underline
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(horizontal = 4.dp)) {
                        Text("Semua", color = Color.White.copy(alpha = 0.65f), fontSize = 7.8.sp)
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Lirik", color = Color.White, fontSize = 7.8.sp, fontWeight = FontWeight.ExtraBold)
                            Box(Modifier.width(20.dp).height(1.8.dp).clip(RoundedCornerShape(2.dp)).background(Color.White))
                        }
                        Text("Video", color = Color.White.copy(alpha = 0.65f), fontSize = 7.8.sp)
                        Text("Audio", color = Color.White.copy(alpha = 0.65f), fontSize = 7.8.sp)
                    }
                    // Sculpted elevated frosted Material You Lyrics Card
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.08f))))
                                .border(1.dp, Color.White.copy(alpha = 0.34f), RoundedCornerShape(18.dp))
                                .padding(12.dp),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (artwork != null) {
                                Image(artwork, null, contentScale = ContentScale.Crop, modifier = Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(9.dp)))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(displayTitle, color = Color.White, fontSize = 11.2.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Lagu oleh $displayArtist", color = Color.White.copy(alpha = 0.78f), fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Box(Modifier.fillMaxWidth().height(0.7.dp).background(Color.White.copy(alpha = 0.20f)))
                        Spacer(Modifier.height(8.dp))
                        if (prevText.isNotBlank()) {
                            Text(prevText, color = Color.White.copy(alpha = 0.38f), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(4.dp))
                        }
                        if (activeEntry != null) {
                            WhiteFlowingLyricLine(activeEntry, activeLineEndMs, currentMs, if (isPortrait) 17.sp else 17.5.sp, TextAlign.Start)
                        } else {
                            Text(fallbackStatusText, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                        if (nextText.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(nextText, color = Color.White.copy(alpha = 0.46f), fontSize = 10.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("Sumber: Avyra Lyrics", color = Color.White.copy(alpha = 0.56f), fontSize = 7.2.sp)
                    }
                    StudioStageBottomStrip(displayTitle, displayArtist, progressFrac, isLight = false, padHorizontal = 0f)
                }
            }
            return
        }

        LyricVideoStyle.MULTI_APP_KINETIC -> {
            val floatA = sin(activePulse) * 3.0f
            val floatB = cos(activePulse) * 2.2f
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                0f to Color(0xFF0F172A),
                                0.5f to Color(0xFF1E1B4B),
                                1f to Color(0xFF042F2E),
                            ),
                        ),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                if (size.width <= 1f || size.height <= 1f) return@Canvas
                    drawCircle(
                        brush = Brush.radialGradient(
                            0f to Color(0xFF38BDF8).copy(alpha = 0.30f),
                            1f to Color.Transparent,
                            center = Offset(size.width * 0.14f, size.height * 0.22f),
                            radius = size.width * 0.56f,
                        ),
                        radius = size.width * 0.56f,
                        center = Offset(size.width * 0.14f, size.height * 0.22f),
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            0f to Color(0xFF34D399).copy(alpha = 0.28f),
                            1f to Color.Transparent,
                            center = Offset(size.width * 0.86f, size.height * 0.78f),
                            radius = size.width * 0.54f,
                        ),
                        radius = size.width * 0.54f,
                        center = Offset(size.width * 0.86f, size.height * 0.78f),
                    )
                }
                // Window 1: Top Floating Dynamic Island Pill
                Row(
                    modifier =
                        Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 13.dp)
                            .graphicsLayer { translationX = floatB * 1.1f }
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.88f))
                            .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(50))
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (artwork != null) {
                        Image(artwork, null, contentScale = ContentScale.Crop, modifier = Modifier.size(16.dp).clip(CircleShape))
                    }
                    Text(displayTitle, color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF34D399)))
                }
                // Window 2: Back-Left 3D Angled Desktop Player Card
                Column(
                    modifier =
                        Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth(0.84f)
                            .height(if (isPortrait) 150.dp else 112.dp)
                            .graphicsLayer {
                                translationX = -14f + floatB
                                translationY = -42f - floatA
                                rotationZ = -5.2f
                                rotationY = -6f
                                cameraDistance = (10f * density).coerceAtLeast(8f)
                            }
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF172554).copy(alpha = 0.90f))
                            .border(1.dp, Color(0xFF60A5FA).copy(alpha = 0.68f), RoundedCornerShape(14.dp))
                            .padding(9.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text("● ● ●   Avyra Desktop", color = Color(0xFFBFDBFE), fontSize = 7.6.sp, fontWeight = FontWeight.Bold)
                    Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.22f))) {
                        Box(Modifier.fillMaxWidth(0.62f).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF60A5FA)))
                    }
                    if (prevText.isNotBlank()) {
                        Text("Prev · $prevText", color = Color(0xFFDBEAFE).copy(alpha = 0.72f), fontSize = 7.4.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                // Window 3: Hero 3D Perspective Glass Lyrics Window with iridescent border
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth(0.90f)
                            .graphicsLayer {
                                translationY = floatA
                                rotationY = sin(activePulse) * 2.8f
                                rotationX = 4f
                                cameraDistance = (10f * density).coerceAtLeast(8f)
                            },
                ) {
                    Box(
                        modifier =
                            Modifier
                                .matchParentSize()
                                .graphicsLayer { translationX = 5f; translationY = 8f }
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.Black.copy(alpha = 0.55f)),
                    )
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0xFF0B111B).copy(alpha = 0.96f))
                                .border(
                                    1.8.dp,
                                    Brush.linearGradient(listOf(Color(0xFF34D399), Color(0xFF38BDF8), Color(0xFFA78BFA))),
                                    RoundedCornerShape(18.dp),
                                )
                                .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (artwork != null) {
                                    Image(artwork, null, contentScale = ContentScale.Crop, modifier = Modifier.size(20.dp).clip(RoundedCornerShape(5.dp)))
                                }
                                Text("STAGE • LIVE LYRICS", color = Color(0xFF34D399), fontSize = 7.4.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp)
                            }
                            Text(formatStudioTime(currentMs), color = Color.White.copy(alpha = 0.65f), fontSize = 7.6.sp, fontFamily = FontFamily.Monospace)
                        }
                        if (activeEntry != null) {
                            WhiteFlowingLyricLine(activeEntry, activeLineEndMs, currentMs, if (isPortrait) 15.5.sp else 16.5.sp, TextAlign.Start)
                        } else {
                            Text(fallbackStatusText, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
                // Window 4: Lower tilted Notification Pill
                if (nextText.isNotBlank()) {
                    Box(
                        modifier =
                            Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 42.dp)
                                .fillMaxWidth(0.84f)
                                .graphicsLayer {
                                    translationX = 12f - floatB
                                    rotationZ = 2.8f
                                }
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF3B0764).copy(alpha = 0.92f))
                                .border(1.1.dp, Color(0xFFE879F9).copy(alpha = 0.72f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text("✦ Selanjutnya · $nextText", color = Color.White.copy(alpha = 0.9f), fontSize = 8.4.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                StudioStageBottomStrip(displayTitle, displayArtist, progressFrac, isLight = false, modifier = Modifier.align(Alignment.BottomCenter))
            }
            return
        }

        LyricVideoStyle.GOOGLE_TRANSLATE_3D -> {
            val secondary = activeEntry?.translatedText?.takeIf { it.isNotBlank() } ?: nextText.ifBlank { displayArtist }
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color(0xFF0A2558),
                                0.5f to Color(0xFF0B132B),
                                1f to Color(0xFF050814),
                            ),
                        ),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                if (size.width <= 1f || size.height <= 1f) return@Canvas
                    drawCircle(Color(0xFF3B82F6).copy(alpha = 0.30f), size.width * 0.55f, Offset(size.width * 0.25f, size.height * 0.22f))
                    drawCircle(Color(0xFF38BDF8).copy(alpha = 0.18f), size.width * 0.45f, Offset(size.width * 0.82f, size.height * 0.76f))
                }
                Column(
                    modifier =
                        Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .graphicsLayer {
                                rotationY = -12f + sin(activePulse) * 2.5f
                                rotationX = 10f
                                cameraDistance = (10f * density).coerceAtLeast(8f)
                            },
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Top white 3D extruded slab
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier =
                                Modifier
                                    .matchParentSize()
                                    .graphicsLayer { translationX = 7f; translationY = 8f }
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFF94A3B8)),
                        )
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White)
                                    .border(1.5.dp, Color(0xFF60A5FA).copy(alpha = 0.65f), RoundedCornerShape(16.dp)),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().background(Color(0xFF1A73E8)).padding(horizontal = 10.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("DETEKSI ASLI", color = Color.White, fontSize = 7.5.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.6.sp)
                                Text("🔊", fontSize = 9.sp)
                            }
                            Box(modifier = Modifier.padding(11.dp)) {
                                if (activeEntry != null) {
                                    WhiteFlowingLyricLine(activeEntry, activeLineEndMs, currentMs, if (isPortrait) 14.5.sp else 15.5.sp, TextAlign.Start, darkTextMode = true)
                                } else {
                                    Text(fallbackStatusText, color = Color(0xFF0F172A), fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }
                    // Glowing Swap Pill floating forward on Z-axis
                    Box(
                        modifier =
                            Modifier
                                .size(30.dp)
                                .graphicsLayer { translationY = -2f; shadowElevation = 14f }
                                .clip(CircleShape)
                                .background(Color(0xFF1A73E8))
                                .border(2.dp, Color.White, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("⇅", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    // Bottom electric blue 3D extruded slab
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier =
                                Modifier
                                    .matchParentSize()
                                    .graphicsLayer { translationX = 7f; translationY = 8f }
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFF0B1940)),
                        )
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFF1E3A8A))
                                    .border(1.2.dp, Color(0xFF93C5FD).copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                                    .padding(11.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text("INDONESIA • ARTI", color = Color(0xFF93C5FD), fontSize = 7.5.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.6.sp)
                            Text(secondary, color = Color.White, fontSize = if (isPortrait) 12.5.sp else 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                StudioStageBottomStrip(displayTitle, displayArtist, progressFrac, isLight = false, modifier = Modifier.align(Alignment.BottomCenter))
            }
            return
        }

        LyricVideoStyle.BRAT_LYRIC -> {
            val raw = (activeEntry?.text ?: fallbackStatusText).lowercase()
            val beatRaw = smoothWave(activePulse * 2f)
            val beat = beatRaw * beatRaw
            Box(modifier = Modifier.fillMaxSize().background(Color(0xFF8ACE00))) {
                // Authentic halftone club dot-grid texture + pulsing strobe radial glow
                Canvas(modifier = Modifier.fillMaxSize()) {
                if (size.width <= 1f || size.height <= 1f) return@Canvas
                    val step = 12.dp.toPx()
                    var gx = step * 0.6f
                    while (gx < size.width) {
                        var gy = step * 0.6f
                        while (gy < size.height) {
                            drawCircle(Color.Black.copy(alpha = 0.08f), 0.9.dp.toPx(), Offset(gx, gy))
                            gy += step
                        }
                        gx += step
                    }
                    drawRect(
                        brush = Brush.radialGradient(
                            0f to Color.White.copy(alpha = 0.14f + beat * 0.16f),
                            0.55f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.28f),
                            center = center,
                            radius = size.maxDimension * 0.65f,
                        ),
                    )
                }
                // Diagonal black deluxe tape sticker (top-right)
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 18.dp, end = 6.dp)
                            .graphicsLayer { rotationZ = 10f }
                            .background(Color.Black)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text("avyra deluxe", color = Color(0xFF8ACE00), fontSize = 7.5.sp, fontWeight = FontWeight.ExtraBold)
                }
                // Counter-tilted club mix sticker (top-left)
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.TopStart)
                            .padding(top = 24.dp, start = 8.dp)
                            .graphicsLayer { rotationZ = -7f }
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color.Black)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text("club mix '26", color = Color.White, fontSize = 6.8.sp, fontWeight = FontWeight.ExtraBold)
                }
                // Oversized faint ghost duplicate behind foreground lyric
                Text(
                    text = raw,
                    color = Color.Black.copy(alpha = 0.12f),
                    fontSize = if (isPortrait) 36.sp else 38.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 4.dp).graphicsLayer { translationY = -12f },
                )
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 24.dp)
                            .graphicsLayer {
                                val s = 1f + beat * 0.022f
                                scaleX = s
                                scaleY = s
                            },
                    contentAlignment = Alignment.Center,
                ) {
                    if (activeEntry != null) {
                        WhiteFlowingLyricLine(
                            entry = activeEntry.copy(text = raw),
                            lineEndMs = activeLineEndMs,
                            currentMs = currentMs,
                            fontSize = if (isPortrait) 25.5.sp else 27.5.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 5,
                            darkTextMode = true,
                        )
                    } else {
                        Text(raw, color = Color(0xFF0A0B0E), fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                    }
                }
                Column(
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("$displayTitle · $displayArtist".lowercase(), color = Color.Black.copy(alpha = 0.78f), fontSize = 8.4.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Box(Modifier.border(1.dp, Color.Black, RoundedCornerShape(3.dp)).padding(horizontal = 4.dp, vertical = 1.dp)) {
                            Text("HI-RES", color = Color.Black, fontSize = 6.8.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(3.5.dp).clip(RoundedCornerShape(2.dp)).background(Color.Black.copy(alpha = 0.22f))) {
                        Box(Modifier.fillMaxWidth(if (progressFrac.isFinite()) progressFrac.coerceIn(0f, 1f) else 0f).height(3.5.dp).clip(RoundedCornerShape(2.dp)).background(Color.Black))
                    }
                }
            }
            return
        }

        LyricVideoStyle.RAIN_AND_GLASS -> {
            Box(modifier = Modifier.fillMaxSize().background(Color(0xFF060E1B))) {
                if (artwork != null) {
                    Image(artwork, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().alpha(0.36f))
                }
                // Cinematic Tokyo night bokeh halos + 2 depth layers of rain + clinging glass droplets & trails
                Canvas(modifier = Modifier.fillMaxSize()) {
                if (size.width <= 1f || size.height <= 1f) return@Canvas
                    val bokehs = listOf(
                        Triple(Offset(size.width * 0.16f, size.height * 0.22f), size.width * 0.36f, Color(0xFFFB923C).copy(alpha = 0.36f)),
                        Triple(Offset(size.width * 0.84f, size.height * 0.34f), size.width * 0.40f, Color(0xFF38BDF8).copy(alpha = 0.38f)),
                        Triple(Offset(size.width * 0.65f, size.height * 0.78f), size.width * 0.38f, Color(0xFFF472B6).copy(alpha = 0.30f)),
                        Triple(Offset(size.width * 0.22f, size.height * 0.84f), size.width * 0.28f, Color(0xFF34D399).copy(alpha = 0.24f)),
                    )
                    bokehs.forEach { (c, r, col) ->
                        if (r > 1f) drawCircle(Brush.radialGradient(0f to col, 0.55f to col.copy(alpha = col.alpha * 0.32f), 1f to Color.Transparent, center = c, radius = r.coerceAtLeast(1f)), r, c)
                    }
                    // Far fine mist streaks (calm steady drizzle)
                    val fracT = activePulse / (2f * PI.toFloat())
                    for (i in 0 until 22) {
                        val rx = ((i * 53 + 7) % 100) / 100f * size.width
                        val ry = (((i * 29) % 100) / 100f + fracT) % 1f * size.height
                        drawLine(Color(0xFFBAE6FD).copy(alpha = 0.16f), Offset(rx, ry), Offset(rx - 3f, ry + 14f), strokeWidth = 0.8.dp.toPx())
                    }
                    // Foreground soft diagonal rain streaks
                    for (i in 0 until 20) {
                        val rx = ((i * 67 + 19) % 100) / 100f * size.width
                        val ry = (((i * 37) % 100) / 100f + fracT * 2f) % 1f * size.height
                        drawLine(Color(0xFFE0F2FE).copy(alpha = 0.30f), Offset(rx, ry), Offset(rx - 6f, ry + 26f), strokeWidth = 1.2.dp.toPx())
                    }
                    // Realistic clinging window droplets (stay softly on glass & subtly shimmer)
                    for (j in 0 until 14) {
                        val dx = ((j * 43 + 11) % 92) / 100f * size.width + 6f
                        val baseY = ((j * 59 + 17) % 86) / 100f * size.height + 10f
                        val driftY = smoothWave(activePulse + j * 0.9f) * (3f + (j % 3) * 2.5f)
                        val dy = baseY + driftY
                        val dr = (2.0f + (j % 3) * 1.0f).dp.toPx()
                        val glint = 0.65f + 0.30f * smoothWave(activePulse * 2f + j * 1.1f)
                        if (j % 4 == 0) {
                            drawLine(Color(0xFFE0F2FE).copy(alpha = 0.14f), Offset(dx, (dy - 22f).coerceAtLeast(0f)), Offset(dx, dy), strokeWidth = 1.0.dp.toPx())
                        }
                        drawCircle(Color(0xFFC8E8FF).copy(alpha = 0.24f), dr, Offset(dx, dy))
                        drawCircle(Color.White.copy(alpha = 0.44f), dr, Offset(dx, dy), style = Stroke(0.7.dp.toPx()))
                        drawCircle(Color.White.copy(alpha = glint), dr * 0.28f, Offset(dx - dr * 0.3f, dy - dr * 0.3f))
                    }
                }
                Row(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(horizontal = 13.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("🌧 19°C • TOKYO", color = Color(0xFFE0F2FE), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                    Text("23:47", color = Color.White.copy(alpha = 0.9f), fontSize = 8.2.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                }
                Column(
                    modifier =
                        Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth(0.90f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color.White.copy(alpha = 0.26f),
                                        Color(0xFF0F1C30).copy(alpha = 0.34f),
                                        Color(0xFF0B1628).copy(alpha = 0.46f),
                                    ),
                                ),
                            )
                            .border(
                                1.2.dp,
                                Brush.linearGradient(listOf(Color.White.copy(alpha = 0.65f), Color(0xFF7DD3FC).copy(alpha = 0.28f))),
                                RoundedCornerShape(22.dp),
                            )
                            .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("RAIN & GLASS • NIGHT", color = Color(0xFFBAE6FD), fontSize = 7.4.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp)
                    if (prevText.isNotBlank()) {
                        Text(prevText, color = Color.White.copy(alpha = 0.40f), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (activeEntry != null) {
                        WhiteFlowingLyricLine(activeEntry, activeLineEndMs, currentMs, headlineSize, TextAlign.Center)
                    } else {
                        Text(fallbackStatusText, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    }
                    if (nextText.isNotBlank()) {
                        Text(nextText, color = Color.White.copy(alpha = 0.48f), fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                StudioStageBottomStrip(displayTitle, displayArtist, progressFrac, isLight = false, modifier = Modifier.align(Alignment.BottomCenter))
            }
            return
        }

        LyricVideoStyle.MOTION_POSTER -> {
            val tapeFrac = activePulse / (2f * PI.toFloat())
            var topTileW by remember(displayTitle, displayArtist) { mutableIntStateOf(0) }
            var botTileW by remember { mutableIntStateOf(0) }
            val idxStr = ((activeIndex + 1).coerceAtLeast(1)).toString().padStart(2, '0')
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                0f to Color(0xFF3B0764),
                                0.5f to Color(0xFF1A0914),
                                1f to Color(0xFF450A0A),
                            ),
                        ),
            ) {
                if (artwork != null) {
                    val kbEase = smoothWave(activePulse)
                    val kbScale = 1.03f + 0.06f * kbEase
                    Image(
                        bitmap = artwork,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = kbScale
                                    scaleY = kbScale
                                    translationX = (kbEase - 0.5f) * 10f
                                    translationY = (kbEase - 0.5f) * -6f
                                }
                                .alpha(0.70f),
                    )
                }
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color(0xFF120618).copy(alpha = 0.48f),
                                    0.5f to Color(0xFF0A0810).copy(alpha = 0.38f),
                                    1f to Color(0xFF08060C).copy(alpha = 0.78f),
                                ),
                            ),
                )
                Canvas(modifier = Modifier.fillMaxSize()) {
                if (size.width <= 1f || size.height <= 1f) return@Canvas
                    val glowPulse = smoothWave(activePulse)
                    drawCircle(Color(0xFFEC4899).copy(alpha = 0.20f + glowPulse * 0.10f), size.minDimension * 0.48f, Offset(size.width * 0.16f, size.height * 0.25f))
                    drawCircle(StudioGold.copy(alpha = 0.16f + (1f - glowPulse) * 0.10f), size.minDimension * 0.44f, Offset(size.width * 0.85f, size.height * 0.72f))
                }
                // Giant editorial ghost number
                Text(
                    text = idxStr,
                    color = StudioGold.copy(alpha = 0.14f),
                    fontSize = if (isPortrait) 128.sp else 96.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.align(Alignment.Center).graphicsLayer { translationY = -10f },
                )
                // Top diagonal gold marquee tape (ribbon locked edge-to-edge; seamless text-only loop)
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 20.dp)
                            .fillMaxWidth()
                            .graphicsLayer { scaleX = 1.28f; rotationZ = -4.5f }
                            .background(StudioGold)
                            .clipToBounds()
                            .padding(vertical = 4.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    val topChunk = "AVYRA • ${displayArtist.uppercase()} • LIVE • ${displayTitle.uppercase()}   ✦   "
                    Row(
                        modifier = Modifier
                            .wrapContentWidth(unbounded = true, align = Alignment.Start)
                            .graphicsLayer {
                                if (topTileW > 0) translationX = -(tapeFrac * topTileW)
                            },
                    ) {
                        repeat(4) { idx ->
                            Text(
                                text = topChunk,
                                color = StudioGoldDark,
                                fontSize = 8.2.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.1.sp,
                                maxLines = 1,
                                softWrap = false,
                                modifier = if (idx == 0) Modifier.onSizeChanged { topTileW = it.width } else Modifier,
                            )
                        }
                    }
                }
                // Bottom diagonal crisp white tape (ribbon locked edge-to-edge; seamless counter text loop)
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 40.dp)
                            .fillMaxWidth()
                            .graphicsLayer { scaleX = 1.28f; rotationZ = 3.2f }
                            .background(Color.White)
                            .clipToBounds()
                            .padding(vertical = 3.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    val botChunk = "ISSUE 24  •  STEREO SOUND  •  FULL SONG  •  AVYRA   •   "
                    Row(
                        modifier = Modifier
                            .wrapContentWidth(unbounded = true, align = Alignment.Start)
                            .graphicsLayer {
                                if (botTileW > 0) translationX = -botTileW + (tapeFrac * botTileW)
                            },
                    ) {
                        repeat(4) { idx ->
                            Text(
                                text = botChunk,
                                color = Color(0xFF111318),
                                fontSize = 7.4.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.1.sp,
                                maxLines = 1,
                                softWrap = false,
                                modifier = if (idx == 0) Modifier.onSizeChanged { botTileW = it.width } else Modifier,
                            )
                        }
                    }
                }
                Column(
                    modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("✦", color = StudioGold, fontSize = 18.sp)
                    if (activeEntry != null) {
                        WhiteFlowingLyricLine(activeEntry, activeLineEndMs, currentMs, if (isPortrait) 19.sp else 20.sp, TextAlign.Center)
                    } else {
                        Text(fallbackStatusText, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                    }
                    if (nextText.isNotBlank()) {
                        Text(nextText, color = StudioGold.copy(alpha = 0.85f), fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                StudioStageBottomStrip(displayTitle, displayArtist, progressFrac, isLight = false, modifier = Modifier.align(Alignment.BottomCenter))
            }
            return
        }

        LyricVideoStyle.SMOOTH_3D_FLOAT, LyricVideoStyle.NORMAL -> {
            val isFloat = style == LyricVideoStyle.SMOOTH_3D_FLOAT
            Box(modifier = Modifier.fillMaxSize().background(Color(0xFF07090F))) {
                if (artwork != null) {
                    Image(artwork, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().alpha(0.42f))
                }
                Canvas(modifier = Modifier.fillMaxSize()) {
                if (size.width <= 1f || size.height <= 1f) return@Canvas
                    drawCircle(
                        brush = Brush.radialGradient(
                            0f to (if (isFloat) StudioGold else StudioIce).copy(alpha = if (isFloat) 0.24f else 0.30f),
                            0.65f to Color.Transparent,
                            center = Offset(size.width * 0.5f, size.height * 0.30f),
                            radius = size.width * 0.85f,
                        ),
                        radius = size.width * 0.85f,
                        center = Offset(size.width * 0.5f, size.height * 0.30f),
                    )
                    if (!isFloat) {
                        val breath = sin(activePulse) * 4f
                        val c = Offset(size.width * 0.5f, size.height * 0.32f)
                        val baseR = minOf(size.width, size.height) * 0.28f
                        drawCircle(Color.White.copy(alpha = 0.20f), baseR + 12f + breath, c, style = Stroke(1.2.dp.toPx()))
                        drawCircle(StudioIce.copy(alpha = 0.14f), baseR + 30f + breath * 1.4f, c, style = Stroke(0.9.dp.toPx()))
                    }
                }
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Black.copy(alpha = 0.42f),
                                    0.45f to Color.Black.copy(alpha = 0.22f),
                                    1f to Color.Black.copy(alpha = 0.88f),
                                ),
                            ),
                )
                Column(
                    modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 14.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.14f))
                                .border(0.8.dp, (if (isFloat) StudioGold else StudioIce).copy(alpha = 0.55f), RoundedCornerShape(50))
                                .padding(horizontal = 10.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = if (isFloat) "NOW PLAYING • HI-RES" else "LOSSLESS • 24-BIT",
                            color = if (isFloat) StudioGold else Color(0xFFBFDBFE),
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.1.sp,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    if (artwork != null) {
                        val bob = sin(activePulse) * 4.5f
                        Box(contentAlignment = Alignment.Center) {
                            if (isFloat) {
                                // Floating floor shadow shrinking as 3D slab rises
                                Box(
                                    modifier =
                                        Modifier
                                            .align(Alignment.BottomCenter)
                                            .size(width = if (isPortrait) 84.dp else 66.dp, height = 10.dp)
                                            .graphicsLayer {
                                                translationY = 18f
                                                val s = (1f - bob / 45f).coerceIn(0.72f, 1.12f)
                                                scaleX = s
                                            }
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.60f)),
                                )
                            }
                            Box(
                                modifier =
                                    Modifier
                                        .size(if (isPortrait) 96.dp else 76.dp)
                                        .graphicsLayer {
                                            if (isFloat) {
                                                rotationZ = -3f
                                                rotationX = 9f + cos(activePulse) * 1.5f
                                                rotationY = sin(activePulse) * 7f
                                                translationY = bob
                                                cameraDistance = (10f * density).coerceAtLeast(8f)
                                            }
                                        },
                            ) {
                                if (isFloat) {
                                    // Real 3D extruded bevel thickness slab behind cover
                                    Box(
                                        modifier =
                                            Modifier
                                                .fillMaxSize()
                                                .graphicsLayer { translationX = 7f; translationY = 8f }
                                                .clip(RoundedCornerShape(20.dp))
                                                .background(Color(0xFF4A3D24)),
                                    )
                                }
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(if (isFloat) 20.dp else 16.dp))
                                            .border(
                                                if (isFloat) 1.5.dp else 1.4.dp,
                                                if (isFloat) StudioGold else Color.White.copy(alpha = 0.56f),
                                                RoundedCornerShape(if (isFloat) 20.dp else 16.dp),
                                            ),
                                ) {
                                    Image(artwork, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                    if (isFloat) {
                                        // Diagonal specular sheen gliding across the 3D cover
                                        Box(
                                            modifier =
                                                Modifier
                                                    .fillMaxSize()
                                                    .background(
                                                        Brush.linearGradient(
                                                            0.3f to Color.Transparent,
                                                            0.5f to Color.White.copy(alpha = 0.28f),
                                                            0.7f to Color.Transparent,
                                                        ),
                                                    ),
                                        )
                                    } else {
                                        // Glossy editorial glass top-left highlight rim
                                        Box(
                                            modifier =
                                                Modifier
                                                    .fillMaxSize()
                                                    .background(
                                                        Brush.linearGradient(
                                                            0f to Color.White.copy(alpha = 0.22f),
                                                            0.45f to Color.Transparent,
                                                            1f to StudioIce.copy(alpha = 0.14f),
                                                        ),
                                                    ),
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                    }
                    // Live mirrored waveform spectrum cluster under artwork
                    Row(horizontalArrangement = Arrangement.spacedBy(2.4.dp), verticalAlignment = Alignment.CenterVertically) {
                        val barCount = if (isFloat) 11 else 15
                        val mid = barCount / 2f
                        repeat(barCount) { b ->
                            val distMid = abs(b - mid) / mid
                            val h = (3f + (8.5f * (1f - distMid * 0.50f)) * smoothWave(activePulse * 2f - distMid * 2.4f)).coerceAtLeast(1f).dp
                            val alpha = if (isFloat) 0.85f else (0.62f + 0.38f * (1f - distMid))
                            Box(Modifier.width(2.dp).height(h).clip(RoundedCornerShape(2.dp)).background((if (isFloat) Color.White else Color(0xFFE2EEFF)).copy(alpha = alpha)))
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    if (prevText.isNotBlank()) {
                        Text(prevText, color = Color.White.copy(alpha = 0.30f), fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(4.dp))
                    }
                    if (activeEntry != null) {
                        WhiteFlowingLyricLine(activeEntry, activeLineEndMs, currentMs, headlineSize, TextAlign.Center)
                    } else {
                        Text(fallbackStatusText, color = Color.White, fontSize = headlineSize, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                    }
                    if (nextText.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(nextText, color = Color.White.copy(alpha = 0.40f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    }
                }
                StudioStageBottomStrip(displayTitle, displayArtist, progressFrac, isLight = false, modifier = Modifier.align(Alignment.BottomCenter))
            }
            return
        }
    }
}

@Composable
private fun StudioStageBottomStrip(
    title: String,
    artist: String,
    progressFrac: Float,
    isLight: Boolean,
    padHorizontal: Float = 12f,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = padHorizontal.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "$title · $artist",
                color = if (isLight) Color(0xFF222222) else Color.White.copy(alpha = 0.68f),
                fontSize = 8.8.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "A V Y R A",
                color = if (isLight) Color(0xFF111111) else Color.White.copy(alpha = 0.72f),
                fontSize = 8.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.5.sp,
            )
        }
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (isLight) Color.Black.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.24f)),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(if (progressFrac.isFinite()) progressFrac.coerceIn(0f, 1f) else 0f)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (isLight) Color.Black else Color.White),
            )
        }
    }
}

private fun formatStudioTime(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1_000L).toInt()
    val min = totalSec / 60
    val sec = totalSec % 60
    val secStr = if (sec < 10) "0$sec" else "$sec"
    return "$min:$secStr"
}
