package com.bervictus.hearthru.ml

import com.bervictus.hearthru.model.CustomSoundProfile
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure Kotlin 32-band Log-Mel acoustic fingerprint extractor for offline custom sound enrollment
 * and matching. Operates solely in memory on 16 kHz mono PCM16 samples (raw audio is never stored).
 */
object AcousticFingerprintExtractor {

    const val SAMPLE_RATE_HZ = 16_000
    const val NUM_BANDS = 32
    const val MIN_CONSISTENCY = 0.55f

    private const val FFT_SIZE = 512
    private const val HOP_SIZE = 256
    private const val SPECTRUM_BINS = FFT_SIZE / 2 + 1
    private const val MIN_FREQ_HZ = 120.0
    private const val MAX_FREQ_HZ = 7_600.0
    private const val MIN_PEAK_DB = -42f
    private const val ACTIVE_FLOOR_DB = -45f
    private const val PEAK_MARGIN_DB = 18f
    private const val MIN_ACTIVE_FRAMES = 4

    data class ExtractionResult(
        val fingerprint: List<Float>,
        val activeRmsDb: Float
    )

    sealed class MergeResult {
        data class Success(
            val fingerprint: List<Float>,
            val minRmsDb: Float,
            val consistency: Float
        ) : MergeResult()

        data class Inconsistent(
            val consistency: Float
        ) : MergeResult()
    }

    data class CustomSoundMatch(
        val profile: CustomSoundProfile,
        val similarity: Float
    )

    private val hannWindow = DoubleArray(FFT_SIZE) { i ->
        0.5 * (1.0 - cos(2.0 * PI * i / (FFT_SIZE - 1)))
    }

    private val melFilterbank: Array<DoubleArray> = buildMelFilterbank()

    fun extractFromRecording(samples: ShortArray): ExtractionResult? {
        return extractFromLiveWindow(samples, samples.size)
    }

    fun extractFromLiveWindow(samples: ShortArray, count: Int): ExtractionResult? {
        val safeCount = count.coerceIn(0, samples.size)
        if (safeCount < FFT_SIZE) return null

        val frameCount = (safeCount - FFT_SIZE) / HOP_SIZE + 1
        if (frameCount < MIN_ACTIVE_FRAMES) return null

        val frameDbs = FloatArray(frameCount)
        val frameBands = Array(frameCount) { DoubleArray(NUM_BANDS) }
        val real = DoubleArray(FFT_SIZE)
        val imag = DoubleArray(FFT_SIZE)
        val power = DoubleArray(SPECTRUM_BINS)

        var peakDb = -60f

        for (f in 0 until frameCount) {
            val offset = f * HOP_SIZE
            var sumSq = 0.0
            for (i in 0 until FFT_SIZE) {
                val norm = samples[offset + i].toDouble() / 32768.0
                sumSq += norm * norm
                real[i] = norm * hannWindow[i]
                imag[i] = 0.0
            }

            val rms = sqrt(sumSq / FFT_SIZE)
            val db = if (rms <= 1e-6) -60f else (20.0 * log10(rms)).toFloat().coerceIn(-60f, 0f)
            frameDbs[f] = db
            if (db > peakDb) peakDb = db

            if (db >= ACTIVE_FLOOR_DB) {
                fft(real, imag)
                for (k in 0 until SPECTRUM_BINS) {
                    power[k] = real[k] * real[k] + imag[k] * imag[k]
                }
                val bands = frameBands[f]
                for (b in 0 until NUM_BANDS) {
                    val weights = melFilterbank[b]
                    var energy = 0.0
                    for (k in 0 until SPECTRUM_BINS) {
                        val w = weights[k]
                        if (w != 0.0) {
                            energy += w * power[k]
                        }
                    }
                    bands[b] = ln(1.0 + 100.0 * energy)
                }
            }
        }

        if (peakDb < MIN_PEAK_DB) return null

        val gateDb = max(peakDb - PEAK_MARGIN_DB, ACTIVE_FLOOR_DB)
        val accum = DoubleArray(NUM_BANDS)
        var activeCount = 0
        var activeDbSum = 0.0

        for (f in 0 until frameCount) {
            if (frameDbs[f] >= gateDb) {
                val bands = frameBands[f]
                for (b in 0 until NUM_BANDS) {
                    accum[b] += bands[b]
                }
                activeDbSum += frameDbs[f]
                activeCount++
            }
        }

        if (activeCount < MIN_ACTIVE_FRAMES) return null

        val meanCentered = normalizeVector(DoubleArray(NUM_BANDS) { b -> accum[b] / activeCount })
            ?: return null

        return ExtractionResult(
            fingerprint = meanCentered.map { it.toFloat() },
            activeRmsDb = (activeDbSum / activeCount).toFloat()
        )
    }

    fun mergeSamples(first: ExtractionResult, second: ExtractionResult): MergeResult {
        val consistency = cosineSimilarity(first.fingerprint, second.fingerprint)
        if (consistency < MIN_CONSISTENCY) {
            return MergeResult.Inconsistent(consistency)
        }

        val averaged = DoubleArray(NUM_BANDS) { b ->
            (first.fingerprint[b].toDouble() + second.fingerprint[b].toDouble()) * 0.5
        }
        val normalized = normalizeVector(averaged)
            ?: return MergeResult.Inconsistent(0f)

        val minRmsDb = (minOf(first.activeRmsDb, second.activeRmsDb) - 6f).coerceIn(-46f, -15f)
        return MergeResult.Success(
            fingerprint = normalized.map { it.toFloat() },
            minRmsDb = minRmsDb,
            consistency = consistency
        )
    }

    fun cosineSimilarity(a: List<Float>, b: List<Float>): Float {
        if (a.size != b.size || a.isEmpty()) return 0f
        var dot = 0.0
        var normA = 0.0
        var normB = 0.0
        for (i in a.indices) {
            val av = a[i].toDouble()
            val bv = b[i].toDouble()
            if (!av.isFinite() || !bv.isFinite()) return 0f
            dot += av * bv
            normA += av * av
            normB += bv * bv
        }
        val denom = sqrt(normA) * sqrt(normB)
        if (denom <= 1e-9) return 0f
        return (dot / denom).toFloat().coerceIn(-1f, 1f)
    }

    fun matchCustomSound(
        windowResult: ExtractionResult?,
        profiles: List<CustomSoundProfile>,
        sensitivity: Float
    ): CustomSoundMatch? {
        if (windowResult == null || profiles.isEmpty()) return null

        val clampedSens = sensitivity.coerceIn(0f, 1f)
        val thresholdDelta = (0.50f - clampedSens) * 0.14f
        val rmsDelta = (0.50f - clampedSens) * 8f

        var best: CustomSoundMatch? = null
        for (profile in profiles) {
            if (!profile.enabled || profile.fingerprint.size != NUM_BANDS) continue
            val effectiveMinRms = (profile.minRmsDb + rmsDelta).coerceIn(-50f, -12f)
            if (windowResult.activeRmsDb < effectiveMinRms) continue

            val effectiveThreshold = (profile.matchThreshold + thresholdDelta).coerceIn(0.70f, 0.96f)
            val similarity = cosineSimilarity(windowResult.fingerprint, profile.fingerprint)
            if (similarity >= effectiveThreshold && (best == null || similarity > best.similarity)) {
                best = CustomSoundMatch(profile, similarity)
            }
        }
        return best
    }

    private fun normalizeVector(values: DoubleArray): DoubleArray? {
        var mean = 0.0
        for (v in values) mean += v
        mean /= values.size

        var sumSq = 0.0
        val centered = DoubleArray(values.size) { i ->
            val c = values[i] - mean
            sumSq += c * c
            c
        }
        val norm = sqrt(sumSq)
        if (norm <= 1e-9 || !norm.isFinite()) return null
        for (i in centered.indices) {
            centered[i] /= norm
        }
        return centered
    }

    private fun hzToMel(hz: Double): Double = 2595.0 * log10(1.0 + hz / 700.0)

    private fun melToHz(mel: Double): Double = 700.0 * (Math.pow(10.0, mel / 2595.0) - 1.0)

    private fun buildMelFilterbank(): Array<DoubleArray> {
        val minMel = hzToMel(MIN_FREQ_HZ)
        val maxMel = hzToMel(MAX_FREQ_HZ)
        val melPoints = DoubleArray(NUM_BANDS + 2) { i ->
            minMel + (maxMel - minMel) * i / (NUM_BANDS + 1)
        }
        val binFreqStep = SAMPLE_RATE_HZ.toDouble() / FFT_SIZE
        val binIndices = DoubleArray(NUM_BANDS + 2) { i ->
            melToHz(melPoints[i]) / binFreqStep
        }

        return Array(NUM_BANDS) { b ->
            val left = binIndices[b]
            val center = binIndices[b + 1]
            val right = binIndices[b + 2]
            DoubleArray(SPECTRUM_BINS) { k ->
                val kf = k.toDouble()
                when {
                    kf >= left && kf <= center && center > left -> (kf - left) / (center - left)
                    kf > center && kf <= right && right > center -> (right - kf) / (right - center)
                    else -> 0.0
                }
            }
        }
    }

    /** In-place iterative Cooley-Tukey radix-2 FFT. */
    private fun fft(real: DoubleArray, imag: DoubleArray) {
        val n = real.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]; real[i] = real[j]; real[j] = tr
                val ti = imag[i]; imag[i] = imag[j]; imag[j] = ti
            }
        }

        var len = 2
        while (len <= n) {
            val angle = -2.0 * PI / len
            val wLenR = cos(angle)
            val wLenI = sin(angle)
            val half = len shr 1
            var i = 0
            while (i < n) {
                var wR = 1.0
                var wI = 0.0
                for (k in 0 until half) {
                    val uR = real[i + k]
                    val uI = imag[i + k]
                    val vR = real[i + k + half] * wR - imag[i + k + half] * wI
                    val vI = real[i + k + half] * wI + imag[i + k + half] * wR
                    real[i + k] = uR + vR
                    imag[i + k] = uI + vI
                    real[i + k + half] = uR - vR
                    imag[i + k + half] = uI - vI
                    val nextWR = wR * wLenR - wI * wLenI
                    wI = wR * wLenI + wI * wLenR
                    wR = nextWR
                }
                i += len
            }
            len = len shl 1
        }
    }
}
