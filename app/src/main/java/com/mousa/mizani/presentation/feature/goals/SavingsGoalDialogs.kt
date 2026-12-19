package com.mousa.mizani.presentation.feature.goals

import android.app.DatePickerDialog
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mousa.mizani.R
import com.mousa.mizani.core.format.CurrencyUtils
import com.mousa.mizani.core.time.DateUtils
import com.mousa.mizani.domain.goals.SavingsGoal
import java.util.Calendar
import java.util.Date

internal val GOAL_EMOJIS = listOf("🚗", "✈️", "🕋", "🏠", "💍", "🎓", "📱", "🛟", "🎯")

/** Add or edit a goal: name, emoji, target and an optional date. */
@Composable
internal fun GoalEditorDialog(initial: SavingsGoal, onSave: (SavingsGoal) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(initial.name) }
    var emoji by remember { mutableStateOf(initial.emoji) }
    var target by remember { mutableStateOf(if (initial.target > 0) java.math.BigDecimal.valueOf(initial.target).stripTrailingZeros().toPlainString() else "") }
    var dateMillis by remember { mutableStateOf(initial.targetDateMillis) }
    val targetValue = target.toDoubleOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (initial.id == 0L) R.string.goal_new else R.string.goal_edit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GOAL_EMOJIS.forEach { option ->
                        FilterChip(selected = emoji == option, onClick = { emoji = option }, label = { Text(option) })
                    }
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(stringResource(R.string.goal_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = target,
                    onValueChange = { target = CurrencyUtils.cleanDecimalInput(it) },
                    label = { Text(stringResource(R.string.goal_target)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        val start = Calendar.getInstance().apply { timeInMillis = dateMillis ?: System.currentTimeMillis() }
                        DatePickerDialog(context, { _, y, m, d ->
                            dateMillis = Calendar.getInstance().apply { set(y, m, d, 12, 0, 0) }.timeInMillis
                        }, start.get(Calendar.YEAR), start.get(Calendar.MONTH), start.get(Calendar.DAY_OF_MONTH)).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(dateMillis?.let { stringResource(R.string.goal_by_date, DateUtils.formatDate(Date(it))) } ?: stringResource(R.string.goal_pick_date))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { targetValue?.let { onSave(initial.copy(name = name, emoji = emoji, target = it, targetDateMillis = dateMillis)) } },
                enabled = name.isNotBlank() && (targetValue ?: 0.0) > 0.0
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

/** Set vault money aside for a goal, or take some back. */
@Composable
internal fun SetAsideDialog(goal: SavingsGoal, free: Double, onConfirm: (Double) -> Unit, onDismiss: () -> Unit) {
    var amount by remember { mutableStateOf("") }
    val value = amount.toDoubleOrNull() ?: 0.0
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${goal.emoji} ${goal.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.goal_free_in_vault, CurrencyUtils.formatCurrency(free)))
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = CurrencyUtils.cleanDecimalInput(it) },
                    label = { Text(stringResource(R.string.goal_amount)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(value) }, enabled = value > 0.0 && value <= free + 0.0005) {
                Text(stringResource(R.string.goal_set_aside))
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onConfirm(-value) }, enabled = value > 0.0 && value <= goal.saved + 0.0005) {
                    Text(stringResource(R.string.goal_take_back))
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        }
    )
}
