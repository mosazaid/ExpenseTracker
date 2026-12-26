package com.mousa.mizani.domain.goals

import kotlinx.serialization.Serializable
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.max

/**
 * A named saving target (B4/C2), for example "🚗 Car, 3,000 JOD by August". [saved] is the part of
 * the Savings vault the user has set aside for it; goals never move money by themselves.
 */
@Serializable
data class SavingsGoal(
    val id: Long,
    val name: String,
    val emoji: String,
    val target: Double,
    val saved: Double = 0.0,
    val targetDateMillis: Long? = null
)

object SavingsGoalMath {
    private const val FULL = 100

    fun percent(goal: SavingsGoal): Int {
        if (goal.target <= 0.0) return 0
        return ((goal.saved / goal.target) * FULL).toInt().coerceIn(0, FULL)
    }

    fun remaining(goal: SavingsGoal): Double = max(0.0, goal.target - goal.saved)

    /** What to put aside each salary to reach the goal by its date; null without a date or when reached. */
    fun perSalary(goal: SavingsGoal, nowMillis: Long, zone: TimeZone = TimeZone.getDefault()): Double? {
        val by = goal.targetDateMillis ?: return null
        val left = remaining(goal)
        if (left <= 0.0) return null
        return left / max(1, salariesUntil(nowMillis, by, zone))
    }

    /** Salaries from next month up to and including the target month. */
    fun salariesUntil(nowMillis: Long, byMillis: Long, zone: TimeZone = TimeZone.getDefault()): Int {
        fun monthIndex(millis: Long) = Calendar.getInstance(zone).apply { timeInMillis = millis }
            .let { it.get(Calendar.YEAR) * 12 + it.get(Calendar.MONTH) }
        return monthIndex(byMillis) - monthIndex(nowMillis)
    }

    /** Vault money not yet set aside for any goal. */
    fun unassigned(vaultBalance: Double, goals: List<SavingsGoal>): Double =
        max(0.0, vaultBalance - goals.sumOf { it.saved })
}
