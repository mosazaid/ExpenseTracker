package com.mousa.mizani.presentation.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.mousa.mizani.R
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mousa.mizani.core.format.CurrencyUtils
import com.mousa.mizani.core.time.DateUtils
import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.Category
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.presentation.theme.FinanceNegative
import com.mousa.mizani.presentation.theme.FinancePositive
import com.mousa.mizani.presentation.theme.withTabularNums
import androidx.compose.runtime.*
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.window.Dialog
import com.mousa.mizani.data.database.entities.TransactionSplit
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionDetailBottomSheet(
    transaction: Transaction,
    category: Category?,
    splits: List<TransactionSplit> = emptyList(),
    onDismissRequest: () -> Unit,
    onEdit: (Transaction) -> Unit,
    onDelete: (Transaction) -> Unit,
    onReadPrices: (Transaction) -> Unit,
    modifier: Modifier = Modifier
) {
    val amountColor = when (transaction.type) {
        TransactionType.INCOME -> FinancePositive
        TransactionType.EXPENSE -> FinanceNegative
        TransactionType.TRANSFER -> MaterialTheme.colorScheme.tertiary
        TransactionType.WALLET_MOVE -> Color(0xFF7E57C2)
    }

    val typeLabel = when (transaction.type) {
        TransactionType.EXPENSE -> stringResource(R.string.expense)
        TransactionType.INCOME -> stringResource(R.string.income)
        TransactionType.TRANSFER -> stringResource(R.string.txui_type_transfer)
        TransactionType.WALLET_MOVE -> stringResource(R.string.txui_wallet_allocation)
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header: Category Icon & Title
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = category?.icon ?: when (transaction.type) {
                                TransactionType.TRANSFER -> "↔️"
                                TransactionType.WALLET_MOVE -> "💼"
                                else -> "📋"
                            },
                            style = MaterialTheme.typography.headlineSmall
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = localizedStoredText(transaction.description).ifBlank { typeLabel },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = typeLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Hero Amount Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.txui_amount),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = (if (transaction.type == TransactionType.INCOME) "+" else if (transaction.type == TransactionType.EXPENSE) "-" else "") +
                                CurrencyUtils.formatCurrency(transaction.amount),
                        style = MaterialTheme.typography.headlineMedium.withTabularNums(),
                        fontWeight = FontWeight.Bold,
                        color = amountColor
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = amountColor.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = when (transaction.accountType) {
                                AccountType.CASH -> stringResource(R.string.txui_acct_cash)
                                AccountType.BANK -> stringResource(R.string.txui_acct_bank)
                                AccountType.WALLET -> stringResource(R.string.txui_wallet_allocation)
                                AccountType.DEPOSIT -> stringResource(R.string.txui_acct_vault)
                            } + (transaction.toAccountType?.let { " → " + stringResource(accountNameRes(it)) } ?: ""),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = amountColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Detailed Key-Value Metadata Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    DetailRow(
                        icon = Icons.Outlined.CalendarToday,
                        label = stringResource(R.string.txui_date_time),
                        value = DateUtils.formatDateTime(transaction.date)
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                    DetailRow(
                        icon = Icons.Outlined.Category,
                        label = stringResource(R.string.category),
                        value = category?.let { localizedCategoryName(it.name) } ?: stringResource(R.string.cat_uncategorized)
                    )

                    transaction.subDescription?.takeIf { it.isNotBlank() }?.let { subDesc ->
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                        DetailRow(
                            icon = Icons.Outlined.Notes,
                            label = stringResource(R.string.txui_sub_note),
                            value = localizedStoredText(subDesc)
                        )
                    }

                    if (transaction.debtorNote != null && transaction.debtorNote.isNotBlank()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                        DetailRow(
                            icon = Icons.Outlined.Description,
                            label = stringResource(R.string.txui_debt_note),
                            value = transaction.debtorNote
                        )
                    }

                    if (transaction.awaitingReimbursement) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                        DetailRow(
                            icon = Icons.Outlined.Schedule,
                            label = stringResource(R.string.txui_status),
                            value = stringResource(R.string.txui_status_awaiting)
                        )
                    }

                    if (transaction.startsNewPeriod) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                        DetailRow(
                            icon = Icons.Outlined.CheckCircle,
                            label = stringResource(R.string.txui_salary_anchor),
                            value = stringResource(R.string.txui_salary_anchor_value)
                        )
                    }
                }
            }

            // Split breakdown (if any)
            if (splits.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = pluralStringResource(R.plurals.txui_split_breakdown, splits.size, splits.size),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        splits.forEach { split ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = split.subCategoryName?.let { localizedCategoryName(it) }
                                            ?: split.note ?: stringResource(R.string.sub_item),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (split.isDebt) {
                                        Text(
                                            text = stringResource(
                                                R.string.txui_owed_by,
                                                split.debtPersonName ?: stringResource(R.string.txui_someone)
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    } else if (!split.note.isNullOrBlank() && split.subCategoryName != null) {
                                        Text(
                                            text = split.note,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.outline
                                        )
                                    }
                                }
                                Text(
                                    text = CurrencyUtils.formatCurrency(split.amount),
                                    style = MaterialTheme.typography.bodyMedium.withTabularNums(),
                                    fontWeight = FontWeight.Bold,
                                    color = if (split.isDebt) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Attached receipt image
            val receiptPath = transaction.receiptImagePath
            val receiptBitmap: ImageBitmap? = remember(receiptPath) {
                com.mousa.mizani.core.storage.ReceiptStorageHelper.loadReceiptBitmap(receiptPath)?.asImageBitmap()
            }

            var showFullscreenReceipt by remember { mutableStateOf(false) }

            if (receiptBitmap != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.txui_attached_receipt),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showFullscreenReceipt = true }
                        ) {
                            Image(
                                bitmap = receiptBitmap,
                                contentDescription = stringResource(R.string.txui_receipt_photo),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        if (transaction.type == TransactionType.EXPENSE) {
                            TextButton(onClick = { onReadPrices(transaction) }) {
                                Text(stringResource(R.string.receipt_read_prices))
                            }
                        }
                    }
                }
            }

            if (showFullscreenReceipt && receiptBitmap != null) {
                ZoomableImageDialog(
                    bitmap = receiptBitmap,
                    contentDescription = stringResource(R.string.txui_receipt_full),
                    title = stringResource(R.string.txui_receipt_photo_title, transaction.description),
                    onDismissRequest = { showFullscreenReceipt = false }
                )
            }

            // Action Buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onDismissRequest()
                        onDelete(transaction)
                    },
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.delete),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.delete))
                }

                Button(
                    onClick = {
                        onDismissRequest()
                        onEdit(transaction)
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = stringResource(R.string.edit),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.edit))
                }
            }
        }
    }
}

@Composable
private fun DetailRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun accountNameRes(account: AccountType): Int = when (account) {
    AccountType.CASH -> R.string.account_cash
    AccountType.BANK -> R.string.account_bank
    AccountType.WALLET -> R.string.account_wallet
    AccountType.DEPOSIT -> R.string.account_deposit
}
