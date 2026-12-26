package com.mousa.mizani.presentation.feature.add_transaction

import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.TransactionType

/** Debts are only reminders; money repaid to the user is put in the Savings vault (review Q1). */
object DebtDefaults {
    fun accountFor(isDept: Boolean, type: TransactionType, isBorrowed: Boolean, current: AccountType): AccountType = when {
        !isDept || type != TransactionType.INCOME -> current
        isBorrowed -> if (current == AccountType.DEPOSIT) AccountType.BANK else current
        else -> AccountType.DEPOSIT
    }
}
