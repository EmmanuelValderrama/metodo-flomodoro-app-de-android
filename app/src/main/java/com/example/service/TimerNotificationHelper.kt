package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.domain.FlowCalculator
import com.example.domain.FlowCategory
import com.example.ui.TimerPhase

object TimerNotificationHelper {

    const val ONGOING_CHANNEL_ID = "flow_timer_ongoing"
    const val ALARM_CHANNEL_ID = "flow_break_alarm"
    const val ONGOING_NOTIFICATION_ID = 1001
    const val BREAK_FINISHED_NOTIFICATION_ID = 1002
    const val REFLECTION_READY_NOTIFICATION_ID = 1003

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val ongoingChannel = NotificationChannel(
            ONGOING_CHANNEL_ID,
            "Temporizador Flowmodoro activo",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Muestra el tiempo de flujo o descanso mientras el temporizador está activo."
            setShowBadge(false)
        }

        val alarmChannel = NotificationChannel(
            ALARM_CHANNEL_ID,
            "Aviso de fin de descanso",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Notifica cuando finaliza tu descanso proporcional."
            enableVibration(true)
        }

        manager.createNotificationChannel(ongoingChannel)
        manager.createNotificationChannel(alarmChannel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun buildOngoingNotification(
        context: Context,
        phase: TimerPhase,
        taskTitle: String,
        categoryRaw: String,
        subTag: String,
        elapsedFocusSeconds: Long,
        earnedBreakSeconds: Long,
        breakRemainingSeconds: Long,
        nowWallMillis: Long,
    ): Notification {
        ensureChannels(context)
        val openAppIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val categoryLabel = FlowCategory.fromRaw(categoryRaw).label
        val labelSuffix = taskTitle.trim().ifEmpty { "$categoryLabel · $subTag" }

        val builder = NotificationCompat.Builder(context, ONGOING_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        when (phase) {
            TimerPhase.FLOWING -> {
                val stage = FlowCalculator.computeFlowStage(elapsedFocusSeconds).currentStage
                val focusStr = FlowCalculator.formatTimer(elapsedFocusSeconds)
                val breakStr = FlowCalculator.formatTimer(earnedBreakSeconds)
                builder
                    .setContentTitle("En flujo · $focusStr")
                    .setContentText("$labelSuffix · ${stage.title} · Descanso: $breakStr")
                    .setUsesChronometer(true)
                    .setWhen(nowWallMillis - elapsedFocusSeconds * 1000L)
                    .addAction(
                        android.R.drawable.ic_media_pause,
                        "Pausar",
                        serviceActionPendingIntent(context, FlowTimerService.ACTION_PAUSE, 10),
                    )
                    .addAction(
                        android.R.drawable.ic_menu_close_clear_cancel,
                        "Detener",
                        serviceActionPendingIntent(context, FlowTimerService.ACTION_STOP_FLOW, 11),
                    )
            }

            TimerPhase.PAUSED -> {
                val focusStr = FlowCalculator.formatTimer(elapsedFocusSeconds)
                val breakStr = FlowCalculator.formatTimer(earnedBreakSeconds)
                builder
                    .setContentTitle("Flujo en pausa · $focusStr")
                    .setContentText("$labelSuffix · Descanso acumulado: $breakStr")
                    .setUsesChronometer(false)
                    .addAction(
                        android.R.drawable.ic_media_play,
                        "Reanudar",
                        serviceActionPendingIntent(context, FlowTimerService.ACTION_RESUME, 12),
                    )
                    .addAction(
                        android.R.drawable.ic_menu_close_clear_cancel,
                        "Detener",
                        serviceActionPendingIntent(context, FlowTimerService.ACTION_STOP_FLOW, 11),
                    )
            }

            TimerPhase.BREAK -> {
                val remStr = FlowCalculator.formatTimer(breakRemainingSeconds)
                builder
                    .setContentTitle(
                        if (breakRemainingSeconds == 0L) "¡Descanso completado!" else "Descansando · $remStr",
                    )
                    .setContentText("Recargando energía para tu siguiente bloque de $categoryLabel")
                    .setUsesChronometer(breakRemainingSeconds > 0L)
                    .setChronometerCountDown(true)
                    .setWhen(nowWallMillis + breakRemainingSeconds * 1000L)
                    .addAction(
                        android.R.drawable.ic_input_add,
                        "+2m",
                        serviceActionPendingIntent(context, FlowTimerService.ACTION_EXTEND_BREAK, 13),
                    )
                    .addAction(
                        android.R.drawable.ic_menu_send,
                        "Terminar",
                        serviceActionPendingIntent(context, FlowTimerService.ACTION_FINISH_BREAK, 14),
                    )
            }

            else -> {
                builder
                    .setContentTitle("Flowmodoro")
                    .setContentText("Temporizador activo")
            }
        }

        return builder.build()
    }

    fun showBreakCompletedNotification(context: Context) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return

        val openAppIntent = PendingIntent.getActivity(
            context,
            20,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, ALARM_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("¡Descanso completado!")
            .setContentText("Tu descanso proporcional terminó. Toca para volver a fluir.")
            .setContentIntent(openAppIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(BREAK_FINISHED_NOTIFICATION_ID, notification)
        }
    }

    fun cancelBreakCompletedNotification(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(BREAK_FINISHED_NOTIFICATION_ID)
        }
    }

    fun showReflectionReadyNotification(context: Context, focusSeconds: Long) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return

        val openAppIntent = PendingIntent.getActivity(
            context,
            21,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val focusLabel = FlowCalculator.formatTimer(focusSeconds)
        val notification = NotificationCompat.Builder(context, ALARM_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Bloque terminado · $focusLabel")
            .setContentText("Toca para calificar tu flujo, guardar e iniciar tu descanso.")
            .setContentIntent(openAppIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(REFLECTION_READY_NOTIFICATION_ID, notification)
        }
    }

    fun cancelReflectionReadyNotification(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(REFLECTION_READY_NOTIFICATION_ID)
        }
    }

    private fun serviceActionPendingIntent(
        context: Context,
        action: String,
        requestCode: Int,
    ): PendingIntent {
        val intent = Intent(context, FlowTimerService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
