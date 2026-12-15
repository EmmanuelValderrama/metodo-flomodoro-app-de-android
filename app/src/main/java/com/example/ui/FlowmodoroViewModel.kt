package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.FlowSessionDao
import com.example.data.local.SyncStatus
import com.example.data.preferences.FlowPreferences
import com.example.data.preferences.FlowPreferencesStorage
import com.example.data.preferences.PersistedTimerState
import com.example.data.preferences.TimerStateStorage
import com.example.data.remote.RemoteFlowSessionSync
import com.example.domain.FlowCalculator
import com.example.domain.FlowCategory
import com.example.domain.FlowSession
import com.example.domain.FlowStatsSummary
import com.example.domain.HistoryFilter
import com.example.domain.StatsPeriod
import com.example.domain.toDomain
import com.example.domain.toEntity
import com.example.service.TimerCalculations
import com.example.service.TimerPlatformBridge
import com.example.util.BreakFeedbackNotifier
import com.example.util.SystemTimeSource
import com.example.util.TimeSource
import com.google.firebase.firestore.FirebaseFirestoreException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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
    val isSavingSession: Boolean = false,
    val snackbarMessage: String? = null,
)

class FlowmodoroViewModel(
    private val currentUserId: String?,
    private val firestoreRepository: RemoteFlowSessionSync?,
    private val localDao: FlowSessionDao,
    private val preferencesRepository: FlowPreferencesStorage,
    private val timerStateStore: TimerStateStorage,
    private val timerBridge: TimerPlatformBridge,
    private val feedbackPlayer: BreakFeedbackNotifier,
    private val timeSource: TimeSource = SystemTimeSource,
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

    // Room is always the single local source of truth so UI and stats work instantly offline
    val sessionsUiState: StateFlow<UiState<List<FlowSession>>> =
        localDao.observeActiveSessionsForUser(currentUserId ?: "")
            .map<_, UiState<List<FlowSession>>> { entities ->
                UiState.Success(entities.map { it.toDomain() })
            }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing local sessions", error)
                emit(UiState.Error(error.message ?: "Error al leer sesiones locales"))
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
            nowMillis = timeSource.currentTimeMillis(),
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
    private val storeMutex = Mutex()
    @Volatile
    private var currentPersisted: PersistedTimerState = PersistedTimerState()
    @Volatile
    private var restoredInitialState = false

    init {
        if (currentUserId != null && firestoreRepository != null) {
            triggerBackgroundSync()
            viewModelScope.launch {
                firestoreRepository.observeRemoteSnapshots(currentUserId)
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        Log.w(TAG, "Error observing Firestore snapshots", firestoreError ?: error)
                    }
                    .collect { snapshot ->
                        firestoreRepository.reconcileRemoteSnapshot(currentUserId, snapshot, localDao)
                    }
            }
        }

        // 1. Recover persisted timer state across process death
        viewModelScope.launch {
            val persisted = timerStateStore.readState()
            applyPersistedSnapshot(persisted, isInitialRecovery = true)
            restoredInitialState = true

            // 2. Listen for external state updates (e.g. notification actions or alarm receiver)
            timerStateStore.stateFlow.drop(1).collect { incoming ->
                if (incoming != currentPersisted) {
                    applyPersistedSnapshot(incoming, isInitialRecovery = false)
                }
            }
        }

        // 3. Sync user preferences
        viewModelScope.launch {
            combine(preferencesRepository.preferences, rememberedCustomTags) { prefs, custom ->
                prefs to custom
            }.collect { (prefs, custom) ->
                if (!restoredInitialState) {
                    val persisted = timerStateStore.readState()
                    if (persisted.phase != TimerPhase.IDLE) {
                        return@collect
                    }
                }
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

    private suspend fun applyPersistedSnapshot(
        persisted: PersistedTimerState,
        isInitialRecovery: Boolean,
    ) {
        currentPersisted = persisted
        val focusSecs = TimerCalculations.computeElapsedFocusSeconds(persisted, timeSource)
        val earnedBreak = FlowCalculator.calculateEarnedBreakSeconds(focusSecs, persisted.breakRatioDivisor)
        val breakElapsed = TimerCalculations.computeBreakElapsedSeconds(persisted, timeSource)
        val breakRemaining = TimerCalculations.computeBreakRemainingSeconds(persisted, timeSource)

        _timerState.update { prev ->
            TimerUiState(
                phase = persisted.phase,
                taskTitle = persisted.taskTitle,
                category = FlowCategory.fromRaw(persisted.categoryRaw),
                subTag = persisted.subTag.ifBlank { "General" },
                breakRatioDivisor = persisted.breakRatioDivisor,
                elapsedFocusSeconds = focusSecs,
                earnedBreakSeconds = earnedBreak,
                breakRemainingSeconds = breakRemaining,
                breakTotalSeconds = persisted.breakTotalSeconds,
                breakElapsedSeconds = breakElapsed,
                breakCompletedNotice = persisted.phase == TimerPhase.BREAK && breakRemaining == 0L,
                distractionNotes = persisted.distractionNotes,
                distractionCount = persisted.distractionCount,
                reflectionQuality = persisted.reflectionQuality,
                reflectionNotes = persisted.reflectionNotes,
                continuousFlowStreakSeconds = persisted.continuousFlowStreakSeconds,
                suggestLongBreak = persisted.suggestLongBreak,
                savedRemoteSessionId = persisted.savedRemoteSessionId,
                savedLocalSessionId = persisted.savedLocalSessionId,
                sessionStartedWallMillis = persisted.sessionStartedWallMillis,
                sessionEndedWallMillis = persisted.sessionEndedWallMillis,
                snackbarMessage = if (isInitialRecovery && persisted.phase != TimerPhase.IDLE) {
                    "Sesión en curso recuperada"
                } else {
                    prev.snackbarMessage
                },
            )
        }

        when (persisted.phase) {
            TimerPhase.FLOWING -> {
                startFocusTicker()
                timerBridge.syncForegroundTimer()
            }
            TimerPhase.PAUSED -> {
                tickerJob?.cancel()
                timerBridge.syncForegroundTimer()
            }
            TimerPhase.BREAK -> {
                if (breakRemaining > 0L) {
                    startBreakTicker()
                    timerBridge.scheduleBreakAlarm(breakRemaining)
                    timerBridge.syncForegroundTimer()
                } else {
                    tickerJob?.cancel()
                    if (!persisted.breakCompletedNotified) {
                        val updated = persistSnapshot {
                            it.copy(
                                breakCompletedNotified = true,
                                lastUpdatedEpoch = timeSource.currentTimeMillis(),
                            )
                        }
                        currentPersisted = updated
                        val prefs = preferences.value
                        feedbackPlayer.playBreakFinishedFeedback(
                            enableHaptic = prefs.hapticOnBreakEnd,
                            enableSound = prefs.soundOnBreakEnd,
                        )
                        updateSavedSessionBreak(updated, breakElapsed)
                    }
                    timerBridge.syncForegroundTimer()
                }
            }
            TimerPhase.REFLECTION, TimerPhase.IDLE -> {
                tickerJob?.cancel()
                timerBridge.stopForegroundTimer()
            }
        }
    }

    private suspend fun persistSnapshot(
        transform: (PersistedTimerState) -> PersistedTimerState,
    ): PersistedTimerState {
        return storeMutex.withLock {
            val next = transform(currentPersisted)
            currentPersisted = next
            timerStateStore.writeState(next)
            next
        }
    }

    fun updateTaskTitle(title: String) {
        val safeTitle = title.take(80)
        _timerState.update { it.copy(taskTitle = safeTitle) }
        viewModelScope.launch {
            persistSnapshot {
                it.copy(taskTitle = safeTitle, lastUpdatedEpoch = timeSource.currentTimeMillis())
            }
            if (_timerState.value.phase == TimerPhase.FLOWING || _timerState.value.phase == TimerPhase.PAUSED) {
                timerBridge.syncForegroundTimer()
            }
        }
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
            persistSnapshot {
                it.copy(
                    categoryRaw = category.raw,
                    subTag = defaultTag,
                    lastUpdatedEpoch = timeSource.currentTimeMillis(),
                )
            }
            if (currentState.phase == TimerPhase.FLOWING || currentState.phase == TimerPhase.PAUSED) {
                timerBridge.syncForegroundTimer()
            }
        }
    }

    fun selectSubTag(tag: String) {
        _timerState.update { it.copy(subTag = tag) }
        viewModelScope.launch {
            preferencesRepository.setSelectedSubTag(tag)
            persistSnapshot {
                it.copy(subTag = tag, lastUpdatedEpoch = timeSource.currentTimeMillis())
            }
            val phase = _timerState.value.phase
            if (phase == TimerPhase.FLOWING || phase == TimerPhase.PAUSED) {
                timerBridge.syncForegroundTimer()
            }
        }
    }

    fun addCustomTag(tag: String) {
        val clean = tag.trim().take(24)
        if (clean.isEmpty()) return
        val existing = rememberedCustomTags.value.firstOrNull { it.equals(clean, ignoreCase = true) } ?: clean
        _timerState.update { it.copy(subTag = existing) }
        viewModelScope.launch {
            preferencesRepository.addCustomTag(existing)
            persistSnapshot {
                it.copy(subTag = existing, lastUpdatedEpoch = timeSource.currentTimeMillis())
            }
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
            if (currentPersisted.subTag.equals(clean, ignoreCase = true)) {
                persistSnapshot {
                    it.copy(subTag = "General", lastUpdatedEpoch = timeSource.currentTimeMillis())
                }
            }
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
            persistSnapshot {
                it.copy(breakRatioDivisor = safe, lastUpdatedEpoch = timeSource.currentTimeMillis())
            }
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
        val nowElapsed = timeSource.elapsedRealtime()
        val nowWall = timeSource.currentTimeMillis()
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
        viewModelScope.launch {
            persistSnapshot { prev ->
                PersistedTimerState(
                    phase = TimerPhase.FLOWING,
                    taskTitle = current.taskTitle,
                    categoryRaw = current.category.raw,
                    subTag = current.subTag,
                    breakRatioDivisor = current.breakRatioDivisor,
                    accumulatedFocusMillis = 0L,
                    activeSegmentStartElapsed = nowElapsed,
                    sessionStartedWallMillis = nowWall,
                    continuousFlowStreakSeconds = prev.continuousFlowStreakSeconds,
                    lastUpdatedEpoch = nowWall,
                )
            }
            timerBridge.cancelBreakCompletedNotification()
            timerBridge.syncForegroundTimer()
        }
        startFocusTicker()
    }

    fun pauseFlow() {
        val current = _timerState.value
        if (current.phase != TimerPhase.FLOWING) return
        tickerJob?.cancel()
        val nowElapsed = timeSource.elapsedRealtime()
        val nowWall = timeSource.currentTimeMillis()
        val totalFocusMillis = TimerCalculations.computeElapsedFocusMillis(currentPersisted, timeSource)
        val secs = totalFocusMillis / 1000L
        _timerState.update {
            it.copy(
                phase = TimerPhase.PAUSED,
                elapsedFocusSeconds = secs,
                earnedBreakSeconds = FlowCalculator.calculateEarnedBreakSeconds(secs, it.breakRatioDivisor),
            )
        }
        viewModelScope.launch {
            persistSnapshot { prev ->
                prev.copy(
                    phase = TimerPhase.PAUSED,
                    accumulatedFocusMillis = totalFocusMillis,
                    activeSegmentStartElapsed = nowElapsed,
                    lastUpdatedEpoch = nowWall,
                )
            }
            timerBridge.syncForegroundTimer()
        }
    }

    fun resumeFlow() {
        val current = _timerState.value
        if (current.phase != TimerPhase.PAUSED) return
        val nowElapsed = timeSource.elapsedRealtime()
        val nowWall = timeSource.currentTimeMillis()
        _timerState.update { it.copy(phase = TimerPhase.FLOWING) }
        viewModelScope.launch {
            persistSnapshot { prev ->
                prev.copy(
                    phase = TimerPhase.FLOWING,
                    activeSegmentStartElapsed = nowElapsed,
                    lastUpdatedEpoch = nowWall,
                )
            }
            timerBridge.syncForegroundTimer()
        }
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
        viewModelScope.launch {
            persistSnapshot { prev ->
                val updatedList = if (trimmed.isNotEmpty()) prev.distractionNotes + trimmed else prev.distractionNotes
                prev.copy(
                    distractionCount = prev.distractionCount + 1,
                    distractionNotes = updatedList,
                    lastUpdatedEpoch = timeSource.currentTimeMillis(),
                )
            }
        }
    }

    fun finishFlowToReflection() {
        val current = _timerState.value
        if (current.phase != TimerPhase.FLOWING && current.phase != TimerPhase.PAUSED) return
        tickerJob?.cancel()
        val focusMillis = TimerCalculations.computeElapsedFocusMillis(currentPersisted, timeSource).coerceAtLeast(1000L)
        val focusSeconds = (focusMillis / 1000L).coerceAtLeast(1L)
        val earnedBreak = FlowCalculator.calculateEarnedBreakSeconds(focusSeconds, current.breakRatioDivisor)
        val newContinuous = current.continuousFlowStreakSeconds + focusSeconds
        val nowWall = timeSource.currentTimeMillis()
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
                sessionEndedWallMillis = nowWall,
            )
        }
        viewModelScope.launch {
            persistSnapshot { prev ->
                prev.copy(
                    phase = TimerPhase.REFLECTION,
                    accumulatedFocusMillis = focusMillis,
                    reflectionNotes = combinedNotes,
                    continuousFlowStreakSeconds = newContinuous,
                    suggestLongBreak = newContinuous >= 5400L,
                    sessionEndedWallMillis = nowWall,
                    lastUpdatedEpoch = nowWall,
                )
            }
            timerBridge.stopForegroundTimer()
        }
    }

    fun updateReflectionQuality(quality: Int) {
        val safe = quality.coerceIn(1, 5)
        _timerState.update { it.copy(reflectionQuality = safe) }
        viewModelScope.launch {
            persistSnapshot {
                it.copy(reflectionQuality = safe, lastUpdatedEpoch = timeSource.currentTimeMillis())
            }
        }
    }

    fun updateReflectionNotes(notes: String) {
        val safe = notes.take(300)
        _timerState.update { it.copy(reflectionNotes = safe) }
        viewModelScope.launch {
            persistSnapshot {
                it.copy(reflectionNotes = safe, lastUpdatedEpoch = timeSource.currentTimeMillis())
            }
        }
    }

    fun discardCurrentSession() {
        var allowed = false
        _timerState.update { state ->
            if (state.isSavingSession) {
                state
            } else {
                allowed = true
                TimerUiState(
                    category = state.category,
                    subTag = state.subTag,
                    breakRatioDivisor = state.breakRatioDivisor,
                    continuousFlowStreakSeconds = state.continuousFlowStreakSeconds,
                    snackbarMessage = "Bloque descartado",
                )
            }
        }
        if (!allowed) return
        tickerJob?.cancel()
        val streak = _timerState.value.continuousFlowStreakSeconds
        viewModelScope.launch {
            storeMutex.withLock {
                timerStateStore.clearActiveSession(keepContinuousStreakSeconds = streak)
                currentPersisted = timerStateStore.readState()
            }
            timerBridge.cancelBreakAlarm()
            timerBridge.cancelBreakCompletedNotification()
            timerBridge.stopForegroundTimer()
        }
    }

    fun saveAndStartBreak(overrideBreakSeconds: Long? = null) {
        var capturedState: TimerUiState? = null
        _timerState.update { state ->
            if (state.phase != TimerPhase.REFLECTION || state.isSavingSession) {
                state
            } else {
                capturedState = state
                state.copy(isSavingSession = true)
            }
        }
        val current = capturedState ?: return
        val targetBreak = (overrideBreakSeconds ?: current.earnedBreakSeconds).coerceAtLeast(30L)
        viewModelScope.launch {
            val saveResult = persistTimerSession(current, actualBreakSeconds = 0L)
            val savedIds = saveResult.getOrNull()
            if (saveResult.isFailure) {
                _timerState.update {
                    it.copy(
                        isSavingSession = false,
                        snackbarMessage = "No se pudo guardar localmente: ${saveResult.exceptionOrNull()?.localizedMessage ?: "error"}",
                    )
                }
                return@launch
            }

            val breakStart = timeSource.elapsedRealtime()
            val nowWall = timeSource.currentTimeMillis()
            val breakEndWall = nowWall + targetBreak * 1000L

            _timerState.update {
                it.copy(
                    phase = TimerPhase.BREAK,
                    isSavingSession = false,
                    savedRemoteSessionId = savedIds?.first,
                    savedLocalSessionId = savedIds?.second,
                    breakTotalSeconds = targetBreak,
                    breakRemainingSeconds = targetBreak,
                    breakElapsedSeconds = 0L,
                    breakCompletedNotice = false,
                )
            }
            persistSnapshot { prev ->
                prev.copy(
                    phase = TimerPhase.BREAK,
                    savedRemoteSessionId = savedIds?.first,
                    savedLocalSessionId = savedIds?.second,
                    breakTotalSeconds = targetBreak,
                    breakStartElapsed = breakStart,
                    breakEndWallMillis = breakEndWall,
                    breakCompletedNotified = false,
                    lastUpdatedEpoch = nowWall,
                )
            }
            timerBridge.scheduleBreakAlarm(targetBreak)
            timerBridge.syncForegroundTimer()
            startBreakTicker()
            triggerBackgroundSync()
        }
    }

    fun saveWithoutBreak() {
        var capturedState: TimerUiState? = null
        _timerState.update { state ->
            if (state.phase != TimerPhase.REFLECTION || state.isSavingSession) {
                state
            } else {
                capturedState = state
                state.copy(isSavingSession = true)
            }
        }
        val current = capturedState ?: return
        viewModelScope.launch {
            val result = persistTimerSession(current, actualBreakSeconds = 0L)
            if (result.isFailure) {
                _timerState.update {
                    it.copy(
                        isSavingSession = false,
                        snackbarMessage = "Error al guardar localmente: ${result.exceptionOrNull()?.localizedMessage ?: "intenta de nuevo"}",
                    )
                }
                return@launch
            }
            val savedMsg = if (currentUserId != null) {
                "Sesión guardada"
            } else {
                "Sesión guardada en tu dispositivo"
            }
            val streak = current.continuousFlowStreakSeconds
            _timerState.update {
                TimerUiState(
                    category = it.category,
                    subTag = it.subTag,
                    breakRatioDivisor = it.breakRatioDivisor,
                    continuousFlowStreakSeconds = streak,
                    isSavingSession = false,
                    snackbarMessage = savedMsg,
                )
            }
            storeMutex.withLock {
                timerStateStore.clearActiveSession(keepContinuousStreakSeconds = streak)
                currentPersisted = timerStateStore.readState()
            }
            timerBridge.cancelBreakAlarm()
            timerBridge.stopForegroundTimer()
            triggerBackgroundSync()
        }
    }

    fun extendBreakTwoMinutes() {
        val current = _timerState.value
        if (current.phase != TimerPhase.BREAK) return
        val nowWall = timeSource.currentTimeMillis()
        val newTotal = current.breakTotalSeconds + 120L
        val updatedRemaining = (current.breakRemainingSeconds + 120L)
        _timerState.update {
            it.copy(
                breakTotalSeconds = newTotal,
                breakRemainingSeconds = updatedRemaining,
                breakCompletedNotice = false,
            )
        }
        viewModelScope.launch {
            val updated = persistSnapshot { prev ->
                val rem = (newTotal - TimerCalculations.computeBreakElapsedSeconds(prev, timeSource)).coerceAtLeast(0L)
                prev.copy(
                    breakTotalSeconds = newTotal,
                    breakEndWallMillis = nowWall + rem * 1000L,
                    breakCompletedNotified = false,
                    lastUpdatedEpoch = nowWall,
                )
            }
            val rem = TimerCalculations.computeBreakRemainingSeconds(updated, timeSource)
            if (rem > 0L) {
                timerBridge.scheduleBreakAlarm(rem)
            }
            timerBridge.cancelBreakCompletedNotification()
            timerBridge.syncForegroundTimer()
        }
        if (tickerJob?.isActive != true) {
            startBreakTicker()
        }
    }

    fun finishBreakAndReturnIdle() {
        val current = _timerState.value
        if (current.phase != TimerPhase.BREAK) return
        tickerJob?.cancel()
        val elapsedBreak = TimerCalculations.computeBreakElapsedSeconds(currentPersisted, timeSource)
            .coerceAtLeast(current.breakElapsedSeconds)
        val snapshot = currentPersisted
        viewModelScope.launch {
            updateSavedSessionBreak(snapshot, elapsedBreak)
            val resetStreak = elapsedBreak >= 900L
            val nextStreak = if (resetStreak) 0L else current.continuousFlowStreakSeconds
            _timerState.update {
                TimerUiState(
                    category = it.category,
                    subTag = it.subTag,
                    breakRatioDivisor = it.breakRatioDivisor,
                    continuousFlowStreakSeconds = nextStreak,
                    snackbarMessage = "Descanso registrado. ¡Listo para el siguiente flujo!",
                )
            }
            storeMutex.withLock {
                timerStateStore.clearActiveSession(keepContinuousStreakSeconds = nextStreak)
                currentPersisted = timerStateStore.readState()
            }
            timerBridge.cancelBreakAlarm()
            timerBridge.cancelBreakCompletedNotification()
            timerBridge.stopForegroundTimer()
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
        val now = timeSource.currentTimeMillis()
        val session = FlowSession(
            remoteId = UUID.randomUUID().toString(),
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
            localDao.insertSession(
                session.toEntity(
                    ownerUserId = currentUserId ?: "",
                    syncStatus = SyncStatus.PENDING_UPLOAD,
                ),
            )
            _timerState.update {
                it.copy(
                    snackbarMessage = if (currentUserId != null) {
                        "Sesión manual guardada"
                    } else {
                        "Sesión manual guardada en local"
                    },
                )
            }
            triggerBackgroundSync()
        }
    }

    fun deleteSession(session: FlowSession) {
        viewModelScope.launch {
            if (currentUserId != null && firestoreRepository != null && session.remoteId.isNotBlank()) {
                val existing = localDao.getSessionById(session.id)
                    ?: localDao.getSessionByRemoteId(session.remoteId)
                if (existing != null) {
                    if (existing.syncStatus == SyncStatus.PENDING_UPLOAD) {
                        localDao.deleteSessionById(existing.id)
                    } else {
                        localDao.markSyncState(existing.id, currentUserId, SyncStatus.PENDING_DELETE)
                        triggerBackgroundSync()
                    }
                }
            } else {
                localDao.deleteSessionById(session.id)
            }
            _timerState.update { it.copy(snackbarMessage = "Sesión eliminada") }
        }
    }

    fun clearSnackbar() {
        _timerState.update { it.copy(snackbarMessage = null) }
    }

    private fun triggerBackgroundSync() {
        val uid = currentUserId ?: return
        val repo = firestoreRepository ?: return
        viewModelScope.launch {
            repo.migrateLocalRoomSessionsIfAny(uid, localDao)
        }
    }

    private suspend fun updateSavedSessionBreak(snapshot: PersistedTimerState, elapsedBreak: Long) {
        val savedRemoteId = snapshot.savedRemoteSessionId
        val savedLocalId = snapshot.savedLocalSessionId
        if (savedLocalId != null) {
            localDao.updateActualBreakPendingSync(savedLocalId, elapsedBreak)
        } else if (!savedRemoteId.isNullOrBlank()) {
            localDao.updateActualBreakPendingSyncByRemoteId(savedRemoteId, elapsedBreak)
        }
        triggerBackgroundSync()
    }

    private suspend fun persistTimerSession(
        state: TimerUiState,
        actualBreakSeconds: Long,
    ): Result<Pair<String?, Long?>> {
        val title = state.taskTitle.trim().ifEmpty { "${state.category.label} · ${state.subTag}" }
        val deterministicRemoteId = UUID.randomUUID().toString()
        val session = FlowSession(
            remoteId = deterministicRemoteId,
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
        return runCatching {
            val localId = localDao.insertSession(
                session.toEntity(
                    ownerUserId = currentUserId ?: "",
                    syncStatus = SyncStatus.PENDING_UPLOAD,
                ),
            )
            deterministicRemoteId to localId
        }
    }

    private fun startFocusTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (isActive) {
                val secs = TimerCalculations.computeElapsedFocusSeconds(currentPersisted, timeSource)
                _timerState.update { state ->
                    state.copy(
                        elapsedFocusSeconds = secs,
                        earnedBreakSeconds = FlowCalculator.calculateEarnedBreakSeconds(secs, state.breakRatioDivisor),
                    )
                }
                delay(TICK_INTERVAL_MILLIS)
            }
        }
    }

    private fun startBreakTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (isActive) {
                val snapshot = currentPersisted
                val elapsedBreak = TimerCalculations.computeBreakElapsedSeconds(snapshot, timeSource)
                val remaining = TimerCalculations.computeBreakRemainingSeconds(snapshot, timeSource)
                val current = _timerState.value
                val justCompleted = remaining == 0L && !current.breakCompletedNotice
                _timerState.update {
                    it.copy(
                        breakElapsedSeconds = elapsedBreak,
                        breakRemainingSeconds = remaining,
                        breakCompletedNotice = it.breakCompletedNotice || remaining == 0L,
                    )
                }
                if (justCompleted) {
                    if (!snapshot.breakCompletedNotified) {
                        persistSnapshot {
                            it.copy(
                                breakCompletedNotified = true,
                                lastUpdatedEpoch = timeSource.currentTimeMillis(),
                            )
                        }
                        val prefs = preferences.value
                        feedbackPlayer.playBreakFinishedFeedback(
                            enableHaptic = prefs.hapticOnBreakEnd,
                            enableSound = prefs.soundOnBreakEnd,
                        )
                    }
                    updateSavedSessionBreak(snapshot, elapsedBreak)
                    timerBridge.syncForegroundTimer()
                    break
                }
                delay(TICK_INTERVAL_MILLIS)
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
        const val TICK_INTERVAL_MILLIS = 250L
    }
}
