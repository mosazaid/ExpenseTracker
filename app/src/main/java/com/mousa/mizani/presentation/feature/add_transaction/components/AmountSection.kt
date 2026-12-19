package com.mousa.mizani.presentation.feature.add_transaction.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mousa.mizani.R
import com.mousa.mizani.core.format.CurrencyUtils
import com.mousa.mizani.core.math.ArithmeticEvaluator
import com.mousa.mizani.presentation.theme.withTabularNums
import kotlin.math.abs

private const val HOME_CURRENCY = "JOD"
private const val SPLIT_MISMATCH = 0.009

/**
 * The amount. In JOD it also takes sums like "3+4.5" (calculator mode); in another currency
 * the user types the foreign amount and sees the JOD it converts to.
 */
@Composable
internal fun AmountInput(
    amount: String,
    originalAmount: String,
    currency: String,
    isSplitMode: Boolean,
    focusRequester: FocusRequester,
    onAmountChange: (String) -> Unit,
    onOriginalAmountChange: (String) -> Unit,
    onNext: () -> Unit
) {
    val label = if (isSplitMode) {
        stringResource(R.string.total_receipt_amount, currency)
    } else {
        stringResource(R.string.addtx_amount_label, currency)
    }
    if (currency != HOME_CURRENCY) {
        ForeignAmountInput(originalAmount, convertedAmount = amount, label, focusRequester, onOriginalAmountChange, onNext)
    } else {
        HomeAmountInput(amount, label, focusRequester, onAmountChange, onNext)
    }
}

@Composable
private fun ForeignAmountInput(
    originalAmount: String,
    convertedAmount: String,
    label: String,
    focusRequester: FocusRequester,
    onChange: (String) -> Unit,
    onNext: () -> Unit
) {
    OutlinedTextField(
        value = originalAmount,
        onValueChange = { onChange(CurrencyUtils.cleanDecimalInput(it)) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
        keyboardActions = KeyboardActions(onNext = { onNext() }),
        modifier = Modifier.focusRequester(focusRequester).fillMaxWidth()
    )
    if (convertedAmount.toDoubleOrNull() != null) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = stringResource(R.string.addtx_converted_note, convertedAmount),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun HomeAmountInput(
    amount: String,
    label: String,
    focusRequester: FocusRequester,
    onChange: (String) -> Unit,
    onNext: () -> Unit
) {
    var isCalculatorMode by rememberSaveable { mutableStateOf(false) }
    val evaluated = remember(amount) {
        if (ArithmeticEvaluator.hasOperator(amount)) ArithmeticEvaluator.evaluate(amount) else null
    }
    OutlinedTextField(
        value = amount,
        onValueChange = { input ->
            val usesMath = isCalculatorMode || ArithmeticEvaluator.hasOperator(input)
            onChange(if (usesMath) ArithmeticEvaluator.cleanArithmeticInput(input) else CurrencyUtils.cleanDecimalInput(input))
        },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (isCalculatorMode) KeyboardType.Text else KeyboardType.Decimal,
            imeAction = ImeAction.Next
        ),
        keyboardActions = KeyboardActions(onNext = { onNext() }),
        trailingIcon = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(end = 4.dp)
            ) {
                if (evaluated != null) {
                    TextButton(onClick = { onChange(ArithmeticEvaluator.formatResult(evaluated)) }) {
                        Text("= " + ArithmeticEvaluator.formatResult(evaluated), fontWeight = FontWeight.Bold)
                    }
                }
                IconButton(onClick = { isCalculatorMode = !isCalculatorMode }, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Default.Calculate,
                        contentDescription = stringResource(R.string.addtx_toggle_calculator),
                        tint = if (isCalculatorMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    )
                }
            }
        },
        isError = amount.isNotBlank() && amount.toDoubleOrNull() == null && evaluated == null,
        modifier = Modifier.focusRequester(focusRequester).fillMaxWidth()
    )
}

/** In split mode, offers to set the amount to the splits' total when they differ. */
@Composable
internal fun SplitsTotalSync(amount: String, splitsTotal: Double, onSync: (Double) -> Unit) {
    val current = amount.toDoubleOrNull() ?: 0.0
    if (splitsTotal <= 0 || abs(current - splitsTotal) <= SPLIT_MISMATCH) return
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
        modifier = Modifier.fillMaxWidth().clickable { onSync(splitsTotal) }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.sync_from_splits_btn, CurrencyUtils.formatCurrency(splitsTotal)),
                style = MaterialTheme.typography.labelSmall.withTabularNums(),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Icon(
                Icons.Outlined.Autorenew,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}
