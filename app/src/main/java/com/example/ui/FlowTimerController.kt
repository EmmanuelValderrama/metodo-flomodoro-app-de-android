package com.example.ui

import com.example.data.preferences.FlowPreferences
import com.example.data.preferences.FlowPreferencesStorage
import com.example.data.preferences.PersistedTimerState
import com.example.data.preferences.TimerStateStorage
import com.example.data.repository.SessionRepository
import com.example.domain.FlowCalculator
import com.example.domain.FlowCategory
import com.example.domain.FlowConstants
import com.example.domain.FlowLocations
import com.example.domain.FlowSession
import com.example.service.TimerCalculations
import com.example.service.TimerPlatformBridge
import com.example.util.BreakFeedbackNotifier
import com.example.util.TimeSource
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal class FlowTimerController(
    private val scope: CoroutineScope,
    private val sessionRepository: SessionRepository,
    private val preferencesRepository: FlowPreferencesStorage,
    private val preferencesFlow: StateFlow<FlowPreferences>,
    private val rememberedCustomTagsFlow: StateFlow<List<String>>,
    private val timerStateStore: TimerStateStorage,
    private val timerBridge: TimerPlatformBridge,
    private val feedbackPlayer: BreakFeedbackNotifier,
    private val timeSource: TimeSource,
) {
    private val snapshotCoordinator = TimerSnapshotCoordinator(timerStateStore, timeSource)

    private val _timerState = MutableStateFlow(TimerUiState())
    val timerState: StateFlow<TimerUiState> = _timerState.asStateFlow()

    private var tickerJob: Job? = null

    @Volatile
    private var restoredInitialState = false

    fun initialize() {
        scope.launch {
            val persisted = snapshotCoordinator.readInitial()
            applyPersistedSnapshot(persisted, isInitialRecovery = true)
            restoredInitialState = true

            timerStateStore.stateFlow.drop(1).collect { incoming ->
                if (incoming != snapshotCoordinator.currentPersisted) {
                    applyPersistedSnapshot(incoming, isInitialRecovery = false)
                }
            }
        }

        scope.launch {
            combine(preferencesRepository.preferences, rememberedCustomTagsFlow) { prefs, custom ->
                prefs to custom
            }.collect { (prefs, custom) ->
                if (!restoredInitialState && timerStateStore.readState().phase != TimerPhase.IDLE) {
                    return@collect
                }
                _timerState.update { state ->
                    if (state.phase == TimerPhase.IDLE) {
                        val cat = FlowCategory.fromRaw(prefs.selectedCategory)
                        val validTag = (cat.defaultTags + custom)
                            .firstOrNull { it.equals(prefs.selectedSubTag, ignoreCase = true) }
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
        snapshotCoordinator.updateCachedFromExternal(persisted)
        val uiState = snapshotCoordinator.buildUiStateFromPersisted(
            persisted = persisted,
            isInitialRecovery = isInitialRecovery,
            previousSnackbar = _timerState.value.snackbarMessage,
        )
        _timerState.value = uiState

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
                if (uiState.breakRemainingSeconds > 0L) {
                    startBreakTicker()
                    timerBridge.scheduleBreakAlarm(uiState.breakRemainingSeconds)
                } else {
                    tickerJob?.cancel()
                    if (!persisted.breakCompletedNotified) {
                        val updated = snapshotCoordinator.persist {
                            it.copy(
                                breakCompletedNotified = true,
                                lastUpdatedEpoch = timeSource.currentTimeMillis(),
                            )
                        }
                        val prefs = preferencesFlow.value
                        feedbackPlayer.playBreakFinishedFeedback(
                            enableHaptic = prefs.hapticOnBreakEnd,
                            enableSound = prefs.soundOnBreakEnd,
                        )
                        updateSavedSessionBreak(updated, uiState.breakElapsedSeconds)
                    }
                }
                timerBridge.syncForegroundTimer()
            }
            TimerPhase.REFLECTION, TimerPhase.IDLE -> {
                tickerJob?.cancel()
                timerBridge.stopForegroundTimer()
            }
        }
    }

    fun updateTaskTitle(title: String) {
        val safeTitle = title.take(80)
        _timerState.update { it.copy(taskTitle = safeTitle) }
        scope.launch {
            snapshotCoordinator.persist {
                it.copy(taskTitle = safeTitle, lastUpdatedEpoch = timeSource.currentTimeMillis())
            }
            val phase = _timerState.value.phase
            if (phase == TimerPhase.FLOWING || phase == TimerPhase.PAUSED) {
                timerBridge.syncForegroundTimer()
            }
        }
    }

    fun selectCategory(category: FlowCategory) {
        val phase = _timerState.value.phase
        if (phase != TimerPhase.IDLE && phase != TimerPhase.FLOWING && phase != TimerPhase.PAUSED) return
        val defaultTag = category.defaultTags.first()
        _timerState.update { it.copy(category = category, subTag = defaultTag) }
        scope.launch {
            preferencesRepository.setSelectedCategory(category.raw, defaultTag)
            snapshotCoordinator.persist {
                it.copy(categoryRaw = category.raw, subTag = defaultTag, lastUpdatedEpoch = timeSource.currentTimeMillis())
            }
            if (phase == TimerPhase.FLOWING || phase == TimerPhase.PAUSED) {
                timerBridge.syncForegroundTimer()
            }
        }
    }

    fun selectSubTag(tag: String) {
        _timerState.update { it.copy(subTag = tag) }
        scope.launch {
            preferencesRepository.setSelectedSubTag(tag)
            snapshotCoordinator.persist {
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
        val existing = rememberedCustomTagsFlow.value.firstOrNull { it.equals(clean, ignoreCase = true) } ?: clean
        _timerState.update { it.copy(subTag = existing) }
        scope.launch {
            preferencesRepository.addCustomTag(existing)
            snapshotCoordinator.persist {
                it.copy(subTag = existing, lastUpdatedEpoch = timeSource.currentTimeMillis())
            }
        }
    }

    fun removeCustomTag(tag: String) {
        val clean = tag.trim()
        if (clean.isEmpty()) return
        _timerState.update { state ->
            if (state.subTag.equals(clean, ignoreCase = true)) state.copy(subTag = "General") else state
        }
        scope.launch {
            preferencesRepository.removeCustomTag(clean)
            if (snapshotCoordinator.currentPersisted.subTag.equals(clean, ignoreCase = true)) {
                snapshotCoordinator.persist {
                    it.copy(subTag = "General", lastUpdatedEpoch = timeSource.currentTimeMillis())
                }
            }
        }
    }

    fun setBreakRatioDivisor(divisor: Int) {
        val safe = divisor.coerceIn(FlowConstants.MIN_BREAK_RATIO_DIVISOR, FlowConstants.MAX_BREAK_RATIO_DIVISOR)
        _timerState.update { state ->
            val updatedBreak = FlowCalculator.calculateEarnedBreakSeconds(state.elapsedFocusSeconds, safe)
            state.copy(
                breakRatioDivisor = safe,
                earnedBreakSeconds = if (state.elapsedFocusSeconds > 0L) updatedBreak else 0L,
            )
        }
        scope.launch {
            preferencesRepository.setBreakRatioDivisor(safe)
            snapshotCoordinator.persist {
                it.copy(breakRatioDivisor = safe, lastUpdatedEpoch = timeSource.currentTimeMillis())
            }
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
                reflectionLocation = preferencesFlow.value.lastLocation,
                savedRemoteSessionId = null,
                savedLocalSessionId = null,
                breakCompletedNotice = false,
                sessionStartedWallMillis = nowWall,
            )
        }
        scope.launch {
            snapshotCoordinator.persist { prev ->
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
        if (_timerState.value.phase != TimerPhase.FLOWING) return
        tickerJob?.cancel()
        val nowElapsed = timeSource.elapsedRealtime()
        val nowWall = timeSource.currentTimeMillis()
        val totalFocusMillis = TimerCalculations.computeElapsedFocusMillis(snapshotCoordinator.currentPersisted, timeSource)
        val secs = totalFocusMillis / 1000L
        _timerState.update {
            it.copy(
                phase = TimerPhase.PAUSED,
                elapsedFocusSeconds = secs,
                earnedBreakSeconds = FlowCalculator.calculateEarnedBreakSeconds(secs, it.breakRatioDivisor),
            )
        }
        scope.launch {
            snapshotCoordinator.persist { prev ->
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
        if (_timerState.value.phase != TimerPhase.PAUSED) return
        val nowElapsed = timeSource.elapsedRealtime()
        val nowWall = timeSource.currentTimeMillis()
        _timerState.update { it.copy(phase = TimerPhase.FLOWING) }
        scope.launch {
            snapshotCoordinator.persist { prev ->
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
            state.copy(distractionCount = state.distractionCount + 1, distractionNotes = updatedList)
        }
        scope.launch {
            snapshotCoordinator.persist { prev ->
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
        val focusMillis = TimerCalculations.computeElapsedFocusMillis(snapshotCoordinator.currentPersisted, timeSource)
            .coerceAtLeast(1000L)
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
        val suggestLongBreak = newContinuous >= FlowConstants.LONG_BREAK_SUGGESTION_STREAK_SECONDS
        val defaultLocation = current.reflectionLocation.ifBlank { preferencesFlow.value.lastLocation }

        _timerState.update {
            it.copy(
                phase = TimerPhase.REFLECTION,
                elapsedFocusSeconds = focusSeconds,
                earnedBreakSeconds = earnedBreak,
                reflectionNotes = combinedNotes,
                reflectionLocation = defaultLocation,
                continuousFlowStreakSeconds = newContinuous,
                suggestLongBreak = suggestLongBreak,
                sessionEndedWallMillis = nowWall,
            )
        }
        scope.launch {
            snapshotCoordinator.persist { prev ->
                prev.copy(
                    phase = TimerPhase.REFLECTION,
                    accumulatedFocusMillis = focusMillis,
                    reflectionNotes = combinedNotes,
                    reflectionLocation = defaultLocation,
                    continuousFlowStreakSeconds = newContinuous,
                    suggestLongBreak = suggestLongBreak,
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
        scope.launch {
            snapshotCoordinator.persist {
                it.copy(reflectionQuality = safe, lastUpdatedEpoch = timeSource.currentTimeMillis())
            }
        }
    }

    fun updateReflectionNotes(notes: String) {
        val safe = notes.take(300)
        _timerState.update { it.copy(reflectionNotes = safe) }
        scope.launch {
            snapshotCoordinator.persist {
                it.copy(reflectionNotes = safe, lastUpdatedEpoch = timeSource.currentTimeMillis())
            }
        }
    }

    fun updateReflectionLocation(location: String) {
        val safe = location.trim().take(FlowLocations.MAX_LOCATION_LENGTH)
        _timerState.update { it.copy(reflectionLocation = safe) }
        scope.launch {
            snapshotCoordinator.persist {
                it.copy(reflectionLocation = safe, lastUpdatedEpoch = timeSource.currentTimeMillis())
            }
            if (safe.isNotEmpty()) {
                preferencesRepository.setLastLocation(safe)
            }
        }
    }

    fun addCustomLocation(location: String) {
        val clean = location.trim().take(FlowLocations.MAX_LOCATION_LENGTH)
        if (clean.isEmpty()) return
        _timerState.update { it.copy(reflectionLocation = clean) }
        scope.launch {
            preferencesRepository.addSavedLocation(clean)
            snapshotCoordinator.persist {
                it.copy(reflectionLocation = clean, lastUpdatedEpoch = timeSource.currentTimeMillis())
            }
        }
    }

    fun removeCustomLocation(location: String) {
        val clean = location.trim()
        if (clean.isEmpty()) return
        _timerState.update { state ->
            if (state.reflectionLocation.equals(clean, ignoreCase = true)) {
                state.copy(reflectionLocation = "")
            } else {
                state
            }
        }
        scope.launch {
            preferencesRepository.removeSavedLocation(clean)
            if (snapshotCoordinator.currentPersisted.reflectionLocation.equals(clean, ignoreCase = true)) {
                snapshotCoordinator.persist {
                    it.copy(reflectionLocation = "", lastUpdatedEpoch = timeSource.currentTimeMillis())
                }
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
        scope.launch {
            snapshotCoordinator.clearActiveSession(keepContinuousStreakSeconds = streak)
            timerBridge.cancelBreakAlarm()
            timerBridge.cancelBreakCompletedNotification()
            timerBridge.stopForegroundTimer()
        }
    }

    fun saveAndStartBreak(overrideBreakSeconds: Long? = null) {
        var capturedState: TimerUiState? = null
        _timerState.update { state ->
            if (state.phase != TimerPhase.REFLECTION || state.isSavingSession) state
            else {
                capturedState = state
                state.copy(isSavingSession = true)
            }
        }
        val current = capturedState ?: return
        val targetBreak = (overrideBreakSeconds ?: current.earnedBreakSeconds)
            .coerceAtLeast(FlowConstants.MIN_BREAK_SECONDS)

        scope.launch {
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
            snapshotCoordinator.persist { prev ->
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
            sessionRepository.syncPending()
        }
    }

    fun saveWithoutBreak() {
        var capturedState: TimerUiState? = null
        _timerState.update { state ->
            if (state.phase != TimerPhase.REFLECTION || state.isSavingSession) state
            else {
                capturedState = state
                state.copy(isSavingSession = true)
            }
        }
        val current = capturedState ?: return
        scope.launch {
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
            val streak = current.continuousFlowStreakSeconds
            _timerState.update {
                TimerUiState(
                    category = it.category,
                    subTag = it.subTag,
                    breakRatioDivisor = it.breakRatioDivisor,
                    continuousFlowStreakSeconds = streak,
                    isSavingSession = false,
                    snackbarMessage = "Sesión guardada",
                )
            }
            snapshotCoordinator.clearActiveSession(keepContinuousStreakSeconds = streak)
            timerBridge.cancelBreakAlarm()
            timerBridge.stopForegroundTimer()
            sessionRepository.syncPending()
        }
    }

    fun extendBreakTwoMinutes() {
        val current = _timerState.value
        if (current.phase != TimerPhase.BREAK) return
        val nowWall = timeSource.currentTimeMillis()
        val newTotal = current.breakTotalSeconds + BREAK_EXTENSION_SECONDS
        _timerState.update {
            it.copy(
                breakTotalSeconds = newTotal,
                breakRemainingSeconds = current.breakRemainingSeconds + BREAK_EXTENSION_SECONDS,
                breakCompletedNotice = false,
            )
        }
        scope.launch {
            val updated = snapshotCoordinator.persist { prev ->
                val rem = (newTotal - TimerCalculations.computeBreakElapsedSeconds(prev, timeSource)).coerceAtLeast(0L)
                prev.copy(
                    breakTotalSeconds = newTotal,
                    breakEndWallMillis = nowWall + rem * 1000L,
                    breakCompletedNotified = false,
                    lastUpdatedEpoch = nowWall,
                )
            }
            val rem = TimerCalculations.computeBreakRemainingSeconds(updated, timeSource)
            if (rem > 0L) timerBridge.scheduleBreakAlarm(rem)
            timerBridge.cancelBreakCompletedNotification()
            timerBridge.syncForegroundTimer()
        }
        if (tickerJob?.isActive != true) startBreakTicker()
    }

    fun finishBreakAndReturnIdle() {
        val current = _timerState.value
        if (current.phase != TimerPhase.BREAK) return
        tickerJob?.cancel()
        val snapshot = snapshotCoordinator.currentPersisted
        val elapsedBreak = TimerCalculations.computeBreakElapsedSeconds(snapshot, timeSource)
            .coerceAtLeast(current.breakElapsedSeconds)
        scope.launch {
            val nextStreak = if (elapsedBreak >= FlowConstants.STREAK_RESET_BREAK_SECONDS) {
                0L
            } else {
                current.continuousFlowStreakSeconds
            }
            _timerState.update {
                TimerUiState(
                    category = it.category,
                    subTag = it.subTag,
                    breakRatioDivisor = it.breakRatioDivisor,
                    continuousFlowStreakSeconds = nextStreak,
                    snackbarMessage = "Descanso registrado. ¡Listo para el siguiente flujo!",
                )
            }
            snapshotCoordinator.clearActiveSession(keepContinuousStreakSeconds = nextStreak)
            timerBridge.cancelBreakAlarm()
            timerBridge.cancelBreakCompletedNotification()
            timerBridge.stopForegroundTimer()
            updateSavedSessionBreak(snapshot, elapsedBreak)
        }
    }

    fun showMessage(message: String?) {
        _timerState.update { it.copy(snackbarMessage = message) }
    }

    fun clear() {
        tickerJob?.cancel()
    }

    private suspend fun updateSavedSessionBreak(snapshot: PersistedTimerState, elapsedBreak: Long) {
        sessionRepository.updateActualBreak(
            localSessionId = snapshot.savedLocalSessionId,
            remoteSessionId = snapshot.savedRemoteSessionId,
            actualBreakSeconds = elapsedBreak,
        )
        sessionRepository.syncPending()
    }

    private suspend fun persistTimerSession(
        state: TimerUiState,
        actualBreakSeconds: Long,
    ): Result<Pair<String?, Long?>> {
        val title = state.taskTitle.trim().ifEmpty { "${state.category.label} · ${state.subTag}" }
        val cleanLocation = state.reflectionLocation.trim().take(FlowLocations.MAX_LOCATION_LENGTH)
        val deterministicRemoteId = UUID.randomUUID().toString()
        val session = FlowSession(
            remoteId = deterministicRemoteId,
            taskTitle = title,
            category = state.category,
            subTag = state.subTag,
            location = cleanLocation,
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
            val localId = sessionRepository.saveSession(session)
            if (cleanLocation.isNotEmpty()) {
                preferencesRepository.setLastLocation(cleanLocation)
            }
            deterministicRemoteId to localId
        }
    }

    private fun startFocusTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                val secs = TimerCalculations.computeElapsedFocusSeconds(snapshotCoordinator.currentPersisted, timeSource)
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
        tickerJob = scope.launch {
            while (isActive) {
                val snapshot = snapshotCoordinator.currentPersisted
                val elapsedBreak = TimerCalculations.computeBreakElapsedSeconds(snapshot, timeSource)
                val remaining = TimerCalculations.computeBreakRemainingSeconds(snapshot, timeSource)
                val justCompleted = remaining == 0L && !_timerState.value.breakCompletedNotice
                _timerState.update {
                    it.copy(
                        breakElapsedSeconds = elapsedBreak,
                        breakRemainingSeconds = remaining,
                        breakCompletedNotice = it.breakCompletedNotice || remaining == 0L,
                    )
                }
                if (justCompleted) {
                    if (!snapshot.breakCompletedNotified) {
                        snapshotCoordinator.persist {
                            it.copy(breakCompletedNotified = true, lastUpdatedEpoch = timeSource.currentTimeMillis())
                        }
                        val prefs = preferencesFlow.value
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

    private companion object {
        const val TICK_INTERVAL_MILLIS = 250L
        const val BREAK_EXTENSION_SECONDS = 120L
    }
}
