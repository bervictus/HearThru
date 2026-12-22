package com.bervictus.hearthru

import android.media.AudioManager
import com.bervictus.hearthru.audio.MediaFocusController
import com.bervictus.hearthru.model.AlertUrgency
import com.bervictus.hearthru.model.MediaAlertBehavior
import org.junit.Assert.assertEquals
import org.junit.Test

class MediaFocusPolicyTest {

    @Test
    fun duckModeUpgradesToFullPauseForCriticalAlerts() {
        assertEquals(
            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT,
            MediaFocusController.resolveFocusGain(MediaAlertBehavior.DUCK, AlertUrgency.CRITICAL)
        )
        assertEquals(
            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,
            MediaFocusController.resolveFocusGain(MediaAlertBehavior.DUCK, AlertUrgency.ATTENTION)
        )
        assertEquals(
            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,
            MediaFocusController.resolveFocusGain(MediaAlertBehavior.DUCK, AlertUrgency.INFO)
        )
    }

    @Test
    fun pauseModesUseExpectedFocusTypesRegardlessOfUrgency() {
        for (urgency in AlertUrgency.entries) {
            assertEquals(
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT,
                MediaFocusController.resolveFocusGain(MediaAlertBehavior.PAUSE_RESUME, urgency)
            )
            assertEquals(
                AudioManager.AUDIOFOCUS_GAIN,
                MediaFocusController.resolveFocusGain(MediaAlertBehavior.PAUSE_MANUAL, urgency)
            )
        }
    }

    @Test
    fun mediaAlertBehaviorCyclesCleanly() {
        assertEquals(MediaAlertBehavior.DUCK, MediaAlertBehavior.PAUSE_RESUME.next())
        assertEquals(MediaAlertBehavior.PAUSE_MANUAL, MediaAlertBehavior.DUCK.next())
        assertEquals(MediaAlertBehavior.PAUSE_RESUME, MediaAlertBehavior.PAUSE_MANUAL.next())
    }
}
