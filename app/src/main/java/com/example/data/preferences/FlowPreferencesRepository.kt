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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.flowDataStore: DataStore<Preferences> by preferencesDataStore(name = "flowmodoro_prefs")

data class FlowPreferences(
    val breakRatioDivisor: Int = 5,
    val dailyGoalMinutes: Int = 120,
    val hapticOnBreakEnd: Boolean = true,
    val soundOnBreakEnd: Boolean = true,
    val selectedCategory: String = "STUDY",
    val selectedSubTag: String = "General",
    val customTags: List<String> = emptyList(),
)

class FlowPreferencesRepository(private val context: Context) {

    private object Keys {
        val BREAK_RATIO_DIVISOR = intPreferencesKey("break_ratio_divisor")
        val DAILY_GOAL_MINUTES = intPreferencesKey("daily_goal_minutes")
        val HAPTIC_ON_BREAK_END = booleanPreferencesKey("haptic_on_break_end")
        val SOUND_ON_BREAK_END = booleanPreferencesKey("sound_on_break_end")
        val SELECTED_CATEGORY = stringPreferencesKey("selected_category")
        val SELECTED_SUB_TAG = stringPreferencesKey("selected_sub_tag")
        val CUSTOM_TAGS = stringSetPreferencesKey("custom_tags")
    }

    val preferences: Flow<FlowPreferences> = context.flowDataStore.data.map { prefs ->
        FlowPreferences(
            breakRatioDivisor = (prefs[Keys.BREAK_RATIO_DIVISOR] ?: 5).coerceIn(3, 8),
            dailyGoalMinutes = (prefs[Keys.DAILY_GOAL_MINUTES] ?: 120).coerceIn(30, 600),
            hapticOnBreakEnd = prefs[Keys.HAPTIC_ON_BREAK_END] ?: true,
            soundOnBreakEnd = prefs[Keys.SOUND_ON_BREAK_END] ?: true,
            selectedCategory = prefs[Keys.SELECTED_CATEGORY] ?: "STUDY",
            selectedSubTag = prefs[Keys.SELECTED_SUB_TAG] ?: "General",
            customTags = (prefs[Keys.CUSTOM_TAGS] ?: emptySet()).sorted(),
        )
    }

    suspend fun setBreakRatioDivisor(divisor: Int) {
        context.flowDataStore.edit { it[Keys.BREAK_RATIO_DIVISOR] = divisor.coerceIn(3, 8) }
    }

    suspend fun setDailyGoalMinutes(minutes: Int) {
        context.flowDataStore.edit { it[Keys.DAILY_GOAL_MINUTES] = minutes.coerceIn(30, 600) }
    }

    suspend fun setHapticOnBreakEnd(enabled: Boolean) {
        context.flowDataStore.edit { it[Keys.HAPTIC_ON_BREAK_END] = enabled }
    }

    suspend fun setSoundOnBreakEnd(enabled: Boolean) {
        context.flowDataStore.edit { it[Keys.SOUND_ON_BREAK_END] = enabled }
    }

    suspend fun setSelectedCategory(category: String, defaultTag: String) {
        context.flowDataStore.edit {
            it[Keys.SELECTED_CATEGORY] = category
            it[Keys.SELECTED_SUB_TAG] = defaultTag
        }
    }

    suspend fun setSelectedSubTag(subTag: String) {
        context.flowDataStore.edit { it[Keys.SELECTED_SUB_TAG] = subTag }
    }

    suspend fun addCustomTag(tag: String) {
        val clean = tag.trim().take(24)
        if (clean.isEmpty()) return
        context.flowDataStore.edit { prefs ->
            val current = prefs[Keys.CUSTOM_TAGS] ?: emptySet()
            prefs[Keys.CUSTOM_TAGS] = current + clean
            prefs[Keys.SELECTED_SUB_TAG] = clean
        }
    }
}
