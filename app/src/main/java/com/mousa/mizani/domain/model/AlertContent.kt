package com.mousa.mizani.domain.model

/**
 * What an in-app alert says, kept as data rather than as a sentence.
 *
 * Alerts are stored in the existing `title` / `message` columns: `title` holds a kind key that
 * starts with [KEY_PREFIX], `message` holds the values joined by [SEPARATOR] with any free text
 * (a category, loan or person name) last, so it may itself contain the separator. The screen
 * builds the sentence in the app language when it shows the alert. Alerts saved by older
 * versions hold English sentences; [decode] returns null for them and they are shown as stored.
 */
sealed interface AlertContent {

    data class Budget(
        val categoryName: String,
        val spent: Double,
        val limit: Double,
        val isExceeded: Boolean
    ) : AlertContent

    data class LoanDue(val loanName: String, val amount: Double) : AlertContent

    data class DebtOwedToMe(val personName: String, val amount: Double) : AlertContent

    data class DebtIOwe(val personName: String, val amount: Double) : AlertContent

    data object DailyNoExpense : AlertContent

    data class DebtRollover(val openDebtCount: Int) : AlertContent

    data class Stored(val title: String, val message: String)

    fun encode(): Stored = when (this) {
        is Budget -> Stored(
            if (isExceeded) KEY_BUDGET_EXCEEDED else KEY_BUDGET_WARNING,
            join(spent.toString(), limit.toString(), categoryName)
        )
        is LoanDue -> Stored(KEY_LOAN_DUE, join(amount.toString(), loanName))
        is DebtOwedToMe -> Stored(KEY_DEBT_OWED_TO_ME, join(amount.toString(), personName))
        is DebtIOwe -> Stored(KEY_DEBT_I_OWE, join(amount.toString(), personName))
        DailyNoExpense -> Stored(KEY_DAILY_NO_EXPENSE, "")
        is DebtRollover -> Stored(KEY_DEBT_ROLLOVER, openDebtCount.toString())
    }

    companion object {
        const val KEY_PREFIX = "@"
        const val SEPARATOR = "|"

        private const val KEY_BUDGET_EXCEEDED = "${KEY_PREFIX}budget_exceeded"
        private const val KEY_BUDGET_WARNING = "${KEY_PREFIX}budget_warning"
        private const val KEY_LOAN_DUE = "${KEY_PREFIX}loan_due"
        private const val KEY_DEBT_OWED_TO_ME = "${KEY_PREFIX}debt_owed_to_me"
        private const val KEY_DEBT_I_OWE = "${KEY_PREFIX}debt_i_owe"
        private const val KEY_DAILY_NO_EXPENSE = "${KEY_PREFIX}daily_no_expense"
        private const val KEY_DEBT_ROLLOVER = "${KEY_PREFIX}debt_rollover"

        /** Reads a stored alert back; null when it is a legacy sentence or cannot be parsed. */
        fun decode(title: String, message: String): AlertContent? = when (title) {
            KEY_BUDGET_EXCEEDED -> decodeBudget(message, isExceeded = true)
            KEY_BUDGET_WARNING -> decodeBudget(message, isExceeded = false)
            KEY_LOAN_DUE -> decodeAmountAndName(message)?.let { (amount, name) -> LoanDue(name, amount) }
            KEY_DEBT_OWED_TO_ME -> decodeAmountAndName(message)?.let { (amount, name) -> DebtOwedToMe(name, amount) }
            KEY_DEBT_I_OWE -> decodeAmountAndName(message)?.let { (amount, name) -> DebtIOwe(name, amount) }
            KEY_DAILY_NO_EXPENSE -> DailyNoExpense
            KEY_DEBT_ROLLOVER -> message.toIntOrNull()?.let(::DebtRollover)
            else -> null
        }

        private fun join(vararg parts: String): String = parts.joinToString(SEPARATOR)

        private fun decodeBudget(message: String, isExceeded: Boolean): Budget? {
            val parts = message.split(SEPARATOR, limit = 3)
            if (parts.size != 3) return null
            val spent = parts[0].toDoubleOrNull() ?: return null
            val limit = parts[1].toDoubleOrNull() ?: return null
            return Budget(parts[2], spent, limit, isExceeded)
        }

        private fun decodeAmountAndName(message: String): Pair<Double, String>? {
            val parts = message.split(SEPARATOR, limit = 2)
            if (parts.size != 2) return null
            val amount = parts[0].toDoubleOrNull() ?: return null
            return amount to parts[1]
        }
    }
}
