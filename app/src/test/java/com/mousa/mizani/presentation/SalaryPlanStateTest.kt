package com.mousa.mizani.presentation

import com.mousa.mizani.domain.calculator.ReserveProgress
import com.mousa.mizani.domain.calculator.SubcategoryKey
import com.mousa.mizani.presentation.feature.salaryplan.AmountSign
import com.mousa.mizani.presentation.feature.salaryplan.IncomeVsPlan
import com.mousa.mizani.presentation.feature.salaryplan.budgetOffers
import com.mousa.mizani.presentation.feature.salaryplan.groupReservesByCategory
import com.mousa.mizani.presentation.feature.salaryplan.parseReserveAmount
import com.mousa.mizani.presentation.feature.salaryplan.signOf
import com.mousa.mizani.presentation.feature.salaryplan.signedMoney
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SalaryPlanStateTest {

    private val groceries = SubcategoryKey.of(1L, "Groceries")
    private val fuel = SubcategoryKey.of(2L, "Fuel")

    @Test
    fun `amounts accept decimals and reject blanks, zero and negatives`() {
        assertEquals(12.5, parseReserveAmount(" 12.5 ") ?: 0.0, 0.0001)
        assertEquals(7.0, parseReserveAmount("7,0") ?: 0.0, 0.0001)
        assertNull(parseReserveAmount(""))
        assertNull(parseReserveAmount("0"))
        assertNull(parseReserveAmount("-3"))
        assertNull(parseReserveAmount("abc"))
    }

    @Test
    fun `rounding leftovers are zero, not a red or green amount`() {
        assertEquals(AmountSign.ZERO, signOf(-0.0000001))
        assertEquals(AmountSign.POSITIVE, signOf(0.001))
        assertEquals(AmountSign.NEGATIVE, signOf(-6.546))
    }

    @Test
    fun `signed amounts carry exactly one sign`() {
        assertTrue(signedMoney(64.0).startsWith("⁦+64"))
        assertTrue(signedMoney(-6.546).startsWith("⁦−6"))
        assertTrue(signedMoney(0.0).startsWith("⁦0"))
    }

    @Test
    fun `budget offers only planned categories whose budget differs from the median`() {
        val offers = budgetOffers(
            plannedCategoryIds = setOf(1L, 2L, 3L),
            medians = mapOf(1L to 150.0, 2L to 60.0, 3L to 0.0, 4L to 90.0),
            budgets = mapOf(1L to 100.0, 2L to 62.0)
        )

        assertEquals(listOf(1L), offers.map { it.categoryId })
        assertEquals(150.0, offers.single().median, 0.0001)
        assertEquals(100.0, offers.single().currentBudget ?: 0.0, 0.0001)
    }

    @Test
    fun `a planned category without a budget is offered one`() {
        val offers = budgetOffers(setOf(4L), mapOf(4L to 90.0), budgets = emptyMap())

        assertNull(offers.single().currentBudget)
    }

    @Test
    fun `income comparison shows what is left of this salary after the plan`() {
        val result = IncomeVsPlan.of(income = 1200.0, planned = 900.0)

        assertEquals(300.0, result.leftAfterPlan, 0.0001)
        assertEquals(75, result.percentOfIncome)
        assertFalse(result.isOverIncome)
    }

    @Test
    fun `a plan bigger than the income is flagged`() {
        val result = IncomeVsPlan.of(income = 500.0, planned = 650.0)

        assertTrue(result.isOverIncome)
        assertEquals(-150.0, result.leftAfterPlan, 0.0001)
        assertEquals(130, result.percentOfIncome)
    }

    @Test
    fun `no income recorded yet gives no percentage`() {
        val result = IncomeVsPlan.of(income = 0.0, planned = 100.0)

        assertNull(result.percentOfIncome)
        assertTrue(result.isOverIncome)
    }

    @Test
    fun `rows are grouped under their category, largest plan first, with plan minus actual`() {
        val snacks = SubcategoryKey.of(1L, "Snacks")
        val rows = listOf(
            ReserveProgress(fuel, reserved = 60.0, spent = 73.3),
            ReserveProgress(groceries, reserved = 100.0, spent = 30.0),
            ReserveProgress(snacks, reserved = 20.0, spent = 25.0)
        )

        val groups = groupReservesByCategory(rows)

        assertEquals(listOf(1L, 2L), groups.map { it.categoryId })
        assertEquals(listOf(groceries, snacks), groups[0].items.map { it.key })
        assertEquals(120.0, groups[0].total, 0.0001)
        assertEquals(55.0, groups[0].spent, 0.0001)
        assertEquals(65.0, groups[0].difference, 0.0001)
        assertEquals(-13.3, groups[1].difference, 0.0001)
    }

    @Test
    fun `a category's general amount comes after its subcategories`() {
        val general = SubcategoryKey.categoryWide(1L)
        val rows = listOf(
            ReserveProgress(general, reserved = 40.0, spent = 0.0),
            ReserveProgress(groceries, reserved = 100.0, spent = 30.0)
        )

        assertEquals(listOf(groceries, general), groupReservesByCategory(rows).single().items.map { it.key })
    }
}
