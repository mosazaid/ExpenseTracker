package com.mousa.mizani.domain.calculator

import kotlin.math.abs
import kotlin.math.min

/** One past entry, reduced to what the Add screen learns from. */
data class EntryUse(
    val categoryId: Long,
    val subName: String?,
    /** 0..23. */
    val hour: Int,
    /** As `Calendar.DAY_OF_WEEK`. */
    val weekday: Int
)

/**
 * Orders categories and subcategories by how the user has recorded before, so the ones
 * they usually pick now come first (A2, A4 in the 2026-12-18 review plan).
 */
object EntryRanker {
    private const val NEAR_HOURS = 2
    private const val BASE_WEIGHT = 1.0
    private const val NEAR_HOUR_WEIGHT = 2.0
    private const val SAME_WEEKDAY_WEIGHT = 1.0
    private const val HOURS_IN_DAY = 24

    /**
     * Each past use scores 1, plus 2 when it was within 2 hours of [hour], plus 1 on the same
     * [weekday]. Unused categories keep their order from [candidates], after the used ones.
     */
    fun rankCategories(history: List<EntryUse>, candidates: List<Long>, hour: Int, weekday: Int): List<Long> {
        val scores = history.groupBy { it.categoryId }
            .mapValues { (_, uses) -> uses.sumOf { score(it, hour, weekday) } }
        return candidates.withIndex()
            .sortedWith(compareByDescending<IndexedValue<Long>> { scores[it.value] ?: 0.0 }.thenBy { it.index })
            .map { it.value }
    }

    /** Most-used first within [categoryId], matching names without regard to case. */
    fun rankSubcategories(history: List<EntryUse>, categoryId: Long, names: List<String>): List<String> {
        val counts = history.filter { it.categoryId == categoryId }
            .mapNotNull { it.subName?.trim()?.lowercase() }
            .groupingBy { it }
            .eachCount()
        return names.withIndex()
            .sortedWith(compareByDescending<IndexedValue<String>> { counts[it.value.lowercase()] ?: 0 }.thenBy { it.index })
            .map { it.value }
    }

    private fun score(use: EntryUse, hour: Int, weekday: Int): Double {
        val gap = abs(use.hour - hour)
        val hourDistance = min(gap, HOURS_IN_DAY - gap)
        val nearHour = if (hourDistance <= NEAR_HOURS) NEAR_HOUR_WEIGHT else 0.0
        val sameDay = if (use.weekday == weekday) SAME_WEEKDAY_WEIGHT else 0.0
        return BASE_WEIGHT + nearHour + sameDay
    }
}
