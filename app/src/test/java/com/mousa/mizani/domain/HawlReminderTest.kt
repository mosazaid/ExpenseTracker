package com.mousa.mizani.domain

import com.mousa.mizani.domain.islamic.HawlReminder
import com.mousa.mizani.domain.islamic.HawlStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HawlReminderTest {

    private val day = 24L * 60 * 60 * 1000
    private val start = 1_000L * day

    @Test
    fun `the hawl ends one lunar year after the start`() {
        assertEquals(start + 354 * day, HawlReminder.dueMillis(start))
    }

    @Test
    fun `nothing to remind early in the year`() {
        assertNull(HawlReminder.stageToRemind(start, now = start + 100 * day, alreadyReminded = emptySet()))
    }

    @Test
    fun `a week before, then on the day, each once`() {
        val weekBefore = start + 348 * day
        assertEquals(HawlStage.WEEK_BEFORE, HawlReminder.stageToRemind(start, weekBefore, emptySet()))
        assertNull(HawlReminder.stageToRemind(start, weekBefore, setOf(HawlStage.WEEK_BEFORE)))

        val due = start + 355 * day
        assertEquals(HawlStage.DUE, HawlReminder.stageToRemind(start, due, setOf(HawlStage.WEEK_BEFORE)))
        assertNull(HawlReminder.stageToRemind(start, due, setOf(HawlStage.WEEK_BEFORE, HawlStage.DUE)))
    }

    @Test
    fun `a missed week-before reminder is skipped once the hawl is due`() {
        assertEquals(HawlStage.DUE, HawlReminder.stageToRemind(start, start + 360 * day, emptySet()))
    }

    @Test
    fun `days left never goes below zero`() {
        assertEquals(4, HawlReminder.daysLeft(start, start + 350 * day))
        assertEquals(0, HawlReminder.daysLeft(start, start + 400 * day))
    }
}
