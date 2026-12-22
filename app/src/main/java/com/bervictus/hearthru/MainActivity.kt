package com.bervictus.hearthru

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bervictus.hearthru.model.ListeningStatus
import com.bervictus.hearthru.model.ThemeMode
import com.bervictus.hearthru.service.SoundMonitorService
import com.bervictus.hearthru.ui.MainScreen
import com.bervictus.hearthru.ui.MainViewModel
import com.bervictus.hearthru.ui.components.OnboardingFlow
import com.bervictus.hearthru.ui.theme.SoundGuardTheme
import com.bervictus.hearthru.util.BatteryOptimizationHelper

class MainActivity : ComponentActivity() {

    private val appContainer by lazy { (application as SoundGuardApplication).container }
    private val viewModel: MainViewModel by viewModels { MainViewModel.Factory(appContainer) }

    private var hasAudioPermission by mutableStateOf(false)
    private var hasNotificationPermission by mutableStateOf(true)
    private var isBatteryUnrestricted by mutableStateOf(true)
    private var startPendingAfterPermission = false
    private var passThroughPendingAfterPermission = false
    private var testAlertPendingAfterPermission = false
    @Volatile
    private var keepSplashOnScreen = true

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshPermissions()
        if (hasAudioPermission) {
            when {
                startPendingAfterPermission -> {
                    clearPendingPermissionActions()
                    startMonitorService()
                }
                passThroughPendingAfterPermission -> {
                    clearPendingPermissionActions()
                    triggerPassThroughFromIntent()
                }
                testAlertPendingAfterPermission -> {
                    clearPendingPermissionActions()
                    sendServiceAction(SoundMonitorService.ACTION_TEST_ALERT)
                }
                else -> clearPendingPermissionActions()
            }
        } else {
            clearPendingPermissionActions()
        }
    }

    private fun clearPendingPermissionActions() {
        startPendingAfterPermission = false
        passThroughPendingAfterPermission = false
        testAlertPendingAfterPermission = false
    }

    private val ringtonePickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(
                    RingtoneManager.EXTRA_RINGTONE_PICKED_URI,
                    Uri::class.java
                )
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            if (uri != null) {
                val title = runCatching {
                    RingtoneManager.getRingtone(this, uri)?.getTitle(this)
                }.getOrNull().orEmpty().ifBlank { getString(R.string.ringtone_selected_fallback) }
                viewModel.setRingtone(uri.toString(), title)
            } else {
                viewModel.setRingtone(null, null)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        splashScreen.setKeepOnScreenCondition { keepSplashOnScreen }
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) {
            startPendingAfterPermission = savedInstanceState.getBoolean(KEY_PENDING_START, false)
            passThroughPendingAfterPermission = savedInstanceState.getBoolean(KEY_PENDING_PASS_THROUGH, false)
            testAlertPendingAfterPermission = savedInstanceState.getBoolean(KEY_PENDING_TEST_ALERT, false)
        }
        enableEdgeToEdge()
        refreshPermissions()
        refreshBatteryState()
        handleAutoStartIntent(intent)

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            keepSplashOnScreen = !state.isSettingsLoaded

            val serviceRunning = state.runtime.isMonitoringActive

            val darkTheme = when (state.settings.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            SoundGuardTheme(
                darkTheme = darkTheme,
                dynamicColor = state.settings.useDynamicColor
            ) {
                if (!state.isSettingsLoaded) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                    )
                } else if (!state.settings.onboardingCompleted) {
                    OnboardingFlow(
                        activeProfile = state.settings.activeProfile,
                        hasAudioPermission = hasAudioPermission,
                        hasNotificationPermission = hasNotificationPermission,
                        isBatteryUnrestricted = isBatteryUnrestricted,
                        onSelectProfile = viewModel::selectProfile,
                        onRequestPermissions = {
                            clearPendingPermissionActions()
                            requestMissingPermissions()
                        },
                        onOpenBatterySettings = {
                            BatteryOptimizationHelper.openBatteryOptimizationSettings(this)
                        },
                        onComplete = viewModel::completeOnboarding
                    )
                } else {
                    MainScreen(
                    state = state,
                    isServiceRequested = serviceRunning,
                    needsAudioPermission = !hasAudioPermission,
                    needsNotificationPermission = !hasNotificationPermission,
                    isBatteryUnrestricted = isBatteryUnrestricted,
                    onRequestPermissions = { requestMissingPermissions() },
                    onToggleListening = {
                        if (serviceRunning) {
                            stopMonitorService()
                        } else {
                            if (hasAudioPermission) {
                                startMonitorService()
                            } else {
                                clearPendingPermissionActions()
                                startPendingAfterPermission = true
                                requestMissingPermissions()
                            }
                        }
                    },
                    onSnooze = { durationMs -> sendSnoozeAction(durationMs) },
                    onResumeSnooze = { sendServiceAction(SoundMonitorService.ACTION_RESUME_SNOOZE) },
                    onTogglePassThrough = {
                        val manualActive = state.runtime.isPassThroughActive && state.runtime.isManualPassThrough
                        val inCall = appContainer.audioDeviceMonitor.isInCall.value
                        when {
                            !hasAudioPermission -> {
                                clearPendingPermissionActions()
                                passThroughPendingAfterPermission = true
                                requestMissingPermissions()
                            }
                            !manualActive && (!state.headsetState.isConnected || inCall) -> {
                                if (!state.headsetState.isConnected) {
                                    Toast.makeText(
                                        this@MainActivity,
                                        R.string.error_passthrough_no_headset,
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                            else -> sendServiceAction(SoundMonitorService.ACTION_TOGGLE_PASS_THROUGH)
                        }
                    },
                    onExtendPassThrough = { sendServiceAction(SoundMonitorService.ACTION_EXTEND_PASS_THROUGH) },
                    onDismissAlert = { sendServiceAction(SoundMonitorService.ACTION_DISMISS_ALERT) },
                    onTestAlert = {
                        if (hasAudioPermission) {
                            sendServiceAction(SoundMonitorService.ACTION_TEST_ALERT)
                        } else {
                            clearPendingPermissionActions()
                            testAlertPendingAfterPermission = true
                            requestMissingPermissions()
                        }
                    },
                    onToggleHeadsetOnly = viewModel::setHeadsetOnlyMode,
                    onSelectMic = viewModel::selectMicrophone,
                    onSelectProfile = viewModel::selectProfile,
                    onToggleCategory = viewModel::toggleCategory,
                    onSensitivityChange = viewModel::setSensitivity,
                    onSetCategoryBias = viewModel::setCategoryBias,
                    onResetCategoryBiases = viewModel::resetCategoryBiases,
                    onSetCalibrationMode = viewModel::setCalibrationMode,
                    onSetAutoPassThrough = viewModel::setAutoPassThrough,
                    onSetPassThroughGain = viewModel::setPassThroughGain,
                    onSetPassThroughMode = viewModel::setPassThroughMode,
                    onSetFalseAlarmFilterEnabled = viewModel::setFalseAlarmFilterEnabled,
                    onAddCustomSound = viewModel::addCustomSound,
                    onToggleCustomSound = viewModel::toggleCustomSound,
                    onDeleteCustomSound = viewModel::deleteCustomSound,
                    onMarkFalseAlarm = viewModel::markAlertFalseAlarm,
                    selectedMicDeviceInfoProvider = {
                        appContainer.audioDeviceMonitor.findInputDeviceInfo(state.settings.selectedMicDeviceId)
                    },
                    onPauseMonitoringForEnrollment = {
                        if (serviceRunning || state.runtime.isPassThroughActive) {
                            stopMonitorService()
                        }
                    },
                    onSetQuietHoursEnabled = viewModel::setQuietHoursEnabled,
                    onSetQuietHoursRange = viewModel::setQuietHoursRange,
                    onSetHeadsetPromptEnabled = viewModel::setHeadsetPromptEnabled,
                    onSetMediaAlertBehavior = viewModel::setMediaAlertBehavior,
                    onSetVibrationEnabled = viewModel::setVibrationEnabled,
                    onSetFlashAlertEnabled = viewModel::setFlashAlertEnabled,
                    onPickRingtone = { launchRingtonePicker(state.settings.ringtoneUri) },
                    onSetTtsEnabled = viewModel::setTtsEnabled,
                    onSetThemeMode = viewModel::setThemeMode,
                    onSetUseDynamicColor = viewModel::setUseDynamicColor,
                    onOpenBatterySettings = {
                        BatteryOptimizationHelper.openBatteryOptimizationSettings(this)
                    },
                    onReplayOnboarding = viewModel::replayOnboarding,
                    onDeleteAlert = viewModel::deleteAlert,
                    onClearHistory = viewModel::clearHistory
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAutoStartIntent(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_PENDING_START, startPendingAfterPermission)
        outState.putBoolean(KEY_PENDING_PASS_THROUGH, passThroughPendingAfterPermission)
        outState.putBoolean(KEY_PENDING_TEST_ALERT, testAlertPendingAfterPermission)
    }

    override fun onResume() {
        super.onResume()
        refreshPermissions()
        refreshBatteryState()
        viewModel.refreshAudioDevices()
    }

    private fun handleAutoStartIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_AUTO_START, false) == true) {
            intent.removeExtra(EXTRA_AUTO_START)
            if (hasAudioPermission) {
                startMonitorService()
            } else {
                clearPendingPermissionActions()
                startPendingAfterPermission = true
                requestMissingPermissions()
            }
            return
        }

        if (intent?.getBooleanExtra(EXTRA_AUTO_PASS_THROUGH, false) == true) {
            intent.removeExtra(EXTRA_AUTO_PASS_THROUGH)
            if (hasAudioPermission) {
                triggerPassThroughFromIntent()
            } else {
                clearPendingPermissionActions()
                passThroughPendingAfterPermission = true
                requestMissingPermissions()
            }
        }
    }

    private fun triggerPassThroughFromIntent() {
        appContainer.audioDeviceMonitor.refreshDevices()
        val headset = appContainer.audioDeviceMonitor.headsetState.value
        val inCall = appContainer.audioDeviceMonitor.isInCall.value
        if (!headset.isConnected) {
            Toast.makeText(
                this,
                R.string.error_passthrough_no_headset,
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        if (inCall) return
        sendServiceAction(SoundMonitorService.ACTION_TOGGLE_PASS_THROUGH)
    }

    private fun refreshBatteryState() {
        isBatteryUnrestricted = BatteryOptimizationHelper.isIgnoringBatteryOptimizations(this)
    }

    private fun refreshPermissions() {
        hasAudioPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        hasNotificationPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun requestMissingPermissions() {
        val toRequest = buildList {
            if (!hasAudioPermission) {
                add(Manifest.permission.RECORD_AUDIO)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (toRequest.isNotEmpty()) {
            permissionLauncher.launch(toRequest.toTypedArray())
        }
    }

    private fun startMonitorService() {
        val intent = Intent(this, SoundMonitorService::class.java).apply {
            action = SoundMonitorService.ACTION_START
        }
        ContextCompat.startForegroundService(this, intent)
    }

    private fun stopMonitorService() {
        val intent = Intent(this, SoundMonitorService::class.java).apply {
            action = SoundMonitorService.ACTION_STOP
        }
        startService(intent)
    }

    private fun sendServiceAction(action: String) {
        val intent = Intent(this, SoundMonitorService::class.java).apply {
            this.action = action
        }
        if (action == SoundMonitorService.ACTION_TEST_ALERT ||
            (action == SoundMonitorService.ACTION_TOGGLE_PASS_THROUGH &&
                !appContainer.monitorStateHolder.state.value.isPassThroughActive)
        ) {
            ContextCompat.startForegroundService(this, intent)
        } else {
            startService(intent)
        }
    }

    private fun sendSnoozeAction(durationMs: Long) {
        val intent = Intent(this, SoundMonitorService::class.java).apply {
            action = SoundMonitorService.ACTION_SNOOZE
            putExtra(SoundMonitorService.EXTRA_SNOOZE_DURATION_MS, durationMs)
        }
        startService(intent)
    }

    private fun launchRingtonePicker(currentUriString: String?) {
        val existingUri = currentUriString
            ?.takeIf { it.isNotBlank() }
            ?.let { runCatching { Uri.parse(it) }.getOrNull() }
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION or RingtoneManager.TYPE_ALARM)
            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, getString(R.string.ringtone_picker_title))
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
            putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, existingUri)
        }
        runCatching { ringtonePickerLauncher.launch(intent) }
            .onFailure {
                Toast.makeText(this, R.string.ringtone_default, Toast.LENGTH_SHORT).show()
            }
    }

    companion object {
        const val EXTRA_AUTO_START = "com.bervictus.hearthru.extra.AUTO_START"
        const val EXTRA_AUTO_PASS_THROUGH = "com.bervictus.hearthru.extra.AUTO_PASS_THROUGH"
        private const val KEY_PENDING_START = "pending_start"
        private const val KEY_PENDING_PASS_THROUGH = "pending_pass_through"
        private const val KEY_PENDING_TEST_ALERT = "pending_test_alert"
    }
}
