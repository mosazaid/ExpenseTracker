package com.mousa.mizani.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mousa.mizani.domain.islamic.HawlStage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.zakahDataStore: DataStore<Preferences> by preferencesDataStore(name = "zakah")

/** The hawl start date and which hawl reminders were shown. Outside the database on purpose. */
@Singleton
class ZakahPreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val hawlStartKey = longPreferencesKey("hawl_start_millis")
    private val remindedKey = stringSetPreferencesKey("hawl_reminded")

    val hawlStartMillis: Flow<Long?> = context.zakahDataStore.data.map { it[hawlStartKey] }

    val remindedStages: Flow<Set<HawlStage>> = context.zakahDataStore.data.map { prefs ->
        prefs[remindedKey].orEmpty().mapNotNull { name -> HawlStage.entries.firstOrNull { it.name == name } }.toSet()
    }

    /** A new start date begins a new hawl, so its reminders are shown again. */
    suspend fun setHawlStart(millis: Long) {
        context.zakahDataStore.edit { prefs ->
            if (prefs[hawlStartKey] != millis) prefs[remindedKey] = emptySet()
            prefs[hawlStartKey] = millis
        }
    }

    suspend fun markReminded(stage: HawlStage) {
        context.zakahDataStore.edit { prefs -> prefs[remindedKey] = prefs[remindedKey].orEmpty() + stage.name }
    }
}
