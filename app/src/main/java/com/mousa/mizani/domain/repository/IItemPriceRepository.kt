package com.mousa.mizani.domain.repository

import com.mousa.mizani.data.database.entities.ItemPriceRecord
import kotlinx.coroutines.flow.Flow
import java.util.Date

/** The price of one unit or kilo of an item. */
data class ItemPrice(val name: String, val unitPrice: Double)

interface IItemPriceRepository {
    fun getAllPriceRecords(): Flow<List<ItemPriceRecord>>
    fun getHistoryForItem(itemName: String): Flow<List<ItemPriceRecord>>
    suspend fun getLatestPriceForItem(itemName: String): ItemPriceRecord?
    fun searchItemNames(query: String): Flow<List<String>>
    fun getLatestTrackedItems(): Flow<List<ItemPriceRecord>>
    /** Records one price for today. */
    suspend fun recordItemPrice(
        itemName: String,
        unitPrice: Double,
        currency: String = "JOD",
        storeOrVendor: String? = null,
        notes: String? = null
    )

    /**
     * Saves the prices of one shopping trip. An item (see ItemNameKey) has one price per shop and day, and one per
     * expense, so saving the same receipt again corrects its prices instead of adding copies.
     */
    suspend fun savePrices(
        prices: List<ItemPrice>,
        date: Date,
        currency: String,
        storeOrVendor: String?,
        transactionId: Long?
    )
    suspend fun deleteRecord(id: Long)
    suspend fun deleteAllRecords()
}

