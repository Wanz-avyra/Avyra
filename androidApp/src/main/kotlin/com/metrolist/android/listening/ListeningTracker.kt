/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.listening

import android.os.SystemClock
import com.metrolist.shared.listener.ListenerLevelProgress
import com.metrolist.shared.listener.ListenerLevels
import com.metrolist.shared.listener.ListenerMissionSpec
import com.metrolist.shared.listener.ListenerMissions
import com.metrolist.shared.listener.ListenerMissionType
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import java.util.TimeZone

/**
 * Turns raw playback samples into listening progress: rendered time, finished songs, the daily
 * streak, mission progress and XP. Everything is persisted through Settings, so the Home card and
 * the Profile screen simply read state while the player keeps feeding samples from any thread.
 */
object ListeningTracker {
    private const val SONG_CREDIT_MS = 30_000L
    private const val MAX_SAMPLE_GAP_MS = 5_000L
    private const val ARTIST_SET_LIMIT = 64
    private const val SONG_SET_LIMIT = 128
    private const val DAY_MS = 86_400_000L

    private var currentInstanceId = 0L
    private var instanceRenderedMs = 0L
    private var lastTickAtMs = 0L
    private var pendingWholeSecondMs = 0L
    private var pendingMinuteMs = 0L

    /** Called from the player progress loop while a song renders. Gaps above a few seconds are ignored. */
    @Synchronized
    fun onProgressSample(
        playbackInstanceId: Long,
        song: SongItem?,
        isRendering: Boolean,
        isShuffled: Boolean,
    ) {
        val now = SystemClock.elapsedRealtime()
        if (!isRendering) {
            lastTickAtMs = 0L
            return
        }
        if (playbackInstanceId != currentInstanceId) {
            creditFinishedInstance()
            currentInstanceId = playbackInstanceId
            instanceRenderedMs = 0L
            lastTickAtMs = now
            if (playbackInstanceId > 0L) onStartListening(song, isShuffled)
            return
        }
        val delta = if (lastTickAtMs == 0L) 0L else (now - lastTickAtMs).coerceIn(0L, MAX_SAMPLE_GAP_MS)
        lastTickAtMs = now
        if (delta <= 0L) return

        instanceRenderedMs += delta
        pendingMinuteMs += delta
        pendingWholeSecondMs += delta

        val wholeSeconds = pendingWholeSecondMs / 1_000L
        if (wholeSeconds > 0L) {
            pendingWholeSecondMs -= wholeSeconds * 1_000L
            Settings.shared.listenerTotalSeconds += wholeSeconds
            addMissionProgress(ListenerMissionType.MINUTES, wholeSeconds.toInt())
        }
        if (pendingMinuteMs >= 60_000L) {
            val minutes = pendingMinuteMs / 60_000L
            pendingMinuteMs -= minutes * 60_000L
            addXp(minutes * ListenerLevels.XP_PER_MINUTE)
        }
    }

    @Synchronized
    fun onPlaybackStopped() {
        creditFinishedInstance()
        lastTickAtMs = 0L
    }

    private fun creditFinishedInstance() {
        if (currentInstanceId > 0L && instanceRenderedMs >= SONG_CREDIT_MS) {
            Settings.shared.listenerTotalSongs += 1
            addMissionProgress(ListenerMissionType.SONGS, 1)
            addXp(ListenerLevels.XP_PER_SONG)
        }
        instanceRenderedMs = 0L
    }

    private fun onStartListening(
        song: SongItem?,
        isShuffled: Boolean,
    ) {
        ensureDay()
        if (isShuffled) addMissionProgress(ListenerMissionType.SHUFFLE, 1)
        val artistKey = song?.artists?.firstOrNull()?.id?.takeIf(String::isNotBlank)
            ?: song?.artists?.firstOrNull()?.name?.takeIf(String::isNotBlank)
        if (artistKey != null) {
            Settings.shared.listenerTodayArtists =
                ListenerMissions.addToBoundedSet(Settings.shared.listenerTodayArtists, artistKey, ARTIST_SET_LIMIT)
            setMissionProgress(
                ListenerMissionType.ARTISTS,
                ListenerMissions.boundedSetSize(Settings.shared.listenerTodayArtists),
            )
        }
        val songKey = song?.id?.takeIf(String::isNotBlank)
        if (songKey != null) {
            Settings.shared.listenerTodaySongs =
                ListenerMissions.addToBoundedSet(Settings.shared.listenerTodaySongs, songKey, SONG_SET_LIMIT)
            setMissionProgress(
                ListenerMissionType.UNIQUE_SONGS,
                ListenerMissions.boundedSetSize(Settings.shared.listenerTodaySongs),
            )
        }
    }

    /** The streak counts a day as soon as a song starts; missions reset with the local calendar day. */
    @Synchronized
    private fun ensureDay() {
        val settings = Settings.shared
        val today = todayEpochDay()
        if (settings.listenerLastListenDay != today) {
            settings.listenerStreak = if (settings.listenerLastListenDay == today - 1L) settings.listenerStreak + 1 else 1
            settings.listenerLastListenDay = today
        }
        if (settings.listenerMissionsDay != today) {
            settings.listenerMissionsDay = today
            settings.listenerMissionProgress = ""
            settings.listenerMissionClaimed = ""
            settings.listenerTodayArtists = ""
            settings.listenerTodaySongs = ""
        }
    }

    fun todayEpochDay(nowMs: Long = System.currentTimeMillis()): Long {
        val offset = TimeZone.getDefault().getOffset(nowMs)
        return (nowMs + offset) / DAY_MS
    }

    fun isTodayActive(): Boolean = Settings.shared.listenerLastListenDay == todayEpochDay()

    fun levelProgress(): ListenerLevelProgress = ListenerLevels.progressFor(Settings.shared.listenerXp)

    fun missionsForToday(): List<ListenerMissionSpec> = ListenerMissions.specsForDay(todayEpochDay())

    fun missionProgress(): List<Int> = ListenerMissions.parseProgress(Settings.shared.listenerMissionProgress)

    fun missionClaimed(): List<Boolean> = ListenerMissions.parseClaimed(Settings.shared.listenerMissionClaimed)

    /** Awards the mission reward once; returns false when it is incomplete or already claimed. */
    @Synchronized
    fun claim(spec: ListenerMissionSpec): Boolean {
        ensureDay()
        val index = spec.type.index
        val claimed = missionClaimed().toMutableList()
        if (claimed.getOrElse(index) { true }) return false
        if (!ListenerMissions.isComplete(spec, missionProgress().getOrElse(index) { 0 })) return false
        claimed[index] = true
        Settings.shared.listenerMissionClaimed = ListenerMissions.encodeClaimed(claimed)
        addXp(spec.rewardXp)
        return true
    }

    private fun addMissionProgress(
        type: ListenerMissionType,
        amount: Int,
    ) {
        if (amount <= 0) return
        val progress = missionProgress().toMutableList()
        progress[type.index] = (progress.getOrElse(type.index) { 0 } + amount).coerceAtLeast(0)
        Settings.shared.listenerMissionProgress = ListenerMissions.encodeProgress(progress)
    }

    private fun setMissionProgress(
        type: ListenerMissionType,
        value: Int,
    ) {
        val progress = missionProgress().toMutableList()
        progress[type.index] = value.coerceAtLeast(0)
        Settings.shared.listenerMissionProgress = ListenerMissions.encodeProgress(progress)
    }

    private fun addXp(amount: Long) {
        if (amount <= 0L) return
        Settings.shared.listenerXp = (Settings.shared.listenerXp + amount).coerceAtLeast(0L)
    }
}
