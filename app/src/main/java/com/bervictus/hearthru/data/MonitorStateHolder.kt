package com.bervictus.hearthru.data

import com.bervictus.hearthru.model.AlertEvent
import com.bervictus.hearthru.model.ListeningStatus
import com.bervictus.hearthru.model.LiveSoundScore
import com.bervictus.hearthru.model.MonitorRuntimeState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class MonitorStateHolder {
    private val _state = MutableStateFlow(MonitorRuntimeState())
    val state: StateFlow<MonitorRuntimeState> = _state.asStateFlow()

    fun setStatus(status: ListeningStatus, errorMessage: String? = null) {
        _state.update { current ->
            val clearPassThrough = status == ListeningStatus.IDLE
            val keepAudioLevel = status == ListeningStatus.LISTENING ||
                status == ListeningStatus.ALERT_ACTIVE ||
                (!clearPassThrough && current.isPassThroughActive)
            current.copy(
                status = status,
                errorMessage = if (status == ListeningStatus.ERROR) errorMessage else null,
                audioLevelDb = if (keepAudioLevel) current.audioLevelDb else -60f,
                normalizedLevel = if (keepAudioLevel) current.normalizedLevel else 0f,
                activeAlert = if (status == ListeningStatus.ALERT_ACTIVE) current.activeAlert else null,
                liveTopScores = if (status == ListeningStatus.LISTENING || status == ListeningStatus.ALERT_ACTIVE) {
                    current.liveTopScores
                } else {
                    emptyList()
                },
                isPassThroughActive = if (clearPassThrough) false else current.isPassThroughActive,
                isManualPassThrough = if (clearPassThrough) false else current.isManualPassThrough,
                passThroughEndElapsedMs = if (clearPassThrough) 0L else current.passThroughEndElapsedMs,
                snoozeEndElapsedMs = if (status == ListeningStatus.IDLE || status == ListeningStatus.LISTENING) {
                    0L
                } else {
                    current.snoozeEndElapsedMs
                }
            )
        }
    }

    fun setSnoozeEndElapsed(endElapsedMs: Long) {
        _state.update { current ->
            current.copy(snoozeEndElapsedMs = endElapsedMs.coerceAtLeast(0L))
        }
    }

    fun setPassThroughState(active: Boolean, isManual: Boolean, endElapsedMs: Long = 0L) {
        _state.update { current ->
            val keepLevel = active || current.status == ListeningStatus.LISTENING || current.status == ListeningStatus.ALERT_ACTIVE
            current.copy(
                isPassThroughActive = active,
                isManualPassThrough = if (active) isManual else false,
                passThroughEndElapsedMs = if (active) endElapsedMs else 0L,
                audioLevelDb = if (keepLevel) current.audioLevelDb else -60f,
                normalizedLevel = if (keepLevel) current.normalizedLevel else 0f
            )
        }
    }

    fun updateAudioLevel(db: Float, normalized: Float) {
        _state.update { current ->
            current.copy(
                audioLevelDb = db,
                normalizedLevel = normalized.coerceIn(0f, 1f)
            )
        }
    }

    fun updateTopScores(scores: List<LiveSoundScore>) {
        _state.update { current ->
            current.copy(liveTopScores = scores)
        }
    }

    fun setActiveAlert(event: AlertEvent) {
        _state.update { current ->
            current.copy(
                status = ListeningStatus.ALERT_ACTIVE,
                activeAlert = event,
                errorMessage = null
            )
        }
    }

    fun clearActiveAlert(restoreStatus: ListeningStatus) {
        _state.update { current ->
            val keepAudioLevel = restoreStatus == ListeningStatus.LISTENING ||
                restoreStatus == ListeningStatus.ALERT_ACTIVE ||
                (restoreStatus != ListeningStatus.IDLE && current.isPassThroughActive)
            val keepScores = restoreStatus == ListeningStatus.LISTENING ||
                restoreStatus == ListeningStatus.ALERT_ACTIVE
            current.copy(
                status = restoreStatus,
                activeAlert = null,
                audioLevelDb = if (keepAudioLevel) current.audioLevelDb else -60f,
                normalizedLevel = if (keepAudioLevel) current.normalizedLevel else 0f,
                liveTopScores = if (keepScores) current.liveTopScores else emptyList()
            )
        }
    }
}
