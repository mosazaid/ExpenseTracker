package com.mousa.mizani.presentation.feature.gamification

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mousa.mizani.R
import com.mousa.mizani.core.format.CurrencyUtils
import com.mousa.mizani.domain.gamification.Challenge
import com.mousa.mizani.domain.gamification.ChallengeProgress
import com.mousa.mizani.domain.gamification.ChallengeStatus
import com.mousa.mizani.domain.usecase.ChallengeState
import com.mousa.mizani.presentation.theme.FinanceNegative
import com.mousa.mizani.presentation.theme.FinancePositive

/** The salary's challenge (B5): a suggestion to accept, its progress, or how it ended. */
@Composable
fun ChallengeCard(
    state: ChallengeState,
    categoryName: (Long) -> String,
    onAccept: () -> Unit,
    onSkip: () -> Unit,
    onFinish: () -> Unit
) {
    val active = state.active
    val suggestion = state.suggestion
    when {
        active != null -> ActiveChallenge(active, categoryName, onFinish)
        suggestion != null -> SuggestedChallenge(suggestion, categoryName, onAccept, onSkip)
    }
}

@Composable
private fun SuggestedChallenge(challenge: Challenge, categoryName: (Long) -> String, onAccept: () -> Unit, onSkip: () -> Unit) {
    GameCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.challenge_try), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Text(challengeTitle(challenge, categoryName), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onAccept) { Text(stringResource(R.string.challenge_accept)) }
                TextButton(onClick = onSkip) { Text(stringResource(R.string.challenge_not_now)) }
            }
        }
    }
}

@Composable
private fun ActiveChallenge(progress: ChallengeProgress, categoryName: (Long) -> String, onFinish: () -> Unit) {
    val color = when (progress.status) {
        ChallengeStatus.LOST -> FinanceNegative
        ChallengeStatus.WON -> FinancePositive
        ChallengeStatus.ON_TRACK -> MaterialTheme.colorScheme.primary
    }
    GameCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("🎯 " + challengeTitle(progress.challenge, categoryName), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            LinearProgressIndicator(progress = { progress.fraction }, color = color, modifier = Modifier.fillMaxWidth())
            Text(progressText(progress), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (progress.status != ChallengeStatus.ON_TRACK) {
                Text(
                    stringResource(if (progress.status == ChallengeStatus.WON) R.string.challenge_won else R.string.challenge_lost),
                    style = MaterialTheme.typography.bodyMedium,
                    color = color
                )
                TextButton(onClick = onFinish) { Text(stringResource(R.string.challenge_done)) }
            }
        }
    }
}

@Composable
private fun challengeTitle(challenge: Challenge, categoryName: (Long) -> String): String = when (challenge) {
    is Challenge.CategoryCap ->
        stringResource(R.string.challenge_cap_title, categoryName(challenge.categoryId), CurrencyUtils.formatCurrency(challenge.limit))
    is Challenge.NoSpendDays -> stringResource(R.string.challenge_no_spend_title, challenge.target)
}

@Composable
private fun progressText(progress: ChallengeProgress): String = when (progress.challenge) {
    is Challenge.CategoryCap -> stringResource(
        R.string.challenge_cap_progress,
        CurrencyUtils.formatCurrency(progress.current),
        CurrencyUtils.formatCurrency(progress.target)
    )
    is Challenge.NoSpendDays -> stringResource(R.string.challenge_no_spend_progress, progress.current.toInt(), progress.target.toInt())
}
