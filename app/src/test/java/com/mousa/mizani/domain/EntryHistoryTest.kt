package com.mousa.mizani.domain

import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.domain.calculator.EntryUse
import com.mousa.mizani.domain.usecase.LoadEntryContextUseCase
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class EntryHistoryTest {

    private val zone = TimeZone.getTimeZone("UTC")

    private fun at(day: Int, hour: Int) = Calendar.getInstance(zone).apply {
        clear()
        set(2026, Calendar.DECEMBER, day, hour, 30)
    }.time

    @Test
    fun `entries keep their category, subcategory, hour and weekday`() {
        val txns = listOf(
            Transaction(amount = 2.0, description = "", subDescription = "Coffee", date = at(14, 8), type = TransactionType.EXPENSE, accountType = AccountType.BANK, categoryId = 5)
        )
        // 14 December 2026 is a Monday.
        assertEquals(listOf(EntryUse(5, "Coffee", 8, Calendar.MONDAY)), LoadEntryContextUseCase.toEntryUses(txns, zone))
    }

    @Test
    fun `transfers and entries without a category are left out`() {
        val txns = listOf(
            Transaction(amount = 2.0, description = "", date = at(14, 8), type = TransactionType.TRANSFER, accountType = AccountType.BANK, categoryId = 5),
            Transaction(amount = 2.0, description = "", date = at(14, 8), type = TransactionType.EXPENSE, accountType = AccountType.BANK, categoryId = null),
            Transaction(amount = 2.0, description = "", date = at(15, 21), type = TransactionType.INCOME, accountType = AccountType.BANK, categoryId = 9)
        )
        assertEquals(listOf(EntryUse(9, null, 21, Calendar.TUESDAY)), LoadEntryContextUseCase.toEntryUses(txns, zone))
    }
}
