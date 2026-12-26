package com.mousa.mizani.util

import android.content.Context
import com.mousa.mizani.core.location.DeviceLocationInfo
import com.mousa.mizani.core.location.LocationHelper
import com.mousa.mizani.data.preferences.UserPreferences
import com.mousa.mizani.domain.prayer.PrayerSetup
import com.mousa.mizani.domain.prayer.SavedPrayerLocation
import com.mousa.mizani.domain.prayer.resolvePrayerSetup
import kotlinx.coroutines.flow.first
import java.util.TimeZone

private const val MILLIS_PER_HOUR = 3_600_000.0

/**
 * The location and method used for prayer times, shared by the prayer screen, app start and the
 * reminder receiver. A location the phone can give is saved, because Android may not give one to
 * a reminder running in the background.
 */
suspend fun loadPrayerSetup(
    context: Context,
    userPreferences: UserPreferences,
    detected: DeviceLocationInfo? = LocationHelper(context).detectLocationInfo()
): PrayerSetup {
    val now = System.currentTimeMillis()
    val setup = resolvePrayerSetup(
        detected = detected,
        saved = userPreferences.savedPrayerLocation.first(),
        savedMethodKey = userPreferences.prayerCalculationMethod.first(),
        deviceUtcOffsetHours = TimeZone.getDefault().getOffset(now) / MILLIS_PER_HOUR
    )
    if (detected != null) {
        userPreferences.setSavedPrayerLocation(SavedPrayerLocation(setup.city, setup.countryCode))
    }
    return setup
}
