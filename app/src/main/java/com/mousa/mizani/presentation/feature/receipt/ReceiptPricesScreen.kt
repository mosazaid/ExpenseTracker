package com.mousa.mizani.presentation.feature.receipt

import android.app.DatePickerDialog
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.mousa.mizani.R
import com.mousa.mizani.core.time.DateUtils
import com.mousa.mizani.presentation.common.AppTopBar
import com.mousa.mizani.presentation.feature.add_transaction.components.ReceiptAttachmentSection
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Shows the items read from a receipt; the user names them and ticks which prices to keep.
 * Without a [transactionId] it first asks for a photo, or takes items by hand.
 */
@Composable
fun ReceiptPricesScreen(
    navController: NavController,
    transactionId: Long? = null,
    viewModel: ReceiptPricesViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    LaunchedEffect(transactionId) { viewModel.start(transactionId) }

    Scaffold(
        topBar = {
            AppTopBar(title = stringResource(R.string.receipt_title), navController = navController, canNavigateBack = true)
        },
        bottomBar = {
            if (state.status == ReceiptStatus.REVIEW) {
                SaveBar(state) {
                    viewModel.save { count ->
                        val text = count?.let { context.resources.getQuantityString(R.plurals.receipt_saved, it, it) }
                            ?: context.getString(R.string.receipt_save_failed)
                        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
                        if (count != null) navController.popBackStack()
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (state.status) {
                ReceiptStatus.CHOOSE_PHOTO -> choosePhoto(R.string.receipt_choose_intro, viewModel)
                ReceiptStatus.UNREADABLE -> choosePhoto(R.string.receipt_unreadable, viewModel)
                ReceiptStatus.READING -> item { Reading() }
                ReceiptStatus.REVIEW -> review(state, viewModel)
            }
        }
    }
}

private fun LazyListScope.choosePhoto(message: Int, viewModel: ReceiptPricesViewModel) {
    item { Text(stringResource(message), style = MaterialTheme.typography.bodyMedium) }
    item { ReceiptAttachmentSection(receiptImagePath = null, onReceiptImageSelected = viewModel::readPhoto, onRemoveReceipt = {}) }
    item {
        OutlinedButton(onClick = viewModel::enterByHand, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.receipt_by_hand))
        }
    }
}

@Composable
private fun Reading() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        CircularProgressIndicator()
        Text(stringResource(R.string.receipt_reading), style = MaterialTheme.typography.bodyMedium)
    }
}

private fun LazyListScope.review(state: ReceiptPricesUiState, viewModel: ReceiptPricesViewModel) {
    item { Text(stringResource(R.string.receipt_review_intro), style = MaterialTheme.typography.bodyMedium) }
    item { ShopAndDate(state, viewModel) }
    items(state.rows, key = { it.id }) { row ->
        ReceiptRowCard(row, state.currency, state.suggestionsFor(row.name), viewModel)
    }
    item {
        OutlinedButton(onClick = viewModel::addRow, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.receipt_add_item))
        }
    }
}

@Composable
private fun ShopAndDate(state: ReceiptPricesUiState, viewModel: ReceiptPricesViewModel) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = state.shop,
            onValueChange = viewModel::setShop,
            label = { Text(stringResource(R.string.tools_price_store_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedButton(
            onClick = {
                val day = Calendar.getInstance().apply { time = state.date }
                DatePickerDialog(
                    context,
                    { _, year, month, dayOfMonth -> viewModel.setDate(state.date.onDay(year, month, dayOfMonth)) },
                    day.get(Calendar.YEAR), day.get(Calendar.MONTH), day.get(Calendar.DAY_OF_MONTH)
                ).show()
            }
        ) {
            Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(DateUtils.formatDate(state.date))
        }
    }
}

private fun Date.onDay(year: Int, month: Int, day: Int): Date =
    Calendar.getInstance().also { it.time = this; it.set(year, month, day) }.time

@Composable
private fun ReceiptRowCard(
    row: ReceiptRow,
    currency: String,
    suggestions: List<String>,
    viewModel: ReceiptPricesViewModel
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            row.strip?.let { strip ->
                Image(
                    bitmap = remember(strip) { strip.asImageBitmap() },
                    contentDescription = stringResource(R.string.receipt_strip),
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                val keep = if (row.name.isBlank()) stringResource(R.string.receipt_keep_unnamed) else stringResource(R.string.receipt_keep, row.name)
                Checkbox(
                    checked = row.isSelected,
                    onCheckedChange = { viewModel.setSelected(row.id, it) },
                    modifier = Modifier.semantics { contentDescription = keep }
                )
                OutlinedTextField(
                    value = row.name,
                    onValueChange = { viewModel.setName(row.id, it) },
                    label = { Text(stringResource(R.string.tools_price_item_name)) },
                    isError = row.isSelected && row.name.isBlank(),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Suggestions(suggestions) { viewModel.setName(row.id, it) }
            OutlinedTextField(
                value = row.price,
                onValueChange = { viewModel.setPrice(row.id, it) },
                label = { Text(stringResource(R.string.receipt_unit_price, currency)) },
                isError = row.isSelected && row.unitPrice == null,
                supportingText = { PriceNote(row) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun Suggestions(names: List<String>, onPick: (String) -> Unit) {
    if (names.isEmpty()) return
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        names.forEach { name -> SuggestionChip(onClick = { onPick(name) }, label = { Text(name, maxLines = 1) }) }
    }
}

/** What the receipt printed for the line, or a request to check it when the sum does not hold. */
@Composable
private fun PriceNote(row: ReceiptRow) {
    if (!row.isVerified) {
        Text(stringResource(R.string.receipt_check_price), color = MaterialTheme.colorScheme.error)
        return
    }
    val quantity = row.quantity ?: return
    val total = row.total ?: return
    Text(stringResource(R.string.receipt_line_sum, plain(quantity), String.format(Locale.US, "%.3f", total)))
}

private fun plain(quantity: Double): String =
    String.format(Locale.US, "%.3f", quantity).trimEnd('0').trimEnd('.')

@Composable
private fun SaveBar(state: ReceiptPricesUiState, onSave: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
        if (state.selectedCount > 0 && !state.canSave && !state.isSaving) {
            Text(
                stringResource(R.string.receipt_incomplete),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
        Button(onClick = onSave, enabled = state.canSave, modifier = Modifier.fillMaxWidth()) {
            Text(
                if (state.selectedCount == 0) stringResource(R.string.receipt_tick_first)
                else pluralStringResource(R.plurals.receipt_save, state.selectedCount, state.selectedCount)
            )
        }
    }
}
