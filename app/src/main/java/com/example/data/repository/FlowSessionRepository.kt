package com.example.data.repository

import com.example.data.local.FlowSessionDao
import com.example.domain.FlowSession
import com.example.domain.toDomain
import com.example.domain.toEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class FlowSessionRepository(
    private val dao: FlowSessionDao,
) {
    val sessions: Flow<List<FlowSession>> = dao.observeAllSessions().map { list ->
        list.map { it.toDomain() }
    }

    suspend fun saveSession(session: FlowSession): Long {
        return dao.insertSession(session.toEntity())
    }

    suspend fun updateSession(session: FlowSession) {
        dao.updateSession(session.toEntity())
    }

    suspend fun deleteSession(sessionId: Long) {
        dao.deleteSessionById(sessionId)
    }

    suspend fun clearAll() {
        dao.clearAllSessions()
    }
}
