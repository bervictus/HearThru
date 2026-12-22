package com.bervictus.hearthru.audio

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.bervictus.hearthru.model.AlertUrgency

class AlertVibrator(context: Context) {

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    fun triggerEmergencyPattern() = triggerPattern(AlertUrgency.CRITICAL)

    fun triggerPattern(urgency: AlertUrgency) {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return

        val (timings, amplitudes) = when (urgency) {
            // Strong urgent long - short - long - short pattern
            AlertUrgency.CRITICAL ->
                longArrayOf(0L, 450L, 120L, 180L, 120L, 450L, 120L, 180L) to
                    intArrayOf(0, 255, 0, 220, 0, 255, 0, 220)
            // Distinct medium double pulse
            AlertUrgency.ATTENTION ->
                longArrayOf(0L, 260L, 140L, 260L) to
                    intArrayOf(0, 220, 0, 220)
            // Crisp rhythmic double tap
            AlertUrgency.INFO ->
                longArrayOf(0L, 110L, 100L, 110L) to
                    intArrayOf(0, 180, 0, 180)
        }

        val effect = VibrationEffect.createWaveform(timings, amplitudes, -1)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val attrs = VibrationAttributes.Builder()
                .setUsage(VibrationAttributes.USAGE_ALARM)
                .build()
            vib.vibrate(effect, attrs)
        } else {
            val audioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            @Suppress("DEPRECATION")
            vib.vibrate(effect, audioAttrs)
        }
    }

    fun cancel() {
        vibrator?.cancel()
    }
}
