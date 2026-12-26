package com.mousa.mizani.domain.usecase

import android.util.Log
import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.data.preferences.GameFeature
import com.mousa.mizani.data.preferences.GamificationPreferences
import com.mousa.mizani.data.preferences.UserPreferences
import com.mousa.mizani.domain.calculator.BalanceCalculator
import com.mousa.mizani.domain.constants.HistoryPeriod
import com.mousa.mizani.domain.calculator.PeriodCalculator
import com.mousa.mizani.domain.gamification.Badge
import com.mousa.mizani.domain.gamification.BadgeFacts
import com.mousa.mizani.domain.gamification.BadgeRules
import com.mousa.mizani.domain.gamification.EpochDays
import com.mousa.mizani.domain.gamification.RecordingStreak
import com.mousa.mizani.domain.gamification.SalaryScorecard
import com.mousa.mizani.domain.gamification.StreakResult
import com.mousa.mizani.domain.repository.ILoanRepository
import com.mousa.mizani.domain.repository.ISalaryPlanRepository
import com.mousa.mizani.domain.repository.ITransactionRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Date
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/** Everything Overview needs for the streak, scorecard, badges and celebrations. */
data class GamificationSnapshot(
    val features: Set<GameFeature> = emptySet(),
    val streak: StreakResult? = null,
    val periodStart: Long = 0L,
    val previousHealthScore: Int? = null,
    val earnedBadges: Set<Badge> = emptySet(),
    val newBadges: Set<Badge> = emptySet(),
    val scorecard: SalaryScorecard? = null,
    val scorecardPeriodStart: Long? = null,
    val celebrate: Boolean = false
)

/**
 * Reads the records once and works out the game state. Only gamification preferences are written
 * (best streak, earned badges); money records are never changed.
 */
class LoadGamificationUseCase @Inject constructor(
    private val transactionRepository: ITransactionRepository,
    private val salaryPlanRepository: ISalaryPlanRepository,
    private val loanRepository: ILoanRepository,
    private val balanceCalculator: BalanceCalculator,
    private val periodCalculator: PeriodCalculator,
    private val loadSalaryPlan: LoadSalaryPlanUseCase,
    private val userPreferences: UserPreferences,
    private val gamePreferences: GamificationPreferences,
    private val goalStore: com.mousa.mizani.data.preferences.SavingsGoalStore
) {
    suspend operator fun invoke(now: Date = Date()): GamificationSnapshot = withContext(Dispatchers.Default) {
        val features = gamePreferences.enabledFeatures.first()
        val mode = userPreferences.monthMode.first()
        val period = periodCalculator.getBounds(HistoryPeriod.MONTH, now, mode)
        val previousPeriod = periodCalculator.getBounds(HistoryPeriod.MONTH, Date(period.start.time - 1), mode)
        val transactions = transactionRepository.getAllTransactionsSnapshot()

        val activeDays = EpochDays.entryDays(transactions) + gamePreferences.noSpendDays.first()
        val streak = RecordingStreak.compute(activeDays, EpochDays.of(now))
        gamePreferences.recordStreak(maxOf(streak.current, RecordingStreak.best(activeDays)))

        val earned = BadgeRules.earned(badgeFacts(transactions, now))
        val newBadges = gamePreferences.addEarnedBadges(earned)
        val debtJustSettled = gamePreferences.updateSettledDebts(transactions.count { it.isDebtSettled })

        val scorecard = if (GameFeature.SCORECARD in features) scorecardFor(now, period.start, previousPeriod.start) else null
        GamificationSnapshot(
            features = features,
            streak = streak,
            periodStart = period.start.time,
            previousHealthScore = gamePreferences.healthScores.first()[previousPeriod.start.time],
            earnedBadges = gamePreferences.earnedBadges.first(),
            newBadges = newBadges,
            scorecard = scorecard,
            scorecardPeriodStart = scorecard?.let { period.start.time },
            celebrate = GameFeature.CELEBRATIONS in features && (newBadges.isNotEmpty() || debtJustSettled)
        )
    }

    /** The last salary's scorecard, during the first week of a new one and until the user has seen it. */
    private suspend fun scorecardFor(now: Date, periodStart: Date, previousStart: Date): SalaryScorecard? {
        val daysIn = TimeUnit.MILLISECONDS.toDays(now.time - periodStart.time)
        if (daysIn >= SCORECARD_DAYS) return null
        if (gamePreferences.scorecardSeenPeriod.first() == periodStart.time) return null
        return try {
            val last = loadSalaryPlan(Date(previousStart.time + 1))
            SalaryScorecard.from(last.summary.rows, last.income).takeIf { it.plannedCount > 0 }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Scorecard not available", e)
            null
        }
    }

    private suspend fun badgeFacts(transactions: List<Transaction>, now: Date): BadgeFacts = BadgeFacts(
        fullMonthsRecorded = BadgeRules.fullMonths(entryDaysPerPastMonth(transactions, now)),
        plannedSalaries = plannedSalaries(now),
        bestStreak = gamePreferences.bestStreak.first(),
        runwayMonths = runwayMonths(transactions, now),
        debtsSettled = transactions.count { it.isDebtSettled },
        mostLoanPaymentsPaid = mostLoanPaymentsPaid(),
        sadaqahGiven = gamePreferences.sadaqahGiven.first(),
        zakahWorkedOut = gamePreferences.zakahWorkedOut.first(),
        goalPercents = goalStore.goals.first().map(com.mousa.mizani.domain.goals.SavingsGoalMath::percent)
    )

    private suspend fun mostLoanPaymentsPaid(): Int = loanRepository.getActiveLoans().maxOfOrNull { loan ->
        loanRepository.getPaymentHistoryForLoanFlow(loan.id).first().count { it.isPaid }
    } ?: 0

    private fun entryDaysPerPastMonth(transactions: List<Transaction>, now: Date): Collection<Int> {
        val calendar = Calendar.getInstance()
        fun monthIndex(date: Date) = calendar.apply { time = date }.let { it.get(Calendar.YEAR) * 12 + it.get(Calendar.MONTH) }
        val thisMonth = monthIndex(now)
        return transactions.asSequence()
            .filter { it.type == TransactionType.EXPENSE || it.type == TransactionType.INCOME }
            .map { monthIndex(it.date) to calendar.get(Calendar.DAY_OF_MONTH) }
            .filter { it.first < thisMonth }
            .groupBy({ it.first }, { it.second })
            .values.map { it.toSet().size }
    }

    /** Salary plans saved, counted back from now; three is all the badge needs. */
    private suspend fun plannedSalaries(now: Date): Int {
        var count = 0
        var before = Date(now.time + TimeUnit.DAYS.toMillis(1))
        while (count < PLANS_FOR_BADGE) {
            val start = salaryPlanRepository.latestPlannedPeriodBefore(before) ?: break
            count++
            before = start
        }
        return count
    }

    /** Months the vault would cover at the average month spending of the last three months. */
    private suspend fun runwayMonths(transactions: List<Transaction>, now: Date): Double {
        val since = now.time - TimeUnit.DAYS.toMillis(RUNWAY_DAYS)
        val spent = transactions.filter {
            it.type == TransactionType.EXPENSE && !it.excludeFromMonthExpenses && it.date.time in since..now.time
        }.sumOf { it.amount }
        val perMonth = spent / RUNWAY_MONTHS
        if (perMonth <= 0.0) return 0.0
        return balanceCalculator.getAvailableBalance(AccountType.DEPOSIT) / perMonth
    }

    private companion object {
        const val TAG = "LoadGamification"
        const val SCORECARD_DAYS = 7L
        const val PLANS_FOR_BADGE = 3
        const val RUNWAY_DAYS = 90L
        const val RUNWAY_MONTHS = 3.0
    }
}
