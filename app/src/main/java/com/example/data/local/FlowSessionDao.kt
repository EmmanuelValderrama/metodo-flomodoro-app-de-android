package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FlowSessionDao {
    @Query("SELECT * FROM flow_sessions ORDER BY endedAtMillis DESC")
    fun observeAllSessions(): Flow<List<FlowSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: FlowSessionEntity): Long

    @Update
    suspend fun updateSession(session: FlowSessionEntity)

    @Query("UPDATE flow_sessions SET actualBreakSeconds = :actualBreakSeconds WHERE id = :sessionId")
    suspend fun updateActualBreak(sessionId: Long, actualBreakSeconds: Long)

    @Query("DELETE FROM flow_sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: Long)

    @Query("DELETE FROM flow_sessions")
    suspend fun clearAllSessions()
}
