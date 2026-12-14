package com.mousa.mizani.presentation.feature.salaryplan

import android.util.Log
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mousa.mizani.R
import com.mousa.mizani.core.format.CurrencyUtils
import com.mousa.mizani.domain.usecase.GetSalaryPlanStatusUseCase
import com.mousa.mizani.domain.usecase.SalaryPlanStatus
import com.mousa.mizani.presentation.theme.FinanceNegative
import com.mousa.mizani.presentation.theme.FinancePositive
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SalaryPlanCardViewModel @Inject constructor(
    private val getStatus: GetSalaryPlanStatusUseCase
) : ViewModel() {
    private val _status = MutableStateFlow<SalaryPlanStatus?>(null)
    val status: StateFlow<SalaryPlanStatus?> = _status.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            try {
                _status.value = getStatus()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The card is optional: on failure it simply stays hidden.
                Log.e("SalaryPlanCard", "Loading the plan status failed", e)
                _status.value = null
            }
        }
    }

}

/**
 * Overview card: "Plan this salary" with no plan; truly free money and any shortfall with one.
 */
@Composable
fun SalaryPlanOverviewCard(
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SalaryPlanCardViewModel = hiltViewModel()
) {
    LaunchedEffect(Unit) { viewModel.refresh() }
    val status by viewModel.status.collectAsState()
    val current = status ?: return
    val summary = current.summary
    val money: (Double) -> String = { CurrencyUtils.formatCurrency(it) }

    Card(
        modifier = modifier.fillMaxWidth().clickable(onClick = onOpen),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                Icons.Outlined.Savings,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.salary_plan_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                if (summary == null) {
                    Text(
                        text = stringResource(R.string.salary_plan_card_prompt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (summary.shortfall > 0) {
                    Text(
                        text = stringResource(
                            R.string.salary_plan_shortfall,
                            money(summary.available),
                            money(summary.stillReserved),
                            money(summary.shortfall)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = FinanceNegative
                    )
                } else {
                    Text(
                        text = stringResource(R.string.salary_plan_card_free, money(summary.trulyFree)),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = FinancePositive
                    )
                    Text(
                        text = stringResource(
                            R.string.salary_plan_card_details,
                            money(current.freePerDay),
                            money(summary.stillReserved)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
