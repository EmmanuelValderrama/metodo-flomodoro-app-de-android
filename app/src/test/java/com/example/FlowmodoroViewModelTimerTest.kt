package com.example

import com.example.data.local.FlowSessionDao
import com.example.data.local.FlowSessionEntity
import com.example.data.local.SyncStatus
import com.example.data.preferences.FlowPreferences
import com.example.data.preferences.FlowPreferencesStorage
import com.example.data.preferences.PersistedTimerState
import com.example.data.preferences.TimerStateStorage
import com.example.data.remote.FirestoreFlowSession
import com.example.data.remote.RemoteFlowSessionSync
import com.example.data.remote.RemoteSessionsSnapshot
import com.example.data.repository.LocalSessionRepository
import com.example.data.repository.SyncedSessionRepository
import com.example.domain.FlowCategory
import com.example.service.TimerCalculations
import com.example.service.TimerPlatformBridge
import com.example.ui.FlowmodoroViewModel
import com.example.ui.TimerPhase
import com.example.util.BreakFeedbackNotifier
import com.example.util.TimeSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
        // "Aa" and "BB" have the exact same String.hashCode() (2112)
        assertEquals("Aa".hashCode(), "BB".hashCode())
        val first = FirestoreFlowSession(id = "Aa", taskTitle = "Primera").toDomain()
        val second = FirestoreFlowSession(id = "BB", taskTitle = "Segunda").toDomain()

        assertEquals(0L, first.id)
        assertEquals(0L, second.id)
        assertNotEquals(first.stableKey, second.stableKey)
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

    private class FakeRemoteFlowSessionSync(
        private val syncGate: CompletableDeferred<Unit>? = null,
    ) : RemoteFlowSessionSync {
        private val mutex = Mutex()
        private val snapshotFlow = MutableStateFlow(RemoteSessionsSnapshot(emptyList(), isFromCache = true))
        val uploadedDocs = linkedMapOf<String, FlowSessionEntity>()
        var uploadWriteOperations = 0

        override fun observeRemoteSnapshots(userId: String): Flow<RemoteSessionsSnapshot> = snapshotFlow.asStateFlow()

        override suspend fun migrateLocalRoomSessionsIfAny(
            userId: String,
            localDao: FlowSessionDao,
        ): Result<Unit> {
            syncGate?.await()
            return mutex.withLock {
                localDao.claimGuestSessions(userId)
                val pending = localDao.getSessionsNeedingSync(userId)
                for (entity in pending) {
                    val rid = entity.remoteId.ifBlank { "auto_${entity.id}" }
                    when (entity.syncStatus) {
                        SyncStatus.PENDING_DELETE -> {
                            uploadedDocs.remove(rid)
                            localDao.deleteSessionById(entity.id)
                        }
                        SyncStatus.PENDING_BREAK_UPDATE -> {
                            val prev = uploadedDocs[rid]
                            if (prev != null) {
                                uploadedDocs[rid] = prev.copy(actualBreakSeconds = entity.actualBreakSeconds)
                            } else {
                                uploadedDocs[rid] = entity.copy(remoteId = rid, ownerUserId = userId)
                                uploadWriteOperations++
                            }
                            localDao.markSyncState(entity.id, userId, SyncStatus.SYNCED)
                        }
                        else -> {
                            if (!uploadedDocs.containsKey(rid)) {
                                uploadedDocs[rid] = entity.copy(remoteId = rid, ownerUserId = userId)
                                uploadWriteOperations++
                            }
                            localDao.markSyncState(entity.id, userId, SyncStatus.SYNCED)
                        }
                    }
                }
                Result.success(Unit)
            }
        }

        override suspend fun reconcileRemoteSnapshot(
            userId: String,
            snapshot: RemoteSessionsSnapshot,
            localDao: FlowSessionDao,
        ) = Unit
    }

    private class FakeFlowSessionDao : FlowSessionDao {
        private val sessions = MutableStateFlow<List<FlowSessionEntity>>(emptyList())
        private var nextId = 1L
        val updatedBreaks = mutableMapOf<Long, Long>()

        fun snapshotList(): List<FlowSessionEntity> = sessions.value

        override fun observeAllSessions(): Flow<List<FlowSessionEntity>> =
            sessions.map { list -> list.filter { it.syncStatus != SyncStatus.PENDING_DELETE } }

        override fun observeActiveSessionsForUser(userId: String): Flow<List<FlowSessionEntity>> =
            sessions.map { list ->
                list.filter {
                    (it.ownerUserId == userId || it.ownerUserId.isEmpty()) &&
                        it.syncStatus != SyncStatus.PENDING_DELETE
                }
            }

        override suspend fun insertSession(session: FlowSessionEntity): Long {
            val id = nextId++
            sessions.update { it + session.copy(id = id) }
            return id
        }

        override suspend fun updateSession(session: FlowSessionEntity) {
            sessions.update { list -> list.map { if (it.id == session.id) session else it } }
        }

        override suspend fun getSessionById(sessionId: Long): FlowSessionEntity? =
            sessions.value.firstOrNull { it.id == sessionId }

        override suspend fun getSessionByRemoteId(remoteId: String): FlowSessionEntity? =
            sessions.value.firstOrNull { it.remoteId == remoteId }

        override suspend fun getSessionsNeedingSync(userId: String): List<FlowSessionEntity> =
            sessions.value.filter {
                (it.ownerUserId == userId || it.ownerUserId.isEmpty()) &&
                    it.syncStatus != SyncStatus.SYNCED
            }

        override suspend fun getAllSessionsForOwner(userId: String): List<FlowSessionEntity> =
            sessions.value.filter { it.ownerUserId == userId }

        override suspend fun claimGuestSessions(userId: String) {
            sessions.update { list ->
                list.map { if (it.ownerUserId.isEmpty()) it.copy(ownerUserId = userId) else it }
            }
        }

        override suspend fun assignRemoteId(sessionId: Long, remoteId: String) {
            sessions.update { list ->
                list.map { if (it.id == sessionId) it.copy(remoteId = remoteId) else it }
            }
        }

        override suspend fun markSyncState(sessionId: Long, userId: String, syncStatus: String) {
            sessions.update { list ->
                list.map {
                    if (it.id == sessionId) it.copy(ownerUserId = userId, syncStatus = syncStatus) else it
                }
            }
        }

        override suspend fun updateActualBreakPendingSync(sessionId: Long, actualBreakSeconds: Long) {
            updatedBreaks[sessionId] = actualBreakSeconds
            sessions.update { list ->
                list.map {
                    if (it.id == sessionId) {
                        val nextStatus = when (it.syncStatus) {
                            SyncStatus.PENDING_UPLOAD -> SyncStatus.PENDING_UPLOAD
                            SyncStatus.PENDING_DELETE -> SyncStatus.PENDING_DELETE
                            else -> SyncStatus.PENDING_BREAK_UPDATE
                        }
                        it.copy(actualBreakSeconds = actualBreakSeconds, syncStatus = nextStatus)
                    } else {
                        it
                    }
                }
            }
        }

        override suspend fun updateActualBreakPendingSyncByRemoteId(remoteId: String, actualBreakSeconds: Long) {
            sessions.update { list ->
                list.map {
                    if (it.remoteId == remoteId) {
                        updatedBreaks[it.id] = actualBreakSeconds
                        val nextStatus = when (it.syncStatus) {
                            SyncStatus.PENDING_UPLOAD -> SyncStatus.PENDING_UPLOAD
                            SyncStatus.PENDING_DELETE -> SyncStatus.PENDING_DELETE
                            else -> SyncStatus.PENDING_BREAK_UPDATE
                        }
                        it.copy(actualBreakSeconds = actualBreakSeconds, syncStatus = nextStatus)
                    } else {
                        it
                    }
                }
            }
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
