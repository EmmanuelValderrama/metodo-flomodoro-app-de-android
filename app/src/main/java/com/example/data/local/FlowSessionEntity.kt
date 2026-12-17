package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object SyncStatus {
    const val PENDING_UPLOAD = "PENDING_UPLOAD"
    const val PENDING_BREAK_UPDATE = "PENDING_BREAK_UPDATE"
    const val PENDING_DELETE = "PENDING_DELETE"
    const val SYNCED = "SYNCED"
}

@Entity(
    tableName = "flow_sessions",
    indices = [Index(value = ["remoteId"], unique = true)],
)
data class FlowSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val remoteId: String = "",
    val ownerUserId: String = "",
    val syncStatus: String = SyncStatus.PENDING_UPLOAD,
    val taskTitle: String,
    val category: String,
    val subTag: String,
    val location: String = "",
    val startedAtMillis: Long,
    val endedAtMillis: Long,
    val focusSeconds: Long,
    val earnedBreakSeconds: Long,
    val actualBreakSeconds: Long,
    val breakRatioDivisor: Int,
    val focusQuality: Int,
    val distractionCount: Int,
    val notes: String,
    val isManualEntry: Boolean = false,
)
