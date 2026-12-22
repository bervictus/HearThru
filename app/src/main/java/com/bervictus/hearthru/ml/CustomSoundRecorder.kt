package com.bervictus.hearthru.ml

import android.annotation.SuppressLint
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * Records a 3-second 16 kHz mono PCM16 sample strictly in memory, extracts its acoustic
 * fingerprint via [AcousticFingerprintExtractor], and discards the raw audio immediately.
 */
object CustomSoundRecorder {

    private const val SAMPLE_RATE_HZ = AcousticFingerprintExtractor.SAMPLE_RATE_HZ
    private const val RECORD_DURATION_MS = 3_000
    private const val TOTAL_SAMPLES = SAMPLE_RATE_HZ * RECORD_DURATION_MS / 1_000
    private const val CHUNK_SAMPLES = 800 // 50 ms at 16 kHz

    @SuppressLint("MissingPermission")
    suspend fun recordSample(
        preferredDevice: AudioDeviceInfo?,
        onProgress: (Float) -> Unit,
        onLevel: (Float) -> Unit
    ): AcousticFingerprintExtractor.ExtractionResult? = withContext(Dispatchers.IO) {
        val minBuffer = AudioRecord.getMinBufferSize(
            SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuffer <= 0) return@withContext null

        val record = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuffer * 2, CHUNK_SAMPLES * 4)
            )
        } catch (_: Throwable) {
            return@withContext null
        }

        if (record.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { record.release() }
            return@withContext null
        }

        if (preferredDevice != null) {
            runCatching { record.setPreferredDevice(preferredDevice) }
        }

        val buffer = ShortArray(TOTAL_SAMPLES)
        var written = 0

        try {
            record.startRecording()
            if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                return@withContext null
            }

            while (isActive && written < TOTAL_SAMPLES) {
                val toRead = minOf(CHUNK_SAMPLES, TOTAL_SAMPLES - written)
                val read = record.read(buffer, written, toRead, AudioRecord.READ_BLOCKING)
                if (read < 0) return@withContext null
                if (read == 0) continue

                var sumSq = 0.0
                for (i in written until written + read) {
                    val v = buffer[i].toDouble() / 32768.0
                    sumSq += v * v
                }
                val rms = sqrt(sumSq / read)
                val db = if (rms <= 1e-6) -60f else (20.0 * log10(rms)).toFloat().coerceIn(-60f, 0f)
                val normalized = ((db + 55f) / 50f).coerceIn(0f, 1f)

                written += read
                onProgress((written.toFloat() / TOTAL_SAMPLES).coerceIn(0f, 1f))
                onLevel(normalized)
            }

            if (!isActive || written < TOTAL_SAMPLES / 2) return@withContext null
            AcousticFingerprintExtractor.extractFromLiveWindow(buffer, written)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        } finally {
            runCatching {
                if (record.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    record.stop()
                }
            }
            runCatching { record.release() }
            buffer.fill(0)
        }
    }
}
