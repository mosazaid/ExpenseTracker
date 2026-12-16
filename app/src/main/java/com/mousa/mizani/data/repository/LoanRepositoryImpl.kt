package com.mousa.mizani.data.repository

import com.mousa.mizani.data.database.dao.AppAlertDao
import com.mousa.mizani.data.database.dao.CategoryDao
import com.mousa.mizani.data.database.dao.ConfiguredLoanDao
import com.mousa.mizani.data.database.dao.MonthlyLoanPaymentDao
import com.mousa.mizani.data.database.dao.TransactionDao
import com.mousa.mizani.data.database.entities.AccountType
import com.mousa.mizani.data.database.entities.AppAlert
import com.mousa.mizani.data.database.entities.Category
import com.mousa.mizani.data.database.entities.ConfiguredLoan
import com.mousa.mizani.data.database.entities.MonthlyLoanPayment
import com.mousa.mizani.data.database.entities.Transaction
import com.mousa.mizani.data.database.entities.TransactionType
import com.mousa.mizani.domain.model.MonthlyLoanItem
import com.mousa.mizani.domain.repository.ILoanRepository
import com.mousa.mizani.domain.repository.TransactionRunner
import kotlinx.coroutines.flow.Flow
import java.util.Date
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LoanRepositoryImpl @Inject constructor(
    private val configuredLoanDao: ConfiguredLoanDao,
    private val monthlyLoanPaymentDao: MonthlyLoanPaymentDao,
    private val transactionDao: TransactionDao,
    private val categoryDao: CategoryDao,
    private val appAlertDao: AppAlertDao,
    private val transactionRunner: TransactionRunner
) : ILoanRepository {

    override fun getAllConfiguredLoans(): Flow<List<ConfiguredLoan>> =
        configuredLoanDao.getAllLoans()

    override suspend fun getActiveLoans(): List<ConfiguredLoan> =
        configuredLoanDao.getActiveLoans()

    override suspend fun saveConfiguredLoan(loan: ConfiguredLoan): Long {
        return if (loan.id == 0L) {
            configuredLoanDao.insertLoan(loan)
        } else {
            configuredLoanDao.updateLoan(loan)
            loan.id
        }
    }

    override suspend fun deleteConfiguredLoan(id: Long) {
        configuredLoanDao.deleteLoanById(id)
    }

    override fun getPaymentsForMonth(monthKey: String): Flow<List<MonthlyLoanPayment>> =
        monthlyLoanPaymentDao.getPaymentsForMonth(monthKey)

    override suspend fun getUnpaidPaymentsForMonth(monthKey: String): List<MonthlyLoanPayment> =
        monthlyLoanPaymentDao.getUnpaidPaymentsForMonth(monthKey)

    override fun getUnpaidPaymentsForMonthFlow(monthKey: String): Flow<List<MonthlyLoanPayment>> =
        monthlyLoanPaymentDao.getUnpaidPaymentsForMonthFlow(monthKey)

    // One transaction: Overview and the Salary Plan ask at the same time, and only one may create a row.
    override suspend fun ensureMonthlyPaymentsCreated(monthKey: String): List<MonthlyLoanPayment> = transactionRunner.run {
        val activeLoans = configuredLoanDao.getActiveLoans()
        activeLoans.forEach { loan ->
            val existing = monthlyLoanPaymentDao.getPaymentForLoanAndMonth(loan.id, monthKey)
            if (existing == null) {
                // The same salary period under a start date that moved a few days (the salary was
                // recorded or edited to another day): keep that row, so a paid month stays paid.
                // Otherwise, for a salary-aware key (e.g. "salary-2026-09-25"), check if an existing
                // payment was previously recorded under the calendar month ("2026-09") for this loan.
                val movedPayment = samePeriodPayment(monthKey, monthlyLoanPaymentDao.getPaymentsForLoan(loan.id))
                val fallbackPayment = movedPayment ?: if (monthKey.startsWith("salary-")) {
                    val datePart = monthKey.removePrefix("salary-")
                    val calKey = datePart.take(7)
                    monthlyLoanPaymentDao.getPaymentForLoanAndMonth(loan.id, calKey)
                } else null

                if (fallbackPayment != null) {
                    monthlyLoanPaymentDao.updatePayment(fallbackPayment.copy(monthKey = monthKey))
                } else {
                    monthlyLoanPaymentDao.insertPayment(
                        MonthlyLoanPayment(
                            loanConfigId = loan.id,
                            monthKey = monthKey,
                            amount = loan.defaultAmount,
                            accountType = loan.accountType,
                            isPaid = false
                        )
                    )
                }
            }
        }
        monthlyLoanPaymentDao.getPaymentsForMonthSnapshot(monthKey)
    }

    override suspend fun getMonthlyLoanItems(monthKey: String): List<MonthlyLoanItem> {
        ensureMonthlyPaymentsCreated(monthKey)
        val payments = monthlyLoanPaymentDao.getPaymentsForMonthSnapshot(monthKey)
        val loans = configuredLoanDao.getAllLoans()
        return payments.mapNotNull { payment ->
            val config = configuredLoanDao.getLoanById(payment.loanConfigId)
            config?.let { MonthlyLoanItem(payment = payment, loanConfig = it) }
        }
    }

    override suspend fun getPreservedLoanAmountForMonth(monthKey: String): Double {
        ensureMonthlyPaymentsCreated(monthKey)
        val unpaid = monthlyLoanPaymentDao.getUnpaidPaymentsForMonth(monthKey)
        return unpaid.sumOf { it.amount }
    }

    override suspend fun updateMonthlyPaymentAmount(paymentId: Long, newAmount: Double) {
        val payment = monthlyLoanPaymentDao.getPaymentById(paymentId) ?: return
        monthlyLoanPaymentDao.updatePayment(payment.copy(amount = newAmount))
    }

    override suspend fun getPaymentById(id: Long): MonthlyLoanPayment? =
        monthlyLoanPaymentDao.getPaymentById(id)

    override suspend fun getLoanById(id: Long): ConfiguredLoan? =
        configuredLoanDao.getLoanById(id)

    override suspend fun deductAndPayLoan(
        paymentId: Long,
        accountType: AccountType,
        customDate: Date,
        customDescription: String?
    ): Transaction? = transactionRunner.run {
        // Read and write in one transaction: two taps (or the reminder sheet and the Loans screen)
        // must not both see the month as unpaid and record the payment twice.
        val payment = monthlyLoanPaymentDao.getPaymentById(paymentId)
        if (payment == null || payment.isPaid) {
            null
        } else {
            payNow(payment, accountType, customDate, customDescription)
        }
    }

    private suspend fun payNow(
        payment: MonthlyLoanPayment,
        accountType: AccountType,
        customDate: Date,
        customDescription: String?
    ): Transaction? {
        val paymentId = payment.id
        val loanConfig = configuredLoanDao.getLoanById(payment.loanConfigId) ?: return null

        // Find or create 'Loan' category
        var loanCategory = categoryDao.getCategoryByName("Loan", TransactionType.EXPENSE)
        if (loanCategory == null) {
            val newCatId = categoryDao.insertCategory(
                Category(
                    name = "Loan",
                    icon = "🏦",
                    color = "#3F51B5",
                    type = TransactionType.EXPENSE,
                    isDefault = true
                )
            )
            loanCategory = categoryDao.getCategoryById(newCatId)
        }

        val description = customDescription?.ifBlank { null }
            ?: "Loan payment: ${loanConfig.name}"

        val transaction = Transaction(
            amount = payment.amount,
            description = description,
            subDescription = loanConfig.name,
            date = customDate,
            type = TransactionType.EXPENSE,
            categoryId = loanCategory?.id,
            accountType = accountType,
            startsNewPeriod = false
        )

        val txnId = transactionDao.insertTransaction(transaction)

        // Mark payment as paid
        monthlyLoanPaymentDao.markAsPaid(paymentId, customDate, txnId)

        // Soft delete / dismiss alert for this loan
        appAlertDao.dismissAlertsByTypeAndRelatedId(AppAlert.TYPE_LOAN, paymentId)

        return transaction.copy(id = txnId)
    }

    override suspend fun dismissPayment(paymentId: Long) {
        monthlyLoanPaymentDao.dismissPayment(paymentId)
        appAlertDao.dismissAlertsByTypeAndRelatedId(AppAlert.TYPE_LOAN, paymentId)
    }

    override fun getPaymentHistoryForLoanFlow(loanConfigId: Long): kotlinx.coroutines.flow.Flow<List<com.mousa.mizani.data.database.dao.LoanPaymentHistoryItem>> {
        return monthlyLoanPaymentDao.getPaymentHistoryForLoanFlow(loanConfigId)
    }
}

typealias LoanRepository = LoanRepositoryImpl
typealias MonthlyLoanItem = com.mousa.mizani.domain.model.MonthlyLoanItem
