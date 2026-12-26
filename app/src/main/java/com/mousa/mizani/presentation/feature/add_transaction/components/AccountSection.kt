package com.mousa.mizani.presentation.feature.add_transaction.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mousa.mizani.R
import com.mousa.mizani.core.format.CurrencyUtils
import com.mousa.mizani.data.database.entities.AccountType

private val ACCOUNT_ORDER = listOf(AccountType.BANK, AccountType.CASH, AccountType.WALLET, AccountType.DEPOSIT)

@Composable
internal fun accountLabel(type: AccountType): String = when (type) {
    AccountType.BANK -> stringResource(R.string.account_bank)
    AccountType.CASH -> stringResource(R.string.account_cash)
    AccountType.WALLET -> stringResource(R.string.account_wallet)
    AccountType.DEPOSIT -> stringResource(R.string.account_deposit)
}

private fun accountIcon(type: AccountType): ImageVector = when (type) {
    AccountType.BANK -> Icons.Default.AccountBalance
    AccountType.CASH -> Icons.Default.Payments
    AccountType.WALLET -> Icons.Outlined.AccountBalanceWallet
    AccountType.DEPOSIT -> Icons.Outlined.Lock
}

/** Account chips; Wallet and vault also explain that they stay out of the month. */
@Composable
internal fun AccountSelector(selected: AccountType, available: Double?, onSelect: (AccountType) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.account), style = MaterialTheme.typography.labelMedium)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ACCOUNT_ORDER.forEach { type ->
                FilterChip(
                    selected = selected == type,
                    onClick = { onSelect(type) },
                    leadingIcon = { Icon(accountIcon(type), contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(accountLabel(type)) }
                )
            }
        }
        when (selected) {
            AccountType.WALLET -> AccountNotice(
                title = stringResource(R.string.account_wallet),
                description = stringResource(R.string.wallet_auto_excluded_desc),
                available = available,
                icon = Icons.Outlined.AccountBalanceWallet,
                container = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                tint = MaterialTheme.colorScheme.secondary,
                onContainer = MaterialTheme.colorScheme.onSecondaryContainer
            )
            AccountType.DEPOSIT -> AccountNotice(
                title = stringResource(R.string.deposit_vault_title),
                description = stringResource(R.string.deposit_vault_buy_desc),
                available = available,
                icon = Icons.Outlined.Lock,
                container = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                tint = MaterialTheme.colorScheme.tertiary,
                onContainer = MaterialTheme.colorScheme.onTertiaryContainer
            )
            AccountType.BANK, AccountType.CASH -> Unit
        }
    }
}

@Composable
private fun AccountNotice(
    title: String,
    description: String,
    available: Double?,
    icon: ImageVector,
    container: Color,
    tint: Color,
    onContainer: Color
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = container)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = onContainer)
                Spacer(modifier = Modifier.height(2.dp))
                Text(description, style = MaterialTheme.typography.bodySmall, color = onContainer.copy(alpha = 0.85f))
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.available_account_balance_label, title) + " " +
                        CurrencyUtils.formatCurrency(available ?: 0.0),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
