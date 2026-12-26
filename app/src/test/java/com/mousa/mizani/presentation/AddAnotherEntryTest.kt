package com.mousa.mizani.presentation

import android.util.Log
import com.mousa.mizani.data.preferences.MonthMode
import com.mousa.mizani.data.preferences.TimeFormatPreference
import com.mousa.mizani.data.preferences.UserPreferences
import com.mousa.mizani.domain.repository.ITransactionRepository
import com.mousa.mizani.domain.repository.ITripRepository
import com.mousa.mizani.domain.usecase.LoadEntryContextUseCase
import com.mousa.mizani.presentation.feature.add_transaction.AddEditTransactionViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.MockedStatic
import org.mockito.Mockito.mock
import org.mockito.Mockito.mockStatic
import org.mockito.Mockito.mockingDetails
import org.mockito.Mockito.withSettings
import org.mockito.Mockito.`when`
import org.mockito.stubbing.Answer

/** "Save + add another" refreshes the form's figures for the next entry. */
@OptIn(ExperimentalCoroutinesApi::class)
class AddAnotherEntryTest {

    private val transactions: ITransactionRepository = mock(
        ITransactionRepository::class.java,
        withSettings().defaultAnswer(Answer { if (it.method.name.startsWith("insert")) 5L else null })
    )
    private val entryContext = mock(LoadEntryContextUseCase::class.java)
    private lateinit var log: MockedStatic<Log>

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        log = mockStatic(Log::class.java)
    }

    @After
    fun tearDown() {
        log.close()
        Dispatchers.resetMain()
    }

    private inline fun <reified T> stub(): T = mock(T::class.java)

    private fun viewModel(): AddEditTransactionViewModel {
        val preferences = mock(UserPreferences::class.java)
        `when`(preferences.monthMode).thenReturn(flowOf(MonthMode.CALENDAR))
        `when`(preferences.timeFormat).thenReturn(flowOf(TimeFormatPreference.H12))
        `when`(preferences.sadaqahRoundUpEnabled).thenReturn(flowOf(false))
        val trips = mock(ITripRepository::class.java)
        `when`(trips.getAllTrips()).thenReturn(flowOf(emptyList()))
        `when`(trips.getActiveTrip()).thenReturn(flowOf(null))
        return AddEditTransactionViewModel(
            transactions, stub(), stub(), stub(), trips, preferences, stub(), stub(),
            stub(), stub(), stub(), stub(), stub(), stub(), stub(), entryContext
        )
    }

    @Test
    fun `each next entry has a new number, so the balances reload`() {
        val viewModel = viewModel()
        val first = viewModel.uiState.value.entryNumber

        viewModel.prepareNextEntry()
        val second = viewModel.uiState.value.entryNumber
        viewModel.prepareNextEntry()

        assertNotEquals(first, second)
        assertNotEquals(second, viewModel.uiState.value.entryNumber)
    }

    @Test
    fun `the plan is read again for the next entry`() = runTest {
        val viewModel = viewModel()
        val before = mockingDetails(entryContext).invocations.size

        viewModel.prepareNextEntry()

        assertTrue(mockingDetails(entryContext).invocations.size > before)
    }
}
