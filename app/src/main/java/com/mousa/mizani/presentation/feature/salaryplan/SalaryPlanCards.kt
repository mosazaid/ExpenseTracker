package com.mousa.mizani.presentation.feature.salaryplan

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mousa.mizani.R
import com.mousa.mizani.core.format.CurrencyUtils
import com.mousa.mizani.domain.calculator.FixedCost
import com.mousa.mizani.domain.calculator.FixedCostKind
import com.mousa.mizani.domain.calculator.ReserveProgress
import com.mousa.mizani.domain.calculator.ReserveSuggestion
import com.mousa.mizani.domain.calculator.SubcategoryKey
import com.mousa.mizani.domain.usecase.SalaryPlan
import com.mousa.mizani.presentation.common.localizedCategoryName
import com.mousa.mizani.presentation.theme.FinanceNegative
import com.mousa.mizani.presentation.theme.FinancePositive

private val money: (Double) -> String = { CurrencyUtils.formatCurrency(it) }

/** A +/− amount: green above zero, red below it. */
@Composable
internal fun SignedAmount(amount: Double, style: TextStyle, modifier: Modifier = Modifier) {
    Text(
        text = signedMoney(amount),
        style = style,
        fontWeight = FontWeight.Bold,
        color = when (signOf(amount)) {
            AmountSign.POSITIVE -> FinancePositive
            AmountSign.NEGATIVE -> FinanceNegative
            AmountSign.ZERO -> MaterialTheme.colorScheme.onSurface
        },
        modifier = modifier
    )
}

@Composable
private fun AmountLine(label: String, value: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        value()
    }
}

@Composable
private fun PlainAmount(amount: Double) = Text(money(amount), style = MaterialTheme.typography.bodyMedium)

@Composable
private fun DetailText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** The main answer: the balance now, less everything still to be paid this salary. */
@Composable
internal fun FreeCard(plan: SalaryPlan) {
    val summary = plan.summary
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                stringResource(R.string.salary_plan_free),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SignedAmount(summary.free, MaterialTheme.typography.headlineMedium)
            when (signOf(summary.free)) {
                AmountSign.POSITIVE ->
                    DetailText(stringResource(R.string.salary_plan_free_per_day, money(plan.freePerDay)))
                AmountSign.NEGATIVE -> DetailText(stringResource(R.string.salary_plan_short))
                AmountSign.ZERO -> Unit
            }
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            AmountLine(stringResource(R.string.salary_plan_balance_now)) { PlainAmount(summary.available) }
            AmountLine(stringResource(R.string.salary_plan_still_reserved)) { PlainAmount(summary.stillReserved) }
        }
    }
}

/** This salary's income against the whole plan, loans included. */
@Composable
internal fun IncomeVsPlanCard(comparison: IncomeVsPlan) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AmountLine(stringResource(R.string.salary_plan_income)) { PlainAmount(comparison.income) }
            AmountLine(
                comparison.percentOfIncome?.let { stringResource(R.string.salary_plan_planned_share, it) }
                    ?: stringResource(R.string.salary_plan_planned)
            ) { PlainAmount(comparison.planned) }
            AmountLine(stringResource(R.string.salary_plan_left_after_plan)) {
                SignedAmount(comparison.leftAfterPlan, MaterialTheme.typography.bodyMedium)
            }
            if (comparison.isOverIncome) {
                Text(
                    text = stringResource(R.string.salary_plan_over_income, money(-comparison.leftAfterPlan)),
                    style = MaterialTheme.typography.bodySmall,
                    color = FinanceNegative
                )
            }
        }
    }
}

/** Loans and recurring expenses: shown here, changed in their own screens. */
@Composable
internal fun FixedCostsCard(costs: List<FixedCost>, onOpen: (FixedCostKind) -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.Lock,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 10.dp).size(22.dp)
                )
                Text(
                    stringResource(R.string.salary_plan_fixed_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    money(costs.sumOf { it.planned }),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            costs.forEach { cost -> TreeBranch { FixedCostRow(cost) { onOpen(cost.kind) } } }
        }
    }
}

@Composable
private fun FixedCostRow(cost: FixedCost, onOpen: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        AmountLine(cost.name) {
            Text(
                text = if (cost.isPaid) stringResource(R.string.salary_plan_paid)
                else stringResource(R.string.salary_plan_to_pay, money(cost.remaining)),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (cost.isPaid) FinancePositive else MaterialTheme.colorScheme.onSurface
            )
        }
        DetailText(stringResource(R.string.salary_plan_paid_of, money(cost.paid), money(cost.planned)))
    }
}

/** A category with its plan, actual spending and difference, then each subcategory under it. */
@Composable
internal fun ReserveGroupCard(
    group: ReserveGroup,
    icon: String,
    categoryName: String?,
    onEdit: (ReserveProgress) -> Unit,
    onSkip: (SubcategoryKey) -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(icon, modifier = Modifier.width(32.dp), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = localizedCategoryName(categoryName),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                SignedAmount(group.difference, MaterialTheme.typography.titleSmall)
            }
            DetailText(stringResource(R.string.salary_plan_spent_of, money(group.spent), money(group.total)))
            LinearProgressIndicator(
                progress = { if (group.total > 0) (group.spent / group.total).toFloat().coerceIn(0f, 1f) else 0f },
                modifier = Modifier.fillMaxWidth(),
                color = if (signOf(group.difference) == AmountSign.NEGATIVE) FinanceNegative
                else MaterialTheme.colorScheme.primary
            )
            group.items.forEach { row ->
                TreeBranch { ReserveRow(row, onEdit = { onEdit(row) }, onSkip = { onSkip(row.key) }) }
            }
        }
    }
}

@Composable
private fun ReserveRow(row: ReserveProgress, onEdit: () -> Unit, onSkip: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(
            Modifier
                .weight(1f)
                .clickable(onClickLabel = stringResource(R.string.salary_plan_change_amount), onClick = onEdit)
                .padding(vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = localizedCategoryName(row.key.name),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                SignedAmount(row.difference, MaterialTheme.typography.bodyMedium)
            }
            DetailText(stringResource(R.string.salary_plan_spent_of, money(row.spent), money(row.reserved)))
        }
        IconButton(onClick = onSkip) {
            Icon(
                Icons.Filled.Close,
                contentDescription = stringResource(R.string.salary_plan_skip),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/** Monthly costs the user left out, or too small to plan by default; each can be added back. */
@Composable
internal fun LeftOutCard(
    items: List<ReserveSuggestion>,
    icons: Map<Long, String>,
    categoryNames: Map<Long, String>,
    onAdd: (ReserveSuggestion) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                stringResource(R.string.salary_plan_left_out_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            items.forEach { item ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${icons[item.key.categoryId].orEmpty()} ${localizedCategoryName(item.key.name)}".trim(),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        // The category tells two rows both called "Other" apart.
                        DetailText(localizedCategoryName(categoryNames[item.key.categoryId]))
                        DetailText(stringResource(R.string.salary_plan_suggested, money(item.amount)))
                    }
                    TextButton(onClick = { onAdd(item) }) { Text(stringResource(R.string.salary_plan_add)) }
                }
            }
        }
    }
}

@Composable
internal fun BudgetOffersCard(state: SalaryPlanUiState, onApply: (BudgetOffer) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.salary_plan_budget_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(stringResource(R.string.salary_plan_budget_body), style = MaterialTheme.typography.bodySmall)
            state.budgetOffers.forEach { offer ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            localizedCategoryName(state.categoryNames[offer.categoryId]),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = offer.currentBudget?.let {
                                stringResource(R.string.salary_plan_budget_change, money(it), money(offer.median))
                            } ?: stringResource(R.string.salary_plan_budget_new, money(offer.median)),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    OutlinedButton(onClick = { onApply(offer) }) {
                        Text(stringResource(R.string.salary_plan_budget_apply))
                    }
                }
            }
        }
    }
}

/** A row under its heading: indented, with a line joining it to the heading. */
@Composable
private fun TreeBranch(content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Box(
            Modifier
                .padding(horizontal = 12.dp)
                .width(2.dp)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.outlineVariant)
        )
        Box(Modifier.weight(1f)) { content() }
    }
}
