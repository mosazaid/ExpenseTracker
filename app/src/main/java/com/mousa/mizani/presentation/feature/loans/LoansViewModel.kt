package com.mousa.mizani.presentation.feature.loans

import androidx.lifecycle.ViewModel
import com.mousa.mizani.presentation.common.MessageText
import com.mousa.mizani.R
import androidx.lifecycle.viewModelScope
import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.ConfiguredLoan
import com.mousa.mizani.data.preferences.UserPreferences
import com.mousa.mizani.domain.calculator.BalanceCalculator
import com.mousa.mizani.domain.model.MonthlyLoanItem
import com.mousa.mizani.domain.repository.ILoanRepository
import com.mousa.mizani.core.format.CurrencyUtils
import com.mousa.mizani.domain.calculator.PeriodCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class LoansViewModel @Inject constructor(
    private val loanRepository: ILoanRepository,
    private val userPreferences: UserPreferences,
    private val balanceCalculator: BalanceCalculator,
    private val periodCalculator: PeriodCalculator
) : ViewModel() {

    val lastLoanSheetDate: StateFlow<String?> = userPreferences.lastLoanSheetDate
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun markLoanSheetShownToday() {
        val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        viewModelScope.launch {
            userPreferences.setLastLoanSheetDate(todayStr)
        }
    }

    val configuredLoans: StateFlow<List<ConfiguredLoan>> = loanRepository.getAllConfiguredLoans()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _monthlyItems = MutableStateFlow<List<MonthlyLoanItem>>(emptyList())
    val monthlyItems: StateFlow<List<MonthlyLoanItem>> = _monthlyItems.asStateFlow()

    /** Payments being saved right now; touched only on the main thread. */
    private val paymentsInProgress = mutableSetOf<Long>()

    private val _preservedAmount = MutableStateFlow(0.0)
    val preservedAmount: StateFlow<Double> = _preservedAmount.asStateFlow()

    private val hasLoadedMonthlyData = MutableStateFlow(false)

    /**
     * Whether today's loan payment sheet is still to come. Null until the loans and the last
     * shown date are read, so another opening question cannot slip in ahead of it.
     */
    val isLoanSheetDue: StateFlow<Boolean?> = combine(
        hasLoadedMonthlyData, _monthlyItems, userPreferences.lastLoanSheetDate
    ) { isLoaded, items, lastShownDate ->
        if (!isLoaded) {
            null
        } else {
            items.any { !it.payment.isPaid } && lastShownDate != LocalDate.now().toString()
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    init {
        viewModelScope.launch {
            userPreferences.monthMode.collect {
                loadMonthlyData()
            }
        }
    }

    fun loadMonthlyData() {
        viewModelScope.launch {
            val mode = userPreferences.monthMode.first()
            val monthKey = periodCalculator.getMonthKey(Date(), mode)
            val items = loanRepository.getMonthlyLoanItems(monthKey)
            _monthlyItems.value = items
            _preservedAmount.value = items.filter { !it.payment.isPaid }.sumOf { it.payment.amount }
            hasLoadedMonthlyData.value = true
        }
    }

    fun saveConfiguredLoan(
        name: String,
        amount: Double,
        accountType: AccountType,
        deductFromIncome: Boolean = true,
        id: Long = 0L
    ) {
        viewModelScope.launch {
            // Fix (2026-12-26): an edit reset the loan's status and creation date, so it starts from
            // the stored loan.
            val existing = if (id == 0L) null else loanRepository.getLoanById(id)
            val loan = existing?.copy(
                name = name,
                defaultAmount = amount,
                accountType = accountType,
                deductFromIncome = deductFromIncome
            ) ?: ConfiguredLoan(
                name = name,
                defaultAmount = amount,
                accountType = accountType,
                deductFromIncome = deductFromIncome
            )
            loanRepository.saveConfiguredLoan(loan)
            loadMonthlyData()
        }
    }

    fun deleteConfiguredLoan(id: Long) {
        viewModelScope.launch {
            loanRepository.deleteConfiguredLoan(id)
            loadMonthlyData()
        }
    }

    fun updatePaymentAmountForThisMonth(paymentId: Long, newAmount: Double) {
        viewModelScope.launch {
            loanRepository.updateMonthlyPaymentAmount(paymentId, newAmount)
            loadMonthlyData()
        }
    }

    suspend fun getAvailableBalance(accountType: AccountType): Double {
        return balanceCalculator.getAvailableBalance(accountType)
    }

    fun deductAndPayLoan(
        paymentId: Long,
        customAmount: Double? = null,
        accountType: AccountType? = null,
        onComplete: (success: Boolean, errorMessage: MessageText?) -> Unit = { _, _ -> }
    ) {
        // A second tap while the first payment is being saved is ignored.
        if (!paymentsInProgress.add(paymentId)) return
        viewModelScope.launch {
            try {
                payLoan(paymentId, customAmount, accountType, onComplete)
            } finally {
                paymentsInProgress.remove(paymentId)
            }
        }
    }

    private suspend fun payLoan(
        paymentId: Long,
        customAmount: Double?,
        accountType: AccountType?,
        onComplete: (success: Boolean, errorMessage: MessageText?) -> Unit
    ) {
        val payment = loanRepository.getPaymentById(paymentId)
        if (payment == null) {
            onComplete(false, MessageText(R.string.loans_err_payment_not_found))
            return
        }
        if (payment.isPaid) {
            // Already paid (from the reminder or another screen): nothing to record again.
            loadMonthlyData()
            onComplete(true, null)
            return
        }
        val loanConfig = loanRepository.getLoanById(payment.loanConfigId)
        val targetAccount = accountType ?: loanConfig?.accountType ?: payment.accountType
        val finalAmount = customAmount ?: payment.amount

        if (finalAmount <= 0.0) {
            onComplete(false, MessageText(R.string.loans_err_amount_zero))
            return
        }

        val currentBalance = balanceCalculator.getAvailableBalance(targetAccount)
        if (com.mousa.mizani.domain.calculator.exceedsBalance(finalAmount, currentBalance)) {
            val accName = MessageText(
                if (targetAccount == AccountType.BANK) R.string.account_bank else R.string.account_cash
            )
            onComplete(
                false,
                MessageText(
                    R.string.loan_insufficient_balance,
                    listOf(
                        accName,
                        CurrencyUtils.formatCurrency(currentBalance),
                        CurrencyUtils.formatCurrency(finalAmount)
                    )
                )
            )
            return
        }

        if (finalAmount != payment.amount) {
            loanRepository.updateMonthlyPaymentAmount(paymentId, finalAmount)
        }

        val result = loanRepository.deductAndPayLoan(paymentId, targetAccount)
        loadMonthlyData()
        if (result != null) {
            onComplete(true, null)
        } else {
            onComplete(false, MessageText(R.string.loans_err_deduct_failed))
        }
    }

    fun getPaymentHistoryForLoanFlow(loanConfigId: Long): kotlinx.coroutines.flow.Flow<List<com.mousa.mizani.data.database.dao.LoanPaymentHistoryItem>> {
        return loanRepository.getPaymentHistoryForLoanFlow(loanConfigId)
    }
}
