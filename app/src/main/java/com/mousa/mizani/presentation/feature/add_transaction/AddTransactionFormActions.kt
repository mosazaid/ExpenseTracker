package com.mousa.mizani.presentation.feature.add_transaction

import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.Category
import com.mousa.mizani.data.database.entities.TransactionType
import java.util.Date

/** Everything the Add/Edit form can change. The form depends on this, not on the ViewModel. */
interface AddTransactionFormActions {
    fun updateTransactionType(type: TransactionType)
    fun setSplitMode(enabled: Boolean)
    fun updateAccountType(type: AccountType)
    fun updateSelectedCategory(category: Category?)
    fun updateSubDescription(subDescription: String)
    fun updateAmount(amount: String)
    fun updateOriginalAmount(amountStr: String)
    fun updateDescription(description: String)
    fun updateSelectedDate(date: Date)
    fun updateCurrency(newCurrency: String)
    fun updateTripId(tripId: Long?)
    fun setReceiptImagePath(path: String?)
    fun updateDebtorNote(note: String)
    fun updateIncomeDebtType(isBorrowed: Boolean)
    fun updateLinkedExpenseId(expenseId: Long?)
    fun updateAwaitingReimbursement(awaiting: Boolean)
    fun addSplitItem(split: TransactionSplitItem)
    fun updateSplitItem(index: Int, split: TransactionSplitItem)
    fun removeSplitItem(index: Int)
}
