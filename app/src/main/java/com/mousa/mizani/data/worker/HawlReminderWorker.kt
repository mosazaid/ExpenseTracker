package com.mousa.mizani.data.worker

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.mousa.mizani.data.preferences.FeaturePreferences
import com.mousa.mizani.data.preferences.ZakahPreferences
import com.mousa.mizani.domain.features.ToolGroup
import com.mousa.mizani.domain.islamic.HawlReminder
import com.mousa.mizani.util.NotificationHelper
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/** Daily check (C5): reminds a week before the hawl ends and on the day it ends. */
@HiltWorker
class HawlReminderWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val zakahPreferences: ZakahPreferences,
    private val featurePreferences: FeaturePreferences,
    private val notificationHelper: NotificationHelper
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = try {
        // Islamic tools hidden (ADR-010): no hawl notifications until they are shown again.
        val islamicShown = featurePreferences.choices.first().shows(ToolGroup.ISLAMIC)
        val start = zakahPreferences.hawlStartMillis.first()
        if (islamicShown && start != null) {
            val now = System.currentTimeMillis()
            val stage = HawlReminder.stageToRemind(start, now, zakahPreferences.remindedStages.first())
            if (stage != null) {
                notificationHelper.showHawlReminderNotification(stage, HawlReminder.daysLeft(start, now))
                zakahPreferences.markReminded(stage)
            }
        }
        Result.success()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Hawl reminder check failed", e)
        Result.retry()
    }

    private companion object {
        const val TAG = "HawlReminderWorker"
    }
}
