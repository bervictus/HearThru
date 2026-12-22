package com.bervictus.hearthru.audio

import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Pure Kotlin real-time DSP processor for HearThru live ambient pass-through.
 * Applies a 1-pole ~80 Hz high-pass filter (at 48 kHz) to reduce wind/handling rumble,
 * multiplies by the selected gain, and applies a smooth tanh soft limiter so sudden
 * loud peaks never clip harshly or hurt the listener's ears.
 */
class AudioDspProcessor(
    private val highPassAlpha: Float = DEFAULT_HPF_ALPHA_48K
) {
    private var prevInput = 0f
    private var prevOutput = 0f

    fun reset() {
        prevInput = 0f
        prevOutput = 0f
    }

    /**
     * Processes [count] PCM16 samples in place and returns `(rmsDb, normalized)` where
     * `rmsDb` is clamped to `[-60f, 0f]` and `normalized` is mapped to `[0f, 1f]`.
     */
    fun processInPlace(samples: ShortArray, count: Int, gain: Float): Pair<Float, Float> {
        val safeCount = count.coerceIn(0, samples.size)
        if (safeCount == 0) return SILENCE_DB to 0f

        val safeGain = gain.coerceAtLeast(0f)
        var sumSquares = 0.0

        for (i in 0 until safeCount) {
            val x = samples[i].toFloat() / PCM_SCALE_DIVISOR
            val hp = highPassAlpha * (prevOutput + x - prevInput)
            prevInput = x
            prevOutput = hp

            val boosted = hp * safeGain
            val limited = (tanh((boosted * LIMITER_DRIVE).toDouble()) / LIMITER_NORM).toFloat()
            val outInt = (limited * PCM_MAX).roundToInt().coerceIn(-PCM_MAX, PCM_MAX)
            samples[i] = outInt.toShort()

            val outNorm = outInt.toDouble() / PCM_SCALE_DIVISOR
            sumSquares += outNorm * outNorm
        }

        if (sumSquares <= 0.0) {
            return SILENCE_DB to 0f
        }

        val rms = sqrt(sumSquares / safeCount)
        val db = (20.0 * log10(rms.coerceAtLeast(1e-6))).toFloat().coerceIn(SILENCE_DB, 0f)
        val normalized = ((db - SILENCE_DB) / -SILENCE_DB).coerceIn(0f, 1f)
        return db to normalized
    }

    companion object {
        const val DEFAULT_HPF_ALPHA_48K = 0.9896f
        const val SILENCE_DB = -60f
        private const val LIMITER_DRIVE = 0.92
        private val LIMITER_NORM = tanh(LIMITER_DRIVE)
        private const val PCM_SCALE_DIVISOR = 32768f
        private const val PCM_MAX = 32767
    }
}
