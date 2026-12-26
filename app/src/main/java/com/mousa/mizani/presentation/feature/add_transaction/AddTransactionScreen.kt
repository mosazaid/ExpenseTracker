package com.mousa.mizani.presentation.feature.add_transaction

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.navigation.NavController
import com.mousa.mizani.R
import com.mousa.mizani.core.format.CurrencyUtils
import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.data.preferences.TimeFormatPreference
import com.mousa.mizani.domain.calculator.PriceChange
import com.mousa.mizani.domain.calculator.SaveFeedback
import com.mousa.mizani.domain.calculator.SaveNote
import com.mousa.mizani.presentation.common.AppTopBar
import com.mousa.mizani.presentation.common.CategoryNames
import com.mousa.mizani.presentation.feature.add_transaction.components.PasteSmsDialog
import com.mousa.mizani.presentation.navigation.Overview
import com.mousa.mizani.presentation.navigation.ReceiptPrices
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

private const val HOME_CURRENCY = "JOD"

/**
 * Add or edit an income or expense. This file wires state, loading and saving;
 * [AddTransactionForm] lays the form out and [AddTransactionSaveFlow] runs the save steps.
 */
@Composable
fun AddTransactionScreen(
    navController: NavController,
    transactionId: Long? = null,
    recurringId: Long? = null,
    initialAccountType: AccountType? = null,
    expectedDueMillis: Long? = null,
    viewModel: AddEditTransactionViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val local = remember { AddFormLocalState() }
    val isEditMode = uiState.editingTransactionId != null

    LoadFormEffects(viewModel, navController, transactionId, recurringId, initialAccountType, expectedDueMillis)
    AutoExpandMoreDetails(uiState, local)

    val data = rememberFormData(viewModel, uiState)
    val flow = remember(viewModel) {
        AddTransactionSaveFlow(
            viewModel = viewModel,
            local = local,
            activityContext = context,
            onSaved = { feedback, addAnother, categoryName -> showSaved(context, feedback, addAnother, categoryName) },
            onHaptic = { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
        )
    }

    SaveFlowDialogs(flow, uiState, data.selectedAccountBalance)
    if (local.showPasteSms) {
        val filled = stringResource(R.string.addtx_sms_filled)
        val failed = stringResource(R.string.addtx_sms_failed)
        PasteSmsDialog(
            onParse = { text ->
                local.showPasteSms = false
                val ok = viewModel.fillFromBankSms(text, data.rankedCategories)
                Toast.makeText(context, if (ok) filled else failed, Toast.LENGTH_SHORT).show()
            },
            onDismiss = { local.showPasteSms = false }
        )
    }

    Scaffold(topBar = { AddTransactionTopBar(navController, uiState.transactionType, isEditMode) }) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp)) {
            AddTransactionForm(uiState, data, local, viewModel) { addAnother -> scope.launch { flow.save(addAnother) } }
        }
    }
}

@Composable
private fun AddTransactionTopBar(navController: NavController, type: TransactionType, isEditMode: Boolean) {
    val isExpense = type == TransactionType.EXPENSE
    AppTopBar(
        title = stringResource(
            when {
                isEditMode && isExpense -> R.string.addtx_title_edit_expense
                isEditMode -> R.string.addtx_title_edit_income
                isExpense -> R.string.addtx_title_add_expense
                else -> R.string.addtx_title_add_income
            }
        ),
        navController = navController,
        canNavigateBack = true,
        onBackClick = { navController.leaveAddScreen() },
        showNotificationsBadge = false
    )
}

/** Back to where the user came from, or to Overview when the form was opened on its own. */
internal fun NavController.leaveAddScreen() {
    if (!popBackStack()) {
        navigate(Overview) { popUpTo<Overview> { inclusive = true } }
    }
}

@Composable
private fun LoadFormEffects(
    viewModel: AddEditTransactionViewModel,
    navController: NavController,
    transactionId: Long?,
    recurringId: Long?,
    initialAccountType: AccountType?,
    expectedDueMillis: Long?
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                AddEditUiEvent.NavigateHistory -> navController.leaveAddScreen()
                is AddEditUiEvent.ReadReceipt -> {
                    if (event.leavesForm) navController.leaveAddScreen()
                    navController.navigate(ReceiptPrices(event.transactionId))
                }
                AddEditUiEvent.RecurringAlreadyHandled ->
                    Toast.makeText(context, R.string.recurring_form_already_handled, Toast.LENGTH_LONG).show()
                AddEditUiEvent.RecurringSaveFailed ->
                    Toast.makeText(context, R.string.recurring_form_save_failed, Toast.LENGTH_LONG).show()
            }
        }
    }
    LaunchedEffect(transactionId) {
        if (transactionId != null) {
            viewModel.resetForm()
            viewModel.loadTransactionForEdit(transactionId)
        }
    }
    LaunchedEffect(recurringId) {
        if (recurringId != null && transactionId == null) viewModel.prefillRecurring(recurringId, expectedDueMillis)
    }
    LaunchedEffect(initialAccountType) {
        if (initialAccountType != null && transactionId == null) viewModel.updateAccountType(initialAccountType)
    }
}

/** An entry being edited opens "More details" when it uses any of them (A5). */
@Composable
private fun AutoExpandMoreDetails(state: AddEditTransactionUiState, local: AddFormLocalState) {
    LaunchedEffect(state.editingTransactionId) {
        val usesDetails = state.description.isNotBlank() || state.receiptImagePath != null ||
            state.currency != HOME_CURRENCY || state.awaitingReimbursement
        if (state.editingTransactionId != null && usesDetails) local.moreDetailsExpanded = true
    }
}

/** Balances, ordered categories and subcategories, and the warnings, kept fresh as the form changes. */
@Composable
private fun rememberFormData(viewModel: AddEditTransactionViewModel, state: AddEditTransactionUiState): AddFormData {
    val categories by viewModel.allCategories.collectAsState(initial = emptyList())
    val timeFormat by viewModel.timeFormat.collectAsState()
    val category = state.selectedCategory
    val subcategories by remember(category?.id) {
        category?.let { viewModel.getSubCategories(it.id) } ?: flowOf(emptyList())
    }.collectAsState(initial = emptyList())

    var refreshKey by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        refreshKey++
        onPauseOrDispose { }
    }
    var balances by remember { mutableStateOf<Map<AccountType, Double>>(emptyMap()) }
    LaunchedEffect(refreshKey, state.entryNumber, state.accountType, state.transactionType, state.editingTransactionId) {
        balances = AccountType.entries.associateWith { viewModel.getAvailableBalanceForAccount(it, state.editingTransactionId) }
    }
    var isDept by remember { mutableStateOf(false) }
    var unreimbursed by remember { mutableStateOf(emptyList<Transaction>()) }
    LaunchedEffect(category) {
        isDept = viewModel.isDeptCategory(category)
        if (isDept) unreimbursed = viewModel.getUnreimbursedExpensesForCurrentMonth()
    }
    var budgetWarning by remember { mutableStateOf<BudgetWarningInfo?>(null) }
    LaunchedEffect(category, state.amount, state.selectedDate, state.transactionType) {
        budgetWarning = viewModel.checkBudgetWarning(category, state.amount)
    }

    val ofType = remember(categories, state.transactionType) { categories.filter { it.type == state.transactionType } }
    val isPlainNewEntry = state.editingTransactionId == null && state.pendingRecurringId == null
    return AddFormData(
        cashBalance = balances[AccountType.CASH],
        bankBalance = balances[AccountType.BANK],
        selectedAccountBalance = balances[state.accountType],
        rankedCategories = remember(ofType) { viewModel.rankCategories(ofType) },
        rankedSubcategories = remember(subcategories, category?.id) {
            category?.let { viewModel.rankSubcategories(it.id, subcategories) } ?: subcategories
        },
        isDeptCategory = isDept,
        unreimbursedExpenses = unreimbursed,
        budgetWarning = budgetWarning,
        is24Hour = timeFormat == TimeFormatPreference.H24,
        canAddAnother = isPlainNewEntry,
        canSave = TransactionFormMapper.resolveAmount(state) != null && category != null
    )
}

/**
 * A short note after saving: where the category now stands (A7) and how the item's price moved
 * since last time (C6), or just "Saved" when adding another (A8).
 */
private fun showSaved(context: Context, note: SaveNote?, addAnother: Boolean, categoryName: String?) {
    val name = CategoryNames.localize(context, categoryName)
    val lines = listOfNotNull(standingText(context, note?.standing, name), note?.price?.let { priceText(context, it) })
    val text = lines.joinToString("\n").ifEmpty { if (addAnother) context.getString(R.string.addtx_saved) else return }
    Toast.makeText(context.applicationContext, text, Toast.LENGTH_LONG).show()
}

private fun standingText(context: Context, feedback: SaveFeedback?, name: String): String? = when (feedback) {
    is SaveFeedback.PlanLeft -> context.getString(R.string.addtx_feedback_plan_left, name, CurrencyUtils.formatCurrency(feedback.amount))
    is SaveFeedback.PlanOver -> context.getString(R.string.addtx_feedback_plan_over, name, CurrencyUtils.formatCurrency(feedback.amount))
    is SaveFeedback.BudgetLeft -> context.getString(R.string.addtx_feedback_budget_left, name, CurrencyUtils.formatCurrency(feedback.amount))
    is SaveFeedback.BudgetOver -> context.getString(R.string.addtx_feedback_budget_over, name, CurrencyUtils.formatCurrency(feedback.amount))
    null -> null
}

private fun priceText(context: Context, change: PriceChange): String {
    val previous = CurrencyUtils.formatCurrency(change.previous)
    return if (change.percent > 0) {
        context.getString(R.string.addtx_price_dearer, change.percent, previous)
    } else {
        context.getString(R.string.addtx_price_cheaper, -change.percent, previous)
    }
}
