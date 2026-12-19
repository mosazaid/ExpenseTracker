package com.mousa.mizani.domain

import com.mousa.mizani.domain.calculator.ReserveProgress
import com.mousa.mizani.domain.calculator.SubcategoryKey
import com.mousa.mizani.domain.gamification.Challenge
import com.mousa.mizani.domain.gamification.ChallengeRules
import com.mousa.mizani.domain.gamification.ChallengeStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class ChallengesTest {

    private val start = 100L
    private fun row(categoryId: Long, name: String, reserved: Double, spent: Double) =
        ReserveProgress(SubcategoryKey.of(categoryId, name), reserved, spent)

    @Test
    fun `suggests a cap on the planned category closest to running over`() {
        val rows = listOf(
            row(1, "Coffee", reserved = 30.0, spent = 25.0),
            row(1, "Snacks", reserved = 10.0, spent = 5.0),
            row(2, "Fuel", reserved = 60.0, spent = 20.0)
        )
        assertEquals(Challenge.CategoryCap(categoryId = 1, limit = 40.0, periodStart = start), ChallengeRules.suggest(rows, start))
    }

    @Test
    fun `skips the catch-all category even when it is closest to running over`() {
        val rows = listOf(
            row(9, "Other", reserved = 65.0, spent = 64.0),
            row(2, "Fuel", reserved = 60.0, spent = 20.0)
        )
        assertEquals(
            Challenge.CategoryCap(categoryId = 2, limit = 60.0, periodStart = start),
            ChallengeRules.suggest(rows, start, skipCategoryIds = setOf(9L))
        )
    }

    @Test
    fun `falls back to no-spend days when only the catch-all category is planned`() {
        val rows = listOf(row(9, "Other", reserved = 65.0, spent = 64.0))
        assertEquals(Challenge.NoSpendDays(target = 4, periodStart = start), ChallengeRules.suggest(rows, start, setOf(9L)))
    }

    @Test
    fun `recognises catch-all category names in English and Arabic`() {
        listOf("Other", " others ", "أخرى", "اخرى", "Misc").forEach { assertEquals(it, true, ChallengeRules.isCatchAll(it)) }
        listOf("Fuel", "Other bills").forEach { assertEquals(it, false, ChallengeRules.isCatchAll(it)) }
    }

    @Test
    fun `without a plan it suggests no-spend days`() {
        assertEquals(Challenge.NoSpendDays(target = 4, periodStart = start), ChallengeRules.suggest(emptyList(), start))
    }

    @Test
    fun `a cap is lost once spending passes it and won when the salary ends under it`() {
        val cap = Challenge.CategoryCap(1, 40.0, start)
        assertEquals(ChallengeStatus.ON_TRACK, ChallengeRules.progress(cap, current = 30.0, periodEnded = false).status)
        assertEquals(ChallengeStatus.LOST, ChallengeRules.progress(cap, current = 41.0, periodEnded = false).status)
        assertEquals(ChallengeStatus.WON, ChallengeRules.progress(cap, current = 39.0, periodEnded = true).status)
    }

    @Test
    fun `no-spend days are won on reaching the target and lost if the salary ends short`() {
        val days = Challenge.NoSpendDays(4, start)
        assertEquals(ChallengeStatus.ON_TRACK, ChallengeRules.progress(days, current = 2.0, periodEnded = false).status)
        assertEquals(ChallengeStatus.WON, ChallengeRules.progress(days, current = 4.0, periodEnded = false).status)
        assertEquals(ChallengeStatus.LOST, ChallengeRules.progress(days, current = 3.0, periodEnded = true).status)
    }

    @Test
    fun `progress fraction is capped at one`() {
        assertEquals(1f, ChallengeRules.progress(Challenge.NoSpendDays(4, start), 6.0, false).fraction, 0.001f)
    }
}
