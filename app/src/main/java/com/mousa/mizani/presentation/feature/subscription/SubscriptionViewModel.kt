package com.mousa.mizani.presentation.feature.subscription

import androidx.lifecycle.ViewModel
import com.mousa.mizani.presentation.common.MessageText
import com.mousa.mizani.R
import androidx.lifecycle.viewModelScope
import com.mousa.mizani.data.preferences.UserPreferences
import com.mousa.mizani.domain.monetization.PlanTier
import com.mousa.mizani.domain.monetization.ProTrialManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SubscriptionUiState(
    val status: ProTrialManager.ProStatus = ProTrialManager.calculateStatus(0L, false),
    val selectedTier: PlanTier = PlanTier.PRO,
    val isAnnualBilling: Boolean = true,
    val feedbackMessage: MessageText? = null
)

@HiltViewModel
class SubscriptionViewModel @Inject constructor(
    private val userPreferences: UserPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(SubscriptionUiState())
    val uiState: StateFlow<SubscriptionUiState> = _uiState.asStateFlow()

    init {
        initTrialAndObserve()
    }

    private fun initTrialAndObserve() {
        viewModelScope.launch {
            val savedTimestamp = userPreferences.proTrialStartTimestamp.first()
            if (savedTimestamp == 0L) {
                userPreferences.setProTrialStartTimestamp(System.currentTimeMillis())
            }

            launch {
                userPreferences.proTrialStartTimestamp.collect { startTs ->
                    updateStatus(startTs = startTs)
                }
            }

            launch {
                userPreferences.isProSubscriber.collect { isSub ->
                    updateStatus(isSub = isSub)
                }
            }

            launch {
                userPreferences.isOwnerBypass.collect { isOwner ->
                    updateStatus(isOwner = isOwner)
                }
            }

            launch {
                userPreferences.userPlanTier.collect { tierName ->
                    val tier = try { PlanTier.valueOf(tierName) } catch (_: Exception) { PlanTier.PRO }
                    _uiState.value = _uiState.value.copy(selectedTier = tier)
                }
            }
        }
    }

    private suspend fun updateStatus(
        startTs: Long? = null,
        isSub: Boolean? = null,
        isOwner: Boolean? = null
    ) {
        val currentTs = startTs ?: userPreferences.proTrialStartTimestamp.first()
        val currentSub = isSub ?: userPreferences.isProSubscriber.first()
        val currentOwner = isOwner ?: userPreferences.isOwnerBypass.first()
        val tierStr = userPreferences.userPlanTier.first()
        val tier = try { PlanTier.valueOf(tierStr) } catch (_: Exception) { PlanTier.PRO_PLUS }

        val newStatus = ProTrialManager.calculateStatus(
            trialStartTimestamp = currentTs,
            isSubscribed = currentSub,
            selectedTier = tier,
            isOwnerBypass = currentOwner
        )

        _uiState.value = _uiState.value.copy(status = newStatus)
    }

    fun toggleOwnerBypass() {
        viewModelScope.launch {
            val current = userPreferences.isOwnerBypass.first()
            val newBypass = !current
            userPreferences.setIsOwnerBypass(newBypass)
            _uiState.value = _uiState.value.copy(
                feedbackMessage = MessageText(
                    if (newBypass) R.string.sub_pro_msg_owner_on else R.string.sub_pro_msg_owner_off
                )
            )
            updateStatus(isOwner = newBypass)
        }
    }

    fun selectBillingCycle(isAnnual: Boolean) {
        _uiState.value = _uiState.value.copy(isAnnualBilling = isAnnual)
    }

    fun selectTier(tier: PlanTier) {
        _uiState.value = _uiState.value.copy(selectedTier = tier)
    }

    fun subscribe(tier: PlanTier) {
        viewModelScope.launch {
            userPreferences.setIsProSubscriber(true)
            userPreferences.setUserPlanTier(tier.name)
            _uiState.value = _uiState.value.copy(
                feedbackMessage = MessageText(R.string.sub_pro_msg_welcome, listOf(tier.displayName))
            )
            updateStatus()
        }
    }

    fun restorePurchases() {
        viewModelScope.launch {
            val isSub = userPreferences.isProSubscriber.first()
            if (isSub) {
                _uiState.value = _uiState.value.copy(feedbackMessage = MessageText(R.string.sub_pro_msg_restored))
            } else {
                _uiState.value = _uiState.value.copy(
                    feedbackMessage = MessageText(R.string.sub_pro_msg_trial_active)
                )
            }
        }
    }

    fun clearFeedback() {
        _uiState.value = _uiState.value.copy(feedbackMessage = null)
    }
}

