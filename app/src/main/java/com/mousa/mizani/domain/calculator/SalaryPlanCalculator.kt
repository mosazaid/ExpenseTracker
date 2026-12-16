package com.mousa.mizani.domain.calculator

import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionSplit
import com.mousa.mizani.data.database.entities.TransactionType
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

    override fun toString(): String = "SubcategoryKey($categoryId, $name)"

    companion object {
        const val OTHER = "Other"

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
    val items: List<ReserveSuggestion>
)

/** Suggests reserves from the last complete periods (ADR-003, spec section 4). */
object ReserveSuggestionCalculator {
    const val PERIODS_NEEDED = 3
    private const val ROUND_TO = 5.0
    private const val MIN_REGULAR_AMOUNT = 5.0

    private const val EPSILON = 1e-9

    /** [periodTotals]: spending per subcategory for each complete period, oldest first. */
    fun suggest(periodTotals: List<Map<SubcategoryKey, Double>>): ReserveSuggestions {
        if (periodTotals.size < PERIODS_NEEDED) return ReserveSuggestions(false, emptyList())
        val recent = periodTotals.takeLast(PERIODS_NEEDED)
        val keys = recent.flatMap { it.keys }.toSet()
        val items = keys.mapNotNull { key ->
            val values = recent.map { it[key] ?: 0.0 }
            val withSpend = values.count { it > 0.0 }
            // Only spending in every one of the last 3 periods is planned: one-time or unfamiliar
            // spending (a trip across two months, a gift) is not.
            if (withSpend < PERIODS_NEEDED) return@mapNotNull null
            val base = median(values)
            val amount = roundUp(base)
            ReserveSuggestion(
                key = key,
                amount = amount,
                periodsWithSpend = withSpend,
                // Judge the amount before rounding: rounding up would lift any amount to 5.
                preTicked = base >= MIN_REGULAR_AMOUNT
            )
        }
        return ReserveSuggestions(true, items.sortedByDescending { it.amount })
    }

    /** Median spending per category (subcategories summed per period), rounded up to 5. */
    fun categoryMedians(periodTotals: List<Map<SubcategoryKey, Double>>): Map<Long, Double> {
        val recent = periodTotals.takeLast(PERIODS_NEEDED)
        val perPeriod = recent.map { totals ->
            totals.entries.groupBy({ it.key.categoryId }, { it.value }).mapValues { it.value.sum() }
        }
        val categoryIds = perPeriod.flatMap { it.keys }.toSet()
        return categoryIds.associateWith { id -> roundUp(median(perPeriod.map { it[id] ?: 0.0 })) }
    }

    fun roundUp(value: Double): Double =
        if (value <= 0.0) 0.0 else ceil(value / ROUND_TO - EPSILON) * ROUND_TO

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
        rows = reserves.map { ReserveProgress(it.key, it.amount, spentThisPeriod[it.key] ?: 0.0) },
        fixedCosts = fixedCosts,
        available = available
    )
}
