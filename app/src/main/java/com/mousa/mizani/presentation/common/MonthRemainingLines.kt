package com.mousa.mizani.presentation.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mousa.mizani.R
import com.mousa.mizani.core.format.CurrencyUtils
import com.mousa.mizani.domain.calculator.MonthRemaining
import com.mousa.mizani.presentation.theme.withTabularNums

/** The amounts between income minus expense and what is really left, so the user can add them up. */
@Composable
internal fun MonthRemainingLines(remaining: MonthRemaining) {
    if (remaining.wallet != 0.0) {
        AmountLine(
            label = stringResource(if (remaining.wallet < 0) R.string.remaining_to_wallet else R.string.remaining_from_wallet),
            amount = remaining.wallet
        )
    }
    if (remaining.vault != 0.0) {
        AmountLine(
            label = stringResource(if (remaining.vault < 0) R.string.remaining_to_vault else R.string.remaining_from_vault),
            amount = remaining.vault
        )
    }
    if (remaining.other != 0.0) {
        AmountLine(stringResource(R.string.remaining_other), remaining.other)
    }
}

@Composable
internal fun AmountLine(label: String, amount: Double) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = (if (amount >= 0) "+" else "") + CurrencyUtils.formatCurrency(amount),
            style = MaterialTheme.typography.bodyMedium.withTabularNums(),
            fontWeight = FontWeight.SemiBold
        )
    }
}
