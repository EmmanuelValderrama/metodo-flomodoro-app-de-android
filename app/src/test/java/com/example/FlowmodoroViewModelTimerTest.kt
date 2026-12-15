package com.example

import com.example.data.local.FlowSessionDao
import com.example.data.local.FlowSessionEntity
import com.example.data.preferences.FlowPreferences
import com.example.data.preferences.FlowPreferencesStorage
import com.example.data.preferences.PersistedTimerState
import com.example.data.preferences.TimerStateStorage
import com.example.service.TimerCalculations
import com.example.service.TimerPlatformBridge
import com.example.ui.FlowmodoroViewModel
import com.example.ui.TimerPhase
import com.example.util.BreakFeedbackNotifier
import com.example.util.TimeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FlowmodoroViewModelTimerTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `start pause resume accumulate exact focus seconds using injected TimeSource`() = runTest(testDispatcher) {
        val clock = FakeTimeSource(elapsedMs = 10_000L, wallMs = 1_700_000_000_000L)
        val stateStore = FakeTimerStateStorage()
        val prefs = FakeFlowPreferencesStorage()
        val bridge = FakeTimerPlatformBridge()
        val dao = FakeFlowSessionDao()
        val feedback = FakeBreakFeedbackNotifier()

        val vm = FlowmodoroViewModel(
            currentUserId = null,
            firestoreRepository = null,
            localDao = dao,
            preferencesRepository = prefs,
            timerStateStore = stateStore,
            timerBridge = bridge,
            feedbackPlayer = feedback,
            timeSource = clock,
        )
        runCurrent()

        vm.updateTaskTitle("Arquitectura limpia")
        vm.startFlow()
        runCurrent()
        assertEquals(TimerPhase.FLOWING, vm.timerState.value.phase)
        assertTrue(bridge.syncCount >= 1)

        // Advance 2m 30s while flowing
        clock.advanceBy(150_000L)
        vm.pauseFlow()
        runCurrent()
        assertEquals(TimerPhase.PAUSED, vm.timerState.value.phase)
        assertEquals(150L, vm.timerState.value.elapsedFocusSeconds)

        // Advance 5m while paused — focus duration must NOT increase
        clock.advanceBy(300_000L)
        assertEquals(150L, TimerCalculations.computeElapsedFocusSeconds(stateStore.readState(), clock))

        // Resume and advance 1m 30s -> total 240s (4m), earned break at 1:5 = 48s
        vm.resumeFlow()
        runCurrent()
        clock.advanceBy(90_000L)
        vm.finishFlowToReflection()
        runCurrent()

        assertEquals(TimerPhase.REFLECTION, vm.timerState.value.phase)
        assertEquals(240L, vm.timerState.value.elapsedFocusSeconds)
        assertEquals(48L, vm.timerState.value.earnedBreakSeconds)
        assertTrue(bridge.stopCount >= 1)
    }

    @Test
    fun `process death recovery restores active flowing session and elapsed time`() = runTest(testDispatcher) {
        val clock = FakeTimeSource(elapsedMs = 310_000L, wallMs = 1_700_000_310_000L)
        val initialPersisted = PersistedTimerState(
            phase = TimerPhase.FLOWING,
            taskTitle = "Repaso de algoritmos",
            categoryRaw = "STUDY",
            subTag = "Lectura",
            breakRatioDivisor = 5,
            accumulatedFocusMillis = 600_000L, // 10m already banked before previous segment
            activeSegmentStartElapsed = 10_000L, // +5m passed while app process was dead
            sessionStartedWallMillis = 1_700_000_000_000L,
            distractionCount = 2,
            distractionNotes = listOf("Revisar mensaje"),
        )
        val stateStore = FakeTimerStateStorage(initialPersisted)
        val bridge = FakeTimerPlatformBridge()
        val vm = FlowmodoroViewModel(
            currentUserId = null,
            firestoreRepository = null,
            localDao = FakeFlowSessionDao(),
            preferencesRepository = FakeFlowPreferencesStorage(),
            timerStateStore = stateStore,
            timerBridge = bridge,
            feedbackPlayer = FakeBreakFeedbackNotifier(),
            timeSource = clock,
        )
        runCurrent()

        val recovered = vm.timerState.value
        assertEquals(TimerPhase.FLOWING, recovered.phase)
        assertEquals("Repaso de algoritmos", recovered.taskTitle)
        assertEquals(900L, recovered.elapsedFocusSeconds) // 10m + 5m = 15m
        assertEquals(180L, recovered.earnedBreakSeconds) // 900 / 5
        assertEquals(2, recovered.distractionCount)
        assertEquals("Sesión en curso recuperada", recovered.snackbarMessage)
        assertTrue(bridge.syncCount >= 1)

        vm.finishFlowToReflection()
        runCurrent()
    }

    @Test
    fun `process death recovery restores active break and schedules remaining alarm`() = runTest(testDispatcher) {
        val clock = FakeTimeSource(elapsedMs = 130_000L, wallMs = 1_700_000_130_000L)
        val stateStore = FakeTimerStateStorage(
            PersistedTimerState(
                phase = TimerPhase.BREAK,
                breakTotalSeconds = 300L,
                breakStartElapsed = 10_000L, // 120s elapsed -> 180s remaining
                breakEndWallMillis = 1_700_000_310_000L,
                breakCompletedNotified = false,
            ),
        )
        val bridge = FakeTimerPlatformBridge()
        val feedback = FakeBreakFeedbackNotifier()
        val vm = FlowmodoroViewModel(
            currentUserId = null,
            firestoreRepository = null,
            localDao = FakeFlowSessionDao(),
            preferencesRepository = FakeFlowPreferencesStorage(),
            timerStateStore = stateStore,
            timerBridge = bridge,
            feedbackPlayer = feedback,
            timeSource = clock,
        )
        runCurrent()

        assertEquals(TimerPhase.BREAK, vm.timerState.value.phase)
        assertEquals(180L, vm.timerState.value.breakRemainingSeconds)
        assertEquals(listOf(180L), bridge.scheduledBreakAlarms)
        assertEquals(0, feedback.playCount)

        vm.finishBreakAndReturnIdle()
        runCurrent()
    }

    @Test
    fun `process death recovery fires break feedback once if break already expired while killed`() = runTest(testDispatcher) {
        val clock = FakeTimeSource(elapsedMs = 400_000L, wallMs = 1_700_000_400_000L)
        val stateStore = FakeTimerStateStorage(
            PersistedTimerState(
                phase = TimerPhase.BREAK,
                breakTotalSeconds = 300L,
                breakStartElapsed = 10_000L, // 390s elapsed -> expired 90s ago
                breakEndWallMillis = 1_700_000_310_000L,
                breakCompletedNotified = false,
                savedLocalSessionId = 7L,
            ),
        )
        val dao = FakeFlowSessionDao()
        val feedback = FakeBreakFeedbackNotifier()
        val bridge = FakeTimerPlatformBridge()

        val vm = FlowmodoroViewModel(
            currentUserId = null,
            firestoreRepository = null,
            localDao = dao,
            preferencesRepository = FakeFlowPreferencesStorage(),
            timerStateStore = stateStore,
            timerBridge = bridge,
            feedbackPlayer = feedback,
            timeSource = clock,
        )
        runCurrent()

        assertEquals(TimerPhase.BREAK, vm.timerState.value.phase)
        assertEquals(0L, vm.timerState.value.breakRemainingSeconds)
        assertTrue(vm.timerState.value.breakCompletedNotice)
        assertEquals(1, feedback.playCount)
        assertTrue(stateStore.readState().breakCompletedNotified)
        assertEquals(390L, dao.updatedBreaks[7L])

        // Re-opening again must NOT double-trigger feedback
        val vm2 = FlowmodoroViewModel(
            currentUserId = null,
            firestoreRepository = null,
            localDao = dao,
            preferencesRepository = FakeFlowPreferencesStorage(),
            timerStateStore = stateStore,
            timerBridge = bridge,
            feedbackPlayer = feedback,
            timeSource = clock,
        )
        runCurrent()
        assertEquals(1, feedback.playCount)
        assertTrue(vm2.timerState.value.breakCompletedNotice)
    }

    @Test
    fun `TimerCalculations falls back to wall clock when elapsedRealtime resets after reboot`() {
        val clock = FakeTimeSource(elapsedMs = 5_000L, wallMs = 1_700_000_600_000L)
        val state = PersistedTimerState(
            phase = TimerPhase.FLOWING,
            accumulatedFocusMillis = 120_000L,
            activeSegmentStartElapsed = 900_000L, // Higher than current elapsedMs (reboot happened)
            sessionStartedWallMillis = 1_700_000_000_000L,
        )
        assertEquals(600L, TimerCalculations.computeElapsedFocusSeconds(state, clock))
    }

    private class FakeTimeSource(
        var elapsedMs: Long = 0L,
        var wallMs: Long = 0L,
    ) : TimeSource {
        override fun elapsedRealtime(): Long = elapsedMs
        override fun currentTimeMillis(): Long = wallMs
        fun advanceBy(millis: Long) {
            elapsedMs += millis
            wallMs += millis
        }
    }

    private class FakeTimerStateStorage(
        initial: PersistedTimerState = PersistedTimerState(),
    ) : TimerStateStorage {
        private val flow = MutableStateFlow(initial)
        override val stateFlow: Flow<PersistedTimerState> = flow.asStateFlow()

        override suspend fun readState(): PersistedTimerState = flow.value

        override suspend fun writeState(state: PersistedTimerState) {
            flow.value = state
        }

        override suspend fun updateState(
            transform: (PersistedTimerState) -> PersistedTimerState,
        ): PersistedTimerState {
            var next = flow.value
            flow.update { current ->
                next = transform(current)
                next
            }
            return next
        }

        override suspend fun clearActiveSession(keepContinuousStreakSeconds: Long) {
            updateState { current ->
                PersistedTimerState(
                    phase = TimerPhase.IDLE,
                    categoryRaw = current.categoryRaw,
                    subTag = current.subTag,
                    breakRatioDivisor = current.breakRatioDivisor,
                    continuousFlowStreakSeconds = keepContinuousStreakSeconds,
                )
            }
        }
    }

    private class FakeFlowPreferencesStorage(
        initial: FlowPreferences = FlowPreferences(),
    ) : FlowPreferencesStorage {
        private val flow = MutableStateFlow(initial)
        override val preferences: Flow<FlowPreferences> = flow.asStateFlow()

        override suspend fun setBreakRatioDivisor(divisor: Int) {
            flow.update { it.copy(breakRatioDivisor = divisor) }
        }

        override suspend fun setDailyGoalMinutes(minutes: Int) {
            flow.update { it.copy(dailyGoalMinutes = minutes) }
        }

        override suspend fun setHapticOnBreakEnd(enabled: Boolean) {
            flow.update { it.copy(hapticOnBreakEnd = enabled) }
        }

        override suspend fun setSoundOnBreakEnd(enabled: Boolean) {
            flow.update { it.copy(soundOnBreakEnd = enabled) }
        }

        override suspend fun setSelectedCategory(category: String, defaultTag: String) {
            flow.update { it.copy(selectedCategory = category, selectedSubTag = defaultTag) }
        }

        override suspend fun setSelectedSubTag(subTag: String) {
            flow.update { it.copy(selectedSubTag = subTag) }
        }

        override suspend fun addCustomTag(tag: String) {
            flow.update { it.copy(customTags = (it.customTags + tag).distinct(), selectedSubTag = tag) }
        }

        override suspend fun removeCustomTag(tag: String) {
            flow.update { it.copy(customTags = it.customTags.filterNot { t -> t.equals(tag, ignoreCase = true) }) }
        }

        override suspend fun setSkipSignIn(skip: Boolean) {
            flow.update { it.copy(skipSignIn = skip) }
        }
    }

    private class FakeTimerPlatformBridge : TimerPlatformBridge {
        var syncCount = 0
        var stopCount = 0
        val scheduledBreakAlarms = mutableListOf<Long>()
        var cancelledAlarmCount = 0
        var cancelledBreakNotifCount = 0

        override fun syncForegroundTimer() {
            syncCount++
        }

        override fun stopForegroundTimer() {
            stopCount++
        }

        override fun scheduleBreakAlarm(remainingSeconds: Long) {
            scheduledBreakAlarms += remainingSeconds
        }

        override fun cancelBreakAlarm() {
            cancelledAlarmCount++
        }

        override fun cancelBreakCompletedNotification() {
            cancelledBreakNotifCount++
        }
    }

    private class FakeFlowSessionDao : FlowSessionDao {
        private val sessions = MutableStateFlow<List<FlowSessionEntity>>(emptyList())
        private var nextId = 1L
        val updatedBreaks = mutableMapOf<Long, Long>()

        override fun observeAllSessions(): Flow<List<FlowSessionEntity>> = sessions.asStateFlow()

        override suspend fun insertSession(session: FlowSessionEntity): Long {
            val id = nextId++
            sessions.update { it + session.copy(id = id) }
            return id
        }

        override suspend fun updateSession(session: FlowSessionEntity) {
            sessions.update { list -> list.map { if (it.id == session.id) session else it } }
        }

        override suspend fun updateActualBreak(sessionId: Long, actualBreakSeconds: Long) {
            updatedBreaks[sessionId] = actualBreakSeconds
        }

        override suspend fun deleteSessionById(sessionId: Long) {
            sessions.update { list -> list.filterNot { it.id == sessionId } }
        }

        override suspend fun clearAllSessions() {
            sessions.value = emptyList()
        }
    }

    private class FakeBreakFeedbackNotifier : BreakFeedbackNotifier {
        var playCount = 0
        override fun playBreakFinishedFeedback(enableHaptic: Boolean, enableSound: Boolean) {
            playCount++
        }
    }
}
