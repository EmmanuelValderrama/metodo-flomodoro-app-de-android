package com.example.ui

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.FlowPreferences
import com.example.data.preferences.FlowPreferencesRepository
import com.example.data.repository.FlowSessionRepository
import com.example.domain.FlowCalculator
import com.example.domain.FlowCategory
import com.example.domain.FlowSession
import com.example.domain.FlowStatsSummary
import com.example.domain.HistoryFilter
import com.example.domain.StatsPeriod
import com.example.util.BreakFeedbackPlayer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class TimerPhase {
    IDLE,
    FLOWING,
    PAUSED,
    REFLECTION,
    BREAK,
}

data class TimerUiState(
    val phase: TimerPhase = TimerPhase.IDLE,
    val taskTitle: String = "",
    val category: FlowCategory = FlowCategory.STUDY,
    val subTag: String = "General",
    val breakRatioDivisor: Int = 5,
    val elapsedFocusSeconds: Long = 0L,
    val earnedBreakSeconds: Long = 0L,
    val breakRemainingSeconds: Long = 0L,
    val breakTotalSeconds: Long = 0L,
    val breakElapsedSeconds: Long = 0L,
    val breakCompletedNotice: Boolean = false,
    val distractionNotes: List<String> = emptyList(),
    val distractionCount: Int = 0,
    val reflectionQuality: Int = 4,
    val reflectionNotes: String = "",
    val continuousFlowStreakSeconds: Long = 0L,
    val suggestLongBreak: Boolean = false,
    val savedSessionId: Long? = null,
    val sessionStartedWallMillis: Long = 0L,
    val sessionEndedWallMillis: Long = 0L,
    val snackbarMessage: String? = null,
)

class FlowmodoroViewModel(
    private val sessionRepository: FlowSessionRepository,
    private val preferencesRepository: FlowPreferencesRepository,
    private val feedbackPlayer: BreakFeedbackPlayer,
) : ViewModel() {

    private val _timerState = MutableStateFlow(TimerUiState())
    val timerState: StateFlow<TimerUiState> = _timerState.asStateFlow()

    private val _statsPeriod = MutableStateFlow(StatsPeriod.WEEK)
    val statsPeriod: StateFlow<StatsPeriod> = _statsPeriod.asStateFlow()

    private val _historyFilter = MutableStateFlow(HistoryFilter.ALL)
    val historyFilter: StateFlow<HistoryFilter> = _historyFilter.asStateFlow()

    private val _historySearch = MutableStateFlow("")
    val historySearch: StateFlow<String> = _historySearch.asStateFlow()

    val preferences: StateFlow<FlowPreferences> = preferencesRepository.preferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = FlowPreferences(),
        )

    val allSessions: StateFlow<List<FlowSession>> = sessionRepository.sessions
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList(),
        )

    val statsSummary: StateFlow<FlowStatsSummary> = combine(
        sessionRepository.sessions,
        _statsPeriod,
    ) { sessions, period ->
        FlowCalculator.computeStats(sessions, period)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = FlowStatsSummary(),
    )

    val filteredSessions: StateFlow<List<FlowSession>> = combine(
        sessionRepository.sessions,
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
                    it.notes.lowercase().contains(q)
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList(),
    )

    private var tickerJob: Job? = null
    private var accumulatedFocusMillis: Long = 0L
    private var activeSegmentStartElapsed: Long = 0L
    private var breakStartElapsed: Long = 0L

    init {
        viewModelScope.launch {
            preferencesRepository.preferences.collect { prefs ->
                _timerState.update { state ->
                    if (state.phase == TimerPhase.IDLE) {
                        val cat = FlowCategory.fromRaw(prefs.selectedCategory)
                        val allAllowed = cat.defaultTags + prefs.customTags
                        val validTag = if (allAllowed.contains(prefs.selectedSubTag)) {
                            prefs.selectedSubTag
                        } else {
                            cat.defaultTags.first()
                        }
                        state.copy(
                            category = cat,
                            subTag = validTag,
                            breakRatioDivisor = prefs.breakRatioDivisor,
                        )
                    } else {
                        state.copy(breakRatioDivisor = prefs.breakRatioDivisor)
                    }
                }
            }
        }
    }

    fun updateTaskTitle(title: String) {
        _timerState.update { it.copy(taskTitle = title.take(80)) }
    }

    fun selectCategory(category: FlowCategory) {
        val currentState = _timerState.value
        if (currentState.phase != TimerPhase.IDLE && currentState.phase != TimerPhase.FLOWING && currentState.phase != TimerPhase.PAUSED) return
        val defaultTag = category.defaultTags.first()
        _timerState.update {
            it.copy(category = category, subTag = defaultTag)
        }
        viewModelScope.launch {
            preferencesRepository.setSelectedCategory(category.raw, defaultTag)
        }
    }

    fun selectSubTag(tag: String) {
        _timerState.update { it.copy(subTag = tag) }
        viewModelScope.launch {
            preferencesRepository.setSelectedSubTag(tag)
        }
    }

    fun addCustomTag(tag: String) {
        val clean = tag.trim().take(24)
        if (clean.isEmpty()) return
        _timerState.update { it.copy(subTag = clean) }
        viewModelScope.launch {
            preferencesRepository.addCustomTag(clean)
        }
    }

    fun setBreakRatioDivisor(divisor: Int) {
        val safe = divisor.coerceIn(3, 8)
        _timerState.update { state ->
            val updatedBreak = FlowCalculator.calculateEarnedBreakSeconds(state.elapsedFocusSeconds, safe)
            state.copy(
                breakRatioDivisor = safe,
                earnedBreakSeconds = if (state.elapsedFocusSeconds > 0L) updatedBreak else 0L,
            )
        }
        viewModelScope.launch {
            preferencesRepository.setBreakRatioDivisor(safe)
        }
    }

    fun setDailyGoalMinutes(minutes: Int) {
        viewModelScope.launch {
            preferencesRepository.setDailyGoalMinutes(minutes)
        }
    }

    fun setHapticOnBreakEnd(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setHapticOnBreakEnd(enabled)
        }
    }

    fun setSoundOnBreakEnd(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setSoundOnBreakEnd(enabled)
        }
    }

    fun startFlow() {
        val current = _timerState.value
        if (current.phase != TimerPhase.IDLE) return
        accumulatedFocusMillis = 0L
        activeSegmentStartElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        _timerState.update {
            it.copy(
                phase = TimerPhase.FLOWING,
                elapsedFocusSeconds = 0L,
                earnedBreakSeconds = 0L,
                distractionNotes = emptyList(),
                distractionCount = 0,
                reflectionQuality = 4,
                reflectionNotes = "",
                savedSessionId = null,
                breakCompletedNotice = false,
                sessionStartedWallMillis = nowWall,
            )
        }
        startFocusTicker()
    }

    fun pauseFlow() {
        val current = _timerState.value
        if (current.phase != TimerPhase.FLOWING) return
        tickerJob?.cancel()
        accumulatedFocusMillis += (SystemClock.elapsedRealtime() - activeSegmentStartElapsed).coerceAtLeast(0L)
        val secs = accumulatedFocusMillis / 1000L
        _timerState.update {
            it.copy(
                phase = TimerPhase.PAUSED,
                elapsedFocusSeconds = secs,
                earnedBreakSeconds = FlowCalculator.calculateEarnedBreakSeconds(secs, it.breakRatioDivisor),
            )
        }
    }

    fun resumeFlow() {
        val current = _timerState.value
        if (current.phase != TimerPhase.PAUSED) return
        activeSegmentStartElapsed = SystemClock.elapsedRealtime()
        _timerState.update { it.copy(phase = TimerPhase.FLOWING) }
        startFocusTicker()
    }

    fun logDistraction(note: String) {
        val trimmed = note.trim()
        _timerState.update { state ->
            val updatedList = if (trimmed.isNotEmpty()) state.distractionNotes + trimmed else state.distractionNotes
            state.copy(
                distractionCount = state.distractionCount + 1,
                distractionNotes = updatedList,
            )
        }
    }

    fun finishFlowToReflection() {
        val current = _timerState.value
        if (current.phase != TimerPhase.FLOWING && current.phase != TimerPhase.PAUSED) return
        tickerJob?.cancel()
        if (current.phase == TimerPhase.FLOWING) {
            accumulatedFocusMillis += (SystemClock.elapsedRealtime() - activeSegmentStartElapsed).coerceAtLeast(0L)
        }
        val focusSeconds = (accumulatedFocusMillis / 1000L).coerceAtLeast(1L)
        val earnedBreak = FlowCalculator.calculateEarnedBreakSeconds(focusSeconds, current.breakRatioDivisor)
        val newContinuous = current.continuousFlowStreakSeconds + focusSeconds
        val combinedNotes = buildString {
            if (current.distractionNotes.isNotEmpty()) {
                append("Distracciones anotadas:\n")
                current.distractionNotes.forEach { append("• ").append(it).append("\n") }
            }
        }.trim()

        _timerState.update {
            it.copy(
                phase = TimerPhase.REFLECTION,
                elapsedFocusSeconds = focusSeconds,
                earnedBreakSeconds = earnedBreak,
                reflectionNotes = combinedNotes,
                continuousFlowStreakSeconds = newContinuous,
                suggestLongBreak = newContinuous >= 5400L, // 90+ min accumulated without long break
                sessionEndedWallMillis = System.currentTimeMillis(),
            )
        }
    }

    fun updateReflectionQuality(quality: Int) {
        _timerState.update { it.copy(reflectionQuality = quality.coerceIn(1, 5)) }
    }

    fun updateReflectionNotes(notes: String) {
        _timerState.update { it.copy(reflectionNotes = notes.take(300)) }
    }

    fun discardCurrentSession() {
        tickerJob?.cancel()
        accumulatedFocusMillis = 0L
        _timerState.update {
            TimerUiState(
                category = it.category,
                subTag = it.subTag,
                breakRatioDivisor = it.breakRatioDivisor,
                continuousFlowStreakSeconds = it.continuousFlowStreakSeconds,
                snackbarMessage = "Bloque descartado",
            )
        }
    }

    fun saveAndStartBreak(overrideBreakSeconds: Long? = null) {
        val current = _timerState.value
        if (current.phase != TimerPhase.REFLECTION) return
        val targetBreak = (overrideBreakSeconds ?: current.earnedBreakSeconds).coerceAtLeast(30L)
        viewModelScope.launch {
            val savedId = persistTimerSession(current, actualBreakSeconds = 0L)
            breakStartElapsed = SystemClock.elapsedRealtime()
            _timerState.update {
                it.copy(
                    phase = TimerPhase.BREAK,
                    savedSessionId = savedId,
                    breakTotalSeconds = targetBreak,
                    breakRemainingSeconds = targetBreak,
                    breakElapsedSeconds = 0L,
                    breakCompletedNotice = false,
                )
            }
            startBreakTicker()
        }
    }

    fun saveWithoutBreak() {
        val current = _timerState.value
        if (current.phase != TimerPhase.REFLECTION) return
        viewModelScope.launch {
            persistTimerSession(current, actualBreakSeconds = 0L)
            accumulatedFocusMillis = 0L
            _timerState.update {
                TimerUiState(
                    category = it.category,
                    subTag = it.subTag,
                    breakRatioDivisor = it.breakRatioDivisor,
                    continuousFlowStreakSeconds = it.continuousFlowStreakSeconds,
                    snackbarMessage = "Sesión guardada en tus estadísticas locales",
                )
            }
        }
    }

    fun extendBreakTwoMinutes() {
        val current = _timerState.value
        if (current.phase != TimerPhase.BREAK) return
        _timerState.update {
            it.copy(
                breakTotalSeconds = it.breakTotalSeconds + 120L,
                breakRemainingSeconds = it.breakRemainingSeconds + 120L,
                breakCompletedNotice = false,
            )
        }
        if (tickerJob?.isActive != true) {
            startBreakTicker()
        }
    }

    fun finishBreakAndReturnIdle() {
        val current = _timerState.value
        if (current.phase != TimerPhase.BREAK) return
        tickerJob?.cancel()
        val elapsedBreak = ((SystemClock.elapsedRealtime() - breakStartElapsed) / 1000L)
            .coerceAtLeast(current.breakElapsedSeconds)
        val savedId = current.savedSessionId
        viewModelScope.launch {
            if (savedId != null) {
                updateActualBreakOnSavedSession(current, savedId, elapsedBreak)
            }
            val resetStreak = elapsedBreak >= 900L // 15+ min restorative break resets fatigue streak
            accumulatedFocusMillis = 0L
            _timerState.update {
                TimerUiState(
                    category = it.category,
                    subTag = it.subTag,
                    breakRatioDivisor = it.breakRatioDivisor,
                    continuousFlowStreakSeconds = if (resetStreak) 0L else it.continuousFlowStreakSeconds,
                    snackbarMessage = "Descanso registrado. ¡Listo para el siguiente flujo!",
                )
            }
        }
    }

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
    ) {
        val safeFocusSecs = (focusMinutes.coerceIn(1, 480) * 60L)
        val safeBreakSecs = (breakMinutes.coerceIn(0, 120) * 60L)
        val divisor = _timerState.value.breakRatioDivisor
        val now = System.currentTimeMillis()
        val session = FlowSession(
            taskTitle = taskTitle.trim().ifEmpty { "${category.label} · $subTag" },
            category = category,
            subTag = subTag.ifBlank { "General" },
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
            _timerState.update { it.copy(snackbarMessage = "Sesión manual guardada") }
        }
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch {
            sessionRepository.deleteSession(sessionId)
            _timerState.update { it.copy(snackbarMessage = "Sesión eliminada") }
        }
    }

    fun clearSnackbar() {
        _timerState.update { it.copy(snackbarMessage = null) }
    }

    private suspend fun persistTimerSession(state: TimerUiState, actualBreakSeconds: Long): Long {
        val title = state.taskTitle.trim().ifEmpty { "${state.category.label} · ${state.subTag}" }
        val session = FlowSession(
            taskTitle = title,
            category = state.category,
            subTag = state.subTag,
            startedAtMillis = state.sessionStartedWallMillis,
            endedAtMillis = state.sessionEndedWallMillis,
            focusSeconds = state.elapsedFocusSeconds,
            earnedBreakSeconds = state.earnedBreakSeconds,
            actualBreakSeconds = actualBreakSeconds,
            breakRatioDivisor = state.breakRatioDivisor,
            focusQuality = state.reflectionQuality,
            distractionCount = state.distractionCount,
            notes = state.reflectionNotes.trim(),
            isManualEntry = false,
        )
        return sessionRepository.saveSession(session)
    }

    private suspend fun updateActualBreakOnSavedSession(
        state: TimerUiState,
        savedId: Long,
        actualBreakSeconds: Long,
    ) {
        val title = state.taskTitle.trim().ifEmpty { "${state.category.label} · ${state.subTag}" }
        sessionRepository.updateSession(
            FlowSession(
                id = savedId,
                taskTitle = title,
                category = state.category,
                subTag = state.subTag,
                startedAtMillis = state.sessionStartedWallMillis,
                endedAtMillis = state.sessionEndedWallMillis,
                focusSeconds = state.elapsedFocusSeconds,
                earnedBreakSeconds = state.earnedBreakSeconds,
                actualBreakSeconds = actualBreakSeconds,
                breakRatioDivisor = state.breakRatioDivisor,
                focusQuality = state.reflectionQuality,
                distractionCount = state.distractionCount,
                notes = state.reflectionNotes.trim(),
                isManualEntry = false,
            ),
        )
    }

    private fun startFocusTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (isActive) {
                val totalMillis = accumulatedFocusMillis +
                    (SystemClock.elapsedRealtime() - activeSegmentStartElapsed).coerceAtLeast(0L)
                val secs = totalMillis / 1000L
                _timerState.update { state ->
                    state.copy(
                        elapsedFocusSeconds = secs,
                        earnedBreakSeconds = FlowCalculator.calculateEarnedBreakSeconds(secs, state.breakRatioDivisor),
                    )
                }
                delay(250L)
            }
        }
    }

    private fun startBreakTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (isActive) {
                val elapsedBreak = ((SystemClock.elapsedRealtime() - breakStartElapsed) / 1000L).coerceAtLeast(0L)
                val current = _timerState.value
                val remaining = (current.breakTotalSeconds - elapsedBreak).coerceAtLeast(0L)
                val justCompleted = remaining == 0L && !current.breakCompletedNotice
                _timerState.update {
                    it.copy(
                        breakElapsedSeconds = elapsedBreak,
                        breakRemainingSeconds = remaining,
                        breakCompletedNotice = it.breakCompletedNotice || remaining == 0L,
                    )
                }
                if (justCompleted) {
                    val prefs = preferences.value
                    feedbackPlayer.playBreakFinishedFeedback(
                        enableHaptic = prefs.hapticOnBreakEnd,
                        enableSound = prefs.soundOnBreakEnd,
                    )
                    val savedId = current.savedSessionId
                    if (savedId != null) {
                        updateActualBreakOnSavedSession(current, savedId, elapsedBreak)
                    }
                    break
                }
                delay(250L)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        tickerJob?.cancel()
    }
}
