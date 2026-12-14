package com.mousa.mizani.domain

import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.RecurrenceFrequency
import com.mousa.mizani.data.database.entities.RecurringTransaction
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionSplit
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.domain.calculator.PlannedReserve
import com.mousa.mizani.domain.calculator.ReserveSuggestionCalculator
import com.mousa.mizani.domain.calculator.SalaryPlanCalculator
import com.mousa.mizani.domain.calculator.SubcategoryKey
import com.mousa.mizani.domain.calculator.expenseBySubcategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class SalaryPlanCalculatorTest {

    private val groceries = SubcategoryKey.of(1L, "Groceries")
    private val fuel = SubcategoryKey.of(2L, "Fuel")
    private val gift = SubcategoryKey.of(3L, "Gifts")

    // ── Suggestions ──────────────────────────────────────────────────────────

    @Test
    fun `suggests the median of three periods rounded up to 5`() {
        val periods = listOf(
            mapOf(groceries to 120.0),
            mapOf(groceries to 400.0), // one big month does not inflate the suggestion
            mapOf(groceries to 131.2)
        )

        val result = ReserveSuggestionCalculator.suggest(periods)

        assertTrue(result.hasEnoughHistory)
        val item = result.items.single()
        assertEquals(135.0, item.amount, 0.0001)
        assertTrue(item.preTicked)
        assertEquals(3, item.periodsWithSpend)
    }

    @Test
    fun `an exact multiple of 5 is not rounded up further`() {
        val periods = List(3) { mapOf(fuel to 60.0) }

        assertEquals(60.0, ReserveSuggestionCalculator.suggest(periods).items.single().amount, 0.0001)
    }

    @Test
    fun `spending in only 2 of the last 3 periods, like a trip across two months, is not suggested`() {
        val travel = SubcategoryKey.of(7L, "Travel")
        val periods = listOf(
            mapOf(fuel to 50.0),
            mapOf(fuel to 55.0, travel to 90.0),
            mapOf(fuel to 70.0, travel to 190.0)
        )

        val items = ReserveSuggestionCalculator.suggest(periods).items

        assertEquals(listOf(fuel), items.map { it.key })
        assertEquals(55.0, items.single().amount, 0.0001)
    }

    @Test
    fun `one-time spending in only one of the last 3 periods is not suggested`() {
        val periods = listOf(mapOf(fuel to 40.0), mapOf(gift to 42.0, fuel to 60.0), mapOf(fuel to 50.0))

        val items = ReserveSuggestionCalculator.suggest(periods).items

        assertEquals(listOf(fuel), items.map { it.key })
    }

    @Test
    fun `tiny regular amounts below 5 are not pre-ticked`() {
        val periods = List(3) { mapOf(fuel to 1.0) }

        assertFalse(ReserveSuggestionCalculator.suggest(periods).items.single().preTicked)
    }

    @Test
    fun `less than three complete periods means not enough history and no suggestions`() {
        val result = ReserveSuggestionCalculator.suggest(listOf(mapOf(fuel to 10.0), mapOf(fuel to 10.0)))

        assertFalse(result.hasEnoughHistory)
        assertTrue(result.items.isEmpty())
    }

    @Test
    fun `suggestions are ordered by amount, largest first`() {
        val periods = List(3) { mapOf(fuel to 20.0, groceries to 100.0) }

        assertEquals(listOf(groceries, fuel), ReserveSuggestionCalculator.suggest(periods).items.map { it.key })
    }

    @Test
    fun `category median sums subcategories per period before taking the median`() {
        val periods = listOf(
            mapOf(groceries to 100.0, SubcategoryKey.of(1L, "Bakery") to 20.0),
            mapOf(groceries to 300.0),
            mapOf(groceries to 90.0, SubcategoryKey.of(1L, "Bakery") to 12.0)
        )

        val medians = ReserveSuggestionCalculator.categoryMedians(periods)

        assertEquals(120.0, medians.getValue(1L), 0.0001)
    }

    // ── Subcategory keys and spend ───────────────────────────────────────────

    @Test
    fun `keys match names case-insensitively and blank names become Other`() {
        assertEquals(SubcategoryKey.of(1L, " groceries "), groceries)
        assertEquals("Other", SubcategoryKey.of(1L, "  ").name)
        assertEquals("Other", SubcategoryKey.of(1L, null).name)
    }

    @Test
    fun `expense by subcategory uses splits, skips commitments and non-expenses`() {
        val split = txn(id = 1, amount = 30.0)
        val plain = txn(id = 2, amount = 12.5, sub = "groceries")
        val recurring = txn(id = 3, amount = 99.0, sub = "Groceries", recurringId = 7)
        val income = txn(id = 4, amount = 500.0, sub = "Groceries", type = TransactionType.INCOME)
        val excluded = txn(id = 5, amount = 8.0, sub = "Groceries", excluded = true)
        val splits = mapOf(
            1L to listOf(
                TransactionSplit(transactionId = 1, subCategoryName = "Groceries", amount = 20.0),
                TransactionSplit(transactionId = 1, subCategoryName = null, amount = 10.0)
            )
        )

        val result = expenseBySubcategory(listOf(split, plain, recurring, income, excluded), splits)

        assertEquals(32.5, result.getValue(groceries), 0.0001)
        assertEquals(10.0, result.getValue(SubcategoryKey.of(1L, "Other")), 0.0001)
        assertEquals(2, result.size)
    }

    @Test
    fun `loan and debt categories and money lent are not spending to plan for`() {
        val loanPayment = txn(id = 1, amount = 582.44, sub = "House loan").copy(categoryId = 9L)
        val lent = txn(id = 2, amount = 1000.0, sub = "Ahmad").copy(debtType = "LENT")
        val food = txn(id = 3, amount = 40.0, sub = "Groceries")

        val result = expenseBySubcategory(
            listOf(loanPayment, lent, food),
            emptyMap(),
            excludedCategoryIds = setOf(9L)
        )

        assertEquals(mapOf(groceries to 40.0), result)
    }

    // ── Plan totals ──────────────────────────────────────────────────────────

    @Test
    fun `truly free is available minus what is still reserved`() {
        val reserves = listOf(PlannedReserve(groceries, 150.0), PlannedReserve(fuel, 60.0))

        val summary = SalaryPlanCalculator.summarize(reserves, mapOf(groceries to 50.0), available = 400.0)

        assertEquals(210.0, summary.totalReserved, 0.0001)
        assertEquals(160.0, summary.stillReserved, 0.0001)
        assertEquals(240.0, summary.trulyFree, 0.0001)
        assertEquals(0.0, summary.shortfall, 0.0001)
        assertEquals(100.0, summary.rows.first { it.key == groceries }.remaining, 0.0001)
    }

    @Test
    fun `an overspent reserve counts as zero remaining, never negative`() {
        val summary = SalaryPlanCalculator.summarize(
            listOf(PlannedReserve(fuel, 60.0)),
            mapOf(fuel to 80.0),
            available = 100.0
        )

        assertEquals(0.0, summary.rows.single().remaining, 0.0001)
        assertEquals(0.0, summary.stillReserved, 0.0001)
        assertTrue(summary.rows.single().isOverspent)
    }

    @Test
    fun `shortfall shows when the money left cannot cover what is still reserved`() {
        val summary = SalaryPlanCalculator.summarize(
            listOf(PlannedReserve(groceries, 150.0)),
            emptyMap(),
            available = 123.474
        )

        assertEquals(-26.526, summary.trulyFree, 0.0001)
        assertEquals(26.526, summary.shortfall, 0.0001)
    }

    @Test
    fun `commitments are recurring expenses still due before the period ends, each occurrence counted`() {
        val periodEnd = Date(30 * DAY)
        val rent = recurring(1, 300.0, RecurrenceFrequency.MONTHLY, due = 20 * DAY)
        val weekly = recurring(2, 10.0, RecurrenceFrequency.WEEKLY, due = 10 * DAY) // days 10, 17, 24
        val paidAlready = recurring(3, 50.0, RecurrenceFrequency.MONTHLY, due = 40 * DAY)
        val income = recurring(4, 900.0, RecurrenceFrequency.MONTHLY, due = 25 * DAY, type = TransactionType.INCOME)
        val paused = recurring(5, 70.0, RecurrenceFrequency.MONTHLY, due = 5 * DAY, active = false)

        val result = SalaryPlanCalculator.commitmentsDue(listOf(rent, weekly, paidAlready, income, paused), periodEnd)

        assertEquals(listOf(300.0, 30.0), result.map { it.amount })
        assertEquals(3, result[1].occurrences)
    }

    @Test
    fun `commitments still due come off truly free money`() {
        val summary = SalaryPlanCalculator.summarize(
            listOf(PlannedReserve(fuel, 60.0)),
            emptyMap(),
            available = 400.0,
            commitmentsDue = 300.0
        )

        assertEquals(40.0, summary.trulyFree, 0.0001)
        assertEquals(300.0, summary.commitmentsDue, 0.0001)
    }

    @Test
    fun `free per day spreads truly free money over the days left including today`() {
        assertEquals(10.0, SalaryPlanCalculator.freePerDay(trulyFree = 120.0, daysLeft = 12), 0.0001)
        assertEquals(0.0, SalaryPlanCalculator.freePerDay(trulyFree = -26.5, daysLeft = 12), 0.0001)
        assertEquals(50.0, SalaryPlanCalculator.freePerDay(trulyFree = 50.0, daysLeft = 0), 0.0001)
    }

    private fun recurring(
        id: Long,
        amount: Double,
        frequency: RecurrenceFrequency,
        due: Long,
        type: TransactionType = TransactionType.EXPENSE,
        active: Boolean = true
    ) = RecurringTransaction(
        id = id,
        amount = amount,
        description = "r$id",
        type = type,
        categoryId = 1L,
        accountType = AccountType.BANK,
        frequency = frequency,
        nextDueDate = Date(due),
        isActive = active
    )

    private companion object {
        const val DAY = 24L * 60 * 60 * 1000
    }

    private fun txn(
        id: Long,
        amount: Double,
        sub: String? = null,
        type: TransactionType = TransactionType.EXPENSE,
        recurringId: Long? = null,
        excluded: Boolean = false
    ) = Transaction(
        id = id,
        amount = amount,
        description = "t$id",
        subDescription = sub,
        date = Date(0),
        type = type,
        categoryId = 1L,
        accountType = AccountType.CASH,
        recurringId = recurringId,
        excludeFromMonthExpenses = excluded
    )
}
