package com.example.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.data.preferences.FlowPreferencesRepository
import com.example.data.preferences.TimerStateStore
import com.example.domain.FlowCalculator
import com.example.domain.FlowConstants
import com.example.ui.TimerPhase
import com.example.util.BreakFeedbackPlayer
import com.example.util.SystemTimeSource
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class FlowTimerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null

    private lateinit var stateStore: TimerStateStore
    private lateinit var prefsRepo: FlowPreferencesRepository
    private lateinit var feedbackPlayer: BreakFeedbackPlayer

    override fun onCreate() {
        super.onCreate()
        stateStore = TimerStateStore(applicationContext)
        prefsRepo = FlowPreferencesRepository(applicationContext)
        feedbackPlayer = BreakFeedbackPlayer(applicationContext)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Must enter foreground promptly on every startForegroundService call
        val placeholderNotification = TimerNotificationHelper.buildOngoingNotification(
            context = applicationContext,
            phase = TimerPhase.FLOWING,
            taskTitle = "",
            categoryRaw = "STUDY",
            subTag = "General",
            elapsedFocusSeconds = 0L,
            earnedBreakSeconds = 0L,
            breakRemainingSeconds = 0L,
            nowWallMillis = SystemTimeSource.currentTimeMillis(),
        )
        val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            TimerNotificationHelper.ONGOING_NOTIFICATION_ID,
            placeholderNotification,
            fgType,
        )

        val action = intent?.action ?: ACTION_SYNC
        serviceScope.launch {
            handleAction(action)
        }
        return START_STICKY
    }

    private suspend fun handleAction(action: String) {
        when (action) {
            ACTION_PAUSE -> {
                val nowElapsed = SystemTimeSource.elapsedRealtime()
                val nowWall = SystemTimeSource.currentTimeMillis()
                stateStore.updateState { current ->
                    if (current.phase != TimerPhase.FLOWING) {
                        current
                    } else {
                        val totalFocusMs = TimerCalculations.computeElapsedFocusMillis(current, SystemTimeSource)
                        current.copy(
                            phase = TimerPhase.PAUSED,
                            accumulatedFocusMillis = totalFocusMs,
                            activeSegmentStartElapsed = nowElapsed,
                            lastUpdatedEpoch = nowWall,
                        )
                    }
                }
            }

            ACTION_RESUME -> {
                val nowElapsed = SystemTimeSource.elapsedRealtime()
                val nowWall = SystemTimeSource.currentTimeMillis()
                stateStore.updateState { current ->
                    if (current.phase != TimerPhase.PAUSED) {
                        current
                    } else {
                        current.copy(
                            phase = TimerPhase.FLOWING,
                            activeSegmentStartElapsed = nowElapsed,
                            lastUpdatedEpoch = nowWall,
                        )
                    }
                }
            }

            ACTION_STOP_FLOW -> {
                val nowWall = SystemTimeSource.currentTimeMillis()
                val updated = stateStore.updateState { current ->
                    if (current.phase != TimerPhase.FLOWING && current.phase != TimerPhase.PAUSED) {
                        current
                    } else {
                        val focusMs = TimerCalculations.computeElapsedFocusMillis(current, SystemTimeSource).coerceAtLeast(1000L)
                        val focusSecs = (focusMs / 1000L).coerceAtLeast(1L)
                        val newContinuous = current.continuousFlowStreakSeconds + focusSecs
                        val combinedNotes = buildString {
                            if (current.distractionNotes.isNotEmpty()) {
                                append("Distracciones anotadas:\n")
                                current.distractionNotes.forEach { append("• ").append(it).append("\n") }
                            }
                        }.trim()
                        current.copy(
                            phase = TimerPhase.REFLECTION,
                            accumulatedFocusMillis = focusMs,
                            reflectionNotes = if (current.reflectionNotes.isBlank()) combinedNotes else current.reflectionNotes,
                            continuousFlowStreakSeconds = newContinuous,
                            suggestLongBreak = newContinuous >= FlowConstants.LONG_BREAK_SUGGESTION_STREAK_SECONDS,
                            sessionEndedWallMillis = nowWall,
                            lastUpdatedEpoch = nowWall,
                        )
                    }
                }
                if (updated.phase == TimerPhase.REFLECTION) {
                    val focusSecs = TimerCalculations.computeElapsedFocusSeconds(updated, SystemTimeSource)
                    TimerNotificationHelper.showReflectionReadyNotification(applicationContext, focusSecs)
                }
            }

            ACTION_EXTEND_BREAK -> {
                val nowWall = SystemTimeSource.currentTimeMillis()
                val updated = stateStore.updateState { current ->
                    if (current.phase != TimerPhase.BREAK) {
                        current
                    } else {
                        val newTotal = current.breakTotalSeconds + 120L
                        val remaining = (newTotal - TimerCalculations.computeBreakElapsedSeconds(current, SystemTimeSource))
                            .coerceAtLeast(0L)
                        current.copy(
                            breakTotalSeconds = newTotal,
                            breakEndWallMillis = nowWall + remaining * 1000L,
                            breakCompletedNotified = false,
                            lastUpdatedEpoch = nowWall,
                        )
                    }
                }
                val remaining = TimerCalculations.computeBreakRemainingSeconds(updated, SystemTimeSource)
                if (updated.phase == TimerPhase.BREAK && remaining > 0L) {
                    BreakAlarmScheduler.scheduleBreakEndAlarm(applicationContext, remaining, SystemTimeSource)
                }
            }

            ACTION_FINISH_BREAK -> {
                val current = stateStore.readState()
                if (current.phase == TimerPhase.BREAK) {
                    val elapsedBreak = TimerCalculations.computeBreakElapsedSeconds(current, SystemTimeSource)
                    val dao = com.example.data.local.FlowDatabase.getInstance(applicationContext).flowSessionDao()
                    if (current.savedLocalSessionId != null) {
                        dao.updateActualBreakPendingSync(current.savedLocalSessionId, elapsedBreak)
                    } else if (!current.savedRemoteSessionId.isNullOrBlank()) {
                        dao.updateActualBreakPendingSyncByRemoteId(current.savedRemoteSessionId, elapsedBreak)
                    }
                    val resetStreak = elapsedBreak >= FlowConstants.STREAK_RESET_BREAK_SECONDS
                    BreakAlarmScheduler.cancelBreakEndAlarm(applicationContext)
                    TimerNotificationHelper.cancelBreakCompletedNotification(applicationContext)
                    stateStore.clearActiveSession(
                        keepContinuousStreakSeconds = if (resetStreak) 0L else current.continuousFlowStreakSeconds,
                    )
                    val uid = com.google.firebase.Firebase.auth.currentUser?.uid
                    if (uid != null) {
                        val appCtx = applicationContext
                        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                            com.example.data.remote.FirestoreFlowSessionRepository(appCtx)
                                .migrateLocalRoomSessionsIfAny(uid, dao)
                        }
                    }
                }
            }

            ACTION_STOP_SERVICE -> {
                stopForegroundAndExit()
                return
            }
        }

        syncWithPersistedState()
    }

    private suspend fun syncWithPersistedState() {
        val state = stateStore.readState()
        when (state.phase) {
            TimerPhase.FLOWING, TimerPhase.PAUSED, TimerPhase.BREAK -> {
                updateForegroundNotification(state)
                if (state.phase == TimerPhase.FLOWING || state.phase == TimerPhase.BREAK) {
                    startTicker()
                } else {
                    tickerJob?.cancel()
                }
            }

            TimerPhase.IDLE, TimerPhase.REFLECTION -> {
                stopForegroundAndExit()
            }
        }
    }

    private fun startTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = serviceScope.launch {
            while (isActive) {
                val state = stateStore.readState()
                if (state.phase != TimerPhase.FLOWING && state.phase != TimerPhase.BREAK) {
                    if (state.phase == TimerPhase.IDLE || state.phase == TimerPhase.REFLECTION) {
                        stopForegroundAndExit()
                    }
                    break
                }

                updateForegroundNotification(state)

                if (state.phase == TimerPhase.BREAK) {
                    val remaining = TimerCalculations.computeBreakRemainingSeconds(state, SystemTimeSource)
                    if (remaining == 0L && !state.breakCompletedNotified) {
                        stateStore.updateState { current ->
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
                        TimerNotificationHelper.showBreakCompletedNotification(applicationContext)
                        feedbackPlayer.playBreakFinishedFeedback(
                            enableHaptic = prefs.hapticOnBreakEnd,
                            enableSound = prefs.soundOnBreakEnd,
                        )
                        updateForegroundNotification(stateStore.readState())
                        break
                    }
                }
                delay(1000L)
            }
        }
    }

    private fun updateForegroundNotification(state: com.example.data.preferences.PersistedTimerState) {
        val focusSecs = TimerCalculations.computeElapsedFocusSeconds(state, SystemTimeSource)
        val earnedBreak = FlowCalculator.calculateEarnedBreakSeconds(focusSecs, state.breakRatioDivisor)
        val breakRem = TimerCalculations.computeBreakRemainingSeconds(state, SystemTimeSource)

        val notification = TimerNotificationHelper.buildOngoingNotification(
            context = applicationContext,
            phase = state.phase,
            taskTitle = state.taskTitle,
            categoryRaw = state.categoryRaw,
            subTag = state.subTag,
            elapsedFocusSeconds = focusSecs,
            earnedBreakSeconds = earnedBreak,
            breakRemainingSeconds = breakRem,
            nowWallMillis = SystemTimeSource.currentTimeMillis(),
        )

        val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            TimerNotificationHelper.ONGOING_NOTIFICATION_ID,
            notification,
            fgType,
        )
    }

    private fun stopForegroundAndExit() {
        tickerJob?.cancel()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_SYNC = "com.example.flowmodoro.ACTION_SYNC"
        const val ACTION_PAUSE = "com.example.flowmodoro.ACTION_PAUSE"
        const val ACTION_RESUME = "com.example.flowmodoro.ACTION_RESUME"
        const val ACTION_STOP_FLOW = "com.example.flowmodoro.ACTION_STOP_FLOW"
        const val ACTION_EXTEND_BREAK = "com.example.flowmodoro.ACTION_EXTEND_BREAK"
        const val ACTION_FINISH_BREAK = "com.example.flowmodoro.ACTION_FINISH_BREAK"
        const val ACTION_STOP_SERVICE = "com.example.flowmodoro.ACTION_STOP_SERVICE"

        fun startOrSync(context: Context) {
            val intent = Intent(context, FlowTimerService::class.java).apply {
                action = ACTION_SYNC
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, FlowTimerService::class.java)
            runCatching {
                context.stopService(intent)
            }
        }
    }
}
