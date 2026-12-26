package com.mousa.mizani.presentation

import com.mousa.mizani.data.database.entities.Category
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.data.preferences.MonthMode
import com.mousa.mizani.data.preferences.TimeFormatPreference
import com.mousa.mizani.data.preferences.UserPreferences
import com.mousa.mizani.domain.repository.ICategoryRepository
import com.mousa.mizani.domain.repository.ITransactionRepository
import com.mousa.mizani.domain.repository.ITripRepository
import com.mousa.mizani.domain.usecase.FakeRecurringRepository
import com.mousa.mizani.domain.usecase.recurringItem
import com.mousa.mizani.presentation.feature.add_transaction.AddEditTransactionViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.withSettings
import org.mockito.stubbing.Answer
import org.mockito.Mockito.`when`

/** When saving a salary asks to start a new salary month. No screen collects anything here. */
@OptIn(ExperimentalCoroutinesApi::class)
class NewSalaryQuestionTest {

    private val salary = Category(id = 10, name = "Salary", icon = "", color = "", type = TransactionType.INCOME)
    private val gift = salary.copy(id = 14, name = "Gift")
    private val salaryItem = recurringItem(3, type = TransactionType.INCOME).copy(categoryId = salary.id)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private inline fun <reified T> stub(): T = mock(T::class.java)

    private fun viewModel(mode: MonthMode): AddEditTransactionViewModel {
        val preferences = mock(UserPreferences::class.java)
        `when`(preferences.monthMode).thenReturn(flowOf(mode))
        `when`(preferences.timeFormat).thenReturn(flowOf(TimeFormatPreference.H12))
        val trips = mock(ITripRepository::class.java)
        `when`(trips.getAllTrips()).thenReturn(flowOf(emptyList()))
        `when`(trips.getActiveTrip()).thenReturn(flowOf(null))
        val categories: ICategoryRepository = mock(
            ICategoryRepository::class.java,
            withSettings().defaultAnswer(Answer { if (it.method.name == "getCategoryById") salary else null })
        )
        return AddEditTransactionViewModel(
            stub<ITransactionRepository>(), categories, FakeRecurringRepository(salaryItem), stub(), trips,
            preferences, stub(), stub(), stub(), stub(), stub(), stub(), stub(), stub(), stub(), stub()
        )
    }

    private suspend fun AddEditTransactionViewModel.asks(): Boolean = asksForNewSalaryMonth(buildTransaction()!!)

    @Test
    fun `a salary added from its recurring item asks in salary mode`() = runTest {
        val viewModel = viewModel(MonthMode.SALARY)
        viewModel.prefillRecurring(3)

        assertTrue(viewModel.asks())
    }

    @Test
    fun `a salary typed by hand asks in salary mode`() = runTest {
        val viewModel = viewModel(MonthMode.SALARY)
        viewModel.updateTransactionType(TransactionType.INCOME)
        viewModel.updateSelectedCategory(salary)
        viewModel.updateAmount("100")

        assertTrue(viewModel.asks())
    }

    @Test
    fun `calendar mode and other income do not ask`() = runTest {
        val calendar = viewModel(MonthMode.CALENDAR)
        calendar.prefillRecurring(3)
        assertFalse(calendar.asks())

        val otherIncome = viewModel(MonthMode.SALARY)
        otherIncome.prefillRecurring(3)
        otherIncome.updateSelectedCategory(gift)
        assertFalse(otherIncome.asks())
    }

    @Test
    fun `a monthly reminder is offered only when the salary did not come from one`() = runTest {
        val viewModel = viewModel(MonthMode.SALARY)
        assertTrue(viewModel.offersSalaryReminder())

        viewModel.prefillRecurring(3)

        assertFalse(viewModel.offersSalaryReminder())
    }
}
