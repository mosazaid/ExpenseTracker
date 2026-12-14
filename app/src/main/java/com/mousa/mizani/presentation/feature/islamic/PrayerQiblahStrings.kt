package com.mousa.mizani.presentation.feature.islamic

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.mousa.mizani.R

/** What the location card says about how the current location was found. */
sealed interface GpsStatus {
    /** A location was detected when the screen opened. */
    data class Detected(val cityName: String?, val countryCode: String?) : GpsStatus

    /** A GPS fix was just applied. */
    data class Active(val latitude: Double, val longitude: Double) : GpsStatus
}

@Composable
internal fun gpsStatusText(status: GpsStatus): String = when (status) {
    is GpsStatus.Detected -> stringResource(
        R.string.islamic_prayer_gps_detected,
        status.cityName ?: stringResource(R.string.islamic_prayer_gps_detected_fallback),
        status.countryCode.orEmpty()
    )
    is GpsStatus.Active -> stringResource(
        R.string.islamic_prayer_gps_active_coords,
        String.format(java.util.Locale.US, "%.3f", status.latitude),
        String.format(java.util.Locale.US, "%.3f", status.longitude)
    )
}

/**
 * A region filter in the city picker. [key] drives the filtering and never changes with the
 * language; [labelRes] is what the chip shows.
 */
internal data class CityRegion(val key: String, @StringRes val labelRes: Int)

internal val CITY_REGIONS = listOf(
    CityRegion("All", R.string.islamic_prayer_region_all),
    CityRegion("Europe & Austria", R.string.islamic_prayer_region_europe),
    CityRegion("Southeast Asia", R.string.islamic_prayer_region_southeast_asia),
    CityRegion("Arab World", R.string.islamic_prayer_region_arab),
    CityRegion("Americas & Others", R.string.islamic_prayer_region_americas)
)
