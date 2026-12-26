package com.mousa.mizani.presentation.feature.add_transaction

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.mousa.mizani.R
import com.mousa.mizani.core.storage.ReceiptStorageHelper
import com.mousa.mizani.core.time.DateUtils
import com.mousa.mizani.data.database.entities.Category
import com.mousa.mizani.data.database.entities.RecurrenceFrequency
import com.mousa.mizani.data.database.entities.SubCategory
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.presentation.common.AccountBalanceCards
import com.mousa.mizani.presentation.feature.add_transaction.components.AccountSelector
import com.mousa.mizani.presentation.feature.add_transaction.components.AmountInput
import com.mousa.mizani.presentation.feature.add_transaction.components.BudgetWarningBanner
import com.mousa.mizani.presentation.feature.add_transaction.components.CategoryChips
import com.mousa.mizani.presentation.feature.add_transaction.components.CurrencyTripRow
import com.mousa.mizani.presentation.feature.add_transaction.components.DateTimeRow
import com.mousa.mizani.presentation.feature.add_transaction.components.DeptCategoryOptions
import com.mousa.mizani.presentation.feature.add_transaction.components.MoreDetailsSection
import com.mousa.mizani.presentation.feature.add_transaction.components.ReceiptAttachmentSection
import com.mousa.mizani.presentation.feature.add_transaction.components.ReadReceiptOption
import com.mousa.mizani.presentation.feature.add_transaction.components.RecurringOption
import com.mousa.mizani.presentation.feature.add_transaction.components.SomeoneOwesOption
import com.mousa.mizani.presentation.feature.add_transaction.components.SplitModeToggle
import com.mousa.mizani.presentation.feature.add_transaction.components.SplitTransactionSection
import com.mousa.mizani.presentation.feature.add_transaction.components.SplitsTotalSync
import com.mousa.mizani.presentation.feature.add_transaction.components.SubcategoryPicker
import com.mousa.mizani.presentation.feature.add_transaction.components.TypeAndSmsRow
import java.text.SimpleDateFormat
import java.util.Locale

/** Choices that live only on the screen and are read when saving. */
@Stable
internal class AddFormLocalState {
    var saveSubcategoryAsNew by mutableStateOf(false)
    var makeRecurring by mutableStateOf(false)
    var recurrence by mutableStateOf(RecurrenceFrequency.MONTHLY)
    var moreDetailsExpanded by mutableStateOf(false)
    var showPasteSms by mutableStateOf(false)
    var readReceiptPrices by mutableStateOf(false)
}

/** What the form shows besides [AddEditTransactionUiState]: balances and ordered choices. */
internal data class AddFormData(
    val cashBalance: Double?,
    val bankBalance: Double?,
    val selectedAccountBalance: Double?,
    val rankedCategories: List<Category>,
    val rankedSubcategories: List<SubCategory>,
    val isDeptCategory: Boolean,
    val unreimbursedExpenses: List<Transaction>,
    val budgetWarning: BudgetWarningInfo?,
    val is24Hour: Boolean,
    val canAddAnother: Boolean,
    val canSave: Boolean
)

/** The Add/Edit form, top to bottom. Stateless apart from [local]; changes go to [actions]. */
@Composable
internal fun AddTransactionForm(
    state: AddEditTransactionUiState,
    data: AddFormData,
    local: AddFormLocalState,
    actions: AddTransactionFormActions,
    onSave: (addAnother: Boolean) -> Unit
) {
    val isEditMode = state.editingTransactionId != null
    val isExpense = state.transactionType == TransactionType.EXPENSE
    val amountFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        AccountBalanceCards(
            cashBalance = data.cashBalance,
            bankBalance = data.bankBalance,
            selectedAccount = state.accountType,
            onAccountSelected = actions::updateAccountType
        )
        TypeAndSmsRow(
            selected = state.transactionType,
            showTypes = !isEditMode,
            onSelect = actions::updateTransactionType,
            onPasteSms = { local.showPasteSms = true }
        )
        if (isExpense && !isEditMode) SplitModeToggle(state.isSplitMode, actions::setSplitMode)
        AccountSelector(state.accountType, data.selectedAccountBalance, actions::updateAccountType)
        CategoryChips(data.rankedCategories, state.selectedCategory, actions::updateSelectedCategory)
        if (state.selectedCategory != null && !state.isSplitMode) {
            SubcategoryPicker(
                ranked = data.rankedSubcategories,
                value = state.subDescription,
                onValueChange = actions::updateSubDescription,
                saveAsNew = local.saveSubcategoryAsNew,
                onSaveAsNewChange = { local.saveSubcategoryAsNew = it },
                onNext = { amountFocus.requestFocus() }
            )
        }
        AmountInput(
            amount = state.amount,
            originalAmount = state.originalAmount,
            currency = state.currency,
            isSplitMode = state.isSplitMode,
            focusRequester = amountFocus,
            onAmountChange = actions::updateAmount,
            onOriginalAmountChange = actions::updateOriginalAmount,
            onNext = { focusManager.clearFocus() }
        )
        if (state.isSplitMode) {
            SplitsTotalSync(state.amount, TransactionFormMapper.splitsTotal(state)) {
                actions.updateAmount(String.format(Locale.US, "%.3f", it))
            }
        }
        if (isExpense) {
            SplitTransactionSection(
                isSplitMode = state.isSplitMode,
                splits = state.splits,
                mainAmountStr = state.amount,
                availableSubCategories = data.rankedSubcategories,
                currency = state.currency,
                onToggleSplitMode = actions::setSplitMode,
                onAddSplit = actions::addSplitItem,
                onUpdateSplit = actions::updateSplitItem,
                onRemoveSplit = actions::removeSplitItem,
                onSetMainAmount = actions::updateAmount
            )
        }
        data.budgetWarning?.let { BudgetWarningBanner(it) }
        if (state.selectedCategory != null && data.isDeptCategory) {
            DeptCategoryOptions(
                isExpense = isExpense,
                debtorNote = state.debtorNote,
                isBorrowed = state.isIncomeBorrowedDebt,
                linkedExpenseId = state.linkedExpenseId,
                unreimbursedExpenses = data.unreimbursedExpenses,
                onDebtorNoteChange = actions::updateDebtorNote,
                onBorrowedChange = actions::updateIncomeDebtType,
                onLinkedExpenseChange = actions::updateLinkedExpenseId
            )
        }
        MoreDetails(state, data, local, actions, showRecurring = !isEditMode && state.pendingRecurringId == null)
        SaveButtons(isEditMode, data.canAddAnother, data.canSave, onSave)
    }
}

@Composable
private fun MoreDetails(
    state: AddEditTransactionUiState,
    data: AddFormData,
    local: AddFormLocalState,
    actions: AddTransactionFormActions,
    showRecurring: Boolean
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val time = remember(state.selectedDate, data.is24Hour) {
        SimpleDateFormat(if (data.is24Hour) "HH:mm" else "hh:mm a", Locale.getDefault()).format(state.selectedDate)
    }
    MoreDetailsSection(
        expanded = local.moreDetailsExpanded,
        summary = stringResource(R.string.addtx_more_details_summary, DateUtils.formatDate(state.selectedDate), time, state.currency),
        onToggle = { local.moreDetailsExpanded = !local.moreDetailsExpanded }
    ) {
        OutlinedTextField(
            value = state.description,
            onValueChange = actions::updateDescription,
            label = { Text(stringResource(R.string.description)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            modifier = Modifier.fillMaxWidth()
        )
        DateTimeRow(state.selectedDate, data.is24Hour, actions::updateSelectedDate)
        CurrencyTripRow(state.currency, state.availableTrips, state.tripId, actions::updateCurrency, actions::updateTripId)
        ReceiptAttachmentSection(
            receiptImagePath = state.receiptImagePath,
            onReceiptImageSelected = { uri -> actions.setReceiptImagePath(ReceiptStorageHelper.saveReceiptImage(context, uri)) },
            onRemoveReceipt = {
                ReceiptStorageHelper.deleteReceiptImage(state.receiptImagePath)
                actions.setReceiptImagePath(null)
            }
        )
        if (state.transactionType == TransactionType.EXPENSE && state.receiptImagePath != null) {
            ReadReceiptOption(local.readReceiptPrices) { local.readReceiptPrices = it }
        }
        if (state.transactionType == TransactionType.EXPENSE && !data.isDeptCategory) {
            SomeoneOwesOption(state.awaitingReimbursement, state.debtorNote, actions::updateAwaitingReimbursement, actions::updateDebtorNote)
        }
        if (showRecurring) {
            RecurringOption(local.makeRecurring, local.recurrence, { local.makeRecurring = it }, { local.recurrence = it })
        }
    }
}

@Composable
private fun SaveButtons(isEditMode: Boolean, canAddAnother: Boolean, canSave: Boolean, onSave: (Boolean) -> Unit) {
    val saveLabel = stringResource(if (isEditMode) R.string.addtx_update else R.string.addtx_save)
    if (!canAddAnother) {
        Button(onClick = { onSave(false) }, enabled = canSave, modifier = Modifier.fillMaxWidth()) { Text(saveLabel) }
        return
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { onSave(true) }, enabled = canSave, modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.addtx_save_add_another))
        }
        Button(onClick = { onSave(false) }, enabled = canSave, modifier = Modifier.weight(1f)) { Text(saveLabel) }
    }
}
