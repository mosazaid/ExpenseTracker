package com.mousa.mizani.presentation.feature.calendar

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mousa.mizani.data.preferences.UserPreferences
import com.mousa.mizani.domain.calculator.CalendarEntry
import com.mousa.mizani.domain.calculator.PaydayCalendar
import com.mousa.mizani.domain.calculator.PeriodCalculator
import com.mousa.mizani.domain.model.MonthlyLoanItem
import com.mousa.mizani.domain.repository.ILoanRepository
import com.mousa.mizani.domain.repository.IRecurringRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Date
import javax.inject.Inject

/** What the payday calendar shows: dated items for the next month, and this month's unpaid loans. */
data class PaydayCalendarState(
    val entries: List<CalendarEntry> = emptyList(),
    val unpaidLoans: List<MonthlyLoanItem> = emptyList(),
    val isLoading: Boolean = true
)

/** The payday calendar (C3): salary, bills and loans in one list, read only. */
@HiltViewModel
class PaydayCalendarViewModel @Inject constructor(
    private val recurringRepository: IRecurringRepository,
    private val loanRepository: ILoanRepository,
    private val periodCalculator: PeriodCalculator,
    private val userPreferences: UserPreferences
) : ViewModel() {

    private val _state = MutableStateFlow(PaydayCalendarState())
    val state: StateFlow<PaydayCalendarState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            try {
                val now = Date()
                val from = startOfDay(now)
                val until = Calendar.getInstance().apply { time = from; add(Calendar.MONTH, 1) }.time
                val recurring = recurringRepository.getActiveRecurringTransactions().first()
                val monthKey = periodCalculator.getMonthKey(now, userPreferences.monthMode.first())
                val loans = loanRepository.getMonthlyLoanItems(monthKey).filter { !it.payment.isPaid && !it.payment.isDismissed }
                _state.value = PaydayCalendarState(PaydayCalendar.upcoming(recurring, from, until), loans, isLoading = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Payday calendar could not load", e)
                _state.value = _state.value.copy(isLoading = false)
            }
        }
    }

    private fun startOfDay(date: Date): Date = Calendar.getInstance().apply {
        time = date
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.time

    private companion object {
        const val TAG = "PaydayCalendarVM"
    }
}
