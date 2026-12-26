package com.mousa.mizani.presentation.feature.overview

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mousa.mizani.R
import com.mousa.mizani.core.format.CurrencyUtils
import com.mousa.mizani.presentation.common.AmountLine
import com.mousa.mizani.presentation.common.MonthRemainingLines
import com.mousa.mizani.presentation.navigation.Wallet
import com.mousa.mizani.presentation.feature.overview.model.MonthSummaryUiState
import com.mousa.mizani.presentation.theme.*
import java.util.*

@Composable
internal fun MonthlyFinancialSummaryCard(
    monthSummary: MonthSummaryUiState,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val monthIncome = monthSummary.monthIncome
    val monthExpense = monthSummary.monthExpense
    val spentRatio = if (monthIncome > 0) (monthExpense / monthIncome).toFloat() else 0f
    val spentPercentage = (spentRatio * 100).toInt()

    val progressColor = when {
        spentRatio <= 0.70f -> FinancePositive
        spentRatio <= 0.90f -> FinanceWarning
        else -> FinanceNegative
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.monthly_summary),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    monthSummary.monthBounds?.let { bounds ->
                        Text(
                            text = bounds.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }

                Icon(
                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (isExpanded) stringResource(R.string.stats_collapse) else stringResource(R.string.stats_expand),
                    tint = MaterialTheme.colorScheme.outline
                )
            }

            // Spending Progress Indicator (Always visible)
            if (monthIncome > 0) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.spending_progress_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$spentPercentage%",
                            style = MaterialTheme.typography.labelSmall.withTabularNums(),
                            fontWeight = FontWeight.Bold,
                            color = progressColor
                        )
                    }

                    LinearProgressIndicator(
                        progress = { spentRatio.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = progressColor,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                }
            }

            // Expanded content: 4-metric row and balance breakdown
            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .padding(bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    // Metrics Row (Inflows & Outflows: Income, Expense, Wallet)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SummaryMetricBox(
                            label = stringResource(R.string.income),
                            amountPrefix = "+",
                            amount = monthIncome,
                            valueColor = FinancePositive,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryMetricBox(
                            label = stringResource(R.string.expense),
                            amountPrefix = "-",
                            amount = monthExpense,
                            valueColor = FinanceNegative,
                            modifier = Modifier.weight(1f)
                        )
                        if (monthSummary.walletBalance != 0.0) {
                            val isNegative = monthSummary.walletBalance < 0
                            SummaryMetricBox(
                                label = stringResource(R.string.action_wallet),
                                amountPrefix = if (isNegative) "-" else "",
                                amount = kotlin.math.abs(monthSummary.walletBalance),
                                valueColor = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Prominent Net Remaining Income Card (Bottom line)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (monthSummary.remainingIncome >= 0) {
                            FinancePositive.copy(alpha = 0.12f)
                        } else {
                            FinanceNegative.copy(alpha = 0.12f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (monthSummary.remainingIncome >= 0) FinancePositive.copy(alpha = 0.35f)
                            else FinanceNegative.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (monthSummary.remainingIncome >= 0)
                                        Icons.AutoMirrored.Filled.TrendingUp
                                    else
                                        Icons.AutoMirrored.Filled.TrendingDown,
                                    contentDescription = null,
                                    tint = if (monthSummary.remainingIncome >= 0) FinancePositive else FinanceNegative,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.remaining_income_label),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (monthSummary.remainingIncome >= 0)
                                            stringResource(R.string.net_surplus_label)
                                        else
                                            stringResource(R.string.net_deficit_label),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                val remPrefix = if (monthSummary.remainingIncome >= 0) "+" else ""
                                Text(
                                    text = "$remPrefix${CurrencyUtils.formatAmountOnly(monthSummary.remainingIncome)}",
                                    style = MaterialTheme.typography.titleMedium.withTabularNums(),
                                    fontWeight = FontWeight.Bold,
                                    color = if (monthSummary.remainingIncome >= 0) FinancePositive else FinanceNegative,
                                    textAlign = TextAlign.End
                                )
                                Text(
                                    text = CurrencyUtils.activeCurrencyCode,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.outline,
                                    textAlign = TextAlign.End
                                )
                            }
                        }
                    }

                    // Detailed Breakdown surface
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (monthSummary.remaining.hasOtherParts) {
                                AmountLine(stringResource(R.string.remaining_net), monthSummary.remaining.net)
                                MonthRemainingLines(monthSummary.remaining)
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.overview_carried),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = formatSigned(monthSummary.previousMonthRemaining),
                                    style = MaterialTheme.typography.bodyMedium.withTabularNums(),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.overview_current_savings),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = formatSigned(monthSummary.remainingIncome),
                                    style = MaterialTheme.typography.bodyMedium.withTabularNums(),
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (monthSummary.remainingIncome >= 0) FinancePositive else FinanceNegative
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.overview_total_remaining),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(1.dp)
                                ) {
                                    Text(
                                        text = CurrencyUtils.formatAmountOnly(monthSummary.totalRemaining),
                                        style = MaterialTheme.typography.titleMedium.withTabularNums(),
                                        fontWeight = FontWeight.Bold,
                                        color = if (monthSummary.totalRemaining >= 0) FinancePositive else FinanceNegative,
                                        textAlign = TextAlign.End
                                    )
                                    Text(
                                        text = CurrencyUtils.activeCurrencyCode,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.outline,
                                        textAlign = TextAlign.End
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SummaryMetricBox(
    label: String,
    amountPrefix: String = "",
    amount: Double,
    currency: String = "JOD",
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                softWrap = true,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "$amountPrefix${CurrencyUtils.formatAmountOnly(amount)}",
                style = MaterialTheme.typography.titleSmall.withTabularNums(),
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Text(
                text = currency,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.outline,
                textAlign = TextAlign.Center
            )
        }
    }
}
