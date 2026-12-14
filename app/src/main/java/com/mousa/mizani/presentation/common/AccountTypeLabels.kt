package com.mousa.mizani.presentation.common

import androidx.annotation.StringRes
import com.mousa.mizani.R
import com.mousa.mizani.data.database.entities.AccountType

/** The translated name of an account type; the stored enum value stays untouched. */
@StringRes
fun accountTypeLabelRes(type: AccountType): Int = when (type) {
    AccountType.CASH -> R.string.account_cash
    AccountType.BANK -> R.string.account_bank
    AccountType.WALLET -> R.string.account_wallet
    AccountType.DEPOSIT -> R.string.account_deposit
}
