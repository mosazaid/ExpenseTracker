package com.mousa.mizani.presentation.feature.salaryplan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.navigation.NavController
import com.mousa.mizani.R
import com.mousa.mizani.core.format.CurrencyUtils
import com.mousa.mizani.core.time.DateUtils
import com.mousa.mizani.domain.calculator.FixedCostKind
import com.mousa.mizani.domain.calculator.ReserveProgress
import com.mousa.mizani.domain.usecase.SalaryPlan
import com.mousa.mizani.presentation.common.AppTopBar
import com.mousa.mizani.presentation.common.localizedCategoryName
import com.mousa.mizani.presentation.navigation.Loans
import com.mousa.mizani.presentation.navigation.Recurring

private const val MAX_AMOUNT_CHARS = 10

@Composable
fun SalaryPlanScreen(
    navController: NavController,
    viewModel: SalaryPlanViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    var editing by remember { mutableStateOf<ReserveProgress?>(null) }

    LifecycleResumeEffect(Unit) {
        viewModel.load()
        onPauseOrDispose { }
    }
    LaunchedEffect(state.messageRes) {
        state.messageRes?.let {
            snackbar.showSnackbar(context.getString(it))
            viewModel.messageShown()
        }
    }

    editing?.let { row ->
        AmountDialog(
            row = row,
            usual = state.usualAmount(row.key),
            onSave = { viewModel.setAmount(row.key, it); editing = null },
            onDismiss = { editing = null }
        )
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
        val plan = state.plan
        if (plan == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                if (state.isLoading) CircularProgressIndicator()
                else Button(onClick = { viewModel.load() }) { Text(stringResource(R.string.salary_plan_retry)) }
            }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "period") { PeriodHeader(plan) }
            item(key = "free") { FreeCard(plan) }
            item(key = "income") { IncomeVsPlanCard(IncomeVsPlan.of(plan.income, plan.summary.totalPlanned)) }
            planRows(
                state = state,
                onOpenFixed = { kind ->
                    if (kind == FixedCostKind.LOAN) navController.navigate(Loans) else navController.navigate(Recurring)
                },
                onEdit = { editing = it },
                viewModel = viewModel
            )
            planActions(state, viewModel)
        }
    }
}

private fun LazyListScope.planRows(
    state: SalaryPlanUiState,
    onOpenFixed: (FixedCostKind) -> Unit,
    onEdit: (ReserveProgress) -> Unit,
    viewModel: SalaryPlanViewModel
) {
    val plan = state.plan ?: return
    item(key = "intro") {
        Text(
            text = stringResource(
                if (plan.suggestions.hasEnoughHistory) R.string.salary_plan_intro else R.string.salary_plan_no_history
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    if (plan.summary.fixedCosts.isNotEmpty()) {
        item(key = "fixed") { FixedCostsCard(plan.summary.fixedCosts, onOpenFixed) }
    }
    items(state.groups, key = { "group-${it.categoryId}" }, contentType = { "group" }) { group ->
        ReserveGroupCard(
            group = group,
            icon = state.categoryIcons[group.categoryId].orEmpty(),
            categoryName = state.categoryNames[group.categoryId],
            onEdit = onEdit,
            onSkip = { viewModel.skip(it) }
        )
    }
    if (state.notPlanned.isNotEmpty()) {
        item(key = "left-out") {
            LeftOutCard(
                items = state.notPlanned,
                icons = state.categoryIcons,
                categoryNames = state.categoryNames,
                onAdd = { viewModel.setAmount(it.key, it.amount) }
            )
        }
    }
}

private fun LazyListScope.planActions(state: SalaryPlanUiState, viewModel: SalaryPlanViewModel) {
    if (state.canCopyLastPlan) {
        item(key = "copy-last") {
            OutlinedButton(onClick = { viewModel.copyLastPlan() }) {
                Text(stringResource(R.string.salary_plan_copy_last))
            }
        }
    }
    if (state.plan?.isCustomized == true) {
        item(key = "reset") {
            OutlinedButton(onClick = { viewModel.reset() }) { Text(stringResource(R.string.salary_plan_reset)) }
        }
    }
    if (state.budgetOffers.isNotEmpty()) {
        item(key = "budget-offers") { BudgetOffersCard(state, onApply = { viewModel.applyBudget(it) }) }
    }
}

@Composable
private fun PeriodHeader(plan: SalaryPlan) {
    Text(
        text = DateUtils.formatShortRange(plan.period.start, plan.period.end),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun AmountDialog(
    row: ReserveProgress,
    usual: Double?,
    onSave: (Double) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember(row.key) { mutableStateOf(formatAmountInput(row.reserved)) }
    val amount = parseReserveAmount(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(localizedCategoryName(row.key.name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { input ->
                        text = input.filter { it.isDigit() || it == '.' || it == ',' }.take(MAX_AMOUNT_CHARS)
                    },
                    label = { Text(stringResource(R.string.salary_plan_amount_label)) },
                    singleLine = true,
                    isError = amount == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                usual?.let {
                    Text(
                        stringResource(R.string.salary_plan_suggested, CurrencyUtils.formatCurrency(it)),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { amount?.let(onSave) }, enabled = amount != null) {
                Text(stringResource(R.string.salary_plan_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.salary_plan_cancel)) }
        }
    )
}
