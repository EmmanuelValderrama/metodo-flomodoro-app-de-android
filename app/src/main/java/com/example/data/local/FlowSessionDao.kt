package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FlowSessionDao {
    @Query("SELECT * FROM flow_sessions WHERE syncStatus != 'PENDING_DELETE' ORDER BY endedAtMillis DESC")
    fun observeAllSessions(): Flow<List<FlowSessionEntity>>

    @Query(
        """
        SELECT * FROM flow_sessions
        WHERE (ownerUserId = :userId OR ownerUserId = '')
          AND syncStatus != 'PENDING_DELETE'
        ORDER BY endedAtMillis DESC
        """,
    )
    fun observeActiveSessionsForUser(userId: String): Flow<List<FlowSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: FlowSessionEntity): Long

    @Update
    suspend fun updateSession(session: FlowSessionEntity)

    @Query("SELECT * FROM flow_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSessionById(sessionId: Long): FlowSessionEntity?

    @Query("SELECT * FROM flow_sessions WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getSessionByRemoteId(remoteId: String): FlowSessionEntity?

    @Query(
        """
        SELECT * FROM flow_sessions
        WHERE (ownerUserId = :userId OR ownerUserId = '')
          AND syncStatus != 'SYNCED'
        ORDER BY endedAtMillis ASC
        """,
    )
    suspend fun getSessionsNeedingSync(userId: String): List<FlowSessionEntity>

    @Query("SELECT * FROM flow_sessions WHERE ownerUserId = :userId")
    suspend fun getAllSessionsForOwner(userId: String): List<FlowSessionEntity>

    @Query("UPDATE flow_sessions SET ownerUserId = :userId WHERE ownerUserId = ''")
    suspend fun claimGuestSessions(userId: String)

    @Query("UPDATE flow_sessions SET remoteId = :remoteId WHERE id = :sessionId")
    suspend fun assignRemoteId(sessionId: Long, remoteId: String)

    @Query("UPDATE flow_sessions SET syncStatus = :syncStatus, ownerUserId = :userId WHERE id = :sessionId")
    suspend fun markSyncState(sessionId: Long, userId: String, syncStatus: String)

    @Query(
        """
        UPDATE flow_sessions
        SET actualBreakSeconds = :actualBreakSeconds,
            syncStatus = CASE
                WHEN syncStatus = 'PENDING_UPLOAD' THEN 'PENDING_UPLOAD'
                WHEN syncStatus = 'PENDING_DELETE' THEN 'PENDING_DELETE'
                ELSE 'PENDING_BREAK_UPDATE'
            END
        WHERE id = :sessionId
        """,
    )
    suspend fun updateActualBreakPendingSync(sessionId: Long, actualBreakSeconds: Long)

    @Query(
        """
        UPDATE flow_sessions
        SET actualBreakSeconds = :actualBreakSeconds,
            syncStatus = CASE
                WHEN syncStatus = 'PENDING_UPLOAD' THEN 'PENDING_UPLOAD'
                WHEN syncStatus = 'PENDING_DELETE' THEN 'PENDING_DELETE'
                ELSE 'PENDING_BREAK_UPDATE'
            END
        WHERE remoteId = :remoteId
        """,
    )
    suspend fun updateActualBreakPendingSyncByRemoteId(remoteId: String, actualBreakSeconds: Long)

    @Query("UPDATE flow_sessions SET actualBreakSeconds = :actualBreakSeconds WHERE id = :sessionId")
    suspend fun updateActualBreak(sessionId: Long, actualBreakSeconds: Long)

    @Query("DELETE FROM flow_sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: Long)

    @Query("DELETE FROM flow_sessions")
    suspend fun clearAllSessions()
}
