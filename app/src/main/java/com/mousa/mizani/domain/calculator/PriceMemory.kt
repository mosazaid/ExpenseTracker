package com.mousa.mizani.domain.calculator

import com.mousa.mizani.data.database.entities.Transaction
import kotlin.math.abs
import kotlin.math.roundToInt

/** How the price of an item moved since it was last bought (C6). */
data class PriceChange(val previous: Double, val percent: Int, val item: String? = null)

object PriceMemory {
    /** Changes smaller than this are normal noise and stay quiet. */
    private const val MIN_PERCENT = 10
    private const val FULL = 100

    /**
     * Compares [entry] with the latest earlier expense of the same item (same category and
     * description, in the same currency). Null for a new item or a change under [MIN_PERCENT].
     */
    fun compare(entry: Transaction, history: List<Transaction>): PriceChange? {
        val item = itemKey(entry) ?: return null
        val previous = history
            .filter { it.id != entry.id && it.date.before(entry.date) && it.type == entry.type }
            .filter { it.currency == entry.currency && itemKey(it) == item && it.amount > 0.0 }
            .maxByOrNull { it.date }
            ?: return null
        return change(entry.amount, previous.amount)
    }

    /** The move from [previous] to [current], when it is big enough to mention. */
    fun change(current: Double, previous: Double, item: String? = null): PriceChange? {
        if (previous <= 0.0 || current <= 0.0) return null
        val percent = ((current - previous) / previous * FULL).roundToInt()
        return PriceChange(previous, percent, item).takeIf { abs(percent) >= MIN_PERCENT }
    }

    /** The biggest of several changes, so one note is shown. */
    fun biggest(changes: List<PriceChange>): PriceChange? = changes.maxByOrNull { abs(it.percent) }

    private fun itemKey(transaction: Transaction): Pair<Long, String>? {
        val categoryId = transaction.categoryId ?: return null
        val name = transaction.description.trim().lowercase()
        return if (name.isEmpty()) null else categoryId to name
    }
}
