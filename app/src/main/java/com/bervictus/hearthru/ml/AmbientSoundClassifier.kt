package com.bervictus.hearthru.ml

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.SystemClock
import android.util.Log
import com.google.mediapipe.tasks.audio.audioclassifier.AudioClassifier
import com.google.mediapipe.tasks.audio.audioclassifier.AudioClassifier.AudioClassifierOptions
import com.google.mediapipe.tasks.audio.audioclassifier.AudioClassifierResult
import com.google.mediapipe.tasks.audio.core.RunningMode
import com.google.mediapipe.tasks.components.containers.AudioData
import com.google.mediapipe.tasks.core.BaseOptions
import com.bervictus.hearthru.R
import com.bervictus.hearthru.model.CategorySensitivityBias
import com.bervictus.hearthru.model.CustomSoundProfile
import com.bervictus.hearthru.model.LiveSoundScore
import com.bervictus.hearthru.model.SoundCategory
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt

class AmbientSoundClassifier(
    private val context: Context,
    private val onAudioLevel: (db: Float, normalized: Float) -> Unit,
    private val onSoundDetected: (category: SoundCategory, matchedLabel: String, confidence: Float) -> Unit,
    private val onError: (String) -> Unit,
    private val onTopScores: (List<LiveSoundScore>) -> Unit = {},
    private val onCustomSoundDetected: (profile: CustomSoundProfile, similarity: Float) -> Unit = { _, _ -> }
) {

    private val mapper = YamnetCategoryMapper()
    private val temporalTracker = TemporalConfirmationTracker()
    private val classifierLock = Any()
    private val resourceLock = Any()

    private var audioClassifier: AudioClassifier? = null
    private var audioRecord: AudioRecord? = null
    private var recordReleased: AtomicBoolean? = null
    private var captureThread: Thread? = null

    @Volatile
    private var running: Boolean = false

    @Volatile
    private var sensitivity: Float = 0.50f

    @Volatile
    private var enabledCategories: Set<SoundCategory> = SoundCategory.entries.toSet()

    @Volatile
    private var categoryBiases: Map<SoundCategory, CategorySensitivityBias> = emptyMap()

    @Volatile
    private var falseAlarmFilterEnabled: Boolean = true

    @Volatile
    private var customSounds: List<CustomSoundProfile> = emptyList()

    @Volatile
    private var pendingCustomId: String? = null

    @Volatile
    private var pendingCustomTimeMs: Long = 0L

    @Volatile
    private var lastRmsDb: Float = -60f

    @Volatile
    private var muteUntilElapsedMs: Long = 0L

    @Volatile
    private var lastTimestampMs: Long = 0L

    fun isRunning(): Boolean = running

    fun updateSensitivityAndCategories(
        sensitivity: Float,
        enabledCategories: Set<SoundCategory>,
        categoryBiases: Map<SoundCategory, CategorySensitivityBias> = emptyMap()
    ) {
        updateConfig(
            sensitivity = sensitivity,
            enabledCategories = enabledCategories,
            categoryBiases = categoryBiases,
            falseAlarmFilterEnabled = falseAlarmFilterEnabled,
            customSounds = customSounds
        )
    }

    fun updateConfig(
        sensitivity: Float,
        enabledCategories: Set<SoundCategory>,
        categoryBiases: Map<SoundCategory, CategorySensitivityBias> = emptyMap(),
        falseAlarmFilterEnabled: Boolean = true,
        customSounds: List<CustomSoundProfile> = emptyList()
    ) {
        this.sensitivity = sensitivity.coerceIn(0f, 1f)
        this.enabledCategories = enabledCategories
        this.categoryBiases = categoryBiases
        this.falseAlarmFilterEnabled = falseAlarmFilterEnabled
        this.customSounds = customSounds
    }

    fun muteTemporarily(durationMs: Long) {
        val target = SystemClock.elapsedRealtime() + durationMs
        muteUntilElapsedMs = max(muteUntilElapsedMs, target)
        temporalTracker.reset()
        pendingCustomId = null
        pendingCustomTimeMs = 0L
    }

    @SuppressLint("MissingPermission")
    fun start(preferredDevice: AudioDeviceInfo?): Boolean {
        if (running) return true

        val initialized = initClassifier()
        if (!initialized) return false

        val minBufferBytes = AudioRecord.getMinBufferSize(
            SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBufferBytes <= 0) {
            onError(context.getString(R.string.error_mic_buffer))
            releaseClassifier()
            return false
        }

        val bufferSizeBytes = max(minBufferBytes * 2, WINDOW_SAMPLES * 2)

        val record = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSizeBytes
            )
        } catch (e: SecurityException) {
            onError(context.getString(R.string.error_mic_permission))
            releaseClassifier()
            return false
        } catch (e: Exception) {
            onError(context.getString(R.string.error_mic_init))
            releaseClassifier()
            return false
        }

        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            onError(context.getString(R.string.error_mic_hardware))
            releaseClassifier()
            return false
        }

        if (preferredDevice != null) {
            val routed = record.setPreferredDevice(preferredDevice)
            if (!routed) {
                Log.w(TAG, "Preferred input device ${preferredDevice.id} could not be applied; using default")
            }
        }

        try {
            record.startRecording()
        } catch (e: IllegalStateException) {
            record.release()
            onError(context.getString(R.string.error_record_start))
            releaseClassifier()
            return false
        }

        val released = AtomicBoolean(false)
        temporalTracker.reset()
        pendingCustomId = null
        pendingCustomTimeMs = 0L
        synchronized(resourceLock) {
            audioRecord = record
            recordReleased = released
            running = true
            lastTimestampMs = 0L
            val thread = Thread({
                runCaptureLoop(record, released)
            }, "HearThruClassifier")
            captureThread = thread
            thread.start()
        }
        return true
    }

    private fun initClassifier(): Boolean {
        return try {
            val baseOptions = BaseOptions.builder()
                .setModelAssetPath(MODEL_ASSET_PATH)
                .build()

            val options = AudioClassifierOptions.builder()
                .setBaseOptions(baseOptions)
                .setRunningMode(RunningMode.AUDIO_STREAM)
                .setMaxResults(MAX_RESULTS)
                .setScoreThreshold(MIN_MODEL_SCORE_THRESHOLD)
                .setResultListener { result ->
                    handleClassificationResult(result)
                }
                .setErrorListener { error ->
                    Log.e(TAG, "MediaPipe AudioClassifier error", error)
                    onError(context.getString(R.string.error_classifier_runtime))
                }
                .build()

            synchronized(classifierLock) {
                audioClassifier = AudioClassifier.createFromOptions(context, options)
            }
            true
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to initialize MediaPipe AudioClassifier", t)
            onError(context.getString(R.string.error_model_load))
            false
        }
    }

    private fun runCaptureLoop(record: AudioRecord, released: AtomicBoolean) {
        val format = AudioData.AudioDataFormat.builder()
            .setNumOfChannels(1)
            .setSampleRate(SAMPLE_RATE_HZ.toFloat())
            .build()
        val audioData = AudioData.create(format, WINDOW_SAMPLES)

        val windowBuffer = ShortArray(WINDOW_SAMPLES)
        val hopBuffer = ShortArray(HOP_SAMPLES)

        try {
            while (running) {
                val readCount = record.read(hopBuffer, 0, hopBuffer.size, AudioRecord.READ_BLOCKING)
                if (!running) break
                if (readCount < 0) {
                    Log.e(TAG, "AudioRecord.read error: $readCount")
                    if (running) {
                        running = false
                        onError(context.getString(R.string.error_mic_hardware))
                    }
                    break
                }
                if (readCount == 0) {
                    continue
                }

                // Compute live RMS loudness on the newest hop for responsive UI & Speech RMS gate
                val rmsDb = computeRmsDb(hopBuffer, readCount)
                lastRmsDb = rmsDb
                val normalized = ((rmsDb + 55f) / 50f).coerceIn(0f, 1f)
                onAudioLevel(rmsDb, normalized)

                // Maintain 15,600-sample (~0.975s) sliding window with 50% overlap (~0.49s latency)
                if (readCount >= WINDOW_SAMPLES) {
                    System.arraycopy(hopBuffer, readCount - WINDOW_SAMPLES, windowBuffer, 0, WINDOW_SAMPLES)
                } else {
                    val shift = WINDOW_SAMPLES - readCount
                    System.arraycopy(windowBuffer, readCount, windowBuffer, 0, shift)
                    System.arraycopy(hopBuffer, 0, windowBuffer, shift, readCount)
                }

                if (SystemClock.elapsedRealtime() < muteUntilElapsedMs) {
                    continue
                }

                val activeCustomProfiles = customSounds.filter { it.enabled }
                if (activeCustomProfiles.isNotEmpty()) {
                    val windowResult = AcousticFingerprintExtractor.extractFromLiveWindow(windowBuffer, WINDOW_SAMPLES)
                    val customMatch = AcousticFingerprintExtractor.matchCustomSound(
                        windowResult = windowResult,
                        profiles = activeCustomProfiles,
                        sensitivity = sensitivity
                    )
                    val nowElapsed = SystemClock.elapsedRealtime()
                    if (customMatch != null) {
                        val sensDelta = (0.50f - sensitivity.coerceIn(0f, 1f)) * 0.14f
                        val effectiveThreshold = (customMatch.profile.matchThreshold + sensDelta).coerceIn(0.70f, 0.96f)
                        val strongDirectHit = customMatch.similarity >= effectiveThreshold + 0.04f
                        val confirmedSecondHop = pendingCustomId == customMatch.profile.id &&
                            nowElapsed >= pendingCustomTimeMs &&
                            (nowElapsed - pendingCustomTimeMs) <= TemporalConfirmationTracker.MAX_HOP_GAP_MS

                        if (!falseAlarmFilterEnabled || strongDirectHit || confirmedSecondHop) {
                            pendingCustomId = null
                            pendingCustomTimeMs = 0L
                            onCustomSoundDetected(customMatch.profile, customMatch.similarity)
                        } else {
                            pendingCustomId = customMatch.profile.id
                            pendingCustomTimeMs = nowElapsed
                        }
                    } else {
                        pendingCustomId = null
                        pendingCustomTimeMs = 0L
                    }
                } else {
                    pendingCustomId = null
                    pendingCustomTimeMs = 0L
                }

                synchronized(classifierLock) {
                    val classifier = audioClassifier ?: return
                    if (!running) return
                    try {
                        audioData.load(windowBuffer)
                        val now = SystemClock.uptimeMillis()
                        val monotonicTs = if (now <= lastTimestampMs) lastTimestampMs + 1L else now
                        lastTimestampMs = monotonicTs
                        classifier.classifyAsync(audioData, monotonicTs)
                    } catch (e: Exception) {
                        Log.w(TAG, "classifyAsync failed for frame", e)
                    }
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Capture loop failed", t)
            if (running) {
                running = false
                onError(context.getString(R.string.error_mic_hardware))
            }
        } finally {
            synchronized(resourceLock) {
                if (audioRecord === record) audioRecord = null
                if (recordReleased === released) recordReleased = null
                if (captureThread === Thread.currentThread()) captureThread = null
            }
            releaseRecordOnce(record, released)
        }
    }

    private fun handleClassificationResult(result: AudioClassifierResult) {
        if (!running) return
        if (SystemClock.elapsedRealtime() < muteUntilElapsedMs) return

        val labels = result.classificationResults()
            .flatMap { it.classifications() }
            .flatMap { it.categories() }
            .map { category -> category.categoryName() to category.score() }

        val topScores = labels
            .sortedByDescending { it.second }
            .take(3)
            .map { (label, score) ->
                LiveSoundScore(
                    label = label,
                    score = score,
                    matchedCategory = mapper.categoryForLabel(label)
                )
            }
        onTopScores(topScores)

        val rawMatch = mapper.match(
            labels = labels,
            rmsDb = lastRmsDb,
            enabledCategories = enabledCategories,
            sensitivity = sensitivity,
            categoryBiases = categoryBiases
        )

        val confirmed = temporalTracker.evaluate(
            match = rawMatch,
            enabled = falseAlarmFilterEnabled,
            nowElapsedMs = SystemClock.elapsedRealtime()
        )

        if (confirmed != null) {
            onSoundDetected(confirmed.category, confirmed.matchedLabel, confirmed.confidence)
        }
    }

    private fun computeRmsDb(samples: ShortArray, count: Int): Float {
        if (count <= 0) return -60f
        var sumSquares = 0.0
        for (i in 0 until count) {
            val normalizedSample = samples[i] / 32768.0
            sumSquares += normalizedSample * normalizedSample
        }
        val rms = sqrt(sumSquares / count)
        if (rms <= 1e-6) return -60f
        return (20.0 * log10(rms)).toFloat().coerceIn(-60f, 0f)
    }

    fun stop() {
        running = false
        temporalTracker.reset()
        pendingCustomId = null
        pendingCustomTimeMs = 0L

        val record: AudioRecord?
        val released: AtomicBoolean?
        val thread: Thread?
        synchronized(resourceLock) {
            record = audioRecord
            released = recordReleased
            thread = captureThread
        }

        // Unblock READ_BLOCKING promptly
        record?.let { rec ->
            runCatching {
                if (rec.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    rec.stop()
                }
            }
        }

        if (thread != null && thread !== Thread.currentThread()) {
            runCatching { thread.join(STOP_JOIN_TIMEOUT_MS) }
        }

        if (thread == null || !thread.isAlive) {
            synchronized(resourceLock) {
                if (audioRecord === record) audioRecord = null
                if (recordReleased === released) recordReleased = null
                if (captureThread === thread) captureThread = null
            }
            if (record != null && released != null) {
                releaseRecordOnce(record, released)
            }
        }

        releaseClassifier()
    }

    private fun releaseRecordOnce(record: AudioRecord, released: AtomicBoolean) {
        if (!released.compareAndSet(false, true)) return
        runCatching {
            if (record.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                record.stop()
            }
        }
        runCatching { record.release() }
    }

    private fun releaseClassifier() {
        synchronized(classifierLock) {
            audioClassifier?.let { classifier ->
                runCatching { classifier.close() }
            }
            audioClassifier = null
        }
    }

    companion object {
        private const val TAG = "AmbientSoundClassifier"
        private const val MODEL_ASSET_PATH = "yamnet.tflite"
        private const val SAMPLE_RATE_HZ = 16_000
        private const val WINDOW_SAMPLES = 15_600 // 0.975s (YAMNet native window)
        private const val HOP_SAMPLES = 7_800     // ~0.487s (50% overlap)
        private const val MAX_RESULTS = 8
        private const val MIN_MODEL_SCORE_THRESHOLD = 0.15f
        private const val STOP_JOIN_TIMEOUT_MS = 450L
    }
}
