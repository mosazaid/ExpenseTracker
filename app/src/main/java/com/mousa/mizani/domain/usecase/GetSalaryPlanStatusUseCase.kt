package com.mousa.mizani.domain.usecase

import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.preferences.UserPreferences
import com.mousa.mizani.domain.calculator.BalanceCalculator
import com.mousa.mizani.domain.calculator.PeriodCalculator
import com.mousa.mizani.domain.calculator.PlannedReserve
import com.mousa.mizani.domain.calculator.SalaryPlanCalculator
import com.mousa.mizani.domain.calculator.SalaryPlanSummary
import com.mousa.mizani.domain.calculator.SubcategoryKey
import com.mousa.mizani.domain.calculator.expenseBySubcategory
import com.mousa.mizani.domain.constants.HistoryPeriod
import com.mousa.mizani.domain.constants.isDept
import com.mousa.mizani.domain.constants.isLoan
import com.mousa.mizani.domain.repository.ICategoryRepository
import com.mousa.mizani.domain.repository.ISalaryPlanRepository
import com.mousa.mizani.domain.repository.ITransactionRepository
import kotlinx.coroutines.flow.first
import java.util.Date
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/** The current period's plan in numbers, for the Overview card. [summary] is null with no plan. */
data class SalaryPlanStatus(
    val summary: SalaryPlanSummary?,
    val daysLeft: Int
) {
    val freePerDay: Double
        get() = summary?.let { SalaryPlanCalculator.freePerDay(it.trulyFree, daysLeft) } ?: 0.0
}

class GetSalaryPlanStatusUseCase @Inject constructor(
    private val salaryPlanRepository: ISalaryPlanRepository,
    private val transactionRepository: ITransactionRepository,
    private val categoryRepository: ICategoryRepository,
    private val periodCalculator: PeriodCalculator,
    private val balanceCalculator: BalanceCalculator,
    private val userPreferences: UserPreferences,
    private val recurringRepository: com.mousa.mizani.domain.repository.IRecurringRepository
) {
    suspend operator fun invoke(now: Date = Date()): SalaryPlanStatus {
        val mode = userPreferences.monthMode.first()
        val period = periodCalculator.getBounds(HistoryPeriod.MONTH, now, mode)
        val daysLeft = (TimeUnit.MILLISECONDS.toDays(period.end.time - now.time) + 1).toInt().coerceAtLeast(1)
        val plan = salaryPlanRepository.getPlan(period.start)
        if (plan.isEmpty()) return SalaryPlanStatus(summary = null, daysLeft = daysLeft)

        val excluded = categoryRepository.getAllCategoriesSnapshot()
            .filter { it.isLoan() || it.isDept() }.map { it.id }.toSet()
        val transactions = transactionRepository.getTransactionsBetweenDatesSnapshot(period.start, period.end)
        val transactionIds = transactions.map { it.id }.toSet()
        val splits = transactionRepository.getAllSplitsSnapshot()
            .filter { it.transactionId in transactionIds }
            .groupBy { it.transactionId }
        val spent = expenseBySubcategory(transactions, splits, excluded)
        val available = balanceCalculator.getAvailableBalance(AccountType.CASH) +
            balanceCalculator.getAvailableBalance(AccountType.BANK)
        val reserves = plan.map { PlannedReserve(SubcategoryKey.of(it.categoryId, it.subCategoryName), it.amount) }
        val commitments = SalaryPlanCalculator.commitmentsDue(
            recurringRepository.getActiveRecurringTransactions().first(),
            period.end
        ).sumOf { it.amount }
        val summary = SalaryPlanCalculator.summarize(reserves, spent, available, commitments)
        return SalaryPlanStatus(summary, daysLeft)
    }
}
