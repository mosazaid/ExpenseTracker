package com.mousa.mizani.domain.islamic

import kotlin.math.max

/** The two hawl reminders (C5): a week before the lunar year ends, and on the day. */
enum class HawlStage { WEEK_BEFORE, DUE }

object HawlReminder {
    const val LUNAR_YEAR_DAYS = 354
    private const val WEEK_DAYS = 7
    private const val DAY_MILLIS = 24L * 60 * 60 * 1000

    fun dueMillis(startMillis: Long): Long = startMillis + LUNAR_YEAR_DAYS * DAY_MILLIS

    fun daysLeft(startMillis: Long, now: Long): Int =
        max(0L, (dueMillis(startMillis) - now + DAY_MILLIS - 1) / DAY_MILLIS).toInt()

    /** The reminder to show now, if any; each stage is shown once per hawl. */
    fun stageToRemind(startMillis: Long, now: Long, alreadyReminded: Set<HawlStage>): HawlStage? {
        val due = dueMillis(startMillis)
        return when {
            now >= due -> HawlStage.DUE.takeUnless { it in alreadyReminded }
            now >= due - WEEK_DAYS * DAY_MILLIS -> HawlStage.WEEK_BEFORE.takeUnless { it in alreadyReminded }
            else -> null
        }
    }
}
