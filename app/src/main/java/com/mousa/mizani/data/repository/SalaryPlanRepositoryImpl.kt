package com.mousa.mizani.data.repository

import com.mousa.mizani.data.database.dao.SalaryPlanDao
import com.mousa.mizani.data.database.entities.SalaryPlanReserve
import com.mousa.mizani.domain.calculator.PlannedReserve
import com.mousa.mizani.domain.repository.ISalaryPlanRepository
import kotlinx.coroutines.flow.Flow
import java.util.Date
import javax.inject.Inject

class SalaryPlanRepositoryImpl @Inject constructor(
    private val dao: SalaryPlanDao
) : ISalaryPlanRepository {

    override fun observePlan(periodStart: Date): Flow<List<SalaryPlanReserve>> = dao.observeReserves(periodStart)

    override suspend fun getPlan(periodStart: Date): List<SalaryPlanReserve> = dao.getReserves(periodStart)

    override suspend fun latestPlannedPeriodBefore(before: Date): Date? = dao.latestPlannedPeriodBefore(before)

    override suspend fun savePlan(periodStart: Date, reserves: List<PlannedReserve>) {
        val now = Date()
        val rows = reserves
            // A zero general amount marks a category taken out (ADR-007), so it is kept.
            .filter { it.amount > 0.0 || it.key.isCategoryWide }
            .distinctBy { it.key }
            .map {
                SalaryPlanReserve(
                    periodStart = periodStart,
                    categoryId = it.key.categoryId,
                    subCategoryName = it.key.name,
                    amount = it.amount,
                    createdAt = now
                )
            }
        dao.replacePlan(periodStart, rows)
    }
}
