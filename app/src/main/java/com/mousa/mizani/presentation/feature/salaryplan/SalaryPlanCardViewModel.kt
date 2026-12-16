package com.mousa.mizani.presentation.feature.salaryplan

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mousa.mizani.domain.usecase.LoadSalaryPlanUseCase
import com.mousa.mizani.domain.usecase.SalaryPlan
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The plan's figures for the Overview card. */
@HiltViewModel
class SalaryPlanCardViewModel @Inject constructor(
    private val loadSalaryPlan: LoadSalaryPlanUseCase
) : ViewModel() {
    private val _plan = MutableStateFlow<SalaryPlan?>(null)
    val plan: StateFlow<SalaryPlan?> = _plan.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            try {
                _plan.value = loadSalaryPlan()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The plan part of the card is optional: on failure only the budget part shows.
                Log.e("SalaryPlanCard", "Loading the plan failed", e)
                _plan.value = null
            }
        }
    }
}
