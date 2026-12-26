package com.mousa.mizani.presentation.feature.transfer

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.mousa.mizani.data.database.entities.AccountType
import androidx.compose.ui.res.stringResource
import com.mousa.mizani.R
import com.mousa.mizani.presentation.common.AppTopBar
import com.mousa.mizani.presentation.navigation.Overview
import com.mousa.mizani.core.format.CurrencyUtils
import com.mousa.mizani.core.time.DateUtils
import com.mousa.mizani.presentation.feature.transfer.TransferUiState
import com.mousa.mizani.presentation.feature.transfer.TransferViewModel
import kotlinx.coroutines.launch
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransferScreen(
    navController: NavController,
    transactionId: Long? = null,
    viewModel: TransferViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val calendar = Calendar.getInstance()
    val isEditMode = transactionId != null

    var availableBalance by remember { mutableStateOf<Double?>(null) }
    var showInsufficientDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                com.mousa.mizani.presentation.feature.transfer.TransferUiEvent.NavigateBack ->
                    navController.popBackStack()
            }
        }
    }

    LaunchedEffect(transactionId) {
        if (transactionId != null) {
            viewModel.loadTransferForEdit(transactionId)
        }
    }

    LaunchedEffect(uiState.transferFromAccount, uiState.editingTransactionId) {
        availableBalance = viewModel.getAvailableBalanceForEdit(uiState.transferFromAccount)
    }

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

    if (showInsufficientDialog) {
        AlertDialog(
            onDismissRequest = { showInsufficientDialog = false },
            title = { Text(stringResource(R.string.transfer_insufficient_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.transfer_insufficient_message,
                        accountLabel(uiState.transferFromAccount).lowercase(),
                        CurrencyUtils.formatCurrency(availableBalance ?: 0.0)
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showInsufficientDialog = false
                    coroutineScope.launch {
                        saveTransfer(viewModel, uiState, allowNegative = true)
                        viewModel.resetForm()
                        viewModel.emitNavigateBack()
                    }
                }) { Text(stringResource(R.string.transfer_allow_negative)) }
            },
            dismissButton = {
                TextButton(onClick = { showInsufficientDialog = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = if (isEditMode) stringResource(R.string.edit_transfer) else stringResource(R.string.action_transfer),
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
            Text(
                stringResource(
                    R.string.transfer_available,
                    accountLabel(uiState.transferFromAccount).lowercase(),
                    CurrencyUtils.formatCurrency(availableBalance ?: 0.0)
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
            )

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = uiState.amount,
            onValueChange = { viewModel.updateAmount(CurrencyUtils.cleanDecimalInput(it)) },
            label = { Text(stringResource(R.string.amount)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = uiState.description,
            onValueChange = { viewModel.updateDescription(it) },
            label = { Text(stringResource(R.string.transfer_note_optional)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(stringResource(R.string.transfer_from), style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AccountType.entries.filter { it != AccountType.WALLET }.forEach { type ->
                FilterChip(
                    selected = uiState.transferFromAccount == type,
                    onClick = { viewModel.updateTransferFromAccount(type) },
                    label = { Text(accountLabel(type)) }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(stringResource(R.string.transfer_to), style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AccountType.entries.filter { it != AccountType.WALLET }.forEach { type ->
                FilterChip(
                    selected = uiState.transferToAccount == type,
                    onClick = { viewModel.updateTransferToAccount(type) },
                    enabled = type != uiState.transferFromAccount,
                    label = { Text(accountLabel(type)) }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedButton(onClick = { datePicker.show() }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.transfer_date_value, DateUtils.formatDate(uiState.selectedDate)))
        }

        Spacer(modifier = Modifier.height(24.dp))

        val amount = uiState.amount.toDoubleOrNull()
        val isValid = amount != null && amount > 0 &&
            uiState.transferFromAccount != uiState.transferToAccount

        Button(
            onClick = {
                coroutineScope.launch {
                    if (amount == null) return@launch
                    val balance = viewModel.getAvailableBalanceForEdit(uiState.transferFromAccount)
                    if (com.mousa.mizani.domain.calculator.exceedsBalance(amount, balance)) {
                        showInsufficientDialog = true
                    } else {
                        saveTransfer(viewModel, uiState, allowNegative = false)
                        viewModel.resetForm()
                        viewModel.emitNavigateBack()
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = isValid
        ) {
            Text(if (isEditMode) stringResource(R.string.transfer_update) else stringResource(R.string.action_transfer))
        }
    }
    }
}

@Composable
private fun accountLabel(type: AccountType): String = when (type) {
    AccountType.BANK -> stringResource(R.string.account_bank)
    AccountType.CASH -> stringResource(R.string.account_cash)
    AccountType.DEPOSIT -> stringResource(R.string.account_deposit)
    AccountType.WALLET -> stringResource(R.string.account_wallet)
}

private suspend fun saveTransfer(
    viewModel: TransferViewModel,
    uiState: TransferUiState,
    allowNegative: Boolean
) {
    viewModel.saveTransfer(allowNegative)
}
