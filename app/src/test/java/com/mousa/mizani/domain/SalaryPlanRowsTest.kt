package com.mousa.mizani.domain

import com.mousa.mizani.domain.calculator.PlannedReserve
import com.mousa.mizani.domain.calculator.ReserveSuggestion
import com.mousa.mizani.domain.calculator.ReserveSuggestions
import com.mousa.mizani.domain.calculator.SalaryPlanRows
import com.mousa.mizani.domain.calculator.SkippedReserves
import com.mousa.mizani.domain.calculator.SubcategoryKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SalaryPlanRowsTest {

    private val groceries = SubcategoryKey.of(1L, "Groceries")
    private val fuel = SubcategoryKey.of(2L, "Fuel")
    private val gifts = SubcategoryKey.of(3L, "Gifts")
    private val suggestions = ReserveSuggestions(
        hasEnoughHistory = true,
        items = listOf(
            ReserveSuggestion(groceries, 135.0, 3, preTicked = true),
            ReserveSuggestion(fuel, 60.0, 3, preTicked = true),
            ReserveSuggestion(gifts, 5.0, 3, preTicked = false)
        )
    )

    @Test
    fun `without a saved plan the monthly costs are the plan`() {
        val plan = SalaryPlanRows.effective(suggestions, saved = emptyList(), skipped = emptySet())

        assertEquals(listOf(PlannedReserve(groceries, 135.0), PlannedReserve(fuel, 60.0)), plan)
    }

    @Test
    fun `a saved plan is used as it is`() {
        val saved = listOf(PlannedReserve(fuel, 80.0))

        assertEquals(saved, SalaryPlanRows.effective(suggestions, saved, skipped = emptySet()))
    }

    @Test
    fun `skipped rows are left out of suggested and saved plans`() {
        val suggested = SalaryPlanRows.effective(suggestions, emptyList(), skipped = setOf(fuel))
        val saved = SalaryPlanRows.effective(
            suggestions, listOf(PlannedReserve(fuel, 80.0), PlannedReserve(groceries, 100.0)), skipped = setOf(fuel)
        )

        assertEquals(listOf(groceries), suggested.map { it.key })
        assertEquals(listOf(groceries), saved.map { it.key })
    }

    @Test
    fun `changing an amount keeps the other rows, and a new row is added at the end`() {
        val plan = listOf(PlannedReserve(groceries, 135.0), PlannedReserve(fuel, 60.0))

        assertEquals(listOf(100.0, 60.0), SalaryPlanRows.withAmount(plan, groceries, 100.0).map { it.amount })
        assertEquals(listOf(groceries, fuel, gifts), SalaryPlanRows.withAmount(plan, gifts, 5.0).map { it.key })
    }

    @Test
    fun `monthly costs outside the plan can be added back`() {
        val plan = listOf(PlannedReserve(groceries, 135.0))

        assertEquals(listOf(fuel, gifts), SalaryPlanRows.notPlanned(suggestions, plan).map { it.key })
    }

    // ── Skip for this salary (×) ─────────────────────────────────────────────

    @Test
    fun `skips are kept per salary period, so the next period asks again`() {
        val stored = SkippedReserves.add(emptySet(), 1_000L, gifts)

        assertEquals(setOf(gifts), SkippedReserves.forPeriod(stored, 1_000L))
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
    fun `adding a row back removes its skip, ignoring case`() {
        val stored = SkippedReserves.add(SkippedReserves.add(emptySet(), 1_000L, gifts), 1_000L, fuel)

        val result = SkippedReserves.remove(stored, 1_000L, SubcategoryKey.of(3L, "GIFTS"))

        assertEquals(setOf(fuel), SkippedReserves.forPeriod(result, 1_000L))
    }
}
