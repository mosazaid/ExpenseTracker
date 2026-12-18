package com.mousa.mizani.data

import com.mousa.mizani.data.database.dao.SalaryPlanDao
import com.mousa.mizani.data.database.entities.SalaryPlanReserve
import com.mousa.mizani.data.repository.SalaryPlanRepositoryImpl
import com.mousa.mizani.domain.calculator.PlannedReserve
import com.mousa.mizani.domain.calculator.SubcategoryKey
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.ArgumentCaptor
import org.mockito.Mockito
import java.util.Date

class SalaryPlanRepositoryTest {

    private val dao = Mockito.mock(SalaryPlanDao::class.java)
    private val repository = SalaryPlanRepositoryImpl(dao)
    private val start = Date(1_000L)

    @Suppress("UNCHECKED_CAST")
    private suspend fun savedRows(reserves: List<PlannedReserve>): List<Pair<String, Double>> {
        repository.savePlan(start, reserves)
        val captor = ArgumentCaptor.forClass(List::class.java) as ArgumentCaptor<List<SalaryPlanReserve>>
        Mockito.verify(dao).replacePlan(Mockito.eq(start) ?: start, captor.capture() ?: emptyList())
        return captor.value.map { it.subCategoryName to it.amount }
    }

    @Test
    fun `a category taken out is saved as a zero general amount, other empty rows are not`() = runTest {
        val rows = savedRows(
            listOf(
                PlannedReserve(SubcategoryKey.of(1L, "Groceries"), 0.0),
                PlannedReserve(SubcategoryKey.categoryWide(2L), 0.0),
                PlannedReserve(SubcategoryKey.of(3L, "Fuel"), 60.0)
            )
        )

        assertEquals(listOf("*" to 0.0, "Fuel" to 60.0), rows)
    }
}
