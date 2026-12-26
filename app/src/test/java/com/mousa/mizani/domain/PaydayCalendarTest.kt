package com.mousa.mizani.domain

import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.RecurrenceFrequency
import com.mousa.mizani.data.database.entities.RecurringTransaction
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.domain.calculator.PaydayCalendar
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.Date

class PaydayCalendarTest {

    private fun date(month: Int, day: Int) = Calendar.getInstance().apply {
        clear()
        set(2027, month, day, 9, 0)
    }.time

    private fun recurring(id: Long, due: Date, frequency: RecurrenceFrequency, type: TransactionType = TransactionType.EXPENSE, active: Boolean = true) =
        RecurringTransaction(
            id = id, amount = 10.0, description = "Item $id", type = type, categoryId = 1,
            accountType = AccountType.BANK, frequency = frequency, nextDueDate = due, isActive = active
        )

    @Test
    fun `lists each due date in the window, soonest first`() {
        val from = date(Calendar.JANUARY, 10)
        val until = date(Calendar.FEBRUARY, 9)
        val items = listOf(
            recurring(1, date(Calendar.JANUARY, 25), RecurrenceFrequency.MONTHLY, TransactionType.INCOME),
            recurring(2, date(Calendar.JANUARY, 12), RecurrenceFrequency.WEEKLY),
            recurring(3, date(Calendar.MARCH, 1), RecurrenceFrequency.MONTHLY)
        )
        val entries = PaydayCalendar.upcoming(items, from, until)
        // Weekly: Jan 12, 19, 26, Feb 2, 9; the salary on Jan 25.
        assertEquals(listOf(2L, 2L, 1L, 2L, 2L, 2L), entries.map { it.recurringId })
        assertEquals(date(Calendar.JANUARY, 25), entries[2].date)
    }

    @Test
    fun `overdue items show once on their due date and paused items are left out`() {
        val from = date(Calendar.JANUARY, 10)
        val until = date(Calendar.FEBRUARY, 9)
        val items = listOf(
            recurring(1, date(Calendar.JANUARY, 5), RecurrenceFrequency.MONTHLY),
            recurring(2, date(Calendar.JANUARY, 15), RecurrenceFrequency.MONTHLY, active = false)
        )
        val entries = PaydayCalendar.upcoming(items, from, until)
        assertEquals(listOf(date(Calendar.JANUARY, 5)), entries.map { it.date })
        assertEquals(true, entries.single().isOverdue)
    }
}
