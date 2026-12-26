package com.mousa.mizani.presentation.feature.add_transaction

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import com.mousa.mizani.R
import com.mousa.mizani.core.security.BiometricAuthManager
import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.RecurringTransaction
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.domain.calculator.LeftoverChoice
import com.mousa.mizani.domain.calculator.SalaryLeftover
import com.mousa.mizani.domain.calculator.SaveNote
import com.mousa.mizani.domain.calculator.dayOfMonthOf
import com.mousa.mizani.domain.calculator.exceedsBalance
import com.mousa.mizani.domain.calculator.nextDueDateAfter
import com.mousa.mizani.presentation.feature.add_transaction.components.DueSalaryDialog
import com.mousa.mizani.presentation.feature.add_transaction.components.InsufficientBalanceDialog
import com.mousa.mizani.presentation.feature.add_transaction.components.SalaryReminderDialog
import com.mousa.mizani.presentation.feature.add_transaction.components.StartNewSalaryDialog
import com.mousa.mizani.presentation.feature.add_transaction.components.StrictInsufficientDialog
import com.mousa.mizani.presentation.feature.add_transaction.components.accountLabel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import kotlin.coroutines.resume

/** The question the save is waiting on, if any. */
internal sealed interface SaveQuestion {
    /** Wallet and vault can never go below zero. */
    data class StrictInsufficient(val amount: Double) : SaveQuestion

    /** Bank or cash would go below zero: allow it or cancel. */
    data class Insufficient(val transaction: Transaction, val addAnother: Boolean) : SaveQuestion

    /** A hand-typed salary while the recurring [item] is due: that salary, or a different one? */
    data class DueSalary(
        val transaction: Transaction,
        val addAnother: Boolean,
        val item: RecurringTransaction
    ) : SaveQuestion

    /** A salary in salary-month mode: start a new salary month or record plain income. */
    data class StartNewSalary(val transaction: Transaction, val addAnother: Boolean) : SaveQuestion

    /** After a new salary: offer a monthly reminder for it. */
    data class SalaryReminder(val transaction: Transaction, val addAnother: Boolean) : SaveQuestion
}

/**
 * The steps of saving the form: balance checks, the vault's fingerprint, the salary month
 * question, the recurring template, then the result line and leaving (or a fresh form).
 */
@Stable
internal class AddTransactionSaveFlow(
    private val viewModel: AddEditTransactionViewModel,
    private val local: AddFormLocalState,
    private val activityContext: Context,
    private val onSaved: (note: SaveNote?, addAnother: Boolean, categoryName: String?) -> Unit,
    private val onHaptic: () -> Unit
) {
    var question by mutableStateOf<SaveQuestion?>(null)
        private set

    /** The due salary the user said this entry is. Forgotten when the form is saved again. */
    private var matchedItem: RecurringTransaction? = null

    fun dismissQuestion() {
        question = null
    }

    suspend fun previousPeriodSaved(salary: Transaction): Double = viewModel.getPreviousPeriodSavedAmount(salary.date)

    suspend fun save(addAnother: Boolean) {
        matchedItem = null
        syncAmountFromSplits()
        val transaction = viewModel.buildTransaction() ?: return
        saveNewSubcategoryIfAsked(transaction)
        if (transaction.type == TransactionType.EXPENSE && stopsOnBalance(transaction, addAnother)) return
        if (!confirmVaultSpending(transaction)) return
        val dueSalary = viewModel.dueSalaryFor(transaction)
        if (dueSalary != null) {
            question = SaveQuestion.DueSalary(transaction, addAnother, dueSalary)
            return
        }
        askForNewMonthOrSave(transaction, addAnother)
    }

    suspend fun answerDueSalary(question: SaveQuestion.DueSalary, isSame: Boolean) {
        this.question = null
        matchedItem = question.item.takeIf { isSame }
        askForNewMonthOrSave(question.transaction, question.addAnother)
    }

    private suspend fun askForNewMonthOrSave(transaction: Transaction, addAnother: Boolean) {
        if (asksForNewSalaryMonth(transaction, addAnother)) return
        onHaptic()
        saveAndFinish(transaction, addAnother)
    }

    suspend fun allowNegative(question: SaveQuestion.Insufficient) {
        this.question = null
        saveAndFinish(question.transaction.copy(allowNegativeBalance = true), question.addAnother)
    }

    suspend fun justIncome(question: SaveQuestion.StartNewSalary) {
        this.question = null
        saveAndFinish(question.transaction, question.addAnother)
    }

    suspend fun startNewSalary(question: SaveQuestion.StartNewSalary, choice: LeftoverChoice, saved: Double) {
        val leftover = SalaryLeftover.plan(choice, saved, question.transaction.date)
        val transaction = question.transaction.copy(startsNewPeriod = true, carriedForwardBalance = leftover.carriedForward)
        val result = viewModel.saveTransaction(transaction, matchedItem)
        // Only a newly saved salary moves money; an already handled form does not.
        if (result is SaveTransactionResult.Saved) leftover.move?.let { viewModel.recordLeftoverMove(it) }
        if (result == SaveTransactionResult.Ignored || result == SaveTransactionResult.Failed) {
            this.question = null
            return
        }
        val isNewSalary = result != SaveTransactionResult.AlreadyHandled
        if (isNewSalary && matchedItem == null && viewModel.offersSalaryReminder()) {
            this.question = SaveQuestion.SalaryReminder(transaction, question.addAnother)
        } else {
            this.question = null
            finish(feedback = null, question.addAnother, categoryName(transaction))
        }
    }

    suspend fun answerSalaryReminder(question: SaveQuestion.SalaryReminder, wantsReminder: Boolean) {
        this.question = null
        val transaction = question.transaction
        if (wantsReminder) {
            viewModel.createSalaryReminder(transaction.amount, transaction.accountType, dayOfMonthOf(transaction.date))
        }
        finish(feedback = null, question.addAnother, categoryName(transaction))
    }

    /** In split mode with no total typed, the splits' total becomes the amount. */
    private fun syncAmountFromSplits() {
        val state = viewModel.uiState.value
        if (state.isSplitMode && state.amount.toDoubleOrNull() == null) {
            val total = TransactionFormMapper.splitsTotal(state)
            if (total > 0.0) viewModel.updateAmount(String.format(Locale.US, "%.3f", total))
        }
    }

    private suspend fun saveNewSubcategoryIfAsked(transaction: Transaction) {
        val state = viewModel.uiState.value
        val name = state.subDescription.trim()
        val categoryId = transaction.categoryId ?: return
        if (!state.isSplitMode && local.saveSubcategoryAsNew && name.isNotBlank()) {
            viewModel.saveSubCategory(categoryId, name)
        }
    }

    /** True when the account cannot cover the expense, after asking the right question. */
    private suspend fun stopsOnBalance(transaction: Transaction, addAnother: Boolean): Boolean {
        val balance = viewModel.getAvailableBalanceForAccount(transaction.accountType, viewModel.uiState.value.editingTransactionId)
        if (!exceedsBalance(transaction.amount, balance)) return false
        question = if (transaction.accountType in STRICT_ACCOUNTS) {
            SaveQuestion.StrictInsufficient(transaction.amount)
        } else {
            SaveQuestion.Insufficient(transaction, addAnother)
        }
        return true
    }

    /** Spending from the vault needs the fingerprint; everything else passes. */
    private suspend fun confirmVaultSpending(transaction: Transaction): Boolean {
        val isVaultExpense = transaction.accountType == AccountType.DEPOSIT && transaction.type == TransactionType.EXPENSE
        val activity = activityContext as? FragmentActivity
        if (!isVaultExpense || activity == null) return true
        return suspendCancellableCoroutine { continuation ->
            BiometricAuthManager(activity.applicationContext).authenticate(
                activity = activity,
                title = activity.getString(R.string.vault_biometric_confirm_title),
                subtitle = activity.getString(R.string.vault_biometric_confirm_sub),
                onSuccess = { if (continuation.isActive) continuation.resume(true) },
                onError = { if (continuation.isActive) continuation.resume(false) },
                onFailedAttempt = { /* The prompt stays open for another try. */ }
            )
        }
    }

    private suspend fun asksForNewSalaryMonth(transaction: Transaction, addAnother: Boolean): Boolean {
        if (!viewModel.asksForNewSalaryMonth(transaction)) return false
        question = SaveQuestion.StartNewSalary(transaction, addAnother)
        return true
    }

    private suspend fun saveAndFinish(transaction: Transaction, addAnother: Boolean) {
        // Measured before saving: the plan and budget then still exclude this expense.
        val feedback = viewModel.feedbackFor(transaction)
        val readsReceipt = local.readReceiptPrices && viewModel.uiState.value.receiptImagePath != null
        val result = viewModel.saveTransaction(transaction, matchedItem)
        // Ignored: another tap is handling the form. Failed: nothing saved, the form stays.
        if (result == SaveTransactionResult.Ignored || result == SaveTransactionResult.Failed) return
        val wasRecurringForm = viewModel.uiState.value.pendingRecurringId != null
        if (result is SaveTransactionResult.Saved && !wasRecurringForm && matchedItem == null && local.makeRecurring) {
            createRecurringTemplate(transaction)
        }
        val keepsForm = addAnother && result is SaveTransactionResult.Saved && !wasRecurringForm
        val receiptOf = (result as? SaveTransactionResult.Saved)?.id?.takeIf { readsReceipt }
        finish(feedback.takeIf { result is SaveTransactionResult.Saved }, keepsForm, categoryName(transaction), receiptOf)
    }

    private suspend fun createRecurringTemplate(transaction: Transaction) {
        val anchorDay = dayOfMonthOf(transaction.date)
        viewModel.createRecurringTemplate(
            amount = transaction.amount,
            description = transaction.description,
            type = transaction.type,
            categoryId = transaction.categoryId,
            accountType = transaction.accountType,
            frequency = local.recurrence,
            nextDueDate = nextDueDateAfter(transaction.date, local.recurrence, anchorDay),
            anchorDay = anchorDay
        )
    }

    private suspend fun finish(feedback: SaveNote?, addAnother: Boolean, categoryName: String?, receiptOf: Long? = null) {
        onSaved(feedback, addAnother, categoryName)
        local.saveSubcategoryAsNew = false
        local.makeRecurring = false
        local.readReceiptPrices = false
        if (addAnother) viewModel.prepareNextEntry() else viewModel.resetForm()
        when {
            receiptOf != null -> viewModel.emitReadReceipt(receiptOf, leavesForm = !addAnother)
            !addAnother -> viewModel.emitNavigateHistory()
        }
    }

    private fun categoryName(transaction: Transaction): String? =
        viewModel.uiState.value.selectedCategory?.takeIf { it.id == transaction.categoryId }?.name
}

/** Accounts whose spending can never go below zero. */
internal val STRICT_ACCOUNTS = setOf(AccountType.WALLET, AccountType.DEPOSIT)

/** Shows whichever question [flow] is waiting on. */
@Composable
internal fun SaveFlowDialogs(flow: AddTransactionSaveFlow, state: AddEditTransactionUiState, available: Double?) {
    val scope = rememberCoroutineScope()
    when (val question = flow.question) {
        null -> Unit
        is SaveQuestion.StrictInsufficient -> StrictInsufficientDialog(
            accountName = accountLabel(state.accountType),
            available = available ?: 0.0,
            amount = question.amount,
            onDismiss = flow::dismissQuestion
        )
        is SaveQuestion.Insufficient -> InsufficientBalanceDialog(
            accountName = accountLabel(question.transaction.accountType),
            available = available ?: 0.0,
            onAllowNegative = { scope.launch { flow.allowNegative(question) } },
            onDismiss = flow::dismissQuestion
        )
        is SaveQuestion.DueSalary -> DueSalaryDialog(
            item = question.item,
            onSame = { scope.launch { flow.answerDueSalary(question, isSame = true) } },
            onDifferent = { scope.launch { flow.answerDueSalary(question, isSame = false) } },
            onDismiss = flow::dismissQuestion
        )
        is SaveQuestion.StartNewSalary -> NewSalaryQuestion(flow, question, scope)
        is SaveQuestion.SalaryReminder -> SalaryReminderDialog(
            dayOfMonth = dayOfMonthOf(question.transaction.date),
            onYes = { scope.launch { flow.answerSalaryReminder(question, wantsReminder = true) } },
            onNo = { scope.launch { flow.answerSalaryReminder(question, wantsReminder = false) } }
        )
    }
}

/**
 * [scope] must outlive this dialog: an answer closes it before the save ends, and a scope
 * remembered here would be cancelled then, leaving the entry saved but its form still open.
 */
@Composable
private fun NewSalaryQuestion(
    flow: AddTransactionSaveFlow,
    question: SaveQuestion.StartNewSalary,
    scope: CoroutineScope
) {
    var previousSaved by remember { mutableStateOf<Double?>(null) }
    var choice by remember { mutableStateOf(LeftoverChoice.CARRY) }
    LaunchedEffect(question) {
        previousSaved = flow.previousPeriodSaved(question.transaction)
    }
    StartNewSalaryDialog(
        salaryDate = question.transaction.date,
        previousPeriodSaved = previousSaved,
        choice = choice,
        onChoiceChange = { choice = it },
        onStartNew = { scope.launch { flow.startNewSalary(question, choice, previousSaved ?: 0.0) } },
        onJustIncome = { scope.launch { flow.justIncome(question) } },
        onDismiss = flow::dismissQuestion
    )
}
