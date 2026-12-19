package com.mousa.mizani.presentation.feature.features

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mousa.mizani.data.preferences.FeaturePreferences
import com.mousa.mizani.data.preferences.GameFeature
import com.mousa.mizani.data.preferences.GamificationPreferences
import com.mousa.mizani.domain.features.FeatureChoices
import com.mousa.mizani.domain.features.HomeCard
import com.mousa.mizani.domain.features.ToolGroup
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Reads and changes what the user shows: Overview cards, tool groups in More and the motivation features. */
@HiltViewModel
class FeatureChoicesViewModel @Inject constructor(
    private val featurePreferences: FeaturePreferences,
    private val gamePreferences: GamificationPreferences
) : ViewModel() {

    val choices: StateFlow<FeatureChoices> = featurePreferences.choices
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), FeatureChoices.EVERYTHING)

    val motivation: StateFlow<Set<GameFeature>> = gamePreferences.enabledFeatures
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), GameFeature.entries.toSet())

    fun setCard(card: HomeCard, shown: Boolean) = update { it.withCard(card, shown) }

    fun setTool(tool: ToolGroup, shown: Boolean) = update { it.withTool(tool, shown) }

    fun setMotivation(feature: GameFeature, enabled: Boolean) {
        viewModelScope.launch { gamePreferences.setFeatureEnabled(feature, enabled) }
    }

    /** Simple turns motivation off as well; Everything turns it all back on. */
    fun applyPreset(preset: FeatureChoices) {
        val motivationOn = preset == FeatureChoices.EVERYTHING
        viewModelScope.launch {
            featurePreferences.save(preset)
            GameFeature.entries.forEach { gamePreferences.setFeatureEnabled(it, motivationOn) }
        }
    }

    fun finishSetup(onDone: () -> Unit) {
        viewModelScope.launch {
            featurePreferences.markSetupDone()
            onDone()
        }
    }

    private fun update(change: (FeatureChoices) -> FeatureChoices) {
        viewModelScope.launch { featurePreferences.save(change(featurePreferences.choices.first())) }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
