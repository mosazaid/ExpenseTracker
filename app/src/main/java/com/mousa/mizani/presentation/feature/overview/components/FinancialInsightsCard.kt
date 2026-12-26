package com.mousa.mizani.presentation.feature.overview.components

import com.mousa.mizani.domain.calculator.PacingAnalysis
import com.mousa.mizani.domain.calculator.PacingStatus
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.TrendingDown
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.mousa.mizani.R
import com.mousa.mizani.core.format.CurrencyUtils
import com.mousa.mizani.domain.calculator.SpendingPacingCalculator
import com.mousa.mizani.presentation.theme.FinanceNegative
import com.mousa.mizani.presentation.theme.FinancePositive
import com.mousa.mizani.data.preferences.CalculationPreferences
import com.mousa.mizani.presentation.theme.FinanceWarning
import com.mousa.mizani.presentation.theme.withTabularNums
import java.util.Date
import kotlin.math.roundToInt

@Composable
fun FinancialInsightsCard(
    totalIncome: Double,
    totalExpense: Double,
    recurringExpense: Double = 0.0,
    totalWallet: Double = 0.0,
    carriedForwardBalance: Double = 0.0,
    currentAvailableBalance: Double? = null,
    periodStartDate: Date? = null,
    periodEndDate: Date? = null,
    cycleLabel: String? = null,
    calcPrefs: CalculationPreferences = CalculationPreferences(),
    modifier: Modifier = Modifier
) {
    var showInfoDialog by remember { mutableStateOf(false) }

    val effectiveCarriedForward = if (calcPrefs.includeCarriedForwardInInsights) carriedForwardBalance else 0.0
    val analysis = remember(totalIncome, totalExpense, recurringExpense, totalWallet, effectiveCarriedForward, currentAvailableBalance, periodStartDate, periodEndDate, cycleLabel, calcPrefs) {
        SpendingPacingCalculator.analyze(
            totalIncome = totalIncome + effectiveCarriedForward,
            totalExpense = totalExpense,
            walletReserved = totalWallet,
            currentAvailableBalance = currentAvailableBalance,
            fixedExpense = recurringExpense,
            periodStartDate = periodStartDate,
            periodEndDate = periodEndDate,
            cycleLabel = cycleLabel,
            useAvailableBalanceFloor = calcPrefs.useAvailableBalanceFloorInInsights,
            reserveWalletFromBudget = calcPrefs.reserveWalletInInsights
        )
    }

    val (accentColor, statusIcon, statusLabel) = when (analysis.status) {
        PacingStatus.DEFICIT_CRITICAL -> Triple(FinanceNegative, Icons.Outlined.Warning, stringResource(R.string.pacing_badge_deficit))
        PacingStatus.HIGH_BURN -> Triple(FinanceWarning, Icons.Outlined.Speed, stringResource(R.string.pacing_badge_high))
        PacingStatus.MODERATE_BURN -> Triple(Color(0xFFF59E0B), Icons.Outlined.Speed, stringResource(R.string.pacing_badge_elevated))
        PacingStatus.OPTIMAL -> Triple(MaterialTheme.colorScheme.primary, Icons.Outlined.CheckCircle, stringResource(R.string.pacing_badge_on_track))
        PacingStatus.SUPER_SAVER -> Triple(FinancePositive, Icons.Outlined.TrendingDown, stringResource(R.string.pacing_badge_super_saver))
    }
    val adviceText = pacingAdvice(analysis)

    val animatedSpentProgress by animateFloatAsState(
        targetValue = analysis.budgetConsumedRatio.coerceIn(0f, 1f),
        animationSpec = tween(500),
        label = "spentProgress"
    )

    if (showInfoDialog) {
        FinancialInsightsInfoDialog(
            analysis = analysis,
            onDismiss = { showInfoDialog = false }
        )
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            1.dp,
            if (analysis.status == PacingStatus.HIGH_BURN || analysis.status == PacingStatus.DEFICIT_CRITICAL)
                accentColor.copy(alpha = 0.4f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        ),
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header Section: Top Title Bar + Status/Cycle Sub-header
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Primary Title Row: [Sparkle Avatar + Title] ... [Info Button]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = accentColor.copy(alpha = 0.12f),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Text(
                            text = stringResource(R.string.financial_ai_insights_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    IconButton(
                        onClick = { showInfoDialog = true },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = stringResource(R.string.pacing_info_title),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Sub-header Row: [Calendar Icon + Period / Date Info] ... [Status Badge Pill]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (!analysis.cycleLabel.isNullOrBlank()) {
                                stringResource(R.string.pacing_cycle_day, analysis.cycleLabel, analysis.dayOfPeriod, analysis.totalPeriodDays)
                            } else {
                                stringResource(R.string.pacing_day_of, analysis.dayOfPeriod, analysis.totalPeriodDays)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // Status Pill
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accentColor.copy(alpha = 0.14f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = statusIcon,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accentColor
                            )
                        }
                    }
                }
            }

            // Dual Progress Comparison: Cycle Days Elapsed vs Income Consumed
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.pacing_budget_used, (analysis.budgetConsumedRatio * 100).roundToInt()),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (analysis.budgetConsumedRatio > analysis.timeElapsedRatio + 0.15f) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(R.string.pacing_time_passed, (analysis.timeElapsedRatio * 100).roundToInt()),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }

                // Dual progress track
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    // Time elapsed marker indicator
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction = analysis.timeElapsedRatio)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    )
                    // Spent amount progress
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction = animatedSpentProgress)
                            .fillMaxHeight()
                            .background(accentColor)
                    )
                }
            }

            // Safe Daily Spend & Run-Rate Highlight Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Safe Daily Allowance Card
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.pacing_info_safe_spend_title),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                        Text(
                            text = CurrencyUtils.formatCurrency(analysis.safeDailySpendRemaining),
                            style = MaterialTheme.typography.titleMedium.withTabularNums(),
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                        Text(
                            text = pluralStringResource(R.plurals.pacing_days_left_incl_today, analysis.daysRemaining, analysis.daysRemaining),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Projected Month-End Difference
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = stringResource(
                                if (analysis.projectedDifference >= 0) R.string.pacing_projected_surplus else R.string.pacing_projected_deficit
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                        Text(
                            text = CurrencyUtils.formatCurrency(kotlin.math.abs(analysis.projectedDifference)),
                            style = MaterialTheme.typography.titleMedium.withTabularNums(),
                            fontWeight = FontWeight.Bold,
                            color = if (analysis.projectedDifference >= 0) FinancePositive else FinanceNegative
                        )
                        Text(
                            text = stringResource(R.string.pacing_at_current_pace),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // AI Actionable Tip Banner
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accentColor.copy(alpha = 0.08f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = adviceText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

/** One localized tip that always agrees with the status and numbers shown on the card. */
@Composable
private fun pacingAdvice(analysis: PacingAnalysis): String {
    val daily = CurrencyUtils.formatCurrency(analysis.safeDailySpendRemaining)
    val shortBy = CurrencyUtils.formatCurrency(kotlin.math.abs(analysis.projectedDifference))
    return when {
        analysis.status == PacingStatus.DEFICIT_CRITICAL ->
            stringResource(R.string.pacing_advice_deficit)
        analysis.isCappedByAvailableBalance ->
            stringResource(R.string.pacing_advice_capped, CurrencyUtils.formatCurrency(analysis.availableShortfall), daily)
        analysis.isEarlyCycle && analysis.projectedDifference < 0 ->
            stringResource(R.string.pacing_advice_early, daily)
        analysis.status == PacingStatus.HIGH_BURN ->
            stringResource(R.string.pacing_advice_high, shortBy, daily)
        analysis.status == PacingStatus.MODERATE_BURN ->
            stringResource(R.string.pacing_advice_moderate, shortBy, daily)
        analysis.status == PacingStatus.SUPER_SAVER ->
            stringResource(R.string.pacing_advice_super_saver, shortBy)
        else -> stringResource(R.string.pacing_advice_optimal, shortBy)
    }
}

@Composable
fun FinancialInsightsInfoDialog(
    analysis: PacingAnalysis,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                // Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.pacing_info_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.pacing_info_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Scrollable Explanations
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. Cycle Info
                    InfoExplanationCard(
                        icon = Icons.Outlined.CalendarMonth,
                        iconTint = MaterialTheme.colorScheme.primary,
                        title = stringResource(R.string.pacing_info_cycle_title),
                        description = stringResource(R.string.pacing_info_cycle_desc),
                        valueHighlight = stringResource(
                            R.string.pacing_info_cycle_value,
                            analysis.dayOfPeriod,
                            analysis.totalPeriodDays,
                            (analysis.timeElapsedRatio * 100).roundToInt()
                        )
                    )

                    // 2. Spending Velocity
                    InfoExplanationCard(
                        icon = Icons.Outlined.Speed,
                        iconTint = Color(0xFFF59E0B),
                        title = stringResource(R.string.pacing_info_velocity_title),
                        description = stringResource(R.string.pacing_info_velocity_desc),
                        valueHighlight = stringResource(
                            R.string.pacing_info_velocity_value,
                            String.format(java.util.Locale.getDefault(), "%.1f", analysis.velocityRatio),
                            (analysis.budgetConsumedRatio * 100).roundToInt()
                        )
                    )

                    // 3. Early Cycle Note
                    InfoExplanationCard(
                        icon = Icons.Outlined.Payments,
                        iconTint = MaterialTheme.colorScheme.secondary,
                        title = stringResource(R.string.pacing_info_early_cycle_title),
                        description = stringResource(R.string.pacing_info_early_cycle_desc),
                        valueHighlight = stringResource(
                            if (analysis.isEarlyCycle) R.string.pacing_info_early_active else R.string.pacing_info_early_inactive
                        )
                    )

                    // 4. Safe Daily Spend
                    InfoExplanationCard(
                        icon = Icons.Outlined.Savings,
                        iconTint = FinancePositive,
                        title = stringResource(R.string.pacing_info_safe_spend_title),
                        description = stringResource(R.string.pacing_info_safe_spend_desc),
                        valueHighlight = stringResource(
                            R.string.pacing_info_safe_value,
                            CurrencyUtils.formatCurrency(analysis.safeDailySpendRemaining)
                        )
                    )

                    // 5. Projected Outcome
                    InfoExplanationCard(
                        icon = if (analysis.projectedDifference >= 0) Icons.Outlined.CheckCircle else Icons.Outlined.Warning,
                        iconTint = if (analysis.projectedDifference >= 0) FinancePositive else FinanceNegative,
                        title = stringResource(R.string.pacing_info_projection_title),
                        description = stringResource(R.string.pacing_info_projection_desc),
                        valueHighlight = if (analysis.projectedDifference >= 0)
                            stringResource(R.string.pacing_info_surplus_value, CurrencyUtils.formatCurrency(analysis.projectedDifference))
                        else
                            stringResource(R.string.pacing_info_deficit_value, CurrencyUtils.formatCurrency(kotlin.math.abs(analysis.projectedDifference)))
                    )

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        modifier = Modifier.padding(vertical = 4.dp)
                    )

                    // Header for All Pacing Statuses Guide
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.pacing_guide_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.pacing_guide_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }

                    // 1. Super Saver
                    PacingStatusItemRow(
                        title = stringResource(R.string.pacing_status_super_saver),
                        condition = stringResource(R.string.pacing_status_super_saver_condition),
                        description = stringResource(R.string.pacing_status_super_saver_desc),
                        badgeColor = FinancePositive,
                        isActive = analysis.status == PacingStatus.SUPER_SAVER
                    )

                    // 2. Optimal
                    PacingStatusItemRow(
                        title = stringResource(R.string.pacing_status_optimal),
                        condition = stringResource(R.string.pacing_status_optimal_condition),
                        description = stringResource(R.string.pacing_status_optimal_desc),
                        badgeColor = MaterialTheme.colorScheme.primary,
                        isActive = analysis.status == PacingStatus.OPTIMAL
                    )

                    // 3. Moderate Burn
                    PacingStatusItemRow(
                        title = stringResource(R.string.pacing_status_moderate),
                        condition = stringResource(R.string.pacing_status_moderate_condition),
                        description = stringResource(R.string.pacing_status_moderate_desc),
                        badgeColor = Color(0xFFF59E0B),
                        isActive = analysis.status == PacingStatus.MODERATE_BURN
                    )

                    // 4. High Burn
                    PacingStatusItemRow(
                        title = stringResource(R.string.pacing_status_high),
                        condition = stringResource(R.string.pacing_status_high_condition),
                        description = stringResource(R.string.pacing_status_high_desc),
                        badgeColor = FinanceNegative,
                        isActive = analysis.status == PacingStatus.HIGH_BURN
                    )

                    // 5. Deficit Critical Alert
                    PacingStatusItemRow(
                        title = stringResource(R.string.pacing_status_deficit),
                        condition = stringResource(R.string.pacing_status_deficit_condition),
                        description = stringResource(R.string.pacing_status_deficit_desc),
                        badgeColor = Color(0xFFDC2626),
                        isActive = analysis.status == PacingStatus.DEFICIT_CRITICAL
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Dismiss Button
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(stringResource(R.string.pacing_info_close), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun InfoExplanationCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    description: String,
    valueHighlight: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = MaterialTheme.typography.bodySmall.lineHeight
            )

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = iconTint.copy(alpha = 0.08f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = valueHighlight,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = iconTint,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun PacingStatusItemRow(
    title: String,
    condition: String,
    description: String,
    badgeColor: Color,
    isActive: Boolean
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isActive) badgeColor.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            if (isActive) 1.5.dp else 1.dp,
            if (isActive) badgeColor.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(badgeColor)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (isActive) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = badgeColor
                    ) {
                        Text(
                            text = stringResource(R.string.pacing_status_active_now),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(6.dp),
                color = badgeColor.copy(alpha = 0.12f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = condition,
                    style = MaterialTheme.typography.labelSmall.withTabularNums(),
                    fontWeight = FontWeight.SemiBold,
                    color = badgeColor,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
