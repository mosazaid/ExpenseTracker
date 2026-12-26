package com.mousa.mizani.presentation.feature.overview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mousa.mizani.R
import com.mousa.mizani.core.format.CurrencyUtils
import com.mousa.mizani.data.database.dao.PaidLoanInfo
import com.mousa.mizani.presentation.theme.*
import java.util.*

@Composable
internal fun PreservedLoanCard(
    preservedAmount: Double,
    spendableAmount: Double,
    onNavigateLoans: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onNavigateLoans,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.preserved_for_loans_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    text = CurrencyUtils.formatCurrency(preservedAmount),
                    style = MaterialTheme.typography.titleLarge.withTabularNums(),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    text = stringResource(
                        R.string.spendable_balance_label,
                        CurrencyUtils.formatCurrency(spendableAmount)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                )
            }
            Button(
                onClick = onNavigateLoans,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary
                )
            ) {
                Text(stringResource(R.string.loans_title))
            }
        }
    }
}

@Composable
internal fun PaidLoanCard(
    paidAmount: Double,
    paidLoans: List<PaidLoanInfo>,
    onNavigateLoans: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onNavigateLoans,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val allDeductedFromIncome = paidLoans.isNotEmpty() && paidLoans.all { it.deductFromIncome }
                    val allExpense = paidLoans.isNotEmpty() && paidLoans.none { it.deductFromIncome }

                    val cardTitle = when {
                        allDeductedFromIncome -> stringResource(R.string.paid_loans_card_title)
                        allExpense -> stringResource(R.string.paid_loans_card_title_expense)
                        else -> stringResource(R.string.paid_loans_card_title_general)
                    }
                    Text(
                        text = cardTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val baseSubtitle = when {
                        allDeductedFromIncome -> stringResource(R.string.paid_loans_card_subtitle, CurrencyUtils.formatCurrency(paidAmount))
                        allExpense -> stringResource(R.string.paid_loans_card_subtitle_expense, CurrencyUtils.formatCurrency(paidAmount))
                        else -> stringResource(R.string.paid_loans_card_subtitle_general, CurrencyUtils.formatCurrency(paidAmount))
                    }
                    val detailText = if (paidLoans.size == 1) {
                        "${paidLoans.first().loanName} • $baseSubtitle"
                    } else {
                        baseSubtitle
                    }
                    Text(
                        text = detailText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = CurrencyUtils.formatCurrency(paidAmount),
                    style = MaterialTheme.typography.titleMedium.withTabularNums(),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.loans_title),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}

internal fun formatSigned(amount: Double): String {
    val prefix = if (amount >= 0) "+" else ""
    return prefix + CurrencyUtils.formatCurrency(amount)
}
