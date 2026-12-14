package com.mousa.mizani.presentation.feature.salaryplan

import androidx.annotation.StringRes
import com.mousa.mizani.domain.calculator.Commitment
import com.mousa.mizani.domain.calculator.PlannedReserve
import com.mousa.mizani.domain.calculator.ReserveSuggestions
import com.mousa.mizani.domain.calculator.SalaryPlanSummary
import com.mousa.mizani.domain.calculator.SubcategoryKey
import java.math.BigDecimal
import java.util.Date
import kotlin.math.abs
import kotlin.math.roundToInt

/** One row of the plan editor: a subcategory, its amount and whether it is reserved. */
data class PlanCandidate(
    val key: SubcategoryKey,
    val amountText: String,
    val checked: Boolean,
    /** The app's suggestion (median of the last 3 periods); null when it has none. */
    val suggested: Double?,
    val periodsWithSpend: Int,
    val spentSoFar: Double
)

/** "Set this category's budget to the median" (the user decides; budgets stay separate). */
data class BudgetOffer(
    val categoryId: Long,
    val median: Double,
    val currentBudget: Double?
)

data class SalaryPlanUiState(
    val isLoading: Boolean = true,
    val periodStart: Date? = null,
    val periodEnd: Date? = null,
    val isEditing: Boolean = false,
    val hasEnoughHistory: Boolean = true,
    val candidates: List<PlanCandidate> = emptyList(),
    val summary: SalaryPlanSummary? = null,
    val commitments: List<Commitment> = emptyList(),
    val available: Double = 0.0,
    /** This salary period's income, the same figure Overview shows. */
    val income: Double = 0.0,
    val categoryNames: Map<Long, String> = emptyMap(),
    val categoryIcons: Map<Long, String> = emptyMap(),
    val budgetOffers: List<BudgetOffer> = emptyList(),
    val canCopyLastPlan: Boolean = false,
    @StringRes val messageRes: Int? = null
) {
    val checkedTotal: Double
        get() = candidates.filter { it.checked }.sumOf { parseReserveAmount(it.amountText) ?: 0.0 }

    /** Income against the plan: the rows ticked while editing, the saved reserves otherwise. */
    val incomeVsPlan: IncomeVsPlan
        get() = IncomeVsPlan.of(income, if (isEditing) checkedTotal else summary?.totalReserved ?: 0.0)
}

/**
 * The editor rows. A saved plan comes first with its own amounts; then the remaining
 * suggestions, unticked. Without a saved plan the suggestions are used as the app ticked them.
 * Rows the user skipped for this salary ([skipped]) are left out.
 */
fun planCandidates(
    suggestions: ReserveSuggestions,
    saved: List<PlannedReserve>,
    spentSoFar: Map<SubcategoryKey, Double>,
    skipped: Set<SubcategoryKey> = emptySet()
): List<PlanCandidate> {
    val suggestionByKey = suggestions.items.associateBy { it.key }
    val savedRows = saved.map { reserve ->
        val suggestion = suggestionByKey[reserve.key]
        PlanCandidate(
            key = reserve.key,
            amountText = formatAmountInput(reserve.amount),
            checked = true,
            suggested = suggestion?.amount,
            periodsWithSpend = suggestion?.periodsWithSpend ?: 0,
            spentSoFar = spentSoFar[reserve.key] ?: 0.0
        )
    }
    val savedKeys = saved.map { it.key }.toSet()
    val suggestedRows = suggestions.items
        .filterNot { it.key in savedKeys }
        .map {
            PlanCandidate(
                key = it.key,
                amountText = formatAmountInput(it.amount),
                checked = saved.isEmpty() && it.preTicked,
                suggested = it.amount,
                periodsWithSpend = it.periodsWithSpend,
                spentSoFar = spentSoFar[it.key] ?: 0.0
            )
        }
    return (savedRows + suggestedRows).filterNot { it.key in skipped }
}

/** A positive amount, accepting "," as the decimal mark; null for anything else. */
fun parseReserveAmount(text: String): Double? =
    text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 && it.isFinite() }

fun formatAmountInput(amount: Double): String =
    BigDecimal.valueOf(amount).stripTrailingZeros().toPlainString()

/** Budgets that differ from the median by this much or less are left alone. */
private const val BUDGET_TOLERANCE = 5.0

fun budgetOffers(
    plannedCategoryIds: Set<Long>,
    medians: Map<Long, Double>,
    budgets: Map<Long, Double>
): List<BudgetOffer> = plannedCategoryIds
    .sorted()
    .mapNotNull { id ->
        val median = medians[id]?.takeIf { it > 0.0 } ?: return@mapNotNull null
        val budget = budgets[id]
        if (budget != null && abs(budget - median) <= BUDGET_TOLERANCE) null
        else BudgetOffer(id, median, budget)
    }

/**
 * Rows the user skipped (×) for one salary period, stored as "periodStart|categoryId|name".
 * Only the current period is kept, so the next salary asks about every row again.
 */
object SkippedReserves {
    private const val SEPARATOR = "|"

    fun forPeriod(stored: Set<String>, periodStart: Long): Set<SubcategoryKey> =
        stored.mapNotNull { entry ->
            val parts = entry.split(SEPARATOR, limit = 3)
            if (parts.size != 3 || parts[0].toLongOrNull() != periodStart) return@mapNotNull null
            parts[1].toLongOrNull()?.let { SubcategoryKey.of(it, parts[2]) }
        }.toSet()

    fun add(stored: Set<String>, periodStart: Long, key: SubcategoryKey): Set<String> {
        val prefix = "$periodStart$SEPARATOR"
        return stored.filter { it.startsWith(prefix) }.toSet() +
            "$prefix${key.categoryId}$SEPARATOR${key.name.lowercase()}"
    }
}

/** This salary period's income compared with the total planned. */
data class IncomeVsPlan(
    val income: Double,
    val planned: Double,
    val leftAfterPlan: Double,
    /** Planned as a share of income, rounded; null while no income is recorded. */
    val percentOfIncome: Int?
) {
    val isOverIncome: Boolean get() = planned > income

    companion object {
        fun of(income: Double, planned: Double): IncomeVsPlan = IncomeVsPlan(
            income = income,
            planned = planned,
            leftAfterPlan = income - planned,
            percentOfIncome = if (income > 0.0) (planned / income * 100).roundToInt() else null
        )
    }
}
