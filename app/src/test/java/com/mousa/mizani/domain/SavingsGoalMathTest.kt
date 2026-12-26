package com.mousa.mizani.domain

import com.mousa.mizani.domain.goals.SavingsGoal
import com.mousa.mizani.domain.goals.SavingsGoalMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class SavingsGoalMathTest {

    private val zone = TimeZone.getTimeZone("UTC")

    private fun date(year: Int, month: Int, day: Int) = Calendar.getInstance(zone).apply {
        clear()
        set(year, month, day)
    }.timeInMillis

    private fun goal(target: Double, saved: Double, by: Long? = null) =
        SavingsGoal(id = 1, name = "Car", emoji = "🚗", target = target, saved = saved, targetDateMillis = by)

    @Test
    fun `percent is saved over target, capped at 100`() {
        assertEquals(40, SavingsGoalMath.percent(goal(3000.0, 1200.0)))
        assertEquals(100, SavingsGoalMath.percent(goal(3000.0, 3500.0)))
        assertEquals(0, SavingsGoalMath.percent(goal(0.0, 10.0)))
    }

    @Test
    fun `per salary spreads what is left over the salaries until the date`() {
        val now = date(2026, Calendar.DECEMBER, 18)
        val by = date(2027, Calendar.AUGUST, 1)
        // Jan … Aug is 8 salaries; 3000 − 1200 = 1800 → 225 a salary.
        assertEquals(225.0, SavingsGoalMath.perSalary(goal(3000.0, 1200.0, by), now, zone) ?: 0.0, 0.001)
    }

    @Test
    fun `a past or missing date asks for the rest in one salary or gives nothing`() {
        val now = date(2026, Calendar.DECEMBER, 18)
        assertEquals(1800.0, SavingsGoalMath.perSalary(goal(3000.0, 1200.0, date(2026, Calendar.JANUARY, 1)), now, zone) ?: 0.0, 0.001)
        assertNull(SavingsGoalMath.perSalary(goal(3000.0, 1200.0, null), now, zone))
        assertNull(SavingsGoalMath.perSalary(goal(3000.0, 3000.0, date(2027, Calendar.MAY, 1)), now, zone))
    }

    @Test
    fun `only the vault money not yet set aside can be put towards a goal`() {
        val goals = listOf(goal(3000.0, 1200.0), goal(500.0, 300.0).copy(id = 2))
        assertEquals(500.0, SavingsGoalMath.unassigned(vaultBalance = 2000.0, goals = goals), 0.001)
        assertEquals(0.0, SavingsGoalMath.unassigned(vaultBalance = 1000.0, goals = goals), 0.001)
    }
}
