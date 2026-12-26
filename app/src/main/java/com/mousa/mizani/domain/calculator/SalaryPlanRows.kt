package com.mousa.mizani.domain.calculator

/**
 * Which rows the plan holds this salary (ADR-006, ADR-007). A category may also hold a general
 * amount ([SubcategoryKey.categoryWide]) for spending in any of its subcategories not planned on
 * their own. A general amount of 0 with nothing else in its category marks a category taken out,
 * so a saved plan is never empty (an empty one means "use the suggestions").
 */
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
        // A subcategory left out keeps its money in its category (ADR-007), as × does now.
        return skipped.fold(rows) { plan, key -> removeSubcategory(plan, key) }.filter { it.amount > 0.0 }
    }

    /** The plan with [key] at [amount]; a key that is not planned yet is added. */
    fun withAmount(plan: List<PlannedReserve>, key: SubcategoryKey, amount: Double): List<PlannedReserve> =
        if (plan.any { it.key == key }) {
            plan.map { if (it.key == key) it.copy(amount = amount) else it }
        } else {
            plan + PlannedReserve(key, amount)
        }

    /** × on a subcategory: it leaves the plan, but its money stays in its category's general amount. */
    fun removeSubcategory(plan: List<PlannedReserve>, key: SubcategoryKey): List<PlannedReserve> {
        val row = plan.find { it.key == key } ?: return plan
        val general = SubcategoryKey.categoryWide(key.categoryId)
        return withAmount(plan.filterNot { it.key == key }, general, generalAmount(plan, key.categoryId) + row.amount)
    }

    /** Adds [key] back, taking its amount from the category's general amount first. */
    fun addSubcategory(plan: List<PlannedReserve>, key: SubcategoryKey, amount: Double): List<PlannedReserve> {
        val general = SubcategoryKey.categoryWide(key.categoryId)
        val leftInGeneral = generalAmount(plan, key.categoryId) - amount
        val withRow = withAmount(plan, key, amount)
        return if (leftInGeneral > 0.0) withAmount(withRow, general, leftInGeneral) else withRow.filterNot { it.key == general }
    }

    /** × on a category: all its rows leave this salary's plan. */
    fun removeCategory(plan: List<PlannedReserve>, categoryId: Long): List<PlannedReserve> =
        plan.filterNot { it.key.categoryId == categoryId } + PlannedReserve(SubcategoryKey.categoryWide(categoryId), 0.0)

    /**
     * The category at [total]: what its subcategories do not use becomes its general amount.
     * Null when [total] is below its subcategories (lower those first).
     */
    fun withCategoryTotal(plan: List<PlannedReserve>, categoryId: Long, total: Double): List<PlannedReserve>? {
        val general = SubcategoryKey.categoryWide(categoryId)
        val ownRows = plan.filter { it.key.categoryId == categoryId && !it.key.isCategoryWide }.sumOf { it.amount }
        val rest = total - ownRows
        return when {
            rest < -AMOUNT_TOLERANCE -> null
            rest > AMOUNT_TOLERANCE -> withAmount(plan, general, rest)
            else -> plan.filterNot { it.key == general }
        }
    }

    /** What [categoryId]'s subcategories hold, without its general amount. */
    fun subcategoryTotal(plan: List<PlannedReserve>, categoryId: Long): Double =
        plan.filter { it.key.categoryId == categoryId && !it.key.isCategoryWide }.sumOf { it.amount }

    /** Monthly costs left out of the plan (removed, or very small), so they can be added back. */
    fun notPlanned(suggestions: ReserveSuggestions, plan: List<PlannedReserve>): List<ReserveSuggestion> {
        val planned = plan.map { it.key }.toSet()
        return suggestions.items.filterNot { it.key in planned }
    }

    private fun generalAmount(plan: List<PlannedReserve>, categoryId: Long): Double =
        plan.find { it.key == SubcategoryKey.categoryWide(categoryId) }?.amount ?: 0.0

    /** Below the smallest coin shown (0.001). */
    private const val AMOUNT_TOLERANCE = 0.0005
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
