package com.bervictus.hearthru.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.SystemClock
import android.view.KeyEvent
import com.bervictus.hearthru.model.AlertUrgency
import com.bervictus.hearthru.model.MediaAlertBehavior

class MediaFocusController(context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var currentFocusRequest: AudioFocusRequest? = null
    private var isTransientFocusActive: Boolean = false

    private val audioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    @Synchronized
    fun handleAlertMedia(behavior: MediaAlertBehavior, urgency: AlertUrgency): Boolean {
        val focusGain = resolveFocusGain(behavior, urgency)
        return requestFocusForGain(focusGain)
    }

    @Synchronized
    fun pauseBackgroundMedia(autoResume: Boolean): Boolean {
        val behavior = if (autoResume) MediaAlertBehavior.PAUSE_RESUME else MediaAlertBehavior.PAUSE_MANUAL
        return handleAlertMedia(behavior, AlertUrgency.CRITICAL)
    }

    private fun requestFocusForGain(focusGain: Int): Boolean {
        // Release any previous request before acquiring a new one
        currentFocusRequest?.let { old ->
            audioManager.abandonAudioFocusRequest(old)
            currentFocusRequest = null
        }

        val isTransient = focusGain != AudioManager.AUDIOFOCUS_GAIN
        val willPauseWhenDucked = focusGain != AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK

        val request = AudioFocusRequest.Builder(focusGain)
            .setAudioAttributes(audioAttributes)
            .setAcceptsDelayedFocusGain(false)
            .setWillPauseWhenDucked(willPauseWhenDucked)
            .setOnAudioFocusChangeListener { }
            .build()

        val result = audioManager.requestAudioFocus(request)
        currentFocusRequest = request
        isTransientFocusActive = isTransient

        if (focusGain == AudioManager.AUDIOFOCUS_GAIN) {
            // Also send explicit media pause key event for players that ignore permanent focus loss
            dispatchMediaPauseKey()
        }

        return result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    @Synchronized
    fun releaseFocusIfTransient() {
        if (!isTransientFocusActive) return
        currentFocusRequest?.let { request ->
            audioManager.abandonAudioFocusRequest(request)
        }
        currentFocusRequest = null
        isTransientFocusActive = false
    }

    @Synchronized
    fun releaseAll() {
        currentFocusRequest?.let { request ->
            audioManager.abandonAudioFocusRequest(request)
        }
        currentFocusRequest = null
        isTransientFocusActive = false
    }

    private fun dispatchMediaPauseKey() {
        val now = SystemClock.uptimeMillis()
        val downEvent = KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE, 0)
        val upEvent = KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PAUSE, 0)
        audioManager.dispatchMediaKeyEvent(downEvent)
        audioManager.dispatchMediaKeyEvent(upEvent)
    }

    companion object {
        fun resolveFocusGain(behavior: MediaAlertBehavior, urgency: AlertUrgency): Int = when (behavior) {
            MediaAlertBehavior.PAUSE_MANUAL -> AudioManager.AUDIOFOCUS_GAIN
            MediaAlertBehavior.PAUSE_RESUME -> AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
            MediaAlertBehavior.DUCK -> if (urgency == AlertUrgency.CRITICAL) {
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
            } else {
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
            }
        }
    }
}
