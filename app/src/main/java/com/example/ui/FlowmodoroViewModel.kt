package com.example.ui

import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.FlowSessionDao
import com.example.data.preferences.FlowPreferences
import com.example.data.preferences.FlowPreferencesRepository
import com.example.data.remote.FirestoreFlowSessionRepository
import com.example.domain.FlowCalculator
import com.example.domain.FlowCategory
import com.example.domain.FlowSession
import com.example.domain.FlowStatsSummary
import com.example.domain.HistoryFilter
import com.example.domain.StatsPeriod
import com.example.domain.toDomain
import com.example.domain.toEntity
import com.example.util.BreakFeedbackPlayer
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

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
    val savedRemoteSessionId: String? = null,
    val savedLocalSessionId: Long? = null,
    val sessionStartedWallMillis: Long = 0L,
    val sessionEndedWallMillis: Long = 0L,
    val snackbarMessage: String? = null,
)

class FlowmodoroViewModel(
    private val currentUserId: String?,
    private val firestoreRepository: FirestoreFlowSessionRepository?,
    private val localDao: FlowSessionDao,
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
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = FlowPreferences(),
        )

    // Observe Firestore only when signed in with Google; otherwise observe local Room DB
    val sessionsUiState: StateFlow<UiState<List<FlowSession>>> =
        if (currentUserId != null && firestoreRepository != null) {
            firestoreRepository.observeSessions(currentUserId)
                .map<List<FlowSession>, UiState<List<FlowSession>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing Firestore sessions", rootError)
                    emit(UiState.Error(rootError.message ?: "Error al sincronizar sesiones"))
                }
        } else {
            localDao.observeAllSessions()
                .map<_, UiState<List<FlowSession>>> { entities ->
                    UiState.Success(entities.map { it.toDomain() })
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w(TAG, "Error observing local sessions", error)
                    emit(UiState.Error(error.message ?: "Error al leer sesiones locales"))
                }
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
        )
    }.stateIn(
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
                    it.notes.lowercase().contains(q)
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList(),
    )

    private var tickerJob: Job? = null
    private var accumulatedFocusMillis: Long = 0L
    private var activeSegmentStartElapsed: Long = 0L
    private var breakStartElapsed: Long = 0L

    init {
        if (currentUserId != null && firestoreRepository != null) {
            viewModelScope.launch {
                firestoreRepository.migrateLocalRoomSessionsIfAny(currentUserId, localDao)
            }
        }
        viewModelScope.launch {
            combine(preferencesRepository.preferences, rememberedCustomTags) { prefs, custom ->
                prefs to custom
            }.collect { (prefs, custom) ->
                _timerState.update { state ->
                    if (state.phase == TimerPhase.IDLE) {
                        val cat = FlowCategory.fromRaw(prefs.selectedCategory)
                        val allAllowed = cat.defaultTags + custom
                        val validTag = allAllowed.firstOrNull { it.equals(prefs.selectedSubTag, ignoreCase = true) }
                            ?: cat.defaultTags.first()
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
        val existing = rememberedCustomTags.value.firstOrNull { it.equals(clean, ignoreCase = true) } ?: clean
        _timerState.update { it.copy(subTag = existing) }
        viewModelScope.launch {
            preferencesRepository.addCustomTag(existing)
        }
    }

    fun removeCustomTag(tag: String) {
        val clean = tag.trim()
        if (clean.isEmpty()) return
        _timerState.update { state ->
            if (state.subTag.equals(clean, ignoreCase = true)) {
                state.copy(subTag = "General")
            } else {
                state
            }
        }
        viewModelScope.launch {
            preferencesRepository.removeCustomTag(clean)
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
                savedRemoteSessionId = null,
                savedLocalSessionId = null,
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
                suggestLongBreak = newContinuous >= 5400L,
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
            val saveResult = persistTimerSession(current, actualBreakSeconds = 0L)
            val savedIds = saveResult.getOrNull()
            breakStartElapsed = SystemClock.elapsedRealtime()
            _timerState.update {
                it.copy(
                    phase = TimerPhase.BREAK,
                    savedRemoteSessionId = savedIds?.first,
                    savedLocalSessionId = savedIds?.second,
                    breakTotalSeconds = targetBreak,
                    breakRemainingSeconds = targetBreak,
                    breakElapsedSeconds = 0L,
                    breakCompletedNotice = false,
                    snackbarMessage = saveResult.exceptionOrNull()?.let { err ->
                        "No se pudo guardar ahora: ${err.localizedMessage ?: "error"}"
                    },
                )
            }
            startBreakTicker()
        }
    }

    fun saveWithoutBreak() {
        val current = _timerState.value
        if (current.phase != TimerPhase.REFLECTION) return
        viewModelScope.launch {
            val result = persistTimerSession(current, actualBreakSeconds = 0L)
            accumulatedFocusMillis = 0L
            val savedMsg = if (currentUserId != null) {
                "Sesión guardada en tu cuenta"
            } else {
                "Sesión guardada en tu dispositivo"
            }
            _timerState.update {
                TimerUiState(
                    category = it.category,
                    subTag = it.subTag,
                    breakRatioDivisor = it.breakRatioDivisor,
                    continuousFlowStreakSeconds = it.continuousFlowStreakSeconds,
                    snackbarMessage = if (result.isSuccess) {
                        savedMsg
                    } else {
                        "Error al guardar: ${result.exceptionOrNull()?.localizedMessage ?: "intenta de nuevo"}"
                    },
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
        val savedRemoteId = current.savedRemoteSessionId
        val savedLocalId = current.savedLocalSessionId
        viewModelScope.launch {
            if (currentUserId != null && firestoreRepository != null && !savedRemoteId.isNullOrBlank()) {
                firestoreRepository.updateActualBreak(currentUserId, savedRemoteId, elapsedBreak)
            } else if (savedLocalId != null) {
                localDao.updateActualBreak(savedLocalId, elapsedBreak)
            }
            val resetStreak = elapsedBreak >= 900L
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
            if (currentUserId != null && firestoreRepository != null) {
                val res = firestoreRepository.saveSession(currentUserId, session)
                _timerState.update {
                    it.copy(
                        snackbarMessage = if (res.isSuccess) {
                            "Sesión manual guardada"
                        } else {
                            "No se pudo guardar: ${res.exceptionOrNull()?.localizedMessage ?: "error"}"
                        },
                    )
                }
            } else {
                localDao.insertSession(session.toEntity())
                _timerState.update { it.copy(snackbarMessage = "Sesión manual guardada en local") }
            }
        }
    }

    fun deleteSession(session: FlowSession) {
        viewModelScope.launch {
            if (currentUserId != null && firestoreRepository != null) {
                if (session.remoteId.isBlank()) return@launch
                val res = firestoreRepository.deleteSession(currentUserId, session.remoteId)
                _timerState.update {
                    it.copy(
                        snackbarMessage = if (res.isSuccess) {
                            "Sesión eliminada"
                        } else {
                            "No se pudo eliminar: ${res.exceptionOrNull()?.localizedMessage ?: "error"}"
                        },
                    )
                }
            } else {
                localDao.deleteSessionById(session.id)
                _timerState.update { it.copy(snackbarMessage = "Sesión eliminada") }
            }
        }
    }

    fun clearSnackbar() {
        _timerState.update { it.copy(snackbarMessage = null) }
    }

    private suspend fun persistTimerSession(
        state: TimerUiState,
        actualBreakSeconds: Long,
    ): Result<Pair<String?, Long?>> {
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
        return if (currentUserId != null && firestoreRepository != null) {
            firestoreRepository.saveSession(currentUserId, session).map { remoteId ->
                remoteId to null
            }
        } else {
            runCatching {
                val localId = localDao.insertSession(session.toEntity())
                null to localId
            }
        }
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
                    val savedRemoteId = current.savedRemoteSessionId
                    val savedLocalId = current.savedLocalSessionId
                    if (currentUserId != null && firestoreRepository != null && !savedRemoteId.isNullOrBlank()) {
                        firestoreRepository.updateActualBreak(currentUserId, savedRemoteId, elapsedBreak)
                    } else if (savedLocalId != null) {
                        localDao.updateActualBreak(savedLocalId, elapsedBreak)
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

    private companion object {
        const val TAG = "FlowmodoroVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
