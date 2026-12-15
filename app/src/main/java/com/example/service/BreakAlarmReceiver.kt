package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.preferences.FlowPreferencesRepository
import com.example.data.preferences.TimerStateStore
import com.example.ui.TimerPhase
import com.example.util.BreakFeedbackPlayer
import com.example.util.SystemTimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BreakAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_BREAK_ALARM) return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        scope.launch {
            try {
                val store = TimerStateStore(appContext)
                val prefsRepo = FlowPreferencesRepository(appContext)
                val state = store.readState()
                val remaining = TimerCalculations.computeBreakRemainingSeconds(state, SystemTimeSource)

                if (state.phase == TimerPhase.BREAK && remaining == 0L && !state.breakCompletedNotified) {
                    store.updateState { current ->
                        if (current.phase == TimerPhase.BREAK) {
                            current.copy(
                                breakCompletedNotified = true,
                                lastUpdatedEpoch = SystemTimeSource.currentTimeMillis(),
                            )
                        } else {
                            current
                        }
                    }

                    val prefs = prefsRepo.preferences.first()
                    TimerNotificationHelper.showBreakCompletedNotification(appContext)
                    BreakFeedbackPlayer(appContext).playBreakFinishedFeedback(
                        enableHaptic = prefs.hapticOnBreakEnd,
                        enableSound = prefs.soundOnBreakEnd,
                    )
                    // Refresh ongoing notification if service is active
                    FlowTimerService.startOrSync(appContext)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_BREAK_ALARM = "com.example.flowmodoro.ACTION_BREAK_ALARM"
    }
}
