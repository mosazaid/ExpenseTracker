package com.mousa.mizani.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

private val Context.receiptMemoryDataStore: DataStore<Preferences> by preferencesDataStore(name = "receipt_memory")

/** What the user called each item code, and each shop by its tax number (ADR-011). */
@Singleton
class ReceiptMemory @Inject constructor(@ApplicationContext private val context: Context) {

    suspend fun namesFor(codes: List<String>, taxNumber: String?): Map<String, String> {
        val saved = context.receiptMemoryDataStore.data.first()
        return codes.mapNotNull { code -> saved[itemKey(code, taxNumber)]?.let { code to it } }.toMap()
    }

    suspend fun shopFor(taxNumber: String?): String? =
        taxNumber?.let { context.receiptMemoryDataStore.data.first()[shopKey(it)] }

    suspend fun remember(names: Map<String, String>, taxNumber: String?, shop: String) {
        context.receiptMemoryDataStore.edit { saved ->
            names.forEach { (code, name) -> saved[itemKey(code, taxNumber)] = name }
            if (taxNumber != null && shop.isNotBlank()) saved[shopKey(taxNumber)] = shop.trim()
        }
    }

    /** A barcode means the same item everywhere; a short code only within its shop. */
    private fun itemKey(code: String, taxNumber: String?) =
        stringPreferencesKey(if (code.length >= BARCODE_LENGTH) "item_$code" else "item_${taxNumber.orEmpty()}_$code")

    private fun shopKey(taxNumber: String) = stringPreferencesKey("shop_$taxNumber")

    private companion object {
        const val BARCODE_LENGTH = 8
    }
}
