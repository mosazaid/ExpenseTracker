package com.mousa.mizani.presentation.feature.overview

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.navigation.NavController
import com.mousa.mizani.data.database.entities.Category
import com.mousa.mizani.data.preferences.GameFeature
import com.mousa.mizani.domain.usecase.GamificationSnapshot
import com.mousa.mizani.presentation.common.localizedCategoryName
import com.mousa.mizani.presentation.feature.gamification.CelebrationOverlay
import com.mousa.mizani.presentation.feature.gamification.GamificationViewModel
import com.mousa.mizani.presentation.feature.gamification.ScorecardCard
import com.mousa.mizani.presentation.feature.gamification.ScorecardSheet
import com.mousa.mizani.presentation.feature.gamification.StreakCard
import com.mousa.mizani.presentation.feature.gamification.ChallengeCard
import com.mousa.mizani.domain.usecase.ChallengeState
import com.mousa.mizani.presentation.navigation.SalaryPlan

/** Screen-only state for the scorecard sheet and a celebration started from it. */
internal class OverviewGameUi {
    var showScorecard by mutableStateOf(false)
    var celebrateScorecard by mutableStateOf(false)
}

@Composable
internal fun rememberOverviewGameUi(): OverviewGameUi = remember { OverviewGameUi() }

/** The streak and the scorecard cards, each only when its switch is on. */
internal fun LazyListScope.gamificationItems(
    game: GamificationSnapshot,
    challenge: ChallengeState,
    ui: OverviewGameUi,
    viewModel: GamificationViewModel,
    categoryName: (Long) -> String
) {
    val streak = game.streak
    if (GameFeature.STREAK in game.features && streak != null) {
        item(key = "streak-card") { StreakCard(streak, viewModel::markNoSpendToday) }
    }
    if (challenge.active != null || challenge.suggestion != null) {
        item(key = "challenge-card") {
            ChallengeCard(challenge, categoryName, viewModel::acceptChallenge, viewModel::skipChallenge, viewModel::finishChallenge)
        }
    }
    val scorecard = game.scorecard
    if (scorecard != null) {
        item(key = "scorecard-card") {
            ScorecardCard(scorecard) {
                ui.showScorecard = true
                ui.celebrateScorecard = GameFeature.CELEBRATIONS in game.features && scorecard.keptCount > 0
            }
        }
    }
}

/** The scorecard sheet and the celebration, drawn above Overview. */
@Composable
internal fun OverviewGamificationLayer(
    game: GamificationSnapshot,
    ui: OverviewGameUi,
    viewModel: GamificationViewModel,
    navController: NavController,
    categoryMap: Map<Long, Category>
) {
    val scorecard = game.scorecard
    if (ui.showScorecard && scorecard != null) {
        val names = categoryMap.mapValues { (_, category) -> localizedCategoryName(category.name) }
        ScorecardSheet(
            scorecard = scorecard,
            categoryName = { id -> names[id].orEmpty() },
            onStartPlan = {
                ui.showScorecard = false
                viewModel.dismissScorecard()
                navController.navigate(SalaryPlan)
            },
            onDismiss = {
                ui.showScorecard = false
                viewModel.dismissScorecard()
            }
        )
    }
    if (game.celebrate || ui.celebrateScorecard) {
        Popup(properties = PopupProperties(focusable = false)) {
            CelebrationOverlay(newBadges = if (GameFeature.BADGES in game.features) game.newBadges else emptySet()) {
                ui.celebrateScorecard = false
                viewModel.celebrationShown()
            }
        }
    }
}
