package com.mousa.mizani.presentation.feature.alerts

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.mousa.mizani.R
import com.mousa.mizani.core.format.CurrencyUtils
import com.mousa.mizani.data.database.entities.AppAlert
import com.mousa.mizani.domain.model.AlertContent
import com.mousa.mizani.presentation.common.localizedCategoryName

/** The alert's title and message in the app language. */
data class AlertText(val title: String, val message: String)

/**
 * Builds the alert text when it is shown, so it follows the app language. Alerts saved by older
 * versions as English sentences are shown as they were stored.
 */
@Composable
fun alertText(alert: AppAlert): AlertText {
    val content = AlertContent.decode(alert.title, alert.message)
        ?: return AlertText(alert.title, alert.message)
    return when (content) {
        is AlertContent.Budget -> budgetText(content)
        is AlertContent.LoanDue -> AlertText(
            stringResource(R.string.inbox_alert_loan_due_title),
            stringResource(R.string.inbox_alert_loan_due_message, content.loanName, money(content.amount))
        )
        is AlertContent.DebtOwedToMe -> AlertText(
            stringResource(R.string.inbox_alert_debt_owed_to_me_title),
            stringResource(R.string.inbox_alert_debt_owed_to_me_message, content.personName, money(content.amount))
        )
        is AlertContent.DebtIOwe -> AlertText(
            stringResource(R.string.inbox_alert_debt_i_owe_title),
            stringResource(R.string.inbox_alert_debt_i_owe_message, content.personName, money(content.amount))
        )
        AlertContent.DailyNoExpense -> AlertText(
            stringResource(R.string.inbox_alert_daily_title),
            stringResource(R.string.inbox_alert_daily_message)
        )
        is AlertContent.DebtRollover -> AlertText(
            stringResource(R.string.inbox_alert_rollover_title),
            pluralStringResource(
                R.plurals.inbox_alert_rollover_message, content.openDebtCount, content.openDebtCount
            )
        )
    }
}

@Composable
private fun budgetText(content: AlertContent.Budget): AlertText {
    val category = localizedCategoryName(content.categoryName)
    val spent = money(content.spent)
    val limit = money(content.limit)
    return if (content.isExceeded) {
        AlertText(
            stringResource(R.string.inbox_alert_budget_exceeded_title),
            stringResource(R.string.inbox_alert_budget_exceeded_message, category, spent, limit)
        )
    } else {
        AlertText(
            stringResource(R.string.inbox_alert_budget_warning_title),
            stringResource(R.string.inbox_alert_budget_warning_message, category, spent, limit)
        )
    }
}

private fun money(amount: Double): String = CurrencyUtils.formatCurrency(amount)
