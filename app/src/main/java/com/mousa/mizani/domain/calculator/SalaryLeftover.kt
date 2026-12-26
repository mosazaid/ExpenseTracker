package com.mousa.mizani.domain.calculator

import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionType
import java.util.Date

/** What to do with what is left of the last salary when a new one starts (C4). */
enum class LeftoverChoice { CARRY, VAULT, WALLET, NONE }

/** The result: an amount carried into the new salary, or a move out of the bank, or neither. */
data class LeftoverPlan(val carriedForward: Double?, val move: Transaction?)

object SalaryLeftover {
    /** The move is dated just before the salary, so it belongs to the period that is ending. */
    const val MOVE_BEFORE_SALARY_MILLIS = 60_000L
    const val MOVE_DESCRIPTION = "Salary leftover"

    fun plan(choice: LeftoverChoice, saved: Double, salaryDate: Date): LeftoverPlan = when (choice) {
        LeftoverChoice.CARRY -> LeftoverPlan(carriedForward = saved.takeIf { it != 0.0 }, move = null)
        LeftoverChoice.NONE -> LeftoverPlan(null, null)
        LeftoverChoice.VAULT -> LeftoverPlan(null, moveOut(saved, salaryDate, TransactionType.TRANSFER, AccountType.DEPOSIT))
        LeftoverChoice.WALLET -> LeftoverPlan(null, moveOut(saved, salaryDate, TransactionType.WALLET_MOVE, AccountType.WALLET))
    }

    private fun moveOut(saved: Double, salaryDate: Date, type: TransactionType, to: AccountType): Transaction? {
        if (saved <= 0.0) return null
        return Transaction(
            amount = saved,
            description = MOVE_DESCRIPTION,
            date = Date(salaryDate.time - MOVE_BEFORE_SALARY_MILLIS),
            type = type,
            categoryId = null,
            accountType = AccountType.BANK,
            toAccountType = to,
            excludeFromMonthExpenses = true,
            createdAt = Date()
        )
    }
}
