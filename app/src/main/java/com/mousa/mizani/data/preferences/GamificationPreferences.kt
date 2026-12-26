package com.mousa.mizani.data.preferences

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mousa.mizani.domain.gamification.Badge
import com.mousa.mizani.domain.gamification.Challenge
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** The gamification features; each can be switched off in Settings. */
enum class GameFeature(val key: String) {
    STREAK("streak"),
    SCORECARD("scorecard"),
    BADGES("badges"),
    CELEBRATIONS("celebrations"),
    HEALTH_TREND("health_trend"),
    CHALLENGES("challenges")
}

private val Context.gameDataStore: DataStore<Preferences> by preferencesDataStore(name = "gamification")

/**
 * Switches and progress for streaks, badges, the scorecard and celebrations. Kept apart from the
 * database on purpose: nothing here changes the user's money records.
 */
@Singleton
class GamificationPreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val noSpendDaysKey = stringSetPreferencesKey("no_spend_days")
    private val bestStreakKey = intPreferencesKey("best_streak")
    private val earnedBadgesKey = stringSetPreferencesKey("earned_badges")
    private val healthScoresKey = stringSetPreferencesKey("health_scores")
    private val scorecardSeenKey = stringPreferencesKey("scorecard_seen_period")
    private val sadaqahGivenKey = intPreferencesKey("sadaqah_given")
    private val zakahWorkedOutKey = booleanPreferencesKey("zakah_worked_out")
    private val settledDebtsSeenKey = intPreferencesKey("settled_debts_seen")
    private val challengeKey = stringPreferencesKey("challenge_json")
    private val challengeSkippedKey = stringPreferencesKey("challenge_skipped_period")
    private val json = Json { ignoreUnknownKeys = true }

    private fun featureKey(feature: GameFeature) = booleanPreferencesKey("feature_${feature.key}")

    val enabledFeatures: Flow<Set<GameFeature>> = context.gameDataStore.data.map { prefs ->
        GameFeature.entries.filter { prefs[featureKey(it)] ?: true }.toSet()
    }

    suspend fun setFeatureEnabled(feature: GameFeature, enabled: Boolean) {
        context.gameDataStore.edit { it[featureKey(feature)] = enabled }
    }

    /** Days marked "No spending today", as epoch-day numbers. */
    val noSpendDays: Flow<Set<Long>> = context.gameDataStore.data.map { prefs ->
        prefs[noSpendDaysKey].orEmpty().mapNotNull { it.toLongOrNull() }.toSet()
    }

    suspend fun markNoSpendDay(epochDay: Long) {
        context.gameDataStore.edit { it[noSpendDaysKey] = it[noSpendDaysKey].orEmpty() + epochDay.toString() }
    }

    val bestStreak: Flow<Int> = context.gameDataStore.data.map { it[bestStreakKey] ?: 0 }

    suspend fun recordStreak(days: Int) {
        context.gameDataStore.edit { prefs -> if (days > (prefs[bestStreakKey] ?: 0)) prefs[bestStreakKey] = days }
    }

    val earnedBadges: Flow<Set<Badge>> = context.gameDataStore.data.map { prefs ->
        prefs[earnedBadgesKey].orEmpty().mapNotNull { name -> Badge.entries.find { it.name == name } }.toSet()
    }

    /** Keeps earned badges for good and returns the ones that are new. */
    suspend fun addEarnedBadges(badges: Set<Badge>): Set<Badge> {
        val before = earnedBadges.first()
        val fresh = badges - before
        if (fresh.isNotEmpty()) {
            context.gameDataStore.edit { it[earnedBadgesKey] = (before + fresh).map(Badge::name).toSet() }
        }
        return fresh
    }

    /** Last known health score per period start (millis), stored as "start=score". */
    val healthScores: Flow<Map<Long, Int>> = context.gameDataStore.data.map { prefs ->
        prefs[healthScoresKey].orEmpty().mapNotNull(::parseScore).toMap()
    }

    suspend fun saveHealthScore(periodStart: Long, score: Int) {
        context.gameDataStore.edit { prefs ->
            val kept = prefs[healthScoresKey].orEmpty().filterNot { it.startsWith("$periodStart=") }
            prefs[healthScoresKey] = (kept + "$periodStart=$score").toSet()
        }
    }

    val scorecardSeenPeriod: Flow<Long?> = context.gameDataStore.data.map { it[scorecardSeenKey]?.toLongOrNull() }

    suspend fun markScorecardSeen(periodStart: Long) {
        context.gameDataStore.edit { it[scorecardSeenKey] = periodStart.toString() }
    }

    val sadaqahGiven: Flow<Int> = context.gameDataStore.data.map { it[sadaqahGivenKey] ?: 0 }

    suspend fun recordSadaqahGiven() {
        context.gameDataStore.edit { it[sadaqahGivenKey] = (it[sadaqahGivenKey] ?: 0) + 1 }
    }

    val zakahWorkedOut: Flow<Boolean> = context.gameDataStore.data.map { it[zakahWorkedOutKey] ?: false }

    suspend fun markZakahWorkedOut() {
        context.gameDataStore.edit { it[zakahWorkedOutKey] = true }
    }

    /** Settled debts already celebrated; returns true when [count] is higher (a new one to celebrate). */
    suspend fun updateSettledDebts(count: Int): Boolean {
        var isNew = false
        context.gameDataStore.edit { prefs ->
            val seen = prefs[settledDebtsSeenKey]
            isNew = seen != null && count > seen
            prefs[settledDebtsSeenKey] = count
        }
        return isNew
    }

    /** The challenge the user accepted (B5), if any. */
    val challenge: Flow<Challenge?> = context.gameDataStore.data.map { prefs -> decodeChallenge(prefs[challengeKey]) }

    /** The salary period whose suggested challenge the user turned down. */
    val challengeSkippedPeriod: Flow<Long?> = context.gameDataStore.data.map { it[challengeSkippedKey]?.toLongOrNull() }

    suspend fun startChallenge(challenge: Challenge) {
        context.gameDataStore.edit { it[challengeKey] = json.encodeToString(Challenge.serializer(), challenge) }
    }

    suspend fun endChallenge() {
        context.gameDataStore.edit { it.remove(challengeKey) }
    }

    suspend fun skipChallenge(periodStart: Long) {
        context.gameDataStore.edit { it[challengeSkippedKey] = periodStart.toString() }
    }

    private fun decodeChallenge(text: String?): Challenge? {
        if (text.isNullOrBlank()) return null
        return try {
            json.decodeFromString(Challenge.serializer(), text)
        } catch (e: SerializationException) {
            Log.w(TAG, "Saved challenge could not be read", e)
            null
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Saved challenge could not be read", e)
            null
        }
    }

    private fun parseScore(entry: String): Pair<Long, Int>? {
        val parts = entry.split('=')
        if (parts.size != 2) return null
        val start = parts[0].toLongOrNull() ?: return null
        val score = parts[1].toIntOrNull() ?: return null
        return start to score
    }

    private companion object {
        const val TAG = "GamificationPrefs"
    }
}
