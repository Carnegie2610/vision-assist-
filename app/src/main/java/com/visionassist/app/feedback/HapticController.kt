package com.visionassist.app.feedback

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Haptic patterns per specs/function3.md: double-vibe pulse (mode launch),
 * slow 60 BPM pulse ("pull back your phone"), fast 180 BPM buzz ("moving too fast"),
 * plus single-shot pulses for mode-switch and gesture confirmation cues.
 */
class HapticController(context: Context) {

    private val vibrator: Vibrator =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            manager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }

    /** Two quick buzzes — Currency Mode activation on launch/swipe-down. */
    fun doubleVibePulse() {
        val timings = longArrayOf(0, 80, 100, 80)
        vibrate(VibrationEffect.createWaveform(timings, -1))
    }

    /** One long, smooth vibration — Reader Mode activation on swipe-up. */
    fun longSmoothPulse() {
        vibrate(VibrationEffect.createOneShot(400, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    /** 60 BPM pulse (1000ms period) — "pull back your phone" guidance. Repeats until stopped. */
    fun startSlowGuidancePulse() {
        val timings = longArrayOf(0, 150, 850)
        vibrate(VibrationEffect.createWaveform(timings, 0))
    }

    /** 180 BPM buzz (333ms period) — "moving too fast" warning. Repeats until stopped. */
    fun startFastWarningBuzz() {
        val timings = longArrayOf(0, 100, 233)
        vibrate(VibrationEffect.createWaveform(timings, 0))
    }

    fun stopContinuous() {
        vibrator.cancel()
    }

    /** Short confirmation tick — e.g. IoT wake-from-idle notification. */
    fun shortClick() {
        vibrate(VibrationEffect.createOneShot(40, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    private fun vibrate(effect: VibrationEffect) {
        vibrator.vibrate(effect)
    }
}
