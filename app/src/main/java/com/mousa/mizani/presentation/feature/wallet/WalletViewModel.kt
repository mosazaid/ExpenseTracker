package com.mousa.mizani.presentation.feature.wallet

import androidx.lifecycle.ViewModel
import com.mousa.mizani.presentation.common.MessageText
import com.mousa.mizani.R
import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.data.preferences.MonthMode
import com.mousa.mizani.data.preferences.UserPreferences
import com.mousa.mizani.domain.calculator.BalanceCalculator
import com.mousa.mizani.domain.constants.HistoryPeriod
import com.mousa.mizani.domain.calculator.PeriodCalculator
import com.mousa.mizani.domain.calculator.WalletCalculator
import com.mousa.mizani.domain.repository.ITransactionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import com.mousa.mizani.domain.calculator.SalaryWalletPeriodSummary
import kotlinx.coroutines.flow.stateIn
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import java.util.Date
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class WalletDirection {
    TO_WALLET,
    FROM_WALLET
}

@HiltViewModel
class WalletViewModel @Inject constructor(
    private val transactionRepository: ITransactionRepository,
    private val balanceCalculator: BalanceCalculator,
    private val walletCalculator: WalletCalculator,
    private val periodCalculator: PeriodCalculator,
    private val userPreferences: UserPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(WalletUiState())
    val uiState: StateFlow<WalletUiState> = _uiState.asStateFlow()
    private val _events = MutableSharedFlow<WalletUiEvent>()
    val events = _events.asSharedFlow()

    private var originalMove: Transaction? = null

    val monthMode = userPreferences.monthMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MonthMode.CALENDAR)

    /** Wallet left at the end of each salary month this year (salary mode only). */
    private val _yearSummary = MutableStateFlow<List<SalaryWalletPeriodSummary>>(emptyList())
    val yearSummary: StateFlow<List<SalaryWalletPeriodSummary>> = _yearSummary.asStateFlow()
    val summaryYear: Int = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)

    init {
        viewModelScope.launch {
            try {
                if (userPreferences.monthMode.first() == MonthMode.SALARY) {
                    _yearSummary.value = walletCalculator.getSalaryPeriodSummariesForYear(summaryYear)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("WalletViewModel", "Wallet year summary not loaded", e)
            }
        }
    }

    suspend fun loadWalletMoveForEdit(id: Long): Boolean {
        val transaction = transactionRepository.getTransactionById(id) ?: return false
        if (transaction.type != TransactionType.WALLET_MOVE) return false
        val direction = if (transaction.accountType == AccountType.WALLET) {
            WalletDirection.FROM_WALLET
        } else {
            WalletDirection.TO_WALLET
        }
        val liquidAccount = if (direction == WalletDirection.TO_WALLET) {
            transaction.accountType
        } else {
            transaction.toAccountType ?: AccountType.CASH
        }
        originalMove = transaction
        _uiState.value = WalletUiState(
            editingTransactionId = transaction.id,
            amount = transaction.amount.toString(),
            description = transaction.description,
            selectedDate = transaction.date,
            direction = direction,
            liquidAccount = liquidAccount
        )
        return true
    }

    /** Reads the stored setting: [monthMode] says CALENDAR until a screen has collected it. */
    suspend fun isSalaryMode(): Boolean = userPreferences.monthMode.first() == MonthMode.SALARY

    suspend fun isSelectedDateInOpenPeriod(): Boolean {
        return walletCalculator.isDateInOpenSalaryPeriod(_uiState.value.selectedDate)
    }

    suspend fun getWalletBalanceForSelectedPeriod(): Double {
        val excludeId = _uiState.value.editingTransactionId
        return walletCalculator.getCumulativeWalletBalance(excludeId)
    }

    suspend fun getAvailableLiquidBalance(account: AccountType): Double {
        val editingId = _uiState.value.editingTransactionId
        return if (editingId != null) {
            balanceCalculator.getAvailableBalanceExcluding(account, editingId)
        } else {
            balanceCalculator.getAvailableBalance(account)
        }
    }

    suspend fun canSave(): Boolean {
        if (!isSalaryMode()) return false
        if (!isSelectedDateInOpenPeriod()) return false
        val amount = _uiState.value.amount.toDoubleOrNull() ?: return false
        if (amount <= 0) return false
        return true
    }

    suspend fun validateWalletMove(): WalletMoveValidation {
        if (!isSalaryMode()) {
            return WalletMoveValidation.Invalid(MessageText(R.string.wallet_err_salary_only))
        }
        if (!isSelectedDateInOpenPeriod()) {
            return WalletMoveValidation.Invalid(MessageText(R.string.wallet_err_month_closed))
        }
        val state = _uiState.value
        val amount = state.amount.toDoubleOrNull()
            ?: return WalletMoveValidation.Invalid(MessageText(R.string.wallet_err_invalid_amount))
        if (amount <= 0) {
            return WalletMoveValidation.Invalid(MessageText(R.string.wallet_err_amount_zero))
        }
        return when (state.direction) {
            WalletDirection.TO_WALLET -> {
                val available = getAvailableLiquidBalance(state.liquidAccount)
                if (com.mousa.mizani.domain.calculator.exceedsBalance(amount, available)) {
                    val messageRes = if (state.liquidAccount == AccountType.BANK) {
                        R.string.wallet_err_not_enough_bank
                    } else {
                        R.string.wallet_err_not_enough_cash
                    }
                    WalletMoveValidation.Invalid(MessageText(messageRes, listOf(formatAmount(available))))
                } else {
                    WalletMoveValidation.Valid
                }
            }
            WalletDirection.FROM_WALLET -> {
                val walletAvailable = getWalletBalanceForSelectedPeriod()
                if (com.mousa.mizani.domain.calculator.exceedsBalance(amount, walletAvailable)) {
                    WalletMoveValidation.Invalid(
                        MessageText(R.string.wallet_err_not_enough_wallet, listOf(formatAmount(walletAvailable)))
                    )
                } else {
                    WalletMoveValidation.Valid
                }
            }
        }
    }

    suspend fun getMaxAllowedAmount(): Double {
        val state = _uiState.value
        return when (state.direction) {
            WalletDirection.TO_WALLET -> getAvailableLiquidBalance(state.liquidAccount).coerceAtLeast(0.0)
            WalletDirection.FROM_WALLET -> getWalletBalanceForSelectedPeriod().coerceAtLeast(0.0)
        }
    }

    suspend fun saveWalletMove(): Long {
        if (validateWalletMove() !is WalletMoveValidation.Valid) return -1L

        val state = _uiState.value
        val amount = state.amount.toDoubleOrNull() ?: return -1L
        val (from, to) = when (state.direction) {
            WalletDirection.TO_WALLET -> state.liquidAccount to AccountType.WALLET
            WalletDirection.FROM_WALLET -> AccountType.WALLET to state.liquidAccount
        }
        if (!walletCalculator.validateWalletMove(from, to)) return -1L

        val edited = Transaction(
            amount = amount,
            description = state.description.ifBlank {
                if (state.direction == WalletDirection.TO_WALLET) "To wallet" else "From wallet"
            },
            date = state.selectedDate,
            type = TransactionType.WALLET_MOVE,
            accountType = from,
            toAccountType = to,
            excludeFromMonthExpenses = true
        )
        // Fix (2026-12-26): an edit reset every field this form does not show. Only the form's own
        // fields are copied onto the stored entry.
        val transaction = originalMove?.copy(
            amount = edited.amount,
            description = edited.description,
            date = edited.date,
            accountType = edited.accountType,
            toAccountType = edited.toAccountType,
            allowNegativeBalance = edited.allowNegativeBalance,
            excludeFromMonthExpenses = edited.excludeFromMonthExpenses
        ) ?: edited
        return if (transaction.id == 0L) {
            transactionRepository.insertTransaction(transaction)
        } else {
            transactionRepository.updateTransaction(transaction)
            transaction.id
        }
    }

    fun updateAmount(amount: String) {
        _uiState.value = _uiState.value.copy(amount = amount)
    }

    fun updateDescription(description: String) {
        _uiState.value = _uiState.value.copy(description = description)
    }

    fun updateSelectedDate(date: Date) {
        _uiState.value = _uiState.value.copy(selectedDate = date)
    }

    fun updateDirection(direction: WalletDirection) {
        _uiState.value = _uiState.value.copy(direction = direction)
    }

    fun updateLiquidAccount(account: AccountType) {
        _uiState.value = _uiState.value.copy(liquidAccount = account)
    }

    fun resetForm() {
        originalMove = null
        _uiState.value = WalletUiState()
    }

    suspend fun emitNavigateBack() {
        _events.emit(WalletUiEvent.NavigateBack)
    }

    private fun formatAmount(amount: Double): String {
        return String.format(java.util.Locale.US, "%.3f", amount)
    }
}

sealed interface WalletMoveValidation {
    data object Valid : WalletMoveValidation
    data class Invalid(val message: MessageText) : WalletMoveValidation
}

data class WalletUiState(
    val editingTransactionId: Long? = null,
    val amount: String = "",
    val description: String = "",
    val selectedDate: Date = Date(),
    val direction: WalletDirection = WalletDirection.TO_WALLET,
    val liquidAccount: AccountType = AccountType.CASH
)

sealed interface WalletUiEvent {
    data object NavigateBack : WalletUiEvent
}

val LIQUID_ACCOUNTS = listOf(AccountType.CASH, AccountType.BANK)
