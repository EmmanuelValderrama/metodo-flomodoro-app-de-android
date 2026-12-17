package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.FlowPreferences
import com.example.data.preferences.FlowPreferencesStorage
import com.example.data.preferences.TimerStateStorage
import com.example.data.repository.SessionRepository
import com.example.domain.FlowCalculator
import com.example.domain.FlowCategory
import com.example.domain.FlowLocations
import com.example.domain.FlowSession
import com.example.domain.FlowStatsSummary
import com.example.domain.HistoryFilter
import com.example.domain.StatsPeriod
import com.example.service.TimerPlatformBridge
import com.example.util.BreakFeedbackNotifier
import com.example.util.SystemTimeSource
import com.example.util.TimeSource
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FlowmodoroViewModel(
    private val sessionRepository: SessionRepository,
    private val preferencesRepository: FlowPreferencesStorage,
    timerStateStore: TimerStateStorage,
    timerBridge: TimerPlatformBridge,
    feedbackPlayer: BreakFeedbackNotifier,
    private val timeSource: TimeSource = SystemTimeSource,
    computationDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {

    private val _statsPeriod = MutableStateFlow(StatsPeriod.WEEK)
    val statsPeriod: StateFlow<StatsPeriod> = _statsPeriod

    private val _historyFilter = MutableStateFlow(HistoryFilter.ALL)
    val historyFilter: StateFlow<HistoryFilter> = _historyFilter

    private val _historySearch = MutableStateFlow("")
    val historySearch: StateFlow<String> = _historySearch

    val preferences: StateFlow<FlowPreferences> = preferencesRepository.preferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = FlowPreferences(),
        )

    val sessionsUiState: StateFlow<UiState<List<FlowSession>>> =
        sessionRepository.sessions
            .map<List<FlowSession>, UiState<List<FlowSession>>> { UiState.Success(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing sessions", error)
                emit(UiState.Error(error.message ?: "Error al leer sesiones"))
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading,
            )

    private val sessionsListFlow = sessionsUiState.map { state ->
        (state as? UiState.Success)?.data ?: emptyList()
    }

    private val defaultTagSet = FlowCategory.entries
        .flatMap { it.defaultTags }
        .map { it.lowercase() }
        .toSet()

    val rememberedCustomTags: StateFlow<List<String>> = combine(
        preferences,
        sessionsListFlow,
    ) { prefs, sessions ->
        val dismissedLower = prefs.dismissedTags.map { it.lowercase() }.toSet()
        val combined = LinkedHashMap<String, String>()
        prefs.customTags.forEach { tag ->
            val clean = tag.trim()
            if (clean.isNotEmpty() && !defaultTagSet.contains(clean.lowercase())) {
                combined.putIfAbsent(clean.lowercase(), clean)
            }
        }
        sessions.forEach { session ->
            val clean = session.subTag.trim()
            val lower = clean.lowercase()
            if (clean.isNotEmpty() && !defaultTagSet.contains(lower) && !dismissedLower.contains(lower)) {
                combined.putIfAbsent(lower, clean)
            }
        }
        combined.values.sortedBy { it.lowercase() }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList(),
    )

    val rememberedLocations: StateFlow<List<String>> = combine(
        preferences,
        sessionsListFlow,
    ) { prefs, sessions ->
        val dismissedLower = prefs.dismissedLocations.map { it.lowercase() }.toSet()
        val combined = LinkedHashMap<String, String>()
        FlowLocations.DEFAULT_LOCATIONS.forEach { preset ->
            if (!dismissedLower.contains(preset.lowercase())) {
                combined.putIfAbsent(preset.lowercase(), preset)
            }
        }
        prefs.savedLocations.forEach { loc ->
            val clean = loc.trim()
            if (clean.isNotEmpty()) {
                combined.putIfAbsent(clean.lowercase(), clean)
            }
        }
        sessions.forEach { session ->
            val clean = session.location.trim()
            val lower = clean.lowercase()
            if (clean.isNotEmpty() && !dismissedLower.contains(lower)) {
                combined.putIfAbsent(lower, clean)
            }
        }
        combined.values.toList()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = FlowLocations.DEFAULT_LOCATIONS,
    )

    val statsSummary: StateFlow<FlowStatsSummary> = combine(
        sessionsListFlow,
        _statsPeriod,
        preferences,
    ) { sessions, period, prefs ->
        FlowCalculator.computeStats(
            allSessions = sessions,
            period = period,
            dailyGoalMinutes = prefs.dailyGoalMinutes,
            breakRatioDivisor = prefs.breakRatioDivisor,
            nowMillis = timeSource.currentTimeMillis(),
        )
    }
        .flowOn(computationDispatcher)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = FlowStatsSummary(),
        )

    val filteredSessions: StateFlow<List<FlowSession>> = combine(
        sessionsListFlow,
        _historyFilter,
        _historySearch,
    ) { sessions, filter, query ->
        val byCat = when (filter) {
            HistoryFilter.ALL -> sessions
            HistoryFilter.STUDY -> sessions.filter { it.category == FlowCategory.STUDY }
            HistoryFilter.WORK -> sessions.filter { it.category == FlowCategory.WORK }
        }
        val q = query.trim().lowercase()
        if (q.isEmpty()) {
            byCat
        } else {
            byCat.filter {
                it.taskTitle.lowercase().contains(q) ||
                    it.subTag.lowercase().contains(q) ||
                    it.location.lowercase().contains(q) ||
                    it.notes.lowercase().contains(q)
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList(),
    )

    private val timerController = FlowTimerController(
        scope = viewModelScope,
        sessionRepository = sessionRepository,
        preferencesRepository = preferencesRepository,
        preferencesFlow = preferences,
        rememberedCustomTagsFlow = rememberedCustomTags,
        timerStateStore = timerStateStore,
        timerBridge = timerBridge,
        feedbackPlayer = feedbackPlayer,
        timeSource = timeSource,
    )

    val timerState: StateFlow<TimerUiState> = timerController.timerState

    init {
        sessionRepository.startSync(viewModelScope)
        timerController.initialize()
    }

    fun updateTaskTitle(title: String) = timerController.updateTaskTitle(title)
    fun selectCategory(category: FlowCategory) = timerController.selectCategory(category)
    fun selectSubTag(tag: String) = timerController.selectSubTag(tag)
    fun addCustomTag(tag: String) = timerController.addCustomTag(tag)
    fun removeCustomTag(tag: String) = timerController.removeCustomTag(tag)
    fun setBreakRatioDivisor(divisor: Int) = timerController.setBreakRatioDivisor(divisor)

    fun setDailyGoalMinutes(minutes: Int) {
        viewModelScope.launch { preferencesRepository.setDailyGoalMinutes(minutes) }
    }

    fun setHapticOnBreakEnd(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setHapticOnBreakEnd(enabled) }
    }

    fun setSoundOnBreakEnd(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setSoundOnBreakEnd(enabled) }
    }

    fun setTimerAnimation(animationId: String) {
        viewModelScope.launch { preferencesRepository.setTimerAnimation(animationId) }
    }

    fun startFlow() = timerController.startFlow()
    fun pauseFlow() = timerController.pauseFlow()
    fun resumeFlow() = timerController.resumeFlow()
    fun logDistraction(note: String) = timerController.logDistraction(note)
    fun finishFlowToReflection() = timerController.finishFlowToReflection()
    fun updateReflectionQuality(quality: Int) = timerController.updateReflectionQuality(quality)
    fun updateReflectionNotes(notes: String) = timerController.updateReflectionNotes(notes)
    fun updateReflectionLocation(location: String) = timerController.updateReflectionLocation(location)
    fun addCustomLocation(location: String) = timerController.addCustomLocation(location)
    fun removeCustomLocation(location: String) = timerController.removeCustomLocation(location)
    fun discardCurrentSession() = timerController.discardCurrentSession()
    fun saveAndStartBreak(overrideBreakSeconds: Long? = null) = timerController.saveAndStartBreak(overrideBreakSeconds)
    fun saveWithoutBreak() = timerController.saveWithoutBreak()
    fun extendBreakTwoMinutes() = timerController.extendBreakTwoMinutes()
    fun finishBreakAndReturnIdle() = timerController.finishBreakAndReturnIdle()

    fun setStatsPeriod(period: StatsPeriod) {
        _statsPeriod.value = period
    }

    fun setHistoryFilter(filter: HistoryFilter) {
        _historyFilter.value = filter
    }

    fun setHistorySearch(query: String) {
        _historySearch.value = query
    }

    fun addManualSession(
        taskTitle: String,
        category: FlowCategory,
        subTag: String,
        focusMinutes: Int,
        breakMinutes: Int,
        focusQuality: Int,
        notes: String,
        location: String = "",
    ) {
        val safeFocusSecs = focusMinutes.coerceIn(1, 480) * 60L
        val safeBreakSecs = breakMinutes.coerceIn(0, 120) * 60L
        val divisor = timerState.value.breakRatioDivisor
        val now = timeSource.currentTimeMillis()
        val cleanLocation = location.trim().take(FlowLocations.MAX_LOCATION_LENGTH)
        val session = FlowSession(
            remoteId = UUID.randomUUID().toString(),
            taskTitle = taskTitle.trim().ifEmpty { "${category.label} · $subTag" },
            category = category,
            subTag = subTag.ifBlank { "General" },
            location = cleanLocation,
            startedAtMillis = now - safeFocusSecs * 1000L,
            endedAtMillis = now,
            focusSeconds = safeFocusSecs,
            earnedBreakSeconds = FlowCalculator.calculateEarnedBreakSeconds(safeFocusSecs, divisor),
            actualBreakSeconds = safeBreakSecs,
            breakRatioDivisor = divisor,
            focusQuality = focusQuality.coerceIn(1, 5),
            distractionCount = 0,
            notes = notes.trim(),
            isManualEntry = true,
        )
        viewModelScope.launch {
            sessionRepository.saveSession(session)
            if (cleanLocation.isNotEmpty()) {
                preferencesRepository.setLastLocation(cleanLocation)
            }
            timerController.showMessage("Sesión manual guardada")
            sessionRepository.syncPending()
        }
    }

    fun deleteSession(session: FlowSession) {
        viewModelScope.launch {
            sessionRepository.deleteSession(session)
            timerController.showMessage("Sesión eliminada")
            sessionRepository.syncPending()
        }
    }

    fun clearSnackbar() = timerController.showMessage(null)

    override fun onCleared() {
        super.onCleared()
        timerController.clear()
    }

    private companion object {
        const val TAG = "FlowmodoroVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
