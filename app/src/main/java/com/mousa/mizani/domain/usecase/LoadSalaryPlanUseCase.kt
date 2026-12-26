package com.mousa.mizani.domain.usecase

import com.mousa.mizani.core.time.DateUtils
import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.Category
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionSplit
import com.mousa.mizani.data.preferences.MonthMode
import com.mousa.mizani.data.preferences.UserPreferences
import com.mousa.mizani.domain.calculator.BalanceCalculator
import com.mousa.mizani.domain.calculator.FixedCostCalculator
import com.mousa.mizani.domain.calculator.PeriodBounds
import com.mousa.mizani.domain.calculator.PeriodCalculator
import com.mousa.mizani.domain.calculator.PlannedReserve
import com.mousa.mizani.domain.calculator.ReserveSuggestionCalculator
import com.mousa.mizani.domain.calculator.ReserveSuggestions
import com.mousa.mizani.domain.calculator.SalaryPlanCalculator
import com.mousa.mizani.domain.calculator.SalaryPlanRows
import com.mousa.mizani.domain.calculator.SalaryPlanSummary
import com.mousa.mizani.domain.calculator.SkippedReserves
import com.mousa.mizani.domain.calculator.SubcategoryKey
import com.mousa.mizani.domain.calculator.expenseBySubcategory
import com.mousa.mizani.domain.constants.HistoryPeriod
import com.mousa.mizani.domain.constants.isDept
import com.mousa.mizani.domain.constants.isLoan
import com.mousa.mizani.domain.repository.ICategoryRepository
import com.mousa.mizani.domain.repository.ILoanRepository
import com.mousa.mizani.domain.repository.IRecurringRepository
import com.mousa.mizani.domain.repository.ISalaryPlanRepository
import com.mousa.mizani.domain.repository.ITransactionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Date
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/** This salary's plan with everything the plan screen and the Overview card show. */
data class SalaryPlan(
    val period: PeriodBounds,
    val daysLeft: Int,
    val suggestions: ReserveSuggestions,
    /** A budget per category from its regular costs (ADR-007). */
    val budgetAmounts: Map<Long, Double>,
    val reserves: List<PlannedReserve>,
    /** The user changed this salary's amounts; false while the suggested plan is used. */
    val isCustomized: Boolean,
    val summary: SalaryPlanSummary,
    /** Income before loans are taken off, since the plan lists the loans itself. */
    val income: Double,
    val categories: List<Category>
) {
    val freePerDay: Double get() = SalaryPlanCalculator.freePerDay(summary.free, daysLeft)
}

class LoadSalaryPlanUseCase @Inject constructor(
    private val salaryPlanRepository: ISalaryPlanRepository,
    private val transactionRepository: ITransactionRepository,
    private val categoryRepository: ICategoryRepository,
    private val loanRepository: ILoanRepository,
    private val recurringRepository: IRecurringRepository,
    private val periodCalculator: PeriodCalculator,
    private val balanceCalculator: BalanceCalculator,
    private val userPreferences: UserPreferences
) {
    // All transactions over three periods: off the main thread so the screens stay smooth.
    suspend operator fun invoke(now: Date = Date()): SalaryPlan = withContext(Dispatchers.Default) {
        val mode = userPreferences.monthMode.first()
        val period = periodCalculator.getBounds(HistoryPeriod.MONTH, now, mode)
        val categories = categoryRepository.getAllCategoriesSnapshot()
        // Loans are planned as fixed costs; debts are handled in Debts.
        val excluded = categories.filter { it.isLoan() || it.isDept() }.map { it.id }.toSet()
        val splits = transactionRepository.getAllSplitsSnapshot().groupBy { it.transactionId }
        val transactions = transactionRepository.getTransactionsBetweenDatesSnapshot(period.start, period.end)

        val history = completePeriodTotals(period, mode, splits, excluded)
        val suggestions = ReserveSuggestionCalculator.suggest(history)
        val saved = salaryPlanRepository.getPlan(period.start)
            .map { PlannedReserve(SubcategoryKey.of(it.categoryId, it.subCategoryName), it.amount) }
        val skipped = SkippedReserves.forPeriod(userPreferences.salaryPlanSkipped.first(), period.start.time)
        val reserves = SalaryPlanRows.effective(suggestions, saved, skipped)

        val month = balanceCalculator.buildMonthFinancialSummary(period.start, period.end)
        val loans = FixedCostCalculator.loans(
            loanRepository.getMonthlyLoanItems(periodCalculator.getMonthKey(now, mode)),
            month.paidLoans
        )
        val recurring = FixedCostCalculator.recurring(
            recurringRepository.getActiveRecurringTransactions().first(),
            transactions,
            period.end
        )
        val available = balanceCalculator.getAvailableBalance(AccountType.CASH) +
            balanceCalculator.getAvailableBalance(AccountType.BANK)

        SalaryPlan(
            period = period,
            daysLeft = (TimeUnit.MILLISECONDS.toDays(period.end.time - now.time) + 1).toInt().coerceAtLeast(1),
            suggestions = suggestions,
            budgetAmounts = ReserveSuggestionCalculator.budgetAmounts(suggestions),
            reserves = reserves,
            isCustomized = saved.isNotEmpty() || skipped.isNotEmpty(),
            summary = SalaryPlanCalculator.summarize(
                reserves, expenseBySubcategory(transactions, splits, excluded), available, loans + recurring
            ),
            income = month.grossIncome,
            categories = categories
        )
    }

    /**
     * Spending per subcategory in each of the last complete periods, oldest first. A period only
     * counts when the user's records started before it, so a half-recorded first month does not
     * pull the suggestions down.
     */
    private suspend fun completePeriodTotals(
        current: PeriodBounds,
        mode: MonthMode,
        splitsByTxn: Map<Long, List<TransactionSplit>>,
        excludedCategoryIds: Set<Long>
    ): List<Map<SubcategoryKey, Double>> {
        val all = transactionRepository.getAllTransactionsSnapshot()
        val firstRecord = all.minOfOrNull { it.date }?.let { DateUtils.getStartOfDay(it) } ?: return emptyList()
        val totals = mutableListOf<Map<SubcategoryKey, Double>>()
        var cursor = current
        repeat(ReserveSuggestionCalculator.MAX_PERIODS) {
            val previous = periodCalculator.getBounds(HistoryPeriod.MONTH, dayBefore(cursor.start), mode)
            if (previous.start.before(firstRecord)) return totals.reversed()
            val txns: List<Transaction> = all.filter { !it.date.before(previous.start) && !it.date.after(previous.end) }
            totals += expenseBySubcategory(txns, splitsByTxn, excludedCategoryIds)
            cursor = previous
        }
        return totals.reversed()
    }

    private fun dayBefore(date: Date): Date = Calendar.getInstance().apply {
        time = DateUtils.getStartOfDay(date)
        add(Calendar.DAY_OF_MONTH, -1)
    }.time
}
