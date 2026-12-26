package com.mousa.mizani.domain

import com.mousa.mizani.domain.calculator.EntryRanker
import com.mousa.mizani.domain.calculator.EntryUse
import org.junit.Assert.assertEquals
import org.junit.Test

class EntryRankerTest {

    private fun use(categoryId: Long, hour: Int, weekday: Int = 1, sub: String? = null) =
        EntryUse(categoryId = categoryId, subName = sub, hour = hour, weekday = weekday)

    @Test
    fun `categories used most at this hour come first`() {
        val history = listOf(
            use(1, hour = 8), use(1, hour = 8), use(1, hour = 9),   // cafés, mornings
            use(2, hour = 20), use(2, hour = 21), use(2, hour = 19), use(2, hour = 20) // groceries, evenings
        )

        assertEquals(listOf(1L, 2L, 3L), EntryRanker.rankCategories(history, listOf(2L, 3L, 1L), hour = 8, weekday = 1))
        assertEquals(listOf(2L, 1L, 3L), EntryRanker.rankCategories(history, listOf(1L, 3L, 2L), hour = 20, weekday = 1))
    }

    @Test
    fun `the same weekday counts for more`() {
        val history = listOf(use(1, hour = 12, weekday = 6), use(2, hour = 12, weekday = 2))
        assertEquals(listOf(1L, 2L), EntryRanker.rankCategories(history, listOf(2L, 1L), hour = 12, weekday = 6))
    }

    @Test
    fun `hours wrap around midnight`() {
        val history = listOf(use(1, hour = 23), use(2, hour = 12))
        assertEquals(listOf(1L, 2L), EntryRanker.rankCategories(history, listOf(2L, 1L), hour = 0, weekday = 1))
    }

    @Test
    fun `unused categories keep their given order after used ones`() {
        val history = listOf(use(9, hour = 10))
        assertEquals(listOf(9L, 4L, 5L), EntryRanker.rankCategories(history, listOf(4L, 5L, 9L), hour = 10, weekday = 1))
    }

    @Test
    fun `no history keeps the given order`() {
        assertEquals(listOf(3L, 1L, 2L), EntryRanker.rankCategories(emptyList(), listOf(3L, 1L, 2L), hour = 10, weekday = 1))
    }

    @Test
    fun `subcategories are ordered by use in that category, ignoring case`() {
        val history = listOf(
            use(1, hour = 8, sub = "Coffee"), use(1, hour = 8, sub = "coffee"),
            use(1, hour = 8, sub = "Tea"), use(2, hour = 8, sub = "Tea"), use(2, hour = 8, sub = "Tea")
        )
        assertEquals(
            listOf("Coffee", "Tea", "Juice"),
            EntryRanker.rankSubcategories(history, categoryId = 1, names = listOf("Juice", "Tea", "Coffee"))
        )
    }
}
