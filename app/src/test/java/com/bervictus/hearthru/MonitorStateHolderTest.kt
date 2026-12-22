package com.bervictus.hearthru

import com.bervictus.hearthru.data.MonitorStateHolder
import com.bervictus.hearthru.model.AlertEvent
import com.bervictus.hearthru.model.ListeningStatus
import com.bervictus.hearthru.model.LiveSoundScore
import com.bervictus.hearthru.model.SoundCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MonitorStateHolderTest {

    private fun sampleAlert(): AlertEvent = AlertEvent(
        id = "alert-1",
        category = SoundCategory.CAR_HORN,
        matchedLabel = "Horn",
        confidence = 0.92f,
        timestampMs = 1_000L,
        isTest = false
    )

    @Test
    fun clearActiveAlertToIdleResetsAudioLevelAndScores() {
        val holder = MonitorStateHolder()
        holder.setStatus(ListeningStatus.LISTENING)
        holder.updateAudioLevel(-18f, 0.72f)
        holder.updateTopScores(listOf(LiveSoundScore("Siren", 0.8f, SoundCategory.SIREN)))
        holder.setActiveAlert(sampleAlert())

        holder.clearActiveAlert(ListeningStatus.IDLE)
        val state = holder.state.value

        assertEquals(ListeningStatus.IDLE, state.status)
        assertNull(state.activeAlert)
        assertEquals(-60f, state.audioLevelDb, 0.001f)
        assertEquals(0f, state.normalizedLevel, 0.001f)
        assertTrue(state.liveTopScores.isEmpty())
    }

    @Test
    fun clearActiveAlertToStandbyResetsScoresAndAudioWhenNoPassThrough() {
        val holder = MonitorStateHolder()
        holder.setStatus(ListeningStatus.LISTENING)
        holder.updateAudioLevel(-22f, 0.60f)
        holder.updateTopScores(listOf(LiveSoundScore("Doorbell", 0.7f, SoundCategory.DOORBELL)))
        holder.setActiveAlert(sampleAlert())

        holder.clearActiveAlert(ListeningStatus.STANDBY_NO_HEADSET)
        val state = holder.state.value

        assertEquals(ListeningStatus.STANDBY_NO_HEADSET, state.status)
        assertNull(state.activeAlert)
        assertEquals(-60f, state.audioLevelDb, 0.001f)
        assertEquals(0f, state.normalizedLevel, 0.001f)
        assertTrue(state.liveTopScores.isEmpty())
    }

    @Test
    fun clearActiveAlertToStandbyKeepsAudioWhenPassThroughActive() {
        val holder = MonitorStateHolder()
        holder.setStatus(ListeningStatus.LISTENING)
        holder.updateAudioLevel(-20f, 0.65f)
        holder.updateTopScores(listOf(LiveSoundScore("Speech", 0.6f, SoundCategory.HUMAN_CALLING)))
        holder.setActiveAlert(sampleAlert())
        holder.setPassThroughState(active = true, isManual = true, endElapsedMs = 0L)

        holder.clearActiveAlert(ListeningStatus.STANDBY_NO_HEADSET)
        val state = holder.state.value

        assertEquals(ListeningStatus.STANDBY_NO_HEADSET, state.status)
        assertNull(state.activeAlert)
        assertEquals(-20f, state.audioLevelDb, 0.001f)
        assertEquals(0.65f, state.normalizedLevel, 0.001f)
        assertTrue(state.liveTopScores.isEmpty())
    }

    @Test
    fun clearActiveAlertToListeningPreservesAudioLevelAndScores() {
        val holder = MonitorStateHolder()
        val scores = listOf(LiveSoundScore("Bark", 0.64f, SoundCategory.DOG_BARK))
        holder.setStatus(ListeningStatus.LISTENING)
        holder.updateAudioLevel(-25f, 0.50f)
        holder.updateTopScores(scores)
        holder.setActiveAlert(sampleAlert())

        holder.clearActiveAlert(ListeningStatus.LISTENING)
        val state = holder.state.value

        assertEquals(ListeningStatus.LISTENING, state.status)
        assertNull(state.activeAlert)
        assertEquals(-25f, state.audioLevelDb, 0.001f)
        assertEquals(0.50f, state.normalizedLevel, 0.001f)
        assertEquals(scores, state.liveTopScores)
    }
}
