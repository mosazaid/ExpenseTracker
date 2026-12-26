package com.mousa.mizani.presentation

import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.Category
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.presentation.feature.add_transaction.AddEditTransactionUiState
import com.mousa.mizani.presentation.feature.add_transaction.TransactionFormMapper
import com.mousa.mizani.presentation.feature.add_transaction.TransactionSplitItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class TransactionFormMapperTest {

    private val food = Category(id = 7, name = "Food", icon = "🍔", color = "#000", type = TransactionType.EXPENSE)
    private val now = Date(1_000L)

    @Test
    fun `a typed amount is used as it is`() {
        assertEquals(12.5, TransactionFormMapper.resolveAmount(AddEditTransactionUiState(amount = "12.5"))!!, 0.0)
    }

    @Test
    fun `an arithmetic amount is worked out`() {
        assertEquals(7.0, TransactionFormMapper.resolveAmount(AddEditTransactionUiState(amount = "3+4"))!!, 1e-9)
    }

    @Test
    fun `in split mode with no amount the splits total is used`() {
        val state = AddEditTransactionUiState(
            isSplitMode = true,
            splits = listOf(TransactionSplitItem(amount = "2"), TransactionSplitItem(amount = "3.5"))
        )
        assertEquals(5.5, TransactionFormMapper.resolveAmount(state)!!, 1e-9)
    }

    @Test
    fun `no amount gives nothing`() {
        assertNull(TransactionFormMapper.resolveAmount(AddEditTransactionUiState(amount = "")))
    }

    @Test
    fun `a plain expense keeps the form fields`() {
        val state = AddEditTransactionUiState(
            amount = "4", description = "Lunch", subDescription = "Burger",
            selectedCategory = food, accountType = AccountType.CASH, currency = "JOD"
        )

        val txn = TransactionFormMapper.toTransaction(state, 4.0, isDeptCategory = false, now = now)

        assertEquals(4.0, txn!!.amount, 0.0)
        assertEquals("Lunch", txn.description)
        assertEquals("Burger", txn.subDescription)
        assertEquals(7L, txn.categoryId)
        assertEquals(AccountType.CASH, txn.accountType)
        assertEquals(now, txn.createdAt)
        assertFalse(txn.excludeFromMonthExpenses)
        assertNull(txn.debtType)
    }

    @Test
    fun `a blank subcategory is stored as none`() {
        val state = AddEditTransactionUiState(selectedCategory = food, subDescription = "  ")
        assertNull(TransactionFormMapper.toTransaction(state, 1.0, false, now)!!.subDescription)
    }

    @Test
    fun `split items are summarised in the subcategory`() {
        val state = AddEditTransactionUiState(
            selectedCategory = food, isSplitMode = true,
            splits = listOf(
                TransactionSplitItem(subCategoryName = "Milk", amount = "2"),
                TransactionSplitItem(note = "Bread", amount = "1"),
                TransactionSplitItem(amount = "0.5"),
                TransactionSplitItem(subCategoryName = "Empty", amount = "")
            )
        )
        assertEquals(
            "Milk: 2, Bread: 1, Other: 0.5",
            TransactionFormMapper.toTransaction(state, 3.5, false, now)!!.subDescription
        )
    }

    @Test
    fun `money lent from the Dept category waits for repayment`() {
        val state = AddEditTransactionUiState(selectedCategory = food, transactionType = TransactionType.EXPENSE)
        val txn = TransactionFormMapper.toTransaction(state, 10.0, isDeptCategory = true, now = now)!!
        assertEquals("LENT", txn.debtType)
        assertTrue(txn.awaitingReimbursement)
    }

    @Test
    fun `Dept income is a repayment unless marked borrowed`() {
        val income = AddEditTransactionUiState(selectedCategory = food, transactionType = TransactionType.INCOME)
        assertEquals("REPAYMENT", TransactionFormMapper.toTransaction(income, 1.0, true, now)!!.debtType)
        assertEquals(
            "BORROWED",
            TransactionFormMapper.toTransaction(income.copy(isIncomeBorrowedDebt = true), 1.0, true, now)!!.debtType
        )
        assertFalse(TransactionFormMapper.toTransaction(income, 1.0, true, now)!!.awaitingReimbursement)
    }

    @Test
    fun `wallet and vault spending is kept out of the month`() {
        val wallet = AddEditTransactionUiState(selectedCategory = food, accountType = AccountType.WALLET)
        val vault = wallet.copy(accountType = AccountType.DEPOSIT)
        assertTrue(TransactionFormMapper.toTransaction(wallet, 1.0, false, now)!!.excludeFromMonthExpenses)
        assertTrue(TransactionFormMapper.toTransaction(vault, 1.0, false, now)!!.excludeFromMonthExpenses)
    }

    @Test
    fun `an edit keeps its id and creation time`() {
        val created = Date(5L)
        val state = AddEditTransactionUiState(selectedCategory = food, editingTransactionId = 42, createdAt = created)
        val txn = TransactionFormMapper.toTransaction(state, 1.0, false, now)!!
        assertEquals(42L, txn.id)
        assertEquals(created, txn.createdAt)
    }

    @Test
    fun `no category gives no transaction`() {
        assertNull(TransactionFormMapper.toTransaction(AddEditTransactionUiState(), 1.0, false, now))
    }
}
