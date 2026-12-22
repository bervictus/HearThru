package com.bervictus.hearthru.audio

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.NoiseSuppressor
import android.os.Process
import android.os.SystemClock
import android.util.Log
import com.bervictus.hearthru.model.PassThroughMode
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Low-latency live ambient pass-through engine streaming 48 kHz mono PCM16
 * from the selected microphone through [AudioDspProcessor] into an [AudioTrack]
 * routed to headphones via `USAGE_MEDIA`.
 */
class AmbientPassThroughPlayer(
    private val onAudioLevel: (db: Float, normalized: Float) -> Unit,
    private val onError: () -> Unit
) {
    private val dsp = AudioDspProcessor()
    private val runningFlag = AtomicBoolean(false)
    private val resourceLock = Any()

    @Volatile
    private var currentGain = 1.5f

    @Volatile
    private var currentMode: PassThroughMode = PassThroughMode.NATURAL

    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null
    private var noiseSuppressor: NoiseSuppressor? = null
    private var sessionReleased: AtomicBoolean? = null
    private var workerThread: Thread? = null

    fun isRunning(): Boolean = runningFlag.get()

    fun setGain(gain: Float) {
        currentGain = gain.coerceIn(0.5f, 2.5f)
    }

    fun setMode(mode: PassThroughMode) {
        currentMode = mode
        synchronized(resourceLock) {
            runCatching {
                noiseSuppressor?.enabled = (mode != PassThroughMode.NATURAL)
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun start(
        preferredDevice: AudioDeviceInfo?,
        gain: Float,
        mode: PassThroughMode = PassThroughMode.NATURAL
    ): Boolean {
        if (runningFlag.get()) {
            setGain(gain)
            setMode(mode)
            return true
        }

        val minRecordBytes = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val minTrackBytes = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minRecordBytes <= 0 || minTrackBytes <= 0) {
            Log.e(TAG, "Invalid buffer size: rec=$minRecordBytes track=$minTrackBytes")
            return false
        }

        val recordBufferBytes = maxOf(minRecordBytes, CHUNK_SAMPLES * BYTES_PER_SAMPLE * 4)
        val trackBufferBytes = maxOf(minTrackBytes, CHUNK_SAMPLES * BYTES_PER_SAMPLE * 3)

        val record = try {
            AudioRecord.Builder()
                .setAudioSource(MediaRecorder.AudioSource.MIC)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                        .build()
                )
                .setBufferSizeInBytes(recordBufferBytes)
                .build()
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException creating AudioRecord", e)
            return false
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to create AudioRecord", t)
            return false
        }

        if (record.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { record.release() }
            Log.e(TAG, "AudioRecord not initialized")
            return false
        }

        if (preferredDevice != null) {
            runCatching { record.setPreferredDevice(preferredDevice) }
        }

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .setBufferSizeInBytes(trackBufferBytes)
                .build()
        } catch (t: Throwable) {
            runCatching { record.release() }
            Log.e(TAG, "Failed to create AudioTrack", t)
            return false
        }

        if (track.state != AudioTrack.STATE_INITIALIZED) {
            runCatching { track.release() }
            runCatching { record.release() }
            Log.e(TAG, "AudioTrack not initialized")
            return false
        }

        try {
            record.startRecording()
            if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                throw IllegalStateException("AudioRecord failed to enter recording state")
            }
            track.play()
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to start pass-through audio streams", t)
            safeRelease(record, track)
            return false
        }

        val ns: NoiseSuppressor? = runCatching {
            if (NoiseSuppressor.isAvailable()) {
                NoiseSuppressor.create(record.audioSessionId)?.apply {
                    enabled = (mode != PassThroughMode.NATURAL)
                }
            } else {
                null
            }
        }.getOrNull()

        dsp.reset()
        setGain(gain)
        currentMode = mode
        runningFlag.set(true)

        val released = AtomicBoolean(false)
        synchronized(resourceLock) {
            audioRecord = record
            audioTrack = track
            noiseSuppressor = ns
            sessionReleased = released
            val thread = Thread({
                runPassThroughLoop(record, track, ns, released)
            }, "HearThruPassThrough")
            workerThread = thread
            thread.start()
        }

        return true
    }

    private fun runPassThroughLoop(
        record: AudioRecord,
        track: AudioTrack,
        ns: NoiseSuppressor?,
        released: AtomicBoolean
    ) {
        runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO) }

        val buffer = ShortArray(CHUNK_SAMPLES)
        var lastLevelEmitMs = 0L

        try {
            while (runningFlag.get()) {
                val read = record.read(buffer, 0, buffer.size, AudioRecord.READ_BLOCKING)
                if (!runningFlag.get()) break

                if (read > 0) {
                    val (db, normalized) = dsp.processInPlace(buffer, read, currentGain, currentMode)
                    val written = track.write(buffer, 0, read, AudioTrack.WRITE_BLOCKING)
                    if (written < 0) {
                        Log.e(TAG, "AudioTrack.write error: $written")
                        if (runningFlag.getAndSet(false)) {
                            onError()
                        }
                        break
                    }

                    val nowMs = SystemClock.elapsedRealtime()
                    if (nowMs - lastLevelEmitMs >= LEVEL_EMIT_INTERVAL_MS) {
                        lastLevelEmitMs = nowMs
                        if (runningFlag.get()) {
                            onAudioLevel(db, normalized)
                        }
                    }
                } else if (read < 0) {
                    Log.e(TAG, "AudioRecord.read error: $read")
                    if (runningFlag.getAndSet(false)) {
                        onError()
                    }
                    break
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Pass-through loop failed", t)
            if (runningFlag.getAndSet(false)) {
                onError()
            }
        } finally {
            synchronized(resourceLock) {
                if (audioRecord === record) audioRecord = null
                if (audioTrack === track) audioTrack = null
                if (noiseSuppressor === ns) noiseSuppressor = null
                if (sessionReleased === released) sessionReleased = null
                if (workerThread === Thread.currentThread()) workerThread = null
            }
            safeRelease(record, track, ns, released)
        }
    }

    fun stop() {
        runningFlag.set(false)

        val record: AudioRecord?
        val track: AudioTrack?
        val ns: NoiseSuppressor?
        val released: AtomicBoolean?
        val thread: Thread?
        synchronized(resourceLock) {
            record = audioRecord
            track = audioTrack
            ns = noiseSuppressor
            released = sessionReleased
            thread = workerThread
        }

        // Unblock READ_BLOCKING / WRITE_BLOCKING promptly
        record?.let { runCatching { it.stop() } }
        track?.let {
            runCatching { it.pause() }
            runCatching { it.flush() }
            runCatching { it.stop() }
        }

        if (thread != null && thread !== Thread.currentThread()) {
            runCatching { thread.join(STOP_JOIN_TIMEOUT_MS) }
        }

        if (thread == null || !thread.isAlive) {
            synchronized(resourceLock) {
                if (audioRecord === record) audioRecord = null
                if (audioTrack === track) audioTrack = null
                if (noiseSuppressor === ns) noiseSuppressor = null
                if (sessionReleased === released) sessionReleased = null
                if (workerThread === thread) workerThread = null
            }
            if (record != null || track != null || ns != null) {
                safeRelease(record, track, ns, released)
            }
        }
        dsp.reset()
    }

    private fun safeRelease(
        record: AudioRecord?,
        track: AudioTrack?,
        ns: NoiseSuppressor? = null,
        released: AtomicBoolean? = null
    ) {
        if (released != null && !released.compareAndSet(false, true)) return
        ns?.let { runCatching { it.release() } }
        track?.let {
            runCatching { it.pause() }
            runCatching { it.flush() }
            runCatching { it.stop() }
            runCatching { it.release() }
        }
        record?.let {
            runCatching { it.stop() }
            runCatching { it.release() }
        }
    }

    companion object {
        private const val TAG = "AmbientPassThrough"
        private const val SAMPLE_RATE = 48_000
        private const val BYTES_PER_SAMPLE = 2
        private const val CHUNK_SAMPLES = 576 // ~12 ms at 48 kHz
        private const val LEVEL_EMIT_INTERVAL_MS = 66L // ~15 Hz
        private const val STOP_JOIN_TIMEOUT_MS = 500L
    }
}
