package com.mousa.mizani.data

import com.mousa.mizani.data.database.dao.AppAlertDao
import com.mousa.mizani.data.database.dao.CategoryDao
import com.mousa.mizani.data.database.dao.ConfiguredLoanDao
import com.mousa.mizani.data.database.dao.MonthlyLoanPaymentDao
import com.mousa.mizani.data.database.dao.TransactionDao
import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.ConfiguredLoan
import com.mousa.mizani.data.database.entities.MonthlyLoanPayment
import com.mousa.mizani.data.repository.LoanRepositoryImpl
import com.mousa.mizani.data.repository.samePeriodPayment
import com.mousa.mizani.domain.repository.TransactionRunner
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.mockito.Mockito
import java.util.Date

class LoanPaymentDuplicateTest {

    private val loanDao = Mockito.mock(ConfiguredLoanDao::class.java)
    private val paymentDao = Mockito.mock(MonthlyLoanPaymentDao::class.java)
    private val transactionDao = Mockito.mock(TransactionDao::class.java)
    private val categoryDao = Mockito.mock(CategoryDao::class.java)
    private val alertDao = Mockito.mock(AppAlertDao::class.java)
    private val directRunner = object : TransactionRunner {
        override suspend fun <T> run(block: suspend () -> T): T = block()
    }
    private val repository = LoanRepositoryImpl(loanDao, paymentDao, transactionDao, categoryDao, alertDao, directRunner)

    private val loan = ConfiguredLoan(id = 3L, name = "House loan", defaultAmount = 582.44, accountType = AccountType.BANK)

    private fun payment(id: Long, key: String, isPaid: Boolean = false) = MonthlyLoanPayment(
        id = id, loanConfigId = 3L, monthKey = key, amount = 582.44, isPaid = isPaid,
        paidDate = if (isPaid) Date() else null, transactionId = if (isPaid) 900L else null
    )

    /** Mockito matcher for a non-null Kotlin parameter. */
    private fun anyPayment(): MonthlyLoanPayment = Mockito.any(MonthlyLoanPayment::class.java) ?: payment(0L, "")

    @Test
    fun `paying an already paid month records no second transaction`() = runTest {
        // Arrange: a double tap, or the reminder sheet and the Loans screen paying the same month.
        Mockito.`when`(paymentDao.getPaymentById(5L)).thenReturn(payment(5L, "salary-2026-12-24", isPaid = true))
        Mockito.`when`(loanDao.getLoanById(3L)).thenReturn(loan)

        // Act
        val result = repository.deductAndPayLoan(5L, AccountType.BANK)

        // Assert
        assertNull(result)
        Mockito.verifyNoInteractions(transactionDao)
    }

    @Test
    fun `a salary key that moved a few days finds the same period's payment`() {
        val paid = payment(5L, "salary-2026-12-24", isPaid = true)

        assertEquals(paid, samePeriodPayment("salary-2026-12-25", listOf(paid)))
        assertEquals(paid, samePeriodPayment("salary-2026-12-20", listOf(paid)))
    }

    @Test
    fun `the previous salary period is never taken for the new one`() {
        val november = payment(4L, "salary-2026-11-26", isPaid = true)

        assertNull(samePeriodPayment("salary-2026-12-24", listOf(november)))
    }

    @Test
    fun `calendar keys and unreadable keys are ignored`() {
        val calendar = payment(6L, "2026-12")
        val broken = payment(7L, "salary-oops")

        assertNull(samePeriodPayment("salary-2026-12-24", listOf(calendar, broken)))
        assertNull(samePeriodPayment("2026-12", listOf(payment(8L, "salary-2026-12-24"))))
    }

    @Test
    fun `the closest moved key wins`() {
        val far = payment(9L, "salary-2026-12-16")
        val near = payment(10L, "salary-2026-12-23")

        assertEquals(near, samePeriodPayment("salary-2026-12-24", listOf(far, near)))
    }

    @Test
    fun `a moved salary key re-keys the existing row instead of adding a new one`() = runTest {
        val paid = payment(5L, "salary-2026-12-24", isPaid = true)
        Mockito.`when`(loanDao.getActiveLoans()).thenReturn(listOf(loan))
        Mockito.`when`(paymentDao.getPaymentForLoanAndMonth(3L, "salary-2026-12-25")).thenReturn(null)
        Mockito.`when`(paymentDao.getPaymentsForLoan(3L)).thenReturn(listOf(paid))

        repository.ensureMonthlyPaymentsCreated("salary-2026-12-25")

        Mockito.verify(paymentDao).updatePayment(paid.copy(monthKey = "salary-2026-12-25"))
        Mockito.verify(paymentDao, Mockito.never()).insertPayment(anyPayment())
    }

    @Test
    fun `a month row is looked up and created in one transaction, so two screens cannot both create it`() = runTest {
        var isInTransaction = false
        val runner = object : TransactionRunner {
            override suspend fun <T> run(block: suspend () -> T): T {
                isInTransaction = true
                return try { block() } finally { isInTransaction = false }
            }
        }
        val checked = mutableListOf<Boolean>()
        Mockito.`when`(paymentDao.getPaymentsForLoan(3L)).thenReturn(emptyList())
        Mockito.`when`(loanDao.getActiveLoans()).thenReturn(listOf(loan))
        Mockito.`when`(paymentDao.getPaymentForLoanAndMonth(3L, "2026-12")).thenAnswer { checked += isInTransaction; null }
        Mockito.`when`(paymentDao.insertPayment(anyPayment())).thenAnswer { checked += isInTransaction; 1L }

        LoanRepositoryImpl(loanDao, paymentDao, transactionDao, categoryDao, alertDao, runner)
            .ensureMonthlyPaymentsCreated("2026-12")

        assertEquals(listOf(true, true), checked)
    }
}
