package com.mousa.mizani.domain.calculator

import com.mousa.mizani.data.database.entities.Budget
import com.mousa.mizani.domain.repository.IBudgetRepository
import com.mousa.mizani.domain.repository.ITransactionRepository
import com.mousa.mizani.domain.repository.budgetFor
import java.util.Date
import javax.inject.Inject
import javax.inject.Singleton

data class CategoryBudgetProgress(
    val categoryId: Long,
    val limit: Double,
    val spent: Double
) {
    val percent: Float
        get() = if (limit <= 0) 0f else (spent / limit).toFloat().coerceIn(0f, 1.5f)

    val isOverBudget: Boolean get() = spent > limit

    val isNearLimit: Boolean get() = !isOverBudget && spent >= limit * 0.9
}

/** The budget nearest to, or furthest past, its limit; null when no limit is set. */
fun closestToLimit(budgets: Collection<CategoryBudgetProgress>): CategoryBudgetProgress? =
    budgets.filter { it.limit > 0 }.maxByOrNull { it.spent / it.limit }

@Singleton
class BudgetProgressCalculator @Inject constructor(
    private val budgetRepository: IBudgetRepository,
    private val transactionRepository: ITransactionRepository
) {

    suspend fun getProgressForCategory(
        categoryId: Long,
        periodStart: Date,
        periodEnd: Date
    ): CategoryBudgetProgress? {
        val budget = budgetRepository.budgetFor(categoryId, periodStart, periodEnd)
            ?: return null
        val spent = transactionRepository.getTotalAmountByCategoryAndDateRange(
            categoryId,
            periodStart,
            periodEnd
        )
        return CategoryBudgetProgress(
            categoryId = categoryId,
            limit = budget.amount,
            spent = spent
        )
    }

    suspend fun getProgressMap(
        categoryIds: List<Long>,
        periodStart: Date,
        periodEnd: Date
    ): Map<Long, CategoryBudgetProgress> {
        return categoryIds.mapNotNull { id ->
            getProgressForCategory(id, periodStart, periodEnd)?.let { id to it }
        }.toMap()
    }
}
