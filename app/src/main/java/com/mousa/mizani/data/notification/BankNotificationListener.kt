package com.mousa.mizani.data.notification

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.mousa.mizani.data.database.dao.PendingSmsTransactionDao
import com.mousa.mizani.data.database.entities.PendingSmsTransaction
import com.mousa.mizani.domain.sms.BankNotificationFilter
import com.mousa.mizani.domain.sms.RecentEntry
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

/**
 * Reads bank notifications (C1) once the user grants notification access in Android settings.
 * Only transactions are kept, as pending entries the user confirms on Overview; nothing is saved
 * as a transaction by itself, and other notifications are never stored.
 */
@AndroidEntryPoint
class BankNotificationListener : NotificationListenerService() {

    @Inject lateinit var pendingDao: PendingSmsTransactionDao

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val insertLock = Mutex()

    override fun onNotificationPosted(notification: StatusBarNotification) {
        if (notification.packageName == packageName) return
        val extras = notification.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val parsed = BankNotificationFilter.read(title, sender = title, body = text) ?: return
        val timestamp = notification.postTime
        scope.launch {
            try {
                insertLock.withLock {
                    val recent = pendingDao.getAllPendingSmsSnapshot().map { RecentEntry(it.amount, it.currency, it.timestamp) }
                    if (BankNotificationFilter.isDuplicate(parsed.amount, parsed.currency, timestamp, recent)) return@withLock
                    pendingDao.insertPendingSms(
                        PendingSmsTransaction(
                            sender = parsed.bankName ?: title,
                            rawBody = parsed.rawText,
                            amount = parsed.amount,
                            currency = parsed.currency,
                            merchant = parsed.merchant,
                            cardOrAccount = parsed.cardOrAccountEnding,
                            suggestedCategory = parsed.suggestedCategoryName,
                            timestamp = timestamp
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Bank notification could not be kept", e)
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val TAG = "BankNotifications"
    }
}
