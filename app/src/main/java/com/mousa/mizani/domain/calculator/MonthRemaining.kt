package com.mousa.mizani.domain.calculator

import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionType

/**
 * What a month left in cash and bank: the real change of the two accounts, so that the balance
 * at the start plus [amount] is always the balance at the end. Each part is signed.
 */
data class MonthRemaining(
    /** Income minus expense, as the screen shows them. */
    val net: Double = 0.0,
    /** Moves between the accounts and the wallet. What is later spent from the wallet has already left them. */
    val wallet: Double = 0.0,
    /** Moves between the accounts and the vault. */
    val vault: Double = 0.0,
    /** Everything the shown income and expense count differently, such as expenses marked "not in month". */
    val other: Double = 0.0
) {
    val amount: Double get() = net + wallet + vault + other
    val hasOtherParts: Boolean get() = wallet != 0.0 || vault != 0.0 || other != 0.0

    companion object {
        private val ACCOUNTS = setOf(AccountType.CASH, AccountType.BANK)

        /** [income] and [expense] are the shown totals of the same [transactions]. */
        fun of(transactions: List<Transaction>, income: Double, expense: Double): MonthRemaining {
            val net = income - expense
            val wallet = withoutRoundingNoise(transactions.sumOf { it.moveWith(AccountType.WALLET) })
            val vault = withoutRoundingNoise(transactions.sumOf { it.moveWith(AccountType.DEPOSIT) })
            val earned = transactions.sumOf { it.earned() }
            return MonthRemaining(net, wallet, vault, other = withoutRoundingNoise(earned - net))
        }

        private fun Transaction.earned(): Double = when {
            accountType !in ACCOUNTS -> 0.0
            type == TransactionType.INCOME -> amount
            type == TransactionType.EXPENSE -> -amount
            else -> 0.0
        }

        /** What a move between cash or bank and [pocket] adds to the accounts. */
        private fun Transaction.moveWith(pocket: AccountType): Double = when {
            type != TransactionType.TRANSFER && type != TransactionType.WALLET_MOVE -> 0.0
            accountType == pocket && toAccountType in ACCOUNTS -> amount
            accountType in ACCOUNTS && toAccountType == pocket -> -amount
            else -> 0.0
        }
    }
}
