package com.mousa.mizani.domain

import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.domain.calculator.LeftoverChoice
import com.mousa.mizani.domain.calculator.SalaryLeftover
import com.mousa.mizani.presentation.feature.add_transaction.DebtDefaults
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Date

class SalaryLeftoverAndDebtDefaultsTest {

    private val salaryDate = Date(1_800_000_000_000L)

    @Test
    fun `carrying keeps the leftover in the new salary as before`() {
        val plan = SalaryLeftover.plan(LeftoverChoice.CARRY, saved = 120.0, salaryDate = salaryDate)
        assertEquals(120.0, plan.carriedForward ?: 0.0, 0.0)
        assertNull(plan.move)
    }

    @Test
    fun `moving to the vault is a bank transfer just before the salary`() {
        val plan = SalaryLeftover.plan(LeftoverChoice.VAULT, saved = 120.0, salaryDate = salaryDate)
        assertNull(plan.carriedForward)
        val move = requireNotNull(plan.move)
        assertEquals(TransactionType.TRANSFER, move.type)
        assertEquals(AccountType.BANK, move.accountType)
        assertEquals(AccountType.DEPOSIT, move.toAccountType)
        assertEquals(120.0, move.amount, 0.0)
        assertEquals(true, move.excludeFromMonthExpenses)
        assertEquals(salaryDate.time - SalaryLeftover.MOVE_BEFORE_SALARY_MILLIS, move.date.time)
    }

    @Test
    fun `moving to the wallet is a wallet move`() {
        val move = requireNotNull(SalaryLeftover.plan(LeftoverChoice.WALLET, 50.0, salaryDate).move)
        assertEquals(TransactionType.WALLET_MOVE, move.type)
        assertEquals(AccountType.WALLET, move.toAccountType)
    }

    @Test
    fun `nothing is moved when nothing was saved`() {
        val plan = SalaryLeftover.plan(LeftoverChoice.VAULT, saved = -30.0, salaryDate = salaryDate)
        assertNull(plan.move)
        assertNull(plan.carriedForward)
    }

    @Test
    fun `an overspent period can still be carried`() {
        assertEquals(-30.0, SalaryLeftover.plan(LeftoverChoice.CARRY, -30.0, salaryDate).carriedForward ?: 0.0, 0.0)
    }

    @Test
    fun `not carrying leaves the leftover where it is`() {
        val plan = SalaryLeftover.plan(LeftoverChoice.NONE, 80.0, salaryDate)
        assertNull(plan.carriedForward)
        assertNull(plan.move)
    }

    @Test
    fun `a debt repaid to you goes to the vault`() {
        assertEquals(
            AccountType.DEPOSIT,
            DebtDefaults.accountFor(isDept = true, type = TransactionType.INCOME, isBorrowed = false, current = AccountType.BANK)
        )
    }

    @Test
    fun `money you borrow and other entries keep their account`() {
        assertEquals(AccountType.BANK, DebtDefaults.accountFor(true, TransactionType.INCOME, isBorrowed = true, current = AccountType.DEPOSIT))
        assertEquals(AccountType.CASH, DebtDefaults.accountFor(true, TransactionType.EXPENSE, false, AccountType.CASH))
        assertEquals(AccountType.CASH, DebtDefaults.accountFor(false, TransactionType.INCOME, false, AccountType.CASH))
    }
}
