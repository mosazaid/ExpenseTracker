package com.mousa.mizani.presentation.feature.settings.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.mousa.mizani.R

/**
 * "Read bank notifications" (C1). Android's notification access is the switch itself: this row
 * shows whether it is on and opens the system page where the user turns it on or off.
 */
@Composable
fun BankNotificationsRow() {
    val context = LocalContext.current
    var isOn by remember { mutableStateOf(hasNotificationAccess(context)) }
    LifecycleResumeEffect(Unit) {
        isOn = hasNotificationAccess(context)
        onPauseOrDispose { }
    }
    SettingsNavRow(
        title = stringResource(R.string.bank_notif_setting_title),
        summary = stringResource(if (isOn) R.string.bank_notif_setting_on else R.string.bank_notif_setting_off),
        icon = Icons.Outlined.NotificationsActive,
        onClick = { openNotificationAccess(context) }
    )
}

private fun hasNotificationAccess(context: Context): Boolean =
    context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)

private fun openNotificationAccess(context: Context) {
    try {
        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        Log.w("BankNotificationsRow", "Notification access settings not available", e)
    }
}
