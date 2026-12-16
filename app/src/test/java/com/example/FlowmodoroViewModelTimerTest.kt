package com.example

import com.example.data.local.FlowSessionEntity
import com.example.data.local.SyncStatus
import com.example.data.preferences.PersistedTimerState
import com.example.data.remote.FirestoreFlowSession
import com.example.data.repository.LocalSessionRepository
import com.example.data.repository.SyncedSessionRepository
import com.example.domain.FlowCategory
import com.example.service.TimerCalculations
import com.example.ui.FlowmodoroViewModel
import com.example.ui.TimerPhase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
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
            sessionRepository = LocalSessionRepository(dao),
            preferencesRepository = prefs,
            timerStateStore = stateStore,
            timerBridge = bridge,
            feedbackPlayer = feedback,
            timeSource = clock,
            computationDispatcher = testDispatcher,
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
            accumulatedFocusMillis = 600_000L,
            activeSegmentStartElapsed = 10_000L,
            sessionStartedWallMillis = 1_700_000_000_000L,
            distractionCount = 2,
            distractionNotes = listOf("Revisar mensaje"),
        )
        val stateStore = FakeTimerStateStorage(initialPersisted)
        val bridge = FakeTimerPlatformBridge()
        val vm = FlowmodoroViewModel(
            sessionRepository = LocalSessionRepository(FakeFlowSessionDao()),
            preferencesRepository = FakeFlowPreferencesStorage(),
            timerStateStore = stateStore,
            timerBridge = bridge,
            feedbackPlayer = FakeBreakFeedbackNotifier(),
            timeSource = clock,
            computationDispatcher = testDispatcher,
        )
        runCurrent()

        val recovered = vm.timerState.value
        assertEquals(TimerPhase.FLOWING, recovered.phase)
        assertEquals("Repaso de algoritmos", recovered.taskTitle)
        assertEquals(900L, recovered.elapsedFocusSeconds)
        assertEquals(180L, recovered.earnedBreakSeconds)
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
                breakStartElapsed = 10_000L,
                breakEndWallMillis = 1_700_000_310_000L,
                breakCompletedNotified = false,
            ),
        )
        val bridge = FakeTimerPlatformBridge()
        val feedback = FakeBreakFeedbackNotifier()
        val vm = FlowmodoroViewModel(
            sessionRepository = LocalSessionRepository(FakeFlowSessionDao()),
            preferencesRepository = FakeFlowPreferencesStorage(),
            timerStateStore = stateStore,
            timerBridge = bridge,
            feedbackPlayer = feedback,
            timeSource = clock,
            computationDispatcher = testDispatcher,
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
                breakStartElapsed = 10_000L,
                breakEndWallMillis = 1_700_000_310_000L,
                breakCompletedNotified = false,
                savedLocalSessionId = 7L,
            ),
        )
        val dao = FakeFlowSessionDao()
        val feedback = FakeBreakFeedbackNotifier()
        val bridge = FakeTimerPlatformBridge()

        val vm = FlowmodoroViewModel(
            sessionRepository = LocalSessionRepository(dao),
            preferencesRepository = FakeFlowPreferencesStorage(),
            timerStateStore = stateStore,
            timerBridge = bridge,
            feedbackPlayer = feedback,
            timeSource = clock,
            computationDispatcher = testDispatcher,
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
            sessionRepository = LocalSessionRepository(dao),
            preferencesRepository = FakeFlowPreferencesStorage(),
            timerStateStore = stateStore,
            timerBridge = bridge,
            feedbackPlayer = feedback,
            timeSource = clock,
            computationDispatcher = testDispatcher,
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
            activeSegmentStartElapsed = 900_000L,
            sessionStartedWallMillis = 1_700_000_000_000L,
        )
        assertEquals(600L, TimerCalculations.computeElapsedFocusSeconds(state, clock))
    }

    @Test
    fun `saveAndStartBreak transitions immediately offline without waiting for Firestore`() = runTest(testDispatcher) {
        val clock = FakeTimeSource(elapsedMs = 10_000L, wallMs = 1_700_000_000_000L)
        val dao = FakeFlowSessionDao()
        val hangingGate = CompletableDeferred<Unit>()
        val remote = FakeRemoteFlowSessionSync(syncGate = hangingGate)
        val vm = FlowmodoroViewModel(
            sessionRepository = SyncedSessionRepository("user_1", dao, remote),
            preferencesRepository = FakeFlowPreferencesStorage(),
            timerStateStore = FakeTimerStateStorage(),
            timerBridge = FakeTimerPlatformBridge(),
            feedbackPlayer = FakeBreakFeedbackNotifier(),
            timeSource = clock,
            computationDispatcher = testDispatcher,
        )
        runCurrent()

        vm.startFlow()
        runCurrent()
        clock.advanceBy(300_000L)
        vm.finishFlowToReflection()
        runCurrent()
        assertEquals(TimerPhase.REFLECTION, vm.timerState.value.phase)

        vm.saveAndStartBreak()
        runCurrent()

        assertEquals(TimerPhase.BREAK, vm.timerState.value.phase)
        assertEquals(false, vm.timerState.value.isSavingSession)
        assertEquals(1, dao.snapshotList().size)
        assertEquals(SyncStatus.PENDING_UPLOAD, dao.snapshotList().first().syncStatus)
        assertEquals("user_1", dao.snapshotList().first().ownerUserId)

        hangingGate.complete(Unit)
        runCurrent()
        assertEquals(SyncStatus.SYNCED, dao.snapshotList().first().syncStatus)
        assertEquals(1, remote.uploadedDocs.size)

        vm.finishBreakAndReturnIdle()
        runCurrent()
    }

    @Test
    fun `double tapping saveAndStartBreak or saveWithoutBreak persists only one session`() = runTest(testDispatcher) {
        val clock = FakeTimeSource(elapsedMs = 10_000L, wallMs = 1_700_000_000_000L)
        val dao = FakeFlowSessionDao()
        val remote = FakeRemoteFlowSessionSync()
        val vm = FlowmodoroViewModel(
            sessionRepository = SyncedSessionRepository("user_1", dao, remote),
            preferencesRepository = FakeFlowPreferencesStorage(),
            timerStateStore = FakeTimerStateStorage(),
            timerBridge = FakeTimerPlatformBridge(),
            feedbackPlayer = FakeBreakFeedbackNotifier(),
            timeSource = clock,
            computationDispatcher = testDispatcher,
        )
        runCurrent()

        vm.startFlow()
        runCurrent()
        clock.advanceBy(180_000L)
        vm.finishFlowToReflection()
        runCurrent()

        vm.saveAndStartBreak()
        vm.saveAndStartBreak()
        vm.saveWithoutBreak()
        runCurrent()

        assertEquals(TimerPhase.BREAK, vm.timerState.value.phase)
        assertEquals(1, dao.snapshotList().size)
        assertEquals(1, remote.uploadedDocs.size)

        vm.finishBreakAndReturnIdle()
        runCurrent()

        vm.startFlow()
        runCurrent()
        clock.advanceBy(120_000L)
        vm.finishFlowToReflection()
        runCurrent()

        vm.saveWithoutBreak()
        vm.saveWithoutBreak()
        vm.saveAndStartBreak()
        runCurrent()

        assertEquals(TimerPhase.IDLE, vm.timerState.value.phase)
        assertEquals(2, dao.snapshotList().size)
        assertEquals(2, remote.uploadedDocs.size)
    }

    @Test
    fun `migrateLocalRoomSessionsIfAny is idempotent across repeated invocations`() = runTest(testDispatcher) {
        val dao = FakeFlowSessionDao()
        dao.insertSession(
            FlowSessionEntity(
                remoteId = "guest_uuid_1",
                ownerUserId = "",
                syncStatus = SyncStatus.PENDING_UPLOAD,
                taskTitle = "Lectura profunda",
                category = "STUDY",
                subTag = "Lectura",
                startedAtMillis = 1_000L,
                endedAtMillis = 61_000L,
                focusSeconds = 60L,
                earnedBreakSeconds = 30L,
                actualBreakSeconds = 30L,
                breakRatioDivisor = 5,
                focusQuality = 5,
                distractionCount = 0,
                notes = "",
            ),
        )
        val remote = FakeRemoteFlowSessionSync()

        remote.migrateLocalRoomSessionsIfAny("user_abc", dao)
        remote.migrateLocalRoomSessionsIfAny("user_abc", dao)
        remote.migrateLocalRoomSessionsIfAny("user_abc", dao)

        assertEquals(1, remote.uploadedDocs.size)
        assertEquals(1, remote.uploadWriteOperations)
        val row = dao.snapshotList().single()
        assertEquals("user_abc", row.ownerUserId)
        assertEquals(SyncStatus.SYNCED, row.syncStatus)
    }

    @Test
    fun `statsSummary computes off main thread and reflects saved sessions`() = runTest(testDispatcher) {
        val clock = FakeTimeSource(elapsedMs = 10_000L, wallMs = 1_700_000_000_000L)
        val dao = FakeFlowSessionDao()
        val vm = FlowmodoroViewModel(
            sessionRepository = LocalSessionRepository(dao),
            preferencesRepository = FakeFlowPreferencesStorage(),
            timerStateStore = FakeTimerStateStorage(),
            timerBridge = FakeTimerPlatformBridge(),
            feedbackPlayer = FakeBreakFeedbackNotifier(),
            timeSource = clock,
            computationDispatcher = testDispatcher,
        )

        val collectJob = backgroundScope.launch {
            vm.statsSummary.collect { }
        }
        runCurrent()

        vm.addManualSession(
            taskTitle = "Repaso arquitectura",
            category = FlowCategory.WORK,
            subTag = "Código",
            focusMinutes = 25,
            breakMinutes = 5,
            focusQuality = 5,
            notes = "",
        )
        runCurrent()

        assertEquals(1, vm.statsSummary.value.sessionCount)
        assertEquals(1500L, vm.statsSummary.value.totalFocusSeconds)
        collectJob.cancel()
    }

    @Test
    fun `FirestoreFlowSession toDomain produces collision-free stableKey even when IDs share hashCode`() {
        assertEquals("Aa".hashCode(), "BB".hashCode())
        val first = FirestoreFlowSession(id = "Aa", taskTitle = "Primera").toDomain()
        val second = FirestoreFlowSession(id = "BB", taskTitle = "Segunda").toDomain()

        assertEquals(0L, first.id)
        assertEquals(0L, second.id)
        assertNotEquals(first.stableKey, second.stableKey)
    }
}
