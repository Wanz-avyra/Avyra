/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components.lyrics

import androidx.compose.ui.graphics.ImageBitmap
import com.metrolist.shared.model.LyricsEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Global controller so Studio Video Lirik can be opened cleanly from the Player,
 * the Lyrics menu, the Lyrics Share dialog, or Settings — always loading the
 * full currently playing song & its complete lyrics.
 */
object LyricVideoStudioController {
    private val _isOpen = MutableStateFlow(false)
    val isOpen: StateFlow<Boolean> = _isOpen.asStateFlow()

    fun open() {
        _isOpen.value = true
    }

    fun close() {
        _isOpen.value = false
    }
}

/**
 * Output aspect ratio supported by both the live Studio preview and MP4 exporter.
 */
enum class LyricVideoAspect(
    val id: String,
    val label: String,
    val width: Int,
    val height: Int,
) {
    PORTRAIT_9_16("9:16", "9:16 Story", 720, 1280),
    LANDSCAPE_16_9("16:9", "16:9 HD", 1280, 720),
}

/**
 * Visual template styles available inside Studio Video Lirik.
 * Every style drives both the live interactive preview and the exported MP4 renderer.
 */
enum class LyricVideoStyle(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String?,
) {
    CASSETTE_CD("cassette_cd", "Kaset CD", "Casing kaset retro • reel & CD pelangi berputar", "CD"),
    NORMAL("normal", "Normal", "Glass klasik • sampul persegi besar & lirik fokus", null),
    CODE_STYLE("code_style", "Lyrics Code Style", "Editor VS Code lyrics.js • efek ketik hidup", "</>"),
    CYBER_ORBIT("cyber_orbit", "Cyber Orbit HUD", "Radar hologram cyan • reticle & satelit orbit", "HUD"),
    GOOGLE_LYRICS("google_lyrics", "Google Lyrics Style", "Search bar Google + kartu ungu lirik bergulir", "G"),
    MULTI_APP_KINETIC("multi_app_kinetic", "Multi-App Kinetic", "3 jendela aplikasi berlapis melayang dinamis", "APP"),
    GOOGLE_TRANSLATE_3D("google_translate_3d", "Google Translate 3D", "Kartu dua bahasa miring 3D • asli + terjemahan", "3D"),
    BRAT_LYRIC("brat_lyric", "Brat Lyric", "Latar hijau acid ikonik • teks hitam tebal lowercase", "BRAT"),
    RAIN_AND_GLASS("rain_and_glass", "Rain & Glass", "Hujan deras di kaca • panel kaca buram berembun", "R&G"),
    SMOOTH_3D_FLOAT("smooth_3d_float", "Smooth 3D Float", "Kartu album 3D melayang • bayangan & parallax lembut", "3D"),
    MOTION_POSTER("motion_poster", "Poster Bergerak", "Tipografi festival • pita marquee & angka track", "PST"),
}

data class LyricsStoryVideoRequest(
    val title: String,
    val artist: String,
    val entries: List<LyricsEntry>,
    val artwork: ImageBitmap?,
    val blurredArtwork: ImageBitmap?,
    val startMs: Long,
    val endMs: Long,
    val style: LyricVideoStyle = LyricVideoStyle.NORMAL,
    val aspect: LyricVideoAspect = LyricVideoAspect.PORTRAIT_9_16,
)

/**
 * Resolves the full playable duration in milliseconds for Studio Video Lirik,
 * falling back to the last synced lyric timestamp when the song duration is unknown.
 */
fun lyricsFullSongDurationMs(
    entries: List<LyricsEntry>,
    songDurationMs: Long = 0L,
): Long {
    val maxCapMs = 14_400_000L // 4 hours hard ceiling to prevent Long overflow
    val safeSongMs = songDurationMs.coerceIn(0L, maxCapMs)
    val lastLyricEnd =
        entries
            .asSequence()
            .filter { !it.isBackground && it.time in 0L..maxCapMs }
            .map { entry ->
                val safeEnd = entry.endTime?.takeIf { it in entry.time..maxCapMs }
                safeEnd ?: (entry.time + 4_500L).coerceAtMost(maxCapMs)
            }
            .maxOrNull()
            ?: 0L
    val paddedEnd = (lastLyricEnd + 1_500L).coerceAtMost(maxCapMs)
    return maxOf(safeSongMs, paddedEnd).coerceIn(15_000L, maxCapMs)
}

/**
 * Finds which entry the user picked: the first entry whose text matches the first line of
 * the selected share text. Falls back to the line sung at [positionMs] when the selection
 * cannot be matched (pass a negative [positionMs] to get -1 instead of the fallback).
 */
internal fun lyricsStoryAnchorIndex(
    entries: List<LyricsEntry>,
    selectedText: String?,
    positionMs: Long,
): Int {
    if (entries.isEmpty()) return -1
    val wanted =
        selectedText
            ?.lineSequence()
            ?.map { it.trim() }
            ?.firstOrNull { it.isNotBlank() }
    if (!wanted.isNullOrBlank()) {
        val normalized = normalizeStoryText(wanted)
        val exact = entries.indexOfFirst { normalizeStoryText(it.text) == normalized }
        if (exact >= 0) return exact
        if (normalized.length > 3) {
            val embedded = entries.indexOfFirst { normalizeStoryText(it.text).contains(normalized) }
            if (embedded >= 0) return embedded
        }
    }
    if (positionMs < 0L) return -1
    return entries.indexOfLast { it.time <= positionMs }.coerceAtLeast(0)
}

private fun normalizeStoryText(text: String): String = text.trim().replace(Regex("\\s+"), " ").lowercase()

/**
 * Story segment anchored at [anchorIndex]: leads in with part of the gap before the line,
 * sings [lineCount] lines in full, then lingers briefly. A 12-second floor extends the tail
 * through following lines so fast-paced songs do not collapse into blinks, and a 30-second
 * ceiling keeps quick story clips compact.
 */
internal fun lyricsStoryVideoSegment(
    entries: List<LyricsEntry>,
    anchorIndex: Int,
    lineCount: Int,
): Pair<Long, Long>? {
    if (entries.isEmpty()) return null
    val anchor = anchorIndex.coerceIn(0, entries.lastIndex)
    val activeMs = entries[anchor].time
    val previousMs = entries.getOrNull(anchor - 1)?.time
    val gapBeforeMs = if (previousMs != null) activeMs - previousMs else 3_000L
    val leadInMs = (gapBeforeMs / 3).coerceIn(800L, 2_500L)
    val startMs = (activeMs - leadInMs).coerceAtLeast(0L)

    fun lineEnd(index: Int): Long = entries[index].endTime ?: entries.getOrNull(index + 1)?.time ?: (entries[index].time + 4_000L)

    var endIndex = minOf(anchor + lineCount.coerceAtLeast(1) - 1, entries.lastIndex)
    var endMs = lineEnd(endIndex) + 1_500L
    while (endMs - startMs < 12_000L && endIndex < entries.lastIndex) {
        endIndex++
        endMs = lineEnd(endIndex) + 1_500L
    }
    endMs = endMs.coerceIn(startMs + 12_000L, startMs + 30_000L)
    val hardEnd = (lineEnd(entries.lastIndex) + 1_500L).coerceAtLeast(startMs + 6_000L)
    if (endMs > hardEnd) endMs = hardEnd
    return startMs to endMs
}
