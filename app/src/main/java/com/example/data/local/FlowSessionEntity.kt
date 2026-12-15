package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "flow_sessions")
data class FlowSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val taskTitle: String,
    val category: String,
    val subTag: String,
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
