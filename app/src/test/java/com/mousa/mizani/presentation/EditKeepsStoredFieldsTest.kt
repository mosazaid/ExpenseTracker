package com.mousa.mizani.presentation

import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.ConfiguredLoan
import com.mousa.mizani.data.database.entities.RecurringTransaction
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionSplit
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.data.preferences.MonthMode
import com.mousa.mizani.data.preferences.TimeFormatPreference
import com.mousa.mizani.data.preferences.UserPreferences
import com.mousa.mizani.domain.calculator.BalanceCalculator
import com.mousa.mizani.domain.calculator.WalletCalculator
import com.mousa.mizani.domain.repository.ICategoryRepository
import com.mousa.mizani.domain.repository.ILoanRepository
import com.mousa.mizani.domain.repository.ITransactionRepository
import com.mousa.mizani.domain.repository.ITripRepository
import com.mousa.mizani.domain.usecase.FakeRecurringRepository
import com.mousa.mizani.domain.usecase.dateOf
import com.mousa.mizani.domain.usecase.recurringItem
import com.mousa.mizani.presentation.feature.add_transaction.AddEditTransactionViewModel
import com.mousa.mizani.presentation.feature.loans.LoansViewModel
import com.mousa.mizani.presentation.feature.recurring.RecurringViewModel
import com.mousa.mizani.presentation.feature.transfer.TransferViewModel
import com.mousa.mizani.presentation.feature.wallet.WalletViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.withSettings
import org.mockito.Mockito.`when`
import org.mockito.stubbing.Answer

/** An edit changes what the form shows; everything else stored in the entry must survive it. */
@OptIn(ExperimentalCoroutinesApi::class)
class EditKeepsStoredFieldsTest {

    private var stored: Transaction? = null
    private var storedSplits = listOf<TransactionSplit>()
    private var updated: Transaction? = null

    private val transactions: ITransactionRepository = answering { name, args ->
        when (name) {
            "getTransactionById" -> stored
            "getSplitsForTransactionSnapshot" -> storedSplits
            "updateTransaction" -> { updated = args[0] as Transaction; Unit }
            "updateTransactionWithSplits" -> {
                updated = args[0] as Transaction
                @Suppress("UNCHECKED_CAST")
                storedSplits = args[1] as List<TransactionSplit>
            }
            else -> null
        }
    }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private inline fun <reified T> stub(): T = mock(T::class.java)

    private inline fun <reified T> answering(crossinline answer: (String, Array<Any?>) -> Any?): T =
        mock(T::class.java, withSettings().defaultAnswer(Answer { answer(it.method.name, it.arguments) }))

    private fun preferences(mode: MonthMode = MonthMode.SALARY): UserPreferences {
        val preferences = mock(UserPreferences::class.java)
        `when`(preferences.monthMode).thenReturn(flowOf(mode))
        `when`(preferences.timeFormat).thenReturn(flowOf(TimeFormatPreference.H12))
        `when`(preferences.lastLoanSheetDate).thenReturn(flowOf(null))
        `when`(preferences.sadaqahRoundUpEnabled).thenReturn(flowOf(false))
        return preferences
    }

    /** A move with every field the move forms do not show. */
    private fun move(type: TransactionType, from: AccountType, to: AccountType) = Transaction(
        id = 7, amount = 10.0, description = "move", subDescription = "note", date = dateOf(2026, 12, 1),
        type = type, accountType = from, toAccountType = to, recurringId = 3, receiptImagePath = "receipt.jpg",
        excludeFromMonthExpenses = true, currency = "USD", originalAmount = 14.0, exchangeRateUsed = 0.7,
        tripId = 2, createdAt = dateOf(2026, 12, 2)
    )

    @Test
    fun `editing a transfer`() = runTest {
        val original = move(TransactionType.TRANSFER, AccountType.BANK, AccountType.DEPOSIT)
        stored = original
        val viewModel = TransferViewModel(transactions, stub<BalanceCalculator>())
        viewModel.loadTransferForEdit(7)
        viewModel.updateAmount("12")

        viewModel.saveTransfer(allowNegative = false)

        assertEquals(original.copy(amount = 12.0), updated)
    }

    @Test
    fun `editing a wallet move, also before the screen has read the month mode`() = runTest {
        val original = move(TransactionType.WALLET_MOVE, AccountType.CASH, AccountType.WALLET)
        stored = original
        val viewModel = WalletViewModel(
            transactions,
            answering<BalanceCalculator> { _, _ -> 100.0 },
            answering<WalletCalculator> { name, _ ->
                when (name) {
                    "getSalaryPeriodSummariesForYear" -> emptyList<Any>()
                    "getCumulativeWalletBalance" -> 100.0
                    else -> true
                }
            },
            stub(), preferences()
        )
        viewModel.loadWalletMoveForEdit(7)
        viewModel.updateAmount("12")

        viewModel.saveWalletMove()

        assertEquals(original.copy(amount = 12.0), updated)
    }

    /** The Add screen's view model with a stored expense opened for editing. */
    private suspend fun openStoredExpense(): AddEditTransactionViewModel {
        stored = move(TransactionType.EXPENSE, AccountType.BANK, AccountType.CASH)
            .copy(toAccountType = null, receiptImagePath = null)
        val trips = mock(ITripRepository::class.java)
        `when`(trips.getAllTrips()).thenReturn(flowOf(emptyList()))
        `when`(trips.getActiveTrip()).thenReturn(flowOf(null))
        val viewModel = AddEditTransactionViewModel(
            transactions, stub(), stub(), stub(), trips, preferences(), stub(), stub(),
            stub(), stub(), stub(), stub(), stub(), stub(), stub(), stub()
        )
        viewModel.loadTransactionForEdit(7)
        return viewModel
    }

    @Test
    fun `editing an entry keeps its link to the recurring item`() = runTest {
        val viewModel = openStoredExpense()

        // The form builds its entry without the link.
        viewModel.saveTransaction(stored!!.copy(recurringId = null))

        assertEquals(3L, updated?.recurringId)
    }

    @Test
    fun `turning split mode off removes the stored split items`() = runTest {
        storedSplits = listOf(TransactionSplit(id = 1, transactionId = 7, amount = 10.0))
        val viewModel = openStoredExpense()
        viewModel.setSplitMode(false)

        viewModel.saveTransaction(stored!!)

        assertEquals(emptyList<TransactionSplit>(), storedSplits)
    }

    @Test
    fun `editing a paused recurring item keeps it paused`() = runTest {
        val paused = recurringItem(1, isActive = false)
        val repository = FakeRecurringRepository(paused)
        val categories = mock(ICategoryRepository::class.java)
        `when`(categories.getAllCategories()).thenReturn(flowOf(emptyList()))
        val viewModel = RecurringViewModel(repository, categories, transactions)

        viewModel.save(paused, amount = 20.0)

        assertEquals(20.0, repository.items.getValue(1).amount, 0.0)
        assertFalse(repository.items.getValue(1).isActive)
    }

    private fun RecurringViewModel.save(item: RecurringTransaction, amount: Double) = saveRecurringTransaction(
        id = item.id, amount = amount, description = item.description, type = item.type,
        categoryId = item.categoryId, accountType = item.accountType, frequency = item.frequency,
        nextDueDate = item.nextDueDate
    )

    @Test
    fun `editing a loan keeps its status and creation date`() = runTest {
        val original = ConfiguredLoan(
            id = 1, name = "Car", defaultAmount = 50.0, isActive = false, createdAt = dateOf(2026, 1, 1)
        )
        var saved: ConfiguredLoan? = null
        val loans: ILoanRepository = answering { name, args ->
            when (name) {
                "getLoanById" -> original
                "saveConfiguredLoan" -> { saved = args[0] as ConfiguredLoan; 1L }
                "getMonthlyLoanItems" -> emptyList<Any>()
                "getAllConfiguredLoans" -> flowOf(emptyList<Any>())
                else -> null
            }
        }
        val viewModel = LoansViewModel(loans, preferences(), stub(), answering { _, _ -> "2026-12" })

        viewModel.saveConfiguredLoan("Car loan", 60.0, AccountType.BANK, deductFromIncome = true, id = 1)

        assertEquals(original.copy(name = "Car loan", defaultAmount = 60.0), saved)
    }
}
