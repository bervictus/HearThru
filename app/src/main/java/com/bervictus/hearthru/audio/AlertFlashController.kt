package com.bervictus.hearthru.audio

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import com.bervictus.hearthru.model.AlertUrgency
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Triggers a brief rear LED torch pulse sequence on urgent alerts using
 * [CameraManager.setTorchMode] (requires no CAMERA permission on API 28+).
 */
class AlertFlashController(context: Context) {

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var cachedCameraId: String? = null

    private val lock = Any()
    private var blinkJob: Job? = null

    fun triggerFlash(urgency: AlertUrgency, isTest: Boolean = false) {
        if (urgency != AlertUrgency.CRITICAL && !isTest) return
        val manager = cameraManager ?: return
        val camId = cachedCameraId ?: findTorchCameraId(manager).also { cachedCameraId = it } ?: return

        synchronized(lock) {
            blinkJob?.cancel()
            blinkJob = scope.launch {
                try {
                    repeat(PULSE_COUNT) { index ->
                        runCatching { manager.setTorchMode(camId, true) }
                        delay(PULSE_ON_MS)
                        runCatching { manager.setTorchMode(camId, false) }
                        if (index < PULSE_COUNT - 1) {
                            delay(PULSE_OFF_MS)
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } finally {
                    runCatching { manager.setTorchMode(camId, false) }
                }
            }
        }
    }

    fun cancel() {
        synchronized(lock) {
            blinkJob?.cancel()
            blinkJob = null
        }
        val manager = cameraManager ?: return
        val camId = cachedCameraId ?: return
        runCatching { manager.setTorchMode(camId, false) }
    }

    private fun findTorchCameraId(manager: CameraManager): String? {
        return runCatching {
            val ids = manager.cameraIdList
            var fallbackId: String? = null
            for (id in ids) {
                val chars = manager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                if (!hasFlash) continue
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                if (facing == CameraCharacteristics.LENS_FACING_BACK) {
                    return@runCatching id
                }
                if (fallbackId == null) {
                    fallbackId = id
                }
            }
            fallbackId
        }.getOrNull()
    }

    companion object {
        private const val PULSE_COUNT = 3
        private const val PULSE_ON_MS = 180L
        private const val PULSE_OFF_MS = 140L
    }
}
