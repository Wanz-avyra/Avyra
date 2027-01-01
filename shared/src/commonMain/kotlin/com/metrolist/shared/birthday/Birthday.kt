package com.metrolist.shared.birthday

/**
 * Birthday helpers. The date is stored as "MM-DD" (no year), so it repeats every year
 * and never needs an age or an account.
 */
object Birthday {
    /** Builds the stored form from a month (1-12) and day (1-31). Returns "" when invalid. */
    fun encode(month: Int, day: Int): String {
        if (month !in 1..12) return ""
        val maxDay = daysInMonth(month)
        if (day !in 1..maxDay) return ""
        return "%02d-%02d".format(month, day)
    }

    /** True when the stored "MM-DD" matches the given month and day. */
    fun isOn(stored: String, month: Int, day: Int): Boolean =
        stored.isNotBlank() && stored == encode(month, day)

    /**
     * Days from today until the next occurrence of the stored "MM-DD".
     * Returns 0 when today is the birthday, and -1 when no date is stored.
     */
    fun daysUntil(stored: String, month: Int, day: Int): Int {
        if (stored.isBlank() || stored.length != 5) return -1
        val targetMonth = stored.substring(0, 2).toIntOrNull() ?: return -1
        val targetDay = stored.substring(3, 5).toIntOrNull() ?: return -1
        var diff = dayOfYear(targetMonth, targetDay) - dayOfYear(month, day)
        if (diff < 0) diff += 365
        return diff
    }

    private fun dayOfYear(month: Int, day: Int): Int {
        val monthLengths = intArrayOf(31, 29, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        var total = day
        for (m in 1 until month) total += monthLengths[m - 1]
        return total
    }

    private fun daysInMonth(month: Int): Int =
        when (month) {
            2 -> 29 // leap day is allowed because the year is not stored
            4, 6, 9, 11 -> 30
            else -> 31
        }
}
