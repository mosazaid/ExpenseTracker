package com.mousa.mizani.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import com.mousa.mizani.MainActivity
import com.mousa.mizani.R
import com.mousa.mizani.core.launch.recurringLaunchExtras
import com.mousa.mizani.data.database.entities.RecurringTransaction
import com.mousa.mizani.core.format.CurrencyUtils
import com.mousa.mizani.data.preferences.UserPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context,
    private val userPreferences: UserPreferences
) {

    private fun isStickyPrayer(): Boolean = runBlocking {
        try { userPreferences.stickyPrayerAlertsEnabled.first() } catch (_: Exception) { false }
    }

    private fun isStickyDaily(): Boolean = runBlocking {
        try { userPreferences.stickyDailyReminderEnabled.first() } catch (_: Exception) { false }
    }

    private fun isStickyBudget(): Boolean = runBlocking {
        try { userPreferences.stickyBudgetAlertsEnabled.first() } catch (_: Exception) { false }
    }

    private fun isStickyLoan(): Boolean = runBlocking {
        try { userPreferences.stickyLoanAlertsEnabled.first() } catch (_: Exception) { false }
    }

    private fun isStickySalary(): Boolean = runBlocking {
        try { userPreferences.stickySalaryAlertsEnabled.first() } catch (_: Exception) { false }
    }

    fun areNotificationsEnabled(): Boolean {
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun hasPermission(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                return false
            }
        }
        return true
    }

    private val appIconBitmap: android.graphics.Bitmap? by lazy {
        try {
            val drawable = androidx.core.content.ContextCompat.getDrawable(context, R.mipmap.ic_launcher)
            if (drawable != null) {
                if (drawable is android.graphics.drawable.BitmapDrawable) {
                    drawable.bitmap
                } else {
                    val width = drawable.intrinsicWidth.takeIf { it > 0 } ?: 96
                    val height = drawable.intrinsicHeight.takeIf { it > 0 } ?: 96
                    val bitmap = android.graphics.Bitmap.createBitmap(
                        width,
                        height,
                        android.graphics.Bitmap.Config.ARGB_8888
                    )
                    val canvas = android.graphics.Canvas(bitmap)
                    drawable.setBounds(0, 0, canvas.width, canvas.height)
                    drawable.draw(canvas)
                    bitmap
                }
            } else null
        } catch (_: Exception) {
            null
        }
    }

    private val mosqueBitmap: android.graphics.Bitmap? by lazy {
        try {
            val drawable = androidx.core.content.ContextCompat.getDrawable(context, R.drawable.mosque)
            if (drawable != null) {
                if (drawable is android.graphics.drawable.BitmapDrawable) {
                    drawable.bitmap
                } else {
                    val width = drawable.intrinsicWidth.takeIf { it > 0 } ?: 96
                    val height = drawable.intrinsicHeight.takeIf { it > 0 } ?: 96
                    val bitmap = android.graphics.Bitmap.createBitmap(
                        width,
                        height,
                        android.graphics.Bitmap.Config.ARGB_8888
                    )
                    val canvas = android.graphics.Canvas(bitmap)
                    drawable.setBounds(0, 0, canvas.width, canvas.height)
                    drawable.draw(canvas)
                    bitmap
                }
            } else null
        } catch (_: Exception) {
            null
        }
    }

    fun showRecurringBlockedNotification(recurring: RecurringTransaction) {
        showSalaryReminderNotification(recurring, insufficientBalance = true)
    }

    fun showSalaryReminderNotification(recurring: RecurringTransaction, insufficientBalance: Boolean = false) {
        if (!hasPermission()) return
        createChannels()

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            // Extras do not tell PendingIntents apart; this does. Each item and period gets its
            // own, which no other notification can overwrite.
            data = "mizani://recurring/${recurring.id}/${recurring.nextDueDate.time}".toUri()
            recurringLaunchExtras(recurring.id, recurring.nextDueDate.time)
                .forEach { (key, value) -> putExtra(key, value) }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            recurring.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val sticky = isStickySalary()
        val builder = NotificationCompat.Builder(context, CHANNEL_SALARY)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(
                context.getString(
                    if (insufficientBalance) {
                        R.string.notif_recurring_blocked_title
                    } else if (recurring.type == com.mousa.mizani.data.database.entities.TransactionType.INCOME) {
                        R.string.notif_recurring_income_due_title
                    } else {
                        R.string.notif_recurring_payment_due_title
                    }
                )
            )
            .setContentText(
                context.getString(
                    if (insufficientBalance) R.string.notif_recurring_blocked_desc else R.string.notif_recurring_due_desc,
                    recurring.description,
                    CurrencyUtils.formatCurrency(recurring.amount)
                )
            )
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setOngoing(sticky)
            .setAutoCancel(!sticky)

        appIconBitmap?.let { builder.setLargeIcon(it) }

        NotificationManagerCompat.from(context).notify(recurring.id.toInt(), builder.build())
    }

    fun showRecurringAutoDeductNotification(description: String, amount: Double, txId: Long) {
        if (!hasPermission()) return
        createChannels()

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            txId.toInt() + 8000,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val sticky = isStickySalary()
        val builder = NotificationCompat.Builder(context, CHANNEL_SALARY)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notif_recurring_auto_added_title))
            .setContentText("$description: ${CurrencyUtils.formatCurrency(amount)}")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setOngoing(sticky)
            .setAutoCancel(!sticky)

        appIconBitmap?.let { builder.setLargeIcon(it) }

        NotificationManagerCompat.from(context).notify(txId.toInt() + 8000, builder.build())
    }

    fun showDailyExpenseReminderNotification() {
        if (!hasPermission()) return
        createChannels()

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("action", "add_expense")
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_DAILY_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val sticky = isStickyDaily()
        val builder = NotificationCompat.Builder(context, CHANNEL_DAILY)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notif_daily_expense_title))
            .setContentText(context.getString(R.string.notif_daily_expense_desc))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setOngoing(sticky)
            .setAutoCancel(!sticky)

        appIconBitmap?.let { builder.setLargeIcon(it) }

        NotificationManagerCompat.from(context).notify(NOTIFICATION_DAILY_ID, builder.build())
    }

    fun showHawlReminderNotification(stage: com.mousa.mizani.domain.islamic.HawlStage, daysLeft: Int) {
        if (!hasPermission()) return
        createChannels()
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context, NOTIFICATION_HAWL_ID, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val text = when (stage) {
            com.mousa.mizani.domain.islamic.HawlStage.WEEK_BEFORE ->
                context.resources.getQuantityString(R.plurals.notif_hawl_week_desc, daysLeft, daysLeft)
            com.mousa.mizani.domain.islamic.HawlStage.DUE -> context.getString(R.string.notif_hawl_due_desc)
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_SALARY)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notif_hawl_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
        appIconBitmap?.let { builder.setLargeIcon(it) }
        NotificationManagerCompat.from(context).notify(NOTIFICATION_HAWL_ID, builder.build())
    }

    fun showBudgetNotification(storedCategoryName: String, spent: Double, limit: Double, isExceeded: Boolean) {
        val categoryName = com.mousa.mizani.presentation.common.CategoryNames.localize(context, storedCategoryName)
        if (!hasPermission()) return
        createChannels()

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("navigate_to", "categories")
        }
        val notifId = (categoryName.hashCode() and 0x7FFFFFFF) % 10000 + 20000
        val pendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isExceeded) {
            context.getString(R.string.notif_budget_exceeded_title, categoryName)
        } else {
            context.getString(R.string.notif_budget_warning_title, categoryName)
        }

        val text = if (isExceeded) {
            context.getString(
                R.string.notif_budget_exceeded_desc,
                categoryName,
                CurrencyUtils.formatCurrency(spent),
                CurrencyUtils.formatCurrency(limit)
            )
        } else {
            context.getString(
                R.string.notif_budget_warning_desc,
                categoryName,
                CurrencyUtils.formatCurrency(spent),
                CurrencyUtils.formatCurrency(limit)
            )
        }

        val sticky = isStickyBudget()
        val builder = NotificationCompat.Builder(context, CHANNEL_BUDGET)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(if (isExceeded) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setOngoing(sticky)
            .setAutoCancel(!sticky)

        appIconBitmap?.let { builder.setLargeIcon(it) }

        NotificationManagerCompat.from(context).notify(notifId, builder.build())
    }

    fun showLoanReminderNotification(loanName: String, amount: Double, loanId: Long, remainingAmount: Double? = null) {
        if (!hasPermission()) return
        createChannels()

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("navigate_to", "loans")
        }
        val notifId = (loanId.toInt() and 0x7FFFFFFF) % 10000 + 30000
        val pendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = context.getString(R.string.notif_loan_title, loanName)
        val text = if (remainingAmount != null && remainingAmount < amount && remainingAmount > 0.0) {
            context.getString(
                R.string.notif_loan_remaining_desc,
                loanName,
                CurrencyUtils.formatCurrency(remainingAmount),
                CurrencyUtils.formatCurrency(amount)
            )
        } else {
            context.getString(
                R.string.notif_loan_desc,
                loanName,
                CurrencyUtils.formatCurrency(amount)
            )
        }

        val sticky = isStickyLoan()
        val builder = NotificationCompat.Builder(context, CHANNEL_LOANS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setOngoing(sticky)
            .setAutoCancel(!sticky)

        appIconBitmap?.let { builder.setLargeIcon(it) }

        NotificationManagerCompat.from(context).notify(notifId, builder.build())
    }

    fun cancelLoanNotification(loanId: Long) {
        val notifId = (loanId.toInt() and 0x7FFFFFFF) % 10000 + 30000
        NotificationManagerCompat.from(context).cancel(notifId)
    }

    fun showPrayerReminderNotification(
        prayerName: String,
        prayerTime: String,
        soundOption: com.mousa.mizani.domain.prayer.AdhanSoundOption = com.mousa.mizani.domain.prayer.AdhanSoundOption.MAKKAH
    ) {
        if (!hasPermission()) return
        createChannels()

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("nav_destination", "prayer_qiblah")
        }
        val notifId = when (prayerName.lowercase(java.util.Locale.US)) {
            "fajr" -> 11001
            "dhuhr" -> 11002
            "asr" -> 11003
            "maghrib" -> 11004
            "isha" -> 11005
            else -> 11000
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val channelId = if (soundOption.rawResId != null) {
            "${CHANNEL_PRAYER}_${soundOption.id.lowercase(java.util.Locale.US)}"
        } else {
            CHANNEL_PRAYER
        }

        val soundUri = soundOption.rawResId?.let { resId ->
            android.net.Uri.parse("android.resource://${context.packageName}/$resId")
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java)
            val audioAttributes = android.media.AudioAttributes.Builder()
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                .build()
            val prayerChannel = NotificationChannel(
                channelId,
                context.getString(R.string.notif_channel_prayer_with_sound, soundTitle(soundOption)),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                if (soundUri != null) {
                    setSound(soundUri, audioAttributes)
                }
            }
            manager?.createNotificationChannel(prayerChannel)
        }

        val displayPrayer = localizedPrayerName(prayerName)
        val prayerTitle = displayPrayer?.let { context.getString(R.string.notif_prayer_title, it) }
            ?: context.getString(R.string.notif_prayer_generic_title)
        val prayerText = displayPrayer?.let { context.getString(R.string.notif_prayer_desc, prayerTime, it) }
            ?: context.getString(R.string.notif_prayer_generic_desc, prayerTime)
        val sticky = isStickyPrayer()
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.mosque)
            .setContentTitle(prayerTitle)
            .setContentText(prayerText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(prayerText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setOngoing(sticky)
            .setAutoCancel(!sticky)

        if (soundUri != null) {
            builder.setSound(soundUri)
        }

        // Large icon always shows the app launcher icon (consistent with all other notifications).
        // The mosque icon is kept as the small status-bar icon to identify prayer alerts.
        appIconBitmap?.let { builder.setLargeIcon(it) }

        NotificationManagerCompat.from(context).notify(notifId, builder.build())
    }

    /** The prayer name in the app language; the alarm passes the English key ("Fajr", ...). */
    private fun localizedPrayerName(prayerKey: String): String? {
        val res = when (prayerKey.lowercase(java.util.Locale.US)) {
            "fajr" -> R.string.prayer_fajr
            "dhuhr" -> R.string.prayer_dhuhr
            "asr" -> R.string.prayer_asr
            "maghrib" -> R.string.prayer_maghrib
            "isha" -> R.string.prayer_isha
            else -> return null
        }
        return context.getString(res)
    }

    private fun soundTitle(option: com.mousa.mizani.domain.prayer.AdhanSoundOption): String {
        val language = context.resources.configuration.locales[0].language
        return if (language == "ar") option.titleAr else option.titleEn
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java)

            val salaryChannel = NotificationChannel(
                CHANNEL_SALARY,
                context.getString(R.string.notif_channel_salary),
                NotificationManager.IMPORTANCE_DEFAULT
            )

            val dailyChannel = NotificationChannel(
                CHANNEL_DAILY,
                context.getString(R.string.notif_channel_daily),
                NotificationManager.IMPORTANCE_HIGH
            )

            val budgetChannel = NotificationChannel(
                CHANNEL_BUDGET,
                context.getString(R.string.notif_channel_budget),
                NotificationManager.IMPORTANCE_HIGH
            )

            val loansChannel = NotificationChannel(
                CHANNEL_LOANS,
                context.getString(R.string.notif_channel_loans),
                NotificationManager.IMPORTANCE_HIGH
            )

            val prayerChannel = NotificationChannel(
                CHANNEL_PRAYER,
                context.getString(R.string.notif_channel_prayer),
                NotificationManager.IMPORTANCE_HIGH
            )

            manager.createNotificationChannels(
                listOf(salaryChannel, dailyChannel, budgetChannel, loansChannel, prayerChannel)
            )
        }
    }

    companion object {
        const val CHANNEL_SALARY = "salary_reminders"
        const val CHANNEL_DAILY = "daily_expense_reminders"
        const val CHANNEL_BUDGET = "budget_alerts"
        const val CHANNEL_LOANS = "loan_reminders"
        const val CHANNEL_PRAYER = "prayer_reminders"

        const val NOTIFICATION_DAILY_ID = 10001
        const val NOTIFICATION_HAWL_ID = 10002
    }
}
