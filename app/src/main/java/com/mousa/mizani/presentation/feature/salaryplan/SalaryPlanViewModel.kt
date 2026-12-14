package com.mousa.mizani.presentation.feature.salaryplan

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mousa.mizani.R
import com.mousa.mizani.core.time.DateUtils
import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionSplit
import com.mousa.mizani.data.preferences.UserPreferences
import com.mousa.mizani.domain.calculator.BalanceCalculator
import com.mousa.mizani.domain.calculator.PeriodBounds
import com.mousa.mizani.domain.calculator.PeriodCalculator
import com.mousa.mizani.domain.calculator.PlannedReserve
import com.mousa.mizani.domain.calculator.ReserveSuggestionCalculator
import com.mousa.mizani.domain.calculator.ReserveSuggestions
import com.mousa.mizani.domain.calculator.SalaryPlanCalculator
import com.mousa.mizani.domain.calculator.SubcategoryKey
import com.mousa.mizani.domain.calculator.expenseBySubcategory
import com.mousa.mizani.domain.constants.HistoryPeriod
import com.mousa.mizani.domain.constants.isDept
import com.mousa.mizani.domain.constants.isLoan
import com.mousa.mizani.domain.repository.IBudgetRepository
import com.mousa.mizani.domain.repository.ICategoryRepository
import com.mousa.mizani.domain.repository.ISalaryPlanRepository
import com.mousa.mizani.domain.repository.ITransactionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Date
import javax.inject.Inject

/** Salary Plan (ADR-003): reserves per subcategory, kept apart from Category Budgets. */
@HiltViewModel
class SalaryPlanViewModel @Inject constructor(
    private val salaryPlanRepository: ISalaryPlanRepository,
    private val transactionRepository: ITransactionRepository,
    private val categoryRepository: ICategoryRepository,
    private val budgetRepository: IBudgetRepository,
    private val periodCalculator: PeriodCalculator,
    private val balanceCalculator: BalanceCalculator,
    private val userPreferences: UserPreferences,
    private val recurringRepository: com.mousa.mizani.domain.repository.IRecurringRepository
) : ViewModel() {

    private val _state = MutableStateFlow(SalaryPlanUiState())
    val state: StateFlow<SalaryPlanUiState> = _state.asStateFlow()

    /** Kept from the last load so editing and copying need no new queries. */
    private var suggestions = ReserveSuggestions(hasEnoughHistory = true, items = emptyList())
    private var spentThisPeriod: Map<SubcategoryKey, Double> = emptyMap()
    private var categoryMedians: Map<Long, Double> = emptyMap()
    private var savedPlan: List<PlannedReserve> = emptyList()
    private var period: PeriodBounds? = null
    private var excludedCategoryIds: Set<Long> = emptySet()
    private var skipped: Set<SubcategoryKey> = emptySet()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }
            try {
                loadPlan()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Loading the salary plan failed", e)
                _state.update { it.copy(isLoading = false, messageRes = R.string.salary_plan_load_failed) }
            }
        }
    }

    // Heavy work (all transactions, three periods) runs off the main thread so the screen stays smooth.
    private suspend fun loadPlan() = withContext(Dispatchers.Default) {
        val mode = userPreferences.monthMode.first()
        val current = periodCalculator.getBounds(HistoryPeriod.MONTH, Date(), mode)
        period = current
        skipped = SkippedReserves.forPeriod(userPreferences.salaryPlanSkipped.first(), current.start.time)

        val categories = categoryRepository.getAllCategoriesSnapshot()
        // Loan and Dept are planned in Loans and Debts, not here.
        excludedCategoryIds = categories.filter { it.isLoan() || it.isDept() }.map { it.id }.toSet()
        val splitsByTxn = transactionRepository.getAllSplitsSnapshot().groupBy { it.transactionId }
        val history = completePeriodTotals(current, mode, splitsByTxn)
        suggestions = ReserveSuggestionCalculator.suggest(history)
        categoryMedians = ReserveSuggestionCalculator.categoryMedians(history)
        spentThisPeriod = expenseBySubcategory(
            transactionRepository.getTransactionsBetweenDatesSnapshot(current.start, current.end),
            splitsByTxn,
            excludedCategoryIds
        )
        savedPlan = salaryPlanRepository.getPlan(current.start)
            .map { PlannedReserve(SubcategoryKey.of(it.categoryId, it.subCategoryName), it.amount) }

        val available = balanceCalculator.getAvailableBalance(AccountType.CASH) +
            balanceCalculator.getAvailableBalance(AccountType.BANK)
        val canCopy = savedPlan.isEmpty() && salaryPlanRepository.latestPlannedPeriodBefore(current.start) != null
        val income = balanceCalculator.buildMonthFinancialSummary(current.start, current.end).periodIncome
        val commitments = SalaryPlanCalculator.commitmentsDue(
            recurringRepository.getActiveRecurringTransactions().first(),
            current.end
        )

        _state.update {
            SalaryPlanUiState(
                isLoading = false,
                periodStart = current.start,
                periodEnd = current.end,
                isEditing = savedPlan.isEmpty(),
                hasEnoughHistory = suggestions.hasEnoughHistory,
                candidates = planCandidates(suggestions, savedPlan, spentThisPeriod, skipped),
                income = income,
                summary = SalaryPlanCalculator.summarize(
                    savedPlan, spentThisPeriod, available, commitments.sumOf { c -> c.amount }
                ),
                commitments = commitments,
                available = available,
                categoryNames = categories.associate { c -> c.id to c.name },
                categoryIcons = categories.associate { c -> c.id to c.icon },
                budgetOffers = offersFor(savedPlan, current),
                canCopyLastPlan = canCopy
            )
        }
    }

    /**
     * Spending per subcategory in each of the last complete periods, oldest first. A period only
     * counts when the user's records started before it, so a half-recorded first month does not
     * pull the suggestions down.
     */
    private suspend fun completePeriodTotals(
        current: PeriodBounds,
        mode: com.mousa.mizani.data.preferences.MonthMode,
        splitsByTxn: Map<Long, List<TransactionSplit>>
    ): List<Map<SubcategoryKey, Double>> {
        val all = transactionRepository.getAllTransactionsSnapshot()
        val firstRecord = all.minOfOrNull { it.date }?.let { DateUtils.getStartOfDay(it) } ?: return emptyList()
        val totals = mutableListOf<Map<SubcategoryKey, Double>>()
        var cursor = current
        repeat(ReserveSuggestionCalculator.PERIODS_NEEDED) {
            val previous = periodCalculator.getBounds(HistoryPeriod.MONTH, dayBefore(cursor.start), mode)
            if (previous.start.before(firstRecord)) return totals.reversed()
            val txns: List<Transaction> = all.filter { !it.date.before(previous.start) && !it.date.after(previous.end) }
            totals += expenseBySubcategory(txns, splitsByTxn, excludedCategoryIds)
            cursor = previous
        }
        return totals.reversed()
    }

    private suspend fun offersFor(plan: List<PlannedReserve>, bounds: PeriodBounds): List<BudgetOffer> {
        val budgets = budgetRepository.getBudgetsInPeriod(bounds.start, bounds.end).first()
            .associate { it.categoryId to it.amount }
        return budgetOffers(plan.map { it.key.categoryId }.toSet(), categoryMedians, budgets)
    }

    // ── Editing ────────────────────────────────────────────────────────────

    fun startEditing() = _state.update {
        it.copy(isEditing = true, candidates = planCandidates(suggestions, savedPlan, spentThisPeriod, skipped))
    }

    fun cancelEditing() = _state.update {
        if (savedPlan.isEmpty()) it else it.copy(isEditing = false)
    }

    fun toggle(key: SubcategoryKey) = updateCandidate(key) { it.copy(checked = !it.checked) }

    fun setAmount(key: SubcategoryKey, text: String) {
        val clean = text.filter { it.isDigit() || it == '.' || it == ',' }.take(MAX_AMOUNT_CHARS)
        updateCandidate(key) { it.copy(amountText = clean, checked = parseReserveAmount(clean) != null) }
    }

    private fun updateCandidate(key: SubcategoryKey, change: (PlanCandidate) -> PlanCandidate) =
        _state.update { s -> s.copy(candidates = s.candidates.map { if (it.key == key) change(it) else it }) }

    fun copyLastPlan() {
        val current = period ?: return
        viewModelScope.launch {
            try {
                val lastStart = salaryPlanRepository.latestPlannedPeriodBefore(current.start) ?: return@launch
                val last = salaryPlanRepository.getPlan(lastStart)
                    .map { PlannedReserve(SubcategoryKey.of(it.categoryId, it.subCategoryName), it.amount) }
                _state.update {
                    it.copy(isEditing = true, candidates = planCandidates(suggestions, last, spentThisPeriod, skipped))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Copying the last plan failed", e)
                _state.update { it.copy(messageRes = R.string.salary_plan_load_failed) }
            }
        }
    }

    fun save() = persist(
        _state.value.candidates
            .filter { it.checked }
            .mapNotNull { c -> parseReserveAmount(c.amountText)?.let { PlannedReserve(c.key, it) } },
        R.string.salary_plan_saved
    )

    fun removePlan() = persist(emptyList(), R.string.salary_plan_removed)

    /**
     * × on a row: leave it out for this salary only. A saved reserve is removed from the plan;
     * the next salary period suggests it again.
     */
    fun skip(key: SubcategoryKey) {
        val current = period ?: return
        skipped = skipped + key
        _state.update { s -> s.copy(candidates = s.candidates.filterNot { it.key == key }) }
        viewModelScope.launch {
            try {
                val stored = userPreferences.salaryPlanSkipped.first()
                userPreferences.setSalaryPlanSkipped(SkippedReserves.add(stored, current.start.time, key))
                if (savedPlan.any { it.key == key }) {
                    salaryPlanRepository.savePlan(current.start, savedPlan.filterNot { it.key == key })
                    loadPlan()
                }
                _state.update { it.copy(messageRes = R.string.salary_plan_skipped) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Skipping a salary plan row failed", e)
                _state.update { it.copy(messageRes = R.string.salary_plan_save_failed) }
            }
        }
    }

    private fun persist(plan: List<PlannedReserve>, successMessage: Int) {
        val current = period ?: return
        viewModelScope.launch {
            try {
                salaryPlanRepository.savePlan(current.start, plan)
                loadPlan()
                _state.update { it.copy(messageRes = successMessage) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Saving the salary plan failed", e)
                _state.update { it.copy(messageRes = R.string.salary_plan_save_failed) }
            }
        }
    }

    // ── Category budgets (separate feature; only changed when the user taps Set) ──

    fun applyBudget(offer: BudgetOffer) {
        val current = period ?: return
        viewModelScope.launch {
            try {
                budgetRepository.upsertBudget(offer.categoryId, offer.median, current.start, current.end)
                _state.update {
                    it.copy(
                        budgetOffers = it.budgetOffers.filterNot { o -> o.categoryId == offer.categoryId },
                        messageRes = R.string.salary_plan_budget_updated
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Updating the category budget failed", e)
                _state.update { it.copy(messageRes = R.string.salary_plan_save_failed) }
            }
        }
    }

    fun messageShown() = _state.update { it.copy(messageRes = null) }

    private fun dayBefore(date: Date): Date = Calendar.getInstance().apply {
        time = DateUtils.getStartOfDay(date)
        add(Calendar.DAY_OF_MONTH, -1)
    }.time

    private companion object {
        const val TAG = "SalaryPlanViewModel"
        const val MAX_AMOUNT_CHARS = 10
    }
}
