package com.mousa.mizani.domain

import com.mousa.mizani.data.database.dao.PaidLoanInfo
import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.ConfiguredLoan
import com.mousa.mizani.data.database.entities.MonthlyLoanPayment
import com.mousa.mizani.data.database.entities.RecurrenceFrequency
import com.mousa.mizani.data.database.entities.RecurringTransaction
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.domain.calculator.FixedCostCalculator
import com.mousa.mizani.domain.calculator.FixedCostKind
import com.mousa.mizani.domain.model.MonthlyLoanItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class FixedCostCalculatorTest {

    // ── Loans ────────────────────────────────────────────────────────────────

    @Test
    fun `an unpaid loan is planned and still owed in full`() {
        val cost = FixedCostCalculator.loans(listOf(loanItem(1, 582.44, paid = false)), emptyList()).single()

        assertEquals(FixedCostKind.LOAN, cost.kind)
        assertEquals("House loan", cost.name)
        assertEquals(582.44, cost.planned, 0.0001)
        assertEquals(582.44, cost.remaining, 0.0001)
        assertFalse(cost.isPaid)
    }

    @Test
    fun `a paid loan stays in the plan with nothing left to pay`() {
        val item = loanItem(1, 582.44, paid = true)

        val cost = FixedCostCalculator.loans(listOf(item), listOf(paidInfo(1, 582.44))).single()

        assertEquals(582.44, cost.planned, 0.0001)
        assertEquals(0.0, cost.remaining, 0.0001)
        assertTrue(cost.isPaid)
    }

    @Test
    fun `a late payment for another month made in this period is listed too`() {
        val costs = FixedCostCalculator.loans(
            listOf(loanItem(1, 500.0, paid = false)),
            listOf(paidInfo(9, 480.0))
        )

        assertEquals(listOf(500.0, 480.0), costs.map { it.planned })
        assertEquals(listOf(false, true), costs.map { it.isPaid })
    }

    // ── Recurring ────────────────────────────────────────────────────────────

    @Test
    fun `each recurring expense due before the period ends is counted`() {
        val costs = FixedCostCalculator.recurring(
            active = listOf(
                recurring(1, 300.0, RecurrenceFrequency.MONTHLY, due = 20 * DAY),
                recurring(2, 10.0, RecurrenceFrequency.WEEKLY, due = 10 * DAY), // days 10, 17, 24
                recurring(3, 50.0, RecurrenceFrequency.MONTHLY, due = 40 * DAY),
                recurring(4, 900.0, RecurrenceFrequency.MONTHLY, due = 25 * DAY, type = TransactionType.INCOME),
                recurring(5, 70.0, RecurrenceFrequency.MONTHLY, due = 5 * DAY, active = false)
            ),
            periodTransactions = emptyList(),
            periodEnd = PERIOD_END
        )

        assertEquals(listOf(300.0, 30.0), costs.map { it.planned })
        assertEquals(listOf(300.0, 30.0), costs.map { it.remaining })
    }

    @Test
    fun `a recurring expense already paid this period stays listed as paid`() {
        val cost = FixedCostCalculator.recurring(
            active = listOf(recurring(1, 50.0, RecurrenceFrequency.MONTHLY, due = 40 * DAY)),
            periodTransactions = listOf(txn(recurringId = 1, amount = 50.0)),
            periodEnd = PERIOD_END
        ).single()

        assertEquals(50.0, cost.planned, 0.0001)
        assertTrue(cost.isPaid)
    }

    @Test
    fun `a partly paid weekly item shows paid and remaining parts`() {
        val cost = FixedCostCalculator.recurring(
            active = listOf(recurring(1, 10.0, RecurrenceFrequency.WEEKLY, due = 24 * DAY)),
            periodTransactions = listOf(txn(1, 10.0), txn(1, 12.0)),
            periodEnd = PERIOD_END
        ).single()

        assertEquals(32.0, cost.planned, 0.0001)
        assertEquals(22.0, cost.paid, 0.0001)
        assertEquals(10.0, cost.remaining, 0.0001)
    }

    @Test
    fun `a payment of a stopped or deleted item keeps its transaction name, income is ignored`() {
        val costs = FixedCostCalculator.recurring(
            active = emptyList(),
            periodTransactions = listOf(
                txn(8, 25.0, name = "Gym"),
                txn(9, 1676.3, type = TransactionType.INCOME),
                txn(null, 5.0)
            ),
            periodEnd = PERIOD_END
        )

        assertEquals(listOf("Gym"), costs.map { it.name })
    }

    private fun loanItem(paymentId: Long, amount: Double, paid: Boolean) = MonthlyLoanItem(
        payment = MonthlyLoanPayment(
            id = paymentId, loanConfigId = 3, monthKey = "salary-2026-11-26", amount = amount, isPaid = paid
        ),
        loanConfig = ConfiguredLoan(id = 3, name = "House loan", defaultAmount = amount)
    )

    private fun paidInfo(paymentId: Long, amount: Double) = PaidLoanInfo(
        paymentId = paymentId, loanConfigId = 3, loanName = "House loan", amount = amount,
        accountType = AccountType.BANK, paidDate = Date(DAY), transactionId = 1, deductFromIncome = true
    )

    private fun recurring(
        id: Long,
        amount: Double,
        frequency: RecurrenceFrequency,
        due: Long,
        type: TransactionType = TransactionType.EXPENSE,
        active: Boolean = true
    ) = RecurringTransaction(
        id = id, amount = amount, description = "r$id", type = type, categoryId = 1L,
        accountType = AccountType.BANK, frequency = frequency, nextDueDate = Date(due), isActive = active
    )

    private fun txn(
        recurringId: Long?,
        amount: Double,
        name: String = "t",
        type: TransactionType = TransactionType.EXPENSE
    ) = Transaction(
        amount = amount, description = name, date = Date(DAY), type = type, categoryId = 1L,
        accountType = AccountType.CASH, recurringId = recurringId
    )

    private companion object {
        const val DAY = 24L * 60 * 60 * 1000
        val PERIOD_END = Date(30 * DAY)
    }
}
