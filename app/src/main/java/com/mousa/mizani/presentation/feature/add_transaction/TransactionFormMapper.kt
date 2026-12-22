package com.mousa.mizani.presentation.feature.add_transaction

import com.mousa.mizani.core.math.ArithmeticEvaluator
import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.domain.repository.ItemPrice
import java.util.Date

/** Turns the Add/Edit form into the [Transaction] to save. Pure, so it is unit tested. */
object TransactionFormMapper {
    private const val OTHER_SPLIT_NAME = "Other"
    const val DEBT_LENT = "LENT"
    const val DEBT_BORROWED = "BORROWED"
    const val DEBT_REPAYMENT = "REPAYMENT"

    /** The typed amount, else a worked-out sum like "3+4", else (split mode) the splits total. */
    fun resolveAmount(state: AddEditTransactionUiState): Double? {
        state.amount.toDoubleOrNull()?.let { return it }
        if (ArithmeticEvaluator.hasOperator(state.amount)) {
            ArithmeticEvaluator.evaluate(state.amount)?.let { return it }
        }
        val splitsTotal = splitsTotal(state)
        return if (state.isSplitMode && splitsTotal > 0.0) splitsTotal else null
    }

    fun splitsTotal(state: AddEditTransactionUiState): Double =
        state.splits.sumOf { it.amount.toDoubleOrNull() ?: 0.0 }

    /** The priced split items, named by their note or else their subcategory. */
    fun itemPrices(state: AddEditTransactionUiState): List<ItemPrice> {
        if (!state.isSplitMode) return emptyList()
        return state.splits.mapNotNull { item ->
            val amount = item.amount.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return@mapNotNull null
            val name = item.note.ifBlank { item.subCategoryName.orEmpty() }
            if (name.isBlank()) null else ItemPrice(name, amount, item.subCategoryId)
        }
    }

    /** Null when no category is chosen. */
    fun toTransaction(
        state: AddEditTransactionUiState,
        amount: Double,
        isDeptCategory: Boolean,
        now: Date
    ): Transaction? {
        val category = state.selectedCategory ?: return null
        val isExpense = state.transactionType == TransactionType.EXPENSE
        val debtType = debtType(state, isDeptCategory)
        return Transaction(
            id = state.editingTransactionId ?: 0L,
            amount = amount,
            description = state.description,
            subDescription = if (state.isSplitMode) splitSummary(state) else state.subDescription.takeIf { it.isNotBlank() },
            categoryId = category.id,
            type = state.transactionType,
            accountType = state.accountType,
            date = state.selectedDate,
            linkedExpenseId = state.linkedExpenseId,
            debtorNote = state.debtorNote.takeIf { it.isNotBlank() },
            awaitingReimbursement = isExpense && (state.awaitingReimbursement || (isDeptCategory && debtType == DEBT_LENT)),
            debtType = debtType,
            isDebtSettled = state.isDebtSettled,
            startsNewPeriod = state.startsNewPeriod,
            carriedForwardBalance = state.carriedForwardBalance,
            allowNegativeBalance = state.allowNegativeBalance,
            createdAt = state.createdAt ?: now,
            excludeFromMonthExpenses = state.excludeFromMonthExpenses ||
                state.accountType == AccountType.DEPOSIT || state.accountType == AccountType.WALLET,
            currency = state.currency,
            originalAmount = state.originalAmount.toDoubleOrNull(),
            exchangeRateUsed = state.exchangeRateUsed,
            tripId = state.tripId
        )
    }

    private fun debtType(state: AddEditTransactionUiState, isDeptCategory: Boolean): String? = when {
        !isDeptCategory -> state.debtType
        state.transactionType == TransactionType.EXPENSE -> DEBT_LENT
        state.isIncomeBorrowedDebt -> DEBT_BORROWED
        else -> DEBT_REPAYMENT
    }

    private fun splitSummary(state: AddEditTransactionUiState): String? =
        state.splits.filter { (it.amount.toDoubleOrNull() ?: 0.0) > 0 }
            .joinToString(", ") { item ->
                val name = item.subCategoryName?.takeIf { it.isNotBlank() }
                    ?: item.note.takeIf { it.isNotBlank() }
                    ?: OTHER_SPLIT_NAME
                "$name: ${item.amount}"
            }
            .takeIf { it.isNotBlank() }
}
