package com.mousa.mizani.presentation.feature.islamic

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.mousa.mizani.R
import com.mousa.mizani.core.location.LocationHelper
import com.mousa.mizani.core.permission.PermissionHelper
import com.mousa.mizani.core.sensor.CompassSensorManager
import com.mousa.mizani.presentation.common.AppTopBar
import com.mousa.mizani.presentation.common.PermissionRationaleDialog
import com.mousa.mizani.presentation.common.PermissionType
import com.mousa.mizani.presentation.feature.islamic.PrayerQiblahViewModel
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrayerQiblahScreen(
    navController: NavController,
    viewModel: PrayerQiblahViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val locationHelper = remember { LocationHelper(context) }
    val compassManager = remember { CompassSensorManager(context) }

    val uiState by viewModel.uiState.collectAsState()
    val compassReading by compassManager.reading.collectAsState()

    var showMethodDialog by remember { mutableStateOf(false) }
    var showAdhanSoundDialog by remember { mutableStateOf(false) }
    var showCityDialog by remember { mutableStateOf(false) }
    var showLocationRationaleDialog by remember { mutableStateOf(false) }
    var isPermanentlyDeniedLocation by remember { mutableStateOf(false) }
    var showCalibrationDialog by remember { mutableStateOf(false) }

    // Synchronize geographic location with compass sensor manager for True North declination
    LaunchedEffect(uiState.selectedCity) {
        compassManager.setLocation(
            latitude = uiState.selectedCity.latitude,
            longitude = uiState.selectedCity.longitude,
            altitude = uiState.selectedCity.elevationMeters
        )
    }

    // Start/Stop compass sensors with lifecycle
    DisposableEffect(Unit) {
        compassManager.start()
        onDispose {
            compassManager.stop()
        }
    }

    // Permission launcher for GPS
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true

        if (fineGranted || coarseGranted) {
            val detected = locationHelper.detectLocationInfo()
            if (detected != null) {
                viewModel.onGpsLocationDetected(
                    lat = detected.latitude,
                    lng = detected.longitude,
                    cityName = detected.cityName,
                    countryCode = detected.countryCode,
                    elevationMeters = detected.elevationMeters
                )
            }
        } else {
            val isPermanently = (context as? android.app.Activity)?.let {
                !androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.ACCESS_FINE_LOCATION)
            } ?: false
            isPermanentlyDeniedLocation = isPermanently
            showLocationRationaleDialog = true
        }
    }

    // Relative alignment angle between Qiblah and device heading
    val targetQiblahBearing = uiState.schedule.qiblahBearingDegrees
    val deviceAzimuth = compassReading.azimuth

    val relativeAngle = remember(targetQiblahBearing, deviceAzimuth) {
        var diff = (targetQiblahBearing - deviceAzimuth) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        diff
    }

    val isAligned = abs(relativeAngle) <= 3.5f

    // Trigger haptic feedback when user achieves alignment
    var prevAligned by remember { mutableStateOf(false) }
    LaunchedEffect(isAligned) {
        if (isAligned && !prevAligned) {
            try {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            } catch (_: Exception) {}
        }
        prevAligned = isAligned
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = stringResource(R.string.prayer_qiblah_title),
                navController = navController,
                canNavigateBack = true
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Location Selector & GPS Card
            LocationSelectorCard(
                cityNameEn = uiState.selectedCity.nameEn,
                cityNameAr = uiState.selectedCity.nameAr,
                isUsingGps = uiState.isUsingGps,
                gpsStatus = uiState.gpsStatus,
                onOpenCityPicker = { showCityDialog = true },
                onGpsClick = {
                    if (PermissionHelper.hasLocationPermission(context)) {
                        val detected = locationHelper.detectLocationInfo()
                        if (detected != null) {
                            viewModel.onGpsLocationDetected(
                                lat = detected.latitude,
                                lng = detected.longitude,
                                cityName = detected.cityName,
                                countryCode = detected.countryCode,
                                elevationMeters = detected.elevationMeters
                            )
                        }
                    } else {
                        val shouldShowRationale = (context as? android.app.Activity)?.let {
                            androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.ACCESS_FINE_LOCATION)
                        } ?: false
                        if (shouldShowRationale) {
                            isPermanentlyDeniedLocation = false
                            showLocationRationaleDialog = true
                        } else {
                            locationPermissionLauncher.launch(PermissionHelper.LOCATION_PERMISSIONS)
                        }
                    }
                }
            )

            // Dynamic Sensor-Driven Qiblah Compass Card
            QiblahCompassCard(
                compassReading = compassReading,
                qiblahBearing = targetQiblahBearing,
                relativeAngle = relativeAngle,
                isAligned = isAligned,
                onCalibrateClick = { showCalibrationDialog = true }
            )

            // Calculation Method Card
            CalculationMethodCard(
                method = uiState.calculationMethod,
                isAuto = uiState.isAutoMethod,
                detectedCountryCode = uiState.detectedCountryCode,
                onChangeClick = { showMethodDialog = true }
            )

            // Adhan Sound Notification Audio Card
            AdhanSoundCard(
                selectedSound = uiState.selectedAdhanSound,
                onChangeClick = { showAdhanSoundDialog = true }
            )

            // Upcoming Next Prayer Banner
            NextPrayerHeroCard(
                prayerName = uiState.schedule.nextPrayerName,
                prayerTime = uiState.schedule.nextPrayerTime
            )

            // 5 Daily Prayers Schedule with reminder toggles & daily salah checklist
            DailyPrayersScheduleCard(
                schedule = uiState.schedule,
                fajrAlert = uiState.fajrAlertEnabled,
                dhuhrAlert = uiState.dhuhrAlertEnabled,
                asrAlert = uiState.asrAlertEnabled,
                maghribAlert = uiState.maghribAlertEnabled,
                ishaAlert = uiState.ishaAlertEnabled,
                prayedTodayList = uiState.prayedTodayList,
                onTogglePrayerAlert = { prayerName, enabled ->
                    viewModel.toggleIndividualPrayer(prayerName, enabled)
                },
                onTogglePrayed = { prayerName ->
                    viewModel.togglePrayerPrayed(prayerName)
                }
            )
        }
    }

    // Compass Calibration Dialog
    if (showCalibrationDialog) {
        CompassCalibrationDialog(
            accuracy = compassReading.accuracy,
            isTilted = compassReading.isTilted,
            declination = compassReading.declination,
            onDismiss = { showCalibrationDialog = false }
        )
    }

    // Searchable City Picker Dialog
    if (showCityDialog) {
        SearchableCityPickerDialog(
            currentCity = uiState.selectedCity,
            onSelectCity = { city ->
                viewModel.selectCity(city)
                showCityDialog = false
            },
            onDismiss = { showCityDialog = false }
        )
    }

    // Calculation Method Selection Dialog
    if (showMethodDialog) {
        CalculationMethodDialog(
            currentMethod = uiState.calculationMethod,
            isAuto = uiState.isAutoMethod,
            detectedCountryCode = uiState.detectedCountryCode,
            onSelectMethod = { method, isAuto ->
                viewModel.setCalculationMethod(method, isAuto)
                showMethodDialog = false
            },
            onDismiss = { showMethodDialog = false }
        )
    }

    // Adhan Sound Selection Dialog
    if (showAdhanSoundDialog) {
        AdhanSoundSelectionDialog(
            currentSound = uiState.selectedAdhanSound,
            onSelectSound = { sound ->
                viewModel.setAdhanSound(sound)
                showAdhanSoundDialog = false
            },
            onDismiss = { showAdhanSoundDialog = false }
        )
    }

    if (showLocationRationaleDialog) {
        PermissionRationaleDialog(
            permissionType = PermissionType.LOCATION,
            isPermanentlyDenied = isPermanentlyDeniedLocation,
            onConfirm = {
                showLocationRationaleDialog = false
                if (isPermanentlyDeniedLocation) {
                    PermissionHelper.openAppSettings(context)
                } else {
                    locationPermissionLauncher.launch(PermissionHelper.LOCATION_PERMISSIONS)
                }
            },
            onDismiss = { showLocationRationaleDialog = false }
        )
    }
}
