package com.mousa.mizani.presentation.feature.overview.model

import com.mousa.mizani.domain.calculator.AccountBalances
import com.mousa.mizani.domain.calculator.MonthRemaining
import com.mousa.mizani.domain.calculator.PeriodBounds
import com.mousa.mizani.data.database.entities.RecurringTransaction

/**
 * Holds summary data that is scoped to the current salary/calendar month,
 * independent of which period the transaction list is filtered to.
 *
 * [incomeExpenseByAccount] = income − expense per account, transfers excluded.
 * [transferImpact] = net transfer movement per account (informational; total always 0).
 */
data class MonthSummaryUiState(
    val monthBounds: PeriodBounds? = null,
    val monthIncome: Double = 0.0,
    val monthExpense: Double = 0.0,
    /** The part of [monthExpense] recorded from recurring items. */
    val monthRecurringExpense: Double = 0.0,
    val monthNet: Double = 0.0,
    val broughtForward: Double = 0.0,
    /** Cash and bank when the month started. */
    val previousMonthRemaining: Double = 0.0,
    val remaining: MonthRemaining = MonthRemaining(),
    val totalRemaining: Double = 0.0,
    val periodChangeByAccount: AccountBalances = AccountBalances(0.0, 0.0),
    val incomeExpenseByAccount: AccountBalances = AccountBalances(0.0, 0.0),
    val transferImpact: AccountBalances = AccountBalances(0.0, 0.0),
    val currentBalances: AccountBalances = AccountBalances(0.0, 0.0),
    val walletBalance: Double = 0.0,
    val cumulativeWalletBalance: Double = 0.0,
    val dueReminders: List<RecurringTransaction> = emptyList(),
    val periodLoansDeducted: Double = 0.0,
    val totalPaidLoans: Double = 0.0,
    val paidLoans: List<com.mousa.mizani.data.database.dao.PaidLoanInfo> = emptyList()
) {
    val hasBroughtForward: Boolean get() = previousMonthRemaining != 0.0 || broughtForward != 0.0
    val remainingIncome: Double get() = remaining.amount
    val hasWallet: Boolean get() = walletBalance != 0.0
    val hasTransfers: Boolean get() =
        transferImpact.cash != 0.0 || transferImpact.bank != 0.0
}
