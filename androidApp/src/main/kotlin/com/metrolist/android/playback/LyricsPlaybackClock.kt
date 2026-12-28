package com.metrolist.android.playback

/**
 * The music player's ONE lyric clock.
 *
 * [MusicService] publishes the player's real playback anchor here (realtime position, tempo,
 * playing flag, current song) on every ticker beat — 60ms while playing, 250ms while paused —
 * straight from `getRealtimePositionMs()`. Every lyric surface (Dynamic Island pill, lock screen)
 * reads its animation time from this object instead of keeping a private clock, so the karaoke
 * fill and the line entry animation are driven by the music player itself: realtime, and exactly
 * the same motion the in-app lyrics show.
 *
 * Guarantees:
 *  - Position advances with the player's tempo (`speed`), so 0.8x/1.25x/1.5x never drift.
 *  - While playing the returned value never moves backwards (small poll jitter is ignored);
 *    a real seek, a song change or a pause re-anchors instantly.
 *  - Reads are cheap and lock-guarded; no allocation.
 */
object LyricsPlaybackClock {
    private val lock = Any()

    private var anchorPositionMs = 0L
    private var anchorNanos = 0L
    private var speed = 1f
    private var playing = false
    private var currentSongId: String? = null
    private var publishedNanos = 0L
    private var monotonicFloorMs = 0L
    private var anchored = false

    /** True once the player has published at least one anchor. */
    val hasAnchor: Boolean
        get() = synchronized(lock) { anchored }

    /**
     * Publishes the player's current playback anchor.
     *
     * Re-anchors only on the first publish, a song change, a pause/resume, or a real jump
     * (>[REANCHOR_JUMP_MS], i.e. a seek); otherwise the existing anchor is kept so that small
     * poll jitter can never make the fill step backwards.
     */
    fun publish(
        songId: String?,
        positionMs: Long,
        playbackSpeed: Float,
        isPlaying: Boolean,
    ) {
        val now = System.nanoTime()
        val position = positionMs.coerceAtLeast(0L)
        synchronized(lock) {
            val songChanged = currentSongId != null && songId != null && songId != currentSongId
            val predicted = if (anchored && playing) positionAtNow(now) else anchorPositionMs
            val jumped = anchored && kotlin.math.abs(position - predicted) > REANCHOR_JUMP_MS
            if (!anchored || songChanged || jumped || !isPlaying) {
                anchorPositionMs = position
                anchorNanos = now
                monotonicFloorMs = position
            }
            currentSongId = songId
            speed = playbackSpeed.coerceIn(0.25f, 4f)
            playing = isPlaying
            publishedNanos = now
            anchored = true
        }
    }

    /** Jumps the clock (seek / track change) and reports when it was last fed. */
    fun seekTo(positionMs: Long) {
        val now = System.nanoTime()
        val position = positionMs.coerceAtLeast(0L)
        synchronized(lock) {
            anchorPositionMs = position
            anchorNanos = now
            monotonicFloorMs = position
            publishedNanos = now
            anchored = true
        }
    }

    /** Player-owned animation time for lyrics, in playback milliseconds. */
    fun positionMs(): Long {
        val now = System.nanoTime()
        synchronized(lock) {
            if (!anchored) return 0L
            val value = positionAtNow(now)
            if (playing) {
                if (value > monotonicFloorMs) monotonicFloorMs = value
                return monotonicFloorMs
            }
            monotonicFloorMs = value
            return value
        }
    }

    /** False when the player has not fed the clock recently (service not running yet). */
    fun isFresh(maxAgeMs: Long = FRESH_MS): Boolean {
        val now = System.nanoTime()
        synchronized(lock) {
            return anchored && (now - publishedNanos) / 1_000_000L <= maxAgeMs
        }
    }

    fun playbackSpeed(): Float = synchronized(lock) { speed }

    fun isPlaying(): Boolean = synchronized(lock) { playing }

    fun songId(): String? = synchronized(lock) { currentSongId }

    fun reset() {
        synchronized(lock) {
            anchorPositionMs = 0L
            anchorNanos = 0L
            monotonicFloorMs = 0L
            publishedNanos = 0L
            speed = 1f
            playing = false
            currentSongId = null
            anchored = false
        }
    }

    private fun positionAtNow(nowNanos: Long): Long {
        val elapsedMs = (nowNanos - anchorNanos) / 1_000_000.0
        return (anchorPositionMs + (elapsedMs * speed).toLong()).coerceAtLeast(0L)
    }

    /**
     * A poll that lands further than this from the prediction is treated as a seek rather
     * than jitter. Matches the tolerance used by the in-app lyric clock.
     */
    private const val REANCHOR_JUMP_MS = 250L

    /** The service feeds the clock every 60ms while playing; anything older means it stopped. */
    private const val FRESH_MS = 750L
}
