package com.mousa.mizani.data.preferences

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mousa.mizani.domain.goals.SavingsGoal
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private val Context.goalsDataStore: DataStore<Preferences> by preferencesDataStore(name = "savings_goals")

/**
 * Savings goals as a small JSON list. Kept out of the Room database on purpose (review decision:
 * the database must not be affected); goals only describe how the vault is set aside.
 */
@Singleton
class SavingsGoalStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val goalsKey = stringPreferencesKey("goals_json")
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(SavingsGoal.serializer())

    val goals: Flow<List<SavingsGoal>> = context.goalsDataStore.data.map { prefs -> decode(prefs[goalsKey]) }

    /** Adds the goal, or replaces the one with the same id. */
    suspend fun save(goal: SavingsGoal) = update { goals ->
        val id = if (goal.id == 0L) (goals.maxOfOrNull { it.id } ?: 0L) + 1 else goal.id
        goals.filterNot { it.id == id } + goal.copy(id = id)
    }

    suspend fun delete(id: Long) = update { goals -> goals.filterNot { it.id == id } }

    private suspend fun update(change: (List<SavingsGoal>) -> List<SavingsGoal>) {
        context.goalsDataStore.edit { prefs ->
            val updated = change(decode(prefs[goalsKey])).sortedBy { it.id }
            prefs[goalsKey] = json.encodeToString(serializer, updated)
        }
    }

    private fun decode(text: String?): List<SavingsGoal> {
        if (text.isNullOrBlank()) return emptyList()
        return try {
            json.decodeFromString(serializer, text)
        } catch (e: SerializationException) {
            Log.w(TAG, "Savings goals could not be read", e)
            emptyList()
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Savings goals could not be read", e)
            emptyList()
        }
    }

    private companion object {
        const val TAG = "SavingsGoalStore"
    }
}
