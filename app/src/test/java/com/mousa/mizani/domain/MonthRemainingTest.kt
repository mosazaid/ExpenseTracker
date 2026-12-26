package com.mousa.mizani.domain

import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.AccountType.BANK
import com.mousa.mizani.data.database.entities.AccountType.CASH
import com.mousa.mizani.data.database.entities.AccountType.DEPOSIT
import com.mousa.mizani.data.database.entities.AccountType.WALLET
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.data.database.entities.TransactionType.EXPENSE
import com.mousa.mizani.data.database.entities.TransactionType.INCOME
import com.mousa.mizani.data.database.entities.TransactionType.TRANSFER
import com.mousa.mizani.data.database.entities.TransactionType.WALLET_MOVE
import com.mousa.mizani.domain.calculator.MonthRemaining
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Date

/** What is left of a month is the real change in cash and bank, whatever the month's expense leaves out. */
class MonthRemainingTest {

    private fun entry(
        type: TransactionType,
        amount: Double,
        from: AccountType,
        to: AccountType? = null,
        isExcluded: Boolean = false
    ) = Transaction(
        amount = amount, description = "", date = Date(), type = type,
        accountType = from, toAccountType = to, excludeFromMonthExpenses = isExcluded
    )

    @Test
    fun `money spent from the wallet does not come back into the remaining income`() {
        val month = listOf(
            entry(INCOME, 1877.312, BANK),
            entry(EXPENSE, 1512.684, BANK),
            entry(EXPENSE, 13.8, BANK, isExcluded = true),
            entry(WALLET_MOVE, 400.0, BANK, WALLET),
            entry(WALLET_MOVE, 80.0, WALLET, BANK),
            entry(EXPENSE, 720.0, WALLET, isExcluded = true)
        )

        val remaining = MonthRemaining.of(month, income = 1877.312, expense = 1512.684)

        assertEquals(30.828, remaining.amount, 1e-6)
        assertEquals(364.628, remaining.net, 1e-6)
        assertEquals(-320.0, remaining.wallet, 1e-6)
        assertEquals(0.0, remaining.vault, 0.0)
        assertEquals(-13.8, remaining.other, 1e-6)
    }

    @Test
    fun `money taken from the vault counts, and vault spending does not`() {
        val month = listOf(
            entry(INCOME, 100.0, CASH),
            entry(TRANSFER, 1000.0, DEPOSIT, BANK),
            entry(TRANSFER, 300.0, BANK, DEPOSIT),
            entry(EXPENSE, 900.0, DEPOSIT, isExcluded = true),
            entry(WALLET_MOVE, 200.0, DEPOSIT, WALLET)
        )

        val remaining = MonthRemaining.of(month, income = 100.0, expense = 0.0)

        assertEquals(800.0, remaining.amount, 1e-6)
        assertEquals(700.0, remaining.vault, 1e-6)
        assertEquals(0.0, remaining.wallet, 0.0)
        assertEquals(0.0, remaining.other, 0.0)
    }

    @Test
    fun `wallet spending counted as expense is not taken off twice`() {
        val month = listOf(
            entry(INCOME, 500.0, BANK),
            entry(WALLET_MOVE, 200.0, BANK, WALLET),
            entry(EXPENSE, 150.0, WALLET)
        )

        val remaining = MonthRemaining.of(month, income = 500.0, expense = 150.0)

        assertEquals(300.0, remaining.amount, 1e-6)
        assertEquals(150.0, remaining.other, 1e-6)
    }

    @Test
    fun `moves between bank and cash change nothing`() {
        val remaining = MonthRemaining.of(listOf(entry(TRANSFER, 50.0, BANK, CASH)), income = 0.0, expense = 0.0)

        assertEquals(MonthRemaining(), remaining)
    }
}
