package com.mousa.mizani.presentation.feature.loans

import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.res.pluralStringResource
import com.mousa.mizani.presentation.common.accountTypeLabelRes
import com.mousa.mizani.presentation.common.MessageText
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.mousa.mizani.R
import com.mousa.mizani.core.format.CurrencyUtils
import com.mousa.mizani.core.time.DateUtils
import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.presentation.common.AppTopBar
import com.mousa.mizani.presentation.theme.FinancePositive
import com.mousa.mizani.presentation.theme.withTabularNums


@Composable
internal fun RecordDebtPaymentDialog(
    item: DebtItemUiModel,
    onDismiss: () -> Unit,
    onConfirm: (amount: Double, account: AccountType) -> Unit
) {
    var amountText by remember {
        mutableStateOf(String.format(java.util.Locale.US, "%.2f", item.remainingAmount))
    }
    var selectedAccount by remember { mutableStateOf(AccountType.CASH) }
    var errorMessage by remember { mutableStateOf<MessageText?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.Payments,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = stringResource(R.string.debt_record_payment_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = stringResource(R.string.debt_record_payment_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Debtor & Remaining Summary Banner
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.debtorName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${stringResource(R.string.debt_remaining_label, CurrencyUtils.formatCurrency(item.remainingAmount))}",
                            style = MaterialTheme.typography.labelMedium.withTabularNums(),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Amount Input
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        errorMessage = null
                    },
                    label = { Text(stringResource(R.string.debt_payment_amount_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = errorMessage != null,
                    supportingText = errorMessage?.let { { Text(it.asString()) } },
                    modifier = Modifier.fillMaxWidth()
                )

                // Quick Chip: Pay Full Remaining
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    SuggestionChip(
                        onClick = {
                            amountText = String.format(java.util.Locale.US, "%.2f", item.remainingAmount)
                            errorMessage = null
                        },
                        label = {
                            Text(
                                stringResource(
                                    R.string.debt_quick_full_pay,
                                    CurrencyUtils.formatCurrency(item.remainingAmount)
                                ),
                                style = MaterialTheme.typography.labelSmall.withTabularNums()
                            )
                        }
                    )
                }

                // Account Selection: Cash vs Bank
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.debt_payment_account_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedAccount == AccountType.CASH,
                            onClick = { selectedAccount = AccountType.CASH },
                            label = { Text(stringResource(R.string.account_cash)) },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = selectedAccount == AccountType.BANK,
                            onClick = { selectedAccount = AccountType.BANK },
                            label = { Text(stringResource(R.string.account_bank)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val entered = amountText.toDoubleOrNull()
                    if (entered == null || entered <= 0.0) {
                        errorMessage = MessageText(R.string.debts_err_valid_amount)
                        return@Button
                    }
                    if (entered > item.remainingAmount + 0.001) {
                        errorMessage = MessageText(
                            R.string.debts_err_exceeds_remaining,
                            listOf(CurrencyUtils.formatCurrency(item.remainingAmount))
                        )
                        return@Button
                    }
                    onConfirm(entered, selectedAccount)
                }
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
