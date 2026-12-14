package com.mousa.mizani.domain.calculator

import java.util.Calendar
import java.util.Date
import kotlin.math.max
import kotlin.math.min

data class PacingAnalysis(
    val dayOfPeriod: Int,
    val totalPeriodDays: Int,
    /** Days left in the period, today included. */
    val daysRemaining: Int,
    val timeElapsedRatio: Float,
    val budgetConsumedRatio: Float,
    val velocityRatio: Float, // > 1.0 means spending faster than time elapsed
    /** Day-to-day spending rate: recurring bills are left out. */
    val dailySpendRate: Double,
    val safeDailySpendRemaining: Double,
    val projectedCycleSpend: Double,
    val projectedDifference: Double, // positive = surplus, negative = deficit
    val status: PacingStatus,
    /** Spent so far plus what can still be spent: the budget the card measures against. */
    val baselineBudget: Double,
    /** Money that can still be spent this period. */
    val remainingSpendable: Double,
    /** True when cash + bank holds less than the budget says is left. */
    val isCappedByAvailableBalance: Boolean = false,
    /** How much less cash + bank holds than the budget says is left. */
    val availableShortfall: Double = 0.0,
    val isEarlyCycle: Boolean = false,
    val cycleLabel: String? = null
)

enum class PacingStatus {
    SUPER_SAVER,
    OPTIMAL,
    MODERATE_BURN,
    HIGH_BURN,
    DEFICIT_CRITICAL
}

object SpendingPacingCalculator {

    private const val MS_PER_DAY = 1000L * 60 * 60 * 24
    private const val EARLY_CYCLE_DAYS = 5
    private const val FALLBACK_BUDGET_FACTOR = 1.15
    private const val FALLBACK_MIN_BUDGET = 100.0

    /** Projected surplus of at least this share of the budget counts as Super Saver. */
    private const val SUPER_SAVER_MARGIN = 0.20

    /** Projected deficit beyond this share of the budget counts as High Burn. */
    private const val HIGH_BURN_MARGIN = -0.15

    private data class PeriodDays(val total: Int, val elapsed: Int, val remaining: Int)

    /**
     * @param currentAvailableBalance cash + bank right now, or null when unknown. What is left to
     * spend never exceeds it.
     * @param fixedExpense the part of [totalExpense] that is recurring bills; it is not projected forward.
     * @param useAvailableBalanceFloor when income is missing or small, measure against the money the
     * period really had (spent + still available).
     */
    fun analyze(
        totalIncome: Double,
        totalExpense: Double,
        walletReserved: Double = 0.0,
        currentAvailableBalance: Double? = null,
        fixedExpense: Double = 0.0,
        currentDate: Date = Date(),
        periodStartDate: Date? = null,
        periodEndDate: Date? = null,
        cycleLabel: String? = null,
        useAvailableBalanceFloor: Boolean = true,
        reserveWalletFromBudget: Boolean = false
    ): PacingAnalysis {
        val days = periodDays(currentDate, periodStartDate, periodEndDate)
        val timeElapsedRatio = (days.elapsed.toFloat() / days.total.toFloat()).coerceIn(0.01f, 1f)

        val incomeBudget = if (reserveWalletFromBudget) max(0.0, totalIncome - walletReserved) else totalIncome
        val available = currentAvailableBalance?.coerceAtLeast(0.0)
        val realMoney = available?.let { totalExpense + it }

        val plannedBudget = when {
            useAvailableBalanceFloor && realMoney != null -> max(incomeBudget, realMoney)
            incomeBudget > 0.0 -> incomeBudget
            realMoney != null && realMoney > 0.0 -> realMoney
            else -> (totalExpense * FALLBACK_BUDGET_FACTOR).coerceAtLeast(FALLBACK_MIN_BUDGET)
        }

        val budgetLeft = max(0.0, plannedBudget - totalExpense)
        val remainingSpendable = if (available != null) min(budgetLeft, available) else budgetLeft
        val shortfall = budgetLeft - remainingSpendable
        val isCapped = shortfall > 0.0005

        val baselineBudget = if (totalExpense >= plannedBudget) plannedBudget else totalExpense + remainingSpendable
        val budgetConsumedRatio = if (baselineBudget > 0) (totalExpense / baselineBudget).toFloat() else 0f
        val velocityRatio = budgetConsumedRatio / timeElapsedRatio

        val variableExpense = max(0.0, totalExpense - fixedExpense.coerceIn(0.0, totalExpense))
        val dailySpendRate = variableExpense / days.elapsed
        val safeDailySpendRemaining = remainingSpendable / days.remaining
        val futureDays = days.total - days.elapsed
        val isEarlyCycle = days.elapsed <= EARLY_CYCLE_DAYS

        // Early in the period one-off purchases distort the rate, so lean on the safe allowance.
        val futureDailyRate = if (isEarlyCycle && remainingSpendable > 0.0) {
            dailySpendRate * 0.2 + safeDailySpendRemaining * 0.8
        } else {
            dailySpendRate
        }
        val projectedCycleSpend = totalExpense + futureDailyRate * futureDays
        val projectedDifference = baselineBudget - projectedCycleSpend

        val status = statusFor(
            totalExpense = totalExpense,
            baselineBudget = baselineBudget,
            remainingSpendable = remainingSpendable,
            projectedDifference = projectedDifference,
            isEarlyCycle = isEarlyCycle
        )

        return PacingAnalysis(
            dayOfPeriod = days.elapsed,
            totalPeriodDays = days.total,
            daysRemaining = days.remaining,
            timeElapsedRatio = timeElapsedRatio,
            budgetConsumedRatio = budgetConsumedRatio.coerceIn(0f, 2f),
            velocityRatio = velocityRatio,
            dailySpendRate = dailySpendRate,
            safeDailySpendRemaining = safeDailySpendRemaining,
            projectedCycleSpend = projectedCycleSpend,
            projectedDifference = projectedDifference,
            status = status,
            baselineBudget = baselineBudget,
            remainingSpendable = remainingSpendable,
            isCappedByAvailableBalance = isCapped,
            availableShortfall = if (isCapped) shortfall else 0.0,
            isEarlyCycle = isEarlyCycle,
            cycleLabel = cycleLabel
        )
    }

    /** The status follows the projected outcome, so it can never contradict the projection. */
    private fun statusFor(
        totalExpense: Double,
        baselineBudget: Double,
        remainingSpendable: Double,
        projectedDifference: Double,
        isEarlyCycle: Boolean
    ): PacingStatus {
        if (totalExpense >= baselineBudget || remainingSpendable <= 0.0) return PacingStatus.DEFICIT_CRITICAL
        val margin = if (baselineBudget > 0) projectedDifference / baselineBudget else 0.0
        return when {
            margin < HIGH_BURN_MARGIN && !isEarlyCycle -> PacingStatus.HIGH_BURN
            margin < 0.0 -> PacingStatus.MODERATE_BURN
            margin >= SUPER_SAVER_MARGIN -> PacingStatus.SUPER_SAVER
            else -> PacingStatus.OPTIMAL
        }
    }

    private fun periodDays(currentDate: Date, start: Date?, end: Date?): PeriodDays {
        if (start != null && end != null) {
            val startDay = dayIndex(start)
            val total = max(1, dayIndex(end) - startDay + 1)
            val elapsed = (dayIndex(currentDate) - startDay + 1).coerceIn(1, total)
            return PeriodDays(total, elapsed, total - elapsed + 1)
        }
        val cal = Calendar.getInstance().apply { time = currentDate }
        val total = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val elapsed = cal.get(Calendar.DAY_OF_MONTH).coerceIn(1, total)
        return PeriodDays(total, elapsed, total - elapsed + 1)
    }

    /** Whole local calendar days since the epoch, so clock time and DST never shift the count. */
    private fun dayIndex(date: Date): Int {
        val cal = Calendar.getInstance().apply { time = date }
        val offset = cal.get(Calendar.ZONE_OFFSET) + cal.get(Calendar.DST_OFFSET)
        return Math.floorDiv(date.time + offset, MS_PER_DAY).toInt()
    }
}
