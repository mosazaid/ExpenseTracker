package com.mousa.mizani.domain

import com.mousa.mizani.data.database.entities.Budget
import com.mousa.mizani.domain.calculator.CategoryBudgetProgress
import com.mousa.mizani.domain.calculator.closestToLimit
import com.mousa.mizani.domain.repository.IBudgetRepository
import com.mousa.mizani.domain.repository.budgetFor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Date

class BudgetCarryOverTest {

    private val old = Budget(id = 1, categoryId = 28, amount = 120.0, periodStart = Date(0), periodEnd = Date(10))

    @Test
    fun `a budget set in an earlier period still applies`() = runTest {
        assertEquals(120.0, FakeBudgets(listOf(old)).budgetFor(28, Date(20), Date(30))?.amount ?: 0.0, 0.0001)
    }

    @Test
    fun `this period's budget wins over an older one`() = runTest {
        val current = old.copy(id = 2, amount = 90.0, periodStart = Date(20), periodEnd = Date(30))

        assertEquals(90.0, FakeBudgets(listOf(old, current)).budgetFor(28, Date(20), Date(30))?.amount ?: 0.0, 0.0001)
    }

    @Test
    fun `a category without any budget has none`() = runTest {
        assertNull(FakeBudgets(listOf(old)).budgetFor(5, Date(20), Date(30)))
    }

    @Test
    fun `the budget closest to its limit comes first, even far past it`() {
        val near = CategoryBudgetProgress(1, limit = 100.0, spent = 95.0)
        val over = CategoryBudgetProgress(2, limit = 10.0, spent = 16.0)
        val farOver = CategoryBudgetProgress(3, limit = 10.0, spent = 40.0)
        val unset = CategoryBudgetProgress(4, limit = 0.0, spent = 500.0)

        assertEquals(farOver, closestToLimit(listOf(near, over, farOver, unset)))
        assertNull(closestToLimit(listOf(unset)))
    }

    private class FakeBudgets(private val budgets: List<Budget>) : IBudgetRepository {
        override fun getBudgetsInPeriod(periodStart: Date, periodEnd: Date): Flow<List<Budget>> =
            flowOf(budgets.filter { it.periodStart == periodStart && it.periodEnd == periodEnd })

        override suspend fun getBudgetForCategoryInPeriod(categoryId: Long, periodStart: Date, periodEnd: Date) =
            budgets.find { it.categoryId == categoryId && it.periodStart == periodStart && it.periodEnd == periodEnd }

        override suspend fun getLatestBudgetForCategory(categoryId: Long) =
            budgets.filter { it.categoryId == categoryId }.maxByOrNull { it.periodEnd }

        override suspend fun upsertBudget(categoryId: Long, amount: Double, periodStart: Date, periodEnd: Date) = 0L
        override suspend fun deleteBudget(budget: Budget) = Unit
        override suspend fun deleteBudgetsForCategory(categoryId: Long) = Unit
    }
}
