package com.mousa.mizani.domain.calculator

import com.mousa.mizani.data.database.entities.RecurringTransaction
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionSplit
import com.mousa.mizani.data.database.entities.TransactionType
import kotlin.math.ceil
import kotlin.math.max
import java.util.Date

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

data class ReserveProgress(
    val key: SubcategoryKey,
    val reserved: Double,
    val spent: Double,
    val remaining: Double
) {
    val isOverspent: Boolean get() = spent > reserved
}

data class SalaryPlanSummary(
    val rows: List<ReserveProgress>,
    val totalReserved: Double,
    val stillReserved: Double,
    val available: Double,
    val trulyFree: Double,
    val shortfall: Double,
    /** Recurring expenses still due this period; planned in Recurring, shown locked in the plan. */
    val commitmentsDue: Double = 0.0
)

/** A recurring expense still owed this period ([occurrences] times, [amount] in total). */
data class Commitment(
    val recurringId: Long,
    val description: String,
    val categoryId: Long?,
    val amount: Double,
    val occurrences: Int
)

/** Reserves are labels on the user's money, not separate balances (ADR-003). */
object SalaryPlanCalculator {
    /** Truly free money per day left (today included); 0 when nothing is free. */
    fun freePerDay(trulyFree: Double, daysLeft: Int): Double =
        if (trulyFree <= 0.0) 0.0 else trulyFree / max(1, daysLeft)

    fun summarize(
        reserves: List<PlannedReserve>,
        spentThisPeriod: Map<SubcategoryKey, Double>,
        available: Double,
        commitmentsDue: Double = 0.0
    ): SalaryPlanSummary {
        val rows = reserves.map { reserve ->
            val spent = spentThisPeriod[reserve.key] ?: 0.0
            ReserveProgress(reserve.key, reserve.amount, spent, max(0.0, reserve.amount - spent))
        }
        val stillReserved = rows.sumOf { it.remaining }
        val trulyFree = available - stillReserved - commitmentsDue
        return SalaryPlanSummary(
            rows = rows,
            totalReserved = rows.sumOf { it.reserved },
            stillReserved = stillReserved,
            available = available,
            trulyFree = trulyFree,
            shortfall = max(0.0, -trulyFree),
            commitmentsDue = commitmentsDue
        )
    }

    /**
     * Active recurring expenses still owed by [periodEnd]. A paid item has moved its due date past
     * the period, so it is not listed; an overdue one is, with every missed occurrence.
     */
    fun commitmentsDue(recurring: List<RecurringTransaction>, periodEnd: Date): List<Commitment> =
        recurring
            .filter { it.isActive && it.type == TransactionType.EXPENSE }
            .mapNotNull { item ->
                val count = item.dueOccurrences(periodEnd).size
                if (count == 0) null
                else Commitment(item.id, item.description, item.categoryId, item.amount * count, count)
            }
            .sortedByDescending { it.amount }
}
