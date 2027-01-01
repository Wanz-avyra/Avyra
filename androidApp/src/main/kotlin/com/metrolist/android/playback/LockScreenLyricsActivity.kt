package com.metrolist.android.playback

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.TextStyle
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.metrolist.android.ui.theme.MetrolistTheme
import com.metrolist.android.ui.theme.extractThemeColor
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.lock_screen_swipe_to_unlock
import com.metrolist.shared.ui.components.lyrics.words.LyricsAnimationStyle
import com.metrolist.shared.ui.components.lyrics.words.WordLevelLyrics
import com.metrolist.shared.ui.theme.resolveThemeSeedColor
import com.metrolist.shared.utils.artworkColors
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.repository.LyricsRepository
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.WordTimestamp
import com.metrolist.shared.playback.SleepTimerState
import com.metrolist.shared.settings.LockScreenLyricsStyle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.components.liquidGlass
import com.metrolist.shared.ui.navigation.LocalFloatingNavigationHaze
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import org.jetbrains.compose.resources.stringResource
import org.koin.core.context.GlobalContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Full-screen lock-screen surface with running synced lyrics: blurred cover backdrop, clock on top,
 * the current lyric line highlighted (surrounding lines dimmed), and a media card at the bottom.
 * Shown over the keyguard via showWhenLocked while music plays; finishes itself on unlock, on
 * swipe-up, or when playback stops and the service no longer wants it.
 */
class LockScreenLyricsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        }
        // Fullscreen: draw edge-to-edge behind the system bars and hide them (immersive);
        // a swipe still transiently reveals them, standard lock-screen behaviour.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        isShowing = true
        setContent {
            LockScreenLyricsRoot(onExit = { finish() })
        }
    }

    override fun onDestroy() {
        isShowing = false
        super.onDestroy()
    }

    companion object {
        @Volatile
        var isShowing: Boolean = false
            private set

        /** Service-side launch suppression after an empty-lyrics exit, so relaunch loops cannot flicker. */
        @Volatile
        var suppressUntilMs: Long = 0L

        /**
         * Set as soon as the user starts swiping on the lock screen (to unlock, or to flick the
         * lyrics away): the overlay leaves at once and the service stops relaunching it, so the
         * unlock gesture and the lyrics no longer fight each other. It is cleared only when the
         * device screen is turned OFF — the next screen-on may show the lyrics again.
         */
        @Volatile
        var hiddenUntilScreenOff: Boolean = false
            private set

        fun hideUntilScreenOff() {
            hiddenUntilScreenOff = true
        }

        fun clearHiddenForScreenOff() {
            hiddenUntilScreenOff = false
        }

        private var lastPermissionRequestMs = 0L

        /** The service keeps a 1px overlay alive so it may launch this activity; ask for the permission if missing. */
        fun requestOverlayPermissionIfNeeded(context: Context) {
            if (!Settings.shared.lockScreenLyrics) return
            if (runCatching { android.provider.Settings.canDrawOverlays(context) }.getOrDefault(false)) return
            val now = android.os.SystemClock.elapsedRealtime()
            if (now - lastPermissionRequestMs < 45_000L) return
            lastPermissionRequestMs = now
            runCatching {
                context.startActivity(
                    Intent(
                        android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}"),
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                )
            }
        }
    }
}

@Composable
private fun LockScreenLyricsRoot(onExit: () -> Unit) {
    val context = LocalContext.current

    val player by produceState<AndroidPlaybackPlayer?>(null) {
        var found = MusicService.instance?.player
        var tries = 0
        while (found == null && tries < 20 && currentCoroutineContext().isActive) {
            delay(200)
            found = MusicService.instance?.player
            tries++
        }
        if (found == null) {
            LockScreenLyricsActivity.suppressUntilMs = SystemClock.uptimeMillis() + 8_000L
            onExit()
        }
        value = found
    }

    val emptySong = remember { MutableStateFlow<SongItem?>(null) }
    val song by (player?.currentSong ?: emptySong).collectAsState()
    val emptyPlaying = remember { MutableStateFlow(false) }
    val isPlaying by (player?.isPlaying ?: emptyPlaying).collectAsState()
    val emptyDuration = remember { MutableStateFlow(0L) }
    val durationMs by (player?.duration ?: emptyDuration).collectAsState()

    // Holder the karaoke text reads in its draw phase (written once per frame, outside
    // composition). Its value is the player's own lyric clock, so nothing here recomposes at 60fps.
    val lyricClock = remember { LockLyricClock() }
    // The lock screen does NOT keep its own lyric clock any more. It reads the music player's
    // clock (LyricsPlaybackClock) every frame — realtime position, tempo-aware, monotonic — so
    // lines enter and the karaoke fill flows with exactly the motion the player shows. The
    // service feeds that clock every 60ms while playing; if it has not (yet), this side feeds it
    // from the same realtime player position instead of inventing a second timeline.
    LaunchedEffect(player) {
        val activePlayer = player ?: return@LaunchedEffect
        while (currentCoroutineContext().isActive) {
            withFrameNanos {
                if (!LyricsPlaybackClock.isFresh()) {
                    LyricsPlaybackClock.publish(
                        songId = runCatching { activePlayer.currentSong.value?.id }.getOrNull(),
                        positionMs = runCatching { activePlayer.getRealtimePositionMs() }.getOrDefault(0L),
                        playbackSpeed = runCatching { activePlayer.playbackSpeed() }.getOrDefault(1f),
                        isPlaying = activePlayer.isPlaying.value,
                    )
                }
                lyricClock.nowMs = LyricsPlaybackClock.positionMs()
            }
        }
    }

    // Finish as soon as the device is unlocked; the system lock screen takes over again.
    LaunchedEffect(Unit) {
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        val createdAtMs = SystemClock.uptimeMillis()
        var unlockedStreak = 0
        while (currentCoroutineContext().isActive) {
            delay(700)
            // Ignore the lock-engagement transition right after the screen turns on, and require a
            // sustained unlocked read; reacting to a single transient read made the screen flicker.
            val settled = SystemClock.uptimeMillis() - createdAtMs > 2_000L
            if (settled && keyguard != null && !keyguard.isKeyguardLocked) {
                unlockedStreak++
                if (unlockedStreak >= 2) {
                    // Unlocked: do not pop back up while the phone stays awake.
                    LockScreenLyricsActivity.hideUntilScreenOff()
                    onExit()
                    break
                }
            } else {
                unlockedStreak = 0
            }
        }
    }

    // Finish shortly after playback stops, so lyrics never linger over a paused player.
    var pausedSinceMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(isPlaying) {
        pausedSinceMs = if (isPlaying) 0L else System.currentTimeMillis()
    }
    LaunchedEffect(player, song?.id) {
        while (currentCoroutineContext().isActive) {
            delay(600)
            if (player != null && song != null && !isPlaying && pausedSinceMs > 0L &&
                System.currentTimeMillis() - pausedSinceMs > 2_500L
            ) {
                onExit()
                break
            }
        }
    }

    val database = remember { runCatching { GlobalContext.get().get<MusicDatabase>() }.getOrNull() }
    val lyricsRepository = remember { runCatching { GlobalContext.get().get<LyricsRepository>() }.getOrNull() }
    var lyricsLoaded by remember { mutableStateOf(false) }
    val lyrics by produceState<LockLyrics>(LockLyrics(), song?.id) {
        val mediaId = song?.id
        lyricsLoaded = false
        if (mediaId == null) {
            value = LockLyrics()
            return@produceState
        }
        val snapshot = song
        val snapshotDuration = player?.duration?.value ?: 0L
        value =
            withContext(Dispatchers.IO) {
                loadLockScreenLines(
                    repository = lyricsRepository,
                    database = database,
                    mediaId = mediaId,
                    title = snapshot?.title.orEmpty(),
                    artist = snapshot?.artists?.joinToString(", ") { it.name }.orEmpty(),
                    durationMs = snapshotDuration.takeIf { it > 0 },
                )
            }
        lyricsLoaded = true
    }
    val lines = lyrics.lines
    // The lyric offsets, used to turn the player clock into a position in the lyric's own timebase.
    val lyricOffsetMs = lyrics.offsetMs
    LaunchedEffect(lyricsLoaded, lines, song?.id) {
        if (lyricsLoaded && lines.isEmpty()) {
            val mediaId = song?.id
            delay(1_500)
            if (lyricsLoaded && lines.isEmpty() && mediaId != null && song?.id == mediaId) {
                LockScreenLyricsActivity.suppressUntilMs = SystemClock.uptimeMillis() + 8_000L
                onExit()
            }
        }
    }

    // Stepped line transition: lines sit perfectly still in their fixed slots and only glide
    // one slot upward when the sung line actually changes. The old continuous fractional
    // glide kept every line moving for the whole line duration and micro-jittered each time
    // the smooth clock re-anchored to a playback sample — this is the fix for that.
    val activeLineIndex by remember(lines) {
        derivedStateOf {
            if (lines.isEmpty()) {
                0
            } else {
                lines.indexOfLast { it.timeMs <= lyricClock.nowMs }.coerceAtLeast(0)
            }
        }
    }
    val lineTransition = remember(lines) { Animatable(0f) }
    var lineTransitionSnappedTo by remember(lines) { mutableStateOf(-1) }
    LaunchedEffect(activeLineIndex, lines) {
        if (lines.isEmpty()) return@LaunchedEffect
        val target = activeLineIndex.toFloat()
        // Decide from the CURRENT animated position, not the last settled line: when a short
        // line changes again mid-glide the distance to the new target is still one slot, so
        // the glide retargets smoothly instead of snapping (that snap was the entry glitch).
        if (lineTransitionSnappedTo < 0 || kotlin.math.abs(target - lineTransition.value) > 1.5f) {
            // First show or a seek jump: land directly on the sung line, no long slide.
            lineTransition.snapTo(target)
        } else if (lineTransition.value != target) {
            lineTransition.animateTo(target, tween(durationMillis = 880, easing = CubicBezierEasing(0.33f, 0f, 0.18f, 1f)))
        }
        lineTransitionSnappedTo = activeLineIndex
    }

    val artworkUri =
        remember(song?.thumbnail) {
            song?.thumbnail?.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
        }
    val backgroundBitmap by produceState<Bitmap?>(null, artworkUri) {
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
    val coverBitmap by produceState<Bitmap?>(null, artworkUri) {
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
    val lockStyle = LockScreenLyricsStyle.fromNameOrDefault(Settings.shared.lockScreenStyle)
    val lockConfig = loadLockStyleConfig(lockStyle)
    val lockCustom = loadLockCustomConfig()
    val is24HourSystem = remember { android.text.format.DateFormat.is24HourFormat(context) }
    val materialYouEnabled = Settings.shared.materialYouEnabled
    val songArtworkColorsEnabled = materialYouEnabled && Settings.shared.dynamicTheme
    val artworkSeedColor by produceState<Color?>(null, song?.thumbnail, songArtworkColorsEnabled) {
        value = null
        val url = song?.thumbnail?.takeIf { songArtworkColorsEnabled && it.isNotBlank() }
        if (url != null) {
            value = withContext(Dispatchers.IO) {
                runCatching {
                    val request = ImageRequest.Builder(context).artworkColors(url).allowHardware(false).build()
                    (context.imageLoader.execute(request) as? SuccessResult)?.image?.toBitmap()?.extractThemeColor()
                }.getOrNull()
            }
        }
    }

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (currentCoroutineContext().isActive) {
            nowMs = System.currentTimeMillis()
            delay(10_000)
        }
    }
    val dateText =
        remember(nowMs, lockConfig) {
            if (lockConfig.showDate) formatLockDate(nowMs, lockConfig) else ""
        }
    val timeText =
        remember(nowMs, lockConfig, is24HourSystem) {
            formatLockTime(nowMs, lockConfig, is24HourSystem)
        }

    val emptyShuffle = remember { MutableStateFlow(false) }
    val shuffleEnabled by (player?.shuffleEnabled ?: emptyShuffle).collectAsState()
    val emptyQueue = remember { MutableStateFlow<List<SongItem>>(emptyList()) }
    val emptyQueueIndex = remember { MutableStateFlow(-1) }
    val songQueue by (player?.songQueue ?: emptyQueue).collectAsState()
    val queueIndex by (player?.currentMediaItemIndex ?: emptyQueueIndex).collectAsState()
    val nextSongTitle =
        remember(songQueue, queueIndex) {
            val next = songQueue.getOrNull(queueIndex + 1)
            val nextArtist = next?.artists?.joinToString(", ") { it.name }.orEmpty()
            if (next == null) null else if (nextArtist.isBlank()) next.title else "${next.title} \u2022 $nextArtist"
        }
    val sleepController = remember { runCatching { MusicService.instance?.sleepTimerController }.getOrNull() }
    val emptySleepState = remember { MutableStateFlow(SleepTimerState()) }
    val sleepState by (sleepController?.state ?: emptySleepState).collectAsState()
    val likedSongs by SongLikeState.likedSongs.collectAsState()
    val isLiked = song?.id?.let { songId -> likedSongs.any { it.id == songId } } ?: false
    val hazeState = rememberHazeState()

    MetrolistTheme(
        darkTheme = true,
        dynamicColor = materialYouEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && artworkSeedColor == null,
        themeColor = resolveThemeSeedColor(materialYouEnabled, songArtworkColorsEnabled, Settings.shared.selectedThemeColor, artworkSeedColor),
        themeColorFromArtwork = artworkSeedColor != null,
        pureBlack = Settings.shared.isPureBlackTheme(true),
    ) {
    val lyricTextColor = Color.White
    val lyricFlowColor = Color.White
    var clockHeightPx by remember { mutableFloatStateOf(0f) }
    var bottomAreaHeightPx by remember { mutableFloatStateOf(0f) }
    val densityForBounds = LocalDensity.current
    val lyricTopInsetDp =
        with(densityForBounds) {
            (if (clockHeightPx > 0f) clockHeightPx else 212.dp.toPx()).toDp()
        } + 8.dp
    val lyricBottomInsetDp =
        with(densityForBounds) {
            (if (bottomAreaHeightPx > 0f) bottomAreaHeightPx else 220.dp.toPx()).toDp()
        } + 8.dp
    CompositionLocalProvider(LocalFloatingNavigationHaze provides hazeState) {
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    // The user is swiping on the lock screen — almost always to unlock. Get out
                    // of the way on the very first drag instead of holding the gesture until a
                    // 140dp threshold: the overlay finishes immediately, stays hidden for the
                    // rest of this locked session (until the screen is turned off) and the system
                    // lock screen handles the swipe. No more tug-of-war.
                    var exiting = false
                    fun hideForGesture() {
                        if (exiting) return
                        exiting = true
                        LockScreenLyricsActivity.hideUntilScreenOff()
                        onExit()
                    }
                    detectVerticalDragGestures(
                        onDragStart = { hideForGesture() },
                        onDragEnd = { hideForGesture() },
                        onDragCancel = { hideForGesture() },
                    ) { _, _ -> hideForGesture() }
                },
    ) {
        if (lockStyle != LockScreenLyricsStyle.KLASIK) {
            LockScreenStyleContent(
                state =
                    LockStyleUiState(
                        style = lockStyle,
                        config = lockConfig,
                        custom = lockCustom,
                        lines = lines,
                        activeLineIndex = activeLineIndex,
                        lineTransition = lineTransition,
                        lyricClock = lyricClock,
                        lyricOffsetMs = lyricOffsetMs,
                        isPlaying = isPlaying,
                        title = song?.title.orEmpty(),
                        artist = song?.artists?.joinToString(", ") { it.name }.orEmpty(),
                        artworkUri = artworkUri,
                        blurredBitmap = backgroundBitmap,
                        coverBitmap = coverBitmap,
                        durationMs = durationMs,
                        timeText = timeText,
                        dateText = dateText,
                        isLiked = isLiked,
                    ),
                callbacks =
                    LockStyleCallbacks(
                        onPlayPause = { if (isPlaying) player?.pause() else player?.resume() },
                        onPrevious = { player?.skipToPrevious() },
                        onNext = { player?.skipToNext() },
                        onSeek = { positionMs -> player?.seekTo(positionMs) },
                        onToggleLike = { song?.let { SongLikeState.toggleLike(it) } },
                    ),
            )
        } else {
        // Backdrop + lyric layer form the haze source the liquid-glass card refracts.
        Box(modifier = Modifier.fillMaxSize().hazeSource(hazeState)) {
            LockBackground(
                backgroundType = lockConfig.backgroundType,
                blurredBitmap = backgroundBitmap,
                coverBitmap = coverBitmap,
                dimPct = lockConfig.backgroundDimPct,
                tintHex = lockConfig.backgroundTintHex,
                modifier = Modifier.fillMaxSize(),
            )
            // Clipped lyric band strictly between the clock digits and the player card, with soft
            // top/bottom alpha fade masks so lines dissolve cleanly before reaching the clock or card.
            BoxWithConstraints(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(
                            start = 20.dp,
                            end = 20.dp,
                            top = lyricTopInsetDp,
                            bottom = lyricBottomInsetDp,
                        )
                        .clipToBounds()
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            val h = size.height
                            if (h > 0f) {
                                val topFade = (36.dp.toPx() / h).coerceIn(0.05f, 0.30f)
                                val bottomFade = (26.dp.toPx() / h).coerceIn(0.04f, 0.16f)
                                drawRect(
                                    brush =
                                        Brush.verticalGradient(
                                            0f to Color.Transparent,
                                            topFade to Color.Black,
                                            (1f - bottomFade) to Color.Black,
                                            1f to Color.Transparent,
                                        ),
                                    blendMode = BlendMode.DstIn,
                                )
                            }
                        },
            ) {
                // Fixed lyric slots: EVERY line uses the same slot height — the tallest
                // measured line (up to two lines at the active font size) — computed once
                // for the whole song. Identical slots mean an identical step for every
                // line change: the active line always lands with its top AND centre on
                // exactly the same anchor, whether the line is one text line or two, so
                // nothing drifts or jumps when a long line scrolls into the active slot.
                val density = LocalDensity.current
                val textMeasurer = rememberTextMeasurer()
                val gapPx = with(density) { 10.dp.toPx() }
                val maxWidthPx = with(density) { maxWidth.toPx() }.roundToInt()
                val activeFontSize = lyricSizeForDistance(0f)
                val activeStyle =
                    TextStyle(
                        fontSize = activeFontSize.sp,
                        fontWeight = FontWeight(750),
                        fontFamily = FontFamily.SansSerif,
                        lineHeight = (activeFontSize * 1.15f).sp,
                    )
                val measuredSlotHeights =
                    remember(lines, maxWidthPx) {
                        if (lines.isEmpty()) {
                            emptyList()
                        } else {
                            val constraints = Constraints(maxWidth = maxWidthPx.coerceAtLeast(1))
                            lines.map { line ->
                                textMeasurer
                                    .measure(
                                        text = line.text,
                                        style = activeStyle,
                                        maxLines = 3,
                                        constraints = constraints,
                                    ).size
                                    .height
                                    .toFloat()
                            }
                        }
                    }
                // Tight adaptive per-line slot heights: short 1-line lyrics never inherit a
                // tall 3-line sentence's blank box, keeping line-to-line spacing crisp and close.
                val slotHeights = measuredSlotHeights
                val anchorCenterYPx =
                    with(density) {
                        val bandHeightPx = maxHeight.toPx()
                        (bandHeightPx * 0.36f).coerceAtLeast(36.dp.toPx())
                    }
                // Prefix sums of the uniform slot steps (slot + gap): with identical slots
                // every step is the same size, so the scroll offset for any fractional
                // position is an exact lookup — no per-frame measuring, no accumulating
                // drift, and no distance change when the active line happens to be long.
                val slotPrefix =
                    remember(slotHeights, gapPx) {
                        val prefix = ArrayList<Float>(slotHeights.size + 1)
                        var acc = 0f
                        prefix.add(0f)
                        for (slotHeight in slotHeights) {
                            acc += slotHeight + gapPx
                            prefix.add(acc)
                        }
                        prefix
                    }
                if (lines.isNotEmpty()) {
                    // Five lines on screen at rest (two above, active, two below). During the
                    // one-slot glide the floor/ceil pair also keeps the outgoing line composed
                    // so it fades out instead of popping at the window edge.
                    // The composed window follows the ACTIVE line, not the animated value:
                    // nothing reads the transition during composition, so a line change
                    // recomposes once instead of every frame. All per-frame state (scroll
                    // offset, fade) lives in the offset/graphicsLayer lambdas, which run in
                    // the draw phase — that is what makes line changes glide, not stutter.
                    val windowFrom = (activeLineIndex - 2).coerceAtLeast(0)
                    val windowTo = minOf(activeLineIndex + 4, lines.lastIndex)
                    for (index in windowFrom..windowTo) {
                        key(index) {
                            val line = lines[index]
                            val distSnap = (index - activeLineIndex).toFloat()
                            val isActive = kotlin.math.abs(distSnap) < 0.5f
                            // Uniform font size/weight keeps line breaks stable while graphicsLayer
                            // smoothly scales outgoing lines down (1.0 -> 0.72) and incoming lines
                            // up (0.72 -> 1.0) on the GPU — zero text re-measure, zero stutter.
                            val fontSize = activeFontSize
                            val weight = 750
                            val slotHeightPx = slotHeights[index]
                            val lineModifier =
                                Modifier
                                    .offset {
                                        // Position comes only from the stepped line transition:
                                        // still between line changes, one-slot glide while a
                                        // change animates. Nothing here reads the playback
                                        // clock, so settled lines cannot drift or jitter.
                                        val frac = lineTransition.value.coerceIn(0f, lines.lastIndex.toFloat())
                                        val active = frac.toInt().coerceIn(0, lines.lastIndex)
                                        val part = (frac - active).coerceIn(0f, 1f)
                                        val currentHalf = slotHeights[active] * 0.5f
                                        val nextHalf = slotHeights.getOrElse(active + 1) { slotHeights[active] } * 0.5f
                                        val scrollCenter =
                                            slotPrefix[active] + currentHalf + part * (currentHalf + nextHalf + gapPx)
                                        val itemTop =
                                            anchorCenterYPx + slotPrefix[index] - scrollCenter
                                        IntOffset(0, itemTop.roundToInt())
                                    }.fillMaxWidth()
                                    .height(with(density) { slotHeightPx.toDp() })
                                    .graphicsLayer {
                                        // Draw-phase shrink/grow + fade: follows the glide smoothly
                                        // on the GPU with zero recomposition and zero reflow.
                                        val signedDist = index - lineTransition.value
                                        val focus = (1f - kotlin.math.abs(signedDist).coerceIn(0f, 1f))
                                        val eased = focus * focus * (3f - 2f * focus)
                                        val scale = 0.74f + 0.26f * eased
                                        transformOrigin = TransformOrigin(0f, 0.5f)
                                        scaleX = scale
                                        scaleY = scale
                                        alpha = lyricAlphaForDistance(signedDist)
                                    }
                            Box(
                                modifier =
                                    lineModifier.pointerInput(line.timeMs) {
                                        // Tapping any lyric line — before, after or the active
                                        // one — jumps playback straight to that line’s duration.
                                        detectTapGestures {
                                            player?.seekTo(line.timeMs.coerceAtLeast(0L))
                                        }
                                    },
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                var fitScale by remember(line.text, line.timeMs) { mutableStateOf(1f) }
                                val onFitOverflow = { fitScale = (fitScale * 0.92f).coerceAtLeast(0.6f) }
                                if (line.words != null && isActive) {
                                    KaraokeLyricText(
                                        line = line,
                                        fontSize = fontSize,
                                        weight = weight,
                                        lineAlpha = 1f,
                                        engagement = 1f,
                                        accentColor = lyricFlowColor,
                                        // The player's own clock, shifted into the lyric timebase
                                        // exactly like the in-app lyrics screen does it.
                                        smoothPosition = { lyricClock.nowMs + lyricOffsetMs },
                                        isPlaying = isPlaying,
                                        isActiveLine = isActive,
                                        fitScale = fitScale,
                                        onFitOverflow = onFitOverflow,
                                    )
                                } else {
                                    Text(
                                        text = line.text,
                                        color = lyricTextColor,
                                        fontSize = (fontSize * fitScale).sp,
                                        fontWeight = FontWeight(weight),
                                        fontFamily = FontFamily.SansSerif,
                                        lineHeight = (fontSize * fitScale * 1.15f).sp,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                        onTextLayout = { result ->
                                            if (result.didOverflowWidth || result.didOverflowHeight) onFitOverflow()
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

        }

        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 36.dp)
                        .onGloballyPositioned { coords ->
                            val h = coords.size.height.toFloat()
                            if (h > 0f && kotlin.math.abs(clockHeightPx - h) > 1f) {
                                clockHeightPx = h
                            }
                        },
                horizontalAlignment =
                    when (lockConfig.clockAlign) {
                        0 -> Alignment.Start
                        2 -> Alignment.End
                        else -> Alignment.CenterHorizontally
                    },
            ) {
                if (lockConfig.showLockIcon) {
                    Icon(
                        imageVector = MetrolistIcons.Rounded.Lock,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.95f),
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                if (lockConfig.showDate) {
                    Text(
                        text = dateText,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = LockFonts.family(lockConfig.clockFont),
                    )
                }
                Text(
                    text = timeText,
                    color = LockStyleColors.parse(lockConfig.clockColorHex) ?: Color.White,
                    fontSize = (92f * lockConfig.clockSizePct / 100f).sp,
                    fontWeight = FontWeight(lockConfig.clockWeight.coerceIn(100, 900)),
                    fontFamily = LockFonts.family(lockConfig.clockFont),
                    letterSpacing = (-2).sp,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Box(
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(0.6.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(50))
                            .padding(horizontal = 11.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = "AVYRA",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.SansSerif,
                        letterSpacing = 2.6.sp,
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { coords ->
                            val h = coords.size.height.toFloat()
                            if (h > 0f && kotlin.math.abs(bottomAreaHeightPx - h) > 1f) {
                                bottomAreaHeightPx = h
                            }
                        },
            ) {
            if (lockConfig.showSongCard) {
            LockScreenPlayerCard(
                title = song?.title.orEmpty(),
                artist = song?.artists?.joinToString(", ") { it.name }.orEmpty(),
                artworkUri = artworkUri,
                clock = { lyricClock.nowMs },
                durationMs = durationMs,
                isPlaying = isPlaying,
                onPrevious = { player?.skipToPrevious() },
                onPlayPause = { if (isPlaying) player?.pause() else player?.resume() },
                onNext = { player?.skipToNext() },
                onSeek = { positionMs -> player?.seekTo(positionMs) },
                isLiked = isLiked,
                onToggleLike = { song?.let { SongLikeState.toggleLike(it) } },
                shuffleEnabled = shuffleEnabled,
                onToggleShuffle = { player?.toggleShuffle() },
                sleepActive = sleepState.isActive,
                nextTitle = nextSongTitle,
                coverShape = lockCoverShape(lockConfig.coverShape),
                onCycleSleep = {
                    val controller = sleepController
                    if (controller != null) {
                        val currentMinutes = controller.state.value.totalDurationMs?.let { (it / 60_000L).toInt() } ?: 0
                        val nextMinutes = listOf(15, 30, 45, 60).firstOrNull { it > currentMinutes }
                        if (nextMinutes == null) {
                            controller.cancel()
                        } else {
                            controller.start(nextMinutes * 60_000L, true, false)
                        }
                    }
                },
            )
            }
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp, top = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(Res.string.lock_screen_swipe_to_unlock),
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = FontFamily.SansSerif,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    Modifier
                        .width(140.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.9f)),
                )
            }
            }
        }
        }
    }
    }
    }
}

@Composable
private fun LockGlassToggleButton(
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    activeColor: Color = Color.White,
) {
    Box(
        modifier =
            Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = if (active) 0.16f else 0.08f))
                .border(1.dp, Color.White.copy(alpha = if (active) 0.30f else 0.10f), CircleShape)
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) activeColor else Color.White.copy(alpha = 0.72f),
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun LockScreenPlayerCard(
    title: String,
    artist: String,
    artworkUri: Uri?,
    clock: () -> Long,
    durationMs: Long,
    isPlaying: Boolean,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    isLiked: Boolean,
    onToggleLike: () -> Unit,
    shuffleEnabled: Boolean,
    onToggleShuffle: () -> Unit,
    sleepActive: Boolean,
    onCycleSleep: () -> Unit,
    nextTitle: String? = null,
    onSeek: (Long) -> Unit = {},
    coverShape: Shape = RoundedCornerShape(10.dp),
) {
    // Compact adaptive Obsidian Liquid Glass player pill: ~half the height of the old stacked
    // card so lyrics breathe freely, while preserving every control (like, shuffle, sleep,
    // scrub bar, prev, play/pause, next, and next-track hint).
    Box(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.14f),
                            Color.White.copy(alpha = 0.06f),
                            Color.White.copy(alpha = 0.11f),
                        ),
                    ),
                    RoundedCornerShape(28.dp),
                )
                .background(
                    Color.Black.copy(alpha = 0.18f),
                    RoundedCornerShape(28.dp),
                )
                .lockCardGlassReflection()
                .border(
                    1.2.dp,
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.50f),
                            Color.White.copy(alpha = 0.16f),
                            Color.White.copy(alpha = 0.10f),
                            Color.White.copy(alpha = 0.34f),
                        ),
                    ),
                    RoundedCornerShape(28.dp),
                )
                .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        // Row 1: Artwork + adaptive title/artist + compact Shuffle / Sleep / Like pills
        Row(verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = artworkUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier
                        .size(40.dp)
                        .clip(coverShape)
                        .background(Color.White.copy(alpha = 0.08f), coverShape),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = Color.White,
                    style =
                        TextStyle(
                            shadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 1f), 4f),
                        ),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.SansSerif,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text =
                        if (!nextTitle.isNullOrBlank()) {
                            "$artist · Next: $nextTitle"
                        } else {
                            artist
                        },
                    color = Color.White.copy(alpha = 0.60f),
                    fontSize = 11.sp,
                    fontFamily = FontFamily.SansSerif,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (shuffleEnabled) 0.28f else 0.12f))
                            .border(0.8.dp, Color.White.copy(alpha = if (shuffleEnabled) 0.48f else 0.28f), CircleShape)
                            .clickable(onClick = onToggleShuffle),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Filled.Shuffle,
                        contentDescription = null,
                        tint = if (shuffleEnabled) Color.White else Color.White.copy(alpha = 0.68f),
                        modifier = Modifier.size(15.dp),
                    )
                }
                Box(
                    modifier =
                        Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (sleepActive) 0.28f else 0.12f))
                            .border(0.8.dp, Color.White.copy(alpha = if (sleepActive) 0.48f else 0.28f), CircleShape)
                            .clickable(onClick = onCycleSleep),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Filled.Bedtime,
                        contentDescription = null,
                        tint = if (sleepActive) Color.White else Color.White.copy(alpha = 0.68f),
                        modifier = Modifier.size(15.dp),
                    )
                }
                Box(
                    modifier =
                        Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (isLiked) 0.28f else 0.12f))
                            .border(0.8.dp, Color.White.copy(alpha = if (isLiked) 0.48f else 0.28f), CircleShape)
                            .clickable(onClick = onToggleLike),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isLiked) MetrolistIcons.Filled.Favorite else MetrolistIcons.Filled.FavoriteBorder,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        // Row 2: Inline compact scrub bar with timestamps + transport controls
        val clockSeconds by
            remember(clock, durationMs) {
                derivedStateOf {
                    val now = clock()
                    (now / 1000L) to ((durationMs - now).coerceAtLeast(0L) / 1000L)
                }
            }
        var scrubFraction by remember(durationMs) { mutableStateOf<Float?>(null) }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                formatClock(clockSeconds.first * 1000L),
                color = Color.White.copy(alpha = 0.62f),
                fontSize = 10.sp,
                fontFamily = FontFamily.SansSerif,
            )
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .height(20.dp)
                        .pointerInput(durationMs) {
                            detectTapGestures { tap ->
                                if (durationMs > 0) {
                                    val fraction = (tap.x / size.width).coerceIn(0f, 1f)
                                    onSeek((fraction * durationMs).toLong())
                                }
                            }
                        }.pointerInput(durationMs) {
                            var dragFraction: Float? = null
                            detectHorizontalDragGestures(
                                onDragStart = { dragFraction = null },
                                onDragEnd = {
                                    dragFraction?.let { fraction ->
                                        if (durationMs > 0) onSeek((fraction * durationMs).toLong())
                                    }
                                    scrubFraction = null
                                },
                                onDragCancel = { scrubFraction = null },
                            ) { change, _ ->
                                change.consume()
                                if (durationMs > 0) {
                                    val fraction = (change.position.x / size.width).coerceIn(0f, 1f)
                                    dragFraction = fraction
                                    scrubFraction = fraction
                                }
                            }
                        },
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .drawWithContent {
                                val clockFraction = if (durationMs > 0) (clock().toFloat() / durationMs).coerceIn(0f, 1f) else 0f
                                val fraction = scrubFraction ?: clockFraction
                                drawRect(Color.White.copy(alpha = 0.22f), size = size)
                                if (fraction > 0f) {
                                    drawRect(Color.White, size = Size(size.width * fraction, size.height))
                                }
                                if (scrubFraction != null && size.width > 0f) {
                                    drawCircle(
                                        Color.White,
                                        radius = 6.dp.toPx(),
                                        center = Offset(size.width * fraction, size.height / 2f),
                                    )
                                }
                            },
                )
            }
            Text(
                "-${formatClock(clockSeconds.second * 1000L)}",
                color = Color.White.copy(alpha = 0.62f),
                fontSize = 10.sp,
                fontFamily = FontFamily.SansSerif,
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        // Row 3: Tight centered transport controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onPrevious),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = MetrolistIcons.Rounded.SkipPrevious,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.88f),
                    modifier = Modifier.size(22.dp),
                )
            }
            Box(
                modifier =
                    Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable(onClick = onPlayPause),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isPlaying) MetrolistIcons.Rounded.Pause else MetrolistIcons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(24.dp),
                )
            }
            Box(
                modifier =
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onNext),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = MetrolistIcons.Rounded.SkipNext,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.88f),
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
    }
}


/**
 * Loads lyrics through the same pipeline as the in-app lyrics screen: cached result first, then a
 * real provider fetch (which also populates the database the island card reads), falling back to
 * the raw database entity. Parsing uses the app's own LyricsUtils so timing matches the player.
 */
internal suspend fun loadLockScreenLines(
    repository: LyricsRepository?,
    database: MusicDatabase?,
    mediaId: String,
    title: String,
    artist: String,
    durationMs: Long?,
): LockLyrics {
    var raw: String? = null
    var songOffsetMs = 0L
    if (repository != null) {
        val cached = runCatching { repository.getCachedLyrics(mediaId) }.getOrNull()
        if (!cached?.lyrics.isNullOrBlank()) raw = cached?.lyrics
        if (raw == null) {
            val fetched = runCatching { repository.getLyrics(mediaId, title, artist, durationMs) }.getOrNull()
            if (!fetched?.lyrics.isNullOrBlank()) raw = fetched?.lyrics
        }
        songOffsetMs = runCatching { repository.getLyricsOffset(mediaId) }.getOrDefault(0).toLong()
    }
    if (raw == null && database != null) {
        val entity = runCatching { database.dao().lyrics(mediaId).first() }.getOrNull()
        if (!entity?.lyrics.isNullOrBlank()) {
            raw = entity?.lyrics
            songOffsetMs = entity?.offsetMs?.toLong() ?: 0L
        }
    }
    val text = raw.orEmpty()
    if (text.isBlank()) return LockLyrics()
    // Exactly the offset the music player applies to these same lyrics: the per-song offset
    // stored with the lyrics PLUS the global lyrics offset from playback settings. Without the
    // global part the lock screen drifted away from the player whenever that setting was moved.
    val offsetMs =
        LyricsUtils
            .combinedLyricsOffsetMs(
                songOffsetMs.coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt(),
                Settings.shared.globalLyricsOffsetMs,
            )
            .toLong()
    val entries =
        LyricsUtils.parseLyrics(text)
            .filter { it.text.isNotBlank() || !it.words.isNullOrEmpty() }
            .sortedBy { it.time }
    // Unsynced plain text parses to entries sharing one timestamp; spread those lines proportionally instead.
    if (entries.isNotEmpty() && (entries.size == 1 || entries.map { it.time }.distinct().size > 1)) {
        return LockLyrics(
            lines =
                entries.mapIndexed { index, entry ->
                    val nextTime = entries.getOrNull(index + 1)?.time?.minus(offsetMs)
                    val timings =
                        entry.words
                            ?.let { buildLyricWordTimings(entry.text, it, offsetMs, nextTime) }
                            ?.takeIf { it.isNotEmpty() }
                    LockLyricLine(
                        timeMs = entry.time - offsetMs,
                        text = if (timings != null) entry.text else entry.text.trim(),
                        words = timings,
                        rawWords = entry.words?.filter { !it.isBackground }.orEmpty(),
                        rawEndTimeMs = entries.getOrNull(index + 1)?.time,
                    )
                },
            offsetMs = offsetMs.toInt(),
        )
    }
    val plain = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.take(300).toList()
    val step = if (durationMs != null && durationMs > 0) durationMs / plain.size.coerceAtLeast(1) else 4_000L
    return LockLyrics(plain.mapIndexed { index, line -> LockLyricLine(index * step, line) }, offsetMs.toInt())
}

/** The lock-screen lyric clock: written once per frame by the playback loop, read in the
 * draw phase by the karaoke text. Kept out of composition so the whole screen does not
 * recompose at 60fps just to move the fill. */
internal class LockLyricClock {
    var nowMs by mutableLongStateOf(0L)
}

/** One lock-screen lyric line; [words] carry karaoke timings when the provider supplies them. */
internal data class LockLyricLine(
    /** Line start in PLAYBACK time (offsets already removed) — used to pick the active line. */
    val timeMs: Long,
    val text: String,
    val words: List<LyricWordTiming>? = null,
    /**
     * The provider's raw word timestamps and the raw line end, untouched. They are handed to the
     * player's own word-animation composable together with a position that carries the lyric
     * offsets, so the lock screen runs the exact same animation the in-app player draws — and
     * honours the Lyrics animation style set in settings.
     */
    val rawWords: List<WordTimestamp> = emptyList(),
    val rawEndTimeMs: Long? = null,
)

/** Lyrics plus the combined offset applied to them, so the overlay can use the player's clock. */
internal data class LockLyrics(
    val lines: List<LockLyricLine> = emptyList(),
    val offsetMs: Int = 0,
)

/**
 * Karaoke line drawn by the PLAYER'S OWN word-animation composable ([WordLevelLyrics]), with the
 * player's own clock as the position provider. That is what makes the lock screen fill identically
 * to the in-app player — same per-glyph sweep, same easing, same style — and it automatically
 * follows the Lyrics animation style chosen in settings (Apple / Braccato / Expressive / Simple /
 * None). Realtime: [smoothPosition] reads the shared player clock every frame. The sung words light
 * up in [accentColor], so the sweep reads as a colour flowing along the line on the vocal.
 */
@Composable
private fun KaraokeLyricText(
    line: LockLyricLine,
    fontSize: Float,
    weight: Int,
    lineAlpha: Float,
    engagement: Float,
    smoothPosition: () -> Long,
    isPlaying: Boolean,
    isActiveLine: Boolean,
    accentColor: Color,
    fitScale: Float = 1f,
    onFitOverflow: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val fittedSize = fontSize * fitScale
    val style =
        TextStyle(
            fontSize = fittedSize.sp,
            fontWeight = FontWeight(weight),
            fontFamily = FontFamily.SansSerif,
            lineHeight = (fittedSize * 1.15f).sp,
        )
    val baseAlpha = if (isActiveLine) lineAlpha else lineAlpha * (1f - 0.52f * engagement)
    val animationStyle = LyricsAnimationStyle.fromString(Settings.shared.lyricsAnimationStyle)
    if (line.rawWords.isEmpty() || animationStyle == LyricsAnimationStyle.NONE) {
        Text(
            text = line.text,
            style = style,
            color = Color.White.copy(alpha = baseAlpha),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier,
        )
        return
    }
    val textMeasurer = rememberTextMeasurer()
    Box(modifier = modifier) {
        WordLevelLyrics(
            mainText = line.text,
            words = line.rawWords,
            isActiveLine = isActiveLine,
            positionProvider = smoothPosition,
            adjustedEndTimeMs = line.rawEndTimeMs,
            lyricStyle = style,
            lineColor = { Color.White.copy(alpha = baseAlpha) },
            expressiveAccent = accentColor.copy(alpha = if (isActiveLine) 1f else lineAlpha * 0.9f),
            isBackground = false,
            focusedAlpha = { 0.35f },
            alignment = TextAlign.Center,
            textMeasurer = textMeasurer,
            isPlaying = isPlaying,
            animationStyle = animationStyle,
            prewarmMasks = isActiveLine,
            useFixedTone = true,
            unsungColor = Color.White,
        )
    }
}

/** Opacity by signed distance from the fractional active line (negative = previous lines). */
internal fun lyricAlphaForDistance(dist: Float): Float {
    if (dist >= 0f) {
        return when {
            dist < 1f -> 1f - 0.42f * dist
            dist < 2f -> 0.58f - 0.16f * (dist - 1f)
            dist < 3f -> 0.42f - 0.11f * (dist - 2f)
            dist < 4f -> 0.31f - 0.08f * (dist - 3f)
            dist < 5f -> 0.23f - 0.06f * (dist - 4f)
            else -> (0.17f - 0.04f * (dist - 5f)).coerceAtLeast(0.06f)
        }
    }
    val above = -dist
    return when {
        above < 1f -> 1f - 0.56f * above
        above < 2f -> 0.44f - 0.18f * (above - 1f)
        above < 3f -> 0.26f - 0.12f * (above - 2f)
        else -> (0.14f - 0.08f * (above - 3f)).coerceAtLeast(0f)
    }
}

/** Font size by signed distance from the stepped transition position. The active line is
 * markedly larger than its neighbours, like the reference lock-screen players, and everything
 * morphs inside its fixed slot so the size change never moves other lines. */
private fun lyricSizeForDistance(dist: Float): Float {
    // Deliberately subtle morph (32sp active -> 27sp neighbour): the size swing used
    // to move every glyph while the karaoke fill travelled, so the text looked like
    // it was sliding around. Lines now stay put; only the fill and the one-slot
    // glide move.
    val t = kotlin.math.abs(dist)
    // Active line is now clearly the biggest thing in the stack (37sp) and shrinks quickly into the
    // 26.5sp neighbours, so the eye lands on the sung line while the text still fits its slot.
    return if (t < 1f) 41f - 11.5f * t else 29.5f - 1.5f * kotlin.math.min(t - 1f, 2.5f)
}

internal fun formatClock(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}

/** Downscales the cover and softens it so it reads as a frosted lock-screen backdrop. */
internal fun blurredCover(src: Bitmap): Bitmap {
    val targetWidth = 96
    val targetHeight = (src.height * targetWidth / src.width.coerceAtLeast(1)).coerceIn(1, 160)
    val scaled = Bitmap.createScaledBitmap(src, targetWidth, targetHeight, true)
    val width = scaled.width
    val height = scaled.height
    var pixels = IntArray(width * height)
    scaled.getPixels(pixels, 0, width, 0, 0, width, height)
    repeat(2) { pixels = blurPass(pixels, width, height, radius = 5) }
    return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
}

private fun blurPass(px: IntArray, width: Int, height: Int, radius: Int): IntArray {
    val out = IntArray(px.size)
    for (y in 0 until height) {
        for (x in 0 until width) {
            var a = 0
            var r = 0
            var g = 0
            var b = 0
            var n = 0
            for (dy in -radius..radius) {
                val yy = (y + dy).coerceIn(0, height - 1)
                val row = yy * width
                for (dx in -radius..radius) {
                    val xx = (x + dx).coerceIn(0, width - 1)
                    val p = px[row + xx]
                    a += (p ushr 24) and 0xFF
                    r += (p ushr 16) and 0xFF
                    g += (p ushr 8) and 0xFF
                    b += p and 0xFF
                    n++
                }
            }
            out[y * width + x] = (((a / n) shl 24) or ((r / n) shl 16) or ((g / n) shl 8) or (b / n))
        }
    }
    return out
}

/**
 * Glass reflection pass for the lockscreen song card, drawn over the card content:
 *  - a soft elliptical gloss riding the upper-left of the card (the "window" reflection),
 *  - one narrow diagonal specular band (only its middle stop is lit),
 *  - a catch-light along the top edge and a faint bounce along the bottom edge.
 * Everything is clipped by the card's own shape, so the reflections stay inside the glass.
 */
private fun Modifier.lockCardGlassReflection(): Modifier =
    drawWithContent {
        drawContent()
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@drawWithContent

        // Curved upper-left meniscus gloss for crystal-clear Liquid Glass depth.
        drawOval(
            brush =
                Brush.radialGradient(
                    0f to Color.White.copy(alpha = 0.24f),
                    0.45f to Color.White.copy(alpha = 0.08f),
                    1f to Color.Transparent,
                    center = Offset(w * 0.26f, h * 0.12f),
                    radius = maxOf(w, h) * 0.58f,
                ),
            topLeft = Offset(w * 0.01f, -h * 0.16f),
            size = Size(w * 0.82f, h * 0.64f),
        )

        // Subtle curved lower-right caustic glow.
        drawOval(
            brush =
                Brush.radialGradient(
                    0f to Color.White.copy(alpha = 0.10f),
                    0.65f to Color.Transparent,
                    1f to Color.Transparent,
                    center = Offset(w * 0.82f, h * 0.92f),
                    radius = maxOf(w, h) * 0.36f,
                ),
            topLeft = Offset(w * 0.48f, h * 0.58f),
            size = Size(w * 0.56f, h * 0.52f),
        )

        // Soft diagonal refraction sweep across the clear glass pane.
        drawRect(
            brush =
                Brush.linearGradient(
                    0f to Color.Transparent,
                    0.42f to Color.Transparent,
                    0.5f to Color.White.copy(alpha = 0.13f),
                    0.58f to Color.Transparent,
                    1f to Color.Transparent,
                    start = Offset(-w * 0.12f, 0f),
                    end = Offset(w * 0.72f, h),
                ),
        )

        val stroke = 1.1.dp.toPx()
        // Crisp specular catch-light along the top rim.
        drawLine(
            brush =
                Brush.horizontalGradient(
                    0f to Color.Transparent,
                    0.18f to Color.White.copy(alpha = 0.46f),
                    0.5f to Color.White.copy(alpha = 0.58f),
                    0.82f to Color.White.copy(alpha = 0.36f),
                    1f to Color.Transparent,
                ),
            start = Offset(w * 0.05f, stroke * 0.5f),
            end = Offset(w * 0.95f, stroke * 0.5f),
            strokeWidth = stroke,
        )
        // Soft internal bounce along the bottom rim.
        drawLine(
            brush =
                Brush.horizontalGradient(
                    0f to Color.Transparent,
                    0.25f to Color.White.copy(alpha = 0.20f),
                    0.75f to Color.White.copy(alpha = 0.16f),
                    1f to Color.Transparent,
                ),
            start = Offset(w * 0.08f, h - stroke * 0.5f),
            end = Offset(w * 0.92f, h - stroke * 0.5f),
            strokeWidth = stroke,
        )
    }
