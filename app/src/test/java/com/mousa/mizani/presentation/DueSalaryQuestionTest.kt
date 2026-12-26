package com.mousa.mizani.presentation

import android.content.Context
import com.mousa.mizani.core.time.DateUtils
import com.mousa.mizani.data.database.entities.Category
import com.mousa.mizani.data.database.entities.RecurringTransaction
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.data.preferences.MonthMode
import com.mousa.mizani.data.preferences.TimeFormatPreference
import com.mousa.mizani.data.preferences.UserPreferences
import com.mousa.mizani.domain.calculator.LeftoverChoice
import com.mousa.mizani.domain.calculator.advanced
import com.mousa.mizani.domain.repository.ITransactionRepository
import com.mousa.mizani.domain.repository.ITripRepository
import com.mousa.mizani.domain.usecase.FakeRecurringRepository
import com.mousa.mizani.domain.usecase.FakeTransactionRunner
import com.mousa.mizani.domain.usecase.RecordRecurringOccurrenceUseCase
import com.mousa.mizani.domain.usecase.RecurringScheduleLock
import com.mousa.mizani.domain.usecase.recurringItem
import com.mousa.mizani.presentation.feature.add_transaction.AddEditTransactionViewModel
import com.mousa.mizani.presentation.feature.add_transaction.AddFormLocalState
import com.mousa.mizani.presentation.feature.add_transaction.AddTransactionSaveFlow
import com.mousa.mizani.presentation.feature.add_transaction.SaveQuestion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.withSettings
import org.mockito.Mockito.`when`
import org.mockito.stubbing.Answer
import java.util.Date

/** A salary typed by hand while the recurring salary is due: the user says whether they are the same. */
@OptIn(ExperimentalCoroutinesApi::class)
class DueSalaryQuestionTest {

    private val salary = Category(id = 10, name = "Salary", icon = "", color = "", type = TransactionType.INCOME)
    private val gift = salary.copy(id = 14, name = "Gift")

    // Due later today at the latest, whatever the time the test runs.
    private val dueItem = recurringItem(3, type = TransactionType.INCOME, nextDueDate = DateUtils.getEndOfDay(Date()))
        .copy(categoryId = salary.id)

    private val saved = mutableListOf<Transaction>()
    private val updated = mutableListOf<Transaction>()

    /** A salary saved earlier from the recurring item, as it is in the database. */
    private val recorded = Transaction(
        id = 7, amount = 100.0, description = "Salary", date = Date(), type = TransactionType.INCOME,
        categoryId = salary.id, accountType = dueItem.accountType, startsNewPeriod = true,
        carriedForwardBalance = 25.0, recurringId = 3
    )
    private lateinit var repository: FakeRecurringRepository
    private lateinit var viewModel: AddEditTransactionViewModel

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private inline fun <reified T> stub(): T = mock(T::class.java)

    private fun flow(item: RecurringTransaction = dueItem, mode: MonthMode = MonthMode.SALARY): AddTransactionSaveFlow {
        repository = FakeRecurringRepository(item)
        val transactions: ITransactionRepository = mock(
            ITransactionRepository::class.java,
            withSettings().defaultAnswer(Answer { call ->
                if (call.method.name == "insertTransaction") {
                    saved += call.getArgument<Transaction>(0)
                    saved.size.toLong()
                } else when (call.method.name) {
                    "updateTransactionWithSplits" -> { updated += call.getArgument<Transaction>(0); Unit }
                    "getTransactionById" -> recorded
                    "getSplitsForTransactionSnapshot" -> emptyList<Any>()
                    else -> null
                }
            })
        )
        val preferences = mock(UserPreferences::class.java)
        `when`(preferences.monthMode).thenReturn(flowOf(mode))
        `when`(preferences.timeFormat).thenReturn(flowOf(TimeFormatPreference.H12))
        val trips = mock(ITripRepository::class.java)
        `when`(trips.getAllTrips()).thenReturn(flowOf(emptyList()))
        `when`(trips.getActiveTrip()).thenReturn(flowOf(null))
        viewModel = AddEditTransactionViewModel(
            transactions, stub(), repository, stub(), trips, preferences, stub(), stub(),
            stub(), stub(), stub(), stub(), stub(), stub(),
            RecordRecurringOccurrenceUseCase(repository, RecurringScheduleLock(), FakeTransactionRunner(repository)),
            stub()
        )
        return AddTransactionSaveFlow(viewModel, AddFormLocalState(), mock(Context::class.java), { _, _, _ -> }, {})
    }

    private fun typeIncome(category: Category = salary) {
        viewModel.updateTransactionType(TransactionType.INCOME)
        viewModel.updateSelectedCategory(category)
        viewModel.updateAmount("100")
    }

    private fun AddTransactionSaveFlow.dueQuestion() = question as SaveQuestion.DueSalary

    @Test
    fun `nothing is saved until the user answers`() = runTest {
        val flow = flow()
        typeIncome()

        flow.save(addAnother = false)

        assertEquals(dueItem, flow.dueQuestion().item)
        assertEquals(emptyList<Transaction>(), saved)
        assertEquals(emptyList<Any>(), repository.writes)
    }

    @Test
    fun `yes records the due salary, still asks for the new month and moves the reminder on`() = runTest {
        val flow = flow()
        typeIncome()
        flow.save(addAnother = false)

        flow.answerDueSalary(flow.dueQuestion(), isSame = true)
        val monthQuestion = flow.question as SaveQuestion.StartNewSalary
        flow.startNewSalary(monthQuestion, LeftoverChoice.CARRY, saved = 0.0)

        assertEquals(listOf(3L), saved.map { it.recurringId })
        assertTrue(saved.single().startsNewPeriod)
        assertEquals(dueItem.advanced().nextDueDate, repository.items.getValue(3).nextDueDate)
        assertNull("no second monthly reminder is offered", flow.question)
    }

    @Test
    fun `no saves another salary and leaves the reminder due`() = runTest {
        val flow = flow()
        typeIncome()
        flow.save(addAnother = false)

        flow.answerDueSalary(flow.dueQuestion(), isSame = false)
        flow.justIncome(flow.question as SaveQuestion.StartNewSalary)

        assertEquals(listOf<Long?>(null), saved.map { it.recurringId })
        assertEquals(emptyList<Any>(), repository.writes)
    }

    @Test
    fun `going back after yes forgets the answer`() = runTest {
        val flow = flow()
        typeIncome()
        flow.save(addAnother = false)
        flow.answerDueSalary(flow.dueQuestion(), isSame = true)
        flow.dismissQuestion()

        viewModel.updateSelectedCategory(gift)
        flow.save(addAnother = false)

        assertEquals(listOf<Long?>(null), saved.map { it.recurringId })
        assertEquals(emptyList<Any>(), repository.writes)
    }

    @Test
    fun `calendar mode asks too, and the next entry can be saved after it`() = runTest {
        val flow = flow(mode = MonthMode.CALENDAR)
        typeIncome()
        flow.save(addAnother = true)
        flow.answerDueSalary(flow.dueQuestion(), isSame = true)

        typeIncome(gift)
        flow.save(addAnother = true)

        assertEquals(listOf(3L, null), saved.map { it.recurringId })
    }

    @Test
    fun `other income, a salary not due yet and a paused one do not ask`() = runTest {
        flow().also { typeIncome(gift); it.save(false); assertNull(it.question) }
        for (item in listOf(dueItem.advanced(), dueItem.copy(isActive = false))) {
            val flow = flow(item, MonthMode.CALENDAR)
            typeIncome()
            flow.save(addAnother = false)
            assertNull(flow.question)
        }
        assertEquals(3, saved.size)
    }

    @Test
    fun `a period handled meanwhile keeps the form instead of losing the entry`() = runTest {
        val flow = flow(mode = MonthMode.CALENDAR)
        typeIncome()
        flow.save(addAnother = false)
        val question = flow.dueQuestion()
        repository.items[3] = dueItem.advanced()

        flow.answerDueSalary(question, isSame = true)

        assertEquals(emptyList<Transaction>(), saved)
        assertEquals("100", viewModel.uiState.value.amount)
        flow.save(addAnother = false)
        assertEquals(1, saved.size)
    }

    @Test
    fun `editing a salary asks nothing and keeps its month start and recurring link`() = runTest {
        val flow = flow()
        viewModel.loadTransactionForEdit(recorded.id)
        viewModel.updateSelectedCategory(salary)
        viewModel.updateAmount("120")
        viewModel.updateSelectedDate(Date(recorded.date.time - 86_400_000L))

        flow.save(addAnother = false)

        assertNull(flow.question)
        val edited = updated.single()
        assertEquals(120.0, edited.amount, 0.0)
        assertTrue(edited.startsNewPeriod)
        assertEquals(25.0, edited.carriedForwardBalance)
        assertEquals(3L, edited.recurringId)
        assertEquals(emptyList<Any>(), repository.writes)
    }
}
