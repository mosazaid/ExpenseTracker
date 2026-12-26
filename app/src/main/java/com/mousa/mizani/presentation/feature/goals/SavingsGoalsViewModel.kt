package com.mousa.mizani.presentation.feature.goals

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.preferences.SavingsGoalStore
import com.mousa.mizani.domain.calculator.BalanceCalculator
import com.mousa.mizani.domain.goals.SavingsGoal
import com.mousa.mizani.domain.goals.SavingsGoalMath
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Savings goals and the vault money they are set aside from. */
@HiltViewModel
class SavingsGoalsViewModel @Inject constructor(
    private val store: SavingsGoalStore,
    private val balanceCalculator: BalanceCalculator
) : ViewModel() {

    val goals: StateFlow<List<SavingsGoal>> = store.goals
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _vaultBalance = MutableStateFlow(0.0)
    val vaultBalance: StateFlow<Double> = _vaultBalance.asStateFlow()

    fun refreshVault() {
        viewModelScope.launch {
            try {
                _vaultBalance.value = balanceCalculator.getAvailableBalance(AccountType.DEPOSIT)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Vault balance not available", e)
            }
        }
    }

    fun save(goal: SavingsGoal) {
        if (goal.name.isBlank() || goal.target <= 0.0) return
        viewModelScope.launch { store.save(goal.copy(name = goal.name.trim())) }
    }

    fun delete(goal: SavingsGoal) {
        viewModelScope.launch { store.delete(goal.id) }
    }

    /**
     * Sets [amount] more aside for the goal (negative takes it back). It can never use more than the
     * vault money not yet set aside, nor go below zero.
     */
    fun setAside(goal: SavingsGoal, amount: Double) {
        viewModelScope.launch {
            val free = SavingsGoalMath.unassigned(_vaultBalance.value, store.goals.first())
            val change = amount.coerceIn(-goal.saved, free)
            if (change == 0.0) return@launch
            store.save(goal.copy(saved = goal.saved + change))
        }
    }

    private companion object {
        const val TAG = "SavingsGoalsVM"
    }
}
