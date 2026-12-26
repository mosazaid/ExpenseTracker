package com.mousa.mizani.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import com.mousa.mizani.data.database.entities.SalaryPlanReserve
import kotlinx.coroutines.flow.Flow
import java.util.Date

@Dao
interface SalaryPlanDao {

    @Query("SELECT * FROM salary_plan_reserves WHERE periodStart = :periodStart ORDER BY amount DESC")
    fun observeReserves(periodStart: Date): Flow<List<SalaryPlanReserve>>

    @Query("SELECT * FROM salary_plan_reserves WHERE periodStart = :periodStart ORDER BY amount DESC")
    suspend fun getReserves(periodStart: Date): List<SalaryPlanReserve>

    /** The start of the most recent period before [before] that has a plan, if any. */
    @Query("SELECT MAX(periodStart) FROM salary_plan_reserves WHERE periodStart < :before")
    suspend fun latestPlannedPeriodBefore(before: Date): Date?

    @Query("SELECT * FROM salary_plan_reserves")
    suspend fun getAll(): List<SalaryPlanReserve>

    @Query("DELETE FROM salary_plan_reserves WHERE periodStart = :periodStart")
    suspend fun deleteForPeriod(periodStart: Date)

    @Query("DELETE FROM salary_plan_reserves")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(reserves: List<SalaryPlanReserve>)

    /** Replaces the whole plan of one period in one step. */
    @Transaction
    suspend fun replacePlan(periodStart: Date, reserves: List<SalaryPlanReserve>) {
        deleteForPeriod(periodStart)
        insertAll(reserves)
    }
}
