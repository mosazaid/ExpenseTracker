package com.mousa.mizani.presentation

import com.mousa.mizani.domain.calculator.PlannedReserve
import com.mousa.mizani.domain.calculator.ReserveSuggestion
import com.mousa.mizani.domain.calculator.ReserveSuggestions
import com.mousa.mizani.domain.calculator.SubcategoryKey
import com.mousa.mizani.presentation.feature.salaryplan.IncomeVsPlan
import com.mousa.mizani.presentation.feature.salaryplan.SkippedReserves
import com.mousa.mizani.presentation.feature.salaryplan.budgetOffers
import com.mousa.mizani.presentation.feature.salaryplan.parseReserveAmount
import com.mousa.mizani.presentation.feature.salaryplan.planCandidates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SalaryPlanStateTest {

    private val groceries = SubcategoryKey.of(1L, "Groceries")
    private val fuel = SubcategoryKey.of(2L, "Fuel")
    private val gifts = SubcategoryKey.of(3L, "Gifts")

    private val suggestions = ReserveSuggestions(
        hasEnoughHistory = true,
        items = listOf(
            ReserveSuggestion(groceries, 135.0, 3, preTicked = true),
            ReserveSuggestion(gifts, 45.0, 1, preTicked = false)
        )
    )

    @Test
    fun `a new plan starts from the suggestions with regular costs ticked`() {
        val result = planCandidates(suggestions, saved = emptyList(), spentSoFar = mapOf(groceries to 20.0))

        assertEquals(listOf(groceries, gifts), result.map { it.key })
        assertTrue(result[0].checked)
        assertFalse(result[1].checked)
        assertEquals("135", result[0].amountText)
        assertEquals(20.0, result[0].spentSoFar, 0.0001)
    }

    @Test
    fun `a saved plan keeps its own amounts and lists other suggestions unticked after it`() {
        val saved = listOf(PlannedReserve(fuel, 60.0), PlannedReserve(groceries, 150.0))

        val result = planCandidates(suggestions, saved, spentSoFar = emptyMap())

        assertEquals(listOf(fuel, groceries, gifts), result.map { it.key })
        assertEquals(listOf(true, true, false), result.map { it.checked })
        assertEquals("150", result[1].amountText)
        assertEquals(135.0, result[1].suggested ?: 0.0, 0.0001)
        assertNull(result[0].suggested)
    }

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

    // ── Skip for this salary (×) ─────────────────────────────────────────────

    @Test
    fun `a row skipped for this salary is left out of the list`() {
        val result = planCandidates(suggestions, saved = emptyList(), spentSoFar = emptyMap(), skipped = setOf(gifts))

        assertEquals(listOf(groceries), result.map { it.key })
    }

    @Test
    fun `skips are kept per salary period, so the next period asks again`() {
        val thisPeriod = 1_000L
        val stored = SkippedReserves.add(emptySet(), thisPeriod, gifts)

        assertEquals(setOf(gifts), SkippedReserves.forPeriod(stored, thisPeriod))
        assertTrue(SkippedReserves.forPeriod(stored, periodStart = 2_000L).isEmpty())
    }

    @Test
    fun `skipping in a new period drops the old period's skips`() {
        val old = SkippedReserves.add(emptySet(), 1_000L, gifts)

        val stored = SkippedReserves.add(old, 2_000L, fuel)

        assertEquals(1, stored.size)
        assertEquals(setOf(fuel), SkippedReserves.forPeriod(stored, 2_000L))
    }

    @Test
    fun `skip keys match names ignoring case, like the plan does`() {
        val stored = SkippedReserves.add(emptySet(), 1_000L, SubcategoryKey.of(3L, "GIFTS"))

        assertEquals(setOf(gifts), SkippedReserves.forPeriod(stored, 1_000L))
    }

    // ── Income compared with the plan ────────────────────────────────────────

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
}
