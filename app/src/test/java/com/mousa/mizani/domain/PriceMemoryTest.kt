package com.mousa.mizani.domain

import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.domain.calculator.PriceChange
import com.mousa.mizani.domain.calculator.PriceMemory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Date

class PriceMemoryTest {

    private fun tx(amount: Double, description: String = "Milk", day: Long = 1, id: Long = day, currency: String = "JOD") =
        Transaction(
            id = id, amount = amount, description = description, date = Date(day * 86_400_000L),
            type = TransactionType.EXPENSE, categoryId = 5, accountType = AccountType.CASH, currency = currency
        )

    @Test
    fun `compares with the latest earlier entry of the same item`() {
        val history = listOf(tx(1.00, day = 1), tx(2.00, day = 3), tx(9.0, "Bread", day = 4))
        val change = PriceMemory.compare(tx(2.30, " milk ", day = 5, id = 0), history)
        assertEquals(PriceChange(previous = 2.00, percent = 15), change)
    }

    @Test
    fun `cheaper is reported as a negative percent`() {
        assertEquals(PriceChange(2.00, -20), PriceMemory.compare(tx(1.60, day = 5, id = 0), listOf(tx(2.00, day = 3))))
    }

    @Test
    fun `small changes, new items and other currencies say nothing`() {
        assertNull(PriceMemory.compare(tx(2.10, day = 5, id = 0), listOf(tx(2.00, day = 3))))
        assertNull(PriceMemory.compare(tx(2.50, "Eggs", day = 5, id = 0), listOf(tx(2.00, day = 3))))
        assertNull(PriceMemory.compare(tx(3.00, day = 5, id = 0, currency = "USD"), listOf(tx(2.00, day = 3))))
    }

    @Test
    fun `split items report the biggest change with the item name`() {
        val changes = listOfNotNull(
            PriceMemory.change(1.10, 1.00, "Bread"),
            PriceMemory.change(3.00, 2.00, "Cheese"),
            PriceMemory.change(1.02, 1.00, "Water")
        )
        assertEquals(PriceChange(2.00, 50, "Cheese"), PriceMemory.biggest(changes))
    }

    @Test
    fun `later entries and the entry itself are ignored`() {
        assertNull(PriceMemory.compare(tx(3.00, day = 5, id = 0), listOf(tx(2.00, day = 8))))
    }
}
