package com.mousa.mizani.presentation.feature.statistics.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mousa.mizani.core.format.CurrencyUtils
import com.mousa.mizani.data.database.entities.Category
import com.mousa.mizani.presentation.feature.statistics.model.AdvancedComparisonData
import com.mousa.mizani.presentation.feature.statistics.model.ComparisonMode
import com.mousa.mizani.presentation.theme.FinanceNegative
import com.mousa.mizani.presentation.theme.FinancePositive
import com.mousa.mizani.presentation.theme.withTabularNums
import androidx.compose.ui.res.stringResource
import com.mousa.mizani.R
import com.mousa.mizani.presentation.feature.statistics.SubCategoryComparisonData

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubcategoryComparisonCard(
    advancedComparison: AdvancedComparisonData?,
    comparisonData: SubCategoryComparisonData?,
    availableCategories: List<Category>,
    selectedCategoryId: Long?,
    onSelectCategory: (Long) -> Unit,
    onSelectMode: (ComparisonMode) -> Unit,
    onSelectBaseIndex: (Int) -> Unit,
    onSelectCompareIndex: (Int) -> Unit,
    onSubcategoryClick: (categoryId: Long, subcategoryName: String, initialPeriodIndex: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var baseExpanded by remember { mutableStateOf(false) }
    var compareExpanded by remember { mutableStateOf(false) }

    // Track which categories are expanded in accordion
    var expandedCategoryIds by remember { mutableStateOf(setOf<Long>()) }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .padding(18.dp)
                .animateContentSize(tween(250)),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ── 1. Header with Comparison icon
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.CompareArrows,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.stats_cmp_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.stats_cmp_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            }

            // ── 2. Period Selectors: Base vs Compare
            val periodOptions = advancedComparison?.availablePeriods.orEmpty()
            if (periodOptions.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Base Period Dropdown
                    val currentBase = periodOptions.firstOrNull { it.bounds.label == advancedComparison?.basePeriod?.label }
                        ?: periodOptions.first()
                    ExposedDropdownMenuBox(
                        expanded = baseExpanded,
                        onExpandedChange = { baseExpanded = !baseExpanded },
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = periodText(currentBase),
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(stringResource(R.string.stats_base_period)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = baseExpanded) },
                            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = baseExpanded,
                            onDismissRequest = { baseExpanded = false }
                        ) {
                            periodOptions.forEachIndexed { idx, opt ->
                                DropdownMenuItem(
                                    text = { Text(periodMenuText(opt), style = MaterialTheme.typography.bodyMedium) },
                                    onClick = {
                                        onSelectBaseIndex(idx)
                                        baseExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    // Compare Period Dropdown
                    val currentCompare = periodOptions.firstOrNull { it.bounds.label == advancedComparison?.comparePeriod?.label }
                        ?: periodOptions.getOrElse(1) { currentBase }
                    ExposedDropdownMenuBox(
                        expanded = compareExpanded,
                        onExpandedChange = { compareExpanded = !compareExpanded },
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = periodText(currentCompare),
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(stringResource(R.string.stats_compare_to)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = compareExpanded) },
                            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = compareExpanded,
                            onDismissRequest = { compareExpanded = false }
                        ) {
                            periodOptions.forEachIndexed { idx, opt ->
                                DropdownMenuItem(
                                    text = { Text(periodMenuText(opt), style = MaterialTheme.typography.bodyMedium) },
                                    onClick = {
                                        onSelectCompareIndex(idx)
                                        compareExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // ── 3. Day-Normalized Pacing Toggle
            val currentMode = advancedComparison?.mode ?: ComparisonMode.DAY_NORMALIZED
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ComparisonMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = mode == currentMode,
                        onClick = { onSelectMode(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = ComparisonMode.entries.size)
                    ) {
                        Text(
                            text = stringResource(mode.labelRes),
                            maxLines = 1,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (mode == currentMode) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }

            // ── 4. Day Pacing Active Banner
            if (currentMode == ComparisonMode.DAY_NORMALIZED && advancedComparison?.cutoffDay != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Speed,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.stats_cmp_normalized_note, advancedComparison.cutoffDay),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            // ── 5. Total Spend Overview & Delta Summary
            if (advancedComparison != null && (advancedComparison.baseTotalExpense > 0 || advancedComparison.compareTotalExpense > 0)) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.stats_cmp_total_spend),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = CurrencyUtils.formatCurrency(advancedComparison.baseTotalExpense),
                                    style = MaterialTheme.typography.titleMedium.withTabularNums(),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.stats_vs_amount, CurrencyUtils.formatCurrency(advancedComparison.compareTotalExpense)),
                                    style = MaterialTheme.typography.bodySmall.withTabularNums(),
                                    color = MaterialTheme.colorScheme.outline
                                )
                            }
                        }

                        // Delta badge
                        val overallDelta = advancedComparison.overallDeltaPercent
                        if (overallDelta != null) {
                            val isLower = overallDelta < 0
                            val badgeColor = if (isLower) FinancePositive else FinanceNegative
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = badgeColor.copy(alpha = 0.12f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isLower) Icons.AutoMirrored.Outlined.TrendingDown else Icons.AutoMirrored.Outlined.TrendingUp,
                                        contentDescription = null,
                                        tint = badgeColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "${if (overallDelta > 0) "+" else ""}${String.format(java.util.Locale.US, "%.1f", overallDelta)}%",
                                        style = MaterialTheme.typography.labelSmall.withTabularNums(),
                                        fontWeight = FontWeight.Bold,
                                        color = badgeColor
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ── 6. Category Waterfall Leaderboard (Accordion)
            val categories = advancedComparison?.categories.orEmpty()
            if (categories.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.3f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.stats_cmp_no_expenses),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            } else {
                Text(
                    text = stringResource(R.string.stats_cmp_leaderboard),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    categories.forEach { catItem ->
                        val isExpanded = catItem.categoryId in expandedCategoryIds
                        CategoryWaterfallRow(
                            item = catItem,
                            isExpanded = isExpanded,
                            onToggleExpand = {
                                expandedCategoryIds = if (isExpanded) {
                                    expandedCategoryIds - catItem.categoryId
                                } else {
                                    expandedCategoryIds + catItem.categoryId
                                }
                            },
                            onSubcategoryClick = { subName, periodIndex ->
                                onSubcategoryClick(catItem.categoryId, subName, periodIndex)
                            }
                        )
                    }
                }
            }
        }
    }
}

/** "This period" for the current one; otherwise the short range, so the field stays on one line. */
@Composable
private fun periodText(option: com.mousa.mizani.presentation.feature.statistics.model.PeriodOption): String =
    if (option.isCurrent) stringResource(R.string.stats_this_period) else option.label

@Composable
private fun periodMenuText(option: com.mousa.mizani.presentation.feature.statistics.model.PeriodOption): String =
    if (option.isCurrent) stringResource(R.string.stats_period_current, option.label) else option.label
