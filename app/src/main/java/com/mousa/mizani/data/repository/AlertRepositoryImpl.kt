package com.mousa.mizani.data.repository

import com.mousa.mizani.data.database.dao.AppAlertDao
import com.mousa.mizani.data.database.entities.AppAlert
import com.mousa.mizani.domain.model.AlertContent
import com.mousa.mizani.domain.repository.IAlertRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AlertRepositoryImpl @Inject constructor(
    private val appAlertDao: AppAlertDao
) : IAlertRepository {

    override fun getActiveAlertsFlow(): Flow<List<AppAlert>> =
        appAlertDao.getActiveAlertsFlow()

    override suspend fun getActiveAlerts(): List<AppAlert> =
        appAlertDao.getActiveAlerts()

    override fun getActiveAlertsCountFlow(): Flow<Int> =
        appAlertDao.getActiveAlertsCountFlow()

    override suspend fun dismissAlert(id: Long) {
        appAlertDao.dismissAlert(id)
    }

    override suspend fun dismissAllAlerts() {
        appAlertDao.dismissAllActiveAlerts()
    }

    override suspend fun deleteAllAlerts() {
        appAlertDao.deleteAllAlerts()
    }

    override suspend fun dismissAlertsByTypeAndRelatedId(type: String, relatedId: Long) {
        appAlertDao.dismissAlertsByTypeAndRelatedId(type, relatedId)
    }

    override suspend fun postBudgetAlert(
        categoryId: Long,
        categoryName: String,
        spent: Double,
        limit: Double,
        isExceeded: Boolean,
        periodKey: String
    ): Long = postOnce(
        AppAlert.TYPE_BUDGET, categoryId, periodKey,
        AlertContent.Budget(categoryName, spent, limit, isExceeded)
    )

    override suspend fun postLoanAlert(
        paymentId: Long,
        loanName: String,
        amount: Double,
        periodKey: String
    ): Long = postOnce(AppAlert.TYPE_LOAN, paymentId, periodKey, AlertContent.LoanDue(loanName, amount))

    override suspend fun postDebtAlert(
        transactionId: Long,
        personName: String,
        amount: Double,
        isOwedToMe: Boolean,
        periodKey: String
    ): Long {
        val content = if (isOwedToMe) {
            AlertContent.DebtOwedToMe(personName, amount)
        } else {
            AlertContent.DebtIOwe(personName, amount)
        }
        return postOnce(AppAlert.TYPE_DEBT, transactionId, periodKey, content)
    }

    override suspend fun postDailyExpenseAlert(periodKey: String): Long =
        postOnce(AppAlert.TYPE_DAILY, 0L, periodKey, AlertContent.DailyNoExpense)

    override suspend fun dismissDailyAlertIfExpenseRecorded(periodKey: String) {
        val alert = appAlertDao.findActiveAlert(AppAlert.TYPE_DAILY, 0L, periodKey)
        if (alert != null) {
            appAlertDao.dismissAlert(alert.id)
        }
    }

    override suspend fun postDebtRolloverAlert(
        monthKey: String,
        openDebtCount: Int
    ): Long = postOnce(
        AppAlert.TYPE_DEBT, ROLLOVER_RELATED_ID, monthKey, AlertContent.DebtRollover(openDebtCount)
    )

    /**
     * Saves the alert unless one of the same type, subject and period is still active. The text
     * is stored as language-neutral data (see [AlertContent]); the alerts screen builds the
     * sentence in the app language.
     */
    private suspend fun postOnce(type: String, relatedId: Long, periodKey: String, content: AlertContent): Long {
        val existing = appAlertDao.findActiveAlert(type, relatedId, periodKey)
        if (existing != null) {
            return existing.id
        }
        val stored = content.encode()
        return appAlertDao.insertAlert(
            AppAlert(
                type = type,
                title = stored.title,
                message = stored.message,
                relatedId = relatedId,
                periodKey = periodKey
            )
        )
    }

    private companion object {
        const val ROLLOVER_RELATED_ID = -1L
    }
}

typealias AlertRepository = AlertRepositoryImpl
