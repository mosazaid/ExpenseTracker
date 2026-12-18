package com.mousa.mizani.presentation.feature.salaryplan

import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mousa.mizani.R
import com.mousa.mizani.data.preferences.UserPreferences
import com.mousa.mizani.domain.calculator.PlannedReserve
import com.mousa.mizani.domain.calculator.SalaryPlanRows
import com.mousa.mizani.domain.calculator.SkippedReserves
import com.mousa.mizani.domain.calculator.SubcategoryKey
import com.mousa.mizani.domain.repository.IBudgetRepository
import com.mousa.mizani.domain.repository.ISalaryPlanRepository
import com.mousa.mizani.domain.repository.budgetFor
import com.mousa.mizani.domain.usecase.LoadSalaryPlanUseCase
import com.mousa.mizani.domain.usecase.SalaryPlan
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

/** Salary Plan (ADR-003, ADR-006): the plan is ready on opening; only changes are saved. */
@HiltViewModel
class SalaryPlanViewModel @Inject constructor(
    private val loadSalaryPlan: LoadSalaryPlanUseCase,
    private val salaryPlanRepository: ISalaryPlanRepository,
    private val budgetRepository: IBudgetRepository,
    private val userPreferences: UserPreferences
) : ViewModel() {

    private val _state = MutableStateFlow(SalaryPlanUiState())
    val state: StateFlow<SalaryPlanUiState> = _state.asStateFlow()

    /** Changes run one after another, each on the plan the last one left. */
    private val planLock = Mutex()

    /** Called whenever the screen is shown, so a loan paid elsewhere is up to date here. */
    fun load() = launchSafely(R.string.salary_plan_load_failed) {
        planLock.withLock { reload() }
    }

    private suspend fun reload() {
        val plan = loadSalaryPlan()
        val offers = offersFor(plan)
        val canCopy = !plan.isCustomized &&
            salaryPlanRepository.latestPlannedPeriodBefore(plan.period.start) != null
        _state.update { it.copy(isLoading = false, plan = plan, budgetOffers = offers, canCopyLastPlan = canCopy) }
    }

    private suspend fun offersFor(plan: SalaryPlan): List<BudgetOffer> {
        val categoryIds = plan.reserves.map { it.key.categoryId }.toSet()
        val budgets = categoryIds.mapNotNull { id ->
            budgetRepository.budgetFor(id, plan.period.start, plan.period.end)?.let { id to it.amount }
        }.toMap()
        return budgetOffers(categoryIds, plan.budgetAmounts, budgets)
    }

    // ── Changing the plan ──────────────────────────────────────────────────

    /** Sets a row's amount (a subcategory, or a category's general amount). */
    fun setAmount(key: SubcategoryKey, amount: Double) = change(R.string.salary_plan_saved) { plan ->
        save(plan, SalaryPlanRows.withAmount(plan.reserves, key, amount))
    }

    /** Adds back a cost that was left out, taking its amount from its category's general amount first. */
    fun addBack(key: SubcategoryKey, amount: Double) = change(R.string.salary_plan_saved) { plan ->
        save(plan, SalaryPlanRows.addSubcategory(plan.reserves, key, amount))
        updateSkipped { SkippedReserves.remove(it, plan.period.start.time, key) }
    }

    /**
     * × on a row, for this salary only (each salary has its own plan). A subcategory's money stays
     * in its category's general amount; × on the general amount takes that money out.
     */
    fun skip(key: SubcategoryKey) = change(
        if (key.isCategoryWide) R.string.salary_plan_skipped else R.string.salary_plan_moved_to_general
    ) { plan ->
        val rows = if (key.isCategoryWide) {
            SalaryPlanRows.withCategoryTotal(plan.reserves, key.categoryId, SalaryPlanRows.subcategoryTotal(plan.reserves, key.categoryId))
        } else {
            SalaryPlanRows.removeSubcategory(plan.reserves, key)
        }
        rows?.let { save(plan, if (it.none { row -> row.key.categoryId == key.categoryId }) SalaryPlanRows.removeCategory(it, key.categoryId) else it) }
    }

    /** × on a category: the whole category leaves this salary's plan. */
    fun removeCategory(categoryId: Long) = change(R.string.salary_plan_skipped) { plan ->
        save(plan, SalaryPlanRows.removeCategory(plan.reserves, categoryId))
    }

    /** A category's total; ignored below what its subcategories hold (the dialog does not allow it). */
    fun setCategoryTotal(categoryId: Long, total: Double) = change(R.string.salary_plan_saved) { plan ->
        SalaryPlanRows.withCategoryTotal(plan.reserves, categoryId, total)?.let { save(plan, it) }
    }

    private suspend fun save(plan: SalaryPlan, rows: List<PlannedReserve>) =
        salaryPlanRepository.savePlan(plan.period.start, rows)

    /** Back to the suggested plan: drops this salary's own amounts and skips. */
    fun reset() = change(R.string.salary_plan_reset_done) { plan ->
        salaryPlanRepository.savePlan(plan.period.start, emptyList())
        updateSkipped { emptySet() }
    }

    fun copyLastPlan() = change(R.string.salary_plan_saved) { plan ->
        salaryPlanRepository.latestPlannedPeriodBefore(plan.period.start)?.let { lastStart ->
            val last = salaryPlanRepository.getPlan(lastStart)
                .map { PlannedReserve(SubcategoryKey.of(it.categoryId, it.subCategoryName), it.amount) }
            salaryPlanRepository.savePlan(plan.period.start, last)
        }
    }

    private suspend fun updateSkipped(transform: (Set<String>) -> Set<String>) =
        userPreferences.setSalaryPlanSkipped(transform(userPreferences.salaryPlanSkipped.first()))

    private fun change(@StringRes doneMessage: Int, action: suspend (SalaryPlan) -> Unit) =
        launchSafely(R.string.salary_plan_save_failed) {
            planLock.withLock {
                val plan = _state.value.plan ?: return@withLock
                action(plan)
                reload()
                _state.update { it.copy(messageRes = doneMessage) }
            }
        }

    // ── Category budgets (separate feature; only changed when the user taps Set) ──

    fun applyBudget(offer: BudgetOffer) = change(R.string.salary_plan_budget_updated) { plan ->
        budgetRepository.upsertBudget(offer.categoryId, offer.median, plan.period.start, plan.period.end)
    }

    fun messageShown() = _state.update { it.copy(messageRes = null) }

    private fun launchSafely(@StringRes failedMessage: Int, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Salary plan action failed", e)
                _state.update { it.copy(isLoading = false, messageRes = failedMessage) }
            }
        }
    }

    private companion object {
        const val TAG = "SalaryPlanViewModel"
    }
}
