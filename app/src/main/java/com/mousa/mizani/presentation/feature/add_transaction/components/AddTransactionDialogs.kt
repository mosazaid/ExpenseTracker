package com.mousa.mizani.presentation.feature.add_transaction.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mousa.mizani.R
import com.mousa.mizani.data.database.entities.RecurringTransaction
import com.mousa.mizani.core.format.CurrencyUtils
import com.mousa.mizani.core.time.DateUtils
import com.mousa.mizani.domain.calculator.LeftoverChoice
import java.util.Date

/** Wallet and vault can never go below zero. */
@Composable
internal fun StrictInsufficientDialog(accountName: String, available: Double, amount: Double, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.strict_insufficient_balance_title)) },
        text = {
            Text(
                stringResource(
                    R.string.strict_insufficient_balance_desc,
                    accountName,
                    CurrencyUtils.formatCurrency(available),
                    CurrencyUtils.formatCurrency(amount)
                )
            )
        },
        confirmButton = { Button(onClick = onDismiss) { Text(stringResource(R.string.ok)) } }
    )
}

/** Cash and Bank may go below zero once the user agrees. */
@Composable
internal fun InsufficientBalanceDialog(
    accountName: String,
    available: Double,
    onAllowNegative: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.addtx_insufficient_title)) },
        text = {
            Text(stringResource(R.string.addtx_insufficient_desc, accountName, CurrencyUtils.formatCurrency(available)))
        },
        confirmButton = { TextButton(onClick = onAllowNegative) { Text(stringResource(R.string.addtx_allow_negative)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

/** Asked when a salary is typed by hand while the recurring [item] is due. */
@Composable
internal fun DueSalaryDialog(
    item: RecurringTransaction,
    onSame: () -> Unit,
    onDifferent: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.due_salary_question_title)) },
        text = {
            Text(
                stringResource(
                    R.string.due_salary_question_desc,
                    item.description,
                    CurrencyUtils.formatCurrency(item.amount),
                    DateUtils.formatDate(item.nextDueDate)
                )
            )
        },
        confirmButton = { Button(onClick = onSame) { Text(stringResource(R.string.due_salary_question_same)) } },
        dismissButton = {
            TextButton(onClick = onDifferent) { Text(stringResource(R.string.due_salary_question_different)) }
        }
    )
}

/** Asked when a salary is recorded: does it start a new salary period? */
@Composable
internal fun StartNewSalaryDialog(
    salaryDate: Date,
    previousPeriodSaved: Double?,
    choice: LeftoverChoice,
    onChoiceChange: (LeftoverChoice) -> Unit,
    onStartNew: () -> Unit,
    onJustIncome: () -> Unit,
    onDismiss: () -> Unit
) {
    val saved = previousPeriodSaved ?: 0.0
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.start_new_month_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.start_new_month_desc, DateUtils.formatDate(salaryDate)))
                if (saved > 0.0) {
                    LeftoverOptions(saved, choice, onChoiceChange)
                } else if (saved < 0.0) {
                    CarryForwardOption(saved, choice == LeftoverChoice.CARRY) {
                        onChoiceChange(if (it) LeftoverChoice.CARRY else LeftoverChoice.NONE)
                    }
                } else {
                    Text(
                        stringResource(R.string.no_savings_to_carry),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
        },
        confirmButton = { Button(onClick = onStartNew) { Text(stringResource(R.string.btn_yes_start_new_month)) } },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                TextButton(onClick = onJustIncome) { Text(stringResource(R.string.btn_no_just_income)) }
            }
        }
    )
}

/** What to do with a positive leftover: keep it in the new salary, or move it out of the bank (C4). */
@Composable
private fun LeftoverOptions(saved: Double, choice: LeftoverChoice, onChoiceChange: (LeftoverChoice) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            stringResource(R.string.leftover_question, CurrencyUtils.formatCurrency(saved)),
            style = MaterialTheme.typography.bodyMedium
        )
        LeftoverChoice.entries.forEach { option ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().selectable(selected = choice == option, onClick = { onChoiceChange(option) })
            ) {
                RadioButton(selected = choice == option, onClick = { onChoiceChange(option) })
                Text(stringResource(option.labelRes()), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

private fun LeftoverChoice.labelRes(): Int = when (this) {
    LeftoverChoice.CARRY -> R.string.leftover_carry
    LeftoverChoice.VAULT -> R.string.leftover_vault
    LeftoverChoice.WALLET -> R.string.leftover_wallet
    LeftoverChoice.NONE -> R.string.leftover_none
}

@Composable
private fun CarryForwardOption(saved: Double, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Column {
            Text(stringResource(R.string.bring_previous_balance))
            Text(
                stringResource(R.string.adds_from_current_savings, formatSignedAmount(saved)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
    }
}

@Composable
internal fun SalaryReminderDialog(dayOfMonth: Int, onYes: () -> Unit, onNo: () -> Unit) {
    AlertDialog(
        onDismissRequest = onNo,
        title = { Text(stringResource(R.string.addtx_salary_reminder_title)) },
        text = { Text(stringResource(R.string.addtx_salary_reminder_desc, dayOfMonth)) },
        confirmButton = { TextButton(onClick = onYes) { Text(stringResource(R.string.addtx_salary_reminder_yes)) } },
        dismissButton = { TextButton(onClick = onNo) { Text(stringResource(R.string.addtx_salary_reminder_no)) } }
    )
}

/** The user pastes a bank SMS, for example one received on another phone. */
@Composable
internal fun PasteSmsDialog(onParse: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.addtx_sms_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.addtx_sms_dialog_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text(stringResource(R.string.addtx_sms_placeholder)) },
                    modifier = Modifier.fillMaxWidth().height(120.dp),
                    maxLines = 5
                )
            }
        },
        confirmButton = {
            Button(onClick = { onParse(text) }, enabled = text.isNotBlank()) {
                Text(stringResource(R.string.addtx_sms_parse))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

private fun formatSignedAmount(amount: Double): String {
    val prefix = if (amount >= 0) "+" else ""
    return prefix + CurrencyUtils.formatCurrency(amount)
}
