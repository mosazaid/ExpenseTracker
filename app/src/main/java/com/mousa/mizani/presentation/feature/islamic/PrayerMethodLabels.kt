package com.mousa.mizani.presentation.feature.islamic

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.mousa.mizani.R
import com.mousa.mizani.domain.prayer.PrayerCalculationMethod
import java.util.Locale

/** Method name in the app language; the domain enum keeps its English name for non-UI use. */
@Composable
internal fun PrayerCalculationMethod.localizedName(): String = stringResource(
    when (this) {
        PrayerCalculationMethod.JORDAN -> R.string.prayer_method_jordan
        PrayerCalculationMethod.UMM_AL_QURA -> R.string.prayer_method_umm_al_qura
        PrayerCalculationMethod.EGYPT -> R.string.prayer_method_egypt
        PrayerCalculationMethod.TURKEY -> R.string.prayer_method_turkey
        PrayerCalculationMethod.KARACHI -> R.string.prayer_method_karachi
        PrayerCalculationMethod.ISNA -> R.string.prayer_method_isna
        PrayerCalculationMethod.MWL -> R.string.prayer_method_mwl
        PrayerCalculationMethod.DUBAI -> R.string.prayer_method_dubai
        PrayerCalculationMethod.KUWAIT -> R.string.prayer_method_kuwait
        PrayerCalculationMethod.QATAR -> R.string.prayer_method_qatar
        PrayerCalculationMethod.SINGAPORE -> R.string.prayer_method_singapore
        PrayerCalculationMethod.TEHRAN -> R.string.prayer_method_tehran
    }
)

/** "Fajr: 18.0°, Isha: 17.0°" (or Isha as minutes after Maghrib), built from the method's angles. */
@Composable
internal fun PrayerCalculationMethod.localizedDescription(): String {
    val fajr = angle(fajrAngle)
    val isha = ishaAngle
    val interval = ishaIntervalMinutes
    return when {
        isha != null -> stringResource(R.string.prayer_method_desc_angles, fajr, angle(isha))
        interval != null -> stringResource(R.string.prayer_method_desc_interval, fajr, interval)
        else -> stringResource(R.string.prayer_method_desc_fajr_only, fajr)
    }
}

private fun angle(value: Double): String = String.format(Locale.US, "%.1f", value)
