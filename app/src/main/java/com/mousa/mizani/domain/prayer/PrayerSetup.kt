package com.mousa.mizani.domain.prayer

import com.mousa.mizani.core.location.DeviceLocationInfo
import java.util.Calendar
import java.util.Date

/** The last place prayer times were calculated for, kept for when no current location is available. */
data class SavedPrayerLocation(val city: CityLocation, val countryCode: String?)

/** Everything needed to calculate prayer times. The screen and the reminders must share it. */
data class PrayerSetup(
    val city: CityLocation,
    val method: PrayerCalculationMethod,
    val countryCode: String? = null
)

data class NextPrayerTime(val atMillis: Long, val time24: String)

private const val DEFAULT_COUNTRY = "JO"
private const val DAYS_TO_SEARCH = 3

/**
 * Current location first, then the last saved one, then Amman. The method is the user's choice,
 * otherwise the one for that country.
 */
fun resolvePrayerSetup(
    detected: DeviceLocationInfo?,
    saved: SavedPrayerLocation?,
    savedMethodKey: String?,
    deviceUtcOffsetHours: Double
): PrayerSetup {
    val city: CityLocation
    val country: String?
    when {
        detected != null -> {
            city = CityLocation(
                nameEn = detected.cityName ?: "Current Location",
                nameAr = "موقعي الحالي",
                latitude = detected.latitude,
                longitude = detected.longitude,
                timezoneOffsetHours = deviceUtcOffsetHours,
                elevationMeters = detected.elevationMeters
            )
            country = detected.countryCode
        }
        saved != null -> {
            city = saved.city
            country = saved.countryCode
        }
        else -> {
            // The fallback city is Amman, so its country decides the method.
            city = PrayerTimesCalculator.PRESET_CITIES.first()
            country = DEFAULT_COUNTRY
        }
    }
    val chosen = PrayerCalculationMethod.entries.firstOrNull { it.name == savedMethodKey }
    return PrayerSetup(city, chosen ?: PrayerCalculationMethod.autoDetect(country), country)
}

/**
 * The next time [prayerName] falls more than [minimumLeadMillis] after [afterMillis], using that
 * day's own calculated time. After an alarm fires, a lead of several hours skips today's.
 */
fun nextPrayerTime(
    prayerName: String,
    setup: PrayerSetup,
    afterMillis: Long,
    minimumLeadMillis: Long = 0L
): NextPrayerTime? {
    for (dayOffset in 0 until DAYS_TO_SEARCH) {
        val day = Calendar.getInstance().apply {
            timeInMillis = afterMillis
            set(Calendar.HOUR_OF_DAY, 12)
            add(Calendar.DAY_OF_YEAR, dayOffset)
        }
        val schedule = PrayerTimesCalculator.calculateDaySchedule(
            setup.city, Date(day.timeInMillis), setup.method, true
        )
        val time = when (prayerName.lowercase(java.util.Locale.US)) {
            "fajr" -> schedule.fajr24
            "dhuhr" -> schedule.dhuhr24
            "asr" -> schedule.asr24
            "maghrib" -> schedule.maghrib24
            "isha" -> schedule.isha24
            else -> return null
        }
        val (hour, minute) = time.split(":").map { it.toInt() }
        val atMillis = day.apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        if (atMillis > afterMillis + minimumLeadMillis) return NextPrayerTime(atMillis, time)
    }
    return null
}
