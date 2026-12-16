package com.mousa.mizani.domain.repository

import com.mousa.mizani.data.database.entities.Budget
import kotlinx.coroutines.flow.Flow
import java.util.Date

interface IBudgetRepository {
    fun getBudgetsInPeriod(periodStart: Date, periodEnd: Date): Flow<List<Budget>>
    suspend fun getBudgetForCategoryInPeriod(categoryId: Long, periodStart: Date, periodEnd: Date): Budget?
    suspend fun getLatestBudgetForCategory(categoryId: Long): Budget?
    suspend fun upsertBudget(categoryId: Long, amount: Double, periodStart: Date, periodEnd: Date): Long
    suspend fun deleteBudget(budget: Budget)
    suspend fun deleteBudgetsForCategory(categoryId: Long)
}

/** The budget that applies in a period: its own, or the latest one set, since budgets carry over. */
suspend fun IBudgetRepository.budgetFor(categoryId: Long, periodStart: Date, periodEnd: Date): Budget? =
    getBudgetForCategoryInPeriod(categoryId, periodStart, periodEnd) ?: getLatestBudgetForCategory(categoryId)
