package com.mousa.mizani.presentation.feature.salaryplan

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.mousa.mizani.R
import com.mousa.mizani.core.format.CurrencyUtils
import com.mousa.mizani.core.time.DateUtils
import com.mousa.mizani.domain.calculator.ReserveProgress
import com.mousa.mizani.domain.calculator.SalaryPlanSummary
import com.mousa.mizani.domain.calculator.SubcategoryKey
import com.mousa.mizani.presentation.common.AppTopBar
import com.mousa.mizani.presentation.common.localizedCategoryName
import com.mousa.mizani.presentation.theme.FinanceNegative
import com.mousa.mizani.presentation.theme.FinancePositive

private val money: (Double) -> String = { CurrencyUtils.formatCurrency(it) }

@Composable
fun SalaryPlanScreen(
    navController: NavController,
    viewModel: SalaryPlanViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(state.messageRes) {
        state.messageRes?.let {
            snackbar.showSnackbar(context.getString(it))
            viewModel.messageShown()
        }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = stringResource(R.string.salary_plan_title),
                navController = navController,
                canNavigateBack = true
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        if (state.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { PeriodHeader(state) }
            if (state.commitments.isNotEmpty()) item { CommitmentsCard(state) }
            if (state.isEditing) editor(state, viewModel) else planView(state, viewModel)
        }
    }
}

@Composable
private fun PeriodHeader(state: SalaryPlanUiState) {
    val start = state.periodStart ?: return
    val end = state.periodEnd ?: return
    Text(
        text = DateUtils.formatShortRange(start, end),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold
    )
}

// ── View mode ───────────────────────────────────────────────────────────────

private fun androidx.compose.foundation.lazy.LazyListScope.planView(
    state: SalaryPlanUiState,
    viewModel: SalaryPlanViewModel
) {
    val summary = state.summary ?: return
    item { SummaryCard(summary) }
    item { IncomeVsPlanCard(state.incomeVsPlan) }
    items(summary.rows, key = { "${it.key.categoryId}/${it.key.name}" }, contentType = { "reserve" }) { row ->
        ReserveRow(
            row = row,
            icon = state.categoryIcons[row.key.categoryId].orEmpty(),
            categoryName = state.categoryNames[row.key.categoryId],
            onSkip = { viewModel.skip(row.key) }
        )
    }
    if (state.budgetOffers.isNotEmpty()) {
        item { BudgetOffersCard(state, onApply = viewModel::applyBudget) }
    }
    item {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = viewModel::startEditing) { Text(stringResource(R.string.salary_plan_edit)) }
            TextButton(onClick = viewModel::removePlan) { Text(stringResource(R.string.salary_plan_remove)) }
        }
    }
}

@Composable
private fun SummaryCard(summary: SalaryPlanSummary) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AmountLine(stringResource(R.string.salary_plan_available), money(summary.available))
            AmountLine(stringResource(R.string.salary_plan_still_reserved), money(summary.stillReserved))
            if (summary.commitmentsDue > 0) {
                AmountLine(stringResource(R.string.salary_plan_commitments), money(summary.commitmentsDue))
            }
            AmountLine(
                label = stringResource(R.string.salary_plan_truly_free),
                value = money(summary.trulyFree),
                bold = true,
                color = if (summary.trulyFree < 0) FinanceNegative else FinancePositive
            )
            if (summary.shortfall > 0) {
                Text(
                    text = stringResource(
                        R.string.salary_plan_shortfall,
                        money(summary.available),
                        money(summary.stillReserved),
                        money(summary.shortfall)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = FinanceNegative
                )
            }
        }
    }
}

@Composable
private fun AmountLine(
    label: String,
    value: String,
    bold: Boolean = false,
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = color
        )
    }
}

@Composable
private fun ReserveRow(row: ReserveProgress, icon: String, categoryName: String?, onSkip: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(icon, modifier = Modifier.width(28.dp))
                Text(
                    text = reserveTitle(row.key, categoryName),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                SkipButton(onSkip)
            }
            val progress = if (row.reserved > 0) (row.spent / row.reserved).toFloat().coerceIn(0f, 1f) else 0f
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth(),
                color = if (row.isOverspent) FinanceNegative else MaterialTheme.colorScheme.primary
            )
            Text(
                text = if (row.isOverspent) {
                    stringResource(R.string.salary_plan_overspent, money(row.spent - row.reserved))
                } else {
                    stringResource(R.string.salary_plan_left_of, money(row.remaining), money(row.reserved))
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (row.isOverspent) FinanceNegative else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BudgetOffersCard(state: SalaryPlanUiState, onApply: (BudgetOffer) -> Unit) {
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

// ── Edit mode ───────────────────────────────────────────────────────────────

private fun androidx.compose.foundation.lazy.LazyListScope.editor(
    state: SalaryPlanUiState,
    viewModel: SalaryPlanViewModel
) {
    item {
        Text(
            text = stringResource(
                if (state.hasEnoughHistory) R.string.salary_plan_intro else R.string.salary_plan_no_history
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    if (state.canCopyLastPlan) {
        item {
            OutlinedButton(onClick = viewModel::copyLastPlan) { Text(stringResource(R.string.salary_plan_copy_last)) }
        }
    }
    if (state.candidates.isEmpty()) {
        item { Text(stringResource(R.string.salary_plan_empty), style = MaterialTheme.typography.bodyMedium) }
    }
    items(state.candidates, key = { "${it.key.categoryId}/${it.key.name}" }, contentType = { "candidate" }) { candidate ->
        CandidateRow(
            candidate = candidate,
            icon = state.categoryIcons[candidate.key.categoryId].orEmpty(),
            categoryName = state.categoryNames[candidate.key.categoryId],
            onToggle = { viewModel.toggle(candidate.key) },
            onAmountChange = { viewModel.setAmount(candidate.key, it) },
            onSkip = { viewModel.skip(candidate.key) }
        )
    }
    item { IncomeVsPlanCard(state.incomeVsPlan) }
    item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.salary_plan_total_to_reserve, money(state.checkedTotal)),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = viewModel::save) { Text(stringResource(R.string.salary_plan_save)) }
                if (state.summary?.rows?.isNotEmpty() == true) {
                    TextButton(onClick = viewModel::cancelEditing) {
                        Text(stringResource(R.string.salary_plan_cancel))
                    }
                }
            }
        }
    }
}

@Composable
private fun CandidateRow(
    candidate: PlanCandidate,
    icon: String,
    categoryName: String?,
    onToggle: () -> Unit,
    onAmountChange: (String) -> Unit,
    onSkip: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = candidate.checked, onCheckedChange = { onToggle() })
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "$icon ${reserveTitle(candidate.key, categoryName)}",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                candidate.suggested?.let {
                    Text(
                        text = stringResource(R.string.salary_plan_suggested, money(it)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (candidate.spentSoFar > 0) {
                    Text(
                        text = stringResource(R.string.salary_plan_spent_so_far, money(candidate.spentSoFar)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            AmountField(candidate.amountText, onAmountChange)
            SkipButton(onSkip)
        }
    }
}

/**
 * A light amount box. A full OutlinedTextField (floating label, animations) in every row made
 * scrolling the plan stutter.
 */
@Composable
private fun AmountField(value: String, onValueChange: (String) -> Unit) {
    val outline = MaterialTheme.colorScheme.outline
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        modifier = Modifier
            .width(84.dp)
            .heightIn(min = 44.dp)
            .border(1.dp, outline, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    Text(
                        stringResource(R.string.salary_plan_amount_label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                inner()
            }
        }
    )
}

/** × : leave this row out for the current salary; the next salary asks again. */
@Composable
private fun SkipButton(onSkip: () -> Unit) {
    IconButton(onClick = onSkip) {
        Icon(
            Icons.Filled.Close,
            contentDescription = stringResource(R.string.salary_plan_skip),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** This salary's income against the plan, with what is left after it. */
@Composable
private fun IncomeVsPlanCard(comparison: IncomeVsPlan) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AmountLine(stringResource(R.string.salary_plan_income), money(comparison.income))
            AmountLine(
                label = comparison.percentOfIncome
                    ?.let { stringResource(R.string.salary_plan_planned_share, it) }
                    ?: stringResource(R.string.salary_plan_planned),
                value = money(comparison.planned)
            )
            AmountLine(
                label = stringResource(R.string.salary_plan_left_after_plan),
                value = money(comparison.leftAfterPlan),
                bold = true,
                color = if (comparison.isOverIncome) FinanceNegative else FinancePositive
            )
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

/** The subcategory name; "Other" also names its category, since many categories have one. */
@Composable
private fun reserveTitle(key: SubcategoryKey, categoryName: String?): String {
    val sub = localizedCategoryName(key.name)
    val isOther = key.name.equals(SubcategoryKey.OTHER, ignoreCase = true)
    if (!isOther || categoryName == null || categoryName.equals(SubcategoryKey.OTHER, ignoreCase = true)) return sub
    return "${localizedCategoryName(categoryName)} · $sub"
}

/** Recurring expenses still due this period: locked here, edited in Recurring. */
@Composable
private fun CommitmentsCard(state: SalaryPlanUiState) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.Icon(
                    androidx.compose.material.icons.Icons.Outlined.Lock,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 8.dp)
                )
                Text(
                    stringResource(R.string.salary_plan_commitments),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    money(state.commitments.sumOf { it.amount }),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                stringResource(R.string.salary_plan_commitments_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            state.commitments.forEach { item ->
                val icon = state.categoryIcons[item.categoryId].orEmpty()
                val label = if (item.occurrences > 1) {
                    stringResource(R.string.salary_plan_commitment_times, item.description, item.occurrences)
                } else {
                    item.description
                }
                AmountLine("$icon $label".trim(), money(item.amount))
            }
        }
    }
}
