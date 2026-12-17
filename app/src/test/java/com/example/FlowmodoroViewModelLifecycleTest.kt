package com.example

import com.example.data.repository.LocalSessionRepository
import com.example.domain.FlowCategory
import com.example.ui.FlowmodoroViewModel
import com.example.ui.TimerPhase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FlowmodoroViewModelLifecycleTest {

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
    fun `complete lifecycle IDLE to FLOWING to PAUSED to REFLECTION to BREAK to IDLE persists session and break`() = runTest(testDispatcher) {
        val clock = FakeTimeSource(elapsedMs = 1_000L, wallMs = 1_700_000_000_000L)
        val dao = FakeFlowSessionDao()
        val stateStore = FakeTimerStateStorage()
        val bridge = FakeTimerPlatformBridge()
        val vm = FlowmodoroViewModel(
            sessionRepository = LocalSessionRepository(dao),
            preferencesRepository = FakeFlowPreferencesStorage(),
            timerStateStore = stateStore,
            timerBridge = bridge,
            feedbackPlayer = FakeBreakFeedbackNotifier(),
            timeSource = clock,
            computationDispatcher = testDispatcher,
        )
        runCurrent()

        // IDLE setup
        assertEquals(TimerPhase.IDLE, vm.timerState.value.phase)
        vm.selectCategory(FlowCategory.WORK)
        vm.selectSubTag("Código")
        vm.updateTaskTitle("Refactor repositorio")
        runCurrent()

        // IDLE -> FLOWING
        vm.startFlow()
        runCurrent()
        assertEquals(TimerPhase.FLOWING, vm.timerState.value.phase)

        // Focus 10m + log a distraction
        clock.advanceBy(600_000L)
        vm.logDistraction("Responder correo")
        runCurrent()
        assertEquals(1, vm.timerState.value.distractionCount)
        assertEquals(listOf("Responder correo"), vm.timerState.value.distractionNotes)

        // FLOWING -> PAUSED (elapsed = 600s)
        vm.pauseFlow()
        runCurrent()
        assertEquals(TimerPhase.PAUSED, vm.timerState.value.phase)
        assertEquals(600L, vm.timerState.value.elapsedFocusSeconds)

        // Wait 5m while paused -> focus time stays 600s
        clock.advanceBy(300_000L)

        // PAUSED -> FLOWING -> focus another 5m (total = 900s -> 180s earned break at 1:5)
        vm.resumeFlow()
        runCurrent()
        clock.advanceBy(300_000L)

        // FLOWING -> REFLECTION
        vm.finishFlowToReflection()
        runCurrent()
        val reflection = vm.timerState.value
        assertEquals(TimerPhase.REFLECTION, reflection.phase)
        assertEquals(900L, reflection.elapsedFocusSeconds)
        assertEquals(180L, reflection.earnedBreakSeconds)
        assertTrue(reflection.reflectionNotes.contains("Responder correo"))

        vm.updateReflectionQuality(5)
        vm.updateReflectionNotes("Sin bloqueos técnicos")
        vm.addCustomLocation("Sala Silenciosa")
        runCurrent()

        // REFLECTION -> BREAK
        vm.saveAndStartBreak()
        runCurrent()
        assertEquals(TimerPhase.BREAK, vm.timerState.value.phase)
        assertEquals(180L, vm.timerState.value.breakTotalSeconds)
        assertEquals(180L, vm.timerState.value.breakRemainingSeconds)
        assertEquals(1, dao.snapshotList().size)
        assertEquals(5, dao.snapshotList().single().focusQuality)
        assertEquals(1, dao.snapshotList().single().distractionCount)
        assertEquals("Sala Silenciosa", dao.snapshotList().single().location)

        // Advance 2m into the 3m break, then finish early -> BREAK -> IDLE
        clock.advanceBy(120_000L)
        vm.finishBreakAndReturnIdle()
        runCurrent()

        val backToIdle = vm.timerState.value
        assertEquals(TimerPhase.IDLE, backToIdle.phase)
        assertEquals(900L, backToIdle.continuousFlowStreakSeconds) // break < 15m keeps streak
        assertEquals(120L, dao.updatedBreaks[dao.snapshotList().single().id])
        assertTrue(bridge.cancelledAlarmCount >= 1)
        assertTrue(bridge.stopCount >= 2)
    }

    @Test
    fun `extendBreakTwoMinutes adds 120s and restarts countdown after break expires`() = runTest(testDispatcher) {
        val clock = FakeTimeSource(elapsedMs = 10_000L, wallMs = 1_700_000_000_000L)
        val dao = FakeFlowSessionDao()
        val bridge = FakeTimerPlatformBridge()
        val feedback = FakeBreakFeedbackNotifier()
        val vm = FlowmodoroViewModel(
            sessionRepository = LocalSessionRepository(dao),
            preferencesRepository = FakeFlowPreferencesStorage(),
            timerStateStore = FakeTimerStateStorage(),
            timerBridge = bridge,
            feedbackPlayer = feedback,
            timeSource = clock,
            computationDispatcher = testDispatcher,
        )
        runCurrent()

        vm.startFlow()
        runCurrent()
        clock.advanceBy(150_000L) // 150s focus -> 30s earned break
        vm.finishFlowToReflection()
        runCurrent()
        vm.saveAndStartBreak()
        runCurrent()
        assertEquals(TimerPhase.BREAK, vm.timerState.value.phase)
        assertEquals(30L, vm.timerState.value.breakRemainingSeconds)

        // Extend while running (+120s -> total 150s, remaining 150s)
        vm.extendBreakTwoMinutes()
        runCurrent()
        assertEquals(150L, vm.timerState.value.breakTotalSeconds)
        assertEquals(150L, vm.timerState.value.breakRemainingSeconds)
        assertFalse(vm.timerState.value.breakCompletedNotice)
        assertEquals(listOf(30L, 150L), bridge.scheduledBreakAlarms)

        // Finish break timer completely and extend again (+120s -> remaining 120s)
        clock.advanceBy(150_000L)
        vm.extendBreakTwoMinutes()
        runCurrent()
        assertEquals(270L, vm.timerState.value.breakTotalSeconds)
        assertEquals(120L, vm.timerState.value.breakRemainingSeconds)
        assertFalse(vm.timerState.value.breakCompletedNotice)

        vm.finishBreakAndReturnIdle()
        runCurrent()
        assertEquals(TimerPhase.IDLE, vm.timerState.value.phase)
        assertEquals(150L, dao.updatedBreaks[dao.snapshotList().single().id])
    }

    @Test
    fun `discardCurrentSession resets to IDLE without saving and preserves preferences and streak`() = runTest(testDispatcher) {
        val clock = FakeTimeSource(elapsedMs = 10_000L, wallMs = 1_700_000_000_000L)
        val dao = FakeFlowSessionDao()
        val stateStore = FakeTimerStateStorage()
        val bridge = FakeTimerPlatformBridge()
        val vm = FlowmodoroViewModel(
            sessionRepository = LocalSessionRepository(dao),
            preferencesRepository = FakeFlowPreferencesStorage(),
            timerStateStore = stateStore,
            timerBridge = bridge,
            feedbackPlayer = FakeBreakFeedbackNotifier(),
            timeSource = clock,
            computationDispatcher = testDispatcher,
        )
        runCurrent()

        vm.selectCategory(FlowCategory.STUDY)
        vm.selectSubTag("Práctica")
        vm.setBreakRatioDivisor(4)
        vm.startFlow()
        runCurrent()
        clock.advanceBy(240_000L) // 4m
        vm.finishFlowToReflection()
        runCurrent()
        assertEquals(TimerPhase.REFLECTION, vm.timerState.value.phase)
        assertEquals(240L, vm.timerState.value.continuousFlowStreakSeconds)

        vm.discardCurrentSession()
        runCurrent()

        val idle = vm.timerState.value
        assertEquals(TimerPhase.IDLE, idle.phase)
        assertEquals(FlowCategory.STUDY, idle.category)
        assertEquals("Práctica", idle.subTag)
        assertEquals(4, idle.breakRatioDivisor)
        assertEquals(240L, idle.continuousFlowStreakSeconds)
        assertEquals("Bloque descartado", idle.snackbarMessage)
        assertTrue(dao.snapshotList().isEmpty())
        assertEquals(TimerPhase.IDLE, stateStore.readState().phase)
        assertTrue(bridge.cancelledAlarmCount >= 1)
        assertTrue(bridge.stopCount >= 2)
    }

    @Test
    fun `failed save keeps REFLECTION phase resets isSavingSession and succeeds on retry`() = runTest(testDispatcher) {
        val clock = FakeTimeSource(elapsedMs = 10_000L, wallMs = 1_700_000_000_000L)
        val dao = FakeFlowSessionDao()
        val failingRepo = FailingToggleSessionRepository(LocalSessionRepository(dao), shouldFailSaves = true)
        val vm = FlowmodoroViewModel(
            sessionRepository = failingRepo,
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

        // Fail on saveAndStartBreak
        vm.saveAndStartBreak()
        runCurrent()
        assertEquals(TimerPhase.REFLECTION, vm.timerState.value.phase)
        assertFalse(vm.timerState.value.isSavingSession)
        assertTrue(vm.timerState.value.snackbarMessage?.contains("Disk full simulation") == true)
        assertTrue(dao.snapshotList().isEmpty())

        // Fail on saveWithoutBreak
        vm.clearSnackbar()
        vm.saveWithoutBreak()
        runCurrent()
        assertEquals(TimerPhase.REFLECTION, vm.timerState.value.phase)
        assertFalse(vm.timerState.value.isSavingSession)
        assertTrue(vm.timerState.value.snackbarMessage?.contains("Disk full simulation") == true)
        assertTrue(dao.snapshotList().isEmpty())

        // Recover repository and retry saveWithoutBreak -> succeeds
        failingRepo.shouldFailSaves = false
        vm.saveWithoutBreak()
        runCurrent()
        assertEquals(TimerPhase.IDLE, vm.timerState.value.phase)
        assertEquals("Sesión guardada", vm.timerState.value.snackbarMessage)
        assertEquals(1, dao.snapshotList().size)
    }

    @Test
    fun `saved reflection location is remembered and prefilled on subsequent sessions`() = runTest(testDispatcher) {
        val clock = FakeTimeSource(elapsedMs = 1_000L, wallMs = 1_700_000_000_000L)
        val dao = FakeFlowSessionDao()
        val prefs = FakeFlowPreferencesStorage()
        val vm = FlowmodoroViewModel(
            sessionRepository = LocalSessionRepository(dao),
            preferencesRepository = prefs,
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
        assertEquals("", vm.timerState.value.reflectionLocation)

        vm.addCustomLocation("Sala Norte")
        vm.saveWithoutBreak()
        runCurrent()
        assertEquals("Sala Norte", dao.snapshotList().single().location)

        // Start a second session and verify "Sala Norte" is automatically pre-filled on reflection
        vm.startFlow()
        runCurrent()
        clock.advanceBy(180_000L)
        vm.finishFlowToReflection()
        runCurrent()
        assertEquals("Sala Norte", vm.timerState.value.reflectionLocation)
    }
}
