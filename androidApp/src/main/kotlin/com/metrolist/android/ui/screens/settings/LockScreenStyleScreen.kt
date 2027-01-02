/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.screens.settings

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.metrolist.shared.ui.components.AlertDialog
import com.metrolist.shared.ui.components.GlassSlider
import com.metrolist.shared.ui.components.IosEasingExit
import com.metrolist.shared.ui.components.IosEasingStandard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.metrolist.android.playback.AndroidPlaybackPlayer
import com.metrolist.android.playback.LockCustomConfig
import com.metrolist.android.playback.LockFontOption
import com.metrolist.android.playback.LockFonts
import com.metrolist.android.playback.LockLyricClock
import com.metrolist.android.playback.LockLyricLine
import com.metrolist.android.playback.LockScreenStyleContent
import com.metrolist.android.playback.LockStyleCallbacks
import com.metrolist.android.playback.LockStyleConfig
import com.metrolist.android.playback.LockStyleColors
import com.metrolist.android.playback.LockStyleUiState
import com.metrolist.android.playback.MusicService
import com.metrolist.android.playback.blurredCover
import com.metrolist.android.playback.formatLockDate
import com.metrolist.android.playback.formatLockTime
import com.metrolist.android.playback.loadLockCustomConfig
import com.metrolist.android.playback.loadLockScreenLines
import com.metrolist.android.playback.loadLockStyleConfig
import com.metrolist.android.playback.lockBackgroundLabels
import com.metrolist.android.playback.lockCoverShapeLabels
import com.metrolist.android.playback.resetLockStyleConfig
import com.metrolist.android.playback.saveLockCustomConfig
import com.metrolist.android.playback.saveLockStyleConfig
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.repository.LyricsRepository
import com.metrolist.shared.settings.LockScreenLyricsStyle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.ExpressiveSwitch
import com.metrolist.shared.ui.components.SegmentedToggle
import com.metrolist.shared.ui.components.liquidGlass
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import org.koin.core.context.GlobalContext
import com.metrolist.shared.ui.components.GlassTextButton
import com.metrolist.shared.ui.icons.IosTabIcons

/** Internal destinations of the lock-screen style settings flow. */
private sealed interface LockStyleNav {
    data object Picker : LockStyleNav

    data class Customize(val style: LockScreenLyricsStyle) : LockStyleNav

    data object Editor : LockStyleNav
}

/** Snapshot of the currently playing song (or sample data) used by every style preview. */
internal data class LockPreviewData(
    val title: String,
    val artist: String,
    val artworkUri: Uri?,
    val blurred: Bitmap?,
    val cover: Bitmap?,
    val lines: List<LockLyricLine>,
    val durationMs: Long,
)

internal val sampleLockLines: List<LockLyricLine> =
    listOf(
        LockLyricLine(0L, "Baris lirik pembuka yang tenang"),
        LockLyricLine(5_000L, "Baris yang sedang dinyanyikan sekarang"),
        LockLyricLine(10_000L, "Baris berikutnya mengalir pelan"),
        LockLyricLine(15_000L, "Dan terus sampai lagu berakhir"),
        LockLyricLine(20_000L, "Baris terakhir sebelum jeda"),
    )

/** Loads the live song + synced lines + artwork bitmaps for the style previews. */
@Composable
internal fun rememberLockPreviewData(): LockPreviewData {
    val context = LocalContext.current
    val player by
        produceState<AndroidPlaybackPlayer?>(null) {
            var found = MusicService.instance?.player
            var tries = 0
            while (found == null && tries < 10) {
                delay(200)
                found = MusicService.instance?.player
                tries++
            }
            value = found
        }
    val emptySong = remember { MutableStateFlow<SongItem?>(null) }
    val song by (player?.currentSong ?: emptySong).collectAsState()
    val emptyDuration = remember { MutableStateFlow(0L) }
    val durationMs by (player?.duration ?: emptyDuration).collectAsState()
    val database = remember { runCatching { GlobalContext.get().get<MusicDatabase>() }.getOrNull() }
    val repository = remember { runCatching { GlobalContext.get().get<LyricsRepository>() }.getOrNull() }
    val currentTitle = song?.title.orEmpty()
    val currentArtist = remember(song) { song?.artists?.joinToString(", ") { it.name }.orEmpty() }
    val lines by
        produceState<List<LockLyricLine>>(emptyList(), song?.id) {
            val mediaId = song?.id
            value =
                if (mediaId == null) {
                    emptyList()
                } else {
                    withContext(Dispatchers.IO) {
                        runCatching {
                            loadLockScreenLines(
                                repository = repository,
                                database = database,
                                mediaId = mediaId,
                                title = currentTitle,
                                artist = currentArtist,
                                durationMs = durationMs.takeIf { it > 0 },
                            ).lines
                        }.getOrElse { emptyList() }
                    }
                }
        }
    val artworkUri =
        remember(song?.thumbnail) {
            song?.thumbnail?.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
        }
    val blurred by
        produceState<Bitmap?>(null, artworkUri) {
            value =
                if (artworkUri == null) {
                    null
                } else {
                    withContext(Dispatchers.IO) {
                        runCatching {
                            val result =
                                context.imageLoader.execute(
                                    ImageRequest
                                        .Builder(context)
                                        .data(artworkUri)
                                        .size(320)
                                        .allowHardware(false)
                                        .build(),
                                )
                            (result as? SuccessResult)?.image?.toBitmap()?.let(::blurredCover)
                        }.getOrNull()
                    }
                }
        }
    val cover by
        produceState<Bitmap?>(null, artworkUri) {
            value =
                if (artworkUri == null) {
                    null
                } else {
                    withContext(Dispatchers.IO) {
                        runCatching {
                            val result =
                                context.imageLoader.execute(
                                    ImageRequest
                                        .Builder(context)
                                        .data(artworkUri)
                                        .size(720)
                                        .allowHardware(false)
                                        .build(),
                                )
                            (result as? SuccessResult)?.image?.toBitmap()
                        }.getOrNull()
                    }
                }
        }
    return LockPreviewData(
        title = song?.title?.takeIf { it.isNotBlank() } ?: "Judul Lagu",
        artist = currentArtist.takeIf { it.isNotBlank() } ?: "Artis",
        artworkUri = artworkUri,
        blurred = blurred,
        cover = cover,
        lines = lines.ifEmpty { sampleLockLines },
        durationMs = if (durationMs > 0) durationMs else 196_000L,
    )
}

/**
 * Preview clock. When [followPlayerPosition] is set (real synced lines loaded), the lyric
 * position mirrors the actual player position in realtime; otherwise it advances a fake
 * clock over the sample lines. Seeking in the preview switches to manual mode so the
 * gesture is not fought by the sync loop.
 */
internal class LockPreviewClockState {
    val clock = LockLyricClock()
    var playing by mutableStateOf(true)
    var wallNowMs by mutableLongStateOf(System.currentTimeMillis())
    var manualPosition by mutableStateOf(false)
}

@Composable
internal fun rememberLockPreviewClock(followPlayerPosition: Boolean = false): LockPreviewClockState {
    val state =
        remember {
            LockPreviewClockState().apply { clock.nowMs = 31_000L }
        }
    val player by
        produceState<AndroidPlaybackPlayer?>(null) {
            var found = MusicService.instance?.player
            var tries = 0
            while (found == null && tries < 10) {
                delay(200)
                found = MusicService.instance?.player
                tries++
            }
            value = found
        }
    LaunchedEffect(followPlayerPosition, player) {
        // Frame-driven like the real lockscreen activity (withFrameNanos there): the old
        // delay(100) loop stepped the karaoke fill at 10fps, which read as jerky next to
        // the Klasik band's frame-animated transition. The wall clock only drives the
        // printed time/date, so it refreshes a few times a second instead of every frame.
        var lastFrameMs = -1L
        var lastWallMs = 0L
        var carryMs = 0L
        while (true) {
            withFrameMillis { frameMs ->
                val deltaMs = if (lastFrameMs < 0L) 0L else (frameMs - lastFrameMs).coerceIn(0L, 100L)
                lastFrameMs = frameMs
                if (frameMs - lastWallMs >= 250L) {
                    lastWallMs = frameMs
                    state.wallNowMs = System.currentTimeMillis()
                }
                val activePlayer = player
                if (followPlayerPosition && !state.manualPosition && activePlayer != null) {
                    state.clock.nowMs = activePlayer.currentPosition.value
                    state.playing = activePlayer.isPlaying.value
                } else if (state.playing) {
                    // Advance in ~33ms steps: 30fps reads just as smooth for the karaoke
                    // fill but halves preview recompositions vs writing every frame.
                    carryMs += deltaMs
                    if (carryMs >= 33L) {
                        state.clock.nowMs += carryMs
                        carryMs = 0L
                    }
                }
            }
        }
    }
    return state
}

@Composable
internal fun rememberLockPreviewTransition(activeIndex: Int): Animatable<Float, *> {
    val transition = remember { Animatable(0f) }
    LaunchedEffect(activeIndex) {
        if (transition.value == 0f) {
            transition.snapTo(activeIndex.toFloat())
        } else {
            transition.animateTo(activeIndex.toFloat(), animationSpec = tween(550))
        }
    }
    return transition
}

internal fun LockPreviewData.toLockStyleState(
    style: LockScreenLyricsStyle,
    config: LockStyleConfig,
    custom: LockCustomConfig,
    previewClock: LockPreviewClockState,
    transition: Animatable<Float, *>,
    activeIndex: Int,
    is24HourSystem: Boolean,
): LockStyleUiState {
    val wall = previewClock.wallNowMs
    return LockStyleUiState(
        style = style,
        config = config,
        custom = custom,
        lines = lines,
        activeLineIndex = activeIndex,
        lineTransition = transition,
        lyricClock = previewClock.clock,
        lyricOffsetMs = 0,
        isPlaying = previewClock.playing,
        title = title,
        artist = artist,
        artworkUri = artworkUri,
        blurredBitmap = blurred,
        coverBitmap = cover,
        durationMs = durationMs,
        timeText = formatLockTime(wall, config, is24HourSystem),
        dateText = if (config.showDate) formatLockDate(wall, config) else "",
        isLiked = false,
    )
}

@Composable
internal fun rememberLockPreviewCallbacks(
    previewClock: LockPreviewClockState,
    durationMs: Long,
): LockStyleCallbacks =
    remember(previewClock, durationMs) {
        LockStyleCallbacks(
            onPlayPause = { previewClock.playing = !previewClock.playing },
            onPrevious = {
                previewClock.manualPosition = true
                previewClock.clock.nowMs = 0L
            },
            onNext = {
                previewClock.manualPosition = true
                previewClock.clock.nowMs = (previewClock.clock.nowMs + 15_000L).coerceAtMost(durationMs)
            },
            onSeek = { positionMs ->
                previewClock.manualPosition = true
                previewClock.clock.nowMs = positionMs
            },
        )
    }

@Composable
internal fun lockPreviewActiveIndex(
    lines: List<LockLyricLine>,
    previewClock: LockPreviewClockState,
): Int {
    val activeIndex by
        remember(lines, previewClock) {
            derivedStateOf {
                if (lines.isEmpty()) {
                    0
                } else {
                    lines.indexOfLast { it.timeMs <= previewClock.clock.nowMs }.coerceAtLeast(0)
                }
            }
        }
    return activeIndex
}

// ---------------------------------------------------------------------------
// Shared glass controls for the Sesuaikan sheet and the Gaya saya editor
// ---------------------------------------------------------------------------

@Composable
internal fun LockBackPill(
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.08f))
                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(50))
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = IosTabIcons.ChevronLeft,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = label, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun LockActionPill(
    text: String,
    enabled: Boolean = true,
    textColor: Color = Color.White,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .clip(RoundedCornerShape(50))
                .background(
                    if (selected) {
                        Color.White
                    } else {
                        Color.White.copy(alpha = if (enabled) 0.08f else 0.04f)
                    },
                )
                .border(
                    1.dp,
                    if (selected) Color.Transparent else Color.White.copy(alpha = if (enabled) 0.10f else 0.05f),
                    RoundedCornerShape(50),
                )
                .clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = 18.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (selected) Color.Black else textColor.copy(alpha = if (enabled) 1f else 0.45f),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
internal fun LockSectionCard(
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color.White.copy(alpha = 0.055f))
                .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(24.dp))
                .padding(16.dp),
    ) {
        if (title != null) {
            Text(
                text = title,
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.4.sp,
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
        content()
    }
}

@Composable
internal fun LockCardDivider() {
    HorizontalDivider(
        color = Color.White.copy(alpha = 0.07f),
        thickness = 1.dp,
        modifier = Modifier.padding(vertical = 12.dp),
    )
}

@Composable
internal fun LockSettingRow(
    label: String,
    value: String?,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f))
        if (value != null) {
            Text(text = value, color = Color.White.copy(alpha = 0.55f), fontSize = 15.sp)
            Spacer(modifier = Modifier.width(6.dp))
        }
        Icon(
            imageVector = IosTabIcons.ChevronRight,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.5f),
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
internal fun LockSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f))
        ExpressiveSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
internal fun LockSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = label, color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f))
            Text(text = valueText, color = Color.White.copy(alpha = 0.55f), fontSize = 15.sp)
        }
        GlassSlider(
            value = value.coerceIn(valueRange),
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            colors =
                SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White,
                    inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                ),
        )
    }
}

@Composable
internal fun LockColorRow(
    label: String,
    selectedHex: String,
    firstIsNone: Boolean = false,
    onSelect: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Text(text = label, color = Color.White, fontSize = 16.sp)
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LockColorCircle(
                hex = "",
                label = if (firstIsNone) "⊘" else "A",
                selected = selectedHex.isEmpty(),
                onClick = { onSelect("") },
            )
            LockStyleColors.swatches.forEach { hex ->
                LockColorCircle(
                    hex = hex,
                    label = null,
                    selected = selectedHex.equals(hex, ignoreCase = true),
                    onClick = { onSelect(hex.uppercase()) },
                )
            }
        }
    }
}

@Composable
private fun LockColorCircle(
    hex: String,
    label: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val color = LockStyleColors.parse(hex)
    Box(
        modifier =
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(color ?: Color.White.copy(alpha = 0.10f))
                .border(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = if (selected) Color.White else Color.White.copy(alpha = 0.18f),
                    shape = CircleShape,
                ).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (label != null) {
            Text(
                text = label,
                color = Color.White,
                fontSize = if (label == "A") 17.sp else 15.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
internal fun LockOptionDialog(
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title, color = Color.White) },
        text = {
            Column {
                options.forEachIndexed { index, option ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelect(index)
                                    onDismiss()
                                }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = option,
                            color = if (index == selectedIndex) Color.White else Color.White.copy(alpha = 0.75f),
                            fontSize = 16.sp,
                            modifier = Modifier.weight(1f),
                        )
                        if (index == selectedIndex) {
                            Icon(
                                imageVector = IosTabIcons.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            GlassTextButton(onClick = onDismiss) {
                Text(text = "Tutup", color = Color.White)
            }
        },
    )
}

/** Full-screen font list used by the Sesuaikan sheet and the editor's Gaya tab. */
@Composable
internal fun LockFontPickerScreen(
    title: String,
    backLabel: String,
    currentId: String,
    onBack: () -> Unit,
    onPick: (String) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().background(Color.Black),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LockBackPill(label = backLabel, onClick = onBack)
        }
        Text(
            text = title,
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 20.dp),
        )
        Spacer(modifier = Modifier.height(12.dp))
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        ) {
            item {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color.White.copy(alpha = 0.05f))
                            .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(24.dp)),
                ) {
                    LockFonts.options.forEachIndexed { index, option: LockFontOption ->
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { onPick(option.id) }
                                    .padding(horizontal = 18.dp, vertical = 15.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = option.label,
                                color = Color.White,
                                fontSize = 17.sp,
                                fontFamily = LockFonts.family(option.id),
                                modifier = Modifier.weight(1f),
                            )
                            if (option.id == currentId) {
                                Icon(
                                    imageVector = IosTabIcons.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        if (index < LockFonts.options.lastIndex) {
                            HorizontalDivider(
                                color = Color.White.copy(alpha = 0.06f),
                                thickness = 1.dp,
                                modifier = Modifier.padding(start = 18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Picker
// ---------------------------------------------------------------------------

/**
 * True while a lock-screen style page (picker / Sesuaikan / editor) is on screen.
 * The app shell hides the tab bar and mini player in this state, like iOS customize mode.
 */
internal object LockStyleEditorVisibility {
    var active by mutableStateOf(false)
}

@Composable
fun LockScreenStyleScreen(onBack: () -> Unit) {
    DisposableEffect(Unit) {
        LockStyleEditorVisibility.active = true
        onDispose { LockStyleEditorVisibility.active = false }
    }
    var nav by remember { mutableStateOf<LockStyleNav>(LockStyleNav.Picker) }
    // Smooth crossfade+scale between picker / customize / editor so the phone
    // preview rises and shrinks (or grows back) as one continuous motion; the
    // density width-scaling inside LockScreenStyleContent keeps every style's
    // proportions exact at both the large pager size and the small raised size.
    AnimatedContent(
        targetState = nav,
        transitionSpec = {
            (fadeIn(tween(200, easing = IosEasingStandard)) + scaleIn(initialScale = 0.97f)) togetherWith
                (fadeOut(tween(120, easing = IosEasingExit)) + scaleOut(targetScale = 0.97f))
        },
        label = "lockStyleNav",
    ) { current ->
        when (current) {
            LockStyleNav.Picker ->
                LockStylePickerScreen(
                    onBack = onBack,
                    onOpenCustomize = { style -> nav = LockStyleNav.Customize(style) },
                    onOpenEditor = { nav = LockStyleNav.Editor },
                )
            is LockStyleNav.Customize ->
                LockStyleCustomizeScreen(
                    style = current.style,
                    onBack = { nav = LockStyleNav.Picker },
                )
            LockStyleNav.Editor ->
                LockScreenCustomEditorScreen(
                    onBack = { nav = LockStyleNav.Picker },
                    onSaved = { nav = LockStyleNav.Picker },
                )
        }
    }
}

@Composable
private fun LockStylePickerScreen(
    onBack: () -> Unit,
    onOpenCustomize: (LockScreenLyricsStyle) -> Unit,
    onOpenEditor: () -> Unit,
) {
    val context = LocalContext.current
    val previewData = rememberLockPreviewData()
    val previewClock =
        rememberLockPreviewClock(followPlayerPosition = previewData.lines !== sampleLockLines)
    val calls = rememberLockPreviewCallbacks(previewClock, previewData.durationMs)
    val is24HourSystem = remember { android.text.format.DateFormat.is24HourFormat(context) }
    val tick = remember { mutableIntStateOf(0) }
    val styles = remember { LockScreenLyricsStyle.entries.toList() }
    val currentStyle =
        remember {
            LockScreenLyricsStyle.fromNameOrDefault(Settings.shared.lockScreenStyle)
        }
    val pagerState =
        rememberPagerState(
            initialPage = styles.indexOf(currentStyle).coerceAtLeast(0),
            pageCount = { styles.size },
        )
    var selectedStyle by remember { mutableStateOf(currentStyle) }
    LaunchedEffect(pagerState.settledPage) {
        val style = styles[pagerState.settledPage]
        if (style != selectedStyle) {
            selectedStyle = style
            Settings.shared.lockScreenStyle = style.name
        }
    }
    val configs =
        remember(tick.intValue) {
            styles.associateWith { style -> loadLockStyleConfig(style) }
        }
    val customConfig = remember(tick.intValue) { loadLockCustomConfig() }
    val activeIndex = lockPreviewActiveIndex(previewData.lines, previewClock)
    val transition = rememberLockPreviewTransition(activeIndex)

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF05060A))) {
        previewData.blurred?.let { bmp ->
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.80f)),
        )
        Column(modifier = Modifier.fillMaxSize().padding(bottom = 30.dp)) {
        Text(
            text = selectedStyle.label.uppercase(),
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 2.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp),
        )
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 44.dp),
            pageSpacing = 14.dp,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { page ->
            val style = styles[page]
            Box(
                modifier = Modifier.fillMaxSize().padding(vertical = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxHeight()
                            .aspectRatio(9f / 19f)
                            .clip(RoundedCornerShape(34.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(34.dp)),
                ) {
                    LockScreenStyleContent(
                        state =
                            previewData.toLockStyleState(
                                style = style,
                                config = configs[style] ?: LockStyleConfig.defaultFor(style),
                                custom = customConfig,
                                previewClock = previewClock,
                                transition = transition,
                                activeIndex = activeIndex,
                                is24HourSystem = is24HourSystem,
                            ),
                        callbacks = calls,
                    )
                }
            }
        }
        Row(
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            styles.indices.forEach { index ->
                val selected = index == pagerState.settledPage
                Box(
                    modifier =
                        Modifier
                            .size(if (selected) 8.dp else 6.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (selected) 1f else 0.35f)),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .liquidGlass(shape = CircleShape, tintAlpha = 0.4f, dark = true)
                        .clickable(onClick = onOpenEditor),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = IosTabIcons.Plus,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp),
                )
            }
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .height(58.dp)
                        .clip(RoundedCornerShape(50))
                        .liquidGlass(shape = RoundedCornerShape(50), tintAlpha = 0.45f, dark = true)
                        .clickable {
                            if (selectedStyle == LockScreenLyricsStyle.CUSTOM) {
                                onOpenEditor()
                            } else {
                                onOpenCustomize(selectedStyle)
                            }
                        },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Sesuaikan",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Box(
                modifier =
                    Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .liquidGlass(shape = CircleShape, tintAlpha = 0.4f, dark = true)
                        .clickable {
                            if (selectedStyle == LockScreenLyricsStyle.CUSTOM) {
                                saveLockCustomConfig(LockCustomConfig())
                            } else {
                                resetLockStyleConfig(selectedStyle)
                            }
                            tick.intValue++
                        },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = IosTabIcons.ArrowClockwise,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        }
    }
}

// ---------------------------------------------------------------------------
// Sesuaikan (per-style sheet over the preview)
// ---------------------------------------------------------------------------

@Composable
private fun LockStyleCustomizeScreen(
    style: LockScreenLyricsStyle,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val previewData = rememberLockPreviewData()
    val previewClock =
        rememberLockPreviewClock(followPlayerPosition = previewData.lines !== sampleLockLines)
    val calls = rememberLockPreviewCallbacks(previewClock, previewData.durationMs)
    val is24HourSystem = remember { android.text.format.DateFormat.is24HourFormat(context) }
    var config by remember(style) { mutableStateOf(loadLockStyleConfig(style)) }
    var showFontPicker by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<Int?>(null) }
    val customConfig = remember { loadLockCustomConfig() }
    val activeIndex = lockPreviewActiveIndex(previewData.lines, previewClock)
    val transition = rememberLockPreviewTransition(activeIndex)

    if (showFontPicker) {
        LockFontPickerScreen(
            title = "Huruf jam",
            backLabel = "Sesuaikan",
            currentId = config.clockFont,
            onBack = { showFontPicker = false },
            onPick = { fontId ->
                config = config.copy(clockFont = fontId)
                showFontPicker = false
            },
        )
        return
    }

    when (dialog) {
        0 ->
            LockOptionDialog(
                title = "Bentuk tanggal",
                options = listOf("Ikuti gaya", "Panjang", "Pendek", "Angka"),
                selectedIndex = config.dateFormat,
                onDismiss = { dialog = null },
                onSelect = { config = config.copy(dateFormat = it) },
            )
        1 ->
            LockOptionDialog(
                title = "Latar",
                options = lockBackgroundLabels,
                selectedIndex = config.backgroundType,
                onDismiss = { dialog = null },
                onSelect = { config = config.copy(backgroundType = it) },
            )
    }

    Column(
        modifier = Modifier.fillMaxSize().background(Color.Black),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LockActionPill(text = "Batal") { onBack() }
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = style.label,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.weight(1f))
            LockActionPill(text = "Selesai") {
                saveLockStyleConfig(style, config)
                onBack()
            }
        }
        Box(
            modifier = Modifier.fillMaxWidth().height(288.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier =
                    Modifier
                        .height(288.dp)
                        .aspectRatio(9f / 19f)
                        .clip(RoundedCornerShape(28.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(28.dp)),
            ) {
                LockScreenStyleContent(
                    state =
                        previewData.toLockStyleState(
                            style = style,
                            config = config,
                            custom = customConfig,
                            previewClock = previewClock,
                            transition = transition,
                            activeIndex = activeIndex,
                            is24HourSystem = is24HourSystem,
                        ),
                    callbacks = calls,
                )
            }
        }
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(Color(0xFF0D0D10))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)),
        ) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .width(44.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color.White.copy(alpha = 0.28f)),
                )
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    LockSectionCard(title = "Jam") {
                        LockSettingRow(
                            label = "Huruf jam",
                            value = LockFonts.label(config.clockFont),
                            onClick = { showFontPicker = true },
                        )
                        LockCardDivider()
                        LockSliderRow(
                            label = "Ketebalan jam",
                            valueText = config.clockWeight.toString(),
                            value = config.clockWeight.toFloat(),
                            valueRange = 100f..900f,
                            steps = 7,
                            onValueChange = { config = config.copy(clockWeight = it.toInt().coerceIn(100, 900)) },
                        )
                        LockSliderRow(
                            label = "Ukuran jam",
                            valueText = "${config.clockSizePct} %",
                            value = config.clockSizePct.toFloat(),
                            valueRange = 50f..200f,
                            onValueChange = { config = config.copy(clockSizePct = it.toInt().coerceIn(50, 200)) },
                        )
                        LockColorRow(
                            label = "Warna jam",
                            selectedHex = config.clockColorHex,
                            onSelect = { config = config.copy(clockColorHex = it) },
                        )
                        LockCardDivider()
                        Text(text = "Letak jam", color = Color.White, fontSize = 16.sp)
                        Spacer(modifier = Modifier.height(10.dp))
                        SegmentedToggle(
                            selectedIndex = config.clockAlign.coerceIn(0, 2),
                            labels = listOf("Awal", "Tengah", "Akhir"),
                            onSelected = { config = config.copy(clockAlign = it) },
                        )
                    }
                }
                item {
                    LockSectionCard {
                        Text(text = "Format jam", color = Color.White, fontSize = 16.sp)
                        Spacer(modifier = Modifier.height(10.dp))
                        SegmentedToggle(
                            selectedIndex = config.timeFormat.coerceIn(0, 2),
                            labels = listOf("Ikuti ponsel", "12 jam", "24 jam"),
                            onSelected = { config = config.copy(timeFormat = it) },
                        )
                        LockCardDivider()
                        Text(text = "Nol di depan jam", color = Color.White, fontSize = 16.sp)
                        Spacer(modifier = Modifier.height(10.dp))
                        SegmentedToggle(
                            selectedIndex = config.leadingZero.coerceIn(0, 2),
                            labels = listOf("Ikuti gaya", "Dengan nol", "Tanpa nol"),
                            onSelected = { config = config.copy(leadingZero = it) },
                        )
                    }
                }
                item {
                    Column {
                        Text(
                            text = "Tanggal",
                            color = Color.White.copy(alpha = 0.55f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                        )
                        LockSectionCard {
                            LockSwitchRow(
                                label = "Tanggal",
                                checked = config.showDate,
                                onCheckedChange = { config = config.copy(showDate = it) },
                            )
                            LockCardDivider()
                            LockSettingRow(
                                label = "Bentuk tanggal",
                                value = listOf("Ikuti gaya", "Panjang", "Pendek", "Angka")[config.dateFormat.coerceIn(0, 3)],
                                onClick = { dialog = 0 },
                            )
                            LockCardDivider()
                            Text(text = "Huruf tanggal", color = Color.White, fontSize = 16.sp)
                            Spacer(modifier = Modifier.height(10.dp))
                            SegmentedToggle(
                                selectedIndex = config.dateCase.coerceIn(0, 3),
                                labels = listOf("Ikuti gaya", "KAPITAL", "huruf kecil", "Awal Kapital"),
                                onSelected = { config = config.copy(dateCase = it) },
                            )
                        }
                    }
                }
                if (style in listOf(
                        LockScreenLyricsStyle.KLASIK,
                        LockScreenLyricsStyle.POSTER,
                        LockScreenLyricsStyle.SINEMA,
                        LockScreenLyricsStyle.PIRINGAN,
                    )
                ) {
                    item {
                        Column {
                            Text(
                                text = "Sampul",
                                color = Color.White.copy(alpha = 0.55f),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                            )
                            LockSectionCard {
                                Text(text = "Bentuk sampul", color = Color.White, fontSize = 16.sp)
                                Spacer(modifier = Modifier.height(10.dp))
                                SegmentedToggle(
                                    selectedIndex = config.coverShape.coerceIn(0, 3),
                                    labels = lockCoverShapeLabels,
                                    onSelected = { config = config.copy(coverShape = it) },
                                )
                            }
                        }
                    }
                }
                item {
                    Column {
                        Text(
                            text = "Latar",
                            color = Color.White.copy(alpha = 0.55f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                        )
                        LockSectionCard {
                            LockSettingRow(
                                label = "Latar",
                                value = lockBackgroundLabels[config.backgroundType.coerceIn(0, 5)],
                                onClick = { dialog = 1 },
                            )
                            LockCardDivider()
                            LockSliderRow(
                                label = "Redupkan latar",
                                valueText = "${config.backgroundDimPct} %",
                                value = config.backgroundDimPct.toFloat(),
                                valueRange = 0f..90f,
                                onValueChange = { config = config.copy(backgroundDimPct = it.toInt().coerceIn(0, 90)) },
                            )
                            LockColorRow(
                                label = "Nuansa warna latar",
                                selectedHex = config.backgroundTintHex,
                                firstIsNone = true,
                                onSelect = { config = config.copy(backgroundTintHex = it) },
                            )
                        }
                    }
                }
                item {
                    Column {
                        Text(
                            text = "Gerak",
                            color = Color.White.copy(alpha = 0.55f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                        )
                        LockSectionCard {
                            Text(text = "Gerak latar dan hiasan", color = Color.White, fontSize = 16.sp)
                            Spacer(modifier = Modifier.height(10.dp))
                            SegmentedToggle(
                                selectedIndex = if (config.motionFollow) 0 else 1,
                                labels = listOf("Ikuti gaya", "Diam"),
                                onSelected = { config = config.copy(motionFollow = it == 0) },
                            )
                        }
                    }
                }
                item {
                    Column {
                        Text(
                            text = "Tampilan",
                            color = Color.White.copy(alpha = 0.55f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                        )
                        LockSectionCard {
                            if (style in listOf(
                                    LockScreenLyricsStyle.KLASIK,
                                    LockScreenLyricsStyle.SINEMA,
                                    LockScreenLyricsStyle.PIRINGAN,
                                )
                            ) {
                                LockSwitchRow(
                                    label = "Ikon gembok",
                                    checked = config.showLockIcon,
                                    onCheckedChange = { config = config.copy(showLockIcon = it) },
                                )
                                LockCardDivider()
                            }
                            LockSwitchRow(
                                label = "Kartu lagu",
                                checked = config.showSongCard,
                                onCheckedChange = { config = config.copy(showSongCard = it) },
                            )
                        }
                    }
                }
            }
        }
    }
}
