package com.mousa.mizani.domain.usecase

import com.mousa.mizani.data.preferences.GameFeature
import com.mousa.mizani.data.preferences.GamificationPreferences
import com.mousa.mizani.data.preferences.UserPreferences
import com.mousa.mizani.domain.calculator.PeriodCalculator
import com.mousa.mizani.domain.constants.HistoryPeriod
import com.mousa.mizani.domain.gamification.Challenge
import com.mousa.mizani.domain.gamification.ChallengeProgress
import com.mousa.mizani.domain.gamification.ChallengeRules
import com.mousa.mizani.domain.gamification.EpochDays
import com.mousa.mizani.domain.repository.ICategoryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.Date
import javax.inject.Inject

/** The accepted challenge with its progress, or a suggestion to accept (B5). */
data class ChallengeState(val active: ChallengeProgress? = null, val suggestion: Challenge? = null)

class LoadChallengeUseCase @Inject constructor(
    private val loadSalaryPlan: LoadSalaryPlanUseCase,
    private val categoryRepository: ICategoryRepository,
    private val periodCalculator: PeriodCalculator,
    private val userPreferences: UserPreferences,
    private val gamePreferences: GamificationPreferences
) {
    suspend operator fun invoke(now: Date = Date()): ChallengeState = withContext(Dispatchers.Default) {
        if (GameFeature.CHALLENGES !in gamePreferences.enabledFeatures.first()) return@withContext ChallengeState()
        val mode = userPreferences.monthMode.first()
        val currentStart = periodCalculator.getBounds(HistoryPeriod.MONTH, now, mode).start.time
        val accepted = gamePreferences.challenge.first()
        if (accepted != null) {
            val ended = accepted.periodStart != currentStart
            return@withContext ChallengeState(active = ChallengeRules.progress(accepted, currentValue(accepted), ended))
        }
        if (gamePreferences.challengeSkippedPeriod.first() == currentStart) return@withContext ChallengeState()
        val rows = loadSalaryPlan(now).summary.rows
        val catchAll = categoryRepository.getAllCategoriesSnapshot().filter { ChallengeRules.isCatchAll(it.name) }.map { it.id }.toSet()
        ChallengeState(suggestion = ChallengeRules.suggest(rows, currentStart, catchAll))
    }

    /** Money spent in the capped category, or no-spend days marked, within the challenge's own salary. */
    private suspend fun currentValue(challenge: Challenge): Double {
        val inPeriod = Date(challenge.periodStart + 1)
        return when (challenge) {
            is Challenge.CategoryCap -> loadSalaryPlan(inPeriod).summary.rows
                .filter { it.key.categoryId == challenge.categoryId }
                .sumOf { it.spent }
            is Challenge.NoSpendDays -> {
                val bounds = periodCalculator.getBounds(HistoryPeriod.MONTH, inPeriod, userPreferences.monthMode.first())
                val days = EpochDays.of(bounds.start)..EpochDays.of(bounds.end)
                gamePreferences.noSpendDays.first().count { it in days }.toDouble()
            }
        }
    }
}
