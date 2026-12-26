package com.mousa.mizani.presentation.feature.add_transaction.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mousa.mizani.R
import com.mousa.mizani.core.time.DateUtils
import com.mousa.mizani.data.database.entities.RecurrenceFrequency
import com.mousa.mizani.data.database.entities.Trip
import com.mousa.mizani.presentation.feature.currency.CurrencyPickerDropdown
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * The fields most entries never need, folded under one header (A5). The header's [summary]
 * says what the defaults are, so nothing is hidden by surprise.
 */
@Composable
internal fun MoreDetailsSection(
    expanded: Boolean,
    summary: String,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.addtx_more_details), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(
                    if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = null
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    content = content
                )
            }
        }
    }
}

/** Date and time; time defaults to now. */
@Composable
internal fun DateTimeRow(date: Date, is24Hour: Boolean, onDateChange: (Date) -> Unit) {
    val context = LocalContext.current
    val timeFormat = remember(is24Hour) { SimpleDateFormat(if (is24Hour) "HH:mm" else "hh:mm a", Locale.getDefault()) }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = {
                val current = Calendar.getInstance().apply { time = date }
                DatePickerDialog(context, { _, year, month, day ->
                    onDateChange(Calendar.getInstance().apply { time = date; set(year, month, day) }.time)
                }, current.get(Calendar.YEAR), current.get(Calendar.MONTH), current.get(Calendar.DAY_OF_MONTH)).show()
            },
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(DateUtils.formatDate(date))
        }
        OutlinedButton(
            onClick = {
                val current = Calendar.getInstance().apply { time = date }
                TimePickerDialog(context, { _, hour, minute ->
                    onDateChange(
                        Calendar.getInstance().apply {
                            time = date
                            set(Calendar.HOUR_OF_DAY, hour)
                            set(Calendar.MINUTE, minute)
                        }.time
                    )
                }, current.get(Calendar.HOUR_OF_DAY), current.get(Calendar.MINUTE), is24Hour).show()
            },
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(timeFormat.format(date))
        }
    }
}

/** Currency, and the trip this spending belongs to when there are trips. */
@Composable
internal fun CurrencyTripRow(
    currency: String,
    trips: List<Trip>,
    tripId: Long?,
    onCurrencyChange: (String) -> Unit,
    onTripChange: (Long?) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.addtx_currency_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            CurrencyPickerDropdown(selected = currency, onSelected = onCurrencyChange)
        }
        if (trips.isNotEmpty()) TripPicker(trips, tripId, onTripChange)
    }
}

@Composable
private fun TripPicker(trips: List<Trip>, tripId: Long?, onChange: (Long?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val selected = trips.find { it.id == tripId }
    Box {
        AssistChip(
            onClick = { expanded = true },
            label = {
                Text(
                    text = selected?.let { stringResource(R.string.addtx_trip_chip, it.title) } ?: stringResource(R.string.addtx_tag_trip),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.addtx_no_trip)) }, onClick = { onChange(null); expanded = false })
            trips.forEach { trip ->
                DropdownMenuItem(text = { Text("${trip.destination} - ${trip.title}") }, onClick = { onChange(trip.id); expanded = false })
            }
        }
    }
}

/** Go on to the receipt's item prices once the expense is saved (ADR-011). */
@Composable
internal fun ReadReceiptOption(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.receipt_read_after_save), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(
                stringResource(R.string.receipt_read_after_save_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Repeat this entry on a schedule; only offered for a new entry. */
@Composable
internal fun RecurringOption(
    enabled: Boolean,
    frequency: RecurrenceFrequency,
    onEnabledChange: (Boolean) -> Unit,
    onFrequencyChange: (RecurrenceFrequency) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clickable { onEnabledChange(!enabled) }
            ) {
                Icon(Icons.Outlined.Autorenew, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.make_recurring_label), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        stringResource(R.string.make_recurring_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = enabled, onCheckedChange = onEnabledChange)
            }
            if (enabled) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RecurrenceFrequency.entries.forEach { freq ->
                        FilterChip(
                            selected = frequency == freq,
                            onClick = { onFrequencyChange(freq) },
                            label = { Text(frequencyLabel(freq)) },
                            modifier = Modifier.height(34.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun frequencyLabel(frequency: RecurrenceFrequency): String = when (frequency) {
    RecurrenceFrequency.DAILY -> stringResource(R.string.freq_daily)
    RecurrenceFrequency.WEEKLY -> stringResource(R.string.freq_weekly)
    RecurrenceFrequency.MONTHLY -> stringResource(R.string.freq_monthly)
    RecurrenceFrequency.YEARLY -> stringResource(R.string.freq_yearly)
}
