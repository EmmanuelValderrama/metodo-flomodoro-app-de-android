package com.example.service

import android.content.Context
import com.example.util.SystemTimeSource
import com.example.util.TimeSource

interface TimerPlatformBridge {
    fun syncForegroundTimer()
    fun stopForegroundTimer()
    fun scheduleBreakAlarm(remainingSeconds: Long)
    fun cancelBreakAlarm()
    fun cancelBreakCompletedNotification()
}

class AndroidTimerPlatformBridge(
    private val context: Context,
    private val timeSource: TimeSource = SystemTimeSource,
) : TimerPlatformBridge {

    private val appContext = context.applicationContext

    override fun syncForegroundTimer() {
        FlowTimerService.startOrSync(appContext)
    }

    override fun stopForegroundTimer() {
        FlowTimerService.stop(appContext)
    }

    override fun scheduleBreakAlarm(remainingSeconds: Long) {
        BreakAlarmScheduler.scheduleBreakEndAlarm(appContext, remainingSeconds, timeSource)
    }

    override fun cancelBreakAlarm() {
        BreakAlarmScheduler.cancelBreakEndAlarm(appContext)
    }

    override fun cancelBreakCompletedNotification() {
        TimerNotificationHelper.cancelBreakCompletedNotification(appContext)
    }
}
