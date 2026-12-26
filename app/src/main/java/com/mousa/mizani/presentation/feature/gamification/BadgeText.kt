package com.mousa.mizani.presentation.feature.gamification

import androidx.annotation.StringRes
import com.mousa.mizani.R
import com.mousa.mizani.data.preferences.GameFeature
import com.mousa.mizani.domain.gamification.Badge

/** Emoji, title and how-to-earn text for each badge. */
internal data class BadgeText(val emoji: String, @StringRes val title: Int, @StringRes val howTo: Int)

internal fun Badge.text(): BadgeText = when (this) {
    Badge.FIRST_FULL_MONTH -> BadgeText("📅", R.string.badge_full_month, R.string.badge_full_month_how)
    Badge.THREE_SALARIES_PLANNED -> BadgeText("🗂️", R.string.badge_three_plans, R.string.badge_three_plans_how)
    Badge.STREAK_30 -> BadgeText("🔥", R.string.badge_streak_30, R.string.badge_streak_30_how)
    Badge.RUNWAY_1 -> BadgeText("🛟", R.string.badge_runway_1, R.string.badge_runway_1_how)
    Badge.RUNWAY_3 -> BadgeText("🛡️", R.string.badge_runway_3, R.string.badge_runway_3_how)
    Badge.RUNWAY_6 -> BadgeText("🏰", R.string.badge_runway_6, R.string.badge_runway_6_how)
    Badge.DEBT_SETTLED -> BadgeText("🤝", R.string.badge_debt_settled, R.string.badge_debt_settled_how)
    Badge.LOAN_12_PAID -> BadgeText("🏦", R.string.badge_loan_12, R.string.badge_loan_12_how)
    Badge.SADAQAH_4 -> BadgeText("🤲", R.string.badge_sadaqah_4, R.string.badge_sadaqah_4_how)
    Badge.ZAKAH_WORKED_OUT -> BadgeText("🌙", R.string.badge_zakah, R.string.badge_zakah_how)
    Badge.GOAL_25 -> BadgeText("🌱", R.string.badge_goal_25, R.string.badge_goal_how)
    Badge.GOAL_50 -> BadgeText("🌿", R.string.badge_goal_50, R.string.badge_goal_how)
    Badge.GOAL_75 -> BadgeText("🌳", R.string.badge_goal_75, R.string.badge_goal_how)
    Badge.GOAL_100 -> BadgeText("🏆", R.string.badge_goal_100, R.string.badge_goal_how)
}

internal data class FeatureText(@StringRes val title: Int, @StringRes val summary: Int)

internal fun GameFeature.text(): FeatureText = when (this) {
    GameFeature.STREAK -> FeatureText(R.string.game_feature_streak, R.string.game_feature_streak_desc)
    GameFeature.SCORECARD -> FeatureText(R.string.game_feature_scorecard, R.string.game_feature_scorecard_desc)
    GameFeature.BADGES -> FeatureText(R.string.game_feature_badges, R.string.game_feature_badges_desc)
    GameFeature.CELEBRATIONS -> FeatureText(R.string.game_feature_celebrations, R.string.game_feature_celebrations_desc)
    GameFeature.HEALTH_TREND -> FeatureText(R.string.game_feature_health_trend, R.string.game_feature_health_trend_desc)
    GameFeature.CHALLENGES -> FeatureText(R.string.game_feature_challenges, R.string.game_feature_challenges_desc)
}
