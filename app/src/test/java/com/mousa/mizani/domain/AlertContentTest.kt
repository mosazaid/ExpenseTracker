package com.mousa.mizani.domain

import com.mousa.mizani.domain.model.AlertContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AlertContentTest {

    private fun roundTrip(content: AlertContent): AlertContent? {
        val stored = content.encode()
        return AlertContent.decode(stored.title, stored.message)
    }

    @Test
    fun `budget alerts round trip with category and amounts`() {
        val exceeded = AlertContent.Budget("Groceries & Shopping", 120.5, 100.0, isExceeded = true)
        val warning = AlertContent.Budget("Healthcare", 85.125, 100.0, isExceeded = false)

        assertEquals(exceeded, roundTrip(exceeded))
        assertEquals(warning, roundTrip(warning))
    }

    @Test
    fun `names that contain the separator survive the round trip`() {
        val content = AlertContent.DebtOwedToMe("Ali | Sons", 12.0)

        assertEquals(content, roundTrip(content))
    }

    @Test
    fun `every alert kind round trips`() {
        val all = listOf(
            AlertContent.LoanDue("Car loan", 250.0),
            AlertContent.DebtOwedToMe("Sara", 10.0),
            AlertContent.DebtIOwe("Omar", 7.5),
            AlertContent.DailyNoExpense,
            AlertContent.DebtRollover(3)
        )

        all.forEach { assertEquals(it, roundTrip(it)) }
    }

    @Test
    fun `stored text is language neutral and holds no English sentence`() {
        val stored = AlertContent.Budget("Healthcare", 85.0, 100.0, isExceeded = false).encode()

        assertEquals("@budget_warning", stored.title)
        assertEquals("85.0|100.0|Healthcare", stored.message)
    }

    @Test
    fun `legacy English alerts are not decoded`() {
        assertNull(AlertContent.decode("Budget Warning", "Approaching budget limit for Food (1.000 JOD / 2.000 JOD)"))
    }

    @Test
    fun `malformed structured payloads are not decoded`() {
        assertNull(AlertContent.decode("@budget_warning", "not-a-number|100.0|Food"))
        assertNull(AlertContent.decode("@loan_due", "only-one-field"))
        assertNull(AlertContent.decode("@unknown_kind", "1.0|x"))
        assertNull(AlertContent.decode("@debt_rollover", "many"))
    }
}
