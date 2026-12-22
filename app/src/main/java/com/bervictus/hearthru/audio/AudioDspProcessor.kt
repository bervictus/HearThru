package com.bervictus.hearthru.audio

import com.bervictus.hearthru.model.PassThroughMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Pure Kotlin real-time DSP processor for HearThru live ambient pass-through.
 * Supports three EQ / filtering profiles (NATURAL, VOICE_FOCUS, WIND_GUARD)
 * combined with selectable gain and a smooth tanh soft peak limiter.
 */
class AudioDspProcessor(
    private val highPassAlpha: Float = DEFAULT_HPF_ALPHA_48K,
    private val sampleRateHz: Float = DEFAULT_SAMPLE_RATE_HZ
) {
    private var prevInput = 0f
    private var prevOutput = 0f
    private var lastMode: PassThroughMode = PassThroughMode.NATURAL

    private val voiceHpf = BiquadFilter.highPass(sampleRateHz, 300f, BUTTERWORTH_Q)
    private val voiceLpf = BiquadFilter.lowPass(sampleRateHz, 3400f, BUTTERWORTH_Q)
    private val voicePresence = BiquadFilter.peakingEq(sampleRateHz, 1800f, 1.0f, 3.5f)
    private val windHpf = BiquadFilter.highPass(sampleRateHz, 220f, BUTTERWORTH_Q)

    fun reset() {
        prevInput = 0f
        prevOutput = 0f
        voiceHpf.reset()
        voiceLpf.reset()
        voicePresence.reset()
        windHpf.reset()
    }

    /**
     * Processes [count] PCM16 samples in place using [PassThroughMode.NATURAL].
     */
    fun processInPlace(samples: ShortArray, count: Int, gain: Float): Pair<Float, Float> {
        return processInPlace(samples, count, gain, PassThroughMode.NATURAL)
    }

    /**
     * Processes [count] PCM16 samples in place with the requested [mode] and [gain],
     * returning `(rmsDb, normalized)`.
     */
    fun processInPlace(
        samples: ShortArray,
        count: Int,
        gain: Float,
        mode: PassThroughMode
    ): Pair<Float, Float> {
        val safeCount = count.coerceIn(0, samples.size)
        if (safeCount == 0) return SILENCE_DB to 0f

        if (mode != lastMode) {
            reset()
            lastMode = mode
        }

        val safeGain = gain.coerceAtLeast(0f)
        var sumSquares = 0.0

        for (i in 0 until safeCount) {
            val x = samples[i].toFloat() / PCM_SCALE_DIVISOR
            val filtered = when (mode) {
                PassThroughMode.NATURAL -> {
                    val hp = highPassAlpha * (prevOutput + x - prevInput)
                    prevInput = x
                    prevOutput = hp
                    hp
                }
                PassThroughMode.VOICE_FOCUS -> {
                    voicePresence.process(voiceLpf.process(voiceHpf.process(x)))
                }
                PassThroughMode.WIND_GUARD -> {
                    windHpf.process(x)
                }
            }

            val boosted = filtered * safeGain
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

    private class BiquadFilter(
        private val b0: Float,
        private val b1: Float,
        private val b2: Float,
        private val a1: Float,
        private val a2: Float
    ) {
        private var z1 = 0f
        private var z2 = 0f

        fun process(input: Float): Float {
            val out = b0 * input + z1
            z1 = b1 * input - a1 * out + z2
            z2 = b2 * input - a2 * out
            return out
        }

        fun reset() {
            z1 = 0f
            z2 = 0f
        }

        companion object {
            fun highPass(sampleRate: Float, cutoffHz: Float, q: Float): BiquadFilter {
                val omega = 2.0 * PI * cutoffHz / sampleRate
                val sinW = sin(omega)
                val cosW = cos(omega)
                val alpha = sinW / (2.0 * q)

                val b0 = (1.0 + cosW) / 2.0
                val b1 = -(1.0 + cosW)
                val b2 = (1.0 + cosW) / 2.0
                val a0 = 1.0 + alpha
                val a1 = -2.0 * cosW
                val a2 = 1.0 - alpha

                return BiquadFilter(
                    b0 = (b0 / a0).toFloat(),
                    b1 = (b1 / a0).toFloat(),
                    b2 = (b2 / a0).toFloat(),
                    a1 = (a1 / a0).toFloat(),
                    a2 = (a2 / a0).toFloat()
                )
            }

            fun lowPass(sampleRate: Float, cutoffHz: Float, q: Float): BiquadFilter {
                val omega = 2.0 * PI * cutoffHz / sampleRate
                val sinW = sin(omega)
                val cosW = cos(omega)
                val alpha = sinW / (2.0 * q)

                val b0 = (1.0 - cosW) / 2.0
                val b1 = 1.0 - cosW
                val b2 = (1.0 - cosW) / 2.0
                val a0 = 1.0 + alpha
                val a1 = -2.0 * cosW
                val a2 = 1.0 - alpha

                return BiquadFilter(
                    b0 = (b0 / a0).toFloat(),
                    b1 = (b1 / a0).toFloat(),
                    b2 = (b2 / a0).toFloat(),
                    a1 = (a1 / a0).toFloat(),
                    a2 = (a2 / a0).toFloat()
                )
            }

            fun peakingEq(sampleRate: Float, centerHz: Float, q: Float, gainDb: Float): BiquadFilter {
                val amp = 10.0.pow(gainDb / 40.0)
                val omega = 2.0 * PI * centerHz / sampleRate
                val sinW = sin(omega)
                val cosW = cos(omega)
                val alpha = sinW / (2.0 * q)

                val b0 = 1.0 + alpha * amp
                val b1 = -2.0 * cosW
                val b2 = 1.0 - alpha * amp
                val a0 = 1.0 + alpha / amp
                val a1 = -2.0 * cosW
                val a2 = 1.0 - alpha / amp

                return BiquadFilter(
                    b0 = (b0 / a0).toFloat(),
                    b1 = (b1 / a0).toFloat(),
                    b2 = (b2 / a0).toFloat(),
                    a1 = (a1 / a0).toFloat(),
                    a2 = (a2 / a0).toFloat()
                )
            }
        }
    }

    companion object {
        const val DEFAULT_SAMPLE_RATE_HZ = 48_000f
        const val DEFAULT_HPF_ALPHA_48K = 0.9896f
        const val SILENCE_DB = -60f
        private const val BUTTERWORTH_Q = 0.70710677f
        private const val LIMITER_DRIVE = 0.92
        private val LIMITER_NORM = tanh(LIMITER_DRIVE)
        private const val PCM_SCALE_DIVISOR = 32768f
        private const val PCM_MAX = 32767
    }
}
