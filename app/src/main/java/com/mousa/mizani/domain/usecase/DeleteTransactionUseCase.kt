package com.mousa.mizani.domain.usecase

import com.mousa.mizani.core.time.DateUtils
import com.mousa.mizani.data.database.entities.RecurringTransaction
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.domain.calculator.movedBack
import com.mousa.mizani.domain.repository.IRecurringRepository
import com.mousa.mizani.domain.repository.ITransactionRepository
import com.mousa.mizani.domain.repository.TransactionRunner
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** The Debts screen counts a debt as repaid within this amount. */
private const val DEBT_PAID_TOLERANCE = 0.001

/**
 * Deletes an entry and undoes what saving it changed elsewhere (fixes of 2026-12-26):
 * - recorded from a recurring item: its period becomes due again. Saving moved the item on by one
 *   period, so without this the reminder would never come back.
 * - a repayment that settled a debt: the debt becomes outstanding again.
 */
class DeleteTransactionUseCase @Inject constructor(
    private val transactionRepository: ITransactionRepository,
    private val recurringRepository: IRecurringRepository,
    private val scheduleLock: RecurringScheduleLock,
    private val transactionRunner: TransactionRunner
) {
    suspend operator fun invoke(transaction: Transaction) = scheduleLock.withLock {
        // Read before the database transaction: a flow must not be collected inside one.
        val reopened = itemToReopen(transaction)
        val unsettledDebtId = debtToReopen(transaction)
        withContext(NonCancellable) {
            transactionRunner.run {
                reopened?.let { recurringRepository.updateRecurring(it.movedBack()) }
                unsettledDebtId?.let { transactionRepository.setDebtSettled(it, false) }
                // Last, because it also removes the receipt photo, which a rollback cannot restore.
                transactionRepository.deleteTransaction(transaction)
            }
        }
    }

    /**
     * The item whose last period [transaction] recorded. Null for an automatic item, which would
     * add the entry right back, and when a later day's entry shows the schedule has moved past it.
     */
    private suspend fun itemToReopen(transaction: Transaction): RecurringTransaction? {
        val item = transaction.recurringId?.let { recurringRepository.getRecurringById(it) }
        if (item == null || item.autoAdd) return null
        val endOfDay = DateUtils.getEndOfDay(transaction.date)
        val hasLaterEntry = transactionRepository
            .getTransactionsForRecurringFlow(item.id, item.description, item.type)
            .first()
            .any { it.recurringId == item.id && it.id != transaction.id && it.date.after(endOfDay) }
        return item.takeUnless { hasLaterEntry }
    }

    /** The debt that is fully repaid only with [repayment]. Null for one forgiven before that. */
    private suspend fun debtToReopen(repayment: Transaction): Long? {
        val debt = repayment.linkedExpenseId?.let { transactionRepository.getTransactionById(it) }
        if (debt == null || !debt.isDebtSettled) return null
        val repaid = transactionRepository.getTotalReimbursedAmountForExpense(debt.id)
        val needed = debt.amount - DEBT_PAID_TOLERANCE
        return debt.id.takeIf { repaid >= needed && repaid - repayment.amount < needed }
    }
}
