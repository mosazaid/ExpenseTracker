package com.mousa.mizani.domain.gamification

import com.mousa.mizani.domain.calculator.ReserveProgress
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One opt-in challenge per salary (B5), suggested from the user's own plan. */
@Serializable
sealed interface Challenge {
    val periodStart: Long

    /** Keep a category's spending this salary under [limit] (its planned amount). */
    @Serializable
    @SerialName("cap")
    data class CategoryCap(val categoryId: Long, val limit: Double, override val periodStart: Long) : Challenge

    /** Mark [target] no-spend days this salary. */
    @Serializable
    @SerialName("no_spend")
    data class NoSpendDays(val target: Int, override val periodStart: Long) : Challenge
}

enum class ChallengeStatus { ON_TRACK, WON, LOST }

data class ChallengeProgress(
    val challenge: Challenge,
    val current: Double,
    val target: Double,
    val status: ChallengeStatus
) {
    val fraction: Float get() = if (target <= 0.0) 0f else (current / target).toFloat().coerceIn(0f, 1f)
}

object ChallengeRules {
    const val NO_SPEND_TARGET = 4
    private const val TOLERANCE = 0.0005

    /** Names of a catch-all category: it holds whatever fits nowhere else, so a cap on it teaches nothing. */
    private val CATCH_ALL_NAMES = setOf("other", "others", "misc", "miscellaneous", "أخرى", "اخرى", "متفرقات")

    fun isCatchAll(categoryName: String): Boolean = categoryName.trim().lowercase() in CATCH_ALL_NAMES

    /**
     * The planned category nearest to running over, leaving out [skipCategoryIds] (the catch-all ones),
     * or no-spend days when nothing else is planned.
     */
    fun suggest(rows: List<ReserveProgress>, periodStart: Long, skipCategoryIds: Set<Long> = emptySet()): Challenge {
        val atRisk = rows.filter { it.key.categoryId !in skipCategoryIds }
            .groupBy { it.key.categoryId }
            .map { (categoryId, group) -> Triple(categoryId, group.sumOf { it.reserved }, group.sumOf { it.spent }) }
            .filter { (_, reserved, _) -> reserved > 0.0 }
            .maxByOrNull { (_, reserved, spent) -> spent / reserved }
        return atRisk?.let { (categoryId, reserved, _) -> Challenge.CategoryCap(categoryId, reserved, periodStart) }
            ?: Challenge.NoSpendDays(NO_SPEND_TARGET, periodStart)
    }

    /** [current] is the money spent for a cap, or the no-spend days marked so far. */
    fun progress(challenge: Challenge, current: Double, periodEnded: Boolean): ChallengeProgress = when (challenge) {
        is Challenge.CategoryCap -> {
            val status = when {
                current > challenge.limit + TOLERANCE -> ChallengeStatus.LOST
                periodEnded -> ChallengeStatus.WON
                else -> ChallengeStatus.ON_TRACK
            }
            ChallengeProgress(challenge, current, challenge.limit, status)
        }
        is Challenge.NoSpendDays -> {
            val status = when {
                current >= challenge.target -> ChallengeStatus.WON
                periodEnded -> ChallengeStatus.LOST
                else -> ChallengeStatus.ON_TRACK
            }
            ChallengeProgress(challenge, current, challenge.target.toDouble(), status)
        }
    }
}
