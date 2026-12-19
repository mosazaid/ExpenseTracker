package com.mousa.mizani.presentation.feature.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.domain.calculator.CalendarEntry
import com.mousa.mizani.domain.model.MonthlyLoanItem
import com.mousa.mizani.presentation.common.AppTopBar
import com.mousa.mizani.presentation.common.localizedStoredText
import com.mousa.mizani.presentation.theme.FinanceNegative
import com.mousa.mizani.presentation.theme.FinancePositive

/** The payday calendar (C3): what comes in and goes out over the next month. */
@Composable
fun PaydayCalendarScreen(navController: NavController, viewModel: PaydayCalendarViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    Scaffold(
        topBar = { AppTopBar(title = stringResource(R.string.calendar_title), navController = navController, canNavigateBack = true) }
    ) { padding ->
        if (state.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (state.unpaidLoans.isNotEmpty()) {
                item(key = "loans-header") { SectionTitle(stringResource(R.string.calendar_loans_this_month)) }
                items(state.unpaidLoans, key = { "loan-${it.payment.id}" }) { LoanRow(it) }
            }
            item(key = "dated-header") { SectionTitle(stringResource(R.string.calendar_next_month)) }
            if (state.entries.isEmpty()) {
                item(key = "empty") { Text(stringResource(R.string.calendar_empty), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            items(state.entries, key = { "${it.recurringId}-${it.date.time}" }) { EntryRow(it) }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun EntryRow(entry: CalendarEntry) {
    val isIncome = entry.type == TransactionType.INCOME
    val subtitle = DateUtils.format(entry.date, DateUtils.PATTERN_MONTH_DAY) +
        if (entry.isOverdue) " · " + stringResource(R.string.calendar_overdue) else ""
    CalendarRow(
        title = localizedStoredText(entry.description),
        subtitle = subtitle,
        amount = (if (isIncome) "+" else "−") + CurrencyUtils.formatCurrency(entry.amount),
        positive = isIncome,
        highlight = entry.isOverdue
    )
}

@Composable
private fun LoanRow(item: MonthlyLoanItem) {
    CalendarRow(
        title = item.loanConfig.name,
        subtitle = stringResource(R.string.calendar_loan_unpaid),
        amount = "−" + CurrencyUtils.formatCurrency(item.payment.amount),
        positive = false,
        highlight = false
    )
}

@Composable
private fun CalendarRow(title: String, subtitle: String, amount: String, positive: Boolean, highlight: Boolean) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (highlight) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(amount, style = MaterialTheme.typography.titleSmall, color = if (positive) FinancePositive else FinanceNegative)
        }
    }
}
