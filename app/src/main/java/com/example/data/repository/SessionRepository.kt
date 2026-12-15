package com.example.data.repository

import android.util.Log
import com.example.data.local.FlowSessionDao
import com.example.data.local.SyncStatus
import com.example.data.remote.RemoteFlowSessionSync
import com.example.domain.FlowSession
import com.example.domain.toDomain
import com.example.domain.toEntity
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

interface SessionRepository {
    val sessions: Flow<List<FlowSession>>
    fun startSync(scope: CoroutineScope)
    suspend fun saveSession(session: FlowSession): Long
    suspend fun updateActualBreak(
        localSessionId: Long?,
        remoteSessionId: String?,
        actualBreakSeconds: Long,
    )
    suspend fun deleteSession(session: FlowSession)
    suspend fun syncPending()
}

class LocalSessionRepository(
    private val localDao: FlowSessionDao,
) : SessionRepository {

    override val sessions: Flow<List<FlowSession>> =
        localDao.observeActiveSessionsForUser("")
            .map { entities -> entities.map { it.toDomain() } }

    override fun startSync(scope: CoroutineScope) = Unit

    override suspend fun saveSession(session: FlowSession): Long {
        return localDao.insertSession(
            session.toEntity(
                ownerUserId = "",
                syncStatus = SyncStatus.PENDING_UPLOAD,
            ),
        )
    }

    override suspend fun updateActualBreak(
        localSessionId: Long?,
        remoteSessionId: String?,
        actualBreakSeconds: Long,
    ) {
        if (localSessionId != null) {
            localDao.updateActualBreakPendingSync(localSessionId, actualBreakSeconds)
        } else if (!remoteSessionId.isNullOrBlank()) {
            localDao.updateActualBreakPendingSyncByRemoteId(remoteSessionId, actualBreakSeconds)
        }
    }

    override suspend fun deleteSession(session: FlowSession) {
        localDao.deleteSessionById(session.id)
    }

    override suspend fun syncPending() = Unit
}

class SyncedSessionRepository(
    private val userId: String,
    private val localDao: FlowSessionDao,
    private val remoteSync: RemoteFlowSessionSync,
) : SessionRepository {

    override val sessions: Flow<List<FlowSession>> =
        localDao.observeActiveSessionsForUser(userId)
            .map { entities -> entities.map { it.toDomain() } }

    override fun startSync(scope: CoroutineScope) {
        scope.launch {
            remoteSync.migrateLocalRoomSessionsIfAny(userId, localDao)
        }
        scope.launch {
            remoteSync.observeRemoteSnapshots(userId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Error observing Firestore snapshots", firestoreError ?: error)
                }
                .collect { snapshot ->
                    remoteSync.reconcileRemoteSnapshot(userId, snapshot, localDao)
                }
        }
    }

    override suspend fun saveSession(session: FlowSession): Long {
        return localDao.insertSession(
            session.toEntity(
                ownerUserId = userId,
                syncStatus = SyncStatus.PENDING_UPLOAD,
            ),
        )
    }

    override suspend fun updateActualBreak(
        localSessionId: Long?,
        remoteSessionId: String?,
        actualBreakSeconds: Long,
    ) {
        if (localSessionId != null) {
            localDao.updateActualBreakPendingSync(localSessionId, actualBreakSeconds)
        } else if (!remoteSessionId.isNullOrBlank()) {
            localDao.updateActualBreakPendingSyncByRemoteId(remoteSessionId, actualBreakSeconds)
        }
    }

    override suspend fun deleteSession(session: FlowSession) {
        val existing = localDao.getSessionById(session.id)
            ?: session.remoteId.takeIf { it.isNotBlank() }?.let { localDao.getSessionByRemoteId(it) }
            ?: return
        if (existing.syncStatus == SyncStatus.PENDING_UPLOAD || existing.remoteId.isBlank()) {
            localDao.deleteSessionById(existing.id)
        } else {
            localDao.markSyncState(existing.id, userId, SyncStatus.PENDING_DELETE)
        }
    }

    override suspend fun syncPending() {
        remoteSync.migrateLocalRoomSessionsIfAny(userId, localDao)
    }

    private companion object {
        const val TAG = "SyncedSessionRepo"
    }
}
