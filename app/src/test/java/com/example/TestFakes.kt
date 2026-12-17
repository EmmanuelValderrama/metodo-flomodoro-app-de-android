package com.example

import com.example.data.local.FlowSessionDao
import com.example.data.local.FlowSessionEntity
import com.example.data.local.SyncStatus
import com.example.data.preferences.FlowPreferences
import com.example.data.preferences.FlowPreferencesStorage
import com.example.data.preferences.PersistedTimerState
import com.example.data.preferences.TimerStateStorage
import com.example.data.remote.RemoteFlowSessionSync
import com.example.data.remote.RemoteSessionsSnapshot
import com.example.data.repository.SessionRepository
import com.example.domain.FlowLocations
import com.example.domain.FlowSession
import com.example.service.TimerPlatformBridge
import com.example.ui.TimerPhase
import com.example.util.BreakFeedbackNotifier
import com.example.util.TimeSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class FakeTimeSource(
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

internal class FakeTimerStateStorage(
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

internal class FakeFlowPreferencesStorage(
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

    override suspend fun setTimerAnimation(animationId: String) {
        flow.update { it.copy(timerAnimation = animationId) }
    }

    override suspend fun setLastLocation(location: String) {
        val clean = location.trim().take(FlowLocations.MAX_LOCATION_LENGTH)
        flow.update { prefs ->
            val updatedSaved = if (clean.isNotEmpty() &&
                FlowLocations.DEFAULT_LOCATIONS.none { it.equals(clean, ignoreCase = true) } &&
                prefs.savedLocations.none { it.equals(clean, ignoreCase = true) }
            ) {
                prefs.savedLocations + clean
            } else {
                prefs.savedLocations
            }
            prefs.copy(
                lastLocation = clean,
                savedLocations = updatedSaved,
                dismissedLocations = prefs.dismissedLocations - clean.lowercase(),
            )
        }
    }

    override suspend fun addSavedLocation(location: String) {
        setLastLocation(location)
    }

    override suspend fun removeSavedLocation(location: String) {
        val clean = location.trim()
        if (clean.isEmpty()) return
        flow.update { prefs ->
            prefs.copy(
                savedLocations = prefs.savedLocations.filterNot { it.equals(clean, ignoreCase = true) },
                dismissedLocations = prefs.dismissedLocations + clean.lowercase(),
                lastLocation = if (prefs.lastLocation.equals(clean, ignoreCase = true)) "" else prefs.lastLocation,
            )
        }
    }
}

internal class FakeTimerPlatformBridge : TimerPlatformBridge {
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

internal class FakeRemoteFlowSessionSync(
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

internal class FakeFlowSessionDao : FlowSessionDao {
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

internal class FakeBreakFeedbackNotifier : BreakFeedbackNotifier {
    var playCount = 0
    override fun playBreakFinishedFeedback(enableHaptic: Boolean, enableSound: Boolean) {
        playCount++
    }
}

internal class FailingToggleSessionRepository(
    private val delegate: SessionRepository,
    var shouldFailSaves: Boolean = true,
) : SessionRepository {
    override val sessions: Flow<List<FlowSession>> = delegate.sessions
    override fun startSync(scope: CoroutineScope) = delegate.startSync(scope)

    override suspend fun saveSession(session: FlowSession): Long {
        if (shouldFailSaves) {
            throw IllegalStateException("Disk full simulation")
        }
        return delegate.saveSession(session)
    }

    override suspend fun updateActualBreak(
        localSessionId: Long?,
        remoteSessionId: String?,
        actualBreakSeconds: Long,
    ) = delegate.updateActualBreak(localSessionId, remoteSessionId, actualBreakSeconds)

    override suspend fun deleteSession(session: FlowSession) = delegate.deleteSession(session)
    override suspend fun syncPending() = delegate.syncPending()
}
