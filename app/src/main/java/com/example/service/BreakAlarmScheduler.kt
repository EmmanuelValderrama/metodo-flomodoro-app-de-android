package com.example.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.util.SystemTimeSource
import com.example.util.TimeSource

object BreakAlarmScheduler {

    private const val REQUEST_CODE_BREAK_END = 2001

    fun scheduleBreakEndAlarm(
        context: Context,
        remainingSeconds: Long,
        timeSource: TimeSource = SystemTimeSource,
    ) {
        val safeRemaining = remainingSeconds.coerceAtLeast(1L)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAtElapsed = timeSource.elapsedRealtime() + safeRemaining * 1000L
        val pendingIntent = buildPendingIntent(context)

        alarmManager.cancel(pendingIntent)

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        if (canExact) {
            runCatching {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAtElapsed,
                    pendingIntent,
                )
            }.onFailure {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAtElapsed,
                    pendingIntent,
                )
            }
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                triggerAtElapsed,
                pendingIntent,
            )
        }
    }

    fun cancelBreakEndAlarm(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        alarmManager.cancel(buildPendingIntent(context))
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return alarmManager.canScheduleExactAlarms()
    }

    private fun buildPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, BreakAlarmReceiver::class.java).apply {
            action = BreakAlarmReceiver.ACTION_BREAK_ALARM
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_BREAK_END,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
