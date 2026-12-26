package com.mousa.mizani.presentation.feature.receipt

import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mousa.mizani.data.preferences.ReceiptMemory
import com.mousa.mizani.data.receipt.ReceiptReader
import com.mousa.mizani.data.receipt.ScannedReceipt
import com.mousa.mizani.domain.receipt.ItemNameKey
import com.mousa.mizani.domain.repository.IItemPriceRepository
import com.mousa.mizani.domain.repository.ITransactionRepository
import com.mousa.mizani.domain.repository.ItemPrice
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Date
import java.util.Locale
import javax.inject.Inject

/** One item to review. [quantity] and [total] are as printed; null for an item added by hand. */
data class ReceiptRow(
    val id: Int,
    val code: String? = null,
    val name: String = "",
    val price: String = "",
    val quantity: Double? = null,
    val total: Double? = null,
    val isVerified: Boolean = true,
    val isSelected: Boolean = false,
    val strip: Bitmap? = null
) {
    val unitPrice: Double? get() = price.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }
    val isComplete: Boolean get() = name.isNotBlank() && unitPrice != null
}

enum class ReceiptStatus { CHOOSE_PHOTO, READING, REVIEW, UNREADABLE }

data class ReceiptPricesUiState(
    val status: ReceiptStatus = ReceiptStatus.CHOOSE_PHOTO,
    val rows: List<ReceiptRow> = emptyList(),
    val shop: String = "",
    val date: Date = Date(),
    val currency: String = "JOD",
    val transactionId: Long? = null,
    val taxNumber: String? = null,
    val knownNames: List<String> = emptyList(),
    val isSaving: Boolean = false
) {
    private val selected: List<ReceiptRow> get() = rows.filter { it.isSelected }
    val selectedCount: Int get() = selected.size
    val canSave: Boolean get() = !isSaving && selected.isNotEmpty() && selected.all { it.isComplete }

    fun withRow(id: Int, change: (ReceiptRow) -> ReceiptRow) = copy(rows = rows.map { if (it.id == id) change(it) else it })

    /** Naming an unnamed item means the user wants it, so it is ticked too. */
    fun withName(id: Int, name: String) = withRow(id) { row ->
        val isSelected = name.isNotBlank() && (row.isSelected || row.name.isBlank())
        row.copy(name = name, isSelected = isSelected)
    }

    fun withNewRow() = copy(rows = rows + ReceiptRow(id = (rows.maxOfOrNull { it.id } ?: 0) + 1))

    fun pricesToSave(): List<ItemPrice> = selected.mapNotNull { row -> row.unitPrice?.let { ItemPrice(row.name.trim(), it) } }

    fun namesToRemember(): Map<String, String> =
        selected.mapNotNull { row -> row.code?.let { it to row.name.trim() } }.toMap()

    fun suggestionsFor(name: String): List<String> {
        val typed = name.trim()
        if (typed.isEmpty() || knownNames.any { it.equals(typed, ignoreCase = true) }) return emptyList()
        return knownNames.filter { it.contains(typed, ignoreCase = true) }.take(MAX_SUGGESTIONS)
    }

    private companion object {
        const val MAX_SUGGESTIONS = 3
    }
}

/** Reads a receipt photo and lets the user choose which item prices to keep (ADR-011). */
@HiltViewModel
class ReceiptPricesViewModel @Inject constructor(
    private val reader: ReceiptReader,
    private val memory: ReceiptMemory,
    private val itemPrices: IItemPriceRepository,
    private val transactions: ITransactionRepository
) : ViewModel() {

    private val _state = MutableStateFlow(ReceiptPricesUiState())
    val state: StateFlow<ReceiptPricesUiState> = _state.asStateFlow()

    private var isStarted = false

    /** Opens the photo of an expense, once; a rotation keeps what the user typed. */
    fun start(transactionId: Long?) {
        if (isStarted) return
        isStarted = true
        viewModelScope.launch {
            val names = itemPrices.getAllPriceRecords().first().map { it.itemName }.distinctBy(ItemNameKey::of)
            _state.update { it.copy(knownNames = names) }
            val expense = transactionId?.let { transactions.getTransactionById(it) } ?: return@launch
            _state.update { it.copy(transactionId = expense.id, date = expense.date, currency = expense.currency) }
            expense.receiptImagePath?.let { path -> show { reader.read(path) } }
        }
    }

    fun readPhoto(uri: Uri) {
        viewModelScope.launch { show { reader.read(uri) } }
    }

    fun enterByHand() = _state.update { it.copy(status = ReceiptStatus.REVIEW).withNewRow() }

    fun addRow() = _state.update { it.withNewRow() }

    fun setName(id: Int, name: String) = _state.update { it.withName(id, name) }

    fun setPrice(id: Int, price: String) = _state.update { state -> state.withRow(id) { it.copy(price = price) } }

    fun setSelected(id: Int, selected: Boolean) =
        _state.update { state -> state.withRow(id) { it.copy(isSelected = selected) } }

    fun setShop(shop: String) = _state.update { it.copy(shop = shop) }

    fun setDate(date: Date) = _state.update { it.copy(date = date) }

    /** [onDone] gets the number of saved prices, or null when saving failed. */
    fun save(onDone: (Int?) -> Unit) {
        val state = _state.value
        if (!state.canSave) return
        _state.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val prices = state.pricesToSave()
            val isSaved = attempt("Prices not saved") {
                itemPrices.savePrices(prices, state.date, state.currency, state.shop, state.transactionId)
            } != null
            if (isSaved) {
                attempt("Item names not remembered") { memory.remember(state.namesToRemember(), state.taxNumber, state.shop) }
            }
            _state.update { it.copy(isSaving = false) }
            onDone(prices.size.takeIf { isSaved })
        }
    }

    private suspend fun show(read: suspend () -> ScannedReceipt?) {
        _state.update { it.copy(status = ReceiptStatus.READING) }
        val receipt = attempt("Receipt not read") { read() }
        if (receipt == null || receipt.items.isEmpty()) {
            _state.update { it.copy(status = ReceiptStatus.UNREADABLE) }
            return
        }
        val names = memory.namesFor(receipt.items.mapNotNull { it.item.code }, receipt.taxNumber)
        val shop = memory.shopFor(receipt.taxNumber)
        _state.update { state ->
            state.copy(
                status = ReceiptStatus.REVIEW,
                rows = toRows(receipt, names),
                shop = shop ?: state.shop,
                taxNumber = receipt.taxNumber
            )
        }
    }

    private fun toRows(receipt: ScannedReceipt, names: Map<String, String>): List<ReceiptRow> =
        receipt.items.mapIndexed { index, scanned ->
            val item = scanned.item
            val known = item.code?.let { names[it] }
            ReceiptRow(
                id = index + 1,
                code = item.code,
                name = known ?: item.name,
                price = String.format(Locale.US, "%.3f", item.unitPrice),
                quantity = item.quantity,
                total = item.total,
                isVerified = item.isVerified,
                isSelected = known != null && item.isVerified,
                strip = scanned.strip
            )
        }

    private suspend fun <T> attempt(failure: String, block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("ReceiptPrices", failure, e)
        null
    }
}
