package com.mousa.mizani.presentation.feature.wallet

import android.app.DatePickerDialog
import com.mousa.mizani.presentation.common.MessageText
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.preferences.MonthMode
import androidx.compose.ui.res.stringResource
import com.mousa.mizani.R
import com.mousa.mizani.presentation.common.AppTopBar
import com.mousa.mizani.presentation.navigation.Overview
import com.mousa.mizani.core.format.CurrencyUtils
import com.mousa.mizani.core.time.DateUtils
import com.mousa.mizani.presentation.feature.wallet.LIQUID_ACCOUNTS
import com.mousa.mizani.presentation.feature.wallet.WalletDirection
import com.mousa.mizani.presentation.feature.wallet.WalletMoveValidation
import com.mousa.mizani.presentation.feature.wallet.WalletViewModel
import kotlinx.coroutines.launch
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletScreen(
    navController: NavController,
    transactionId: Long? = null,
    viewModel: WalletViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val monthMode by viewModel.monthMode.collectAsState()
    val yearSummary by viewModel.yearSummary.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val calendar = Calendar.getInstance()
    val isEditMode = transactionId != null

    var cashBalance by remember { mutableStateOf<Double?>(null) }
    var bankBalance by remember { mutableStateOf<Double?>(null) }
    var walletBalance by remember { mutableStateOf<Double?>(null) }
    var maxAllowedAmount by remember { mutableStateOf<Double?>(null) }
    var dateInOpenPeriod by remember { mutableStateOf(true) }
    var showBlockedDialog by remember { mutableStateOf(false) }
    var blockedMessage by remember { mutableStateOf<MessageText?>(null) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                com.mousa.mizani.presentation.feature.wallet.WalletUiEvent.NavigateBack ->
                    navController.popBackStack()
            }
        }
    }

    LaunchedEffect(transactionId) {
        if (transactionId != null) {
            viewModel.loadWalletMoveForEdit(transactionId)
        }
    }

    LaunchedEffect(
        uiState.liquidAccount,
        uiState.direction,
        uiState.selectedDate,
        uiState.editingTransactionId,
        uiState.amount
    ) {
        cashBalance = viewModel.getAvailableLiquidBalance(AccountType.CASH)
        bankBalance = viewModel.getAvailableLiquidBalance(AccountType.BANK)
        walletBalance = viewModel.getWalletBalanceForSelectedPeriod()
        maxAllowedAmount = viewModel.getMaxAllowedAmount()
        dateInOpenPeriod = viewModel.isSelectedDateInOpenPeriod()
    }

    val isSalaryMode = monthMode == MonthMode.SALARY
    val canSave = isSalaryMode && dateInOpenPeriod

    val amount = uiState.amount.toDoubleOrNull()
    val exceedsAvailable = amount != null && maxAllowedAmount != null &&
        com.mousa.mizani.domain.calculator.exceedsBalance(amount, maxAllowedAmount!!)

    val datePicker = DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            calendar.set(year, month, dayOfMonth)
            viewModel.updateSelectedDate(calendar.time)
        },
        calendar.get(Calendar.YEAR),
        calendar.get(Calendar.MONTH),
        calendar.get(Calendar.DAY_OF_MONTH)
    )

    if (showBlockedDialog) {
        AlertDialog(
            onDismissRequest = { showBlockedDialog = false },
            title = { Text(stringResource(R.string.wallet_blocked_title)) },
            text = { Text(blockedMessage?.asString().orEmpty()) },
            confirmButton = {
                TextButton(onClick = { showBlockedDialog = false }) { Text(stringResource(R.string.ok)) }
            }
        )
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = if (isEditMode) stringResource(R.string.edit_wallet_move) else stringResource(R.string.action_wallet),
                navController = navController,
                canNavigateBack = true,
                onBackClick = {
                    if (!navController.popBackStack()) {
                        navController.navigate(Overview) {
                            popUpTo<Overview> { inclusive = true }
                        }
                    }
                },
                showNotificationsBadge = false
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {

        if (!isSalaryMode) {
            Spacer(modifier = Modifier.height(12.dp))
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Text(
                    stringResource(R.string.wallet_salary_only_banner),
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }

        if (isSalaryMode && !dateInOpenPeriod) {
            Spacer(modifier = Modifier.height(12.dp))
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer
                )
            ) {
                Text(
                    stringResource(R.string.wallet_closed_month_banner),
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LIQUID_ACCOUNTS.forEach { acct ->
                val bal = if (acct == AccountType.CASH) cashBalance else bankBalance
                Card(modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Text(
                            liquidAccountLabel(acct),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            if (bal != null) CurrencyUtils.formatCurrency(bal) else "…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (bal != null && bal < 0) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(stringResource(R.string.wallet_this_month), style = MaterialTheme.typography.labelMedium)
                    Text(
                        stringResource(R.string.wallet_resets_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
                Text(
                    if (walletBalance != null) CurrencyUtils.formatCurrency(walletBalance!!) else "…",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (walletBalance != null && walletBalance!! < 0) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(stringResource(R.string.wallet_direction), style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = uiState.direction == WalletDirection.TO_WALLET,
                onClick = { viewModel.updateDirection(WalletDirection.TO_WALLET) },
                label = { Text(stringResource(R.string.wallet_to_wallet)) }
            )
            FilterChip(
                selected = uiState.direction == WalletDirection.FROM_WALLET,
                onClick = { viewModel.updateDirection(WalletDirection.FROM_WALLET) },
                label = { Text(stringResource(R.string.wallet_from_wallet)) }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            stringResource(
                if (uiState.direction == WalletDirection.TO_WALLET) R.string.wallet_from_account else R.string.wallet_to_account
            ),
            style = MaterialTheme.typography.labelMedium
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LIQUID_ACCOUNTS.forEach { type ->
                FilterChip(
                    selected = uiState.liquidAccount == type,
                    onClick = { viewModel.updateLiquidAccount(type) },
                    label = { Text(liquidAccountLabel(type)) }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        val maxAmountText = maxAllowedAmount?.let { CurrencyUtils.formatCurrency(it) } ?: "…"
        val maxLabel = when (uiState.direction) {
            WalletDirection.TO_WALLET -> stringResource(
                R.string.wallet_max_from_account,
                liquidAccountLabel(uiState.liquidAccount),
                maxAmountText
            )
            WalletDirection.FROM_WALLET -> stringResource(R.string.wallet_max_from_wallet, maxAmountText)
        }

        OutlinedTextField(
            value = uiState.amount,
            onValueChange = { viewModel.updateAmount(CurrencyUtils.cleanDecimalInput(it)) },
            label = { Text(stringResource(R.string.amount)) },
            supportingText = {
                Text(
                    maxLabel,
                    color = if (exceedsAvailable) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.outline
                )
            },
            isError = exceedsAvailable,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
            enabled = canSave
        )

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = uiState.description,
            onValueChange = { viewModel.updateDescription(it) },
            label = { Text(stringResource(R.string.wallet_note_optional)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth(),
            enabled = canSave
        )

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedButton(
            onClick = { datePicker.show() },
            modifier = Modifier.fillMaxWidth(),
            enabled = canSave || isEditMode
        ) {
            Text(stringResource(R.string.wallet_date, DateUtils.formatDate(uiState.selectedDate)))
        }

        Spacer(modifier = Modifier.height(24.dp))

        val isValid = amount != null && amount > 0 && canSave && !exceedsAvailable

        Button(
            onClick = {
                coroutineScope.launch {
                    when (val validation = viewModel.validateWalletMove()) {
                        is WalletMoveValidation.Valid -> {
                            if (viewModel.saveWalletMove() >= 0L) {
                                viewModel.resetForm()
                                viewModel.emitNavigateBack()
                            }
                        }
                        is WalletMoveValidation.Invalid -> {
                            blockedMessage = validation.message
                            showBlockedDialog = true
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = isValid
        ) {
            Text(stringResource(if (isEditMode) R.string.wallet_update_move else R.string.wallet_move_money))
        }

        if (isSalaryMode && !isEditMode && yearSummary.isNotEmpty()) {
            Spacer(modifier = Modifier.height(24.dp))
            WalletYearSummaryCard(year = viewModel.summaryYear, summaries = yearSummary)
        }
    }
    }
}

@Composable
private fun liquidAccountLabel(type: AccountType): String = stringResource(
    if (type == AccountType.BANK) R.string.account_bank else R.string.account_cash
)
