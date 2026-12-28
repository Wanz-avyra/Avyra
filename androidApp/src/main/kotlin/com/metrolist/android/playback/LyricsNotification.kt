package com.metrolist.android.playback

import android.Manifest
import android.app.KeyguardManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import coil3.ImageLoader
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.metrolist.android.MainActivity
import com.metrolist.android.R
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.model.WordTimestamp
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.settings.Settings
import kotlinx.coroutines.flow.first

/**
 * Scrolling lyrics on the lock screen. Android only lets apps publish to the lock screen through notifications,
 * so the current line is posted as a quiet ongoing notification that follows the song; the media notification
 * above it already shows the cover, title and artist. The line advances with playback, so the lyrics scroll by.
 */
/** One sung word of the active lyric line, with its character range and playback timing. */
data class LyricWordTiming(
    val startChar: Int,
    val endChar: Int,
    val startMs: Long,
    val endMs: Long,
)

/** The structured active lyric line for the island card and the lock-screen lyrics. */
data class ActiveLyricLine(
    val text: String,
    val words: List<LyricWordTiming>,
)

/** How far (0f..1f) a word has been sung at [nowMs]; 1f once fully sung. */
internal fun lyricWordProgress(nowMs: Long, word: LyricWordTiming): Float {
    if (nowMs <= word.startMs) return 0f
    if (nowMs >= word.endMs) return 1f
    val span = (word.endMs - word.startMs).toFloat()
    return if (span <= 0f) 1f else ((nowMs - word.startMs).toFloat() / span).coerceIn(0f, 1f)
}

/**
 * Maps provider word timestamps onto character ranges of [text]. Returns an empty list when the
 * timings are missing, line-timed only, or cannot be matched onto the text (plain fallback).
 */
internal fun buildLyricWordTimings(
    text: String,
    words: List<WordTimestamp>,
    offsetMs: Long,
    lineEndMs: Long?,
): List<LyricWordTiming> {
    val timed = words.filter { !it.isBackground }
    if (timed.size < 2 || timed.all { it.isLineTimed }) return emptyList()
    val result = mutableListOf<LyricWordTiming>()
    var cursor = 0
    for ((index, word) in timed.withIndex()) {
        val core = word.text.trim()
        if (core.isEmpty()) continue
        val at = text.indexOf(core, cursor)
        if (at < 0) continue
        val startMs = (word.startTime * 1000).toLong() - offsetMs
        var endMs = (word.endTime * 1000).toLong() - offsetMs
        if (endMs <= startMs) {
            val nextStart = timed.getOrNull(index + 1)?.startTime?.let { (it * 1000).toLong() - offsetMs }
            endMs = nextStart ?: lineEndMs ?: (startMs + 300L)
        }
        if (endMs <= startMs) endMs = startMs + 1
        result += LyricWordTiming(at, at + core.length, startMs, endMs)
        cursor = at + core.length
    }
    return if (result.size >= 2) result else emptyList()
}

object LyricsNotification {
    private const val CHANNEL_ID = "avyra_lock_screen_lyrics"
    private const val NOTIFICATION_ID = 4711
    private const val LINE_REGEX = """\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]"""

    private var shown = false
    private var artworkCacheUri: String? = null
    private var artworkCache: Bitmap? = null
    private var lastKey = ""
    private val parsed = HashMap<String, List<Pair<Long, String>>>()
    private val plainParsed = HashMap<String, List<String>>()

    private fun ensureChannel(context: Context) {
        NotificationManagerCompat.from(context).createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_LOW)
                .setName(context.getString(R.string.lock_screen_lyrics_channel))
                .setShowBadge(false)
                .build(),
        )
    }

    fun cancel(context: Context) {
        if (!shown) return
        shown = false
        lastKey = ""
        runCatching { NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID) }
    }

    /** Picks the line under the playhead and refreshes the notification when it changes. */
    suspend fun tick(
        context: Context,
        mediaId: String?,
        positionMs: Long,
        isPlaying: Boolean,
        isReady: Boolean,
        title: String,
        artist: String,
        artworkUri: Uri? = null,
        database: MusicDatabase,
    ) {
        if (!Settings.shared.lockScreenLyrics || !isPlaying || !isReady || mediaId == null) {
            cancel(context)
            return
        }
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        if (keyguard?.isKeyguardLocked == true) {
            // The full-screen lock-screen activity draws the running lyrics itself.
            cancel(context)
            return
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val lines = linesFor(database, mediaId)
        if (lines.isEmpty()) {
            cancel(context)
            return
        }
        val artwork = loadArtwork(context, artworkUri)
        val line = lines.lastOrNull { it.first <= positionMs }?.second ?: lines.first().second
        val key = "$mediaId|$line"
        if (shown && key == lastKey) return
        lastKey = key
        show(context, title, artist, line, artwork)
    }

    private fun show(
        context: Context,
        title: String,
        artist: String,
        line: String,
        artwork: Bitmap?,
    ) {
        ensureChannel(context)
        val openApp =
            PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        val style =
            NotificationCompat.BigTextStyle()
                .setBigContentTitle(title)
                .setSummaryText(artist)
                .bigText(line)
        val builder =
            NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(line)
                .setSubText(artist)
                .setStyle(style)
                .setContentIntent(openApp)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setShowWhen(false)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setPriority(NotificationCompat.PRIORITY_LOW)
        if (artwork != null) builder.setLargeIcon(artwork)
        val notification = builder.build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification) }.onSuccess { shown = true }
    }

    /** Cover for the notification large icon, cached per artwork Uri so the periodic tick never reloads it. */
    private suspend fun loadArtwork(context: Context, artworkUri: Uri?): Bitmap? {
        if (artworkUri == null) {
            artworkCacheUri = null
            artworkCache = null
            return null
        }
        val key = artworkUri.toString()
        if (key == artworkCacheUri) return artworkCache
        val bitmap =
            runCatching {
                val result: ImageLoader = context.imageLoader
                val response =
                    result.execute(
                        ImageRequest
                            .Builder(context)
                            .data(artworkUri)
                            .size(512)
                            .allowHardware(false)
                            .build(),
                    )
                (response as? SuccessResult)?.image?.toBitmap()
            }.getOrNull()
        artworkCacheUri = key
        artworkCache = bitmap
        return bitmap
    }

    /** Synced lyrics only: lines without timestamps cannot follow the playhead. */
    internal fun parseLrc(text: String, offsetMs: Long): List<Pair<Long, String>> {
        if (text.isBlank()) return emptyList()
        val regex = Regex(LINE_REGEX)
        val result = ArrayList<Pair<Long, String>>()
        text.lineSequence().forEach { raw ->
            val stamps = regex.findAll(raw).toList()
            if (stamps.isEmpty()) return@forEach
            val content = raw.substring(stamps.last().range.last + 1).trim()
            if (content.isEmpty()) return@forEach
            stamps.forEach { stamp ->
                val minutes = stamp.groupValues[1].toLong()
                val seconds = stamp.groupValues[2].toLong()
                val fractionRaw = stamp.groupValues[3]
                val fraction =
                    when (fractionRaw.length) {
                        0 -> 0L
                        1 -> fractionRaw.toLong() * 100L
                        2 -> fractionRaw.toLong() * 10L
                        else -> fractionRaw.take(3).toLong()
                    }
                result += ((minutes * 60L + seconds) * 1000L + fraction - offsetMs) to content
            }
        }
        return result.sortedBy { it.first }
    }

    private suspend fun linesFor(
        database: MusicDatabase,
        mediaId: String,
    ): List<Pair<Long, String>> =
        parsed.getOrPut(mediaId) {
            val entity = runCatching { database.dao().lyrics(mediaId).first() }.getOrNull()
            if (entity == null) {
                emptyList()
            } else {
                // Same parser as the in-app lyrics screen, so timing matches the player exactly.
                val entries =
                    LyricsUtils.parseLyrics(entity.lyrics)
                        .filter { it.text.isNotBlank() }
                        .map { (it.time - entity.offsetMs.toLong()) to it.text.trim() }
                        .sortedBy { it.first }
                // Unsynced plain text parses to entries sharing one timestamp; lineAt's
                // proportional plain-line path handles those better than a frozen last line.
                if (entries.size > 1 && entries.map { it.first }.distinct().size == 1) emptyList() else entries
            }
        }

    /** Structured active line (with word timings when the provider has them) for overlays. */
    suspend fun activeLine(
        database: MusicDatabase,
        mediaId: String?,
        positionMs: Long,
        durationMs: Long,
    ): ActiveLyricLine? {
        if (mediaId == null) return null
        val entity = runCatching { database.dao().lyrics(mediaId).first() }.getOrNull() ?: return null
        val offsetMs = entity.offsetMs.toLong()
        val entries =
            LyricsUtils
                .parseLyrics(entity.lyrics)
                .filter { it.text.isNotBlank() || !it.words.isNullOrEmpty() }
                .sortedBy { it.time }
        val synced = entries.isNotEmpty() && entries.map { it.time }.distinct().size > 1
        if (synced) {
            val adjusted = entries.map { (it.time - offsetMs) to it }
            val idx = adjusted.indexOfLast { it.first <= positionMs }.coerceAtLeast(0)
            val (_, entry) = adjusted[idx]
            val nextTime = adjusted.getOrNull(idx + 1)?.first
            val words =
                entry.words?.let { buildLyricWordTimings(entry.text, it, offsetMs, nextTime) }.orEmpty()
            val text = if (words.isNotEmpty()) entry.text else entry.text.trim()
            return ActiveLyricLine(text, words)
        }
        // Unsynced plain text: proportional line, no word timings.
        val plain =
            entity.lyrics.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (plain.isEmpty()) return null
        if (durationMs <= 0) return ActiveLyricLine(plain.first(), emptyList())
        val step = durationMs / plain.size.coerceAtLeast(1)
        if (step <= 0) return ActiveLyricLine(plain.first(), emptyList())
        val index = (positionMs / step).toInt().coerceIn(0, plain.lastIndex)
        return ActiveLyricLine(plain[index], emptyList())
    }

    /** Current line for the Dynamic Island card: synced when available, otherwise proportional plain lines. */
    suspend fun lineAt(
        database: MusicDatabase,
        mediaId: String?,
        positionMs: Long,
        durationMs: Long,
    ): String? {
        if (mediaId == null) return null
        val lines = linesFor(database, mediaId)
        if (lines.isNotEmpty()) {
            return lines.lastOrNull { it.first <= positionMs }?.second ?: lines.first().second
        }
        val plain =
            plainParsed.getOrPut(mediaId) {
                val entity = runCatching { database.dao().lyrics(mediaId).first() }.getOrNull()
                entity?.lyrics?.lineSequence()?.map { it.trim() }?.filter { it.isNotEmpty() }?.toList().orEmpty()
            }
        if (plain.isEmpty()) return null
        if (durationMs <= 0) return plain.firstOrNull()
        val step = durationMs / plain.size.coerceAtLeast(1)
        if (step <= 0) return plain.firstOrNull()
        return plain[(positionMs / step).toInt().coerceIn(0, plain.lastIndex)]
    }

}
