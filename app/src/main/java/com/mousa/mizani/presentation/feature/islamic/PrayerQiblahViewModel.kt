package com.mousa.mizani.presentation.feature.islamic

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mousa.mizani.core.location.LocationHelper
import com.mousa.mizani.data.preferences.UserPreferences
import com.mousa.mizani.domain.prayer.CityLocation
import com.mousa.mizani.domain.prayer.PrayerCalculationMethod
import com.mousa.mizani.domain.prayer.PrayerSchedule
import com.mousa.mizani.domain.prayer.PrayerTimesCalculator
import com.mousa.mizani.util.AlarmScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Date
import java.util.TimeZone
import javax.inject.Inject

data class PrayerUiState(
    val selectedCity: CityLocation = PrayerTimesCalculator.PRESET_CITIES.first(),
    val isUsingGps: Boolean = false,
    val gpsStatusMessage: String? = null,
    val calculationMethod: PrayerCalculationMethod = PrayerCalculationMethod.JORDAN,
    val isAutoMethod: Boolean = true,
    val detectedCountryCode: String? = null,
    val is24Hour: Boolean = false,
    val schedule: PrayerSchedule = PrayerTimesCalculator.calculateDaySchedule(
        city = PrayerTimesCalculator.PRESET_CITIES.first(),
        date = Date(),
        method = PrayerCalculationMethod.JORDAN,
        is24Hour = false
    ),
    val prayerAlertsEnabled: Boolean = true,
    val fajrAlertEnabled: Boolean = true,
    val dhuhrAlertEnabled: Boolean = true,
    val asrAlertEnabled: Boolean = true,
    val maghribAlertEnabled: Boolean = true,
    val ishaAlertEnabled: Boolean = true,
    val selectedAdhanSound: com.mousa.mizani.domain.prayer.AdhanSoundOption = com.mousa.mizani.domain.prayer.AdhanSoundOption.MAKKAH,
    val prayedTodayList: Set<String> = emptySet()
)

@HiltViewModel
class PrayerQiblahViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val userPreferences: UserPreferences,
    private val alarmScheduler: AlarmScheduler
) : ViewModel() {

    private val _uiState = MutableStateFlow(PrayerUiState())
    val uiState: StateFlow<PrayerUiState> = _uiState.asStateFlow()

    init {
        loadPreferencesAndLocation()
        observeTimeFormat()
        observeSalahChecklist()
    }

    private fun todayDateKey(): String {
        return java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(Date())
    }

    private fun observeSalahChecklist() {
        viewModelScope.launch {
            userPreferences.getSalahChecklist(todayDateKey()).collect { checkedPrayers ->
                _uiState.value = _uiState.value.copy(prayedTodayList = checkedPrayers)
            }
        }
    }

    fun togglePrayerPrayed(prayerName: String) {
        viewModelScope.launch {
            userPreferences.toggleSalahChecklist(todayDateKey(), prayerName)
        }
    }

    private fun observeTimeFormat() {
        viewModelScope.launch {
            userPreferences.timeFormat.collect { formatPref ->
                val is24 = formatPref == com.mousa.mizani.data.preferences.TimeFormatPreference.H24
                if (_uiState.value.is24Hour != is24) {
                    val newSchedule = PrayerTimesCalculator.calculateDaySchedule(
                        city = _uiState.value.selectedCity,
                        date = Date(),
                        method = _uiState.value.calculationMethod,
                        is24Hour = is24
                    )
                    _uiState.value = _uiState.value.copy(
                        is24Hour = is24,
                        schedule = newSchedule
                    )
                }
            }
        }
    }

    private fun loadPreferencesAndLocation() {
        viewModelScope.launch {
            val savedMethodKey = userPreferences.prayerCalculationMethod.first()
            val timeFormatPref = userPreferences.timeFormat.first()
            val is24 = timeFormatPref == com.mousa.mizani.data.preferences.TimeFormatPreference.H24
            val locationHelper = LocationHelper(context)
            val detected = locationHelper.detectLocationInfo()

            val setup = com.mousa.mizani.util.loadPrayerSetup(context, userPreferences, detected)
            val effectiveMethod = setup.method
            val initialCity = setup.city
            val isAuto = savedMethodKey == null

            val alertsEnabled = userPreferences.prayerAlertsEnabled.first()
            val fajr = userPreferences.fajrAlertEnabled.first()
            val dhuhr = userPreferences.dhuhrAlertEnabled.first()
            val asr = userPreferences.asrAlertEnabled.first()
            val maghrib = userPreferences.maghribAlertEnabled.first()
            val isha = userPreferences.ishaAlertEnabled.first()

            val newSchedule = PrayerTimesCalculator.calculateDaySchedule(
                city = initialCity,
                date = Date(),
                method = effectiveMethod,
                is24Hour = is24
            )

            val savedAdhanKey = userPreferences.prayerAdhanSound.first()
            val adhanSound = com.mousa.mizani.domain.prayer.AdhanSoundOption.fromId(savedAdhanKey)

            _uiState.value = _uiState.value.copy(
                selectedCity = initialCity,
                isUsingGps = detected != null,
                gpsStatusMessage = if (detected != null) "Location: ${detected.cityName ?: "Detected"} (${detected.countryCode ?: ""})" else null,
                calculationMethod = effectiveMethod,
                isAutoMethod = isAuto,
                detectedCountryCode = setup.countryCode,
                is24Hour = is24,
                schedule = newSchedule,
                prayerAlertsEnabled = alertsEnabled,
                fajrAlertEnabled = fajr,
                dhuhrAlertEnabled = dhuhr,
                asrAlertEnabled = asr,
                maghribAlertEnabled = maghrib,
                ishaAlertEnabled = isha,
                selectedAdhanSound = adhanSound
            )
            syncAllAlarms()
        }
    }

    fun setAdhanSound(sound: com.mousa.mizani.domain.prayer.AdhanSoundOption) {
        viewModelScope.launch {
            userPreferences.setPrayerAdhanSound(sound.id)
            _uiState.value = _uiState.value.copy(selectedAdhanSound = sound)
        }
    }

    fun selectCity(city: CityLocation) {
        val country = LocationHelper(context).countryCodeNear(city.latitude, city.longitude)
        // On automatic, the method follows the chosen city, as it will for background reminders.
        val method = if (_uiState.value.isAutoMethod) {
            PrayerCalculationMethod.autoDetect(country)
        } else {
            _uiState.value.calculationMethod
        }
        val newSchedule = PrayerTimesCalculator.calculateDaySchedule(
            city = city,
            date = Date(),
            method = method,
            is24Hour = _uiState.value.is24Hour
        )
        _uiState.value = _uiState.value.copy(
            selectedCity = city,
            isUsingGps = false,
            gpsStatusMessage = null,
            calculationMethod = method,
            detectedCountryCode = country,
            schedule = newSchedule
        )
        rememberLocation(city, country)
        syncAllAlarms()
    }

    private fun rememberLocation(city: CityLocation, countryCode: String?) {
        viewModelScope.launch {
            userPreferences.setSavedPrayerLocation(
                com.mousa.mizani.domain.prayer.SavedPrayerLocation(city, countryCode)
            )
        }
    }

    fun onGpsLocationDetected(
        lat: Double,
        lng: Double,
        cityName: String?,
        countryCode: String?,
        elevationMeters: Double? = null
    ) {
        val tzOffset = (TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 3600000.0)
        val resolvedElevation = if (elevationMeters != null && elevationMeters > 0.0) {
            elevationMeters
        } else {
            LocationHelper(context).findNearestPresetCity(lat, lng).elevationMeters
        }
        val city = CityLocation(
            nameEn = cityName ?: "Current Location",
            nameAr = "موقعي الحالي",
            latitude = lat,
            longitude = lng,
            timezoneOffsetHours = tzOffset,
            elevationMeters = resolvedElevation
        )

        // If method is auto, update it based on detected country
        val method = if (_uiState.value.isAutoMethod) {
            PrayerCalculationMethod.autoDetect(countryCode)
        } else {
            _uiState.value.calculationMethod
        }

        val newSchedule = PrayerTimesCalculator.calculateDaySchedule(
            city = city,
            date = Date(),
            method = method,
            is24Hour = _uiState.value.is24Hour
        )

        _uiState.value = _uiState.value.copy(
            selectedCity = city,
            isUsingGps = true,
            gpsStatusMessage = "GPS active: ${String.format(java.util.Locale.US, "%.3f", lat)}, ${String.format(java.util.Locale.US, "%.3f", lng)}",
            calculationMethod = method,
            detectedCountryCode = countryCode,
            schedule = newSchedule
        )
        rememberLocation(city, countryCode)
        syncAllAlarms()
    }

    fun setCalculationMethod(method: PrayerCalculationMethod, isAuto: Boolean = false) {
        viewModelScope.launch {
            if (isAuto) {
                userPreferences.setPrayerCalculationMethod(null)
            } else {
                userPreferences.setPrayerCalculationMethod(method.name)
            }

            val newSchedule = PrayerTimesCalculator.calculateDaySchedule(
                city = _uiState.value.selectedCity,
                date = Date(),
                method = method,
                is24Hour = _uiState.value.is24Hour
            )

            _uiState.value = _uiState.value.copy(
                calculationMethod = method,
                isAutoMethod = isAuto,
                schedule = newSchedule
            )
            syncAllAlarms()
        }
    }

    fun togglePrayerAlerts(enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.setPrayerAlertsEnabled(enabled)
            _uiState.value = _uiState.value.copy(prayerAlertsEnabled = enabled)
            syncAllAlarms()
        }
    }

    fun toggleIndividualPrayer(prayerName: String, enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.setPrayerReminderEnabled(prayerName, enabled)
            _uiState.value = when (prayerName.lowercase(java.util.Locale.US)) {
                "fajr" -> _uiState.value.copy(fajrAlertEnabled = enabled)
                "dhuhr" -> _uiState.value.copy(dhuhrAlertEnabled = enabled)
                "asr" -> _uiState.value.copy(asrAlertEnabled = enabled)
                "maghrib" -> _uiState.value.copy(maghribAlertEnabled = enabled)
                "isha" -> _uiState.value.copy(ishaAlertEnabled = enabled)
                else -> _uiState.value
            }

            if (enabled && _uiState.value.prayerAlertsEnabled) {
                scheduleAlarm(prayerName)
            } else {
                alarmScheduler.cancelPrayerAlarm(prayerName)
            }
        }
    }

    private fun scheduleAlarm(prayerName: String) {
        val state = _uiState.value
        try {
            alarmScheduler.scheduleNextPrayer(
                prayerName,
                com.mousa.mizani.domain.prayer.PrayerSetup(state.selectedCity, state.calculationMethod)
            )
        } catch (_: Exception) {}
    }

    fun syncAllAlarms() {
        val state = _uiState.value
        if (!state.prayerAlertsEnabled) {
            listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha").forEach {
                alarmScheduler.cancelPrayerAlarm(it)
            }
            return
        }

        if (state.fajrAlertEnabled) scheduleAlarm("Fajr") else alarmScheduler.cancelPrayerAlarm("Fajr")
        if (state.dhuhrAlertEnabled) scheduleAlarm("Dhuhr") else alarmScheduler.cancelPrayerAlarm("Dhuhr")
        if (state.asrAlertEnabled) scheduleAlarm("Asr") else alarmScheduler.cancelPrayerAlarm("Asr")
        if (state.maghribAlertEnabled) scheduleAlarm("Maghrib") else alarmScheduler.cancelPrayerAlarm("Maghrib")
        if (state.ishaAlertEnabled) scheduleAlarm("Isha") else alarmScheduler.cancelPrayerAlarm("Isha")
    }
}
