package com.mousa.mizani.data.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mousa.mizani.data.preferences.FeaturePreferences
import com.mousa.mizani.data.preferences.UserPreferences
import com.mousa.mizani.domain.features.ToolGroup
import com.mousa.mizani.domain.prayer.PrayerCalculationMethod
import com.mousa.mizani.domain.prayer.PrayerTimesCalculator
import com.mousa.mizani.util.AlarmScheduler
import com.mousa.mizani.util.NotificationHelper
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Date
import javax.inject.Inject

@AndroidEntryPoint
class PrayerReminderReceiver : BroadcastReceiver() {

    @Inject
    lateinit var notificationHelper: NotificationHelper

    @Inject
    lateinit var userPreferences: UserPreferences

    @Inject
    lateinit var alarmScheduler: AlarmScheduler

    @Inject
    lateinit var featurePreferences: FeaturePreferences

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        val prayerName = intent.getStringExtra(EXTRA_PRAYER_NAME) ?: "Prayer"
        val prayerTime = intent.getStringExtra(EXTRA_PRAYER_TIME) ?: ""

        if (action == ACTION_PRAYER_ALARM || action == Intent.ACTION_BOOT_COMPLETED) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val alertsEnabled = userPreferences.prayerAlertsEnabled.first()
                    if (action == ACTION_PRAYER_ALARM) {
                        if (alertsEnabled) {
                            // First, so a failing notification cannot stop the daily chain.
                            scheduleTomorrow(context, prayerName)
                            val isPrayerEnabled = when (prayerName.lowercase(java.util.Locale.US)) {
                                "fajr" -> userPreferences.fajrAlertEnabled.first()
                                "dhuhr" -> userPreferences.dhuhrAlertEnabled.first()
                                "asr" -> userPreferences.asrAlertEnabled.first()
                                "maghrib" -> userPreferences.maghribAlertEnabled.first()
                                "isha" -> userPreferences.ishaAlertEnabled.first()
                                else -> false
                            }
                            // Islamic tools hidden (ADR-010): stay quiet, but keep the daily chain going.
                            val islamicShown = featurePreferences.choices.first().shows(ToolGroup.ISLAMIC)
                            if (isPrayerEnabled && islamicShown) {
                                val soundKey = userPreferences.prayerAdhanSound.first()
                                val soundOption = com.mousa.mizani.domain.prayer.AdhanSoundOption.fromId(soundKey)
                                notificationHelper.showPrayerReminderNotification(prayerName, prayerTime, soundOption)
                            }
                        }
                    } else if (action == Intent.ACTION_BOOT_COMPLETED) {
                        if (alertsEnabled) {
                            val setup = com.mousa.mizani.util.loadPrayerSetup(context, userPreferences)

                            if (userPreferences.fajrAlertEnabled.first()) alarmScheduler.scheduleNextPrayer("Fajr", setup)
                            if (userPreferences.dhuhrAlertEnabled.first()) alarmScheduler.scheduleNextPrayer("Dhuhr", setup)
                            if (userPreferences.asrAlertEnabled.first()) alarmScheduler.scheduleNextPrayer("Asr", setup)
                            if (userPreferences.maghribAlertEnabled.first()) alarmScheduler.scheduleNextPrayer("Maghrib", setup)
                            if (userPreferences.ishaAlertEnabled.first()) alarmScheduler.scheduleNextPrayer("Isha", setup)
                        }
                    }
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    /** Tomorrow's own time: prayer times move a little every day. */
    private suspend fun scheduleTomorrow(context: Context, prayerName: String) {
        val setup = try {
            com.mousa.mizani.util.loadPrayerSetup(context, userPreferences)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            // Reading or saving the current location failed: use the last saved one.
            android.util.Log.e("PrayerReminder", "Could not use the current location", e)
            com.mousa.mizani.util.loadPrayerSetup(context, userPreferences, detected = null)
        }
        alarmScheduler.scheduleNextPrayer(prayerName, setup, NEXT_DAY_LEAD_MILLIS)
    }

    companion object {
        /** Skips the prayer that just fired, even if the alarm arrived a little early or late. */
        private const val NEXT_DAY_LEAD_MILLIS = 6 * 60 * 60 * 1000L

        const val ACTION_PRAYER_ALARM = "com.mousa.mizani.ACTION_PRAYER_ALARM"
        const val EXTRA_PRAYER_NAME = "extra_prayer_name"
        const val EXTRA_PRAYER_TIME = "extra_prayer_time"
    }
}
