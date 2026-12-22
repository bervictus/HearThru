package com.bervictus.hearthru.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.bervictus.hearthru.di.AppContainer
import com.bervictus.hearthru.model.AlertEvent
import com.bervictus.hearthru.model.AppSettings
import com.bervictus.hearthru.model.CategorySensitivityBias
import com.bervictus.hearthru.model.CustomSoundProfile
import com.bervictus.hearthru.model.EnvironmentProfile
import com.bervictus.hearthru.model.HeadsetState
import com.bervictus.hearthru.model.InputMicOption
import com.bervictus.hearthru.model.MediaAlertBehavior
import com.bervictus.hearthru.model.MonitorRuntimeState
import com.bervictus.hearthru.model.PassThroughGain
import com.bervictus.hearthru.model.PassThroughMode
import com.bervictus.hearthru.model.SoundCategory
import com.bervictus.hearthru.model.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MainUiState(
    val settings: AppSettings = AppSettings(),
    val runtime: MonitorRuntimeState = MonitorRuntimeState(),
    val inputMics: List<InputMicOption> = emptyList(),
    val headsetState: HeadsetState = HeadsetState(),
    val recentAlerts: List<AlertEvent> = emptyList(),
    val isSettingsLoaded: Boolean = false
)

class MainViewModel(
    private val container: AppContainer
) : ViewModel() {

    val uiState: StateFlow<MainUiState> = combine(
        container.settingsRepository.settingsFlow,
        container.monitorStateHolder.state,
        container.audioDeviceMonitor.inputMics,
        container.audioDeviceMonitor.headsetState,
        container.settingsRepository.historyFlow
    ) { settings, runtime, mics, headset, history ->
        MainUiState(
            settings = settings,
            runtime = runtime,
            inputMics = mics,
            headsetState = headset,
            recentAlerts = history,
            isSettingsLoaded = true
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState()
    )

    fun selectProfile(profile: EnvironmentProfile) {
        viewModelScope.launch {
            container.settingsRepository.applyProfile(profile)
        }
    }

    fun toggleCategory(category: SoundCategory) {
        viewModelScope.launch {
            container.settingsRepository.toggleCategory(category)
        }
    }

    fun setSensitivity(value: Float) {
        viewModelScope.launch {
            container.settingsRepository.setSensitivity(value)
        }
    }

    fun selectMicrophone(deviceId: Int?) {
        viewModelScope.launch {
            container.settingsRepository.setSelectedMicDeviceId(deviceId)
        }
    }

    fun setHeadsetOnlyMode(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsRepository.setHeadsetOnlyMode(enabled)
        }
    }

    fun setAutoResumeMedia(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsRepository.setAutoResumeMedia(enabled)
        }
    }

    fun setMediaAlertBehavior(behavior: MediaAlertBehavior) {
        viewModelScope.launch {
            container.settingsRepository.setMediaAlertBehavior(behavior)
        }
    }

    fun setVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsRepository.setVibrationEnabled(enabled)
        }
    }

    fun setFlashAlertEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsRepository.setFlashAlertEnabled(enabled)
        }
    }

    fun setRingtone(uri: String?, title: String?) {
        viewModelScope.launch {
            container.settingsRepository.setRingtone(uri, title)
        }
    }

    fun setTtsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsRepository.setTtsEnabled(enabled)
        }
    }

    fun setCalibrationMode(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsRepository.setCalibrationMode(enabled)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            container.settingsRepository.setThemeMode(mode)
        }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsRepository.setUseDynamicColor(enabled)
        }
    }

    fun setAutoPassThrough(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsRepository.setAutoPassThrough(enabled)
        }
    }

    fun setPassThroughGain(gain: PassThroughGain) {
        viewModelScope.launch {
            container.settingsRepository.setPassThroughGain(gain)
        }
    }

    fun setPassThroughMode(mode: PassThroughMode) {
        viewModelScope.launch {
            container.settingsRepository.setPassThroughMode(mode)
        }
    }

    fun setFalseAlarmFilterEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsRepository.setFalseAlarmFilterEnabled(enabled)
        }
    }

    fun addCustomSound(profile: CustomSoundProfile) {
        viewModelScope.launch {
            container.settingsRepository.addCustomSound(profile)
        }
    }

    fun toggleCustomSound(id: String, enabled: Boolean) {
        viewModelScope.launch {
            container.settingsRepository.toggleCustomSound(id, enabled)
        }
    }

    fun deleteCustomSound(id: String) {
        viewModelScope.launch {
            container.settingsRepository.deleteCustomSound(id)
        }
    }

    fun markAlertFalseAlarm(alertId: String) {
        viewModelScope.launch {
            container.settingsRepository.markAlertFalseAlarm(alertId)
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            container.settingsRepository.setOnboardingCompleted(true)
        }
    }

    fun replayOnboarding() {
        viewModelScope.launch {
            container.settingsRepository.setOnboardingCompleted(false)
        }
    }

    fun setCategoryBias(category: SoundCategory, bias: CategorySensitivityBias) {
        viewModelScope.launch {
            container.settingsRepository.setCategoryBias(category, bias)
        }
    }

    fun resetCategoryBiases() {
        viewModelScope.launch {
            container.settingsRepository.resetCategoryBiases()
        }
    }

    fun setQuietHoursEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsRepository.setQuietHoursEnabled(enabled)
        }
    }

    fun setQuietHoursRange(startMinutes: Int, endMinutes: Int) {
        viewModelScope.launch {
            container.settingsRepository.setQuietHoursRange(startMinutes, endMinutes)
        }
    }

    fun setHeadsetPromptEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsRepository.setHeadsetPromptEnabled(enabled)
        }
    }

    fun deleteAlert(alertId: String) {
        viewModelScope.launch {
            container.settingsRepository.deleteAlert(alertId)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            container.settingsRepository.clearHistory()
        }
    }

    fun refreshAudioDevices() {
        container.audioDeviceMonitor.refreshDevices()
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(MainViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            return MainViewModel(container) as T
        }
    }
}
