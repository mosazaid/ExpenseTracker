package com.mousa.mizani.domain.gamification

import com.mousa.mizani.domain.calculator.ReserveProgress

/** The one tip at the end of the scorecard. */
sealed interface ScorecardTip {
    data object MakeAPlan : ScorecardTip
    data object AllKept : ScorecardTip
    data class RaisePlanOrCut(val categoryId: Long, val overBy: Double) : ScorecardTip
}

/** How the last salary went against its plan (B2). Money is per category; subcategories are summed. */
data class SalaryScorecard(
    val keptCount: Int,
    val plannedCount: Int,
    val planned: Double,
    val spent: Double,
    val income: Double,
    val bestCategoryId: Long?,
    val worstCategoryId: Long?,
    val tip: ScorecardTip
) {
    /** Kept from the income: positive saved, negative overspent. */
    val saved: Double get() = income - spent
    val plannedSaving: Double get() = income - planned

    companion object {
        private const val TOLERANCE = 0.0005

        fun from(rows: List<ReserveProgress>, income: Double): SalaryScorecard {
            val byCategory = rows.groupBy { it.key.categoryId }.mapValues { (_, list) ->
                list.sumOf { it.reserved } to list.sumOf { it.spent }
            }
            val left = byCategory.mapValues { (_, money) -> money.first - money.second }
            val best = left.filter { it.value > TOLERANCE }.maxByOrNull { it.value }?.key
            val worst = left.filter { it.value < -TOLERANCE }.minByOrNull { it.value }
            val tip = when {
                byCategory.isEmpty() -> ScorecardTip.MakeAPlan
                worst == null -> ScorecardTip.AllKept
                else -> ScorecardTip.RaisePlanOrCut(worst.key, -worst.value)
            }
            return SalaryScorecard(
                keptCount = left.count { it.value >= -TOLERANCE },
                plannedCount = byCategory.size,
                planned = byCategory.values.sumOf { it.first },
                spent = byCategory.values.sumOf { it.second },
                income = income,
                bestCategoryId = best,
                worstCategoryId = worst?.key,
                tip = tip
            )
        }
    }
}
