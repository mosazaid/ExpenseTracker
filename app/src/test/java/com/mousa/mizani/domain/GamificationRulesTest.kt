package com.mousa.mizani.domain

import com.mousa.mizani.domain.calculator.ReserveProgress
import com.mousa.mizani.domain.calculator.SubcategoryKey
import com.mousa.mizani.domain.gamification.Badge
import com.mousa.mizani.domain.gamification.BadgeFacts
import com.mousa.mizani.domain.gamification.BadgeRules
import com.mousa.mizani.domain.gamification.HealthScore
import com.mousa.mizani.domain.gamification.RecordingStreak
import com.mousa.mizani.domain.gamification.SalaryScorecard
import com.mousa.mizani.domain.gamification.ScorecardTip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GamificationRulesTest {

    // ── Streak (B1)

    @Test
    fun `a streak counts days in a row ending today`() {
        val result = RecordingStreak.compute(activeDays = setOf(98L, 99L, 100L), today = 100L)
        assertEquals(3, result.current)
        assertTrue(result.todayDone)
    }

    @Test
    fun `today still open does not break the streak`() {
        val result = RecordingStreak.compute(activeDays = setOf(97L, 98L, 99L), today = 100L)
        assertEquals(3, result.current)
        assertFalse(result.todayDone)
    }

    @Test
    fun `one missed day a week is forgiven`() {
        val result = RecordingStreak.compute(activeDays = setOf(96L, 97L, 99L, 100L), today = 100L)
        assertEquals(4, result.current)
        assertTrue(result.usedFreeDayThisWeek)
    }

    @Test
    fun `two missed days in the same week break the streak`() {
        val result = RecordingStreak.compute(activeDays = setOf(94L, 95L, 97L, 99L, 100L), today = 100L)
        assertEquals(3, result.current)
    }

    @Test
    fun `missed days a week apart are each forgiven`() {
        val active = (80L..100L).toSet() - setOf(99L, 92L)
        assertEquals(19, RecordingStreak.compute(active, today = 100L).current)
    }

    @Test
    fun `no entries gives no streak`() {
        assertEquals(0, RecordingStreak.compute(emptySet(), today = 100L).current)
    }

    @Test
    fun `best streak finds the longest run in history`() {
        val active = (10L..40L).toSet() + (90L..95L).toSet()
        assertEquals(31, RecordingStreak.best(active))
    }

    // ── Health score (B7)

    @Test
    fun `health score keeps its old formula`() {
        // savings 20% → 7, budgets all kept → 35, no overspend → 15, no unpaid loans → 15.
        assertEquals(72, HealthScore.score(totalIncome = 1000.0, totalExpense = 800.0, budgetAdherence = 1f, unpaidLoans = 0))
    }

    @Test
    fun `trend compares with the previous period`() {
        assertEquals(6, HealthScore.trend(current = 72, previous = 66))
        assertNull(HealthScore.trend(current = 72, previous = null))
    }

    // ── Badges (B3)

    @Test
    fun `badges follow the facts`() {
        val facts = BadgeFacts(
            fullMonthsRecorded = 1,
            plannedSalaries = 3,
            bestStreak = 31,
            runwayMonths = 3.2,
            debtsSettled = 1,
            mostLoanPaymentsPaid = 11,
            sadaqahGiven = 4,
            zakahWorkedOut = false,
            goalPercents = listOf(55)
        )
        val earned = BadgeRules.earned(facts)
        assertTrue(Badge.FIRST_FULL_MONTH in earned)
        assertTrue(Badge.THREE_SALARIES_PLANNED in earned)
        assertTrue(Badge.STREAK_30 in earned)
        assertTrue(Badge.RUNWAY_1 in earned && Badge.RUNWAY_3 in earned)
        assertFalse(Badge.RUNWAY_6 in earned)
        assertTrue(Badge.DEBT_SETTLED in earned)
        assertFalse(Badge.LOAN_12_PAID in earned)
        assertTrue(Badge.SADAQAH_4 in earned)
        assertFalse(Badge.ZAKAH_WORKED_OUT in earned)
        assertTrue(Badge.GOAL_25 in earned && Badge.GOAL_50 in earned)
        assertFalse(Badge.GOAL_75 in earned)
    }

    @Test
    fun `a full month needs entries on 20 days`() {
        assertEquals(1, BadgeRules.fullMonths(listOf(19, 20, 5)))
    }

    // ── Salary scorecard (B2)

    private fun row(categoryId: Long, sub: String?, reserved: Double, spent: Double) =
        ReserveProgress(SubcategoryKey.of(categoryId, sub), reserved, spent)

    @Test
    fun `scorecard counts categories kept within plan`() {
        val rows = listOf(
            row(1, "Coffee", 30.0, 20.0),
            row(1, "Lunch", 50.0, 55.0), // category 1: 80 planned, 75 spent → kept
            row(2, null, 100.0, 140.0), // over by 40
            row(3, null, 60.0, 10.0) // 50 left
        )
        val card = SalaryScorecard.from(rows, income = 1000.0)
        assertEquals(2, card.keptCount)
        assertEquals(3, card.plannedCount)
        assertEquals(240.0, card.planned, 0.001)
        assertEquals(225.0, card.spent, 0.001)
        assertEquals(3L, card.bestCategoryId)
        assertEquals(2L, card.worstCategoryId)
        assertEquals(ScorecardTip.RaisePlanOrCut(2L, 40.0), card.tip)
    }

    @Test
    fun `scorecard with everything kept says so`() {
        val card = SalaryScorecard.from(listOf(row(1, null, 50.0, 50.0)), income = 500.0)
        assertEquals(1, card.keptCount)
        assertNull(card.worstCategoryId)
        assertEquals(ScorecardTip.AllKept, card.tip)
    }

    @Test
    fun `scorecard without a plan suggests making one`() {
        assertEquals(ScorecardTip.MakeAPlan, SalaryScorecard.from(emptyList(), income = 500.0).tip)
    }
}
