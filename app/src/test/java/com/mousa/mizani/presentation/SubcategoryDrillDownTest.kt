package com.mousa.mizani.presentation

import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionSplit
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.presentation.feature.statistics.buildSubcategoryDrillDown
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Date

class SubcategoryDrillDownTest {

    private fun expense(id: Long, amount: Double, sub: String? = null) = Transaction(
        id = id, amount = amount, description = "Txn $id", subDescription = sub,
        date = Date(id * 1000), type = TransactionType.EXPENSE, categoryId = 7L,
        accountType = AccountType.CASH
    )

    @Test
    fun `two splits of one transaction in the same subcategory get distinct row keys`() {
        // Arrange: transaction 358 is split twice into "Meat" (the crash from the field).
        val txn = expense(358, 10.0)
        val splits = mapOf(
            358L to listOf(
                TransactionSplit(id = 1, transactionId = 358, subCategoryName = "Meat", amount = 4.0),
                TransactionSplit(id = 2, transactionId = 358, subCategoryName = "Meat", amount = 6.0)
            )
        )

        // Act
        val result = buildSubcategoryDrillDown(listOf(txn), splits, 7L, "Groceries", "Meat", "Dec")

        // Assert
        val keys = result.transactions.map { it.rowKey }
        assertEquals(2, keys.size)
        assertEquals(keys.size, keys.toSet().size)
        assertEquals(10.0, result.totalAmount, 0.0001)
    }

    @Test
    fun `plain and split rows never share a key`() {
        val plain = expense(5, 3.0, sub = "Meat")
        val split = expense(6, 8.0)
        val splits = mapOf(6L to listOf(TransactionSplit(id = 5, transactionId = 6, subCategoryName = "Meat", amount = 8.0)))

        val result = buildSubcategoryDrillDown(listOf(plain, split), splits, 7L, "Groceries", "Meat", "Dec")

        val keys = result.transactions.map { it.rowKey }
        assertEquals(2, keys.toSet().size)
        assertEquals(11.0, result.totalAmount, 0.0001)
    }

    @Test
    fun `rows outside the category or subcategory are left out`() {
        val other = expense(9, 2.0, sub = "Milk")
        val otherCategory = expense(10, 2.0, sub = "Meat").copy(categoryId = 99L)

        val result = buildSubcategoryDrillDown(listOf(other, otherCategory), emptyMap(), 7L, "Groceries", "Meat", "Dec")

        assertEquals(0, result.transactionCount)
    }
}
