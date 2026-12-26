package com.mousa.mizani.presentation.feature.gamification

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mousa.mizani.R
import com.mousa.mizani.core.format.CurrencyUtils
import com.mousa.mizani.domain.gamification.SalaryScorecard
import com.mousa.mizani.domain.gamification.ScorecardTip
import com.mousa.mizani.domain.gamification.StreakResult
import com.mousa.mizani.presentation.theme.FinanceNegative
import com.mousa.mizani.presentation.theme.FinancePositive

@Composable
internal fun GameCard(onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth().let { if (onClick != null) it.clickable(onClick = onClick) else it }
    ) { content() }
}

/** The recording streak (B1), with "No spending today" while today has no entry. */
@Composable
fun StreakCard(streak: StreakResult, onNoSpendToday: () -> Unit) {
    GameCard {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(if (streak.current > 0) "🔥" else "🌱", style = MaterialTheme.typography.headlineSmall)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (streak.current > 0) {
                        pluralStringResource(R.plurals.game_streak_days, streak.current, streak.current)
                    } else {
                        stringResource(R.string.game_streak_start)
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(
                        when {
                            streak.todayDone -> R.string.game_streak_today_done
                            streak.usedFreeDayThisWeek -> R.string.game_streak_free_day_used
                            else -> R.string.game_streak_today_open
                        }
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!streak.todayDone) {
                AssistChip(onClick = onNoSpendToday, label = { Text(stringResource(R.string.game_no_spend_today)) })
            }
        }
    }
}

/** Shown in the first week of a new salary until opened (B2). */
@Composable
fun ScorecardCard(scorecard: SalaryScorecard, onOpen: () -> Unit) {
    GameCard(onClick = onOpen) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("📋", style = MaterialTheme.typography.headlineSmall)
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.game_scorecard_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(R.string.game_scorecard_kept, scorecard.keptCount, scorecard.plannedCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(stringResource(R.string.game_scorecard_open), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** The one-screen summary of the last salary, ending with the way into this salary's plan. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScorecardSheet(
    scorecard: SalaryScorecard,
    categoryName: (Long) -> String,
    onStartPlan: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(R.string.game_scorecard_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            ScoreLine(stringResource(R.string.game_scorecard_kept_label), "${scorecard.keptCount} / ${scorecard.plannedCount}")
            ScoreLine(stringResource(R.string.game_scorecard_spent_vs_plan), "${CurrencyUtils.formatCurrency(scorecard.spent)} / ${CurrencyUtils.formatCurrency(scorecard.planned)}")
            if (scorecard.income > 0) {
                ScoreLine(
                    stringResource(R.string.game_scorecard_saved),
                    CurrencyUtils.formatCurrency(scorecard.saved),
                    isGood = scorecard.saved >= scorecard.plannedSaving
                )
            }
            scorecard.bestCategoryId?.let { ScoreLine(stringResource(R.string.game_scorecard_best), categoryName(it), isGood = true) }
            scorecard.worstCategoryId?.let { ScoreLine(stringResource(R.string.game_scorecard_worst), categoryName(it), isGood = false) }
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)) {
                Text(
                    text = tipText(scorecard.tip, categoryName),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(12.dp)
                )
            }
            Button(onClick = onStartPlan, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.game_scorecard_start_plan)) }
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.game_scorecard_later)) }
        }
    }
}

@Composable
private fun tipText(tip: ScorecardTip, categoryName: (Long) -> String): String = when (tip) {
    ScorecardTip.MakeAPlan -> stringResource(R.string.game_tip_make_plan)
    ScorecardTip.AllKept -> stringResource(R.string.game_tip_all_kept)
    is ScorecardTip.RaisePlanOrCut -> stringResource(
        R.string.game_tip_raise_or_cut,
        categoryName(tip.categoryId),
        CurrencyUtils.formatCurrency(tip.overBy)
    )
}

@Composable
private fun ScoreLine(label: String, value: String, isGood: Boolean? = null) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = when (isGood) {
                true -> FinancePositive
                false -> FinanceNegative
                null -> MaterialTheme.colorScheme.onSurface
            }
        )
    }
}
