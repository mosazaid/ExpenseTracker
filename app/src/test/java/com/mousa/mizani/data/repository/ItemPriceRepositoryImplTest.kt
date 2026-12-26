package com.mousa.mizani.data.repository

import com.mousa.mizani.data.database.dao.ItemPriceHistoryDao
import com.mousa.mizani.data.database.entities.ItemPriceRecord
import com.mousa.mizani.domain.repository.ItemPrice
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.mockingDetails
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import java.util.Date
import java.util.Locale

/** Stored item names must not depend on the language: Turkish lowercases "I" to a dotless i. */
class ItemPriceRepositoryImplTest {

    private val dao = mock(ItemPriceHistoryDao::class.java)
    private val repository = ItemPriceRepositoryImpl(dao)
    private lateinit var originalLocale: Locale

    @Before
    fun setUp() {
        originalLocale = Locale.getDefault()
        Locale.setDefault(Locale.forLanguageTag("tr-TR"))
    }

    @After
    fun tearDown() {
        Locale.setDefault(originalLocale)
    }

    @Test
    fun `history finds every spelling of the name, independently of the locale`() = runTest {
        `when`(dao.getAllPriceRecords()).thenReturn(flowOf(listOf(saved(1, "MILK"), saved(2, "milk "), saved(3, "Bread"))))

        assertEquals(listOf(1L, 2L), repository.getHistoryForItem(" Milk ").first().map { it.id })
    }

    @Test
    fun `latest price lookup normalizes independently of the locale`() = runTest {
        repository.getLatestPriceForItem("MILK")

        verify(dao).getLatestPriceForItem("milk")
    }

    @Test
    fun `name search normalizes independently of the locale`() {
        `when`(dao.searchItemNames("mi")).thenReturn(emptyFlow())

        repository.searchItemNames("MI")

        verify(dao).searchItemNames("mi")
    }

    private val noon = Date(1_700_000_000_000L)

    private fun saved(id: Long, name: String, shop: String? = null, date: Date = noon, transactionId: Long? = null) =
        ItemPriceRecord(
            id = id, itemName = name, normalizedItemName = name.lowercase(Locale.ROOT), unitPrice = 5.05,
            storeOrVendor = shop, date = date, transactionId = transactionId
        )

    /** The ids that saving [names] replaces, and the names written. */
    private suspend fun savePrices(old: List<ItemPriceRecord>, vararg names: String, transactionId: Long? = null): Pair<List<Long>, List<String>> {
        `when`(dao.getAllPriceRecordsSnapshot()).thenReturn(old)
        repository.savePrices(names.map { ItemPrice(it, 2.49) }, noon, "JOD", "Shoneez", transactionId)
        val call = mockingDetails(dao).invocations.single { it.method.name == "replaceRecords" }
        @Suppress("UNCHECKED_CAST")
        return (call.arguments[0] as List<Long>) to (call.arguments[1] as List<ItemPriceRecord>).map { it.itemName }
    }

    @Test
    fun `saving the same shop and day again replaces the price`() = runTest {
        val old = listOf(
            saved(1, "Chicken", "shoneez "),
            saved(2, "Chicken", "Other shop"),
            saved(3, "Chicken", "Shoneez", Date(noon.time - 3 * 86_400_000L)),
            saved(4, "Milk", "Shoneez")
        )

        assertEquals(listOf(1L) to listOf("Chicken"), savePrices(old, " Chicken "))
    }

    @Test
    fun `a price saved without a shop that day is replaced, not repeated`() = runTest {
        val old = listOf(saved(1, "دجاج تمام"), saved(2, "دجاج تمام", "Other shop"))

        assertEquals(listOf(1L) to listOf("دجاج  تمام"), savePrices(old, "دجاج  تمام"))
    }

    @Test
    fun `adding a price without a shop corrects the latest one that day and keeps its shop`() = runTest {
        `when`(dao.getAllPriceRecordsSnapshot()).thenReturn(
            listOf(saved(1, "Milk", "Other shop", Date()), saved(2, "Milk", "Shoneez", Date()))
        )

        repository.recordItemPrice("milk", 1.2, "JOD", null, null)

        val call = mockingDetails(dao).invocations.single { it.method.name == "replaceRecords" }
        @Suppress("UNCHECKED_CAST")
        val written = (call.arguments[1] as List<ItemPriceRecord>).single()
        assertEquals(listOf(2L), call.arguments[0])
        assertEquals("Shoneez", written.storeOrVendor)
    }

    @Test
    fun `the receipt of an expense replaces what that expense saved before`() = runTest {
        val old = listOf(saved(1, "Chicken", transactionId = 531, date = Date(noon.time + 86_400_000L)))

        assertEquals(listOf(1L) to listOf("Chicken"), savePrices(old, "Chicken", transactionId = 531))
    }

    @Test
    fun `an item listed twice on one receipt is saved once`() = runTest {
        assertEquals(emptyList<Long>() to listOf("Bread"), savePrices(emptyList(), "Bread", "bread"))
    }
}
