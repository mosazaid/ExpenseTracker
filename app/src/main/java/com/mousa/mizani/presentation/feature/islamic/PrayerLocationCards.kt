package com.mousa.mizani.presentation.feature.islamic

import com.mousa.mizani.domain.prayer.CityLocation
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mousa.mizani.R
import com.mousa.mizani.domain.prayer.PrayerTimesCalculator
import com.mousa.mizani.presentation.theme.FinancePositive

// -------------------------------------------------------------
// Location Selector Card
// -------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LocationSelectorCard(
    cityNameEn: String,
    cityNameAr: String,
    isUsingGps: Boolean,
    gpsStatus: GpsStatus?,
    onOpenCityPicker: () -> Unit,
    onGpsClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.select_city_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.outline
                )

                TextButton(
                    onClick = onGpsClick,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = if (isUsingGps) Icons.Outlined.GpsFixed else Icons.Outlined.MyLocation,
                        contentDescription = null,
                        tint = if (isUsingGps) FinancePositive else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isUsingGps) stringResource(R.string.islamic_prayer_gps_on) else stringResource(R.string.islamic_prayer_gps_use),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isUsingGps) FinancePositive else MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Clickable City Field that opens SearchableCityPickerDialog
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenCityPicker() }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (isUsingGps) Icons.Outlined.GpsFixed else Icons.Outlined.LocationOn,
                            contentDescription = null,
                            tint = if (isUsingGps) FinancePositive else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "$cityNameEn • $cityNameAr",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = stringResource(R.string.islamic_prayer_search_location_cd),
                        tint = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (gpsStatus != null) {
                Text(
                    text = gpsStatusText(gpsStatus),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}

// -------------------------------------------------------------
// Searchable City Picker Dialog with Region Chips
// -------------------------------------------------------------
@Composable
internal fun SearchableCityPickerDialog(
    currentCity: com.mousa.mizani.domain.prayer.CityLocation,
    onSelectCity: (com.mousa.mizani.domain.prayer.CityLocation) -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedRegion by remember { mutableStateOf("All") }

    val filteredCities = remember(searchQuery, selectedRegion) {
        PrayerTimesCalculator.PRESET_CITIES.filter { city ->
            val matchesSearch = searchQuery.isBlank() ||
                city.nameEn.contains(searchQuery, ignoreCase = true) ||
                city.nameAr.contains(searchQuery, ignoreCase = true)

            val matchesRegion = when (selectedRegion) {
                "Europe & Austria" -> listOf("Austria", "Germany", "France", "UK", "Spain", "Italy", "Netherlands", "Belgium", "Switzerland", "Sweden", "Norway", "Denmark", "Ireland", "Bosnia", "Greece", "Portugal", "Poland", "Czech", "Hungary", "Romania", "Albania", "Kosovo", "Finland", "Turkey", "Russia")
                    .any { city.nameEn.contains(it, ignoreCase = true) }
                "Southeast Asia" -> listOf("Philippines", "Malaysia", "Singapore", "Indonesia", "Thailand")
                    .any { city.nameEn.contains(it, ignoreCase = true) }
                "Arab World" -> listOf("Jordan", "Palestine", "Saudi", "UAE", "Kuwait", "Qatar", "Bahrain", "Oman", "Yemen", "Egypt", "Lebanon", "Syria", "Iraq", "Libya", "Tunisia", "Algeria", "Morocco", "Sudan", "Somalia", "Mauritania")
                    .any { city.nameEn.contains(it, ignoreCase = true) }
                "Americas & Others" -> listOf("USA", "Canada", "Brazil", "Australia", "New Zealand", "South Africa", "Pakistan", "India", "Bangladesh", "Japan", "South Korea", "China")
                    .any { city.nameEn.contains(it, ignoreCase = true) }
                else -> true
            }

            matchesSearch && matchesRegion
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.islamic_prayer_select_location),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(stringResource(R.string.islamic_prayer_search_city_hint)) },
                    leadingIcon = {
                        Icon(Icons.Outlined.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Outlined.Clear, contentDescription = stringResource(R.string.islamic_prayer_clear))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(CITY_REGIONS) { region ->
                        FilterChip(
                            selected = selectedRegion == region.key,
                            onClick = { selectedRegion = region.key },
                            label = { Text(stringResource(region.labelRes), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Text(
                    text = pluralStringResource(R.plurals.islamic_prayer_cities_available, filteredCities.size, filteredCities.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )

                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filteredCities) { city ->
                        val isSelected = city.nameEn == currentCity.nameEn
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectCity(city) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = city.nameEn,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = city.nameAr,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.outline
                                    )
                                }

                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.islamic_prayer_close))
            }
        }
    )
}
