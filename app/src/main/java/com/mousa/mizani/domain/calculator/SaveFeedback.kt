package com.mousa.mizani.domain.calculator

import kotlin.math.max

/** The one line shown after saving an expense: where its category now stands (A7). */
sealed interface SaveFeedback {
    data class PlanLeft(val amount: Double) : SaveFeedback
    data class PlanOver(val amount: Double) : SaveFeedback
    data class BudgetLeft(val amount: Double) : SaveFeedback
    data class BudgetOver(val amount: Double) : SaveFeedback

    companion object {
        private const val TOLERANCE = 0.0005

        /**
         * The Salary Plan rows of [categoryId] when it has any; otherwise its [budget]
         * (limit to spent), with [extraSpent] (the expense being saved) added to what was
         * spent before it. Null when the category has neither.
         */
        fun forCategory(
            categoryId: Long,
            rows: List<ReserveProgress>,
            budget: Pair<Double, Double>?,
            extraSpent: Double = 0.0
        ): SaveFeedback? {
            val planRows = rows.filter { it.key.categoryId == categoryId }
            if (planRows.isNotEmpty()) {
                val difference = planRows.sumOf { it.difference } - extraSpent
                return if (difference < -TOLERANCE) PlanOver(-difference) else PlanLeft(max(0.0, difference))
            }
            val (limit, spent) = budget ?: return null
            val left = limit - spent - extraSpent
            return if (left < -TOLERANCE) BudgetOver(-left) else BudgetLeft(max(0.0, left))
        }
    }
}

/** Everything said after saving an expense: where its category stands and how its price moved (C6). */
data class SaveNote(val standing: SaveFeedback?, val price: PriceChange?) {
    val isEmpty: Boolean get() = standing == null && price == null
}
