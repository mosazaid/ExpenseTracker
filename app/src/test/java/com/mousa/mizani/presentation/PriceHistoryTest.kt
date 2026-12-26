package com.mousa.mizani.presentation

import com.mousa.mizani.data.database.entities.ItemPriceRecord
import com.mousa.mizani.domain.receipt.ItemNameKey
import com.mousa.mizani.presentation.feature.financial_tools.trackedItems
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.util.Date

/** Price memory lists one item per name; its other prices are the item's history. */
class PriceHistoryTest {

    private fun record(id: Long, name: String, price: Double, day: Long) = ItemPriceRecord(
        id = id, itemName = name, normalizedItemName = name.lowercase(), unitPrice = price, date = Date(day * 86_400_000L)
    )

    @Test
    fun `small spelling differences are the same item`() {
        assertEquals(ItemNameKey.of("لبنة"), ItemNameKey.of(" لبنه "))
        assertEquals(ItemNameKey.of("أرز"), ItemNameKey.of("ارز"))
        assertEquals(ItemNameKey.of("دجاج تمام"), ItemNameKey.of("دَجاج   تمـام"))
        assertEquals(ItemNameKey.of("Olive Oil"), ItemNameKey.of("olive  oil"))
        assertNotEquals(ItemNameKey.of("بطاطا"), ItemNameKey.of("بطاطا حلوة"))
    }

    @Test
    fun `an item added again under the same name is listed once, with the latest price`() {
        val items = trackedItems(listOf(record(1, "لبنه", 2.0, day = 1), record(2, "لبنة", 2.5, day = 9), record(3, "خيار", 0.79, day = 5)))

        assertEquals(listOf("لبنة", "خيار"), items.map { it.itemName })
        assertEquals(2, items.first().historyCount)
        assertEquals(2.5, items.first().latestPrice, 0.0)
        assertEquals(25.0, items.first().percentageChange ?: 0.0, 1e-9)
    }
}
