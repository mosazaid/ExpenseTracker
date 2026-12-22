package com.mousa.mizani.presentation

import android.util.Log
import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.ItemPriceRecord
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.data.preferences.MonthMode
import com.mousa.mizani.data.preferences.TimeFormatPreference
import com.mousa.mizani.data.preferences.UserPreferences
import com.mousa.mizani.domain.repository.IItemPriceRepository
import com.mousa.mizani.domain.repository.ITransactionRepository
import com.mousa.mizani.domain.repository.ITripRepository
import com.mousa.mizani.domain.repository.ItemPrice
import com.mousa.mizani.domain.usecase.LoadEntryContextUseCase
import com.mousa.mizani.presentation.feature.add_transaction.AddEditTransactionViewModel
import com.mousa.mizani.presentation.feature.add_transaction.TransactionSplitItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.MockedStatic
import org.mockito.Mockito.mock
import org.mockito.Mockito.mockStatic
import org.mockito.Mockito.mockingDetails
import org.mockito.Mockito.withSettings
import org.mockito.Mockito.`when`
import org.mockito.stubbing.Answer
import java.util.Date

/** "Save + add another" refreshes the form's figures, and split items reach price memory once. */
@OptIn(ExperimentalCoroutinesApi::class)
class AddAnotherEntryTest {

    private class FakePrices : IItemPriceRepository {
        val byTransaction = mutableMapOf<Long, Pair<Date, List<ItemPrice>>>()
        var recordedAlone = 0

        override fun getAllPriceRecords(): Flow<List<ItemPriceRecord>> = emptyFlow()
        override fun getHistoryForItem(itemName: String): Flow<List<ItemPriceRecord>> = emptyFlow()
        override suspend fun getLatestPriceForItem(itemName: String): ItemPriceRecord? = null
        override fun searchItemNames(query: String): Flow<List<String>> = emptyFlow()
        override fun getLatestTrackedItems(): Flow<List<ItemPriceRecord>> = emptyFlow()
        override suspend fun recordItemPrice(
            itemName: String, unitPrice: Double, currency: String, subCategoryId: Long?,
            transactionId: Long?, storeOrVendor: String?, notes: String?
        ): Long = (++recordedAlone).toLong()

        override suspend fun replacePricesForTransaction(
            transactionId: Long, date: Date, currency: String, prices: List<ItemPrice>
        ) {
            byTransaction[transactionId] = date to prices
        }

        override suspend fun deleteRecord(id: Long) = Unit
    }

    private val transactions: ITransactionRepository = mock(
        ITransactionRepository::class.java,
        withSettings().defaultAnswer(Answer { if (it.method.name.startsWith("insert")) 5L else null })
    )
    private val prices = FakePrices()
    private val entryContext = mock(LoadEntryContextUseCase::class.java)
    private val boughtOn = Date(1_000_000L)
    private lateinit var log: MockedStatic<Log>

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        log = mockStatic(Log::class.java)
    }

    @After
    fun tearDown() {
        log.close()
        Dispatchers.resetMain()
    }

    private inline fun <reified T> stub(): T = mock(T::class.java)

    private fun viewModel(): AddEditTransactionViewModel {
        val preferences = mock(UserPreferences::class.java)
        `when`(preferences.monthMode).thenReturn(flowOf(MonthMode.CALENDAR))
        `when`(preferences.timeFormat).thenReturn(flowOf(TimeFormatPreference.H12))
        `when`(preferences.sadaqahRoundUpEnabled).thenReturn(flowOf(false))
        val trips = mock(ITripRepository::class.java)
        `when`(trips.getAllTrips()).thenReturn(flowOf(emptyList()))
        `when`(trips.getActiveTrip()).thenReturn(flowOf(null))
        return AddEditTransactionViewModel(
            transactions, stub(), stub(), stub(), trips, prices, preferences, stub(), stub(),
            stub(), stub(), stub(), stub(), stub(), stub(), stub(), entryContext
        )
    }

    private fun expense(id: Long = 0) = Transaction(
        id = id, amount = 3.5, description = "", date = boughtOn, type = TransactionType.EXPENSE,
        categoryId = null, accountType = AccountType.CASH
    )

    private fun AddEditTransactionViewModel.fillSplits() {
        setSplitMode(true)
        addSplitItem(TransactionSplitItem(subCategoryId = 5, subCategoryName = "Groceries", amount = "1.5", note = "Milk"))
        addSplitItem(TransactionSplitItem(subCategoryId = 6, subCategoryName = "Shopping", amount = "2.0"))
    }

    @Test
    fun `each next entry has a new number, so the balances reload`() {
        val viewModel = viewModel()
        val first = viewModel.uiState.value.entryNumber

        viewModel.prepareNextEntry()
        val second = viewModel.uiState.value.entryNumber
        viewModel.prepareNextEntry()

        assertNotEquals(first, second)
        assertNotEquals(second, viewModel.uiState.value.entryNumber)
    }

    @Test
    fun `the plan is read again for the next entry`() = runTest {
        val viewModel = viewModel()
        val before = mockingDetails(entryContext).invocations.size

        viewModel.prepareNextEntry()

        assertTrue(mockingDetails(entryContext).invocations.size > before)
    }

    @Test
    fun `editing a split expense replaces its prices, dated on the day it was bought`() = runTest {
        val viewModel = viewModel()
        viewModel.fillSplits()

        viewModel.saveTransaction(expense())
        viewModel.saveTransaction(expense(id = 5))

        assertEquals(0, prices.recordedAlone)
        assertEquals(setOf(5L), prices.byTransaction.keys)
        val (date, items) = prices.byTransaction.getValue(5L)
        assertEquals(boughtOn, date)
        assertEquals(listOf(ItemPrice("Milk", 1.5, 5), ItemPrice("Shopping", 2.0, 6)), items)
    }

    @Test
    fun `an edit that removes the split clears its prices`() = runTest {
        viewModel().saveTransaction(expense(id = 5))

        assertEquals(emptyList<ItemPrice>(), prices.byTransaction.getValue(5L).second)
    }

    @Test
    fun `a new expense without a split leaves price memory alone`() = runTest {
        viewModel().saveTransaction(expense())

        assertTrue(prices.byTransaction.isEmpty())
    }
}
