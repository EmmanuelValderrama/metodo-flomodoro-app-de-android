package com.example.data.remote

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.data.local.FlowSessionDao
import com.example.data.local.FlowSessionEntity
import com.example.data.local.SyncStatus
import com.example.domain.FlowCategory
import com.example.domain.FlowConstants
import com.example.domain.FlowLocations
import com.example.domain.FlowSession
import com.example.domain.toDomain
import com.example.domain.toEntity
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

data class RemoteSessionsSnapshot(
    val sessions: List<FlowSession>,
    val isFromCache: Boolean,
)

interface RemoteFlowSessionSync {
    fun observeRemoteSnapshots(userId: String): Flow<RemoteSessionsSnapshot>
    suspend fun migrateLocalRoomSessionsIfAny(userId: String, localDao: FlowSessionDao): Result<Unit>
    suspend fun reconcileRemoteSnapshot(
        userId: String,
        snapshot: RemoteSessionsSnapshot,
        localDao: FlowSessionDao,
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreFlowSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val taskTitle: String = "",
    val category: String = "STUDY",
    val subTag: String = "General",
    val location: String = "",
    val startedAtMillis: Long = 0L,
    val endedAtMillis: Long = 0L,
    val focusSeconds: Long = 0L,
    val earnedBreakSeconds: Long = 0L,
    val actualBreakSeconds: Long = 0L,
    val breakRatioDivisor: Int = 5,
    val focusQuality: Int = 4,
    val distractionCount: Int = 0,
    val notes: String = "",
    val manualEntry: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toDomain(): FlowSession = FlowSession(
        id = 0L,
        remoteId = id,
        taskTitle = taskTitle.ifBlank { "${FlowCategory.fromRaw(category).label} · $subTag" },
        category = FlowCategory.fromRaw(category),
        subTag = subTag.ifBlank { "General" },
        location = location.trim(),
        startedAtMillis = startedAtMillis,
        endedAtMillis = endedAtMillis,
        focusSeconds = focusSeconds.coerceAtLeast(1L),
        earnedBreakSeconds = earnedBreakSeconds.coerceAtLeast(0L),
        actualBreakSeconds = actualBreakSeconds.coerceAtLeast(0L),
        breakRatioDivisor = breakRatioDivisor.coerceIn(
            FlowConstants.MIN_BREAK_RATIO_DIVISOR,
            FlowConstants.MAX_BREAK_RATIO_DIVISOR,
        ),
        focusQuality = focusQuality.coerceIn(1, 5),
        distractionCount = distractionCount.coerceAtLeast(0),
        notes = notes,
        isManualEntry = manualEntry,
    )
}

class FirestoreFlowSessionRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) : RemoteFlowSessionSync {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id),
        ),
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("El usuario debe iniciar sesión con Google para acceder a Firestore.")
    }

    override fun observeRemoteSnapshots(userId: String): Flow<RemoteSessionsSnapshot> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || uid != userId) {
            throw IllegalStateException("Sesión no autenticada.")
        }
        val path = "users/$userId/sessions"
        emitAll(
            db.collection("users")
                .document(userId)
                .collection("sessions")
                .orderBy("endedAtMillis", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    RemoteSessionsSnapshot(
                        sessions = snapshot.toObjects(
                            FirestoreFlowSession::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        ).map { it.toDomain() },
                        isFromCache = snapshot.metadata.isFromCache,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    fun observeSessions(userId: String): Flow<List<FlowSession>> =
        observeRemoteSnapshots(userId).map { it.sessions }

    suspend fun saveSession(userId: String, session: FlowSession): Result<String> {
        val docId = session.remoteId.trim().ifEmpty { UUID.randomUUID().toString() }
        val docPath = "users/$userId/sessions/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "La cuenta activa cambió; escritura cancelada." }
            val docRef = db.collection("users").document(uid).collection("sessions").document(docId)
            val existingRemote = docRef.get(Source.SERVER).await()
            if (existingRemote.exists()) {
                val remoteActual = existingRemote.getLong("actualBreakSeconds") ?: 0L
                val safeActual = session.actualBreakSeconds.coerceIn(0L, 28800L)
                if (safeActual > remoteActual) {
                    docRef.update(
                        mapOf(
                            "actualBreakSeconds" to safeActual,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    ).await()
                }
                return Result.success(docId)
            }
            docRef.set(buildCreatePayload(uid, session)).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateActualBreak(
        userId: String,
        remoteId: String,
        actualBreakSeconds: Long,
    ): Result<Unit> {
        var docPath = "users/$userId/sessions/$remoteId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "La cuenta activa cambió; actualización cancelada." }
            require(remoteId.isNotBlank()) { "El ID del documento no puede estar vacío." }
            val docRef = db.collection("users").document(uid).collection("sessions").document(remoteId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "actualBreakSeconds" to actualBreakSeconds.coerceIn(0L, 28800L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSession(userId: String, remoteId: String): Result<Unit> {
        var docPath = "users/$userId/sessions/$remoteId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "La cuenta activa cambió; eliminación cancelada." }
            require(remoteId.isNotBlank()) { "El ID del documento no puede estar vacío." }
            val docRef = db.collection("users").document(uid).collection("sessions").document(remoteId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Idempotent, serialized Room -> Firestore synchronization & guest migration:
     * - Claims unclaimed local guest sessions (`ownerUserId == ""`) for `userId`.
     * - Uses each entity's deterministic `remoteId` and checks server existence before creating,
     *   so retries or concurrent calls never create duplicate Firestore documents.
     * - Marks synced rows as `SYNCED` in Room while keeping Room as the local source of truth.
     */
    override suspend fun migrateLocalRoomSessionsIfAny(
        userId: String,
        localDao: FlowSessionDao,
    ): Result<Unit> {
        return syncMutex.withLock {
            try {
                val uid = requireUserId()
                check(uid == userId) { "La cuenta activa cambió; sincronización cancelada." }

                localDao.claimGuestSessions(uid)
                val pendingEntities = localDao.getSessionsNeedingSync(uid)
                if (pendingEntities.isEmpty()) return@withLock Result.success(Unit)

                var lastFailure: Throwable? = null
                for (rawEntity in pendingEntities) {
                    val remoteId = rawEntity.remoteId.trim().ifEmpty {
                        UUID.randomUUID().toString().also { generated ->
                            localDao.assignRemoteId(rawEntity.id, generated)
                        }
                    }
                    val entity = rawEntity.copy(remoteId = remoteId, ownerUserId = uid)

                    when (entity.syncStatus) {
                        SyncStatus.PENDING_DELETE -> {
                            val delResult = deleteSession(uid, remoteId)
                            if (delResult.isSuccess) {
                                localDao.deleteSessionById(entity.id)
                            } else {
                                lastFailure = delResult.exceptionOrNull()
                            }
                        }

                        SyncStatus.PENDING_BREAK_UPDATE -> {
                            val updResult = updateActualBreak(uid, remoteId, entity.actualBreakSeconds)
                            if (updResult.isSuccess) {
                                localDao.markSyncState(entity.id, uid, SyncStatus.SYNCED)
                            } else {
                                val firestoreErr = updResult.exceptionOrNull() as? FirebaseFirestoreException
                                if (firestoreErr?.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                                    val uploadRes = uploadEntityIdempotent(uid, entity, localDao)
                                    if (uploadRes.isFailure) {
                                        lastFailure = uploadRes.exceptionOrNull()
                                    }
                                } else {
                                    lastFailure = updResult.exceptionOrNull()
                                }
                            }
                        }

                        else -> {
                            val uploadRes = uploadEntityIdempotent(uid, entity, localDao)
                            if (uploadRes.isFailure) {
                                lastFailure = uploadRes.exceptionOrNull()
                            }
                        }
                    }
                }

                if (lastFailure != null) {
                    Result.failure(lastFailure)
                } else {
                    Result.success(Unit)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, "users/$userId/sessions")
                Result.failure(e)
            }
        }
    }

    override suspend fun reconcileRemoteSnapshot(
        userId: String,
        snapshot: RemoteSessionsSnapshot,
        localDao: FlowSessionDao,
    ) {
        syncMutex.withLock {
            val uid = auth.currentUser?.uid
            if (uid.isNullOrBlank() || uid != userId) return@withLock

            for (remote in snapshot.sessions) {
                if (remote.remoteId.isBlank()) continue
                val existing = localDao.getSessionByRemoteId(remote.remoteId)
                if (existing == null) {
                    localDao.insertSession(
                        remote.copy(id = 0L).toEntity(
                            ownerUserId = userId,
                            syncStatus = SyncStatus.SYNCED,
                        ),
                    )
                } else if (existing.syncStatus == SyncStatus.SYNCED) {
                    val remoteAsEntity = remote.copy(id = existing.id).toEntity(
                        ownerUserId = userId,
                        syncStatus = SyncStatus.SYNCED,
                    )
                    if (existing != remoteAsEntity) {
                        localDao.updateSession(remoteAsEntity)
                    }
                }
                // If local row is PENDING_UPLOAD / PENDING_BREAK_UPDATE / PENDING_DELETE,
                // keep local pending state intact so local changes aren't overwritten.
            }

            if (!snapshot.isFromCache) {
                val remoteIds = snapshot.sessions.mapNotNull { it.remoteId.takeIf(String::isNotBlank) }.toSet()
                val localRows = localDao.getAllSessionsForOwner(userId)
                for (local in localRows) {
                    if (local.syncStatus == SyncStatus.SYNCED && local.remoteId !in remoteIds) {
                        localDao.deleteSessionById(local.id)
                    }
                }
            }
        }
    }

    private suspend fun uploadEntityIdempotent(
        uid: String,
        entity: FlowSessionEntity,
        localDao: FlowSessionDao,
    ): Result<Unit> {
        val docPath = "users/$uid/sessions/${entity.remoteId}"
        return try {
            val docRef = db.collection("users").document(uid).collection("sessions").document(entity.remoteId)
            val remoteSnap = docRef.get(Source.SERVER).await()
            if (remoteSnap.exists()) {
                val remoteActual = remoteSnap.getLong("actualBreakSeconds") ?: 0L
                val safeLocalActual = entity.actualBreakSeconds.coerceIn(0L, 28800L)
                if (safeLocalActual > remoteActual) {
                    docRef.update(
                        mapOf(
                            "actualBreakSeconds" to safeLocalActual,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    ).await()
                }
            } else {
                docRef.set(buildCreatePayload(uid, entity.toDomain())).await()
            }
            localDao.markSyncState(entity.id, uid, SyncStatus.SYNCED)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private fun buildCreatePayload(uid: String, session: FlowSession): Map<String, Any> {
        val safeTitle = session.taskTitle.trim().ifEmpty { "${session.category.label} · ${session.subTag}" }.take(120)
        val safeSubTag = session.subTag.trim().ifEmpty { "General" }.take(40)
        val safeLocation = session.location.trim().take(FlowLocations.MAX_LOCATION_LENGTH)
        val safeStart = session.startedAtMillis.coerceAtLeast(0L)
        val safeEnd = session.endedAtMillis.coerceAtLeast(safeStart)
        val safeFocus = session.focusSeconds.coerceIn(1L, 86400L)
        val safeEarned = session.earnedBreakSeconds.coerceIn(0L, 28800L)
        val safeActual = session.actualBreakSeconds.coerceIn(0L, 28800L)
        val safeDivisor = session.breakRatioDivisor.coerceIn(
            FlowConstants.MIN_BREAK_RATIO_DIVISOR,
            FlowConstants.MAX_BREAK_RATIO_DIVISOR,
        )
        val safeQuality = session.focusQuality.coerceIn(1, 5)
        val safeDistractions = session.distractionCount.coerceIn(0, 500)
        val safeNotes = session.notes.trim().take(500)

        return mapOf(
            "userId" to uid,
            "taskTitle" to safeTitle,
            "category" to session.category.raw,
            "subTag" to safeSubTag,
            "location" to safeLocation,
            "startedAtMillis" to safeStart,
            "endedAtMillis" to safeEnd,
            "focusSeconds" to safeFocus,
            "earnedBreakSeconds" to safeEarned,
            "actualBreakSeconds" to safeActual,
            "breakRatioDivisor" to safeDivisor,
            "focusQuality" to safeQuality,
            "distractionCount" to safeDistractions,
            "notes" to safeNotes,
            "manualEntry" to session.isManualEntry,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
    }

    companion object {
        private val syncMutex = Mutex()
    }
}
