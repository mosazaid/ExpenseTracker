package com.mousa.mizani.data.repository

import com.mousa.mizani.data.database.dao.ItemPriceHistoryDao
import com.mousa.mizani.data.database.entities.ItemPriceRecord
import com.mousa.mizani.domain.repository.IItemPriceRepository
import com.mousa.mizani.domain.repository.ItemPrice
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ItemPriceRepositoryImpl @Inject constructor(
    private val dao: ItemPriceHistoryDao
) : IItemPriceRepository {

    override fun getAllPriceRecords(): Flow<List<ItemPriceRecord>> = dao.getAllPriceRecords()

    override fun getHistoryForItem(itemName: String): Flow<List<ItemPriceRecord>> {
        val normalized = itemName.trim().lowercase(Locale.ROOT)
        return dao.getHistoryForItem(normalized)
    }

    override suspend fun getLatestPriceForItem(itemName: String): ItemPriceRecord? {
        val normalized = itemName.trim().lowercase(Locale.ROOT)
        return dao.getLatestPriceForItem(normalized)
    }

    override fun searchItemNames(query: String): Flow<List<String>> {
        val normalized = query.trim().lowercase(Locale.ROOT)
        return dao.searchItemNames(normalized)
    }

    override fun getLatestTrackedItems(): Flow<List<ItemPriceRecord>> = dao.getLatestTrackedItems()

    override suspend fun recordItemPrice(
        itemName: String,
        unitPrice: Double,
        currency: String,
        storeOrVendor: String?,
        notes: String?
    ) = save(listOf(record(ItemPrice(itemName, unitPrice), Date(), currency, storeOrVendor, notes = notes)))

    override suspend fun savePrices(
        prices: List<ItemPrice>,
        date: Date,
        currency: String,
        storeOrVendor: String?,
        transactionId: Long?
    ) = save(prices.map { record(it, date, currency, storeOrVendor, transactionId) })

    private fun record(
        price: ItemPrice,
        date: Date,
        currency: String,
        shop: String?,
        transactionId: Long? = null,
        notes: String? = null
    ) = ItemPriceRecord(
        itemName = price.name.trim(),
        normalizedItemName = normalize(price.name),
        unitPrice = price.unitPrice,
        currency = currency,
        transactionId = transactionId,
        storeOrVendor = shop?.trim().takeIf { !it.isNullOrBlank() },
        date = date,
        notes = notes?.trim().takeIf { !it.isNullOrBlank() }
    )

    private suspend fun save(records: List<ItemPriceRecord>) {
        val unique = records.distinctBy { it.normalizedItemName }
        val replaced = dao.getAllPriceRecordsSnapshot().filter { old -> unique.any { it.replaces(old) } }
        dao.replaceRecords(replaced.map { it.id }, unique)
    }

    private fun ItemPriceRecord.replaces(old: ItemPriceRecord): Boolean {
        if (normalizedItemName != old.normalizedItemName) return false
        val isSameExpense = transactionId != null && transactionId == old.transactionId
        val isSameTrip = date.day() == old.date.day() && normalize(storeOrVendor) == normalize(old.storeOrVendor)
        return isSameExpense || isSameTrip
    }

    private fun normalize(text: String?): String = text.orEmpty().trim().lowercase(Locale.ROOT)

    private fun Date.day(): LocalDate = toInstant().atZone(ZoneId.systemDefault()).toLocalDate()

    override suspend fun deleteRecord(id: Long) = dao.deleteById(id)
}

