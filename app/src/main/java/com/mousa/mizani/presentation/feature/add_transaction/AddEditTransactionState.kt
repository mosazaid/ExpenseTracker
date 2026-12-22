package com.mousa.mizani.presentation.feature.add_transaction

import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.Category
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.data.database.entities.Trip
import java.util.Date

data class BudgetWarningInfo(
    val categoryName: String,
    val currentSpent: Double,
    val projectedSpent: Double,
    val limit: Double,
    val isExceeded: Boolean,
    val transactionAmount: Double = 0.0
)

data class TransactionSplitItem(
    val id: Long = 0,
    val subCategoryId: Long? = null,
    val subCategoryName: String? = null,
    val amount: String = "",
    val note: String = "",
    val isDebt: Boolean = false,
    val debtPersonName: String = "",
    val isDebtSettled: Boolean = false
)

data class AddEditTransactionUiState(
    /** Goes up with each "Save + add another", so balances are read again for the new entry. */
    val entryNumber: Int = 0,
    val editingTransactionId: Long? = null,
    val amount: String = "",
    val description: String = "",
    val subDescription: String = "",
    val selectedCategory: Category? = null,
    val transactionType: TransactionType = TransactionType.EXPENSE,
    val accountType: AccountType = AccountType.BANK,
    val selectedDate: Date = Date(),
    val debtorNote: String = "",
    val linkedExpenseId: Long? = null,
    val awaitingReimbursement: Boolean = false,
    val debtType: String? = null,
    val isIncomeBorrowedDebt: Boolean = false,
    val isDebtSettled: Boolean = false,
    val startsNewPeriod: Boolean = false,
    val carriedForwardBalance: Double? = null,
    val allowNegativeBalance: Boolean = false,
    val createdAt: Date? = null,
    val pendingRecurringId: Long? = null,
    /** The due date the form was filled for; saving is refused once the item has moved past it. */
    val pendingRecurringDueMillis: Long? = null,
    val receiptImagePath: String? = null,
    val isSplitMode: Boolean = false,
    val splits: List<TransactionSplitItem> = emptyList(),
    val excludeFromMonthExpenses: Boolean = false,
    val currency: String = "JOD",
    val originalAmount: String = "",
    val exchangeRateUsed: Double? = null,
    val tripId: Long? = null,
    val availableTrips: List<Trip> = emptyList(),
    val activeTrip: Trip? = null
)

sealed interface AddEditUiEvent {
    data object NavigateHistory : AddEditUiEvent
    data class ReadReceipt(val transactionId: Long, val leavesForm: Boolean) : AddEditUiEvent
    data object RecurringAlreadyHandled : AddEditUiEvent
    data object RecurringSaveFailed : AddEditUiEvent
}

sealed interface SaveTransactionResult {
    data class Saved(val id: Long) : SaveTransactionResult

    /** This form's recurring period is already being saved or was saved; do nothing. */
    data object Ignored : SaveTransactionResult

    /** The recurring period was recorded or skipped elsewhere, so nothing was written. */
    data object AlreadyHandled : SaveTransactionResult

    /** Saving a recurring period failed; nothing was written and Save works again. */
    data object Failed : SaveTransactionResult
}
