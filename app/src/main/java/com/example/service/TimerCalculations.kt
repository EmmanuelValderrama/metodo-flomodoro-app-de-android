package com.example.service

import com.example.data.preferences.PersistedTimerState
import com.example.domain.FlowCalculator
import com.example.ui.TimerPhase
import com.example.util.TimeSource

object TimerCalculations {

    fun computeElapsedFocusMillis(state: PersistedTimerState, timeSource: TimeSource): Long {
        return when (state.phase) {
            TimerPhase.FLOWING -> {
                val nowElapsed = timeSource.elapsedRealtime()
                val delta = if (state.activeSegmentStartElapsed > 0L && nowElapsed >= state.activeSegmentStartElapsed) {
                    nowElapsed - state.activeSegmentStartElapsed
                } else if (state.sessionStartedWallMillis > 0L) {
                    // Fallback across device reboot where elapsedRealtime reset
                    (timeSource.currentTimeMillis() - state.sessionStartedWallMillis - state.accumulatedFocusMillis)
                        .coerceAtLeast(0L)
                } else {
                    0L
                }
                (state.accumulatedFocusMillis + delta).coerceAtLeast(0L)
            }
            TimerPhase.PAUSED, TimerPhase.REFLECTION, TimerPhase.BREAK -> state.accumulatedFocusMillis.coerceAtLeast(0L)
            TimerPhase.IDLE -> 0L
        }
    }

    fun computeElapsedFocusSeconds(state: PersistedTimerState, timeSource: TimeSource): Long {
        val rawSecs = computeElapsedFocusMillis(state, timeSource) / 1000L
        return if (state.phase == TimerPhase.REFLECTION || state.phase == TimerPhase.BREAK) {
            rawSecs.coerceAtLeast(1L)
        } else {
            rawSecs
        }
    }

    fun computeBreakElapsedSeconds(state: PersistedTimerState, timeSource: TimeSource): Long {
        if (state.phase != TimerPhase.BREAK) return 0L
        val nowElapsed = timeSource.elapsedRealtime()
        return if (state.breakStartElapsed > 0L && nowElapsed >= state.breakStartElapsed) {
            ((nowElapsed - state.breakStartElapsed) / 1000L).coerceAtLeast(0L)
        } else if (state.breakEndWallMillis > 0L && state.breakTotalSeconds > 0L) {
            // Fallback across device reboot
            val remainingMillis = (state.breakEndWallMillis - timeSource.currentTimeMillis()).coerceAtLeast(0L)
            (state.breakTotalSeconds - (remainingMillis / 1000L)).coerceAtLeast(0L)
        } else {
            0L
        }
    }

    fun computeBreakRemainingSeconds(state: PersistedTimerState, timeSource: TimeSource): Long {
        if (state.phase != TimerPhase.BREAK) return 0L
        val elapsed = computeBreakElapsedSeconds(state, timeSource)
        return (state.breakTotalSeconds - elapsed).coerceAtLeast(0L)
    }

    fun computeEarnedBreakSeconds(state: PersistedTimerState, timeSource: TimeSource): Long {
        val focusSecs = computeElapsedFocusSeconds(state, timeSource)
        return FlowCalculator.calculateEarnedBreakSeconds(focusSecs, state.breakRatioDivisor)
    }
}
