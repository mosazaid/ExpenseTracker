package com.mousa.mizani.presentation.common

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mousa.mizani.data.database.entities.Category
import androidx.compose.ui.res.stringResource
import com.mousa.mizani.R
import com.mousa.mizani.presentation.feature.history.localizedLabel
import com.mousa.mizani.domain.constants.HistoryPeriod
import com.mousa.mizani.presentation.feature.history.HistoryMonthOption
import com.mousa.mizani.presentation.feature.history.TransactionSortOrder
import com.mousa.mizani.presentation.feature.history.TransactionTypeFilter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionFilterBottomSheet(
    selectedType: TransactionTypeFilter,
    selectedPeriod: HistoryPeriod,
    selectedSortOrder: TransactionSortOrder = TransactionSortOrder.DESC,
    monthOptions: List<HistoryMonthOption> = emptyList(),
    selectedMonth: HistoryMonthOption? = null,
    categories: List<Category> = emptyList(),
    excludedCategoryIds: Set<Long> = emptySet(),
    availableSubCategories: List<String> = emptyList(),
    excludedSubCategories: Set<String> = emptySet(),
    onTypeSelected: (TransactionTypeFilter) -> Unit,
    onPeriodSelected: (HistoryPeriod) -> Unit,
    onSortOrderSelected: (TransactionSortOrder) -> Unit = {},
    onMonthSelected: (HistoryMonthOption?) -> Unit = {},
    onToggleExcludedCategory: (Long) -> Unit = {},
    onToggleExcludedSubCategory: (String) -> Unit = {},
    onClearAllExclusions: () -> Unit = {},
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.txui_filters_sorting),
                    style = MaterialTheme.typography.titleLarge
                )
                if (excludedCategoryIds.isNotEmpty() || excludedSubCategories.isNotEmpty()) {
                    TextButton(onClick = onClearAllExclusions) {
                        Text(
                            stringResource(
                                R.string.txui_clear_exclusions,
                                excludedCategoryIds.size + excludedSubCategories.size
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // Period Filter Section
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.txui_period),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HistoryPeriod.entries.forEach { period ->
                        FilterChip(
                            selected = selectedPeriod == period,
                            onClick = { onPeriodSelected(period) },
                            label = { Text(period.localizedLabel()) }
                        )
                    }
                }
            }

            // Month Filter Section (When Year period is active)
            if (selectedPeriod == HistoryPeriod.YEAR && monthOptions.isNotEmpty()) {
                HorizontalDivider()
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.txui_filter_by_month),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedMonth == null,
                            onClick = { onMonthSelected(null) },
                            label = { Text(stringResource(R.string.txui_all_months)) }
                        )
                        monthOptions.forEach { month ->
                            FilterChip(
                                selected = selectedMonth?.id == month.id,
                                onClick = { onMonthSelected(month) },
                                label = { Text(month.label) }
                            )
                        }
                    }
                }
            }

            HorizontalDivider()

            // Type Filter Section
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.txui_transaction_type),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TransactionTypeFilter.entries.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { onTypeSelected(type) },
                            label = { Text(stringResource(type.labelRes)) }
                        )
                    }
                }
            }

            HorizontalDivider()

            // Sort Order Section
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.txui_sort_by_date),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TransactionSortOrder.entries.forEach { sortOrder ->
                        FilterChip(
                            selected = selectedSortOrder == sortOrder,
                            onClick = { onSortOrderSelected(sortOrder) },
                            label = { Text(stringResource(sortOrder.labelRes)) }
                        )
                    }
                }
            }

            // Exclude Categories Section
            if (categories.isNotEmpty()) {
                HorizontalDivider()
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.txui_exclude_categories),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (excludedCategoryIds.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.txui_hidden_count, excludedCategoryIds.size),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        categories.forEach { category ->
                            val isExcluded = category.id in excludedCategoryIds
                            FilterChip(
                                selected = isExcluded,
                                onClick = { onToggleExcludedCategory(category.id) },
                                label = { Text("${category.icon} ${localizedCategoryName(category.name)}") },
                                leadingIcon = if (isExcluded) {
                                    {
                                        Icon(
                                            imageVector = Icons.Outlined.Block,
                                            contentDescription = stringResource(R.string.txui_excluded),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                                    selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer
                                )
                            )
                        }
                    }
                }
            }

            // Exclude Subcategories Section
            if (availableSubCategories.isNotEmpty()) {
                HorizontalDivider()
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.txui_exclude_subcategories),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (excludedSubCategories.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.txui_hidden_count, excludedSubCategories.size),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availableSubCategories.forEach { subName ->
                            val isExcluded = subName in excludedSubCategories
                            FilterChip(
                                selected = isExcluded,
                                onClick = { onToggleExcludedSubCategory(subName) },
                                label = { Text(localizedCategoryName(subName)) },
                                leadingIcon = if (isExcluded) {
                                    {
                                        Icon(
                                            imageVector = Icons.Outlined.Block,
                                            contentDescription = stringResource(R.string.txui_excluded),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                                    selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer
                                )
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.txui_apply_filters))
            }
        }
    }
}
