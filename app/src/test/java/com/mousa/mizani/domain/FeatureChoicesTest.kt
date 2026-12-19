package com.mousa.mizani.domain

import com.mousa.mizani.domain.features.FeatureChoices
import com.mousa.mizani.domain.features.HomeCard
import com.mousa.mizani.domain.features.ToolGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeatureChoicesTest {

    @Test
    fun `everything shows by default`() {
        val choices = FeatureChoices()
        assertTrue(HomeCard.entries.all { choices.shows(it) })
        assertTrue(ToolGroup.entries.all { choices.shows(it) })
    }

    @Test
    fun `hiding and showing return new choices and leave the original alone`() {
        val original = FeatureChoices()
        val hidden = original.withCard(HomeCard.INSIGHTS, shown = false).withTool(ToolGroup.TRAVEL, shown = false)
        assertFalse(hidden.shows(HomeCard.INSIGHTS))
        assertFalse(hidden.shows(ToolGroup.TRAVEL))
        assertTrue(original.shows(HomeCard.INSIGHTS))
        assertTrue(hidden.withCard(HomeCard.INSIGHTS, shown = true).shows(HomeCard.INSIGHTS))
    }

    @Test
    fun `simple keeps the money cards and hides the extras`() {
        val simple = FeatureChoices.SIMPLE
        listOf(HomeCard.MONTH_SUMMARY, HomeCard.PLAN_BUDGETS, HomeCard.SMS_INBOX, HomeCard.RECENT_ACTIVITY, HomeCard.LOAN_BANNERS)
            .forEach { assertTrue(it.name, simple.shows(it)) }
        assertFalse(simple.shows(HomeCard.HEALTH_SCORE))
        assertFalse(simple.shows(HomeCard.INSIGHTS))
        assertTrue(ToolGroup.entries.none { simple.shows(it) })
    }

    @Test
    fun `stored keys round-trip and unknown keys are ignored`() {
        val choices = FeatureChoices().withCard(HomeCard.HEALTH_SCORE, false).withTool(ToolGroup.ISLAMIC, false)
        val restored = FeatureChoices.fromKeys(choices.hiddenCardKeys() + "old_card", choices.hiddenToolKeys() + "gone")
        assertEquals(choices, restored)
    }
}
