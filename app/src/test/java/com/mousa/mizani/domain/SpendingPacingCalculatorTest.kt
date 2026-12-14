package com.mousa.mizani.domain

import com.mousa.mizani.domain.calculator.PacingStatus
import com.mousa.mizani.domain.calculator.SpendingPacingCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Date

class SpendingPacingCalculatorTest {

    private fun date(year: Int, month: Int, day: Int, hour: Int = 12, minute: Int = 0, second: Int = 0): Date =
        Calendar.getInstance().apply {
            clear()
            set(year, month, day, hour, minute, second)
        }.time

    private val octStart = date(2026, Calendar.OCTOBER, 1, 0)
    private val octEnd = date(2026, Calendar.OCTOBER, 31, 23, 59, 59)

    @Test
    fun `days remaining counts today`() {
        val analysis = SpendingPacingCalculator.analyze(
            totalIncome = 1000.0,
            totalExpense = 100.0,
            currentDate = date(2026, Calendar.OCTOBER, 15)
        )

        assertEquals(15, analysis.dayOfPeriod)
        assertEquals(31, analysis.totalPeriodDays)
        assertEquals(17, analysis.daysRemaining) // Oct 15..31 inclusive
        assertEquals(900.0 / 17, analysis.safeDailySpendRemaining, 0.001)
    }

    @Test
    fun `low spending is super saver with a surplus`() {
        val analysis = SpendingPacingCalculator.analyze(
            totalIncome = 1000.0,
            totalExpense = 100.0,
            currentDate = date(2026, Calendar.OCTOBER, 15)
        )

        assertEquals(PacingStatus.SUPER_SAVER, analysis.status)
        assertTrue(analysis.projectedDifference > 0)
    }

    @Test
    fun `fast spending is high burn with a deficit`() {
        // 50% of income spent by day 10 of 31
        val analysis = SpendingPacingCalculator.analyze(
            totalIncome = 1000.0,
            totalExpense = 500.0,
            currentDate = date(2026, Calendar.OCTOBER, 10)
        )

        assertEquals(PacingStatus.HIGH_BURN, analysis.status)
        assertTrue(analysis.projectedDifference < 0)
    }

    @Test
    fun `spending above the budget is a deficit with nothing left per day`() {
        val analysis = SpendingPacingCalculator.analyze(
            totalIncome = 500.0,
            totalExpense = 650.0,
            currentDate = date(2026, Calendar.OCTOBER, 20)
        )

        assertEquals(PacingStatus.DEFICIT_CRITICAL, analysis.status)
        assertEquals(0.0, analysis.safeDailySpendRemaining, 0.001)
    }

    @Test
    fun `zero income and unknown balance still produces an analysis`() {
        val analysis = SpendingPacingCalculator.analyze(
            totalIncome = 0.0,
            totalExpense = 50.0,
            currentDate = date(2026, Calendar.OCTOBER, 5)
        )

        assertNotNull(analysis)
        assertTrue(analysis.dailySpendRate > 0)
    }

    @Test
    fun `wallet is taken out of the budget when reserving the wallet`() {
        // Income 1700, wallet 1160, expense 150; Sep 24 - Oct 23, today Oct 2 (day 9)
        val analysis = SpendingPacingCalculator.analyze(
            totalIncome = 1700.0,
            totalExpense = 150.0,
            walletReserved = 1160.0,
            currentDate = date(2026, Calendar.OCTOBER, 2),
            periodStartDate = date(2026, Calendar.SEPTEMBER, 24, 0),
            periodEndDate = date(2026, Calendar.OCTOBER, 23, 23, 59, 59),
            reserveWalletFromBudget = true
        )

        assertEquals(540.0, analysis.baselineBudget, 0.001)
        assertEquals(30, analysis.totalPeriodDays)
        assertEquals(9, analysis.dayOfPeriod)
        assertEquals(22, analysis.daysRemaining) // Oct 2..23 inclusive
        assertEquals(390.0 / 22, analysis.safeDailySpendRemaining, 0.01)
    }

    @Test
    fun `carried forward savings add to the budget`() {
        val analysis = SpendingPacingCalculator.analyze(
            totalIncome = 1000.0 + 250.0,
            totalExpense = 200.0,
            walletReserved = 150.0,
            currentDate = date(2026, Calendar.OCTOBER, 10),
            periodStartDate = octStart,
            periodEndDate = octEnd,
            reserveWalletFromBudget = true
        )

        assertEquals(1100.0, analysis.baselineBudget, 0.001)
        assertEquals(22, analysis.daysRemaining)
        assertEquals(900.0 / 22, analysis.safeDailySpendRemaining, 0.01)
        assertTrue(analysis.projectedDifference >= 0)
    }

    @Test
    fun `missing salary uses money already spent plus money still available`() {
        // No income logged yet, 105 spent, 495 still in cash + bank: the period started with 600.
        val analysis = SpendingPacingCalculator.analyze(
            totalIncome = 0.0,
            totalExpense = 105.0,
            currentAvailableBalance = 495.0,
            currentDate = date(2026, Calendar.OCTOBER, 10),
            periodStartDate = octStart,
            periodEndDate = octEnd
        )

        assertEquals(600.0, analysis.baselineBudget, 0.001)
        assertEquals(105.0 / 600.0, analysis.budgetConsumedRatio.toDouble(), 0.01)
        assertNotEquals(PacingStatus.DEFICIT_CRITICAL, analysis.status)
        assertEquals(495.0 / 22, analysis.safeDailySpendRemaining, 0.01)
        assertFalse(analysis.isCappedByAvailableBalance)
    }

    @Test
    fun `small income with larger savings uses the real money`() {
        val analysis = SpendingPacingCalculator.analyze(
            totalIncome = 100.0,
            totalExpense = 105.0,
            currentAvailableBalance = 500.0,
            currentDate = date(2026, Calendar.OCTOBER, 12),
            periodStartDate = octStart,
            periodEndDate = octEnd
        )

        assertEquals(605.0, analysis.baselineBudget, 0.001)
        assertNotEquals(PacingStatus.DEFICIT_CRITICAL, analysis.status)
    }

    @Test
    fun `safe daily spend never exceeds the money in cash and bank`() {
        // Real phone data, Dec 13 2026: budget 1194.872 after wallet, spent 778.484,
        // but only 123.474 is left in cash + bank because last month ended in deficit.
        val analysis = SpendingPacingCalculator.analyze(
            totalIncome = 1294.872,
            totalExpense = 778.484,
            walletReserved = 100.0,
            currentAvailableBalance = 123.474,
            currentDate = date(2026, Calendar.DECEMBER, 13, 7, 50),
            periodStartDate = date(2026, Calendar.NOVEMBER, 26, 0),
            periodEndDate = date(2026, Calendar.DECEMBER, 25, 23, 59, 59),
            reserveWalletFromBudget = true
        )

        assertEquals(18, analysis.dayOfPeriod)
        assertEquals(13, analysis.daysRemaining)
        assertTrue(analysis.isCappedByAvailableBalance)
        assertEquals(123.474, analysis.remainingSpendable, 0.001)
        assertEquals(416.388 - 123.474, analysis.availableShortfall, 0.001)
        assertEquals(123.474 / 13, analysis.safeDailySpendRemaining, 0.001)
        assertEquals(778.484 + 123.474, analysis.baselineBudget, 0.001)
        assertTrue(analysis.projectedDifference < 0)
        assertEquals(PacingStatus.HIGH_BURN, analysis.status)
    }

    @Test
    fun `recurring bills are not projected forward`() {
        // 550 spent by day 10, of which 500 is rent: daily spending is only 5 a day.
        val analysis = SpendingPacingCalculator.analyze(
            totalIncome = 1000.0,
            totalExpense = 550.0,
            fixedExpense = 500.0,
            currentDate = date(2026, Calendar.OCTOBER, 10),
            periodStartDate = octStart,
            periodEndDate = octEnd
        )

        assertEquals(5.0, analysis.dailySpendRate, 0.001)
        assertEquals(550.0 + 5.0 * 21, analysis.projectedCycleSpend, 0.001)
        assertTrue(analysis.projectedDifference > 0)
    }

    @Test
    fun `status never claims on track while projecting a deficit`() {
        val today = date(2026, Calendar.OCTOBER, 18)
        for (income in listOf(300.0, 800.0, 1200.0, 2000.0)) {
            for (spentShare in listOf(0.05, 0.2, 0.4, 0.55, 0.6, 0.65, 0.8, 0.95)) {
                for (available in listOf<Double?>(null, 50.0, 400.0, 3000.0)) {
                    val analysis = SpendingPacingCalculator.analyze(
                        totalIncome = income,
                        totalExpense = income * spentShare,
                        currentAvailableBalance = available,
                        currentDate = today,
                        periodStartDate = octStart,
                        periodEndDate = octEnd
                    )
                    val calm = analysis.status == PacingStatus.OPTIMAL ||
                        analysis.status == PacingStatus.SUPER_SAVER
                    if (calm) {
                        assertTrue(
                            "income=$income share=$spentShare available=$available gave ${analysis.status} " +
                                "with ${analysis.projectedDifference}",
                            analysis.projectedDifference >= 0
                        )
                    }
                }
            }
        }
    }

    @Test
    fun `last day of the period counts as one day left`() {
        val analysis = SpendingPacingCalculator.analyze(
            totalIncome = 1000.0,
            totalExpense = 900.0,
            currentDate = date(2026, Calendar.OCTOBER, 31, 20),
            periodStartDate = octStart,
            periodEndDate = octEnd
        )

        assertEquals(31, analysis.dayOfPeriod)
        assertEquals(1, analysis.daysRemaining)
        assertEquals(100.0, analysis.safeDailySpendRemaining, 0.001)
    }
}
