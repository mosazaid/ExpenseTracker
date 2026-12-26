package com.mousa.mizani.domain.features

/** Overview cards the user may hide (ADR-010). Balance, quick actions and Cash/Bank always show. */
enum class HomeCard(val key: String) {
    MONTH_SUMMARY("month_summary"),
    HEALTH_SCORE("health_score"),
    PLAN_BUDGETS("plan_budgets"),
    INSIGHTS("insights"),
    SMS_INBOX("sms_inbox"),
    RECENT_ACTIVITY("recent_activity"),
    LOAN_BANNERS("loan_banners")
}

/** Groups of tools in More that the user may hide together. Core money screens always show. */
enum class ToolGroup(val key: String) {
    ISLAMIC("islamic"),
    TRAVEL("travel"),
    PLANNING_EXTRAS("planning_extras")
}

/**
 * What the user chose to hide. Hidden keys are stored rather than shown ones, so a card or tool added in a
 * later version shows until the user hides it.
 */
data class FeatureChoices(
    val hiddenCards: Set<HomeCard> = emptySet(),
    val hiddenTools: Set<ToolGroup> = emptySet()
) {
    fun shows(card: HomeCard): Boolean = card !in hiddenCards
    fun shows(tool: ToolGroup): Boolean = tool !in hiddenTools

    fun withCard(card: HomeCard, shown: Boolean): FeatureChoices =
        copy(hiddenCards = if (shown) hiddenCards - card else hiddenCards + card)

    fun withTool(tool: ToolGroup, shown: Boolean): FeatureChoices =
        copy(hiddenTools = if (shown) hiddenTools - tool else hiddenTools + tool)

    fun hiddenCardKeys(): Set<String> = hiddenCards.map { it.key }.toSet()
    fun hiddenToolKeys(): Set<String> = hiddenTools.map { it.key }.toSet()

    companion object {
        val EVERYTHING = FeatureChoices()

        /** The money cards only: no health score, no insights and no extra tools. */
        val SIMPLE = FeatureChoices(
            hiddenCards = setOf(HomeCard.HEALTH_SCORE, HomeCard.INSIGHTS),
            hiddenTools = ToolGroup.entries.toSet()
        )

        /** Stored keys back to choices; keys from an older or newer version are ignored. */
        fun fromKeys(hiddenCardKeys: Set<String>, hiddenToolKeys: Set<String>): FeatureChoices = FeatureChoices(
            hiddenCards = HomeCard.entries.filter { it.key in hiddenCardKeys }.toSet(),
            hiddenTools = ToolGroup.entries.filter { it.key in hiddenToolKeys }.toSet()
        )
    }
}
