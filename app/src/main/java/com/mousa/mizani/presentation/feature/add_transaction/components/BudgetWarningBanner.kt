package com.mousa.mizani.presentation.feature.add_transaction.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mousa.mizani.R
import com.mousa.mizani.core.format.CurrencyUtils
import com.mousa.mizani.presentation.common.localizedCategoryName
import com.mousa.mizani.presentation.feature.add_transaction.BudgetWarningInfo

/** Shown while typing when this expense takes the category near or over its budget. */
@Composable
internal fun BudgetWarningBanner(warning: BudgetWarningInfo) {
    val container = if (warning.isExceeded) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer
    val onContainer = if (warning.isExceeded) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer
    val args = arrayOf(
        CurrencyUtils.formatCurrency(warning.transactionAmount),
        localizedCategoryName(warning.categoryName),
        CurrencyUtils.formatCurrency(warning.projectedSpent),
        CurrencyUtils.formatCurrency(warning.limit)
    )
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = container)) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(if (warning.isExceeded) R.string.budget_warning_exceeded_title else R.string.budget_warning_near_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = onContainer
            )
            Text(
                text = stringResource(
                    if (warning.isExceeded) R.string.budget_warning_exceeded_desc else R.string.budget_warning_near_desc,
                    *args
                ),
                style = MaterialTheme.typography.bodySmall,
                color = onContainer
            )
        }
    }
}
