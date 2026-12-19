package com.mousa.mizani.presentation

import com.mousa.mizani.R
import com.mousa.mizani.domain.features.FeatureChoices
import com.mousa.mizani.domain.features.ToolGroup
import com.mousa.mizani.presentation.feature.main.more.MoreGroup
import com.mousa.mizani.presentation.feature.main.more.MoreMenu
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MoreMenuVisibilityTest {

    private fun labels(choices: FeatureChoices) = MoreMenu.visibleEntries(choices).map { it.labelRes }

    @Test
    fun `everything shown lists every entry`() {
        assertEquals(MoreMenu.entries, MoreMenu.visibleEntries(FeatureChoices()))
    }

    @Test
    fun `hiding Islamic tools removes the whole Islamic group`() {
        val visible = MoreMenu.visibleEntries(FeatureChoices().withTool(ToolGroup.ISLAMIC, shown = false))
        assertTrue(visible.none { it.group == MoreGroup.ISLAMIC })
    }

    @Test
    fun `hiding travel and planning extras removes only those tools`() {
        val choices = FeatureChoices().withTool(ToolGroup.TRAVEL, false).withTool(ToolGroup.PLANNING_EXTRAS, false)
        val shown = labels(choices)
        listOf(R.string.more_item_trips, R.string.more_item_exchange, R.string.more_item_calendar, R.string.more_item_goals,
            R.string.more_item_runway, R.string.more_item_price_memory).forEach { assertFalse(shown.contains(it)) }
        listOf(R.string.more_item_salary_plan, R.string.more_item_vault, R.string.more_item_zakah, R.string.settings,
            R.string.more_item_help).forEach { assertTrue(shown.contains(it)) }
    }

    @Test
    fun `core entries stay even when every tool group is hidden`() {
        val shown = labels(FeatureChoices.SIMPLE)
        listOf(R.string.more_item_salary_plan, R.string.more_item_recurring, R.string.more_item_budgets, R.string.more_item_loans,
            R.string.more_item_debts, R.string.more_item_vault, R.string.settings, R.string.more_item_help)
            .forEach { assertTrue(shown.contains(it)) }
    }
}
