package com.mousa.mizani.domain.repository

import com.mousa.mizani.data.database.entities.SalaryPlanReserve
import com.mousa.mizani.domain.calculator.PlannedReserve
import kotlinx.coroutines.flow.Flow
import java.util.Date

/** Salary Plan reserves per period (ADR-003). */
interface ISalaryPlanRepository {
    fun observePlan(periodStart: Date): Flow<List<SalaryPlanReserve>>
    suspend fun getPlan(periodStart: Date): List<SalaryPlanReserve>
    suspend fun latestPlannedPeriodBefore(before: Date): Date?
    /** Replaces the plan of [periodStart]; an empty list removes it. */
    suspend fun savePlan(periodStart: Date, reserves: List<PlannedReserve>)
}
