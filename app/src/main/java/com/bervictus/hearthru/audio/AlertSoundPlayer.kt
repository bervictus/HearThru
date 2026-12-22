package com.bervictus.hearthru.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.util.Log
import java.util.Locale

class AlertSoundPlayer(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var mediaPlayer: MediaPlayer? = null
    private var stopToneRunnable: Runnable? = null

    private var tts: TextToSpeech? = null
    @Volatile
    private var ttsReady: Boolean = false
    private var lastTtsLocale: Locale? = null
    private var pendingTtsPhrase: String? = null

    private val alertAttributes: AudioAttributes = AudioAttributes.Builder()
        // USAGE_MEDIA keeps alert tones & TTS strictly inside headphones (never leaks to phone speaker)
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    fun playAlert(ringtoneUriString: String?, ttsEnabled: Boolean, ttsPhrase: String) {
        runOnMain {
            stopAllInternal()

            val uri: Uri? = ringtoneUriString
                ?.takeIf { it.isNotBlank() }
                ?.let { runCatching { Uri.parse(it) }.getOrNull() }
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)

            val tonePlayed = if (uri != null) playTone(uri) else false

            if (ttsEnabled) {
                val delayMs = if (tonePlayed) 950L else 0L
                mainHandler.postDelayed({ speak(ttsPhrase) }, delayMs)
            }
        }
    }

    private fun playTone(uri: Uri): Boolean {
        if (tryPlayUri(uri)) return true
        val fallback = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        if (fallback != null && fallback != uri) {
            return tryPlayUri(fallback)
        }
        return false
    }

    private fun tryPlayUri(uri: Uri): Boolean {
        return try {
            val player = MediaPlayer().apply {
                setAudioAttributes(alertAttributes)
                setDataSource(context, uri)
                isLooping = false
                setOnCompletionListener { releaseMediaPlayer() }
                setOnErrorListener { _, _, _ ->
                    releaseMediaPlayer()
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = player

            val stopper = Runnable { releaseMediaPlayer() }
            stopToneRunnable = stopper
            mainHandler.postDelayed(stopper, MAX_TONE_DURATION_MS)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Unable to play alert tone: $uri", e)
            false
        }
    }

    private fun applyTtsLanguage(engine: TextToSpeech): Boolean {
        val activeLocale = Locale.getDefault()
        var langResult = engine.setLanguage(activeLocale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA ||
            langResult == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            langResult = engine.setLanguage(Locale.ENGLISH)
        }
        lastTtsLocale = activeLocale
        engine.setAudioAttributes(alertAttributes)
        val ok = langResult != TextToSpeech.LANG_MISSING_DATA &&
            langResult != TextToSpeech.LANG_NOT_SUPPORTED
        if (!ok) {
            Log.w(TAG, "No compatible TTS voice installed for locale $activeLocale")
        }
        return ok
    }

    private fun speak(phrase: String) {
        val existing = tts
        if (existing == null) {
            pendingTtsPhrase = phrase
            tts = TextToSpeech(context.applicationContext) { status ->
                runOnMain {
                    val engine = tts
                    if (status == TextToSpeech.SUCCESS && engine != null) {
                        ttsReady = applyTtsLanguage(engine)
                        val pending = pendingTtsPhrase
                        pendingTtsPhrase = null
                        if (ttsReady && pending != null) {
                            engine.speak(pending, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID)
                        }
                    } else {
                        ttsReady = false
                        pendingTtsPhrase = null
                    }
                }
            }
            return
        }

        if (Locale.getDefault() != lastTtsLocale) {
            ttsReady = applyTtsLanguage(existing)
        }

        if (ttsReady) {
            existing.speak(phrase, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID)
        }
    }

    fun stopAll() {
        runOnMain { stopAllInternal() }
    }

    private fun stopAllInternal() {
        mainHandler.removeCallbacksAndMessages(null)
        pendingTtsPhrase = null
        stopToneRunnable = null
        releaseMediaPlayer()
        runCatching { tts?.stop() }
    }

    fun release() {
        runOnMain {
            stopAllInternal()
            runCatching { tts?.shutdown() }
            tts = null
            ttsReady = false
        }
    }

    private fun releaseMediaPlayer() {
        stopToneRunnable?.let { mainHandler.removeCallbacks(it) }
        stopToneRunnable = null
        mediaPlayer?.let { player ->
            runCatching {
                if (player.isPlaying) player.stop()
            }
            runCatching { player.release() }
        }
        mediaPlayer = null
    }

    companion object {
        private const val TAG = "AlertSoundPlayer"
        private const val UTTERANCE_ID = "sound_guard_alert_tts"
        private const val MAX_TONE_DURATION_MS = 2_400L
    }
}
