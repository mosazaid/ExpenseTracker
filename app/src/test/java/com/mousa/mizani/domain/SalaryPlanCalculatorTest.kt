package com.mousa.mizani.domain

import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionSplit
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.domain.calculator.FixedCost
import com.mousa.mizani.domain.calculator.FixedCostKind
import com.mousa.mizani.domain.calculator.PlannedReserve
import com.mousa.mizani.domain.calculator.ReserveSuggestion
import com.mousa.mizani.domain.calculator.ReserveSuggestionCalculator
import com.mousa.mizani.domain.calculator.ReserveSuggestions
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
    fun `an unusual month is set aside, so bills of 35 with one month of 60 suggest 35`() {
        val bills = SubcategoryKey.of(4L, "Electricity")
        val periods = listOf(35.0, 35.0, 60.0, 35.0, 35.0).map { mapOf(bills to it) }

        val result = ReserveSuggestionCalculator.suggest(periods)

        assertTrue(result.hasEnoughHistory)
        val item = result.items.single()
        assertEquals(35.0, item.amount, 0.0001)
        assertTrue(item.preTicked)
        assertEquals(5, result.periodsUsed)
    }

    @Test
    fun `a much bigger month among three is set aside too`() {
        val periods = listOf(mapOf(groceries to 120.0), mapOf(groceries to 400.0), mapOf(groceries to 131.2))

        // 400 is set aside; 120 and the newer 131.2 (counted twice) give 127.47, rounded up to 128.
        assertEquals(128.0, ReserveSuggestionCalculator.suggest(periods).items.single().amount, 0.0001)
    }

    @Test
    fun `recent months weigh more, so a rising cost is followed`() {
        val periods = listOf(30.0, 40.0, 50.0).map { mapOf(fuel to it) }

        // (30 x 1 + 40 x 2 + 50 x 3) / 6 = 43.33, rounded up to 44.
        assertEquals(44.0, ReserveSuggestionCalculator.suggest(periods).items.single().amount, 0.0001)
    }

    @Test
    fun `only the last 5 complete months are used`() {
        val old = SubcategoryKey.of(9L, "Old gym")
        val periods = listOf(mapOf(fuel to 1000.0, old to 30.0)) + List(5) { mapOf(fuel to 20.0) }

        val result = ReserveSuggestionCalculator.suggest(periods)

        assertEquals(listOf(fuel), result.items.map { it.key })
        assertEquals(20.0, result.items.single().amount, 0.0001)
        assertEquals(5, result.periodsUsed)
    }

    @Test
    fun `with 4 or more months a cost missed in one month is still monthly, but not when missed in two`() {
        val water = SubcategoryKey.of(4L, "Water")
        val periods = listOf(
            mapOf(fuel to 20.0, water to 10.0),
            mapOf(fuel to 20.0),
            mapOf(fuel to 20.0, water to 10.0),
            mapOf(water to 10.0),
            mapOf(fuel to 20.0, water to 12.0)
        )

        val keys = ReserveSuggestionCalculator.suggest(periods).items.map { it.key }.toSet()

        assertEquals(setOf(fuel, water), keys)
        val twiceMissed = listOf(
            mapOf(fuel to 20.0, water to 10.0),
            mapOf(fuel to 20.0, water to 10.0),
            mapOf(water to 10.0),
            mapOf(water to 10.0),
            mapOf(fuel to 20.0)
        )
        assertEquals(listOf(water), ReserveSuggestionCalculator.suggest(twiceMissed).items.map { it.key })
    }

    @Test
    fun `amounts are rounded up to a whole unit, and whole amounts stay as they are`() {
        assertEquals(132.0, ReserveSuggestionCalculator.suggest(List(3) { mapOf(fuel to 131.2) }).items.single().amount, 0.0001)
        assertEquals(60.0, ReserveSuggestionCalculator.suggest(List(3) { mapOf(fuel to 60.0) }).items.single().amount, 0.0001)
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
        // (50 x 1 + 55 x 2 + 70 x 3) / 6 = 61.67, rounded up to 62.
        assertEquals(62.0, items.single().amount, 0.0001)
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
    fun `budget amounts count only regular costs, leave out Other, and round up to 5`() {
        val suggestions = ReserveSuggestions(
            hasEnoughHistory = true,
            items = listOf(
                ReserveSuggestion(groceries, 135.0, 3, preTicked = true),
                ReserveSuggestion(SubcategoryKey.of(1L, "Bakery"), 12.0, 3, preTicked = true),
                ReserveSuggestion(SubcategoryKey.of(1L, null), 40.0, 3, preTicked = true),
                ReserveSuggestion(fuel, 62.0, 3, preTicked = true),
                ReserveSuggestion(gift, 3.0, 3, preTicked = false)
            )
        )

        val amounts = ReserveSuggestionCalculator.budgetAmounts(suggestions)

        assertEquals(mapOf(1L to 150.0, 2L to 65.0), amounts)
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
    fun `free is the balance minus what is still reserved`() {
        val reserves = listOf(PlannedReserve(groceries, 150.0), PlannedReserve(fuel, 60.0))

        val summary = SalaryPlanCalculator.summarize(reserves, mapOf(groceries to 50.0), available = 400.0)

        assertEquals(210.0, summary.totalPlanned, 0.0001)
        assertEquals(160.0, summary.stillReserved, 0.0001)
        assertEquals(240.0, summary.free, 0.0001)
        assertEquals(100.0, summary.rows.first { it.key == groceries }.difference, 0.0001)
    }

    @Test
    fun `overspending one row does not hide what another still needs`() {
        val summary = SalaryPlanCalculator.summarize(
            listOf(PlannedReserve(fuel, 60.0), PlannedReserve(groceries, 100.0)),
            mapOf(fuel to 80.0),
            available = 150.0
        )

        val fuelRow = summary.rows.first { it.key == fuel }
        assertEquals(-20.0, fuelRow.difference, 0.0001)
        assertEquals(0.0, fuelRow.remaining, 0.0001)
        assertEquals(100.0, summary.stillReserved, 0.0001)
        assertEquals(50.0, summary.free, 0.0001)
        assertEquals(1, summary.overspentCount)
    }

    @Test
    fun `a category's general amount counts its spending outside the planned subcategories`() {
        val bakery = SubcategoryKey.of(1L, "Bakery")
        val general = SubcategoryKey.categoryWide(1L)
        val summary = SalaryPlanCalculator.summarize(
            listOf(PlannedReserve(groceries, 100.0), PlannedReserve(general, 50.0)),
            mapOf(groceries to 30.0, bakery to 20.0, SubcategoryKey.of(1L, null) to 5.0, fuel to 10.0),
            available = 500.0
        )

        assertEquals(listOf(30.0, 25.0), summary.rows.map { it.spent })
        assertEquals(95.0, summary.stillReserved, 0.0001)
    }

    @Test
    fun `a rounding leftover is not counted as over the plan`() {
        val summary = SalaryPlanCalculator.summarize(
            listOf(PlannedReserve(fuel, 0.3)), mapOf(fuel to 0.1 + 0.2), available = 1.0
        )

        assertEquals(0, summary.overspentCount)
    }

    @Test
    fun `free is negative when the money left cannot cover what is still reserved`() {
        val summary = SalaryPlanCalculator.summarize(
            listOf(PlannedReserve(groceries, 150.0)), emptyMap(), available = 123.474
        )

        assertEquals(-26.526, summary.free, 0.0001)
    }

    @Test
    fun `a loan counts in the plan, and only its unpaid part is still reserved`() {
        val paid = FixedCost(FixedCostKind.LOAN, 1, "House loan", planned = 582.44, paid = 582.44)
        val due = FixedCost(FixedCostKind.RECURRING, 1, "Rent", planned = 300.0, paid = 0.0)

        val summary = SalaryPlanCalculator.summarize(
            listOf(PlannedReserve(fuel, 60.0)), emptyMap(), available = 400.0, fixedCosts = listOf(paid, due)
        )

        assertEquals(942.44, summary.totalPlanned, 0.0001)
        assertEquals(360.0, summary.stillReserved, 0.0001)
        assertEquals(40.0, summary.free, 0.0001)
    }

    @Test
    fun `free per day spreads free money over the days left including today`() {
        assertEquals(10.0, SalaryPlanCalculator.freePerDay(free = 120.0, daysLeft = 12), 0.0001)
        assertEquals(0.0, SalaryPlanCalculator.freePerDay(free = -26.5, daysLeft = 12), 0.0001)
        assertEquals(50.0, SalaryPlanCalculator.freePerDay(free = 50.0, daysLeft = 0), 0.0001)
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
