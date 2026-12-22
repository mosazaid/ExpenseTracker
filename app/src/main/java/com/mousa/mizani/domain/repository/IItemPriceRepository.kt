package com.mousa.mizani.domain.repository

import com.mousa.mizani.data.database.entities.ItemPriceRecord
import kotlinx.coroutines.flow.Flow
import java.util.Date

/** One item's price as bought in an expense. */
data class ItemPrice(val name: String, val unitPrice: Double, val subCategoryId: Long? = null)

interface IItemPriceRepository {
    fun getAllPriceRecords(): Flow<List<ItemPriceRecord>>
    fun getHistoryForItem(itemName: String): Flow<List<ItemPriceRecord>>
    suspend fun getLatestPriceForItem(itemName: String): ItemPriceRecord?
    fun searchItemNames(query: String): Flow<List<String>>
    fun getLatestTrackedItems(): Flow<List<ItemPriceRecord>>
    suspend fun recordItemPrice(
        itemName: String,
        unitPrice: Double,
        currency: String = "JOD",
        subCategoryId: Long? = null,
        transactionId: Long? = null,
        storeOrVendor: String? = null,
        notes: String? = null
    ): Long
    /** Makes [prices] the only prices held for this expense, so saving it again adds no copies. */
    suspend fun replacePricesForTransaction(
        transactionId: Long,
        date: Date,
        currency: String,
        prices: List<ItemPrice>
    )
    suspend fun deleteRecord(id: Long)
}

