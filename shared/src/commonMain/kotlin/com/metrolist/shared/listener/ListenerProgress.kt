/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.listener

import androidx.compose.ui.graphics.Color
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.streak_range_1
import com.metrolist.shared.generated.resources.streak_range_2
import com.metrolist.shared.generated.resources.streak_range_3
import com.metrolist.shared.generated.resources.streak_range_4
import com.metrolist.shared.generated.resources.streak_range_5
import com.metrolist.shared.generated.resources.streak_tier_1
import com.metrolist.shared.generated.resources.streak_tier_2
import com.metrolist.shared.generated.resources.streak_tier_3
import com.metrolist.shared.generated.resources.streak_tier_4
import com.metrolist.shared.generated.resources.streak_tier_5
import org.jetbrains.compose.resources.StringResource

/** Where a listener stands: the level, the XP already earned inside it and the XP needed for the next one. */
data class ListenerLevelProgress(
    val level: Int,
    val xpIntoLevel: Long,
    val xpForNextLevel: Long,
) {
    val fraction: Float
        get() = if (xpForNextLevel <= 0L) 1f else (xpIntoLevel.toFloat() / xpForNextLevel.toFloat()).coerceIn(0f, 1f)
}

/** Pure level maths shared by the player tracker, the Home card and the Profile screen. */
object ListenerLevels {
    const val XP_PER_SONG: Long = 10L
    const val XP_PER_MINUTE: Long = 2L

    /** The ladder tops out at level 8; level 8 is the final rank. */
    const val MAX_LEVEL: Int = 8

    /** XP needed to climb from level N to N+1, for N = 1..7. */
    private val XP_TO_NEXT_LEVEL = longArrayOf(1_000L, 5_000L, 15_000L, 30_000L, 50_000L, 100_000L, 1_000_000L)

    fun requiredXpForLevel(level: Int): Long =
        if (level in 1..7) XP_TO_NEXT_LEVEL[level - 1] else 0L

    /** Total XP accumulated on the way into [level] (level 1 = 0). */
    fun cumulativeXpToLevel(level: Int): Long =
        (1 until level.coerceIn(1, MAX_LEVEL)).sumOf { requiredXpForLevel(it) }

    fun progressFor(totalXp: Long): ListenerLevelProgress {
        var level = 1
        var remaining = totalXp.coerceAtLeast(0L)
        while (level < MAX_LEVEL && remaining >= requiredXpForLevel(level)) {
            remaining -= requiredXpForLevel(level)
            level++
        }
        return ListenerLevelProgress(level = level, xpIntoLevel = remaining, xpForNextLevel = requiredXpForLevel(level))
    }

    /** Index into the localized title list; one rank per level, 1:1. */
    fun titleIndex(level: Int): Int = (level - 1).coerceIn(0, MAX_LEVEL - 1)
}

enum class ListenerMissionType(val index: Int) {
    SONGS(0),
    MINUTES(1),
    ARTISTS(2),
    SHUFFLE(3),
    UNIQUE_SONGS(4),
}

data class ListenerMissionSpec(
    val type: ListenerMissionType,
    val target: Int,
    val rewardXp: Long,
)

/** Daily missions. The target set rotates with the day so the list does not feel static. */
object ListenerMissions {
    const val COUNT = 5

    fun specsForDay(epochDay: Long): List<ListenerMissionSpec> {
        val variant = (((epochDay % 3) + 3) % 3).toInt()
        return when (variant) {
            0 ->
                listOf(
                    ListenerMissionSpec(ListenerMissionType.SONGS, 5, 40L),
                    ListenerMissionSpec(ListenerMissionType.MINUTES, 15, 50L),
                    ListenerMissionSpec(ListenerMissionType.ARTISTS, 3, 30L),
                    ListenerMissionSpec(ListenerMissionType.SHUFFLE, 1, 20L),
                    ListenerMissionSpec(ListenerMissionType.UNIQUE_SONGS, 6, 35L),
                )
            1 ->
                listOf(
                    ListenerMissionSpec(ListenerMissionType.SONGS, 8, 50L),
                    ListenerMissionSpec(ListenerMissionType.MINUTES, 20, 60L),
                    ListenerMissionSpec(ListenerMissionType.ARTISTS, 4, 35L),
                    ListenerMissionSpec(ListenerMissionType.SHUFFLE, 1, 20L),
                    ListenerMissionSpec(ListenerMissionType.UNIQUE_SONGS, 8, 40L),
                )
            else ->
                listOf(
                    ListenerMissionSpec(ListenerMissionType.SONGS, 10, 60L),
                    ListenerMissionSpec(ListenerMissionType.MINUTES, 30, 80L),
                    ListenerMissionSpec(ListenerMissionType.ARTISTS, 5, 40L),
                    ListenerMissionSpec(ListenerMissionType.SHUFFLE, 1, 20L),
                    ListenerMissionSpec(ListenerMissionType.UNIQUE_SONGS, 10, 50L),
                )
        }.sortedBy { it.type.index }
    }

    /** The MINUTES mission counts seconds, every other mission counts whole items. */
    fun unitFor(type: ListenerMissionType): Int = if (type == ListenerMissionType.MINUTES) 60 else 1

    fun isComplete(
        spec: ListenerMissionSpec,
        progress: Int,
    ): Boolean = progress >= spec.target * unitFor(spec.type)

    fun parseProgress(raw: String): List<Int> = List(COUNT) { index -> raw.split(',').getOrNull(index)?.trim()?.toIntOrNull() ?: 0 }

    fun encodeProgress(values: List<Int>): String = values.joinToString(",")

    fun parseClaimed(raw: String): List<Boolean> = List(COUNT) { index -> raw.split(',').getOrNull(index)?.trim() == "1" }

    fun encodeClaimed(values: List<Boolean>): String = values.joinToString(",") { if (it) "1" else "0" }

    /** Bounded comma separated set used for the "different artists / songs" missions. */
    fun addToBoundedSet(raw: String, key: String, limit: Int): String {
        if (key.isBlank()) return raw
        val items = raw.split(',').filter { it.isNotBlank() }.toMutableList()
        if (key in items) return raw.ifBlank { key }
        items.add(key)
        while (items.size > limit) items.removeAt(0)
        return items.joinToString(",")
    }

    fun boundedSetSize(raw: String): Int = raw.split(',').count { it.isNotBlank() }
}

/** Cosmetic streak tier: ranked flame palette (core -> mid -> body -> tip), title, and day milestone. */
data class ListenerStreakTier(
    val minDays: Int,
    val level: Int,
    val titleRes: StringResource,
    val rangeRes: StringResource,
    val color: Color,
    val midColor: Color,
    val coreColor: Color,
    val tipColor: Color,
)

object ListenerStreakTiers {
    private val tiers =
        listOf(
            // Days 1–30: Classic blazing orange fire
            ListenerStreakTier(
                minDays = 1,
                level = 1,
                titleRes = Res.string.streak_tier_1,
                rangeRes = Res.string.streak_range_1,
                color = Color(0xFFFF6B0A),
                midColor = Color(0xFFFFD65C),
                coreColor = Color(0xFFFFF8DC),
                tipColor = Color(0xFFB81908),
            ),
            // Days 31–60: Plasma purple fire
            ListenerStreakTier(
                minDays = 31,
                level = 2,
                titleRes = Res.string.streak_tier_2,
                rangeRes = Res.string.streak_range_2,
                color = Color(0xFF9C3CFF),
                midColor = Color(0xFFDF8BFF),
                coreColor = Color(0xFFFBF0FF),
                tipColor = Color(0xFF3A088C),
            ),
            // Days 61–90: Cobalt electric blue fire
            ListenerStreakTier(
                minDays = 61,
                level = 3,
                titleRes = Res.string.streak_tier_3,
                rangeRes = Res.string.streak_range_3,
                color = Color(0xFF1E90FF),
                midColor = Color(0xFF7ADFFF),
                coreColor = Color(0xFFF0FBFF),
                tipColor = Color(0xFF08298A),
            ),
            // Days 91–180: Crimson ruby fire
            ListenerStreakTier(
                minDays = 91,
                level = 4,
                titleRes = Res.string.streak_tier_4,
                rangeRes = Res.string.streak_range_4,
                color = Color(0xFFFF2447),
                midColor = Color(0xFFFF8EA2),
                coreColor = Color(0xFFFFF0F4),
                tipColor = Color(0xFF6E0618),
            ),
            // Days 181+: Eternal solar white-gold fire
            ListenerStreakTier(
                minDays = 181,
                level = 5,
                titleRes = Res.string.streak_tier_5,
                rangeRes = Res.string.streak_range_5,
                color = Color(0xFFFFBE26),
                midColor = Color(0xFFFFF099),
                coreColor = Color(0xFFFFFFFF),
                tipColor = Color(0xFFB85204),
            ),
        )

    val allTiers: List<ListenerStreakTier>
        get() = tiers

    fun tierFor(streak: Int): ListenerStreakTier = tiers.lastOrNull { streak >= it.minDays } ?: tiers.first()

    fun nextTierAfter(tier: ListenerStreakTier): ListenerStreakTier? =
        tiers.firstOrNull { it.level == tier.level + 1 }
}
