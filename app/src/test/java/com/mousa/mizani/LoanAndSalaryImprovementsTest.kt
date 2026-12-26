package com.mousa.mizani

import com.mousa.mizani.presentation.common.MessageText
import com.mousa.mizani.data.database.dao.MonthlyLoanPaymentDao
import com.mousa.mizani.data.database.dao.TransactionDao
import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.ConfiguredLoan
import com.mousa.mizani.data.database.entities.MonthlyLoanPayment
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.data.preferences.MonthMode
import com.mousa.mizani.data.preferences.UserPreferences
import com.mousa.mizani.data.repository.TransactionRepositoryImpl
import com.mousa.mizani.domain.calculator.BalanceCalculator
import com.mousa.mizani.domain.calculator.PeriodCalculator
import com.mousa.mizani.domain.model.MonthlyLoanItem
import com.mousa.mizani.domain.repository.ILoanRepository
import com.mousa.mizani.presentation.feature.loans.LoansViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito
import java.util.Date

@OptIn(ExperimentalCoroutinesApi::class)
class LoanAndSalaryImprovementsTest {

    private val testDispatcher = StandardTestDispatcher()

    private lateinit var transactionDao: TransactionDao
    private lateinit var monthlyLoanPaymentDao: MonthlyLoanPaymentDao
    private lateinit var transactionRepository: TransactionRepositoryImpl

    private lateinit var fakeLoanRepository: FakeLoanRepository
    private lateinit var userPreferences: UserPreferences
    private lateinit var balanceCalculator: BalanceCalculator
    private lateinit var periodCalculator: PeriodCalculator

    class FakeLoanRepository : ILoanRepository {
        var paymentById: MonthlyLoanPayment? = null
        var loanById: ConfiguredLoan? = null
        var deductedPaymentId: Long? = null
        var deductedAccountType: AccountType? = null
        var updatedAmount: Double? = null

        override fun getAllConfiguredLoans(): Flow<List<ConfiguredLoan>> = flowOf(emptyList())
        override suspend fun getActiveLoans(): List<ConfiguredLoan> = emptyList()
        override suspend fun saveConfiguredLoan(loan: ConfiguredLoan): Long = 1L
        override suspend fun deleteConfiguredLoan(id: Long) {}
        override fun getPaymentsForMonth(monthKey: String): Flow<List<MonthlyLoanPayment>> = flowOf(emptyList())
        override suspend fun getUnpaidPaymentsForMonth(monthKey: String): List<MonthlyLoanPayment> = emptyList()
        override fun getUnpaidPaymentsForMonthFlow(monthKey: String): Flow<List<MonthlyLoanPayment>> = flowOf(emptyList())
        override suspend fun ensureMonthlyPaymentsCreated(monthKey: String): List<MonthlyLoanPayment> = emptyList()
        override suspend fun getMonthlyLoanItems(monthKey: String): List<MonthlyLoanItem> = emptyList()
        override suspend fun getPreservedLoanAmountForMonth(monthKey: String): Double = 0.0

        override suspend fun updateMonthlyPaymentAmount(paymentId: Long, newAmount: Double) {
            updatedAmount = newAmount
        }

        override suspend fun getPaymentById(id: Long): MonthlyLoanPayment? = paymentById
        override suspend fun getLoanById(id: Long): ConfiguredLoan? = loanById

        override suspend fun deductAndPayLoan(
            paymentId: Long,
            accountType: AccountType,
            customDate: Date,
            customDescription: String?
        ): Transaction? {
            deductedPaymentId = paymentId
            deductedAccountType = accountType
            return Transaction(
                id = 999L,
                amount = paymentById?.amount ?: 0.0,
                description = "Loan paid",
                type = TransactionType.EXPENSE,
                categoryId = 1L,
                accountType = accountType,
                date = customDate
            )
        }

        override suspend fun dismissPayment(paymentId: Long) {}
        override fun getPaymentHistoryForLoanFlow(loanConfigId: Long): Flow<List<com.mousa.mizani.data.database.dao.LoanPaymentHistoryItem>> = flowOf(emptyList())
    }

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        transactionDao = Mockito.mock(TransactionDao::class.java)
        monthlyLoanPaymentDao = Mockito.mock(MonthlyLoanPaymentDao::class.java)
        transactionRepository = TransactionRepositoryImpl(transactionDao, monthlyLoanPaymentDao)

        fakeLoanRepository = FakeLoanRepository()
        userPreferences = Mockito.mock(UserPreferences::class.java)
        balanceCalculator = Mockito.mock(BalanceCalculator::class.java)
        periodCalculator = PeriodCalculator(transactionRepository, Mockito.mock(com.mousa.mizani.domain.repository.ICategoryRepository::class.java))

        Mockito.`when`(userPreferences.lastLoanSheetDate).thenReturn(flowOf(null))
        Mockito.`when`(userPreferences.monthMode).thenReturn(flowOf(MonthMode.CALENDAR))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun deleteTransaction_unmarksMonthlyLoanPayment() = runTest {
        val txn = Transaction(
            id = 42L,
            amount = 350.0,
            description = "Loan payment",
            type = TransactionType.EXPENSE,
            categoryId = 5L,
            accountType = AccountType.BANK,
            date = Date()
        )

        transactionRepository.deleteTransaction(txn)

        Mockito.verify(monthlyLoanPaymentDao).unmarkPaymentByTransactionId(42L)
        Mockito.verify(transactionDao).deleteTransaction(txn)
    }

    @Test
    fun deleteTransactionById_unmarksMonthlyLoanPayment() = runTest {
        transactionRepository.deleteTransactionById(99L)

        Mockito.verify(monthlyLoanPaymentDao).unmarkPaymentByTransactionId(99L)
        Mockito.verify(transactionDao).deleteTransactionById(99L)
    }

    @Test
    fun deductAndPayLoan_failsWhenInsufficientBalance() = runTest {
        val viewModel = LoansViewModel(fakeLoanRepository, userPreferences, balanceCalculator, periodCalculator)

        fakeLoanRepository.paymentById = MonthlyLoanPayment(
            id = 10L,
            loanConfigId = 1L,
            monthKey = "2026-09",
            amount = 500.0,
            accountType = AccountType.BANK,
            isPaid = false
        )
        fakeLoanRepository.loanById = ConfiguredLoan(
            id = 1L,
            name = "Car Loan",
            defaultAmount = 500.0,
            accountType = AccountType.BANK,
            isActive = true
        )

        Mockito.`when`(balanceCalculator.getAvailableBalance(AccountType.BANK)).thenReturn(200.0)

        var callbackSuccess: Boolean? = null
        var callbackError: MessageText? = null

        viewModel.deductAndPayLoan(10L, customAmount = 500.0) { success, errorMsg ->
            callbackSuccess = success
            callbackError = errorMsg
        }

        testScheduler.advanceUntilIdle()

        assertFalse(callbackSuccess == true)
        assertNotNull(callbackError)
        assertEquals(R.string.loan_insufficient_balance, callbackError?.resId)
        assertEquals(MessageText(R.string.account_bank), callbackError?.args?.firstOrNull())
        assertNull(fakeLoanRepository.deductedPaymentId)
    }

    @Test
    fun deductAndPayLoan_alreadyPaidMonth_isNotPaidAgain() = runTest {
        val viewModel = LoansViewModel(fakeLoanRepository, userPreferences, balanceCalculator, periodCalculator)
        fakeLoanRepository.paymentById = MonthlyLoanPayment(
            id = 10L, loanConfigId = 1L, monthKey = "2026-09", amount = 500.0,
            accountType = AccountType.BANK, isPaid = true
        )
        var callbackSuccess: Boolean? = null

        viewModel.deductAndPayLoan(10L, customAmount = 450.0) { success, _ -> callbackSuccess = success }
        testScheduler.advanceUntilIdle()

        assertTrue(callbackSuccess == true)
        assertNull(fakeLoanRepository.deductedPaymentId)
    }

    @Test
    fun deductAndPayLoan_succeedsWhenBalanceIsSufficient() = runTest {
        val viewModel = LoansViewModel(fakeLoanRepository, userPreferences, balanceCalculator, periodCalculator)

        fakeLoanRepository.paymentById = MonthlyLoanPayment(
            id = 10L,
            loanConfigId = 1L,
            monthKey = "2026-09",
            amount = 500.0,
            accountType = AccountType.BANK,
            isPaid = false
        )
        fakeLoanRepository.loanById = ConfiguredLoan(
            id = 1L,
            name = "Car Loan",
            defaultAmount = 500.0,
            accountType = AccountType.BANK,
            isActive = true
        )

        Mockito.`when`(balanceCalculator.getAvailableBalance(AccountType.BANK)).thenReturn(1000.0)

        var callbackSuccess: Boolean? = null
        var callbackError: MessageText? = null

        viewModel.deductAndPayLoan(10L, customAmount = 500.0) { success, errorMsg ->
            callbackSuccess = success
            callbackError = errorMsg
        }

        testScheduler.advanceUntilIdle()

        assertTrue(callbackSuccess == true)
        assertNull(callbackError)
        assertEquals(10L, fakeLoanRepository.deductedPaymentId)
        assertEquals(AccountType.BANK, fakeLoanRepository.deductedAccountType)
    }
}
