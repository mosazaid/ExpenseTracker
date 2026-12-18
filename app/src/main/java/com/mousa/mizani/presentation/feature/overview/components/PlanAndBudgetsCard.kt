package com.mousa.mizani.presentation.feature.overview.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mousa.mizani.R
import com.mousa.mizani.core.format.CurrencyUtils
import com.mousa.mizani.data.database.entities.Category
import com.mousa.mizani.domain.calculator.CategoryBudgetProgress
import com.mousa.mizani.domain.calculator.closestToLimit
import com.mousa.mizani.domain.usecase.SalaryPlan
import com.mousa.mizani.presentation.common.localizedCategoryName
import com.mousa.mizani.presentation.feature.salaryplan.SignedAmount
import com.mousa.mizani.presentation.theme.FinanceNegative
import com.mousa.mizani.presentation.theme.FinanceWarning

/**
 * One card for both: what is free after the salary plan, then the budget closest to its limit.
 * All other budgets are one tap away.
 */
@Composable
fun PlanAndBudgetsCard(
    plan: SalaryPlan?,
    budgets: Collection<CategoryBudgetProgress>,
    categoryMap: Map<Long, Category>,
    onOpenPlan: () -> Unit,
    onOpenBudgets: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(Modifier.fillMaxWidth().clickable(onClick = onOpenPlan).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Savings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    stringResource(R.string.plan_card_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f).padding(horizontal = 10.dp)
                )
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            plan?.let {
                if (it.suggestions.hasEnoughHistory) PlanFigures(it)
                else SmallText(stringResource(R.string.plan_card_waiting, it.suggestions.periodsUsed.coerceAtMost(3)))
            }
        }
        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
        BudgetPart(budgets, categoryMap, onOpenBudgets)
    }
}

@Composable
private fun PlanFigures(plan: SalaryPlan) {
    val summary = plan.summary
    Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SmallText(stringResource(R.string.salary_plan_free))
        SignedAmount(summary.free, MaterialTheme.typography.headlineSmall)
        SmallText(stringResource(R.string.plan_card_reserved, CurrencyUtils.formatCurrency(summary.stillReserved)))
        if (summary.overspentCount > 0) {
            Text(
                pluralStringResource(R.plurals.plan_card_over, summary.overspentCount, summary.overspentCount),
                style = MaterialTheme.typography.bodySmall,
                color = FinanceNegative
            )
        }
    }
}

@Composable
private fun BudgetPart(
    budgets: Collection<CategoryBudgetProgress>,
    categoryMap: Map<Long, Category>,
    onOpenBudgets: () -> Unit
) {
    val top = closestToLimit(budgets)
    if (top == null) {
        TextButton(onClick = onOpenBudgets, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.plan_card_set_budget))
        }
        return
    }
    val category = categoryMap[top.categoryId]
    Column(
        Modifier.fillMaxWidth().clickable(onClick = onOpenBudgets).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        SmallText(stringResource(R.string.plan_card_budget_title))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${category?.icon.orEmpty()} ${localizedCategoryName(category?.name)}".trim(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            SignedAmount(top.limit - top.spent, MaterialTheme.typography.bodyMedium)
        }
        LinearProgressIndicator(
            progress = { top.percent.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth(),
            color = when {
                top.isOverBudget -> FinanceNegative
                top.isNearLimit -> FinanceWarning
                else -> MaterialTheme.colorScheme.primary
            }
        )
        SmallText(
            stringResource(
                R.string.salary_plan_spent_of,
                CurrencyUtils.formatCurrency(top.spent),
                CurrencyUtils.formatCurrency(top.limit)
            )
        )
    }
    val count = budgets.count { it.limit > 0 }
    if (count > 1) {
        TextButton(onClick = onOpenBudgets, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.plan_card_view_all, count))
        }
    }
}

@Composable
private fun SmallText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
