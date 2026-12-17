package com.example.ui

import com.example.data.preferences.PersistedTimerState
import com.example.data.preferences.TimerStateStorage
import com.example.domain.FlowCalculator
import com.example.domain.FlowCategory
import com.example.service.TimerCalculations
import com.example.util.TimeSource
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class TimerSnapshotCoordinator(
    private val timerStateStore: TimerStateStorage,
    private val timeSource: TimeSource,
) {
    private val mutex = Mutex()

    @Volatile
    var currentPersisted: PersistedTimerState = PersistedTimerState()
        private set

    suspend fun readInitial(): PersistedTimerState {
        return mutex.withLock {
            timerStateStore.readState().also { currentPersisted = it }
        }
    }

    fun updateCachedFromExternal(incoming: PersistedTimerState) {
        currentPersisted = incoming
    }

    suspend fun persist(
        transform: (PersistedTimerState) -> PersistedTimerState,
    ): PersistedTimerState {
        return mutex.withLock {
            val next = transform(currentPersisted)
            currentPersisted = next
            timerStateStore.writeState(next)
            next
        }
    }

    suspend fun clearActiveSession(keepContinuousStreakSeconds: Long): PersistedTimerState {
        return mutex.withLock {
            timerStateStore.clearActiveSession(keepContinuousStreakSeconds = keepContinuousStreakSeconds)
            timerStateStore.readState().also { currentPersisted = it }
        }
    }

    fun buildUiStateFromPersisted(
        persisted: PersistedTimerState,
        isInitialRecovery: Boolean,
        previousSnackbar: String?,
    ): TimerUiState {
        val focusSecs = TimerCalculations.computeElapsedFocusSeconds(persisted, timeSource)
        val earnedBreak = FlowCalculator.calculateEarnedBreakSeconds(focusSecs, persisted.breakRatioDivisor)
        val breakElapsed = TimerCalculations.computeBreakElapsedSeconds(persisted, timeSource)
        val breakRemaining = TimerCalculations.computeBreakRemainingSeconds(persisted, timeSource)

        return TimerUiState(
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
            reflectionLocation = persisted.reflectionLocation,
            continuousFlowStreakSeconds = persisted.continuousFlowStreakSeconds,
            suggestLongBreak = persisted.suggestLongBreak,
            savedRemoteSessionId = persisted.savedRemoteSessionId,
            savedLocalSessionId = persisted.savedLocalSessionId,
            sessionStartedWallMillis = persisted.sessionStartedWallMillis,
            sessionEndedWallMillis = persisted.sessionEndedWallMillis,
            isSavingSession = false,
            snackbarMessage = if (isInitialRecovery && persisted.phase != TimerPhase.IDLE) {
                "Sesión en curso recuperada"
            } else {
                previousSnackbar
            },
        )
    }
}
