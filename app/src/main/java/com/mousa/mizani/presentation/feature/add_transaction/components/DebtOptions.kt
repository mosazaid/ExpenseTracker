package com.mousa.mizani.presentation.feature.add_transaction.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.mousa.mizani.R
import com.mousa.mizani.core.format.CurrencyUtils
import com.mousa.mizani.core.time.DateUtils
import com.mousa.mizani.data.database.entities.Transaction

/** Shown for the Dept category: money lent (expense), or a repayment or loan received (income). */
@Composable
internal fun DeptCategoryOptions(
    isExpense: Boolean,
    debtorNote: String,
    isBorrowed: Boolean,
    linkedExpenseId: Long?,
    unreimbursedExpenses: List<Transaction>,
    onDebtorNoteChange: (String) -> Unit,
    onBorrowedChange: (Boolean) -> Unit,
    onLinkedExpenseChange: (Long?) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (isExpense) {
                OptionHeader(stringResource(R.string.debt_lent_header), stringResource(R.string.debt_lent_explanation))
                PersonField(debtorNote, onDebtorNoteChange, R.string.debtor_name_label, R.string.addtx_debtor_placeholder)
            } else {
                IncomeDebtOptions(
                    debtorNote, isBorrowed, linkedExpenseId, unreimbursedExpenses,
                    onDebtorNoteChange, onBorrowedChange, onLinkedExpenseChange
                )
            }
        }
    }
}

@Composable
private fun IncomeDebtOptions(
    debtorNote: String,
    isBorrowed: Boolean,
    linkedExpenseId: Long?,
    unreimbursedExpenses: List<Transaction>,
    onDebtorNoteChange: (String) -> Unit,
    onBorrowedChange: (Boolean) -> Unit,
    onLinkedExpenseChange: (Long?) -> Unit
) {
    Text(
        text = stringResource(R.string.debt_income_header),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.secondary
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = !isBorrowed, onClick = { onBorrowedChange(false) }, label = { Text(stringResource(R.string.debt_income_repayment_opt)) })
        FilterChip(selected = isBorrowed, onClick = { onBorrowedChange(true) }, label = { Text(stringResource(R.string.debt_income_borrowed_opt)) })
    }
    if (isBorrowed) {
        HintText(stringResource(R.string.debt_income_borrowed_desc))
        PersonField(debtorNote, onDebtorNoteChange, R.string.creditor_name_label, R.string.addtx_creditor_placeholder)
    } else {
        HintText(stringResource(R.string.debt_income_repayment_desc))
        LinkedExpensePicker(linkedExpenseId, unreimbursedExpenses, onLinkedExpenseChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LinkedExpensePicker(
    linkedExpenseId: Long?,
    expenses: List<Transaction>,
    onChange: (Long?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val linked = expenses.find { it.id == linkedExpenseId }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
        OutlinedTextField(
            value = linked?.let { "${personOrDescription(it)} — ${CurrencyUtils.formatCurrency(it.amount)}" }
                ?: stringResource(R.string.link_to_expense_optional),
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.link_to_expense_debt)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true).fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.none_opt)) },
                onClick = { onChange(null); expanded = false }
            )
            expenses.forEach { expense ->
                DropdownMenuItem(
                    text = {
                        Text(
                            "${DateUtils.formatDate(expense.date)} — ${personOrDescription(expense)} — " +
                                CurrencyUtils.formatCurrency(expense.amount)
                        )
                    },
                    onClick = { onChange(expense.id); expanded = false }
                )
            }
        }
    }
}

private fun personOrDescription(expense: Transaction): String =
    expense.debtorNote?.ifBlank { expense.description } ?: expense.description

/** For any other expense: someone will pay this back. */
@Composable
internal fun SomeoneOwesOption(awaiting: Boolean, debtorNote: String, onAwaitingChange: (Boolean) -> Unit, onDebtorNoteChange: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.addtx_someone_owes_title), style = MaterialTheme.typography.bodyMedium)
            HintText(stringResource(R.string.addtx_someone_owes_desc))
        }
        Switch(checked = awaiting, onCheckedChange = onAwaitingChange)
    }
    if (awaiting) {
        OutlinedTextField(
            value = debtorNote,
            onValueChange = onDebtorNoteChange,
            label = { Text(stringResource(R.string.addtx_who_owes_label)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun OptionHeader(title: String, description: String) {
    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
    HintText(description)
}

@Composable
private fun HintText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
}

@Composable
private fun PersonField(value: String, onChange: (String) -> Unit, labelRes: Int, placeholderRes: Int) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(labelRes)) },
        placeholder = { Text(stringResource(placeholderRes)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth()
    )
}
