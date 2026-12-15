package com.example.util

import android.os.SystemClock

interface TimeSource {
    fun currentTimeMillis(): Long
    fun elapsedRealtime(): Long
}

object SystemTimeSource : TimeSource {
    override fun currentTimeMillis(): Long = System.currentTimeMillis()
    override fun elapsedRealtime(): Long = SystemClock.elapsedRealtime()
}
