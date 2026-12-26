package com.mousa.mizani.glance

import com.mousa.mizani.domain.calculator.PacingStatus
import android.content.Context
import android.util.Log
import androidx.annotation.StringRes
import com.mousa.mizani.R
import kotlinx.coroutines.CancellationException
import com.mousa.mizani.core.time.DateUtils
import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.data.preferences.MonthMode
import com.mousa.mizani.domain.constants.HistoryPeriod
import com.mousa.mizani.domain.calculator.SpendingPacingCalculator
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.first
import java.util.Date

object GlanceDataRepository {

    suspend fun getPaydayPacingData(context: Context): PaydayPacingWidgetData {
        return try {
            val entryPoint = EntryPointAccessors.fromApplication(
                context.applicationContext,
                GlanceWidgetEntryPoint::class.java
            )

            val balanceCalculator = entryPoint.balanceCalculator()
            val periodCalculator = entryPoint.periodCalculator()
            val walletCalculator = entryPoint.walletCalculator()
            val userPreferences = entryPoint.userPreferences()
            val transactionRepository = entryPoint.transactionRepository()

            val monthMode = userPreferences.monthMode.first()
            val now = Date()

            // Available liquid cash (Cash + Bank)
            val allTimeBalances = balanceCalculator.getAllTimeBalances()
            val liquidCash = allTimeBalances.total

            // Period bounds
            val bounds = periodCalculator.getBounds(HistoryPeriod.MONTH, now, monthMode)

            // Month summary financials
            val summary = balanceCalculator.buildMonthFinancialSummary(bounds.start, bounds.end)
            val walletBalance = if (monthMode == MonthMode.SALARY) {
                walletCalculator.getWalletBalance(bounds.start, bounds.end)
            } else 0.0

            // Carried forward savings
            val anchor = if (monthMode == MonthMode.SALARY) {
                periodCalculator.getCurrentPeriodAnchor(now)
            } else null
            val broughtForward = anchor?.carriedForwardBalance ?: 0.0

            val calcPrefs = userPreferences.getCalculationPreferences()
            val effectiveCarriedForward = if (calcPrefs.includeCarriedForwardInInsights) broughtForward else 0.0
            // Pacing analysis
            val pacing = SpendingPacingCalculator.analyze(
                totalIncome = summary.periodIncome + effectiveCarriedForward,
                totalExpense = summary.periodExpense,
                walletReserved = walletBalance,
                fixedExpense = summary.periodRecurringExpense,
                currentAvailableBalance = summary.currentBalances.total,
                currentDate = now,
                periodStartDate = bounds.start,
                periodEndDate = bounds.end,
                cycleLabel = bounds.label,
                useAvailableBalanceFloor = calcPrefs.useAvailableBalanceFloorInInsights,
                reserveWalletFromBudget = calcPrefs.reserveWalletInInsights
            )

            // Today's spending
            val startOfToday = DateUtils.getStartOfDay(now)
            val endOfToday = DateUtils.getEndOfDay(now)
            val todayTxns = transactionRepository.getTransactionsBetweenDatesSnapshot(startOfToday, endOfToday)
            val todaySpend = todayTxns.filter {
                it.type == TransactionType.EXPENSE &&
                it.accountType != AccountType.WALLET &&
                it.accountType != AccountType.DEPOSIT &&
                !it.excludeFromMonthExpenses
            }.sumOf { it.amount }

            val statusLabel = context.getString(pacingBadgeRes(pacing.status))

            PaydayPacingWidgetData(
                liquidCash = liquidCash,
                daysToPayday = pacing.daysRemaining,
                safeDailySpend = pacing.safeDailySpendRemaining,
                todaySpend = todaySpend,
                pacingStatus = pacing.status,
                pacingLabel = statusLabel,
                cycleLabel = bounds.label
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("GlanceDataRepository", "Building the pacing widget failed", e)
            PaydayPacingWidgetData(
                liquidCash = 0.0,
                daysToPayday = 30,
                safeDailySpend = 0.0,
                todaySpend = 0.0,
                pacingStatus = PacingStatus.OPTIMAL,
                pacingLabel = context.getString(R.string.pacing_badge_on_track),
                cycleLabel = ""
            )
        }
    }

    @StringRes
    private fun pacingBadgeRes(status: PacingStatus): Int = when (status) {
        PacingStatus.SUPER_SAVER -> R.string.pacing_badge_super_saver
        PacingStatus.OPTIMAL -> R.string.pacing_badge_on_track
        PacingStatus.MODERATE_BURN -> R.string.pacing_badge_elevated
        PacingStatus.HIGH_BURN -> R.string.pacing_badge_high
        PacingStatus.DEFICIT_CRITICAL -> R.string.pacing_badge_deficit
    }

    suspend fun getQuickAddData(context: Context): QuickAddWidgetData {
        return try {
            val entryPoint = EntryPointAccessors.fromApplication(
                context.applicationContext,
                GlanceWidgetEntryPoint::class.java
            )

            val balanceCalculator = entryPoint.balanceCalculator()
            val transactionRepository = entryPoint.transactionRepository()
            val now = Date()

            val allTimeBalances = balanceCalculator.getAllTimeBalances()
            val liquidCash = allTimeBalances.total

            val startOfToday = DateUtils.getStartOfDay(now)
            val endOfToday = DateUtils.getEndOfDay(now)
            val todayTxns = transactionRepository.getTransactionsBetweenDatesSnapshot(startOfToday, endOfToday)
            val todaySpend = todayTxns.filter {
                it.type == TransactionType.EXPENSE &&
                it.accountType != AccountType.WALLET &&
                it.accountType != AccountType.DEPOSIT &&
                !it.excludeFromMonthExpenses
            }.sumOf { it.amount }

            QuickAddWidgetData(
                todaySpend = todaySpend,
                availableLiquid = liquidCash
            )
        } catch (_: Exception) {
            QuickAddWidgetData(
                todaySpend = 0.0,
                availableLiquid = 0.0
            )
        }
    }
}

