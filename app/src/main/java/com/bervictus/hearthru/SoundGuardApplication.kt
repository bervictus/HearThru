package com.bervictus.hearthru

import android.app.Application
import com.bervictus.hearthru.di.AppContainer
import com.bervictus.hearthru.model.EnvironmentProfile
import com.bervictus.hearthru.model.ListeningStatus
import com.bervictus.hearthru.model.PassThroughGain
import com.bervictus.hearthru.model.ThemeMode
import com.bervictus.hearthru.service.PassThroughTileService
import com.bervictus.hearthru.service.SoundGuardTileService
import com.bervictus.hearthru.util.QuietHoursCalculator
import com.bervictus.hearthru.widget.HearThruWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

private data class WidgetSyncSnapshot(
    val activeProfile: EnvironmentProfile,
    val themeMode: ThemeMode,
    val useDynamicColor: Boolean,
    val passThroughGain: PassThroughGain,
    val status: ListeningStatus,
    val isPassThroughActive: Boolean,
    val isManualPassThrough: Boolean,
    val headsetConnected: Boolean,
    val headsetType: String?
)

class SoundGuardApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notificationHelper.ensureChannels()
        container.audioDeviceMonitor.start()
        observeWidgetUpdates()
        observeHeadsetPrompt()
    }

    private fun observeHeadsetPrompt() {
        appScope.launch {
            var previousConnected: Boolean? = null
            container.audioDeviceMonitor.headsetState.collect { headset ->
                val wasConnected = previousConnected
                previousConnected = headset.isConnected

                if (!headset.isConnected) {
                    container.notificationHelper.cancelHeadsetPromptNotification()
                    return@collect
                }

                if (wasConnected == false && headset.isConnected) {
                    val settings = container.settingsRepository.settingsFlow.first()
                    val runtime = container.monitorStateHolder.state.value
                    val inCall = container.audioDeviceMonitor.isInCall.value
                    val shouldPrompt = settings.onboardingCompleted &&
                        settings.headsetPromptEnabled &&
                        !runtime.isMonitoringActive &&
                        !runtime.isPassThroughActive &&
                        !inCall &&
                        !QuietHoursCalculator.isQuietHoursNow(settings)

                    if (shouldPrompt) {
                        val name = headset.deviceName?.takeIf { it.isNotBlank() }
                            ?: getString(R.string.headset_type_generic)
                        container.notificationHelper.showHeadsetPromptNotification(name)
                    }
                }
            }
        }
    }

    private fun observeWidgetUpdates() {
        appScope.launch {
            combine(
                container.settingsRepository.settingsFlow,
                container.monitorStateHolder.state,
                container.audioDeviceMonitor.headsetState
            ) { settings, runtime, headset ->
                WidgetSyncSnapshot(
                    activeProfile = settings.activeProfile,
                    themeMode = settings.themeMode,
                    useDynamicColor = settings.useDynamicColor,
                    passThroughGain = settings.passThroughGain,
                    status = runtime.status,
                    isPassThroughActive = runtime.isPassThroughActive,
                    isManualPassThrough = runtime.isManualPassThrough,
                    headsetConnected = headset.isConnected,
                    headsetType = headset.connectionType
                )
            }
                .distinctUntilChanged()
                .onEach { snapshot ->
                    PassThroughTileService.cachedGainTag = snapshot.passThroughGain.tag
                }
                .drop(1)
                .collect {
                    HearThruWidget.requestWidgetUpdate(this@SoundGuardApplication)
                    SoundGuardTileService.requestTileRefresh(this@SoundGuardApplication)
                    PassThroughTileService.requestTileRefresh(this@SoundGuardApplication)
                }
        }
    }
}
