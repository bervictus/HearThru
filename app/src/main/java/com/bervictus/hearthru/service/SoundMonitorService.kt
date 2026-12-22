package com.bervictus.hearthru.service

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import androidx.core.app.ServiceCompat
import com.bervictus.hearthru.R
import com.bervictus.hearthru.SoundGuardApplication
import com.bervictus.hearthru.audio.AmbientPassThroughPlayer
import com.bervictus.hearthru.ml.AmbientSoundClassifier
import com.bervictus.hearthru.ml.YamnetLabelLocalizer
import com.bervictus.hearthru.model.AlertEvent
import com.bervictus.hearthru.model.AppSettings
import com.bervictus.hearthru.model.CustomSoundProfile
import com.bervictus.hearthru.model.HeadsetState
import com.bervictus.hearthru.model.ListeningStatus
import com.bervictus.hearthru.model.PassThroughMode
import com.bervictus.hearthru.model.SoundCategory
import com.bervictus.hearthru.util.QuietHoursCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

class SoundMonitorService : Service() {

    private val appContainer by lazy { (application as SoundGuardApplication).container }
    private val stateExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "HearThruServiceState")
    }
    private val stateDispatcher = stateExecutor.asCoroutineDispatcher()
    private val serviceScope = CoroutineScope(SupervisorJob() + stateDispatcher)
    private val hardwareLock = Any()

    private var classifier: AmbientSoundClassifier? = null
    private var passThroughPlayer: AmbientPassThroughPlayer? = null
    private var monitorLoopJob: Job? = null
    private var callPollJob: Job? = null
    private var quietHoursTickerJob: Job? = null
    private var snoozeTimerJob: Job? = null
    private var autoResumeJob: Job? = null
    private var autoPassThroughJob: Job? = null

    private var activeMicDeviceId: Int? = UNSET_MIC_ID
    private var activePassThroughMicDeviceId: Int? = UNSET_MIC_ID
    private var hasLoadedInitialState = false
    private var passThroughStartInFlight = false

    @Volatile
    private var isForegroundStarted = false

    @Volatile
    private var monitoringRequested = false

    @Volatile
    private var manualPassThroughActive = false

    @Volatile
    private var passThroughEndElapsedMs = 0L

    @Volatile
    private var snoozeEndElapsedMs = 0L

    @Volatile
    private var latestSettings = AppSettings()

    @Volatile
    private var latestHeadset = HeadsetState()

    @Volatile
    private var latestInCall = false

    private val categoryCooldownMap = ConcurrentHashMap<SoundCategory, Long>()
    private val customSoundCooldownMap = ConcurrentHashMap<String, Long>()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> handleStartMonitoring()
            ACTION_STOP -> serviceScope.launch { handleStopMonitoring() }
            ACTION_DISMISS_ALERT -> serviceScope.launch { handleDismissAlert() }
            ACTION_TEST_ALERT -> handleTestAlert()
            ACTION_TOGGLE_PASS_THROUGH -> handleTogglePassThrough()
            ACTION_EXTEND_PASS_THROUGH -> serviceScope.launch { handleExtendPassThrough() }
            ACTION_SNOOZE -> {
                val duration = intent.getLongExtra(EXTRA_SNOOZE_DURATION_MS, DEFAULT_SNOOZE_DURATION_MS)
                serviceScope.launch { handleSnooze(duration) }
            }
            ACTION_RESUME_SNOOZE -> serviceScope.launch { handleResumeSnooze() }
            null -> {
                // Sticky restart safeguard
                if (!monitoringRequested && !manualPassThroughActive) {
                    stopSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun handleStartMonitoring() {
        if (!ensureForeground(ListeningStatus.LISTENING)) {
            appContainer.monitorStateHolder.setStatus(
                ListeningStatus.ERROR,
                getString(R.string.error_service_no_permission)
            )
            if (!monitoringRequested && !manualPassThroughActive) {
                stopSelf()
            }
            return
        }

        serviceScope.launch {
            monitoringRequested = true
            snoozeTimerJob?.cancel()
            snoozeTimerJob = null
            snoozeEndElapsedMs = 0L
            appContainer.monitorStateHolder.setSnoozeEndElapsed(0L)
            appContainer.notificationHelper.cancelHeadsetPromptNotification()
            appContainer.audioDeviceMonitor.refreshDevices()
            latestHeadset = appContainer.audioDeviceMonitor.headsetState.value
            latestInCall = appContainer.audioDeviceMonitor.isInCall.value

            ensureObserversStarted()
            if (hasLoadedInitialState && !manualPassThroughActive) {
                reconcileClassifierState(latestSettings, latestHeadset, latestInCall)
            }
        }
    }

    private fun ensureObserversStarted() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && callPollJob?.isActive != true) {
            callPollJob = serviceScope.launch {
                while (monitoringRequested || manualPassThroughActive || autoPassThroughJob?.isActive == true || passThroughPlayer?.isRunning() == true) {
                    appContainer.audioDeviceMonitor.refreshCallState()
                    delay(CALL_POLL_INTERVAL_MS)
                }
            }
        }

        if (monitoringRequested && quietHoursTickerJob?.isActive != true) {
            quietHoursTickerJob = serviceScope.launch {
                while (monitoringRequested) {
                    delay(QUIET_HOURS_TICK_MS)
                    if (monitoringRequested && latestSettings.quietHoursEnabled) {
                        reconcileClassifierState(latestSettings, latestHeadset, latestInCall)
                    }
                }
            }
        }

        if (monitorLoopJob?.isActive == true) return

        hasLoadedInitialState = false
        monitorLoopJob = serviceScope.launch {
            combine(
                appContainer.settingsRepository.settingsFlow,
                appContainer.audioDeviceMonitor.headsetState,
                appContainer.audioDeviceMonitor.isInCall
            ) { settings, headset, inCall ->
                Triple(settings, headset, inCall)
            }.collect { (settings, headset, inCall) ->
                latestSettings = settings
                latestHeadset = headset
                latestInCall = inCall
                hasLoadedInitialState = true
                reconcileClassifierState(settings, headset, inCall)
            }
        }
    }

    private fun stopObserversIfIdle() {
        if (monitoringRequested || manualPassThroughActive || autoPassThroughJob?.isActive == true || passThroughPlayer?.isRunning() == true) return
        monitorLoopJob?.cancel()
        monitorLoopJob = null
        hasLoadedInitialState = false
        callPollJob?.cancel()
        callPollJob = null
        quietHoursTickerJob?.cancel()
        quietHoursTickerJob = null
    }

    private fun reconcileClassifierState(
        settings: AppSettings,
        headset: HeadsetState,
        isInCall: Boolean
    ) {
        // Keep pass-through gain & DSP EQ mode synced in real time
        passThroughPlayer?.setGain(settings.passThroughGain.multiplier)
        passThroughPlayer?.setMode(settings.passThroughMode)

        val micLabel = resolveMicLabel(settings.selectedMicDeviceId)
        val headsetLabel = headset.deviceName

        // Zero-feedback safety invariant: pass-through only runs with headset connected & not on a call
        val passThroughActiveOrPending = passThroughPlayer?.isRunning() == true ||
            manualPassThroughActive ||
            autoPassThroughJob?.isActive == true
        if (passThroughActiveOrPending && (!headset.isConnected || isInCall)) {
            autoPassThroughJob?.cancel()
            autoPassThroughJob = null
            autoResumeJob?.cancel()
            autoResumeJob = null
            stopPassThrough(clearManual = true)
            if (!monitoringRequested) {
                stopAlertOutputs()
                appContainer.monitorStateHolder.setStatus(ListeningStatus.IDLE)
                appContainer.mediaFocusController.releaseFocusIfTransient()
                stopObserversIfIdle()
                stopForegroundAndSelf()
                return
            }
        }

        // Manual pass-through takes exclusive ownership of microphone
        if (manualPassThroughActive) {
            stopClassifier()
            val runningPt = passThroughPlayer?.isRunning() == true
            if (!runningPt || activePassThroughMicDeviceId != settings.selectedMicDeviceId) {
                stopPassThrough(clearManual = false)
                val restarted = startPassThrough(
                    selectedMicId = settings.selectedMicDeviceId,
                    gain = settings.passThroughGain.multiplier,
                    mode = settings.passThroughMode,
                    isManual = true,
                    endElapsedMs = 0L
                )
                if (!restarted) {
                    manualPassThroughActive = false
                    appContainer.monitorStateHolder.setStatus(
                        ListeningStatus.ERROR,
                        getString(R.string.error_passthrough_start)
                    )
                    if (!monitoringRequested) {
                        stopObserversIfIdle()
                        stopForegroundAndSelf()
                        return
                    }
                }
            }
            if (manualPassThroughActive) {
                appContainer.notificationHelper.updateMonitorNotification(
                    status = appContainer.monitorStateHolder.state.value.status,
                    micLabel = micLabel,
                    headsetLabel = headsetLabel,
                    isPassThroughActive = true
                )
                return
            }
        }

        // While alert auto-pass-through is active or waiting lead-in, keep classifier stopped
        if (autoPassThroughJob?.isActive == true || passThroughPlayer?.isRunning() == true) {
            return
        }

        if (!monitoringRequested) return

        if (isInCall) {
            stopClassifier()
            if (appContainer.monitorStateHolder.state.value.status != ListeningStatus.ALERT_ACTIVE) {
                appContainer.monitorStateHolder.setStatus(ListeningStatus.STANDBY_IN_CALL)
                appContainer.notificationHelper.updateMonitorNotification(
                    ListeningStatus.STANDBY_IN_CALL,
                    micLabel,
                    null
                )
                SoundGuardTileService.requestTileRefresh(applicationContext)
            }
            return
        }

        if (snoozeEndElapsedMs > SystemClock.elapsedRealtime()) {
            stopClassifier()
            if (appContainer.monitorStateHolder.state.value.status != ListeningStatus.ALERT_ACTIVE) {
                appContainer.monitorStateHolder.setStatus(ListeningStatus.STANDBY_SNOOZED)
                appContainer.notificationHelper.updateMonitorNotification(
                    ListeningStatus.STANDBY_SNOOZED,
                    micLabel,
                    null
                )
                SoundGuardTileService.requestTileRefresh(applicationContext)
            }
            return
        } else if (snoozeEndElapsedMs != 0L) {
            snoozeEndElapsedMs = 0L
            appContainer.monitorStateHolder.setSnoozeEndElapsed(0L)
        }

        if (QuietHoursCalculator.isQuietHoursNow(settings)) {
            stopClassifier()
            if (appContainer.monitorStateHolder.state.value.status != ListeningStatus.ALERT_ACTIVE) {
                appContainer.monitorStateHolder.setStatus(ListeningStatus.STANDBY_QUIET_HOURS)
                appContainer.notificationHelper.updateMonitorNotification(
                    ListeningStatus.STANDBY_QUIET_HOURS,
                    micLabel,
                    null
                )
                SoundGuardTileService.requestTileRefresh(applicationContext)
            }
            return
        }

        val shouldStandby = settings.headsetOnlyMode && !headset.isConnected
        if (shouldStandby) {
            stopClassifier()
            if (appContainer.monitorStateHolder.state.value.status != ListeningStatus.ALERT_ACTIVE) {
                appContainer.monitorStateHolder.setStatus(ListeningStatus.STANDBY_NO_HEADSET)
                appContainer.notificationHelper.updateMonitorNotification(
                    ListeningStatus.STANDBY_NO_HEADSET,
                    micLabel,
                    null
                )
                SoundGuardTileService.requestTileRefresh(applicationContext)
            }
            return
        }

        val running = classifier?.isRunning() == true
        if (!running || activeMicDeviceId != settings.selectedMicDeviceId) {
            stopClassifier()
            startClassifier(settings.selectedMicDeviceId, micLabel, headsetLabel)
        } else {
            classifier?.updateConfig(
                sensitivity = settings.sensitivity,
                enabledCategories = settings.enabledCategories,
                categoryBiases = settings.categoryBiases,
                falseAlarmFilterEnabled = settings.falseAlarmFilterEnabled,
                customSounds = settings.customSounds
            )
            appContainer.notificationHelper.updateMonitorNotification(
                appContainer.monitorStateHolder.state.value.status,
                micLabel,
                headsetLabel
            )
        }
    }

    private fun startClassifier(selectedMicId: Int?, micLabel: String, headsetLabel: String?) {
        val preferredDevice = appContainer.audioDeviceMonitor.findInputDeviceInfo(selectedMicId)
        activeMicDeviceId = selectedMicId

        val newClassifier = AmbientSoundClassifier(
            context = applicationContext,
            onAudioLevel = { db, normalized ->
                appContainer.monitorStateHolder.updateAudioLevel(db, normalized)
            },
            onSoundDetected = { category, matchedLabel, confidence ->
                serviceScope.launch {
                    onHazardDetected(category, matchedLabel, confidence, isTest = false)
                }
            },
            onError = { message ->
                serviceScope.launch {
                    Log.e(TAG, "Classifier error: $message")
                    appContainer.monitorStateHolder.setStatus(ListeningStatus.ERROR, message)
                    appContainer.notificationHelper.updateMonitorNotification(
                        ListeningStatus.ERROR,
                        micLabel,
                        headsetLabel
                    )
                    SoundGuardTileService.requestTileRefresh(applicationContext)
                }
            },
            onTopScores = { scores ->
                appContainer.monitorStateHolder.updateTopScores(scores)
            },
            onCustomSoundDetected = { profile, similarity ->
                serviceScope.launch {
                    onCustomHazardDetected(profile, similarity)
                }
            }
        )

        newClassifier.updateConfig(
            sensitivity = latestSettings.sensitivity,
            enabledCategories = latestSettings.enabledCategories,
            categoryBiases = latestSettings.categoryBiases,
            falseAlarmFilterEnabled = latestSettings.falseAlarmFilterEnabled,
            customSounds = latestSettings.customSounds
        )

        val started = newClassifier.start(preferredDevice)
        if (started) {
            classifier = newClassifier
            if (appContainer.monitorStateHolder.state.value.status != ListeningStatus.ALERT_ACTIVE) {
                appContainer.monitorStateHolder.setStatus(ListeningStatus.LISTENING)
            }
            appContainer.notificationHelper.updateMonitorNotification(
                ListeningStatus.LISTENING,
                micLabel,
                headsetLabel
            )
            SoundGuardTileService.requestTileRefresh(applicationContext)
        } else {
            newClassifier.stop()
        }
    }

    private fun stopClassifier() {
        synchronized(hardwareLock) {
            val current = classifier
            classifier = null
            activeMicDeviceId = UNSET_MIC_ID
            current?.stop()
        }
    }

    private fun startPassThrough(
        selectedMicId: Int?,
        gain: Float,
        mode: PassThroughMode,
        isManual: Boolean,
        endElapsedMs: Long
    ): Boolean {
        if (!latestHeadset.isConnected || latestInCall) {
            return false
        }
        stopPassThrough(clearManual = false)
        activePassThroughMicDeviceId = selectedMicId
        val preferredDevice = appContainer.audioDeviceMonitor.findInputDeviceInfo(selectedMicId)

        val player = AmbientPassThroughPlayer(
            onAudioLevel = { db, normalized ->
                if (passThroughPlayer?.isRunning() == true) {
                    appContainer.monitorStateHolder.updateAudioLevel(db, normalized)
                }
            },
            onError = {
                serviceScope.launch {
                    handlePassThroughRuntimeError()
                }
            }
        )

        val started = player.start(preferredDevice, gain, mode)
        if (started) {
            passThroughPlayer = player
            passThroughEndElapsedMs = endElapsedMs
            appContainer.monitorStateHolder.setPassThroughState(
                active = true,
                isManual = isManual,
                endElapsedMs = endElapsedMs
            )
            return true
        } else {
            activePassThroughMicDeviceId = UNSET_MIC_ID
            return false
        }
    }

    private fun stopPassThrough(clearManual: Boolean) {
        synchronized(hardwareLock) {
            val player = passThroughPlayer
            passThroughPlayer = null
            activePassThroughMicDeviceId = UNSET_MIC_ID
            passThroughEndElapsedMs = 0L
            player?.stop()
            if (clearManual) {
                manualPassThroughActive = false
            }
            appContainer.monitorStateHolder.setPassThroughState(
                active = false,
                isManual = false,
                endElapsedMs = 0L
            )
        }
    }

    private fun stopAlertOutputs() {
        appContainer.alertSoundPlayer.stopAll()
        appContainer.alertVibrator.cancel()
        appContainer.alertFlashController.cancel()
        appContainer.notificationHelper.cancelAlertNotification()
    }

    private fun handlePassThroughRuntimeError() {
        val wasManual = manualPassThroughActive
        stopPassThrough(clearManual = true)
        if (wasManual && !monitoringRequested) {
            appContainer.monitorStateHolder.setStatus(
                ListeningStatus.ERROR,
                getString(R.string.error_passthrough_start)
            )
            stopObserversIfIdle()
            stopForegroundAndSelf()
        } else if (appContainer.monitorStateHolder.state.value.status == ListeningStatus.ALERT_ACTIVE) {
            handleAlertWindowFinished()
        } else if (monitoringRequested) {
            reconcileClassifierState(latestSettings, latestHeadset, latestInCall)
        }
    }

    private fun handleTogglePassThrough() {
        if (manualPassThroughActive) {
            serviceScope.launch {
                stopPassThrough(clearManual = true)
                if (appContainer.monitorStateHolder.state.value.status != ListeningStatus.ALERT_ACTIVE) {
                    appContainer.mediaFocusController.releaseFocusIfTransient()
                }
                if (monitoringRequested) {
                    reconcileClassifierState(latestSettings, latestHeadset, latestInCall)
                } else {
                    appContainer.monitorStateHolder.setStatus(ListeningStatus.IDLE)
                    stopObserversIfIdle()
                    stopForegroundAndSelf()
                }
                SoundGuardTileService.requestTileRefresh(applicationContext)
                PassThroughTileService.requestTileRefresh(applicationContext)
            }
            return
        }

        appContainer.audioDeviceMonitor.refreshDevices()
        val headset = appContainer.audioDeviceMonitor.headsetState.value
        val inCall = appContainer.audioDeviceMonitor.isInCall.value
        latestHeadset = headset
        latestInCall = inCall

        if (!headset.isConnected || inCall) {
            if (!monitoringRequested && !isForegroundStarted) {
                // Satisfy startForegroundService() contract on Android 8+ before stopping
                ensureForeground(ListeningStatus.IDLE)
                stopForegroundAndSelf()
            }
            return
        }

        val currentStatus = appContainer.monitorStateHolder.state.value.status
        if (!ensureForeground(currentStatus, isPassThroughActive = true)) {
            appContainer.monitorStateHolder.setStatus(
                ListeningStatus.ERROR,
                getString(R.string.error_service_no_permission)
            )
            if (!monitoringRequested) {
                stopSelf()
            }
            return
        }

        serviceScope.launch {
            if (manualPassThroughActive || passThroughStartInFlight) return@launch
            passThroughStartInFlight = true
            try {
                latestSettings = appContainer.settingsRepository.settingsFlow.first()
                appContainer.audioDeviceMonitor.refreshDevices()
                latestHeadset = appContainer.audioDeviceMonitor.headsetState.value
                latestInCall = appContainer.audioDeviceMonitor.isInCall.value

                if (!latestHeadset.isConnected || latestInCall) {
                    if (!monitoringRequested) {
                        stopForegroundAndSelf()
                    }
                    return@launch
                }

                autoResumeJob?.cancel()
                autoResumeJob = null
                autoPassThroughJob?.cancel()
                autoPassThroughJob = null
                if (appContainer.monitorStateHolder.state.value.status == ListeningStatus.ALERT_ACTIVE) {
                    stopAlertOutputs()
                    appContainer.monitorStateHolder.clearActiveAlert(
                        if (monitoringRequested) ListeningStatus.LISTENING else ListeningStatus.IDLE
                    )
                }
                stopClassifier()

                manualPassThroughActive = true
                val started = startPassThrough(
                    selectedMicId = latestSettings.selectedMicDeviceId,
                    gain = latestSettings.passThroughGain.multiplier,
                    mode = latestSettings.passThroughMode,
                    isManual = true,
                    endElapsedMs = 0L
                )
                if (started) {
                    ensureObserversStarted()
                    appContainer.notificationHelper.updateMonitorNotification(
                        status = appContainer.monitorStateHolder.state.value.status,
                        micLabel = resolveMicLabel(latestSettings.selectedMicDeviceId),
                        headsetLabel = latestHeadset.deviceName,
                        isPassThroughActive = true
                    )
                    SoundGuardTileService.requestTileRefresh(applicationContext)
                    PassThroughTileService.requestTileRefresh(applicationContext)
                } else {
                    manualPassThroughActive = false
                    if (monitoringRequested) {
                        reconcileClassifierState(latestSettings, latestHeadset, latestInCall)
                    } else {
                        appContainer.monitorStateHolder.setStatus(
                            ListeningStatus.ERROR,
                            getString(R.string.error_passthrough_start)
                        )
                        stopForegroundAndSelf()
                    }
                }
            } finally {
                passThroughStartInFlight = false
            }
        }
    }

    private fun handleExtendPassThrough() {
        val state = appContainer.monitorStateHolder.state.value
        if (state.status != ListeningStatus.ALERT_ACTIVE ||
            !state.isPassThroughActive ||
            manualPassThroughActive
        ) {
            return
        }
        val base = maxOf(passThroughEndElapsedMs, SystemClock.elapsedRealtime())
        val newEnd = base + PASS_THROUGH_EXTEND_MS
        passThroughEndElapsedMs = newEnd
        appContainer.monitorStateHolder.setPassThroughState(
            active = true,
            isManual = false,
            endElapsedMs = newEnd
        )
        scheduleAutoAlertFinishAt(newEnd)
    }

    private fun scheduleAutoAlertFinishAt(endElapsedMs: Long) {
        autoResumeJob?.cancel()
        autoResumeJob = serviceScope.launch {
            val remainingMs = (endElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
            delay(remainingMs)
            handleAlertWindowFinished()
        }
    }

    private fun handleSnooze(durationMs: Long) {
        if (!monitoringRequested) return
        val safeDuration = durationMs.coerceIn(MIN_SNOOZE_DURATION_MS, MAX_SNOOZE_DURATION_MS)

        autoResumeJob?.cancel()
        autoResumeJob = null
        autoPassThroughJob?.cancel()
        autoPassThroughJob = null
        appContainer.alertSoundPlayer.stopAll()
        appContainer.alertVibrator.cancel()
        appContainer.alertFlashController.cancel()
        appContainer.notificationHelper.cancelAlertNotification()
        if (!manualPassThroughActive) {
            stopPassThrough(clearManual = true)
        }
        appContainer.mediaFocusController.releaseFocusIfTransient()

        val endElapsed = SystemClock.elapsedRealtime() + safeDuration
        snoozeEndElapsedMs = endElapsed
        appContainer.monitorStateHolder.setSnoozeEndElapsed(endElapsed)
        if (appContainer.monitorStateHolder.state.value.status == ListeningStatus.ALERT_ACTIVE) {
            appContainer.monitorStateHolder.clearActiveAlert(ListeningStatus.STANDBY_SNOOZED)
        }

        snoozeTimerJob?.cancel()
        snoozeTimerJob = serviceScope.launch {
            delay(safeDuration)
            snoozeEndElapsedMs = 0L
            appContainer.monitorStateHolder.setSnoozeEndElapsed(0L)
            if (monitoringRequested) {
                reconcileClassifierState(latestSettings, latestHeadset, latestInCall)
            }
        }

        reconcileClassifierState(latestSettings, latestHeadset, latestInCall)
    }

    private fun handleResumeSnooze() {
        snoozeTimerJob?.cancel()
        snoozeTimerJob = null
        snoozeEndElapsedMs = 0L
        appContainer.monitorStateHolder.setSnoozeEndElapsed(0L)
        if (monitoringRequested) {
            reconcileClassifierState(latestSettings, latestHeadset, latestInCall)
        }
    }

    private fun stopForegroundAndSelf() {
        SoundGuardTileService.requestTileRefresh(applicationContext)
        PassThroughTileService.requestTileRefresh(applicationContext)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        isForegroundStarted = false
        stopSelf()
    }

    private fun onHazardDetected(
        category: SoundCategory,
        matchedLabel: String,
        confidence: Float,
        isTest: Boolean
    ) {
        val now = System.currentTimeMillis()
        if (!isTest) {
            val lastTriggered = categoryCooldownMap[category] ?: 0L
            if (now - lastTriggered < CATEGORY_COOLDOWN_MS) {
                return
            }
            categoryCooldownMap[category] = now
        }

        val displayMatchedLabel = if (isTest) {
            matchedLabel
        } else {
            YamnetLabelLocalizer.localize(this, matchedLabel)
        }

        val event = AlertEvent(
            id = UUID.randomUUID().toString(),
            category = category,
            matchedLabel = displayMatchedLabel,
            confidence = confidence,
            timestampMs = now,
            isTest = isTest
        )
        dispatchAlertEvent(event, ttsPhrase = getString(category.ttsPhraseRes))
    }

    private fun onCustomHazardDetected(
        profile: CustomSoundProfile,
        similarity: Float
    ) {
        val now = System.currentTimeMillis()
        val lastTriggered = customSoundCooldownMap[profile.id] ?: 0L
        if (now - lastTriggered < CATEGORY_COOLDOWN_MS) {
            return
        }
        customSoundCooldownMap[profile.id] = now

        val event = AlertEvent(
            id = UUID.randomUUID().toString(),
            category = SoundCategory.DOORBELL,
            matchedLabel = getString(R.string.custom_sound_matched_label),
            confidence = similarity.coerceIn(0f, 1f),
            timestampMs = now,
            isTest = false,
            customSoundId = profile.id,
            customSoundName = profile.name,
            customUrgency = profile.urgency
        )
        dispatchAlertEvent(event, ttsPhrase = profile.name)
    }

    private fun dispatchAlertEvent(event: AlertEvent, ttsPhrase: String) {
        // Prevent self-triggering on our own alert chime or TTS
        classifier?.muteTemporarily(SELF_TRIGGER_MUTE_MS)

        val settings = latestSettings
        val urgency = event.effectiveUrgency

        appContainer.monitorStateHolder.setActiveAlert(event)
        appContainer.mediaFocusController.handleAlertMedia(settings.mediaAlertBehavior, urgency)

        if (settings.vibrationEnabled) {
            appContainer.alertVibrator.triggerPattern(urgency)
        }

        if (settings.flashAlertEnabled) {
            appContainer.alertFlashController.triggerFlash(urgency, isTest = event.isTest)
        }

        appContainer.alertSoundPlayer.playAlert(
            ringtoneUriString = settings.ringtoneUri,
            ttsEnabled = settings.ttsEnabled,
            ttsPhrase = ttsPhrase
        )

        appContainer.notificationHelper.showAlertNotification(event)

        serviceScope.launch {
            appContainer.settingsRepository.recordAlert(event)
        }

        autoResumeJob?.cancel()
        autoPassThroughJob?.cancel()
        autoPassThroughJob = null

        val canAutoPassThrough = settings.autoPassThroughOnAlert &&
            latestHeadset.isConnected &&
            !latestInCall &&
            !manualPassThroughActive

        if (canAutoPassThrough) {
            val leadInMs = if (settings.ttsEnabled) {
                PASS_THROUGH_LEAD_IN_TTS_MS
            } else {
                PASS_THROUGH_LEAD_IN_CHIME_MS
            }
            autoPassThroughJob = serviceScope.launch {
                delay(leadInMs)
                if (!latestHeadset.isConnected || latestInCall || manualPassThroughActive) {
                    handleAlertWindowFinished()
                    return@launch
                }
                stopClassifier()
                val endElapsed = SystemClock.elapsedRealtime() + PASS_THROUGH_DURATION_MS
                val started = startPassThrough(
                    selectedMicId = latestSettings.selectedMicDeviceId,
                    gain = latestSettings.passThroughGain.multiplier,
                    mode = latestSettings.passThroughMode,
                    isManual = false,
                    endElapsedMs = endElapsed
                )
                if (started) {
                    passThroughEndElapsedMs = endElapsed
                    ensureObserversStarted()
                    appContainer.notificationHelper.updateMonitorNotification(
                        status = ListeningStatus.ALERT_ACTIVE,
                        micLabel = resolveMicLabel(latestSettings.selectedMicDeviceId),
                        headsetLabel = latestHeadset.deviceName,
                        isPassThroughActive = true
                    )
                    scheduleAutoAlertFinishAt(endElapsed)
                } else {
                    scheduleAutoAlertFinishAt(SystemClock.elapsedRealtime() + ALERT_DURATION_MS)
                }
            }
        } else {
            autoResumeJob = serviceScope.launch {
                delay(ALERT_DURATION_MS)
                handleAlertWindowFinished()
            }
        }
    }

    private fun handleTestAlert() {
        val wasForeground = isForegroundStarted
        if (!wasForeground && !ensureForeground(ListeningStatus.ALERT_ACTIVE)) {
            if (!monitoringRequested && !manualPassThroughActive) {
                appContainer.monitorStateHolder.setStatus(
                    ListeningStatus.ERROR,
                    getString(R.string.error_service_no_permission)
                )
                stopSelf()
            }
            return
        }

        serviceScope.launch {
            latestSettings = appContainer.settingsRepository.settingsFlow.first()
            appContainer.audioDeviceMonitor.refreshDevices()
            latestHeadset = appContainer.audioDeviceMonitor.headsetState.value
            latestInCall = appContainer.audioDeviceMonitor.isInCall.value
            val sampleCategory = latestSettings.enabledCategories.firstOrNull()
                ?: SoundCategory.CAR_HORN
            onHazardDetected(
                category = sampleCategory,
                matchedLabel = getString(R.string.matched_test_alert),
                confidence = 0.96f,
                isTest = true
            )
        }
    }

    private fun handleDismissAlert() {
        autoResumeJob?.cancel()
        autoResumeJob = null
        autoPassThroughJob?.cancel()
        autoPassThroughJob = null
        stopAlertOutputs()
        if (!manualPassThroughActive) {
            stopPassThrough(clearManual = true)
        }
        handleAlertWindowFinished()
    }

    private fun handleAlertWindowFinished() {
        autoResumeJob?.cancel()
        autoResumeJob = null
        autoPassThroughJob?.cancel()
        autoPassThroughJob = null
        appContainer.notificationHelper.cancelAlertNotification()

        if (!manualPassThroughActive) {
            stopPassThrough(clearManual = true)
        }

        appContainer.mediaFocusController.releaseFocusIfTransient()

        val restoreStatus = when {
            !monitoringRequested -> ListeningStatus.IDLE
            latestInCall -> ListeningStatus.STANDBY_IN_CALL
            snoozeEndElapsedMs > SystemClock.elapsedRealtime() -> ListeningStatus.STANDBY_SNOOZED
            QuietHoursCalculator.isQuietHoursNow(latestSettings) -> ListeningStatus.STANDBY_QUIET_HOURS
            latestSettings.headsetOnlyMode && !latestHeadset.isConnected -> ListeningStatus.STANDBY_NO_HEADSET
            classifier?.isRunning() == true -> ListeningStatus.LISTENING
            else -> ListeningStatus.IDLE
        }

        appContainer.monitorStateHolder.clearActiveAlert(restoreStatus)
        if (monitoringRequested) {
            reconcileClassifierState(latestSettings, latestHeadset, latestInCall)
        } else if (!manualPassThroughActive) {
            stopObserversIfIdle()
            stopForegroundAndSelf()
        }
    }

    private fun handleStopMonitoring() {
        monitoringRequested = false
        manualPassThroughActive = false
        autoResumeJob?.cancel()
        autoResumeJob = null
        autoPassThroughJob?.cancel()
        autoPassThroughJob = null
        monitorLoopJob?.cancel()
        monitorLoopJob = null
        callPollJob?.cancel()
        callPollJob = null
        quietHoursTickerJob?.cancel()
        quietHoursTickerJob = null
        snoozeTimerJob?.cancel()
        snoozeTimerJob = null
        snoozeEndElapsedMs = 0L
        hasLoadedInitialState = false

        stopPassThrough(clearManual = true)
        stopClassifier()
        stopAlertOutputs()
        appContainer.mediaFocusController.releaseAll()
        appContainer.monitorStateHolder.setStatus(ListeningStatus.IDLE)
        stopForegroundAndSelf()
    }

    private fun ensureForeground(
        status: ListeningStatus,
        isPassThroughActive: Boolean = false
    ): Boolean {
        val notification = appContainer.notificationHelper.buildMonitorNotification(
            status = status,
            micLabel = resolveMicLabel(latestSettings.selectedMicDeviceId),
            headsetLabel = latestHeadset.deviceName,
            isPassThroughActive = isPassThroughActive
        )

        return try {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                0
            }
            ServiceCompat.startForeground(
                this,
                NotificationHelper.MONITOR_NOTIFICATION_ID,
                notification,
                fgsType
            )
            isForegroundStarted = true
            true
        } catch (e: SecurityException) {
            Log.e(TAG, "Cannot start microphone foreground service without permission", e)
            false
        }
    }

    private fun resolveMicLabel(selectedMicId: Int?): String {
        val mics = appContainer.audioDeviceMonitor.inputMics.value
        val match = mics.firstOrNull { it.deviceId == selectedMicId }
            ?: mics.firstOrNull { it.isBuiltIn }
        return match?.displayName ?: getString(R.string.mic_type_builtin)
    }

    override fun onDestroy() {
        monitoringRequested = false
        manualPassThroughActive = false
        autoResumeJob?.cancel()
        autoPassThroughJob?.cancel()
        monitorLoopJob?.cancel()
        callPollJob?.cancel()
        quietHoursTickerJob?.cancel()
        snoozeTimerJob?.cancel()
        snoozeEndElapsedMs = 0L
        stopPassThrough(clearManual = true)
        stopClassifier()
        stopAlertOutputs()
        appContainer.mediaFocusController.releaseAll()
        serviceScope.cancel()
        stateExecutor.shutdown()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "SoundMonitorService"
        private const val UNSET_MIC_ID = Int.MIN_VALUE
        private const val ALERT_DURATION_MS = 4_000L
        private const val PASS_THROUGH_DURATION_MS = 5_000L
        private const val PASS_THROUGH_EXTEND_MS = 5_000L
        private const val PASS_THROUGH_LEAD_IN_TTS_MS = 1_600L
        private const val PASS_THROUGH_LEAD_IN_CHIME_MS = 700L
        private const val SELF_TRIGGER_MUTE_MS = 4_200L
        private const val CATEGORY_COOLDOWN_MS = 6_000L
        private const val CALL_POLL_INTERVAL_MS = 2_000L
        private const val QUIET_HOURS_TICK_MS = 30_000L
        private const val MIN_SNOOZE_DURATION_MS = 60_000L
        private const val MAX_SNOOZE_DURATION_MS = 4 * 60 * 60_000L
        const val DEFAULT_SNOOZE_DURATION_MS = 30 * 60_000L

        const val ACTION_START = "com.bervictus.hearthru.action.START"
        const val ACTION_STOP = "com.bervictus.hearthru.action.STOP"
        const val ACTION_DISMISS_ALERT = "com.bervictus.hearthru.action.DISMISS_ALERT"
        const val ACTION_TEST_ALERT = "com.bervictus.hearthru.action.TEST_ALERT"
        const val ACTION_TOGGLE_PASS_THROUGH = "com.bervictus.hearthru.action.TOGGLE_PASS_THROUGH"
        const val ACTION_EXTEND_PASS_THROUGH = "com.bervictus.hearthru.action.EXTEND_PASS_THROUGH"
        const val ACTION_SNOOZE = "com.bervictus.hearthru.action.SNOOZE"
        const val ACTION_RESUME_SNOOZE = "com.bervictus.hearthru.action.RESUME_SNOOZE"
        const val EXTRA_SNOOZE_DURATION_MS = "com.bervictus.hearthru.extra.SNOOZE_DURATION_MS"
    }
}
