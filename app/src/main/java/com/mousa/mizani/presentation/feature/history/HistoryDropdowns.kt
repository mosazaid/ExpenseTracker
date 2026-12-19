package com.mousa.mizani.presentation.feature.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mousa.mizani.R
import com.mousa.mizani.core.format.CurrencyUtils
import com.mousa.mizani.data.database.entities.Category
import com.mousa.mizani.data.database.entities.SubCategory
import com.mousa.mizani.domain.calculator.CategoryBudgetProgress
import com.mousa.mizani.presentation.common.CategoryNames
import com.mousa.mizani.presentation.common.localizedCategoryName

/** A read-only dropdown field: the shared shape of History's month, category and subcategory pickers. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistoryDropdown(
    value: String,
    label: String,
    leadingIcon: (@Composable () -> Unit)? = null,
    extraTrailing: (@Composable () -> Unit)? = null,
    menu: @Composable (close: () -> Unit) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            leadingIcon = leadingIcon,
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    extraTrailing?.invoke()
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                }
            },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true).fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            menu { expanded = false }
        }
    }
}

/** In a year view: pick one month, each with what was spent in it. */
@Composable
internal fun YearMonthDropdown(
    options: List<HistoryMonthOption>,
    selected: HistoryMonthOption?,
    yearLabel: String?,
    monthSpend: (HistoryMonthOption) -> Double,
    onSelect: (HistoryMonthOption?) -> Unit
) {
    HistoryDropdown(
        value = selected?.label ?: stringResource(R.string.all_months),
        label = stringResource(R.string.filter_by_month),
        leadingIcon = { Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        extraTrailing = {
            if (selected != null) {
                IconButton(onClick = { onSelect(null) }, modifier = Modifier.size(28.dp)) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(R.string.txui_clear_month_filter),
                        tint = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    ) { close ->
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.all_months) + (yearLabel?.let { " ($it)" } ?: ""),
                    fontWeight = if (selected == null) FontWeight.Bold else FontWeight.Normal
                )
            },
            onClick = { onSelect(null); close() }
        )
        options.forEach { option ->
            val spend = monthSpend(option)
            DropdownMenuItem(
                text = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(option.label, fontWeight = if (selected?.id == option.id) FontWeight.Bold else FontWeight.Normal)
                        if (spend > 0.0) {
                            Text(CurrencyUtils.formatCurrency(spend), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                        }
                    }
                },
                onClick = { onSelect(option); close() }
            )
        }
    }
}

/** Pick one expense category, each with its total and budget bar. */
@Composable
internal fun CategoryDropdown(
    categories: List<Category>,
    selected: Category?,
    totals: Map<Long, Double>,
    budgetProgress: Map<Long, CategoryBudgetProgress>,
    onSelect: (Category?) -> Unit
) {
    val context = LocalContext.current
    HistoryDropdown(
        value = selected?.let { "${it.icon} ${CategoryNames.localize(context, it.name)}" } ?: stringResource(R.string.all_categories),
        label = stringResource(R.string.category)
    ) { close ->
        DropdownMenuItem(text = { Text(stringResource(R.string.all_categories)) }, onClick = { onSelect(null); close() })
        categories.forEach { category ->
            DropdownMenuItem(
                text = { CategoryOption(category, totals[category.id] ?: 0.0, budgetProgress[category.id]) },
                onClick = { onSelect(category); close() }
            )
        }
    }
}

@Composable
private fun CategoryOption(category: Category, total: Double, progress: CategoryBudgetProgress?) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text("${category.icon} ${localizedCategoryName(category.name)} — ${CurrencyUtils.formatCurrency(total)}")
        progress?.let { p ->
            Spacer(modifier = Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { p.percent.coerceAtMost(1f) },
                modifier = Modifier.fillMaxWidth(),
                color = when {
                    p.isOverBudget -> MaterialTheme.colorScheme.error
                    p.isNearLimit -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.primary
                }
            )
            Text(
                "${CurrencyUtils.formatCurrency(p.spent)} / ${CurrencyUtils.formatCurrency(p.limit)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
    }
}

/** Pick one subcategory of the chosen category, or "Other" for entries without one. */
@Composable
internal fun SubcategoryDropdown(
    subCategories: List<SubCategory>,
    selected: String?,
    spendByName: Map<String, Double>,
    onSelect: (String?) -> Unit
) {
    HistoryDropdown(
        value = selected?.let { localizedCategoryName(it) } ?: stringResource(R.string.history_all_subcategories),
        label = stringResource(R.string.history_subcategory)
    ) { close ->
        DropdownMenuItem(text = { Text(stringResource(R.string.history_all_subcategories)) }, onClick = { onSelect(null); close() })
        subCategories.forEach { sub ->
            val total = spendByName[sub.name.trim().lowercase()] ?: 0.0
            DropdownMenuItem(
                text = { Text("${localizedCategoryName(sub.name)} — ${CurrencyUtils.formatCurrency(total)}") },
                onClick = { onSelect(sub.name); close() }
            )
        }
        val otherTotal = spendByName[HistoryGrouping.SUBCATEGORY_OTHER.lowercase()] ?: 0.0
        DropdownMenuItem(
            text = { Text("${stringResource(R.string.cat_other)} — ${CurrencyUtils.formatCurrency(otherTotal)}") },
            onClick = { onSelect(HistoryGrouping.SUBCATEGORY_OTHER); close() }
        )
    }
}
