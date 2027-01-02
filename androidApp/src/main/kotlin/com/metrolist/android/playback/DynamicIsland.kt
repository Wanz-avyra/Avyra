package com.metrolist.android.playback

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.ClipDrawable
import android.media.AudioManager
import android.widget.SeekBar
import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import android.net.Uri
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.RequiresApi
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import coil3.load
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.media3.common.Player
import com.metrolist.android.MainActivity
import com.metrolist.android.R
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.SongLikeState
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Enter motion for a new lyric line: the same 250ms ease the in-app active line uses. */
private const val LYRIC_ENTRY_MS = 250L

/**
 * "Dynamic Island": a small pure-black iOS-style capsule pill that floats over every app while music plays. It
 * defaults to the front-camera cutout (falling back to top-centre), shows the cover, song, artist
 * and a tiny equalizer. Its position is fixed to the camera anchor plus the offsets chosen in
 * Settings. The island is pill-only: cover, title, artist (or the current lyric line),
 * a tiny equalizer and a thin progress strip. Swipe up flicks it away for the rest of
 * the song, swipe sideways skips, long-press likes, tap opens the app.
 */
object DynamicIsland {
    private var dismissedSongKey: String? = null
    private var view: IslandView? = null
    private var windowManager: WindowManager? = null
    private var lastPermissionRequestMs = 0L
    // The island only lives over OTHER apps: hidden while Avyra is foregrounded,
    // shown again when the app goes to background (process lifecycle below).
    private var lifecycleObserved = false
    private var appInForeground = true
    private var lastContext: Context? = null
    private var lastTitle: String? = null
    private var lastArtist: String? = null
    private var lastArtworkUri: Uri? = null
    private var lastIsPlaying = false
    private var lastHasSong = false
    private var lastLyricLine: String? = null
    private var lastLyricWords: List<IslandLyricWord>? = null
    private var lastLyricPositionMs = -1L
    private var lastLyricPlaybackSpeed = 1f

    /** One word of the pill's live lyric line with its sung progress (0f..1f) and timing. */
    data class IslandLyricWord(
        val startChar: Int,
        val endChar: Int,
        val progress: Float,
        val startMs: Long = 0L,
        val endMs: Long = 0L,
    )

    /** Overlays need the user's explicit "Display over other apps" approval; ask for it once the toggle is on. */
    fun requestPermissionIfNeeded(context: Context) {
        if (!Settings.shared.dynamicIsland) return
        if (canDrawOverlays(context)) return
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastPermissionRequestMs < 20_000L) return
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

    private fun canDrawOverlays(context: Context): Boolean =
        runCatching { android.provider.Settings.canDrawOverlays(context) }.getOrDefault(false)

    /** Called whenever the song, artwork or play state changes. The pill itself only shows while the app is in the background (see [ensureLifecycleObserver]). */
    fun sync(
        context: Context,
        title: String?,
        artist: String?,
        artworkUri: Uri?,
        isPlaying: Boolean,
        hasSong: Boolean,
        lyricLine: String? = null,
        lyricWords: List<IslandLyricWord>? = null,
        lyricPositionMs: Long = -1L,
        lyricPlaybackSpeed: Float = 1f,
    ) {
        val app = context.applicationContext
        ensureLifecycleObserver()
        lastContext = app
        lastTitle = title
        lastArtist = artist
        lastArtworkUri = artworkUri
        lastIsPlaying = isPlaying
        lastHasSong = hasSong
        lastLyricLine = lyricLine
        lastLyricWords = lyricWords
        lastLyricPositionMs = lyricPositionMs
        lastLyricPlaybackSpeed = lyricPlaybackSpeed
        val wantsShow = Settings.shared.dynamicIsland && hasSong && !title.isNullOrBlank()
        if (!wantsShow) {
            dismissedSongKey = null
            dismiss()
            return
        }
        if (appInForeground) {
            // Inside Avyra the mini player / now-playing already show the song:
            // keep the floating pill hidden until the user leaves the app.
            dismiss()
            return
        }
        val songKey = title.orEmpty() + "|" + artist.orEmpty()
        if (dismissedSongKey == songKey) {
            // The user flicked the pill away for this song; keep it gone until the song
            // changes instead of resurrecting it on the next sync (which fires on every
            // lyric/play-state change).
            return
        }
        dismissedSongKey = null
        if (!canDrawOverlays(app)) {
            // Turning the island on in Settings should prompt for the overlay right away, not next launch.
            requestPermissionIfNeeded(app)
            return
        }
        val wm = windowManager ?: (app.getSystemService(Context.WINDOW_SERVICE) as WindowManager).also { windowManager = it }
        val island =
            view ?: IslandView(app).also { created ->
                view = created
                if (!attach(app, wm, created)) {
                    view = null
                    return
                }
            }
        island.update(title.orEmpty(), artist.orEmpty(), artworkUri, isPlaying, lyricLine, lyricWords, lyricPositionMs, lyricPlaybackSpeed)
        island.applyDesiredLayout()
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun attach(context: Context, wm: WindowManager, island: IslandView): Boolean {
        island.bindWindow(wm)
        val params = island.initialLayoutParams(context)
        return try {
            wm.addView(island, params)
            true
        } catch (error: Exception) {
            false
        }
    }

    fun dismiss() {
        val island = view ?: return
        view = null
        island.release()
        runCatching { windowManager?.removeView(island) }
    }

    /**
     * Watches process foreground state: coming to the foreground hides the pill
     * immediately; going to the background re-syncs it from the last state so it
     * appears over the launcher/other apps without waiting for the next tick.
     */
    private fun ensureLifecycleObserver() {
        if (lifecycleObserved) return
        runCatching {
            val lifecycle = ProcessLifecycleOwner.get().lifecycle
            appInForeground = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            lifecycle.addObserver(
                object : DefaultLifecycleObserver {
                    override fun onStart(owner: LifecycleOwner) {
                        appInForeground = true
                        dismiss()
                    }

                    override fun onStop(owner: LifecycleOwner) {
                        appInForeground = false
                        val context = lastContext ?: return
                        sync(
                            context = context,
                            title = lastTitle,
                            artist = lastArtist,
                            artworkUri = lastArtworkUri,
                            isPlaying = lastIsPlaying,
                            hasSong = lastHasSong,
                            lyricLine = lastLyricLine,
                            lyricWords = lastLyricWords,
                            lyricPositionMs = lastLyricPositionMs,
                            lyricPlaybackSpeed = lastLyricPlaybackSpeed,
                        )
                    }
                },
            )
            lifecycleObserved = true
        }
    }

    /** Remembers that the user flicked the pill away for [key] so sync() stays quiet. */
    fun markDismissed(key: String) {
        dismissedSongKey = key
    }

    /** Opens the app from the pill. */
    private fun openApp(context: Context) {
        runCatching {
            context.startActivity(
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT),
            )
        }
    }

    private fun dp(context: Context, value: Float): Int = (value * context.resources.displayMetrics.density).toInt()

    private fun pillWidthPx(context: Context): Int =
        dp(context, Settings.shared.dynamicIslandWidthDp.toFloat().coerceIn(150f, 340f))

    /** Extra window margin (dp) reserved around the pill for its side effects. */
    private fun effectMarginDp(): Int {
        val settings = Settings.shared
        if (!settings.dynamicIslandEffectEnabled) return 0
        val reach = settings.dynamicIslandEffectReachDp.coerceIn(4, 32)
        return when (settings.dynamicIslandEffectStyle.coerceIn(0, 3)) {
            // Ambient glow: room for the spread plus the blur bleed.
            0 -> (reach + 10).coerceAtMost(42)
            // Neon rim: just a small halo around the edge.
            1 -> 6
            // Sparkles drift around the pill.
            2 -> (reach + 10).coerceAtMost(42)
            // Pulse rings travel outward before fading.
            else -> (reach + 14).coerceAtMost(48)
        }
    }

    private fun effectMarginPx(context: Context): Int = dp(context, effectMarginDp().toFloat())

    /** Centre of the front-camera cutout, or null on devices without a usable cutout. */
    private fun cameraCenterPx(context: Context): FloatArray? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        val wm = context.getSystemService(WindowManager::class.java) ?: return null
        @Suppress("DEPRECATION")
        val cutout = wm.defaultDisplay?.cutout ?: return null
        val rect = cutout.boundingRects.firstOrNull { it.width() > 0 && it.height() > 0 } ?: return null
        return floatArrayOf(rect.exactCenterX(), rect.exactCenterY())
    }

    /**
     * Horizontal pill anchor by mode; the visible pill always starts at the top edge.
     * - 0 Auto (default): portrait follows the camera cutout; fullscreen landscape
     *   (games — a landscape cutout sits on a long edge, not the top centre) pins the
     *   pill to the top-centre of the screen.
     * - 1 Always top-centre: fixed top-centre anchor in every orientation.
     * - 2 Always camera cutout: keeps the horizontal camera alignment in every orientation.
     */
    private fun useTopCenterPosition(context: Context): Boolean {
        return when (Settings.shared.dynamicIslandPositionMode) {
            1 -> true
            2 -> false
            else -> {
                val metrics = context.resources.displayMetrics
                metrics.widthPixels > metrics.heightPixels
            }
        }
    }

    private fun desiredX(context: Context, widthPx: Int): Int {
        val density = context.resources.displayMetrics.density
        val screenWidth = context.resources.displayMetrics.widthPixels
        val baseCenter =
            if (useTopCenterPosition(context)) {
                screenWidth / 2f
            } else {
                cameraCenterPx(context)?.get(0) ?: (screenWidth / 2f)
            }
        val x = (baseCenter - widthPx / 2f + Settings.shared.dynamicIslandXOffsetDp * density).roundToInt()
        return x.coerceIn(0, (screenWidth - widthPx).coerceAtLeast(0))
    }

    private fun desiredY(context: Context, heightPx: Int): Int {
        val density = context.resources.displayMetrics.density
        val screenHeight = context.resources.displayMetrics.heightPixels
        val margin = effectMarginPx(context)
        // The pill is centred inside an effect margin; move the window itself up by that margin
        // so the visible pill, not its effect canvas, touches the top of the device status bar.
        val y = (Settings.shared.dynamicIslandYOffsetDp * density - margin).roundToInt()
        return y.coerceIn(-margin - dp(context, 10f), (screenHeight - heightPx).coerceAtLeast(-margin))
    }


    private class IslandView(context: Context) : FrameLayout(context) {
        private val density = context.resources.displayMetrics.density
        private val coverSize = (30 * density).toInt()
        private val pillCover: ImageView
        private val pillTitle: TextView
        private val pillArtist: TextView
        private val pillEqualizer: EqualizerView
        private val pillRow: LinearLayout
        private val pillContainer: FrameLayout
        private val effectView: PillEffectView
        private var longPressed = false
        private val longPressRunnable =
            Runnable {
                if (!movedBeyondSlop && isAttachedToWindow) {
                    longPressed = true
                    val player = runCatching { MusicService.instance?.player }.getOrNull()
                    val songItem = runCatching { player?.currentSong?.value }.getOrNull()
                    songItem?.let { SongLikeState.toggleLike(it) }
                    performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
                }
            }
        private var loadedArtwork: Uri? = null
        private var windowManager: WindowManager? = null
        private var velocityTracker: android.view.VelocityTracker? = null
        private var dismissing = false
        private var pillSpringAnimator: ValueAnimator? = null
        private var grabTranslationY = 0f
        private var downRawX = 0f
        private var downRawY = 0f
        private var movedBeyondSlop = false
        private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
        private var lastIsPlaying = false
        private var lastPillLyricKey: String? = null
        private var lastPillLyricHash: Int = 0
        private var lastLyricFrameNanos: Long = 0L
        private var lyricFrameAnimator: ValueAnimator? = null
        private var lyricAnimText: String? = null
        private var lyricAnimWords: List<IslandLyricWord> = emptyList()
        private var lyricAnimPositionMs = -1L
        private var lyricAnimSnapshotNanos = 0L
        private var lyricAnimSpeed = 1f
        private var lyricAnimPlaying = false
        private var lyricEntryAnimator: ValueAnimator? = null
        private var lyricEntryText: String? = null
        private var lastEffectStyle = -1
        private var lastEffectColorMode = -1
        private var lastEffectIntensity = -1
        private var lastEffectReach = -1
        private var lastEffectPulse = false
        private var lastEffectEnabled = false
        private var lastEffectMarginPx = -1
        private var lastEffectCornerPx = -1f
        private var effectColorKey: String? = null
        private var effectArtworkColor: Int = Color.rgb(245, 168, 130)
        private var currentSongKey = ""
        private var layoutAnimator: ValueAnimator? = null
        private var coverSpinAnimator: ValueAnimator? = null
        private var lastOpacity = -1
        private var lastStyle = -1
        private var lastCornerDp = -1
        private var currentCornerPx = 26f * density
        private var currentArtworkUri: Uri? = null
        private var artworkBitmap: Bitmap? = null
        private var artworkBackgroundKey: String? = null
        private val artworkScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        private val glossViews = mutableListOf<View>()
        private val pillOutlineProvider =
            object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: android.graphics.Outline) {
                    val radius =
                        if (lastStyle == 1 || lastStyle == 2 || lastStyle == 3 || lastStyle == 4) {
                            currentCornerPx
                        } else {
                            view.height / 2f
                        }
                    outline.setRoundRect(0, 0, view.width, view.height, radius)
                }
            }

        init {
            // Side effects (glow, rim, sparkles, rings) are drawn by effectView in the
            // margin around the pill; the pill itself lives in pillContainer, centred
            // inside that margin so effects can bleed outside the pill bounds while the
            // camera-centred positioning stays exactly as before.
            val effectMargin = effectMarginPx(context)
            effectView = PillEffectView(context)
            addView(
                effectView,
                LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
            )
            pillContainer =
                FrameLayout(context).apply {
                    background = iosPillBackground()
                    clipToOutline = true
                    outlineProvider = pillOutlineProvider
                    elevation = 10 * density
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        outlineAmbientShadowColor = Color.argb(110, 0, 0, 0)
                        outlineSpotShadowColor = Color.argb(170, 8, 8, 24)
                    }
                }
            addView(
                pillContainer,
                LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    nominalPillHeightPx(),
                ).apply { setMargins(effectMargin, effectMargin, effectMargin, effectMargin) },
            )

            pillRow =
                LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(context, 6f), dp(context, 6f), dp(context, 10f), dp(context, 6f))
                }
            pillCover =
                ImageView(context).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    background =
                        GradientDrawable().apply {
                            setColor(Color.argb(70, 255, 255, 255))
                        }
                    setImageResource(android.R.drawable.ic_media_play)
                }
            // The cover is a spinning disc: a circular-clipped frame holds the square
            // artwork, which rotates like a vinyl record while music plays. A rotating
            // square always covers its inscribed circle, so no empty corners can show.
            val pillCoverFrame =
                FrameLayout(context).apply {
                    clipToOutline = true
                    outlineProvider =
                        object : ViewOutlineProvider() {
                            override fun getOutline(
                                view: View,
                                outline: android.graphics.Outline,
                            ) {
                                outline.setOval(0, 0, view.width, view.height)
                            }
                        }
                    addView(
                        pillCover,
                        FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        ),
                    )
                }
            pillRow.addView(pillCoverFrame, LinearLayout.LayoutParams(coverSize, coverSize))
            val pillTexts =
                LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    val margin = dp(context, 8f)
                    setPadding(margin, 0, margin, 0)
                }
            pillTitle =
                TextView(context).apply {
                    setTextColor(Color.WHITE)
                    setShadowLayer(4f, 0f, 1f, Color.argb(130, 0, 0, 0))
                    textSize = 12f
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                }
            pillArtist =
                TextView(context).apply {
                    setTextColor(Color.rgb(152, 152, 159))
                    setShadowLayer(3f, 0f, 1f, Color.argb(130, 0, 0, 0))
                    textSize = 10f
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                }
            pillTexts.addView(pillTitle)
            pillTexts.addView(pillArtist)
            pillRow.addView(
                pillTexts,
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
            )
            // The waveform equalizer sits at the pill's far right edge, like iOS.
            pillEqualizer = EqualizerView(context)
            pillRow.addView(
                pillEqualizer,
                LinearLayout.LayoutParams(dp(context, 17f), dp(context, 14f)).apply { leftMargin = dp(context, 8f) },
            )
            pillContainer.addView(
                pillRow,
                LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
            )

            // Liquid-glass specular layers (only visible in the Liquid Glass style).
            val glossTop =
                glossLayer(
                    colors = intArrayOf(Color.argb(118, 255, 255, 255), Color.argb(0, 255, 255, 255)),
                    orientation = GradientDrawable.Orientation.TOP_BOTTOM,
                )
            val glossBottom =
                glossLayer(
                    colors = intArrayOf(Color.argb(0, 0, 0, 0), Color.argb(92, 0, 0, 0)),
                    orientation = GradientDrawable.Orientation.TOP_BOTTOM,
                )
            glossViews += glossTop
            glossViews += glossBottom
            pillContainer.addView(glossTop, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(context, 20f), Gravity.TOP))
            pillContainer.addView(glossBottom, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(context, 18f), Gravity.BOTTOM))
            // A tilted reflection streak drifting across the clear glass.
            val glossBand =
                glossLayer(
                    colors =
                        intArrayOf(
                            Color.argb(0, 255, 255, 255),
                            Color.argb(92, 255, 255, 255),
                            Color.argb(0, 255, 255, 255),
                        ),
                    orientation = GradientDrawable.Orientation.LEFT_RIGHT,
                ).apply { rotation = -18f }
            glossViews += glossBand
            pillContainer.addView(
                glossBand,
                LayoutParams(dp(context, 110f), dp(context, 170f), Gravity.TOP or Gravity.START).apply {
                    leftMargin = dp(context, 26f)
                    topMargin = -dp(context, 60f)
                },
            )

        }

        fun bindWindow(wm: WindowManager) {
            windowManager = wm
        }

        fun initialLayoutParams(context: Context): WindowManager.LayoutParams {
            val marginPx = effectMarginPx(context)
            val windowWidth = pillWidthPx(context) + marginPx * 2
            val windowHeight = nominalPillHeightPx() + marginPx * 2
            val params = makeParams(context, windowWidth, windowHeight)
            params.x = desiredX(context, windowWidth)
            params.y = desiredY(context, windowHeight)
            return params
        }

        private fun makeParams(
            context: Context,
            width: Int,
            height: Int,
        ): WindowManager.LayoutParams {
            val params =
                WindowManager.LayoutParams(
                    width,
                    height,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                    PixelFormat.TRANSLUCENT,
                )
            params.gravity = Gravity.TOP or Gravity.START
            params.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            params.setTitle("AvyraIsland")
            // Ask the system to blur what is behind the pill; honoured on launchers that support blur-behind.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                params.flags = params.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
            }
            return params
        }

        private fun nominalPillHeightPx(): Int = dp(context, 42f)

        /** Re-applies position/length from settings (camera base + user offsets) when anything changed. */
        fun applyDesiredLayout() {
            val wm = windowManager ?: return
            if (layoutAnimator?.isRunning == true) return
            val params = layoutParams as? WindowManager.LayoutParams ?: return
            val marginPx = effectMarginPx(context)
            val targetW = pillWidthPx(context) + marginPx * 2
            val targetH = nominalPillHeightPx() + marginPx * 2
            val targetX = desiredX(context, targetW)
            val targetY = desiredY(context, targetH)
            if (params.width != targetW || params.height != targetH || params.x != targetX || params.y != targetY) {
                val fromW = params.width.takeIf { it > 0 } ?: measuredWidth.coerceAtLeast(1)
                val fromH = params.height.takeIf { it > 0 } ?: measuredHeight.coerceAtLeast(1)
                val fromX = params.x
                val fromY = params.y
                val animator =
                    ValueAnimator.ofFloat(0f, 1f).apply {
                        duration = 240
                        interpolator = DecelerateInterpolator(1.5f)
                        addUpdateListener { anim ->
                            val f = anim.animatedValue as Float
                            params.width = (fromW + (targetW - fromW) * f).roundToInt().coerceAtLeast(1)
                            params.height = (fromH + (targetH - fromH) * f).roundToInt().coerceAtLeast(1)
                            params.x = (fromX + (targetX - fromX) * f).roundToInt()
                            params.y = (fromY + (targetY - fromY) * f).roundToInt()
                            runCatching { wm.updateViewLayout(this@IslandView, params) }
                        }
                        addListener(
                            object : AnimatorListenerAdapter() {
                                override fun onAnimationEnd(animation: Animator) {
                                    layoutAnimator = null
                                }

                                override fun onAnimationCancel(animation: Animator) {
                                    layoutAnimator = null
                                }
                            },
                        )
                    }
                layoutAnimator = animator
                animator.start()
            }
        }

        /**
         * Karaoke colors for the pill lyric: sung words brighten with a soft WHITE flow.
         * Optimized to emit minimal spans (1 base span + 1 span per fully sung word +
         * character spans only for the single word actively flowing).
         */
        private fun spannedPillLyric(
            text: String,
            words: List<IslandLyricWord>?,
            positionMs: Long = -1L,
        ): CharSequence {
            if (text.isEmpty() || words.isNullOrEmpty()) return text
            val sung = Color.WHITE
            val unsung = Color.rgb(152, 152, 159)
            val flowStart = Color.rgb(236, 236, 238)
            val spanned = android.text.SpannableString(text)
            spanned.setSpan(
                android.text.style.ForegroundColorSpan(unsung),
                0,
                text.length,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
            var mergedSungEnd = -1
            var mergedSungStart = -1
            for (i in words.indices) {
                val word = words[i]
                val progress = if (positionMs >= 0L) lyricProgressAt(word, positionMs) else word.progress
                if (progress <= 0f) continue
                val start = word.startChar.coerceIn(0, text.length)
                val end = word.endChar.coerceIn(start, text.length)
                if (end <= start) continue
                if (progress >= 1f) {
                    if (mergedSungStart < 0) {
                        mergedSungStart = start
                        mergedSungEnd = end
                    } else if (start <= mergedSungEnd + 2) {
                        // Coalesce contiguous sung words (including intervening spaces) into one span.
                        mergedSungEnd = end
                    } else {
                        spanned.setSpan(
                            android.text.style.ForegroundColorSpan(sung),
                            mergedSungStart,
                            mergedSungEnd,
                            android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                        )
                        mergedSungStart = start
                        mergedSungEnd = end
                    }
                    continue
                }
                if (mergedSungStart >= 0) {
                    spanned.setSpan(
                        android.text.style.ForegroundColorSpan(sung),
                        mergedSungStart,
                        mergedSungEnd,
                        android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                    )
                    mergedSungStart = -1
                    mergedSungEnd = -1
                }
                val wordLen = (end - start).coerceAtLeast(1)
                val spanFloat = wordLen * progress
                val sungChars = spanFloat.toInt()
                for (charIndex in start until end) {
                    val local = charIndex - start
                    val color =
                        when {
                            local < sungChars ->
                                lerpColor(flowStart, sung, (local + 1f) / wordLen)

                            local == sungChars -> {
                                val frac = spanFloat - sungChars
                                val flow = lerpColor(flowStart, sung, (local + 1f) / wordLen)
                                lerpColor(unsung, flow, frac)
                            }

                            else -> continue
                        }
                    spanned.setSpan(
                        android.text.style.ForegroundColorSpan(color),
                        charIndex,
                        charIndex + 1,
                        android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                    )
                }
            }
            if (mergedSungStart >= 0) {
                spanned.setSpan(
                    android.text.style.ForegroundColorSpan(sung),
                    mergedSungStart,
                    mergedSungEnd,
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                )
            }
            return spanned
        }

        private fun lerpColor(from: Int, to: Int, fraction: Float): Int {
            val t = fraction.coerceIn(0f, 1f)
            val r = (Color.red(from) + (Color.red(to) - Color.red(from)) * t).roundToInt()
            val g = (Color.green(from) + (Color.green(to) - Color.green(from)) * t).roundToInt()
            val b = (Color.blue(from) + (Color.blue(to) - Color.blue(from)) * t).roundToInt()
            return Color.rgb(r, g, b)
        }

        private fun lyricProgressAt(word: IslandLyricWord, positionMs: Long): Float {
            if (word.endMs > word.startMs) {
                return ((positionMs - word.startMs).toFloat() / (word.endMs - word.startMs).toFloat())
                    .coerceIn(0f, 1f)
            }
            return word.progress
        }

        /**
         * Renders one karaoke frame from the latest service snapshot, extrapolated to now with
         * the monotonic clock. The service only snapshots every ~60ms; interpolating here on
         * the view's own frame animator is what makes the flowing colour move smoothly
         * instead of stepping (and blinking between stale/fresh buckets) at the poll cadence.
         */
        private fun renderPillLyricFrame(force: Boolean = false) {
            val text = lyricAnimText ?: return
            val words = lyricAnimWords
            if (text.isEmpty() || words.isEmpty()) return
            val nowNanos = System.nanoTime()
            // Cap karaoke text updates at ~30fps: silky smooth to the eye while slashing GC/layout cost.
            if (!force && text == lyricEntryText && nowNanos - lastLyricFrameNanos < 33_000_000L) return
            val positionMs =
                when {
                    LyricsPlaybackClock.isFresh() -> LyricsPlaybackClock.positionMs()
                    lyricAnimPositionMs >= 0L -> {
                        val elapsedMs =
                            if (lyricAnimPlaying && lyricAnimSnapshotNanos > 0L) {
                                (((nowNanos - lyricAnimSnapshotNanos) / 1_000_000L) * lyricAnimSpeed)
                                    .toLong()
                            } else {
                                0L
                            }
                        (lyricAnimPositionMs + elapsedMs).coerceAtLeast(0L)
                    }
                    else -> -1L
                }
            if (text != lyricEntryText) {
                lyricEntryText = text
                animateLyricLineEntry()
            }
            // Zero-allocation bucket hash instead of words.map { copy } + joinToString(",").
            var hash = text.hashCode()
            for (i in words.indices) {
                val p = if (positionMs >= 0L) lyricProgressAt(words[i], positionMs) else words[i].progress
                hash = 31 * hash + (p * 180f).roundToInt()
            }
            if (!force && hash == lastPillLyricHash && text == lastPillLyricKey) return
            lastLyricFrameNanos = nowNanos
            lastPillLyricHash = hash
            lastPillLyricKey = text
            pillArtist.text = spannedPillLyric(text, words, positionMs)
        }

        /**
         * The player's lyric entry motion, reproduced on the pill: the new line comes in with a
         * short fade and a gentle upward rise (the same 250ms ease the in-app lyrics use when a
         * line becomes the active one), so a line change in the pill looks like the player.
         */
        private fun animateLyricLineEntry() {
            lyricEntryAnimator?.cancel()
            val risePx = 7f * (pillArtist.resources.displayMetrics.density)
            val startAlpha = pillArtist.alpha
            pillArtist.translationY = risePx
            val animator = ValueAnimator.ofFloat(0f, 1f)
            animator.duration = LYRIC_ENTRY_MS
            animator.interpolator = DecelerateInterpolator()
            animator.addUpdateListener { animation ->
                val t = animation.animatedFraction
                pillArtist.translationY = risePx * (1f - t)
                pillArtist.alpha = startAlpha + (1f - startAlpha) * t
            }
            animator.addListener(
                object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        pillArtist.translationY = 0f
                        pillArtist.alpha = 1f
                    }
                },
            )
            lyricEntryAnimator = animator
            animator.start()
        }

        private fun clearLyricLineEntry() {
            lyricEntryAnimator?.cancel()
            lyricEntryAnimator = null
            lyricEntryText = null
            pillArtist.translationY = 0f
            pillArtist.alpha = 1f
        }

        private fun syncLyricFrameAnimator() {
            val animator =
                lyricFrameAnimator
                    ?: ValueAnimator.ofFloat(0f, 1f)
                        .apply {
                            duration = 60_000L
                            repeatCount = ValueAnimator.INFINITE
                            repeatMode = ValueAnimator.RESTART
                            interpolator = LinearInterpolator()
                            addUpdateListener { renderPillLyricFrame() }
                        }.also { lyricFrameAnimator = it }
            if (lyricAnimPlaying && lyricAnimText != null && lyricAnimWords.isNotEmpty()) {
                if (!animator.isStarted) {
                    animator.start()
                } else if (animator.isPaused) {
                    animator.resume()
                } else if (!animator.isRunning) {
                    animator.start()
                }
            } else {
                animator.pause()
            }
        }

        private fun stopLyricFrameAnimator() {
            lyricFrameAnimator?.cancel()
            lyricFrameAnimator = null
        }

        /** Spins the round cover like a vinyl record while playing; freezes on pause. */
        private fun updateCoverSpin(playing: Boolean) {
            if (playing) {
                val animator =
                    coverSpinAnimator
                        ?: ValueAnimator.ofFloat(0f, 360f)
                            .apply {
                                duration = 9_000L
                                repeatCount = ValueAnimator.INFINITE
                                repeatMode = ValueAnimator.RESTART
                                interpolator = LinearInterpolator()
                                addUpdateListener { spinAnimator ->
                                    pillCover.rotation = spinAnimator.animatedValue as Float
                                }
                            }.also { coverSpinAnimator = it }
                if (animator.isPaused) {
                    animator.resume()
                } else if (!animator.isRunning) {
                    animator.start()
                }
            } else {
                coverSpinAnimator?.pause()
            }
        }

        fun update(
            titleText: String,
            artistText: String,
            artworkUri: Uri?,
            isPlaying: Boolean,
            lyricLine: String?,
            lyricWords: List<IslandLyricWord>?,
            lyricPositionMs: Long = -1L,
            lyricPlaybackSpeed: Float = 1f,
        ) {
            currentArtworkUri = artworkUri
            applyAppearance()
            // Latch key for swipe-up dismiss; must match the key sync() builds.
            currentSongKey = titleText + "|" + artistText
            if (pillTitle.text.toString() != titleText) pillTitle.text = titleText
            // Pill mode sings along in real time: swap the artist line for the current lyric
            // line with a flowing karaoke fill. The service sends a word-timing snapshot from
            // its smooth realtime anchor clock every ~60ms; between snapshots this view
            // extrapolates the fill on its own frame animator (see renderPillLyricFrame), so
            // the colour flows per-frame instead of stepping/blinking at the poll cadence.
            val lyricText =
                lyricLine?.takeIf { it.isNotBlank() && Settings.shared.dynamicIslandShowLyrics }
            if (lyricText != null && !lyricWords.isNullOrEmpty() && lyricPositionMs >= 0L) {
                lyricAnimText = lyricText
                lyricAnimWords = lyricWords
                lyricAnimPositionMs = lyricPositionMs
                lyricAnimSnapshotNanos = System.nanoTime()
                lyricAnimSpeed = lyricPlaybackSpeed.coerceIn(0.25f, 4f)
                lyricAnimPlaying = isPlaying
                renderPillLyricFrame(force = lyricText != lyricEntryText)
                syncLyricFrameAnimator()
            } else {
                stopLyricFrameAnimator()
                clearLyricLineEntry()
                lyricAnimText = null
                lyricAnimWords = emptyList()
                lastPillLyricHash = 0
                val subtitleKey = if (lyricText != null) "L|" + lyricText else "A|" + artistText
                if (subtitleKey != lastPillLyricKey) {
                    lastPillLyricKey = subtitleKey
                    pillArtist.text =
                        if (lyricText != null) spannedPillLyric(lyricText, lyricWords) else artistText
                }
            }
            val artwork = artworkUri
            if (artwork != loadedArtwork) {
                loadedArtwork = artwork
                coverSpinAnimator?.cancel()
                coverSpinAnimator = null
                pillCover.rotation = 0f
                if (artwork != null) {
                    runCatching {
                        pillCover.load(artwork) {
                            // Software bitmap sized to the cover: the overlay window renders
                            // in software during the dismiss fade, and drawing a hardware
                            // bitmap there throws IllegalArgumentException.
                            allowHardware(false)
                            size(coverSize, coverSize)
                        }
                    }
                }
            }
            if (isPlaying != lastIsPlaying) {
                lastIsPlaying = isPlaying
                pillEqualizer.setPlaying(isPlaying)
            }
            updateCoverSpin(isPlaying)
            effectView.setPlayingNow(isPlaying)
        }

        /** Pushes effect settings into [effectView] whenever they (or the margin) changed. */
        private fun syncEffectSettings() {
            val settings = Settings.shared
            val style = settings.dynamicIslandEffectStyle.coerceIn(0, 3)
            val colorMode = settings.dynamicIslandEffectColor.coerceIn(0, 6)
            val intensity = settings.dynamicIslandEffectIntensity.coerceIn(0, 100)
            val reach = settings.dynamicIslandEffectReachDp.coerceIn(4, 32)
            val pulse = settings.dynamicIslandEffectPulse
            val enabled = settings.dynamicIslandEffectEnabled
            val marginPx = effectMarginPx(context)
            val cornerPx =
                if (settings.dynamicIslandStyle == 0) {
                    nominalPillHeightPx() / 2f
                } else {
                    settings.dynamicIslandCornerDp.coerceIn(12, 36) * density
                }
            if (enabled && colorMode == 0) {
                loadEffectColorIfNeeded(currentArtworkUri)
            }
            val changed =
                style != lastEffectStyle ||
                    colorMode != lastEffectColorMode ||
                    intensity != lastEffectIntensity ||
                    reach != lastEffectReach ||
                    pulse != lastEffectPulse ||
                    enabled != lastEffectEnabled ||
                    marginPx != lastEffectMarginPx ||
                    cornerPx != lastEffectCornerPx
            if (!changed) return
            lastEffectStyle = style
            lastEffectColorMode = colorMode
            lastEffectIntensity = intensity
            lastEffectReach = reach
            lastEffectPulse = pulse
            lastEffectEnabled = enabled
            lastEffectMarginPx = marginPx
            lastEffectCornerPx = cornerPx
            effectView.configure(
                effectStyle = style,
                colorMode = colorMode,
                artworkColor = effectArtworkColor,
                intensity = intensity / 100f,
                reachDp = reach.toFloat(),
                pulse = pulse,
                enabled = enabled,
                marginPx = marginPx.toFloat(),
                cornerPx = cornerPx,
            )
            (pillContainer.layoutParams as? FrameLayout.LayoutParams)?.let { params ->
                params.setMargins(marginPx, marginPx, marginPx, marginPx)
                pillContainer.requestLayout()
            }
        }

        /** Samples the cover's dominant saturated color for effect color mode "artwork". */
        private fun loadEffectColorIfNeeded(uri: Uri?) {
            if (uri == null) return
            val key = uri.toString()
            if (key == effectColorKey) return
            effectColorKey = key
            val appContext = context.applicationContext
            artworkScope.launch {
                val bmp =
                    withContext(Dispatchers.IO) {
                        runCatching {
                            val result =
                                appContext.imageLoader.execute(
                                    ImageRequest.Builder(appContext)
                                        .data(uri)
                                        .size(48, 48)
                                        .allowHardware(false)
                                        .build(),
                                )
                            (result as? SuccessResult)?.image?.toBitmap()
                        }.getOrNull()
                    }
                val sampled = bmp?.let { sampleDominantColor(it) } ?: return@launch
                if (effectColorKey == key) {
                    effectArtworkColor = sampled
                    effectView.setArtworkColor(sampled)
                }
            }
        }

        private fun sampleDominantColor(bmp: Bitmap): Int? {
            val w = bmp.width
            val h = bmp.height
            if (w <= 0 || h <= 0) return null
            val step = maxOf(1, minOf(w, h) / 24)
            var satR = 0L
            var satG = 0L
            var satB = 0L
            var satCount = 0L
            var allR = 0L
            var allG = 0L
            var allB = 0L
            var allCount = 0L
            var y = 0
            while (y < h) {
                var x = 0
                while (x < w) {
                    val px = bmp.getPixel(x, y)
                    if (Color.alpha(px) >= 128) {
                        val r = Color.red(px)
                        val g = Color.green(px)
                        val b = Color.blue(px)
                        allR += r
                        allG += g
                        allB += b
                        allCount++
                        val mx = maxOf(r, g, b)
                        val mn = minOf(r, g, b)
                        if (mx - mn >= 40 && mx >= 50) {
                            satR += r
                            satG += g
                            satB += b
                            satCount++
                        }
                    }
                    x += step
                }
                y += step
            }
            return when {
                satCount > 0 ->
                    Color.rgb(
                        (satR / satCount).toInt(),
                        (satG / satCount).toInt(),
                        (satB / satCount).toInt(),
                    )

                allCount > 0 ->
                    Color.rgb(
                        (allR / allCount).toInt(),
                        (allG / allCount).toInt(),
                        (allB / allCount).toInt(),
                    )

                else -> null
            }
        }

        /** Applies the chosen pill style (iOS black, liquid glass, song artwork, sunset, matte). */
        private fun applyAppearance() {
            syncEffectSettings()
            val settings = Settings.shared
            val style = settings.dynamicIslandStyle.coerceIn(0, 4)
            val opacity = settings.dynamicIslandOpacity.coerceIn(40, 100)
            val corner = settings.dynamicIslandCornerDp.coerceIn(12, 36)
            if (style == lastStyle && opacity == lastOpacity && corner == lastCornerDp) return
            lastStyle = style
            lastOpacity = opacity
            lastCornerDp = corner
            currentCornerPx = corner * density
            pillContainer.background =
                when (style) {
                    1 -> liquidGlassBackground(corner.toFloat())
                    2 ->
                        artworkBitmap?.let { artworkBackground(it, currentCornerPx) }
                            ?: GradientDrawable().apply {
                                shape = GradientDrawable.RECTANGLE
                                cornerRadius = currentCornerPx
                                setColor(Color.argb(210, 10, 10, 14))
                            }
                    3 ->
                        GradientDrawable(
                            GradientDrawable.Orientation.TL_BR,
                            intArrayOf(Color.rgb(142, 92, 246), Color.rgb(255, 94, 138), Color.rgb(255, 158, 100)),
                        ).apply {
                            shape = GradientDrawable.RECTANGLE
                            cornerRadius = currentCornerPx
                        }
                    4 ->
                        GradientDrawable().apply {
                            shape = GradientDrawable.RECTANGLE
                            cornerRadius = currentCornerPx
                            setColor(Color.argb(238, 15, 15, 21))
                        }
                    else -> iosPillBackground()
                }
            pillContainer.background?.alpha = opacity * 255 / 100
            glossViews.forEach { it.visibility = if (style == 1) View.VISIBLE else View.GONE }
            pillEqualizer.setBarColor(if (style == 1) Color.rgb(245, 168, 130) else Color.WHITE)
            if (style == 2) loadArtworkBackgroundIfNeeded()
        }

        /** The iOS Dynamic Island surface: true black with fully rounded capsule ends. */
        private fun iosPillBackground(): GradientDrawable =
            GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                // A radius far beyond half the pill height clamps to perfect capsule ends.
                cornerRadius = 200f * density
                setColor(Color.BLACK)
            }

        /**
         * Clear liquid glass: an almost-transparent body so whatever is behind the pill
         * shows through, a bright rim, a top sheen and a diagonal reflection band —
         * like light bending through a droplet of glass.
         */
        private fun liquidGlassBackground(cornerDp: Float): LayerDrawable {
            val radius = cornerDp * density
            val rim =
                GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(
                        Color.argb(235, 255, 255, 255),
                        Color.argb(110, 255, 255, 255),
                        Color.argb(205, 255, 255, 255),
                    ),
                ).apply {
                    shape = GradientDrawable.RECTANGLE
                    this.cornerRadius = radius
                }
            val body =
                GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(
                        Color.argb(54, 255, 255, 255),
                        Color.argb(24, 205, 222, 245),
                        Color.argb(46, 150, 178, 218),
                    ),
                ).apply {
                    shape = GradientDrawable.RECTANGLE
                    this.cornerRadius = (radius - density).coerceAtLeast(0f)
                }
            // Top sheen: a soft light falloff across the upper glass, like a reflection source.
            val sheen =
                GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(
                        Color.argb(135, 255, 255, 255),
                        Color.argb(50, 255, 255, 255),
                        Color.argb(0, 255, 255, 255),
                    ),
                ).apply {
                    shape = GradientDrawable.RECTANGLE
                    this.cornerRadius = (radius - density).coerceAtLeast(0f)
                }
            // Diagonal reflection band sweeping through the glass.
            val band =
                GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(
                        Color.argb(0, 255, 255, 255),
                        Color.argb(66, 255, 255, 255),
                        Color.argb(0, 255, 255, 255),
                    ),
                ).apply {
                    shape = GradientDrawable.RECTANGLE
                    this.cornerRadius = (radius - density).coerceAtLeast(0f)
                }
            return LayerDrawable(arrayOf(rim, body, sheen, band)).apply {
                val inset = density.toInt().coerceAtLeast(1)
                setLayerInset(1, inset, inset, inset, inset)
                setLayerInset(2, inset, inset, inset, inset)
                setLayerInset(3, inset, inset, inset, inset)
            }
        }

        /** The song cover stretched across the pill under a dark scrim (Artwork style). */
        private fun artworkBackground(bitmap: Bitmap, cornerPx: Float): LayerDrawable {
            val art =
                android.graphics.drawable.BitmapDrawable(resources, bitmap).apply {
                    gravity = Gravity.FILL
                }
            val scrim =
                GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.argb(110, 0, 0, 0), Color.argb(165, 0, 0, 0)),
                ).apply {
                    shape = GradientDrawable.RECTANGLE
                    this.cornerRadius = cornerPx
                }
            return LayerDrawable(arrayOf(art, scrim))
        }

        /** Loads (once per song) the cover used as the Artwork-style pill background. */
        private fun loadArtworkBackgroundIfNeeded() {
            val uri = currentArtworkUri ?: return
            val key = uri.toString()
            if (key == artworkBackgroundKey && artworkBitmap != null) return
            artworkBackgroundKey = key
            val appContext = context.applicationContext
            artworkScope.launch {
                val bmp =
                    withContext(Dispatchers.IO) {
                        runCatching {
                            val result =
                                appContext.imageLoader.execute(
                                    ImageRequest.Builder(appContext)
                                        .data(uri)
                                        .size(640, 160)
                                        .allowHardware(false)
                                        .build(),
                                )
                            (result as? SuccessResult)?.image?.toBitmap()?.let { cropArtworkToStrip(it) }
                        }.getOrNull()
                    }
                if (bmp != null) {
                    artworkBitmap = bmp
                    if (Settings.shared.dynamicIslandStyle == 2 && artworkBackgroundKey == key) {
                        pillContainer.background =
                            artworkBackground(bmp, currentCornerPx).apply {
                                alpha = Settings.shared.dynamicIslandOpacity.coerceIn(40, 100) * 255 / 100
                            }
                    }
                }
            }
        }

        /** Center-crops the cover to the pill's wide strip aspect and caps its width. */
        private fun cropArtworkToStrip(source: Bitmap): Bitmap {
            // The strip becomes a BitmapDrawable fill; guarantee a software-backed
            // bitmap so it can be drawn into any canvas (see the dismiss-fade crash).
            val softwareSource =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    source.config == Bitmap.Config.HARDWARE
                ) {
                    source.copy(Bitmap.Config.ARGB_8888, false) ?: source
                } else {
                    source
                }
            val targetAspect = 4.6f
            val srcW = softwareSource.width.coerceAtLeast(1)
            val srcH = softwareSource.height.coerceAtLeast(1)
            val targetH = (srcW / targetAspect).toInt().coerceIn(1, srcH)
            val top = ((srcH - targetH) / 2).coerceAtLeast(0)
            val cropped = Bitmap.createBitmap(softwareSource, 0, top, srcW, targetH)
            return if (cropped.width > 640) {
                Bitmap.createScaledBitmap(cropped, 640, (640 / targetAspect).toInt().coerceAtLeast(1), true)
            } else {
                cropped
            }
        }

        /** A purely decorative gradient layer (top glow, bottom shade) for the glass style. */
        private fun glossLayer(colors: IntArray, orientation: GradientDrawable.Orientation): View =
            View(context).apply {
                background = GradientDrawable(orientation, colors)
                visibility = View.GONE
                isClickable = false
                isFocusable = false
            }

        fun release() {
            pillSpringAnimator?.cancel()
            pillSpringAnimator = null
            layoutAnimator?.cancel()
            layoutAnimator = null
            stopLyricFrameAnimator()
            lyricEntryAnimator?.cancel()
            lyricEntryAnimator = null
            coverSpinAnimator?.cancel()
            coverSpinAnimator = null
            artworkScope.cancel()
            pillEqualizer.setPlaying(false)
        }

        override fun onDetachedFromWindow() {
            super.onDetachedFromWindow()
            release()
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            // The island stays anchored where Settings puts it; touches only tap / flick.
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    velocityTracker?.recycle()
                    velocityTracker = android.view.VelocityTracker.obtain().apply { addMovement(event) }
                    dismissing = false
                    movedBeyondSlop = false
                    // Catch the pill wherever it currently is (e.g. mid spring-back
                    // or mid-dismiss flight): cancel the spring and continue the
                    // drag from there instead of snapping back to rest.
                    pillSpringAnimator?.cancel()
                    pillSpringAnimator = null
                    grabTranslationY = translationY
                    pivotX = width / 2f
                    pivotY = height / 2f
                    longPressed = false
                    removeCallbacks(longPressRunnable)
                    postDelayed(longPressRunnable, 450)
                    animate().scaleX(1.03f).scaleY(1.03f).setDuration(130)
                        .setInterpolator(DecelerateInterpolator(1.6f)).start()
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (dismissing) return true
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    velocityTracker?.addMovement(event)
                    if (!movedBeyondSlop && (kotlin.math.abs(dx) > touchSlop || kotlin.math.abs(dy) > touchSlop)) {
                        movedBeyondSlop = true
                        removeCallbacks(longPressRunnable)
                        if (kotlin.math.abs(dx) > kotlin.math.abs(dy)) {
                            scaleX = 1f
                            scaleY = 1f
                        }
                    }
                    if (dy < 0f) {
                        // The pill follows the finger up; the further it travels the
                        // more it squashes (iOS island feedback), ghosting slightly
                        // so the coming dismissal reads before release.
                        translationY = grabTranslationY + dy
                        alpha = (1f + translationY / (320f * density)).coerceIn(0.25f, 1f)
                        val squash =
                            1.03f - 0.13f * (kotlin.math.abs(dy) / (110f * density)).coerceIn(0f, 1f)
                        scaleX = squash
                        scaleY = squash
                    } else if (dy > 0f) {
                        // Downward drag meets resistance: the island is anchored to
                        // the top edge, so it only leans a little way with the finger.
                        translationY = grabTranslationY + dy * 0.3f
                        alpha = 1f
                        val relax = scaleX + (1.03f - scaleX) * 0.5f
                        scaleX = relax
                        scaleY = relax
                    }
                    if (dy < -170f * density) {
                        // Safety valve only, far beyond any release threshold (the
                        // finger is leaving the top edge): dismiss with the current
                        // velocity instead of waiting for a release that may not land.
                        dismissing = true
                        val velY =
                            velocityTracker?.let {
                                it.computeCurrentVelocity(1000)
                                it.yVelocity
                            } ?: 0f
                        dismissPillUp(velY)
                    }
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val up = event.actionMasked == MotionEvent.ACTION_UP
                    val dyUp = event.rawY - downRawY
                    val wasMoved = movedBeyondSlop
                    val wasLongPressed = longPressed
                    movedBeyondSlop = false
                    removeCallbacks(longPressRunnable)
                    val velY =
                        velocityTracker?.let {
                            it.computeCurrentVelocity(1000)
                            it.yVelocity
                        } ?: 0f
                    velocityTracker?.recycle()
                    velocityTracker = null
                    // Release decision like iOS: project where the drag would rest
                    // given the release velocity (the pill sits at the top edge, so
                    // a short drag or a fast upward flick both dismiss). Anything
                    // else springs back from exactly where the finger left it, with
                    // the release velocity carried into the spring — no jump.
                    val projectedDy = dyUp + velY * 0.12f
                    if (!dismissing && projectedDy < -40f * density) {
                        dismissing = true
                        dismissPillUp(velY)
                    } else if (!dismissing) {
                        springPillToRest(velY)
                        if (up && wasMoved) {
                            handleSwipe(event.rawX - downRawX, dyUp)
                        } else if (up && !wasLongPressed) {
                            handleTap(event.rawX, event.rawY)
                        }
                    }
                    return true
                }
            }
            return super.onTouchEvent(event)
        }

        private fun handleTap(rawX: Float, rawY: Float) {
            // Pill-only island (no expanded card): a tap simply opens the app.
            openApp(context)
        }

        /**
         * Analytic spring driving translationY (plus derived alpha/scale in the same
         * pass) with the release velocity carried over — the same critically /
         * under-damped motion the in-app Compose springs use (return: damping 0.88,
         * omega 22 ≈ stiffness 480; dismiss: critically damped, no overshoot).
         * One animator moves every property together, so nothing separates into
         * mismatched per-property curves, and a slow release and a hard flick each
         * keep their own speed profile.
         */
        private fun springPill(
            targetY: Float,
            initialVelocityY: Float,
            dampingRatio: Float,
            omega: Float,
            endScale: Float,
            fadeNearTargetPx: Float = 0f,
            onFinished: () -> Unit,
        ) {
            pillSpringAnimator?.cancel()
            val startY = translationY
            val startScale = scaleX
            val x0 = startY - targetY
            val v0 = initialVelocityY
            val zeta = dampingRatio
            val wd = omega * sqrt(maxOf(0f, 1f - zeta * zeta))
            val settleXPx = 0.75f * density
            val settleVelPx = 24f * density
            var finished = false
            val animator =
                ValueAnimator.ofFloat(0f, 1f).setDuration(700).apply {
                    interpolator = LinearInterpolator()
                    addUpdateListener { anim ->
                        if (finished) return@addUpdateListener
                        val t = anim.currentPlayTime / 1000f
                        val (x, v) =
                            if (zeta >= 1f) {
                                val c = v0 + omega * x0
                                val e = exp(-omega * t)
                                (targetY + (x0 + c * t) * e) to (v0 - omega * c * t) * e
                            } else {
                                val decay = exp(-zeta * omega * t)
                                val cosT = cos(wd * t)
                                val sinT = sin(wd * t)
                                val b = (v0 + zeta * omega * x0) / wd
                                val pos = targetY + decay * (x0 * cosT + b * sinT)
                                val vel =
                                    decay * (v0 * cosT - ((x0 * omega * omega + zeta * omega * v0) / wd) * sinT)
                                pos to vel
                            }
                        val denom = startY - targetY
                        val progress =
                            if (kotlin.math.abs(denom) > 1f) {
                                ((startY - x) / denom).coerceIn(0f, 1f)
                            } else {
                                (1f - exp(-10f * t)).coerceIn(0f, 1f)
                            }
                        translationY = x
                        val newScale = startScale + (endScale - startScale) * progress
                        scaleX = newScale
                        scaleY = newScale
                        alpha =
                            if (fadeNearTargetPx > 0f) {
                                ((x - targetY) / fadeNearTargetPx).coerceIn(0f, 1f)
                            } else {
                                (1f + x / (320f * density)).coerceIn(0.25f, 1f)
                            }
                        if ((kotlin.math.abs(x - targetY) < settleXPx && kotlin.math.abs(v) < settleVelPx) || t >= 0.7f) {
                            finished = true
                            cancel()
                            onFinished()
                        }
                    }
                }
            pillSpringAnimator = animator
            animator.start()
        }

        /** Spring back to rest from the release point and velocity. */
        private fun springPillToRest(initialVelocityY: Float) {
            springPill(
                targetY = 0f,
                initialVelocityY = initialVelocityY,
                dampingRatio = 0.88f,
                omega = 22f,
                endScale = 1f,
            ) {
                pillSpringAnimator = null
                translationY = 0f
                alpha = 1f
                scaleX = 1f
                scaleY = 1f
            }
        }

        private fun dismissPillUp(initialVelocityY: Float = 0f) {
            // Shrink toward the top edge (the camera area) as it flies off, iOS
            // island style, instead of fading in place; opacity only goes in the
            // last stretch of the flight.
            pivotX = width / 2f
            pivotY = 0f
            val exitY = -(top + height).toFloat() - 56f * density
            springPill(
                targetY = exitY,
                initialVelocityY = initialVelocityY.coerceIn(-6000f, 6000f),
                dampingRatio = 1f,
                omega = 18f,
                endScale = 0.78f,
                fadeNearTargetPx = 56f * density,
            ) {
                pillSpringAnimator = null
                pivotX = width / 2f
                pivotY = height / 2f
                scaleX = 1f
                scaleY = 1f
                translationY = 0f
                alpha = 1f
                // Latch only once the pill is actually gone (catching it mid-flight
                // revives it); sync() keeps it hidden for the rest of this song.
                DynamicIsland.markDismissed(currentSongKey)
                DynamicIsland.dismiss()
            }
        }

        private fun handleSwipe(dx: Float, dy: Float) {
            val player = runCatching { MusicService.instance?.player }.getOrNull() ?: return
            if (kotlin.math.abs(dx) > 56 * density) {
                if (dx < 0) player.skipToNext() else player.skipToPrevious()
            }
        }

    }

    /**
     * Four little bars that dance while music plays and ease smoothly to rest when paused.
     * Exactly one animation loop, driven by real elapsed time (not per-frame increments),
     * so the dance speed is the same at 60Hz and 120Hz. Bar levels are smoothed toward
     * their targets every frame, so play/pause transitions glide instead of jumping, and
     * repeated setPlaying() calls can never stack up duplicate frame callbacks (the old
     * double-chain made the bars stutter and drift out of sync with each other).
     */
    /**
     * Decorative side effects drawn in the margin around the pill: ambient glow,
     * neon rim, drifting sparkles, or expanding pulse rings. The pill itself sits in
     * the margin-inset rect, so effects bleed outside the pill bounds.
     */
    private class PillEffectView(context: Context) : View(context) {
        private val density = context.resources.displayMetrics.density
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val strokePaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val hsvBuffer = FloatArray(3)
        private var effectStyle = 0
        private var colorMode = 0
        private var artworkColor: Int = Color.rgb(245, 168, 130)
        private var intensity = 0.7f
        private var reachDp = 16f
        private var pulseEnabled = true
        private var effectEnabled = true
        private var marginPx = 0f
        private var cornerPx = 21f
        private var playing = false
        private var animating = false
        private var phaseSeconds = 0.0
        private var lastFrameNanos = 0L
        private var lastDrawNanos = 0L

        fun configure(
            effectStyle: Int,
            colorMode: Int,
            artworkColor: Int,
            intensity: Float,
            reachDp: Float,
            pulse: Boolean,
            enabled: Boolean,
            marginPx: Float,
            cornerPx: Float,
        ) {
            this.effectStyle = effectStyle
            this.colorMode = colorMode
            this.artworkColor = artworkColor
            this.intensity = intensity.coerceIn(0f, 1f)
            this.reachDp = reachDp
            this.pulseEnabled = pulse
            this.effectEnabled = enabled
            this.marginPx = marginPx
            this.cornerPx = cornerPx
            refreshLoop()
            invalidate()
        }

        fun setArtworkColor(color: Int) {
            if (color != artworkColor) {
                artworkColor = color
                invalidate()
            }
        }

        fun setPlayingNow(value: Boolean) {
            if (playing != value) {
                playing = value
                refreshLoop()
                invalidate()
            }
        }

        private fun wantsLoop(): Boolean {
            if (!effectEnabled) return false
            if (effectStyle == 2 || effectStyle == 3 || colorMode == 6) return true
            return pulseEnabled && playing
        }

        private fun refreshLoop() {
            if (wantsLoop()) {
                startLoop()
            } else if (animating) {
                removeCallbacks(frame)
                animating = false
            }
        }

        private fun startLoop() {
            if (animating) return
            animating = true
            lastFrameNanos = 0L
            postOnAnimation(frame)
        }

        private val frame =
            object : Runnable {
                override fun run() {
                    val nowNanos = System.nanoTime()
                    val dtSeconds =
                        if (lastFrameNanos == 0L) {
                            0.016f
                        } else {
                            ((nowNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                        }
                    lastFrameNanos = nowNanos
                    phaseSeconds += dtSeconds * if (playing) 1.3 else 1.0
                    // ~30fps is plenty for halos/rings/sparkles and spares the battery.
                    if (lastDrawNanos == 0L || nowNanos - lastDrawNanos >= 33_000_000L) {
                        lastDrawNanos = nowNanos
                        invalidate()
                    }
                    if (animating) {
                        postOnAnimation(this)
                    }
                }
            }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            refreshLoop()
        }

        override fun onDetachedFromWindow() {
            removeCallbacks(frame)
            animating = false
            super.onDetachedFromWindow()
        }

        private fun resolvedColor(): Int =
            when (colorMode) {
                0 -> artworkColor
                1 -> Color.rgb(245, 168, 130)
                2 -> Color.rgb(111, 227, 255)
                3 -> Color.rgb(142, 92, 246)
                4 -> Color.rgb(255, 94, 138)
                5 -> Color.rgb(255, 196, 86)
                else -> {
                    hsvBuffer[0] = ((phaseSeconds * 36.0) % 360.0).toFloat()
                    hsvBuffer[1] = 0.75f
                    hsvBuffer[2] = 1f
                    Color.HSVToColor(hsvBuffer)
                }
            }

        private fun withAlpha(color: Int, alpha01: Float): Int {
            val a = (alpha01.coerceIn(0f, 1f) * 255f).roundToInt()
            return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
        }

        private fun pulseFactor(): Float {
            if (!pulseEnabled) return 1f
            if (!playing) return 0.92f
            val wave =
                0.5f + 0.5f * kotlin.math.sin((phaseSeconds * (2.0 * Math.PI / 1.15)).toFloat())
            return 0.8f + 0.2f * wave
        }

        private fun frac(seed: Int): Float {
            val v = kotlin.math.sin(seed * 127.1f) * 43758.5453f
            val a = if (v < 0f) -v else v
            return a - a.toInt().toFloat()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (!effectEnabled || width <= 0 || height <= 0) return
            val pillLeft = marginPx
            val pillTop = marginPx
            val pillRight = width - marginPx
            val pillBottom = height - marginPx
            if (pillRight <= pillLeft || pillBottom <= pillTop) return
            val baseColor = resolvedColor()
            val pulse = pulseFactor()
            val reachPx = reachDp * density
            when (effectStyle) {
                0 -> drawGlow(canvas, pillLeft, pillTop, pillRight, pillBottom, baseColor, pulse, reachPx)
                1 -> drawRim(canvas, pillLeft, pillTop, pillRight, pillBottom, baseColor, pulse, reachPx)
                2 -> drawSparkles(canvas, pillLeft, pillTop, pillRight, pillBottom, baseColor, pulse, reachPx)
                else -> drawRings(canvas, pillLeft, pillTop, pillRight, pillBottom, baseColor, pulse, reachPx)
            }
        }

        private fun drawGlow(
            canvas: Canvas,
            left: Float,
            top: Float,
            right: Float,
            bottom: Float,
            color: Int,
            pulse: Float,
            reachPx: Float,
        ) {
            fillPaint.reset()
            fillPaint.isAntiAlias = true
            fillPaint.style = Paint.Style.FILL
            // Layered translucent halos instead of a BlurMaskFilter (precomputed arrays, zero alloc).
            for (i in GLOW_SCALES.indices) {
                val inflate = reachPx * GLOW_SCALES[i]
                fillPaint.color = withAlpha(color, intensity * GLOW_ALPHAS[i] * pulse)
                canvas.drawRoundRect(
                    left - inflate,
                    top - inflate,
                    right + inflate,
                    bottom + inflate,
                    cornerPx + inflate,
                    cornerPx + inflate,
                    fillPaint,
                )
            }
        }

        private fun drawRim(
            canvas: Canvas,
            left: Float,
            top: Float,
            right: Float,
            bottom: Float,
            color: Int,
            pulse: Float,
            reachPx: Float,
        ) {
            strokePaint.reset()
            strokePaint.isAntiAlias = true
            strokePaint.style = Paint.Style.STROKE
            val thickness = (1.6f + (reachDp / 32f) * 2.6f) * density
            for (i in RIM_WIDTH_FACTORS.indices) {
                strokePaint.strokeWidth = thickness * RIM_WIDTH_FACTORS[i]
                strokePaint.color = withAlpha(color, intensity * RIM_ALPHAS[i] * pulse)
                canvas.drawRoundRect(left, top, right, bottom, cornerPx, cornerPx, strokePaint)
            }
            // Solid neon line on the pill edge.
            val inset = thickness / 2f
            strokePaint.strokeWidth = thickness
            strokePaint.color = withAlpha(color, intensity * pulse)
            canvas.drawRoundRect(
                left + inset,
                top + inset,
                right - inset,
                bottom - inset,
                maxOf(0f, cornerPx - inset),
                maxOf(0f, cornerPx - inset),
                strokePaint,
            )
        }

        private fun drawSparkles(
            canvas: Canvas,
            left: Float,
            top: Float,
            right: Float,
            bottom: Float,
            color: Int,
            pulse: Float,
            reachPx: Float,
        ) {
            fillPaint.reset()
            fillPaint.isAntiAlias = true
            fillPaint.style = Paint.Style.FILL
            fillPaint.maskFilter = null
            val pillW = right - left
            val pillH = bottom - top
            val travel = pillH * 0.9f + reachPx
            for (i in 0 until 14) {
                val fx = frac(i * 3 + 1)
                val fy = frac(i * 7 + 2)
                val fs = frac(i * 13 + 3)
                val cycle = travel * (0.6f + 0.4f * fs)
                val rise =
                    ((phaseSeconds * (0.22f + 0.28f * fs) + fy * cycle) % cycle).toFloat()
                val x = left - 8f * density + fx * (pillW + 16f * density) + (fs - 0.5f) * 6f * density
                val y = bottom + 4f * density - rise
                val twinkle =
                    0.3f + 0.7f * kotlin.math.abs(kotlin.math.sin((phaseSeconds * (1.2f + fs) + i * 1.7f).toFloat()))
                fillPaint.color = withAlpha(color, intensity * twinkle * pulse)
                val radius = (1f + 1.8f * fs) * density
                canvas.drawCircle(x, y, radius, fillPaint)
                if (fs > 0.55f) {
                    fillPaint.color = withAlpha(Color.WHITE, intensity * twinkle * 0.8f * pulse)
                    canvas.drawCircle(x, y, radius * 0.45f, fillPaint)
                }
            }
        }

        private fun drawRings(
            canvas: Canvas,
            left: Float,
            top: Float,
            right: Float,
            bottom: Float,
            color: Int,
            pulse: Float,
            reachPx: Float,
        ) {
            strokePaint.reset()
            strokePaint.isAntiAlias = true
            strokePaint.style = Paint.Style.STROKE
            val maxInflate = (10f + reachDp) * density
            val period = 2.6
            for (k in 0..1) {
                val t = (((phaseSeconds / period) + k * 0.5) % 1.0).toFloat()
                val inflate = t * maxInflate
                strokePaint.strokeWidth = maxOf(0.8f * density, (2.4f - 1.5f * t) * density)
                strokePaint.color = withAlpha(color, (1f - t) * intensity * 0.75f * pulse)
                canvas.drawRoundRect(
                    left - inflate,
                    top - inflate,
                    right + inflate,
                    bottom + inflate,
                    cornerPx + inflate,
                    cornerPx + inflate,
                    strokePaint,
                )
            }
        }

        companion object {
            private val GLOW_SCALES = floatArrayOf(1.0f, 0.8f, 0.6f, 0.4f, 0.2f)
            private val GLOW_ALPHAS = floatArrayOf(0.08f, 0.13f, 0.20f, 0.28f, 0.38f)
            private val RIM_WIDTH_FACTORS = floatArrayOf(3.2f, 2.2f, 1.5f)
            private val RIM_ALPHAS = floatArrayOf(0.10f, 0.16f, 0.24f)
        }
    }

    private class EqualizerView(context: Context) : View(context) {
        private val paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                strokeCap = Paint.Cap.ROUND
            }
        private val densities = floatArrayOf(0.55f, 1f, 0.75f, 0.9f)
        private val levels = FloatArray(densities.size) { 0.25f }
        private var playing = false
        private var animating = false
        private var phaseSeconds = 0.0
        private var lastFrameNanos = 0L

        fun setPlaying(value: Boolean) {
            if (playing == value) return
            playing = value
            if (value) startLoop()
        }

        fun setBarColor(color: Int) {
            paint.color = color
            invalidate()
        }

        private val frame =
            object : Runnable {
                override fun run() {
                    val nowNanos = System.nanoTime()
                    val dtSeconds =
                        if (lastFrameNanos == 0L) {
                            0.016f
                        } else {
                            ((nowNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                        }
                    lastFrameNanos = nowNanos
                    if (playing) phaseSeconds += dtSeconds.toDouble()
                    val smoothing = 1f - kotlin.math.exp(-dtSeconds * 14f)
                    var settled = true
                    for (i in levels.indices) {
                        val target = if (playing) targetLevel(i, phaseSeconds) else 0.25f
                        levels[i] += (target - levels[i]) * smoothing
                        if (kotlin.math.abs(target - levels[i]) > 0.002f) settled = false
                    }
                    invalidate()
                    if (playing || !settled) {
                        postOnAnimation(this)
                    } else {
                        animating = false
                        lastFrameNanos = 0L
                    }
                }
            }

        private fun startLoop() {
            if (animating) return
            animating = true
            lastFrameNanos = 0L
            postOnAnimation(frame)
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            if (playing) startLoop()
        }

        override fun onDetachedFromWindow() {
            removeCallbacks(frame)
            animating = false
            lastFrameNanos = 0L
            super.onDetachedFromWindow()
        }

        private fun targetLevel(i: Int, t: Double): Float {
            val a = 1.9 + i * 0.53
            val b = 0.9 + i * 0.31
            val wave = 0.5 + 0.5 * sin(t * a + i * 1.7) * sin(t * b + i * 0.9 + 1.3)
            return 0.28f + 0.72f * wave.toFloat()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            val bars = densities.size
            val gap = w / (bars * 2f - 1f)
            val barWidth = gap
            paint.strokeWidth = barWidth
            val alphaInt = if (playing) 255 else 165
            for (i in 0 until bars) {
                paint.alpha = alphaInt
                val barHeight = (h * levels[i] * densities[i]).coerceAtLeast(barWidth * 1.2f).coerceAtMost(h)
                val x = gap * 0.5f + i * gap * 2f
                val top = (h - barHeight) / 2f
                canvas.drawLine(x, top, x, top + barHeight, paint)
            }
        }
    }
}
