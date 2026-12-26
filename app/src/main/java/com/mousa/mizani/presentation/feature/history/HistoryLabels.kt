package com.mousa.mizani.presentation.feature.history

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.mousa.mizani.R
import com.mousa.mizani.domain.constants.HistoryPeriod

/** Period name in the app language; the domain enum keeps its English label for non-UI use. */
@Composable
fun HistoryPeriod.localizedLabel(): String = stringResource(
    when (this) {
        HistoryPeriod.DAY -> R.string.txui_period_day
        HistoryPeriod.WEEK -> R.string.txui_period_week
        HistoryPeriod.MONTH -> R.string.txui_period_month
        HistoryPeriod.YEAR -> R.string.txui_period_year
    }
)
