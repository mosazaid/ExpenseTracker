package com.mousa.mizani.domain.gamification

/** The Financial Health Score (0–100) shown on Overview, and its change since the last period (B7). */
object HealthScore {
    private const val SAVINGS_WEIGHT = 35f
    private const val BUDGET_WEIGHT = 35f
    private const val BURN_WEIGHT = 15f
    private const val DISCIPLINE_WEIGHT = 15f
    private const val DISCIPLINE_WITH_UNPAID = 5f

    /** Share of income kept, 0..1. */
    fun savingsRate(totalIncome: Double, totalExpense: Double): Float =
        if (totalIncome > 0) ((totalIncome - totalExpense) / totalIncome).toFloat().coerceIn(0f, 1f) else 0f

    fun savingsScore(totalIncome: Double, totalExpense: Double): Float {
        val rate = savingsRate(totalIncome, totalExpense)
        return (rate * SAVINGS_WEIGHT).coerceIn(0f, SAVINGS_WEIGHT)
    }

    fun budgetScore(budgetAdherence: Float): Float = (budgetAdherence * BUDGET_WEIGHT).coerceIn(0f, BUDGET_WEIGHT)

    fun burnScore(totalIncome: Double, totalExpense: Double): Float =
        if (totalExpense <= totalIncome) BURN_WEIGHT
        else (BURN_WEIGHT * (totalIncome / (totalExpense + 0.01)).toFloat()).coerceIn(0f, BURN_WEIGHT)

    fun disciplineScore(unpaidLoans: Int): Float = if (unpaidLoans == 0) DISCIPLINE_WEIGHT else DISCIPLINE_WITH_UNPAID

    fun score(totalIncome: Double, totalExpense: Double, budgetAdherence: Float, unpaidLoans: Int): Int =
        (savingsScore(totalIncome, totalExpense) + budgetScore(budgetAdherence) +
            burnScore(totalIncome, totalExpense) + disciplineScore(unpaidLoans)).toInt().coerceIn(0, 100)

    /** Points gained (positive) or lost since the previous period; null when there is nothing to compare. */
    fun trend(current: Int, previous: Int?): Int? = previous?.let { current - it }
}
