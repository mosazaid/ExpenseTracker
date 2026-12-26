package com.mousa.mizani.presentation.feature.add_transaction.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CallSplit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import com.mousa.mizani.data.database.entities.TransactionType

/**
 * Expense or Income (only when adding), and the "Paste bank SMS" shortcut, kept in reach
 * because the SMS may arrive on another phone.
 */
@Composable
internal fun TypeAndSmsRow(
    selected: TransactionType,
    showTypes: Boolean,
    onSelect: (TransactionType) -> Unit,
    onPasteSms: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showTypes) {
            listOf(TransactionType.EXPENSE, TransactionType.INCOME).forEach { type ->
                FilterChip(
                    selected = selected == type,
                    onClick = { onSelect(type) },
                    label = { Text(stringResource(if (type == TransactionType.EXPENSE) R.string.expense else R.string.income)) }
                )
            }
        }
        Spacer(Modifier.weight(1f))
        AssistChip(
            onClick = onPasteSms,
            label = { Text(stringResource(R.string.addtx_paste_sms_short)) },
            leadingIcon = { Icon(Icons.Outlined.Sms, contentDescription = null, modifier = Modifier.size(16.dp)) }
        )
    }
}

/** One payment, or one receipt split across subcategories. */
@Composable
internal fun SplitModeToggle(isSplitMode: Boolean, onChange: (Boolean) -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ModeTab(stringResource(R.string.addtx_mode_single), Icons.Default.Payments, !isSplitMode) { onChange(false) }
            ModeTab(stringResource(R.string.addtx_mode_split), Icons.AutoMirrored.Outlined.CallSplit, isSplitMode) { onChange(true) }
        }
    }
}

@Composable
private fun RowScope.ModeTab(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    val content = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        modifier = Modifier.weight(1f).clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = content
            )
        }
    }
}
