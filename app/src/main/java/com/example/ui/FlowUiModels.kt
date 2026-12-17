package com.example.ui

import com.example.domain.FlowCategory
import com.example.domain.FlowConstants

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
    val breakRatioDivisor: Int = FlowConstants.DEFAULT_BREAK_RATIO_DIVISOR,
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
    val reflectionLocation: String = "",
    val continuousFlowStreakSeconds: Long = 0L,
    val suggestLongBreak: Boolean = false,
    val savedRemoteSessionId: String? = null,
    val savedLocalSessionId: Long? = null,
    val sessionStartedWallMillis: Long = 0L,
    val sessionEndedWallMillis: Long = 0L,
    val isSavingSession: Boolean = false,
    val snackbarMessage: String? = null,
)
