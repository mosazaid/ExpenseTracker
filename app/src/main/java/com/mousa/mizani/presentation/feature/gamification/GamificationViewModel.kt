package com.mousa.mizani.presentation.feature.gamification

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mousa.mizani.data.preferences.GameFeature
import com.mousa.mizani.data.preferences.GamificationPreferences
import com.mousa.mizani.domain.gamification.EpochDays
import com.mousa.mizani.domain.usecase.GamificationSnapshot
import com.mousa.mizani.domain.usecase.LoadGamificationUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Date
import javax.inject.Inject

/** Streak, scorecard, badges, celebrations and health trend, plus their on/off switches. */
@HiltViewModel
class GamificationViewModel @Inject constructor(
    private val loadGamification: LoadGamificationUseCase,
    private val loadChallenge: com.mousa.mizani.domain.usecase.LoadChallengeUseCase,
    private val preferences: GamificationPreferences
) : ViewModel() {

    private val _state = MutableStateFlow(GamificationSnapshot())
    val state: StateFlow<GamificationSnapshot> = _state.asStateFlow()

    private val _challenge = MutableStateFlow(com.mousa.mizani.domain.usecase.ChallengeState())
    val challenge: StateFlow<com.mousa.mizani.domain.usecase.ChallengeState> = _challenge.asStateFlow()

    val enabledFeatures: StateFlow<Set<GameFeature>> = preferences.enabledFeatures
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GameFeature.entries.toSet())

    fun refresh() {
        viewModelScope.launch {
            try {
                _state.value = loadGamification()
                _challenge.value = loadChallenge()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Could not load gamification", e)
            }
        }
    }

    /** "No spending today" keeps the streak going on a day without entries. */
    fun markNoSpendToday() {
        viewModelScope.launch {
            preferences.markNoSpendDay(EpochDays.of(Date()))
            refresh()
        }
    }

    fun dismissScorecard() {
        val period = _state.value.scorecardPeriodStart ?: return
        _state.value = _state.value.copy(scorecard = null)
        viewModelScope.launch { preferences.markScorecardSeen(period) }
    }

    fun celebrationShown() {
        _state.value = _state.value.copy(celebrate = false, newBadges = emptySet())
    }

    fun saveHealthScore(score: Int) {
        val period = _state.value.periodStart
        if (period == 0L) return
        viewModelScope.launch { preferences.saveHealthScore(period, score) }
    }

    fun acceptChallenge() {
        val suggestion = _challenge.value.suggestion ?: return
        viewModelScope.launch {
            preferences.startChallenge(suggestion)
            refresh()
        }
    }

    fun skipChallenge() {
        val suggestion = _challenge.value.suggestion ?: return
        _challenge.value = com.mousa.mizani.domain.usecase.ChallengeState()
        viewModelScope.launch { preferences.skipChallenge(suggestion.periodStart) }
    }

    /** Clears a won or lost challenge so a new one can be suggested. */
    fun finishChallenge() {
        viewModelScope.launch {
            preferences.endChallenge()
            refresh()
        }
    }

    fun setFeatureEnabled(feature: GameFeature, enabled: Boolean) {
        viewModelScope.launch { preferences.setFeatureEnabled(feature, enabled) }
    }

    private companion object {
        const val TAG = "GamificationVM"
    }
}
