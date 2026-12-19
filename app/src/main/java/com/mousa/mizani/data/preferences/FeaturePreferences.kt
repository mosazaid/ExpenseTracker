package com.mousa.mizani.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mousa.mizani.domain.features.FeatureChoices
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.featureDataStore: DataStore<Preferences> by preferencesDataStore(name = "features")

/** Which Overview cards and tool groups the user hid, and whether the one-time setup was shown (ADR-010). */
@Singleton
class FeaturePreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val hiddenCardsKey = stringSetPreferencesKey("hidden_cards")
    private val hiddenToolsKey = stringSetPreferencesKey("hidden_tools")
    private val setupDoneKey = booleanPreferencesKey("setup_done")

    val choices: Flow<FeatureChoices> = context.featureDataStore.data.map { prefs ->
        FeatureChoices.fromKeys(prefs[hiddenCardsKey].orEmpty(), prefs[hiddenToolsKey].orEmpty())
    }

    val setupDone: Flow<Boolean> = context.featureDataStore.data.map { it[setupDoneKey] ?: false }

    suspend fun save(choices: FeatureChoices) {
        context.featureDataStore.edit { prefs ->
            prefs[hiddenCardsKey] = choices.hiddenCardKeys()
            prefs[hiddenToolsKey] = choices.hiddenToolKeys()
        }
    }

    suspend fun markSetupDone() {
        context.featureDataStore.edit { it[setupDoneKey] = true }
    }
}
