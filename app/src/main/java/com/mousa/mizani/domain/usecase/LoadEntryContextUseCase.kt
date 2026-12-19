package com.mousa.mizani.domain.usecase

import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.domain.calculator.EntryUse
import com.mousa.mizani.domain.calculator.ReserveProgress
import com.mousa.mizani.domain.repository.ITransactionRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Date
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import android.util.Log

/** What the Add screen learns from: recent entries, and this salary's plan rows. */
data class EntryContext(
    val history: List<EntryUse> = emptyList(),
    val planRows: List<ReserveProgress> = emptyList()
)

class LoadEntryContextUseCase @Inject constructor(
    private val transactionRepository: ITransactionRepository,
    private val loadSalaryPlan: LoadSalaryPlanUseCase
) {
    suspend operator fun invoke(now: Date = Date()): EntryContext = withContext(Dispatchers.Default) {
        val since = Date(now.time - TimeUnit.DAYS.toMillis(HISTORY_DAYS))
        val history = toEntryUses(transactionRepository.getTransactionsBetweenDatesSnapshot(since, now))
        EntryContext(history = history, planRows = planRows(now))
    }

    /** The plan is only for the after-save line, so a failure leaves it out rather than the screen. */
    private suspend fun planRows(now: Date): List<ReserveProgress> = try {
        loadSalaryPlan(now).summary.rows
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Salary Plan not loaded for the Add screen", e)
        emptyList()
    }

    companion object {
        private const val TAG = "LoadEntryContext"
        private const val HISTORY_DAYS = 90L

        fun toEntryUses(transactions: List<Transaction>, zone: TimeZone = TimeZone.getDefault()): List<EntryUse> {
            val calendar = Calendar.getInstance(zone)
            return transactions
                .filter { it.type == TransactionType.EXPENSE || it.type == TransactionType.INCOME }
                .mapNotNull { txn ->
                    val categoryId = txn.categoryId ?: return@mapNotNull null
                    calendar.time = txn.date
                    EntryUse(
                        categoryId = categoryId,
                        subName = txn.subDescription?.takeIf { it.isNotBlank() },
                        hour = calendar.get(Calendar.HOUR_OF_DAY),
                        weekday = calendar.get(Calendar.DAY_OF_WEEK)
                    )
                }
        }
    }
}
