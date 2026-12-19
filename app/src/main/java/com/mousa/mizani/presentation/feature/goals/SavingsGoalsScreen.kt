package com.mousa.mizani.presentation.feature.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.mousa.mizani.R
import com.mousa.mizani.core.format.CurrencyUtils
import com.mousa.mizani.core.time.DateUtils
import com.mousa.mizani.domain.goals.SavingsGoal
import com.mousa.mizani.domain.goals.SavingsGoalMath
import com.mousa.mizani.presentation.common.AppTopBar
import java.util.Date

private val NEW_GOAL = SavingsGoal(id = 0, name = "", emoji = "🎯", target = 0.0)

/** The user's first goals, offered when there are none yet. */
@Composable
private fun suggestedGoals(): List<SavingsGoal> = listOf(
    NEW_GOAL.copy(emoji = "🚗", name = stringResource(R.string.goal_suggest_car)),
    NEW_GOAL.copy(emoji = "✈️", name = stringResource(R.string.goal_suggest_travel)),
    NEW_GOAL.copy(emoji = "🕋", name = stringResource(R.string.goal_suggest_umrah)),
    NEW_GOAL.copy(emoji = "🏠", name = stringResource(R.string.goal_suggest_home))
)

/** Savings goals (B4/C2): progress rings over money set aside in the vault. */
@Composable
fun SavingsGoalsScreen(navController: NavController, viewModel: SavingsGoalsViewModel = hiltViewModel()) {
    val goals by viewModel.goals.collectAsState()
    val vault by viewModel.vaultBalance.collectAsState()
    var editing by remember { mutableStateOf<SavingsGoal?>(null) }
    var settingAside by remember { mutableStateOf<SavingsGoal?>(null) }
    val free = SavingsGoalMath.unassigned(vault, goals)
    LaunchedEffect(Unit) { viewModel.refreshVault() }

    Scaffold(
        topBar = { AppTopBar(title = stringResource(R.string.goals_title), navController = navController, canNavigateBack = true) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { editing = NEW_GOAL },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.goal_new)) }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "vault") { VaultLine(vault, free) }
            if (goals.isEmpty()) {
                item(key = "empty") { EmptyGoals { editing = it } }
            }
            items(goals, key = { it.id }) { goal ->
                GoalCard(goal, onSetAside = { settingAside = goal }, onEdit = { editing = goal }, onDelete = { viewModel.delete(goal) })
            }
        }
    }
    editing?.let { goal ->
        GoalEditorDialog(goal, onSave = { viewModel.save(it); editing = null }, onDismiss = { editing = null })
    }
    settingAside?.let { goal ->
        SetAsideDialog(goal, free, onConfirm = { viewModel.setAside(goal, it); settingAside = null }, onDismiss = { settingAside = null })
    }
}

@Composable
private fun VaultLine(vault: Double, free: Double) {
    Text(
        stringResource(R.string.goals_vault_line, CurrencyUtils.formatCurrency(vault), CurrencyUtils.formatCurrency(free)),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmptyGoals(onPick: (SavingsGoal) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.goals_empty), style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            suggestedGoals().forEach { goal ->
                AssistChip(onClick = { onPick(goal) }, label = { Text("${goal.emoji} ${goal.name}") })
            }
        }
    }
}

@Composable
private fun GoalCard(goal: SavingsGoal, onSetAside: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    val percent = SavingsGoalMath.percent(goal)
    val perSalary = SavingsGoalMath.perSalary(goal, System.currentTimeMillis())
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(progress = { percent / 100f }, modifier = Modifier.size(56.dp), strokeWidth = 5.dp)
                    Text(goal.emoji, style = MaterialTheme.typography.titleLarge)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(goal.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        stringResource(R.string.goal_progress, CurrencyUtils.formatCurrency(goal.saved), CurrencyUtils.formatCurrency(goal.target), percent),
                        style = MaterialTheme.typography.bodySmall
                    )
                    GoalPace(goal, perSalary)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onSetAside) { Text(stringResource(R.string.goal_set_aside)) }
                TextButton(onClick = onEdit) { Text(stringResource(R.string.goal_edit)) }
                TextButton(onClick = onDelete) { Text(stringResource(R.string.goal_delete)) }
            }
        }
    }
}

@Composable
private fun GoalPace(goal: SavingsGoal, perSalary: Double?) {
    val by = goal.targetDateMillis
    val text = when {
        SavingsGoalMath.percent(goal) >= 100 -> stringResource(R.string.goal_reached)
        perSalary != null && by != null ->
            stringResource(R.string.goal_per_salary, CurrencyUtils.formatCurrency(perSalary), DateUtils.formatDate(Date(by)))
        else -> stringResource(R.string.goal_no_date)
    }
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
}
