package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.FlowCategory
import com.example.domain.FlowConstants
import com.example.ui.TimerPhase
import com.example.util.SystemTimeSource
import com.example.util.TimeSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray

private val Context.timerStateDataStore: DataStore<Preferences> by preferencesDataStore(name = "flowmodoro_timer_state")

data class PersistedTimerState(
    val phase: TimerPhase = TimerPhase.IDLE,
    val taskTitle: String = "",
    val categoryRaw: String = FlowCategory.STUDY.raw,
    val subTag: String = "General",
    val breakRatioDivisor: Int = FlowConstants.DEFAULT_BREAK_RATIO_DIVISOR,
    val accumulatedFocusMillis: Long = 0L,
    val activeSegmentStartElapsed: Long = 0L,
    val sessionStartedWallMillis: Long = 0L,
    val sessionEndedWallMillis: Long = 0L,
    val distractionNotes: List<String> = emptyList(),
    val distractionCount: Int = 0,
    val reflectionQuality: Int = 4,
    val reflectionNotes: String = "",
    val reflectionLocation: String = "",
    val continuousFlowStreakSeconds: Long = 0L,
    val suggestLongBreak: Boolean = false,
    val savedRemoteSessionId: String? = null,
    val savedLocalSessionId: Long? = null,
    val breakTotalSeconds: Long = 0L,
    val breakStartElapsed: Long = 0L,
    val breakEndWallMillis: Long = 0L,
    val breakCompletedNotified: Boolean = false,
    val lastUpdatedEpoch: Long = 0L,
)

interface TimerStateStorage {
    val stateFlow: Flow<PersistedTimerState>
    suspend fun readState(): PersistedTimerState
    suspend fun writeState(state: PersistedTimerState)
    suspend fun updateState(transform: (PersistedTimerState) -> PersistedTimerState): PersistedTimerState
    suspend fun clearActiveSession(keepContinuousStreakSeconds: Long = 0L)
}

class TimerStateStore(
    private val context: Context,
    private val timeSource: TimeSource = SystemTimeSource,
) : TimerStateStorage {

    private object Keys {
        val PHASE = stringPreferencesKey("phase")
        val TASK_TITLE = stringPreferencesKey("task_title")
        val CATEGORY_RAW = stringPreferencesKey("category_raw")
        val SUB_TAG = stringPreferencesKey("sub_tag")
        val BREAK_RATIO_DIVISOR = intPreferencesKey("break_ratio_divisor")
        val ACCUMULATED_FOCUS_MILLIS = longPreferencesKey("accumulated_focus_millis")
        val ACTIVE_SEGMENT_START_ELAPSED = longPreferencesKey("active_segment_start_elapsed")
        val SESSION_STARTED_WALL = longPreferencesKey("session_started_wall")
        val SESSION_ENDED_WALL = longPreferencesKey("session_ended_wall")
        val DISTRACTION_NOTES_JSON = stringPreferencesKey("distraction_notes_json")
        val DISTRACTION_COUNT = intPreferencesKey("distraction_count")
        val REFLECTION_QUALITY = intPreferencesKey("reflection_quality")
        val REFLECTION_NOTES = stringPreferencesKey("reflection_notes")
        val REFLECTION_LOCATION = stringPreferencesKey("reflection_location")
        val CONTINUOUS_FLOW_STREAK = longPreferencesKey("continuous_flow_streak")
        val SUGGEST_LONG_BREAK = booleanPreferencesKey("suggest_long_break")
        val SAVED_REMOTE_ID = stringPreferencesKey("saved_remote_id")
        val SAVED_LOCAL_ID = longPreferencesKey("saved_local_id")
        val BREAK_TOTAL_SECONDS = longPreferencesKey("break_total_seconds")
        val BREAK_START_ELAPSED = longPreferencesKey("break_start_elapsed")
        val BREAK_END_WALL_MILLIS = longPreferencesKey("break_end_wall_millis")
        val BREAK_COMPLETED_NOTIFIED = booleanPreferencesKey("break_completed_notified")
        val LAST_UPDATED_EPOCH = longPreferencesKey("last_updated_epoch")
    }

    override val stateFlow: Flow<PersistedTimerState> = context.timerStateDataStore.data.map { prefs ->
        decode(prefs)
    }

    override suspend fun readState(): PersistedTimerState {
        return decode(context.timerStateDataStore.data.first())
    }

    override suspend fun writeState(state: PersistedTimerState) {
        context.timerStateDataStore.edit { prefs ->
            encode(prefs, state)
        }
    }

    override suspend fun updateState(
        transform: (PersistedTimerState) -> PersistedTimerState,
    ): PersistedTimerState {
        var result = PersistedTimerState()
        context.timerStateDataStore.edit { prefs ->
            val current = decode(prefs)
            result = transform(current)
            encode(prefs, result)
        }
        return result
    }

    override suspend fun clearActiveSession(keepContinuousStreakSeconds: Long) {
        updateState { current ->
            PersistedTimerState(
                phase = TimerPhase.IDLE,
                categoryRaw = current.categoryRaw,
                subTag = current.subTag,
                breakRatioDivisor = current.breakRatioDivisor,
                continuousFlowStreakSeconds = keepContinuousStreakSeconds,
                lastUpdatedEpoch = timeSource.currentTimeMillis(),
            )
        }
    }

    private fun decode(prefs: Preferences): PersistedTimerState {
        val phaseName = prefs[Keys.PHASE] ?: TimerPhase.IDLE.name
        val phase = runCatching { TimerPhase.valueOf(phaseName) }.getOrDefault(TimerPhase.IDLE)
        val notesJson = prefs[Keys.DISTRACTION_NOTES_JSON] ?: "[]"
        val notes = decodeNotes(notesJson)
        val remoteId = prefs[Keys.SAVED_REMOTE_ID]?.takeIf { it.isNotBlank() }
        val localId = prefs[Keys.SAVED_LOCAL_ID]?.takeIf { it > 0L }
        return PersistedTimerState(
            phase = phase,
            taskTitle = prefs[Keys.TASK_TITLE] ?: "",
            categoryRaw = prefs[Keys.CATEGORY_RAW] ?: FlowCategory.STUDY.raw,
            subTag = prefs[Keys.SUB_TAG] ?: "General",
            breakRatioDivisor = (prefs[Keys.BREAK_RATIO_DIVISOR] ?: FlowConstants.DEFAULT_BREAK_RATIO_DIVISOR)
                .coerceIn(FlowConstants.MIN_BREAK_RATIO_DIVISOR, FlowConstants.MAX_BREAK_RATIO_DIVISOR),
            accumulatedFocusMillis = (prefs[Keys.ACCUMULATED_FOCUS_MILLIS] ?: 0L).coerceAtLeast(0L),
            activeSegmentStartElapsed = (prefs[Keys.ACTIVE_SEGMENT_START_ELAPSED] ?: 0L).coerceAtLeast(0L),
            sessionStartedWallMillis = (prefs[Keys.SESSION_STARTED_WALL] ?: 0L).coerceAtLeast(0L),
            sessionEndedWallMillis = (prefs[Keys.SESSION_ENDED_WALL] ?: 0L).coerceAtLeast(0L),
            distractionNotes = notes,
            distractionCount = (prefs[Keys.DISTRACTION_COUNT] ?: 0).coerceAtLeast(0),
            reflectionQuality = (prefs[Keys.REFLECTION_QUALITY] ?: 4).coerceIn(1, 5),
            reflectionNotes = prefs[Keys.REFLECTION_NOTES] ?: "",
            reflectionLocation = prefs[Keys.REFLECTION_LOCATION] ?: "",
            continuousFlowStreakSeconds = (prefs[Keys.CONTINUOUS_FLOW_STREAK] ?: 0L).coerceAtLeast(0L),
            suggestLongBreak = prefs[Keys.SUGGEST_LONG_BREAK] ?: false,
            savedRemoteSessionId = remoteId,
            savedLocalSessionId = localId,
            breakTotalSeconds = (prefs[Keys.BREAK_TOTAL_SECONDS] ?: 0L).coerceAtLeast(0L),
            breakStartElapsed = (prefs[Keys.BREAK_START_ELAPSED] ?: 0L).coerceAtLeast(0L),
            breakEndWallMillis = (prefs[Keys.BREAK_END_WALL_MILLIS] ?: 0L).coerceAtLeast(0L),
            breakCompletedNotified = prefs[Keys.BREAK_COMPLETED_NOTIFIED] ?: false,
            lastUpdatedEpoch = prefs[Keys.LAST_UPDATED_EPOCH] ?: 0L,
        )
    }

    private fun encode(prefs: androidx.datastore.preferences.core.MutablePreferences, state: PersistedTimerState) {
        prefs[Keys.PHASE] = state.phase.name
        prefs[Keys.TASK_TITLE] = state.taskTitle
        prefs[Keys.CATEGORY_RAW] = state.categoryRaw
        prefs[Keys.SUB_TAG] = state.subTag
        prefs[Keys.BREAK_RATIO_DIVISOR] = state.breakRatioDivisor.coerceIn(
            FlowConstants.MIN_BREAK_RATIO_DIVISOR,
            FlowConstants.MAX_BREAK_RATIO_DIVISOR,
        )
        prefs[Keys.ACCUMULATED_FOCUS_MILLIS] = state.accumulatedFocusMillis.coerceAtLeast(0L)
        prefs[Keys.ACTIVE_SEGMENT_START_ELAPSED] = state.activeSegmentStartElapsed.coerceAtLeast(0L)
        prefs[Keys.SESSION_STARTED_WALL] = state.sessionStartedWallMillis.coerceAtLeast(0L)
        prefs[Keys.SESSION_ENDED_WALL] = state.sessionEndedWallMillis.coerceAtLeast(0L)
        prefs[Keys.DISTRACTION_NOTES_JSON] = encodeNotes(state.distractionNotes)
        prefs[Keys.DISTRACTION_COUNT] = state.distractionCount.coerceAtLeast(0)
        prefs[Keys.REFLECTION_QUALITY] = state.reflectionQuality.coerceIn(1, 5)
        prefs[Keys.REFLECTION_NOTES] = state.reflectionNotes
        prefs[Keys.REFLECTION_LOCATION] = state.reflectionLocation
        prefs[Keys.CONTINUOUS_FLOW_STREAK] = state.continuousFlowStreakSeconds.coerceAtLeast(0L)
        prefs[Keys.SUGGEST_LONG_BREAK] = state.suggestLongBreak
        prefs[Keys.SAVED_REMOTE_ID] = state.savedRemoteSessionId ?: ""
        prefs[Keys.SAVED_LOCAL_ID] = state.savedLocalSessionId ?: -1L
        prefs[Keys.BREAK_TOTAL_SECONDS] = state.breakTotalSeconds.coerceAtLeast(0L)
        prefs[Keys.BREAK_START_ELAPSED] = state.breakStartElapsed.coerceAtLeast(0L)
        prefs[Keys.BREAK_END_WALL_MILLIS] = state.breakEndWallMillis.coerceAtLeast(0L)
        prefs[Keys.BREAK_COMPLETED_NOTIFIED] = state.breakCompletedNotified
        prefs[Keys.LAST_UPDATED_EPOCH] = state.lastUpdatedEpoch
    }

    private fun encodeNotes(notes: List<String>): String {
        val array = JSONArray()
        notes.forEach { array.put(it) }
        return array.toString()
    }

    private fun decodeNotes(raw: String): List<String> {
        return runCatching {
            val array = JSONArray(raw)
            List(array.length()) { index -> array.optString(index, "") }.filter { it.isNotEmpty() }
        }.getOrDefault(emptyList())
    }
}
