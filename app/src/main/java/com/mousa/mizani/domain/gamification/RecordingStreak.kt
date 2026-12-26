package com.mousa.mizani.domain.gamification

/** Where the recording streak stands today (B1). Days are epoch-day numbers in the user's time zone. */
data class StreakResult(
    val current: Int,
    val todayDone: Boolean,
    val usedFreeDayThisWeek: Boolean
)

/**
 * Days in a row with an entry or a "No spending today" mark. One missed day in any 7 is forgiven,
 * so a busy day does not break the streak; forgiven days do not add to it. Today is still open.
 */
object RecordingStreak {
    const val GRACE_WINDOW_DAYS = 7

    fun compute(activeDays: Set<Long>, today: Long): StreakResult {
        val todayDone = today in activeDays
        val earliest = activeDays.minOrNull() ?: return StreakResult(0, todayDone = false, usedFreeDayThisWeek = false)
        var count = 0
        var lastForgiven: Long? = null
        var firstForgiven: Long? = null
        var day = if (todayDone) today else today - 1
        while (day >= earliest) {
            if (day in activeDays) {
                count++
            } else {
                val canForgive = lastForgiven == null || lastForgiven - day >= GRACE_WINDOW_DAYS
                if (!canForgive) break
                lastForgiven = day
                if (firstForgiven == null) firstForgiven = day
            }
            day--
        }
        val usedFree = count > 0 && firstForgiven != null && today - firstForgiven < GRACE_WINDOW_DAYS
        return StreakResult(count, todayDone, usedFree)
    }

    /** The longest streak in the whole history, by the same rules. */
    fun best(activeDays: Set<Long>): Int {
        val first = activeDays.minOrNull() ?: return 0
        val last = activeDays.maxOrNull() ?: return 0
        var best = 0
        var count = 0
        var lastForgiven: Long? = null
        for (day in first..last) {
            if (day in activeDays) {
                count++
                best = maxOf(best, count)
            } else if (lastForgiven == null || day - lastForgiven >= GRACE_WINDOW_DAYS) {
                lastForgiven = day
            } else {
                count = 0
                lastForgiven = null
            }
        }
        return best
    }
}
