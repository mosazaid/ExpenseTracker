package com.mousa.mizani.domain

import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.SubCategory
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionSplit
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.domain.calculator.unusedSubCategories
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Date

class SubCategoryUsageTest {

    private val fuel = SubCategory(id = 1, categoryId = 10, name = "Fuel")
    private val car = SubCategory(id = 2, categoryId = 10, name = "Car")

    private fun transaction(id: Long, categoryId: Long?, subDescription: String?) = Transaction(
        id = id, amount = 5.0, description = "x", subDescription = subDescription,
        date = Date(), type = TransactionType.EXPENSE, categoryId = categoryId,
        accountType = AccountType.CASH
    )

    private fun split(transactionId: Long, subCategoryId: Long? = null, name: String? = null) =
        TransactionSplit(
            transactionId = transactionId, subCategoryId = subCategoryId,
            subCategoryName = name, amount = 1.0
        )

    private fun unused(
        transactions: List<Transaction> = emptyList(),
        splits: List<TransactionSplit> = emptyList()
    ) = unusedSubCategories(listOf(fuel, car), transactions, splits)

    @Test
    fun `with no transactions everything is unused`() {
        assertEquals(listOf(fuel, car), unused())
    }

    @Test
    fun `a transaction in the same category uses it, ignoring case and spaces`() {
        assertEquals(listOf(car), unused(transactions = listOf(transaction(1, 10, "  fuel "))))
    }

    @Test
    fun `the same text under another category does not use it`() {
        assertEquals(listOf(fuel, car), unused(transactions = listOf(transaction(1, 99, "Fuel"))))
    }

    @Test
    fun `a split that points to it by id uses it`() {
        assertEquals(listOf(car), unused(splits = listOf(split(transactionId = 7, subCategoryId = 1))))
    }

    @Test
    fun `a split that names it under its category uses it`() {
        val result = unused(
            transactions = listOf(transaction(7, 10, "Car: 1.0")),
            splits = listOf(split(transactionId = 7, name = "CAR"))
        )

        assertEquals(listOf(fuel), result)
    }

    @Test
    fun `a split that names it under another category does not use it`() {
        val result = unused(
            transactions = listOf(transaction(7, 99, null)),
            splits = listOf(split(transactionId = 7, name = "Car"))
        )

        assertEquals(listOf(fuel, car), result)
    }
}
