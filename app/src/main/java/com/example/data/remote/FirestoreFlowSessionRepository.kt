package com.example.data.remote

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.data.local.FlowSessionDao
import com.example.domain.FlowCategory
import com.example.domain.FlowSession
import com.example.domain.toDomain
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
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class FirestoreFlowSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val taskTitle: String = "",
    val category: String = "STUDY",
    val subTag: String = "General",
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
        id = id.hashCode().toLong(),
        remoteId = id,
        taskTitle = taskTitle.ifBlank { "${FlowCategory.fromRaw(category).label} · $subTag" },
        category = FlowCategory.fromRaw(category),
        subTag = subTag.ifBlank { "General" },
        startedAtMillis = startedAtMillis,
        endedAtMillis = endedAtMillis,
        focusSeconds = focusSeconds.coerceAtLeast(1L),
        earnedBreakSeconds = earnedBreakSeconds.coerceAtLeast(0L),
        actualBreakSeconds = actualBreakSeconds.coerceAtLeast(0L),
        breakRatioDivisor = breakRatioDivisor.coerceIn(3, 8),
        focusQuality = focusQuality.coerceIn(1, 5),
        distractionCount = distractionCount.coerceAtLeast(0),
        notes = notes,
        isManualEntry = manualEntry,
    )
}

class FirestoreFlowSessionRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id),
        ),
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("El usuario debe iniciar sesión con Google para acceder a Firestore.")
    }

    fun observeSessions(userId: String): Flow<List<FlowSession>> = flow {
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
                    snapshot.toObjects(
                        FirestoreFlowSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).map { it.toDomain() }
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

    suspend fun saveSession(userId: String, session: FlowSession): Result<String> {
        var docPath = "users/$userId/sessions"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "La cuenta activa cambió; escritura cancelada." }
            val docRef = db.collection("users").document(uid).collection("sessions").document()
            docPath = docRef.path

            val safeTitle = session.taskTitle.trim().ifEmpty { "${session.category.label} · ${session.subTag}" }.take(120)
            val safeSubTag = session.subTag.trim().ifEmpty { "General" }.take(40)
            val safeStart = session.startedAtMillis.coerceAtLeast(0L)
            val safeEnd = session.endedAtMillis.coerceAtLeast(safeStart)
            val safeFocus = session.focusSeconds.coerceIn(1L, 86400L)
            val safeEarned = session.earnedBreakSeconds.coerceIn(0L, 28800L)
            val safeActual = session.actualBreakSeconds.coerceIn(0L, 28800L)
            val safeDivisor = session.breakRatioDivisor.coerceIn(3, 8)
            val safeQuality = session.focusQuality.coerceIn(1, 5)
            val safeDistractions = session.distractionCount.coerceIn(0, 500)
            val safeNotes = session.notes.trim().take(500)

            val payload = mapOf(
                "userId" to uid,
                "taskTitle" to safeTitle,
                "category" to session.category.raw,
                "subTag" to safeSubTag,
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
            docRef.set(payload).await()
            Result.success(docRef.id)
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

    suspend fun migrateLocalRoomSessionsIfAny(userId: String, localDao: FlowSessionDao) {
        try {
            val localEntities = localDao.observeAllSessions().first()
            if (localEntities.isEmpty()) return
            for (entity in localEntities) {
                val result = saveSession(userId, entity.toDomain())
                if (result.isSuccess) {
                    localDao.deleteSessionById(entity.id)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$userId/sessions")
        }
    }
}
