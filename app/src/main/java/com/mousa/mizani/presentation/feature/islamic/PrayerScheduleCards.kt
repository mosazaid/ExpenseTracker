package com.mousa.mizani.presentation.feature.islamic

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.annotation.StringRes
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mousa.mizani.R
import com.mousa.mizani.presentation.theme.FinancePositive
import com.mousa.mizani.presentation.theme.withTabularNums

// -------------------------------------------------------------
// Next Prayer Hero Card
// -------------------------------------------------------------
@Composable
internal fun NextPrayerHeroCard(
    prayerName: String,
    prayerTime: String
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.upcoming_prayer_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = prayerName,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Text(
                text = prayerTime,
                style = MaterialTheme.typography.headlineLarge.withTabularNums(),
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

// -------------------------------------------------------------
// 5 Daily Prayers Schedule with Per-Prayer Reminder Toggles
// -------------------------------------------------------------
@Composable
internal fun DailyPrayersScheduleCard(
    schedule: com.mousa.mizani.domain.prayer.PrayerSchedule,
    fajrAlert: Boolean,
    dhuhrAlert: Boolean,
    asrAlert: Boolean,
    maghribAlert: Boolean,
    ishaAlert: Boolean,
    prayedTodayList: Set<String>,
    onTogglePrayerAlert: (String, Boolean) -> Unit,
    onTogglePrayed: (String) -> Unit
) {
    val completedCount = remember(prayedTodayList) {
        listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha").count { prayedTodayList.contains(it) }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.daily_prayer_schedule),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Notifications,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.islamic_prayer_reminders),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }

            // Daily Salah Checklist Header
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = if (completedCount == 5) FinancePositive else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.prayer_checklist_title),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "$completedCount / 5",
                        style = MaterialTheme.typography.labelLarge.withTabularNums(),
                        fontWeight = FontWeight.Bold,
                        color = if (completedCount == 5) FinancePositive else MaterialTheme.colorScheme.primary
                    )
                }
            }

            val prayerItems = listOf(
                PrayerRowData("Fajr", R.string.prayer_fajr, schedule.fajr, fajrAlert, canRemind = true),
                PrayerRowData("Sunrise", R.string.prayer_sunrise, schedule.sunrise, false, canRemind = false),
                PrayerRowData("Dhuhr", R.string.prayer_dhuhr, schedule.dhuhr, dhuhrAlert, canRemind = true),
                PrayerRowData("Asr", R.string.prayer_asr, schedule.asr, asrAlert, canRemind = true),
                PrayerRowData("Maghrib", R.string.prayer_maghrib, schedule.maghrib, maghribAlert, canRemind = true),
                PrayerRowData("Isha", R.string.prayer_isha, schedule.isha, ishaAlert, canRemind = true)
            )

            prayerItems.forEach { item ->
                val isNext = schedule.nextPrayerName == item.nameEn
                val isPrayed = prayedTodayList.contains(item.nameEn)
                val displayName = stringResource(item.nameRes)

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isNext) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    else MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Icon(
                                imageVector = when (item.nameEn) {
                                    "Sunrise" -> Icons.Outlined.WbTwilight
                                    "Maghrib", "Isha" -> Icons.Outlined.NightsStay
                                    else -> Icons.Outlined.WbSunny
                                },
                                contentDescription = null,
                                tint = if (isNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isNext) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = item.time,
                                style = MaterialTheme.typography.bodyLarge.withTabularNums(),
                                fontWeight = if (isNext) FontWeight.Bold else FontWeight.Medium,
                                color = if (isNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )

                            if (item.canRemind) {
                                IconButton(
                                    onClick = { onTogglePrayed(item.nameEn) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isPrayed) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                                        contentDescription = stringResource(R.string.islamic_prayer_mark_prayed_cd, displayName),
                                        tint = if (isPrayed) FinancePositive else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                IconButton(
                                    onClick = { onTogglePrayerAlert(item.nameEn, !item.alertEnabled) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = if (item.alertEnabled) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff,
                                        contentDescription = stringResource(R.string.islamic_prayer_toggle_reminder_cd, displayName),
                                        tint = if (item.alertEnabled) FinancePositive else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.size(72.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

internal data class PrayerRowData(
    val nameEn: String,
    @StringRes val nameRes: Int,
    val time: String,
    val alertEnabled: Boolean,
    val canRemind: Boolean
)
