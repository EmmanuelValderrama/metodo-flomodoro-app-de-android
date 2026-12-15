package com.example.util

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

interface BreakFeedbackNotifier {
    fun playBreakFinishedFeedback(enableHaptic: Boolean, enableSound: Boolean)
}

class BreakFeedbackPlayer(context: Context) : BreakFeedbackNotifier {
    private val appContext = context.applicationContext

    override fun playBreakFinishedFeedback(enableHaptic: Boolean, enableSound: Boolean) {
        if (enableHaptic) {
            triggerHaptic()
        }
        if (enableSound) {
            triggerSoftTone()
        }
    }

    private fun triggerHaptic() {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val mgr = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                mgr?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val timings = longArrayOf(0, 180, 120, 240)
                    val amplitudes = intArrayOf(0, 160, 0, 220)
                    vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(longArrayOf(0, 180, 120, 240), -1)
                }
            }
        }
    }

    private fun triggerSoftTone() {
        runCatching {
            val toneGen = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 75)
            toneGen.startTone(ToneGenerator.TONE_PROP_BEEP2, 420)
        }
    }
}
