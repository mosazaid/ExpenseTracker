package com.mousa.mizani

import android.app.Application
import android.content.Context
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.mousa.mizani.core.locale.LocaleHelper
import com.mousa.mizani.data.worker.DailyExpenseReminderWorker
import com.mousa.mizani.data.worker.LoanReminderWorker
import com.mousa.mizani.data.worker.SalaryReminderWorker
import com.mousa.mizani.util.AlarmScheduler
import dagger.hilt.android.HiltAndroidApp
import java.util.Calendar
import java.util.concurrent.TimeUnit
import javax.inject.Inject

import com.mousa.mizani.core.location.LocationHelper
import com.mousa.mizani.domain.prayer.PrayerCalculationMethod
import com.mousa.mizani.domain.prayer.PrayerTimesCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import com.mousa.mizani.presentation.common.CategoryTranslations
import kotlinx.coroutines.launch
import java.util.Date

@HiltAndroidApp
class App : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var alarmScheduler: AlarmScheduler

    @Inject
    lateinit var userPreferences: com.mousa.mizani.data.preferences.UserPreferences

    @Inject
    lateinit var categoryDao: com.mousa.mizani.data.database.dao.CategoryDao

    @Inject
    lateinit var subCategoryDao: com.mousa.mizani.data.database.dao.SubCategoryDao

    private val appScope = CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(LocaleHelper.onAttach(base))
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        alarmScheduler.scheduleDailyExpenseAlarm(21, 0)
        scheduleSalaryReminderWorker()
        scheduleDailyExpenseReminderWorker()
        scheduleLoanReminderWorker()
        scheduleHawlReminderWorker()
        scheduleAutoDeductRecurringWorker()
        syncPrayerAlarms()
        keepCategoryTranslationsInSync()
    }

    /** Fills the display cache of user-entered translated names (ADR-005) and keeps it current. */
    private fun keepCategoryTranslationsInSync() {
        appScope.launch {
            combine(
                categoryDao.getAllCategories(),
                subCategoryDao.getAllSubCategories()
            ) { categories, subCategories ->
                categories.map { it.name to it.translatedName } +
                    subCategories.map { it.name to it.translatedName }
            }
                .catch { e -> android.util.Log.e("App", "Category translations not loaded", e) }
                .collect { CategoryTranslations.update(it) }
        }
    }

    private fun syncPrayerAlarms() {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (userPreferences.prayerAlertsEnabled.first()) {
                    val setup = com.mousa.mizani.util.loadPrayerSetup(this@App, userPreferences)

                    if (userPreferences.fajrAlertEnabled.first()) alarmScheduler.scheduleNextPrayer("Fajr", setup)
                    if (userPreferences.dhuhrAlertEnabled.first()) alarmScheduler.scheduleNextPrayer("Dhuhr", setup)
                    if (userPreferences.asrAlertEnabled.first()) alarmScheduler.scheduleNextPrayer("Asr", setup)
                    if (userPreferences.maghribAlertEnabled.first()) alarmScheduler.scheduleNextPrayer("Maghrib", setup)
                    if (userPreferences.ishaAlertEnabled.first()) alarmScheduler.scheduleNextPrayer("Isha", setup)
                }
            } catch (_: Exception) {}
        }
    }

    private fun scheduleSalaryReminderWorker() {
        val request = PeriodicWorkRequestBuilder<SalaryReminderWorker>(1, TimeUnit.DAYS)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "salary_reminder_check",
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    private fun scheduleDailyExpenseReminderWorker() {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 21)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (before(now)) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        val initialDelay = target.timeInMillis - now.timeInMillis
        val request = PeriodicWorkRequestBuilder<DailyExpenseReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "daily_expense_reminder_9pm",
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    private fun scheduleHawlReminderWorker() {
        val request = PeriodicWorkRequestBuilder<com.mousa.mizani.data.worker.HawlReminderWorker>(24, TimeUnit.HOURS).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork("hawl_reminder_daily", ExistingPeriodicWorkPolicy.KEEP, request)
    }

    private fun scheduleLoanReminderWorker() {
        val request = PeriodicWorkRequestBuilder<LoanReminderWorker>(1, TimeUnit.DAYS)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "loan_reminder_check",
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    private fun scheduleAutoDeductRecurringWorker() {
        val request = PeriodicWorkRequestBuilder<com.mousa.mizani.data.worker.AutoDeductRecurringWorker>(1, TimeUnit.DAYS)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "auto_deduct_recurring_check",
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
