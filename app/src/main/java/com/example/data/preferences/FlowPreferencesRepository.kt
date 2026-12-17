package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.FlowConstants
import com.example.domain.FlowLocations
import com.example.domain.FlowLoopAnimation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.flowDataStore: DataStore<Preferences> by preferencesDataStore(name = "flowmodoro_prefs")

data class FlowPreferences(
    val breakRatioDivisor: Int = FlowConstants.DEFAULT_BREAK_RATIO_DIVISOR,
    val dailyGoalMinutes: Int = 120,
    val hapticOnBreakEnd: Boolean = true,
    val soundOnBreakEnd: Boolean = true,
    val selectedCategory: String = "STUDY",
    val selectedSubTag: String = "General",
    val customTags: List<String> = emptyList(),
    val dismissedTags: Set<String> = emptySet(),
    val skipSignIn: Boolean = false,
    val timerAnimation: String = FlowLoopAnimation.AUTO_ID,
    val lastLocation: String = "",
    val savedLocations: List<String> = emptyList(),
    val dismissedLocations: Set<String> = emptySet(),
)

interface FlowPreferencesStorage {
    val preferences: Flow<FlowPreferences>
    suspend fun setBreakRatioDivisor(divisor: Int)
    suspend fun setDailyGoalMinutes(minutes: Int)
    suspend fun setHapticOnBreakEnd(enabled: Boolean)
    suspend fun setSoundOnBreakEnd(enabled: Boolean)
    suspend fun setSelectedCategory(category: String, defaultTag: String)
    suspend fun setSelectedSubTag(subTag: String)
    suspend fun addCustomTag(tag: String)
    suspend fun removeCustomTag(tag: String)
    suspend fun setSkipSignIn(skip: Boolean)
    suspend fun setTimerAnimation(animationId: String)
    suspend fun setLastLocation(location: String)
    suspend fun addSavedLocation(location: String)
    suspend fun removeSavedLocation(location: String)
}

class FlowPreferencesRepository internal constructor(
    private val dataStore: DataStore<Preferences>,
) : FlowPreferencesStorage {

    constructor(context: Context) : this(context.flowDataStore)

    private object Keys {
        val BREAK_RATIO_DIVISOR = intPreferencesKey("break_ratio_divisor")
        val DAILY_GOAL_MINUTES = intPreferencesKey("daily_goal_minutes")
        val HAPTIC_ON_BREAK_END = booleanPreferencesKey("haptic_on_break_end")
        val SOUND_ON_BREAK_END = booleanPreferencesKey("sound_on_break_end")
        val SELECTED_CATEGORY = stringPreferencesKey("selected_category")
        val SELECTED_SUB_TAG = stringPreferencesKey("selected_sub_tag")
        val CUSTOM_TAGS = stringSetPreferencesKey("custom_tags")
        val DISMISSED_TAGS = stringSetPreferencesKey("dismissed_tags")
        val SKIP_SIGN_IN = booleanPreferencesKey("skip_sign_in")
        val TIMER_ANIMATION = stringPreferencesKey("timer_animation")
        val LAST_LOCATION = stringPreferencesKey("last_location")
        val SAVED_LOCATIONS = stringSetPreferencesKey("saved_locations")
        val DISMISSED_LOCATIONS = stringSetPreferencesKey("dismissed_locations")
    }

    override val preferences: Flow<FlowPreferences> = dataStore.data.map { prefs ->
        FlowPreferences(
            breakRatioDivisor = (prefs[Keys.BREAK_RATIO_DIVISOR] ?: FlowConstants.DEFAULT_BREAK_RATIO_DIVISOR)
                .coerceIn(FlowConstants.MIN_BREAK_RATIO_DIVISOR, FlowConstants.MAX_BREAK_RATIO_DIVISOR),
            dailyGoalMinutes = (prefs[Keys.DAILY_GOAL_MINUTES] ?: 120).coerceIn(30, 600),
            hapticOnBreakEnd = prefs[Keys.HAPTIC_ON_BREAK_END] ?: true,
            soundOnBreakEnd = prefs[Keys.SOUND_ON_BREAK_END] ?: true,
            selectedCategory = prefs[Keys.SELECTED_CATEGORY] ?: "STUDY",
            selectedSubTag = prefs[Keys.SELECTED_SUB_TAG] ?: "General",
            customTags = (prefs[Keys.CUSTOM_TAGS] ?: emptySet()).sortedBy { it.lowercase() },
            dismissedTags = prefs[Keys.DISMISSED_TAGS] ?: emptySet(),
            skipSignIn = prefs[Keys.SKIP_SIGN_IN] ?: false,
            timerAnimation = prefs[Keys.TIMER_ANIMATION] ?: FlowLoopAnimation.AUTO_ID,
            lastLocation = prefs[Keys.LAST_LOCATION] ?: "",
            savedLocations = (prefs[Keys.SAVED_LOCATIONS] ?: emptySet()).sortedBy { it.lowercase() },
            dismissedLocations = prefs[Keys.DISMISSED_LOCATIONS] ?: emptySet(),
        )
    }

    override suspend fun setBreakRatioDivisor(divisor: Int) {
        dataStore.edit {
            it[Keys.BREAK_RATIO_DIVISOR] = divisor.coerceIn(
                FlowConstants.MIN_BREAK_RATIO_DIVISOR,
                FlowConstants.MAX_BREAK_RATIO_DIVISOR,
            )
        }
    }

    override suspend fun setDailyGoalMinutes(minutes: Int) {
        dataStore.edit { it[Keys.DAILY_GOAL_MINUTES] = minutes.coerceIn(30, 600) }
    }

    override suspend fun setHapticOnBreakEnd(enabled: Boolean) {
        dataStore.edit { it[Keys.HAPTIC_ON_BREAK_END] = enabled }
    }

    override suspend fun setSoundOnBreakEnd(enabled: Boolean) {
        dataStore.edit { it[Keys.SOUND_ON_BREAK_END] = enabled }
    }

    override suspend fun setSelectedCategory(category: String, defaultTag: String) {
        dataStore.edit {
            it[Keys.SELECTED_CATEGORY] = category
            it[Keys.SELECTED_SUB_TAG] = defaultTag
        }
    }

    override suspend fun setSelectedSubTag(subTag: String) {
        dataStore.edit { it[Keys.SELECTED_SUB_TAG] = subTag }
    }

    override suspend fun addCustomTag(tag: String) {
        val clean = tag.trim().take(24)
        if (clean.isEmpty()) return
        dataStore.edit { prefs ->
            val current = prefs[Keys.CUSTOM_TAGS] ?: emptySet()
            val existingMatch = current.firstOrNull { it.equals(clean, ignoreCase = true) }
            val resolvedTag = existingMatch ?: clean
            if (existingMatch == null) {
                prefs[Keys.CUSTOM_TAGS] = current + resolvedTag
            }
            val dismissed = prefs[Keys.DISMISSED_TAGS] ?: emptySet()
            prefs[Keys.DISMISSED_TAGS] = dismissed.filterNot { it.equals(resolvedTag, ignoreCase = true) }.toSet()
            prefs[Keys.SELECTED_SUB_TAG] = resolvedTag
        }
    }

    override suspend fun removeCustomTag(tag: String) {
        val clean = tag.trim()
        if (clean.isEmpty()) return
        dataStore.edit { prefs ->
            val current = prefs[Keys.CUSTOM_TAGS] ?: emptySet()
            prefs[Keys.CUSTOM_TAGS] = current.filterNot { it.equals(clean, ignoreCase = true) }.toSet()
            val dismissed = prefs[Keys.DISMISSED_TAGS] ?: emptySet()
            prefs[Keys.DISMISSED_TAGS] = dismissed + clean.lowercase()
            if ((prefs[Keys.SELECTED_SUB_TAG] ?: "").equals(clean, ignoreCase = true)) {
                prefs[Keys.SELECTED_SUB_TAG] = "General"
            }
        }
    }

    override suspend fun setSkipSignIn(skip: Boolean) {
        dataStore.edit { it[Keys.SKIP_SIGN_IN] = skip }
    }

    override suspend fun setTimerAnimation(animationId: String) {
        val normalized = FlowLoopAnimation.fromIdOrNull(animationId)?.id ?: FlowLoopAnimation.AUTO_ID
        dataStore.edit { it[Keys.TIMER_ANIMATION] = normalized }
    }

    override suspend fun setLastLocation(location: String) {
        val clean = location.trim().take(FlowLocations.MAX_LOCATION_LENGTH)
        dataStore.edit { prefs ->
            prefs[Keys.LAST_LOCATION] = clean
            if (clean.isNotEmpty()) {
                val defaultMatch = FlowLocations.DEFAULT_LOCATIONS.firstOrNull { it.equals(clean, ignoreCase = true) }
                if (defaultMatch == null) {
                    val current = prefs[Keys.SAVED_LOCATIONS] ?: emptySet()
                    if (current.none { it.equals(clean, ignoreCase = true) }) {
                        prefs[Keys.SAVED_LOCATIONS] = current + clean
                    }
                }
                val dismissed = prefs[Keys.DISMISSED_LOCATIONS] ?: emptySet()
                prefs[Keys.DISMISSED_LOCATIONS] = dismissed.filterNot { it.equals(clean, ignoreCase = true) }.toSet()
            }
        }
    }

    override suspend fun addSavedLocation(location: String) {
        val clean = location.trim().take(FlowLocations.MAX_LOCATION_LENGTH)
        if (clean.isEmpty()) return
        dataStore.edit { prefs ->
            val defaultMatch = FlowLocations.DEFAULT_LOCATIONS.firstOrNull { it.equals(clean, ignoreCase = true) }
            val current = prefs[Keys.SAVED_LOCATIONS] ?: emptySet()
            val resolved = defaultMatch ?: current.firstOrNull { it.equals(clean, ignoreCase = true) } ?: clean
            if (defaultMatch == null && current.none { it.equals(resolved, ignoreCase = true) }) {
                prefs[Keys.SAVED_LOCATIONS] = current + resolved
            }
            val dismissed = prefs[Keys.DISMISSED_LOCATIONS] ?: emptySet()
            prefs[Keys.DISMISSED_LOCATIONS] = dismissed.filterNot { it.equals(resolved, ignoreCase = true) }.toSet()
            prefs[Keys.LAST_LOCATION] = resolved
        }
    }

    override suspend fun removeSavedLocation(location: String) {
        val clean = location.trim()
        if (clean.isEmpty()) return
        dataStore.edit { prefs ->
            val current = prefs[Keys.SAVED_LOCATIONS] ?: emptySet()
            prefs[Keys.SAVED_LOCATIONS] = current.filterNot { it.equals(clean, ignoreCase = true) }.toSet()
            val dismissed = prefs[Keys.DISMISSED_LOCATIONS] ?: emptySet()
            prefs[Keys.DISMISSED_LOCATIONS] = dismissed + clean.lowercase()
            if ((prefs[Keys.LAST_LOCATION] ?: "").equals(clean, ignoreCase = true)) {
                prefs[Keys.LAST_LOCATION] = ""
            }
        }
    }
}
