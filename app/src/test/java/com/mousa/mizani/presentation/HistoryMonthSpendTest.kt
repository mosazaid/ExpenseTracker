package com.mousa.mizani.presentation

import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.presentation.feature.history.HistoryGrouping
import com.mousa.mizani.presentation.feature.history.HistoryMonthOption
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Date

class HistoryMonthSpendTest {

    private val month = HistoryMonthOption(id = "m", label = "Jan", start = Date(1_000), end = Date(2_000))

    private fun tx(amount: Double, at: Long, type: TransactionType = TransactionType.EXPENSE, account: AccountType = AccountType.BANK, excluded: Boolean = false) =
        Transaction(amount = amount, description = "x", date = Date(at), type = type, accountType = account, excludeFromMonthExpenses = excluded)

    @Test
    fun `counts the month's expenses but not wallet, vault, excluded, income or other months`() {
        val transactions = listOf(
            tx(10.0, 1_500),
            tx(5.0, 2_000),
            tx(7.0, 1_500, account = AccountType.WALLET),
            tx(8.0, 1_500, account = AccountType.DEPOSIT),
            tx(9.0, 1_500, excluded = true),
            tx(50.0, 1_500, type = TransactionType.INCOME),
            tx(3.0, 2_500)
        )
        assertEquals(15.0, HistoryGrouping.monthSpend(transactions, month), 0.0001)
    }
}
