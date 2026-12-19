package com.mousa.mizani.domain

import com.mousa.mizani.domain.calculator.ReserveProgress
import com.mousa.mizani.domain.calculator.SaveFeedback
import com.mousa.mizani.domain.calculator.SubcategoryKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SaveFeedbackTest {

    private fun row(categoryId: Long, name: String, reserved: Double, spent: Double) =
        ReserveProgress(SubcategoryKey.of(categoryId, name), reserved, spent)

    @Test
    fun `the category's plan rows are added up`() {
        val rows = listOf(row(1, "Coffee", 10.0, 4.0), row(1, "*", 5.0, 2.0), row(2, "Fuel", 60.0, 70.0))

        assertEquals(SaveFeedback.PlanLeft(9.0), SaveFeedback.forCategory(1, rows, budget = null))
        assertEquals(SaveFeedback.PlanOver(10.0), SaveFeedback.forCategory(2, rows, budget = null))
    }

    @Test
    fun `the plan wins over a budget`() {
        val rows = listOf(row(1, "Coffee", 10.0, 4.0))
        assertEquals(SaveFeedback.PlanLeft(6.0), SaveFeedback.forCategory(1, rows, budget = 100.0 to 1.0))
    }

    @Test
    fun `with no plan the budget is used`() {
        assertEquals(SaveFeedback.BudgetLeft(30.0), SaveFeedback.forCategory(3, emptyList(), budget = 50.0 to 20.0))
        assertEquals(SaveFeedback.BudgetOver(5.0), SaveFeedback.forCategory(3, emptyList(), budget = 50.0 to 55.0))
    }

    @Test
    fun `exactly on plan counts as nothing left, not over`() {
        assertEquals(SaveFeedback.PlanLeft(0.0), SaveFeedback.forCategory(1, listOf(row(1, "A", 5.0, 5.0)), null))
    }

    @Test
    fun `the new expense is added to what was spent before it`() {
        val rows = listOf(row(1, "Coffee", 10.0, 4.0))
        assertEquals(SaveFeedback.PlanOver(1.0), SaveFeedback.forCategory(1, rows, null, extraSpent = 7.0))
        assertEquals(SaveFeedback.BudgetLeft(10.0), SaveFeedback.forCategory(3, emptyList(), 50.0 to 20.0, extraSpent = 20.0))
    }

    @Test
    fun `neither plan nor budget gives nothing`() {
        assertNull(SaveFeedback.forCategory(3, emptyList(), budget = null))
    }
}
