package com.mousa.mizani.domain.gamification

/** Milestones shown on the badge shelf (B3, plus the savings goal steps of B4). */
enum class Badge {
    FIRST_FULL_MONTH,
    THREE_SALARIES_PLANNED,
    STREAK_30,
    RUNWAY_1,
    RUNWAY_3,
    RUNWAY_6,
    DEBT_SETTLED,
    LOAN_12_PAID,
    SADAQAH_4,
    ZAKAH_WORKED_OUT,
    GOAL_25,
    GOAL_50,
    GOAL_75,
    GOAL_100
}

/** What the badges are decided from; gathered from the data by the badge loader. */
data class BadgeFacts(
    val fullMonthsRecorded: Int = 0,
    val plannedSalaries: Int = 0,
    val bestStreak: Int = 0,
    val runwayMonths: Double = 0.0,
    val debtsSettled: Int = 0,
    val mostLoanPaymentsPaid: Int = 0,
    val sadaqahGiven: Int = 0,
    val zakahWorkedOut: Boolean = false,
    val goalPercents: List<Int> = emptyList()
)

object BadgeRules {
    const val FULL_MONTH_DAYS = 20
    private const val PLANNED_SALARIES = 3
    private const val STREAK_DAYS = 30
    private const val LOAN_PAYMENTS = 12
    private const val SADAQAH_TIMES = 4

    fun earned(facts: BadgeFacts): Set<Badge> = buildSet {
        if (facts.fullMonthsRecorded >= 1) add(Badge.FIRST_FULL_MONTH)
        if (facts.plannedSalaries >= PLANNED_SALARIES) add(Badge.THREE_SALARIES_PLANNED)
        if (facts.bestStreak >= STREAK_DAYS) add(Badge.STREAK_30)
        if (facts.runwayMonths >= 1.0) add(Badge.RUNWAY_1)
        if (facts.runwayMonths >= 3.0) add(Badge.RUNWAY_3)
        if (facts.runwayMonths >= 6.0) add(Badge.RUNWAY_6)
        if (facts.debtsSettled >= 1) add(Badge.DEBT_SETTLED)
        if (facts.mostLoanPaymentsPaid >= LOAN_PAYMENTS) add(Badge.LOAN_12_PAID)
        if (facts.sadaqahGiven >= SADAQAH_TIMES) add(Badge.SADAQAH_4)
        if (facts.zakahWorkedOut) add(Badge.ZAKAH_WORKED_OUT)
        val bestGoal = facts.goalPercents.maxOrNull() ?: 0
        if (bestGoal >= 25) add(Badge.GOAL_25)
        if (bestGoal >= 50) add(Badge.GOAL_50)
        if (bestGoal >= 75) add(Badge.GOAL_75)
        if (bestGoal >= 100) add(Badge.GOAL_100)
    }

    /** Months recorded on at least [FULL_MONTH_DAYS] different days, from the count of entry days per month. */
    fun fullMonths(entryDaysPerMonth: Collection<Int>): Int = entryDaysPerMonth.count { it >= FULL_MONTH_DAYS }
}
