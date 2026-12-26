package com.mousa.mizani.domain.calculator

import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionSplit
import com.mousa.mizani.data.database.entities.TransactionType
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max

/**
 * A subcategory inside its category. Names are stored as typed (English for built-ins), so two
 * keys match when the trimmed names match ignoring case. A blank name means "Other".
 */
class SubcategoryKey private constructor(val categoryId: Long, val name: String) {
    private val matchName = name.lowercase()

    override fun equals(other: Any?): Boolean =
        other is SubcategoryKey && other.categoryId == categoryId && other.matchName == matchName

    override fun hashCode(): Int = 31 * categoryId.hashCode() + matchName.hashCode()

    /** The category's general amount: spending in any of its subcategories not planned on their own. */
    val isCategoryWide: Boolean get() = name == CATEGORY_WIDE

    override fun toString(): String = "SubcategoryKey($categoryId, $name)"

    companion object {
        const val OTHER = "Other"

        /** Stored as the subcategory name of a category's general amount (ADR-007). */
        const val CATEGORY_WIDE = "*"

        fun categoryWide(categoryId: Long): SubcategoryKey = SubcategoryKey(categoryId, CATEGORY_WIDE)

        fun of(categoryId: Long, rawName: String?): SubcategoryKey =
            SubcategoryKey(categoryId, rawName?.trim()?.takeIf { it.isNotEmpty() } ?: OTHER)
    }
}

/**
 * Spending per subcategory. Only expenses with a category count. Left out, so nothing is
 * counted twice or planned that is not spending:
 * - recurring payments (commitments, planned in Recurring);
 * - expenses the user excluded from month totals;
 * - money lent (`debtType`) and [excludedCategoryIds] (the Loan and Dept categories, handled
 *   in Loans and Debts).
 * Split transactions count per split.
 */
fun expenseBySubcategory(
    transactions: List<Transaction>,
    splitsByTransactionId: Map<Long, List<TransactionSplit>>,
    excludedCategoryIds: Set<Long> = emptySet()
): Map<SubcategoryKey, Double> {
    val totals = mutableMapOf<SubcategoryKey, Double>()
    fun add(key: SubcategoryKey, amount: Double) {
        totals[key] = (totals[key] ?: 0.0) + amount
    }
    transactions
        .filter {
            it.type == TransactionType.EXPENSE && it.recurringId == null &&
                !it.excludeFromMonthExpenses && it.debtType == null
        }
        .forEach { txn ->
            val categoryId = txn.categoryId?.takeIf { it !in excludedCategoryIds } ?: return@forEach
            val splits = splitsByTransactionId[txn.id].orEmpty()
            if (splits.isEmpty()) {
                add(SubcategoryKey.of(categoryId, txn.subDescription), txn.amount)
            } else {
                splits.filterNot { it.isDebt }
                    .forEach { add(SubcategoryKey.of(categoryId, it.subCategoryName), it.amount) }
            }
        }
    return totals
}

data class ReserveSuggestion(
    val key: SubcategoryKey,
    val amount: Double,
    val periodsWithSpend: Int,
    val preTicked: Boolean
)

data class ReserveSuggestions(
    val hasEnoughHistory: Boolean,
    val items: List<ReserveSuggestion>,
    /** Complete months the suggestions come from (up to [ReserveSuggestionCalculator.MAX_PERIODS]). */
    val periodsUsed: Int = 0
)

/**
 * Suggests the plan from the last complete periods (ADR-003, ADR-007): up to 5 months, at least 3.
 * A month far from the usual one is set aside, and recent months weigh more.
 */
object ReserveSuggestionCalculator {
    const val PERIODS_NEEDED = 3
    const val MAX_PERIODS = 5
    private const val BUDGET_ROUND_TO = 5.0
    private const val MIN_REGULAR_AMOUNT = 5.0

    /** A month more than half above or below the usual (median) month is unusual. */
    private const val UNUSUAL_SHARE = 0.5

    /** Ignores float leftovers when rounding up (35.0000001 stays 35). */
    private const val EPSILON = 1e-6

    /** [periodTotals]: spending per subcategory for each complete period, oldest first. */
    fun suggest(periodTotals: List<Map<SubcategoryKey, Double>>): ReserveSuggestions {
        val recent = periodTotals.takeLast(MAX_PERIODS)
        if (recent.size < PERIODS_NEEDED) return ReserveSuggestions(false, emptyList(), recent.size)
        // Monthly costs only: every month of three, or all but one month of four or five. One-time
        // or unfamiliar spending (a trip across two months, a gift) is not planned.
        val monthsNeeded = if (recent.size > PERIODS_NEEDED) recent.size - 1 else recent.size
        val keys = recent.flatMap { it.keys }.toSet()
        val items = keys.mapNotNull { key ->
            val values = recent.map { it[key] ?: 0.0 }
            val withSpend = values.count { it > 0.0 }
            if (withSpend < monthsNeeded) return@mapNotNull null
            val base = typicalMonth(values.filter { it > 0.0 })
            ReserveSuggestion(
                key = key,
                amount = roundUpWhole(base),
                periodsWithSpend = withSpend,
                // Judge the amount before rounding: rounding up would lift a tiny amount.
                preTicked = base >= MIN_REGULAR_AMOUNT
            )
        }
        return ReserveSuggestions(true, items.sortedByDescending { it.amount }, recent.size)
    }

    /**
     * The usual month of [values] (oldest first): unusual months are set aside, then the rest is
     * averaged with the newest month counting most, so a cost that rises is followed.
     */
    fun typicalMonth(values: List<Double>): Double {
        if (values.isEmpty()) return 0.0
        val usual = median(values)
        val kept = values.filter { abs(it - usual) <= usual * UNUSUAL_SHARE + EPSILON }
        if (kept.isEmpty()) return usual
        val weights = kept.indices.map { it + 1.0 }
        return kept.zip(weights).sumOf { (value, weight) -> value * weight } / weights.sum()
    }

    /**
     * A budget per category from its regular costs only, rounded up to 5. "Other" is left out:
     * it holds whatever did not fit a subcategory, so it is no steady limit.
     */
    fun budgetAmounts(suggestions: ReserveSuggestions): Map<Long, Double> =
        suggestions.items
            .filter { it.preTicked && it.key.name != SubcategoryKey.OTHER && !it.key.isCategoryWide }
            .groupBy { it.key.categoryId }
            .mapValues { (_, items) -> roundUp(items.sumOf { it.amount }) }

    /** Up to the next multiple of 5. */
    fun roundUp(value: Double): Double =
        if (value <= 0.0) 0.0 else ceil(value / BUDGET_ROUND_TO - EPSILON) * BUDGET_ROUND_TO

    /** Up to the next whole unit (131.2 becomes 132). */
    fun roundUpWhole(value: Double): Double = if (value <= 0.0) 0.0 else ceil(value - EPSILON)

    private fun median(values: List<Double>): Double {
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2
    }
}

data class PlannedReserve(val key: SubcategoryKey, val amount: Double)

/** Below the smallest coin shown (0.001): a leftover of adding decimals, not money. */
private const val ROUNDING_TOLERANCE = 0.0005

data class ReserveProgress(
    val key: SubcategoryKey,
    val reserved: Double,
    val spent: Double
) {
    /** Money still needed for this row; overspending leaves nothing to keep, never a negative. */
    val remaining: Double get() = max(0.0, reserved - spent)

    /** Plan minus actual: positive is left, negative is over the plan. */
    val difference: Double get() = reserved - spent
    val isOverspent: Boolean get() = spent > reserved + ROUNDING_TOLERANCE
}

data class SalaryPlanSummary(
    val rows: List<ReserveProgress>,
    /** Loans and recurring expenses; shown in the plan, changed in Loans and Recurring. */
    val fixedCosts: List<FixedCost>,
    val available: Double
) {
    val totalPlanned: Double get() = rows.sumOf { it.reserved } + fixedCosts.sumOf { it.planned }
    val stillReserved: Double get() = rows.sumOf { it.remaining } + fixedCosts.sumOf { it.remaining }

    /** What is left of the balance once everything planned is paid; negative when it falls short. */
    val free: Double get() = available - stillReserved
    val overspentCount: Int get() = rows.count { it.isOverspent }
    val isEmpty: Boolean get() = rows.isEmpty() && fixedCosts.isEmpty()
}

/** Reserves are labels on the user's money, not separate balances (ADR-003). */
object SalaryPlanCalculator {
    /** Free money per day left (today included); 0 when nothing is free. */
    fun freePerDay(free: Double, daysLeft: Int): Double =
        if (free <= 0.0) 0.0 else free / max(1, daysLeft)

    fun summarize(
        reserves: List<PlannedReserve>,
        spentThisPeriod: Map<SubcategoryKey, Double>,
        available: Double,
        fixedCosts: List<FixedCost> = emptyList()
    ): SalaryPlanSummary = SalaryPlanSummary(
        rows = reserves.map { ReserveProgress(it.key, it.amount, spentFor(it.key, reserves, spentThisPeriod)) },
        fixedCosts = fixedCosts,
        available = available
    )

    /** A category's general amount takes its spending in every subcategory not planned on its own. */
    private fun spentFor(
        key: SubcategoryKey,
        reserves: List<PlannedReserve>,
        spent: Map<SubcategoryKey, Double>
    ): Double {
        if (!key.isCategoryWide) return spent[key] ?: 0.0
        val ownRows = reserves.map { it.key }.filter { it.categoryId == key.categoryId && !it.isCategoryWide }.toSet()
        return spent.filterKeys { it.categoryId == key.categoryId && it !in ownRows }.values.sum()
    }
}
