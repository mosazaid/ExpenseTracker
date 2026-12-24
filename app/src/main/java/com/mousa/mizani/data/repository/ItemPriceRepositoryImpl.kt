package com.mousa.mizani.data.repository

import com.mousa.mizani.data.database.dao.ItemPriceHistoryDao
import com.mousa.mizani.data.database.entities.ItemPriceRecord
import com.mousa.mizani.domain.receipt.ItemNameKey
import com.mousa.mizani.domain.repository.IItemPriceRepository
import com.mousa.mizani.domain.repository.ItemPrice
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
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
        val key = ItemNameKey.of(itemName)
        return dao.getAllPriceRecords().map { records -> records.filter { ItemNameKey.of(it.itemName) == key } }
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
        val saved = dao.getAllPriceRecordsSnapshot()
        val replacements = records.distinctBy { ItemNameKey.of(it.itemName) }.map { it to replacedBy(it, saved) }
        dao.replaceRecords(
            replacedIds = replacements.flatMap { (_, old) -> old.map { it.id } },
            records = replacements.map { (new, old) ->
                new.copy(storeOrVendor = new.storeOrVendor ?: old.firstNotNullOfOrNull { it.storeOrVendor })
            }
        )
    }

    /** The same item from the same expense, or from the same day and shop. A missing shop fits any shop. */
    private fun replacedBy(new: ItemPriceRecord, saved: List<ItemPriceRecord>): List<ItemPriceRecord> {
        val sameItem = saved.filter { ItemNameKey.of(it.itemName) == ItemNameKey.of(new.itemName) }
        val sameExpense = sameItem.filter { new.transactionId != null && it.transactionId == new.transactionId }
        val sameDay = sameItem.filter { it.date.day() == new.date.day() }
        val sameTrip = if (new.storeOrVendor == null) {
            listOfNotNull(sameDay.maxByOrNull { it.id })
        } else {
            sameDay.filter { it.storeOrVendor == null || normalize(it.storeOrVendor) == normalize(new.storeOrVendor) }
        }
        return (sameExpense + sameTrip).distinctBy { it.id }
    }

    private fun normalize(text: String?): String = text.orEmpty().trim().lowercase(Locale.ROOT)

    private fun Date.day(): LocalDate = toInstant().atZone(ZoneId.systemDefault()).toLocalDate()

    override suspend fun deleteRecord(id: Long) = dao.deleteById(id)

    override suspend fun deleteAllRecords() = dao.deleteAllRecords()
}

