package com.mousa.mizani.presentation.feature.salaryplan

import androidx.annotation.StringRes
import com.mousa.mizani.core.format.CurrencyUtils
import com.mousa.mizani.domain.calculator.ReserveProgress
import com.mousa.mizani.domain.calculator.ReserveSuggestion
import com.mousa.mizani.domain.calculator.SalaryPlanRows
import com.mousa.mizani.domain.calculator.SubcategoryKey
import com.mousa.mizani.domain.usecase.SalaryPlan
import java.math.BigDecimal
import kotlin.math.abs
import kotlin.math.roundToInt

/** "Set this category's budget to the median" (the user decides; budgets stay separate). */
data class BudgetOffer(
    val categoryId: Long,
    val median: Double,
    val currentBudget: Double?
)

data class SalaryPlanUiState(
    val isLoading: Boolean = true,
    /** Null until the first load succeeds. */
    val plan: SalaryPlan? = null,
    val budgetOffers: List<BudgetOffer> = emptyList(),
    val canCopyLastPlan: Boolean = false,
    @StringRes val messageRes: Int? = null
) {
    val groups: List<ReserveGroup> = plan?.let { groupReservesByCategory(it.summary.rows) }.orEmpty()
    val notPlanned: List<ReserveSuggestion> =
        plan?.let { SalaryPlanRows.notPlanned(it.suggestions, it.reserves) }.orEmpty()
    val categoryNames: Map<Long, String> = plan?.categories.orEmpty().associate { it.id to it.name }
    val categoryIcons: Map<Long, String> = plan?.categories.orEmpty().associate { it.id to it.icon }

    /** The app's usual amount for [key], when it has one. */
    fun usualAmount(key: SubcategoryKey): Double? = plan?.suggestions?.items?.find { it.key == key }?.amount

    /** What [categoryId]'s subcategories hold; its total may not go below this. */
    fun subcategoryTotal(categoryId: Long): Double =
        plan?.let { SalaryPlanRows.subcategoryTotal(it.reserves, categoryId) } ?: 0.0
}

/** A positive amount, accepting "," as the decimal mark; null for anything else. */
fun parseReserveAmount(text: String): Double? =
    text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 && it.isFinite() }

fun formatAmountInput(amount: Double): String =
    BigDecimal.valueOf(amount).stripTrailingZeros().toPlainString()

/** Amounts smaller than this are rounding leftovers and count as zero. */
private const val ZERO_TOLERANCE = 0.0005

enum class AmountSign { POSITIVE, NEGATIVE, ZERO }

fun signOf(amount: Double): AmountSign = when {
    abs(amount) < ZERO_TOLERANCE -> AmountSign.ZERO
    amount > 0 -> AmountSign.POSITIVE
    else -> AmountSign.NEGATIVE
}

/** "+12.500 JOD" / "−12.500 JOD", isolated so the sign stays in front in Arabic too. */
fun signedMoney(amount: Double): String {
    val sign = when (signOf(amount)) {
        AmountSign.POSITIVE -> "+"
        AmountSign.NEGATIVE -> "−"
        AmountSign.ZERO -> ""
    }
    return "⁦$sign${CurrencyUtils.formatCurrency(abs(amount))}⁩"
}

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

/** Plan tree: a category with its subcategories' plan and actual spending added up. */
data class ReserveGroup(
    val categoryId: Long,
    val items: List<ReserveProgress>,
    val total: Double,
    val spent: Double
) {
    val difference: Double get() = total - spent
}

/** Rows under their category, largest category total first; rows keep their order. */
fun groupReservesByCategory(rows: List<ReserveProgress>): List<ReserveGroup> =
    rows.groupBy { it.key.categoryId }
        .map { (id, items) ->
            ReserveGroup(
                categoryId = id,
                // The general amount comes last: it holds what the subcategories above do not.
                items = items.sortedBy { it.key.isCategoryWide },
                total = items.sumOf { it.reserved },
                spent = items.sumOf { it.spent }
            )
        }
        .sortedByDescending { it.total }
