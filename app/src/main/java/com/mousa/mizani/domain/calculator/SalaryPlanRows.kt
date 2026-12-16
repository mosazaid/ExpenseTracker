package com.mousa.mizani.domain.calculator

/** Which subcategories the plan holds this salary (ADR-006). */
object SalaryPlanRows {

    /** The user's saved rows, or the monthly costs when nothing was changed; [skipped] rows are out. */
    fun effective(
        suggestions: ReserveSuggestions,
        saved: List<PlannedReserve>,
        skipped: Set<SubcategoryKey>
    ): List<PlannedReserve> {
        val rows = saved.ifEmpty {
            suggestions.items.filter { it.preTicked }.map { PlannedReserve(it.key, it.amount) }
        }
        return rows.filterNot { it.key in skipped }
    }

    /** The plan with [key] at [amount]; a key that is not planned yet is added. */
    fun withAmount(plan: List<PlannedReserve>, key: SubcategoryKey, amount: Double): List<PlannedReserve> =
        if (plan.any { it.key == key }) {
            plan.map { if (it.key == key) it.copy(amount = amount) else it }
        } else {
            plan + PlannedReserve(key, amount)
        }

    /** Monthly costs left out of the plan (skipped, or very small), so they can be added back. */
    fun notPlanned(suggestions: ReserveSuggestions, plan: List<PlannedReserve>): List<ReserveSuggestion> {
        val planned = plan.map { it.key }.toSet()
        return suggestions.items.filterNot { it.key in planned }
    }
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

    fun add(stored: Set<String>, periodStart: Long, key: SubcategoryKey): Set<String> =
        currentOnly(stored, periodStart) + entry(periodStart, key)

    fun remove(stored: Set<String>, periodStart: Long, key: SubcategoryKey): Set<String> =
        currentOnly(stored, periodStart) - entry(periodStart, key)

    private fun currentOnly(stored: Set<String>, periodStart: Long): Set<String> =
        stored.filter { it.startsWith("$periodStart$SEPARATOR") }.toSet()

    private fun entry(periodStart: Long, key: SubcategoryKey): String =
        listOf(periodStart, key.categoryId, key.name.lowercase()).joinToString(SEPARATOR)
}
