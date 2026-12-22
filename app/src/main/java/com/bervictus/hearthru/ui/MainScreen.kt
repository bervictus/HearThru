package com.bervictus.hearthru.ui

import android.media.AudioDeviceInfo
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.annotation.StringRes
import com.bervictus.hearthru.R
import com.bervictus.hearthru.model.AlertEvent
import com.bervictus.hearthru.model.CategorySensitivityBias
import com.bervictus.hearthru.model.CustomSoundProfile
import com.bervictus.hearthru.model.EnvironmentProfile
import com.bervictus.hearthru.model.ListeningStatus
import com.bervictus.hearthru.model.MediaAlertBehavior
import com.bervictus.hearthru.model.PassThroughGain
import com.bervictus.hearthru.model.PassThroughMode
import com.bervictus.hearthru.model.SoundCategory
import com.bervictus.hearthru.model.ThemeMode
import com.bervictus.hearthru.ui.components.AboutPrivacyCard
import com.bervictus.hearthru.ui.components.AcousticRadarControl
import com.bervictus.hearthru.ui.components.ActiveAlertTakeoverCard
import com.bervictus.hearthru.ui.components.AlertOutputsBentoSection
import com.bervictus.hearthru.ui.components.AppearanceCard
import com.bervictus.hearthru.ui.components.AutomationSettingsCard
import com.bervictus.hearthru.ui.components.BatteryOptimizationCard
import com.bervictus.hearthru.ui.components.CalibrationMonitorCard
import com.bervictus.hearthru.ui.components.CustomSoundsCard
import com.bervictus.hearthru.ui.components.HistoryTabContent
import com.bervictus.hearthru.ui.components.ManualPassThroughBar
import com.bervictus.hearthru.ui.components.MicSourceCard
import com.bervictus.hearthru.ui.components.PassThroughSettingsCard
import com.bervictus.hearthru.ui.components.PermissionBannerCard
import com.bervictus.hearthru.ui.components.ProfileSelectorBar
import com.bervictus.hearthru.ui.components.QuickCategoryGrid
import com.bervictus.hearthru.ui.components.QuickSnoozeBar
import com.bervictus.hearthru.ui.components.SensitivityCard
import com.bervictus.hearthru.ui.components.StatusBentoRow
import com.bervictus.hearthru.ui.components.industrialCategoryIcon
import com.bervictus.hearthru.ui.theme.hairlineBorderColor
import com.bervictus.hearthru.ui.theme.monoTabular
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class AppTab(
    @StringRes val labelRes: Int,
    @StringRes val titleRes: Int,
    val icon: ImageVector
) {
    SHIELD(R.string.tab_radar, R.string.tab_radar_title, Icons.Outlined.GraphicEq),
    HISTORY(R.string.tab_history, R.string.tab_history_title, Icons.Outlined.History),
    SETTINGS(R.string.tab_settings, R.string.tab_settings_title, Icons.Outlined.Tune)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    state: MainUiState,
    isServiceRequested: Boolean,
    needsAudioPermission: Boolean,
    needsNotificationPermission: Boolean,
    isBatteryUnrestricted: Boolean,
    onRequestPermissions: () -> Unit,
    onToggleListening: () -> Unit,
    onSnooze: (Long) -> Unit,
    onResumeSnooze: () -> Unit,
    onTogglePassThrough: () -> Unit,
    onExtendPassThrough: () -> Unit,
    onDismissAlert: () -> Unit,
    onTestAlert: () -> Unit,
    onToggleHeadsetOnly: (Boolean) -> Unit,
    onSelectMic: (Int?) -> Unit,
    onSelectProfile: (EnvironmentProfile) -> Unit,
    onToggleCategory: (SoundCategory) -> Unit,
    onSensitivityChange: (Float) -> Unit,
    onSetCategoryBias: (SoundCategory, CategorySensitivityBias) -> Unit,
    onResetCategoryBiases: () -> Unit,
    onSetCalibrationMode: (Boolean) -> Unit,
    onSetAutoPassThrough: (Boolean) -> Unit,
    onSetPassThroughGain: (PassThroughGain) -> Unit,
    onSetPassThroughMode: (PassThroughMode) -> Unit,
    onSetFalseAlarmFilterEnabled: (Boolean) -> Unit,
    onAddCustomSound: (CustomSoundProfile) -> Unit,
    onToggleCustomSound: (String, Boolean) -> Unit,
    onDeleteCustomSound: (String) -> Unit,
    onMarkFalseAlarm: (String) -> Unit,
    selectedMicDeviceInfoProvider: () -> AudioDeviceInfo?,
    onPauseMonitoringForEnrollment: () -> Unit,
    onSetQuietHoursEnabled: (Boolean) -> Unit,
    onSetQuietHoursRange: (Int, Int) -> Unit,
    onSetHeadsetPromptEnabled: (Boolean) -> Unit,
    onSetMediaAlertBehavior: (MediaAlertBehavior) -> Unit,
    onSetVibrationEnabled: (Boolean) -> Unit,
    onSetFlashAlertEnabled: (Boolean) -> Unit,
    onPickRingtone: () -> Unit,
    onSetTtsEnabled: (Boolean) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetUseDynamicColor: (Boolean) -> Unit,
    onOpenBatterySettings: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onDeleteAlert: (String) -> Unit,
    onClearHistory: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableStateOf(AppTab.SHIELD) }

    val builtInTag = stringResource(R.string.radar_mic_builtin_tag)
    val btMicTag = stringResource(R.string.radar_mic_bt_tag)
    val activeMicTag = remember(state.inputMics, state.settings.selectedMicDeviceId, builtInTag, btMicTag) {
        val mic = state.inputMics.firstOrNull { it.deviceId == state.settings.selectedMicDeviceId }
            ?: state.inputMics.firstOrNull { it.isBuiltIn }
        when {
            mic == null || mic.isBuiltIn -> builtInTag
            mic.isBluetooth -> btMicTag
            else -> mic.deviceTypeLabel
        }
    }

    val isActivelyRunning = state.runtime.isMonitoringActive

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(selectedTab.titleRes),
                            style = MaterialTheme.typography.titleMedium.monoTabular(),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    },
                    actions = {
                        // Subtle live hardware status pill when navigating away from Radar
                        val dotColor = when (state.runtime.status) {
                            ListeningStatus.ALERT_ACTIVE -> MaterialTheme.colorScheme.error
                            ListeningStatus.LISTENING -> MaterialTheme.colorScheme.primary
                            ListeningStatus.STANDBY_NO_HEADSET,
                            ListeningStatus.STANDBY_IN_CALL,
                            ListeningStatus.STANDBY_QUIET_HOURS,
                            ListeningStatus.STANDBY_SNOOZED -> MaterialTheme.colorScheme.tertiary
                            else -> MaterialTheme.colorScheme.outline
                        }
                        val statusText = when (state.runtime.status) {
                            ListeningStatus.ALERT_ACTIVE -> stringResource(R.string.status_alert)
                            ListeningStatus.LISTENING -> stringResource(R.string.status_live)
                            ListeningStatus.STANDBY_NO_HEADSET,
                            ListeningStatus.STANDBY_IN_CALL,
                            ListeningStatus.STANDBY_QUIET_HOURS,
                            ListeningStatus.STANDBY_SNOOZED -> stringResource(R.string.status_standby)
                            ListeningStatus.ERROR -> stringResource(R.string.status_error)
                            ListeningStatus.IDLE -> stringResource(R.string.status_idle)
                        }
                        if (isActivelyRunning || selectedTab == AppTab.SHIELD) {
                            Row(
                                modifier = Modifier.padding(end = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelSmall.monoTabular(),
                                    color = if (isActivelyRunning) dotColor else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        scrolledContainerColor = MaterialTheme.colorScheme.background
                    )
                )
                HorizontalDivider(thickness = 1.dp, color = hairlineBorderColor())
            }
        },
        bottomBar = {
            Column {
                HorizontalDivider(thickness = 1.dp, color = hairlineBorderColor())
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 0.dp
                ) {
                    AppTab.entries.forEach { tab ->
                        val isSelected = selectedTab == tab
                        val tabLabel = stringResource(tab.labelRes)
                        NavigationBarItem(
                            selected = isSelected,
                            onClick = { selectedTab = tab },
                            icon = {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tabLabel,
                                    modifier = Modifier.size(21.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = tabLabel,
                                    style = MaterialTheme.typography.labelSmall.monoTabular()
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                indicatorColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Crossfade(
            targetState = selectedTab,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            label = "mainTabCrossfade"
        ) { tab ->
            when (tab) {
                AppTab.SHIELD -> ShieldTabContent(
                    state = state,
                    activeMicTag = activeMicTag,
                    isServiceRequested = isServiceRequested,
                    needsAudioPermission = needsAudioPermission,
                    needsNotificationPermission = needsNotificationPermission,
                    onRequestPermissions = onRequestPermissions,
                    onToggleListening = onToggleListening,
                    onSnooze = onSnooze,
                    onResumeSnooze = onResumeSnooze,
                    onTogglePassThrough = onTogglePassThrough,
                    onExtendPassThrough = onExtendPassThrough,
                    onDismissAlert = onDismissAlert,
                    onTestAlert = onTestAlert,
                    onSelectProfile = onSelectProfile,
                    onToggleCategory = onToggleCategory,
                    onOpenHistory = { selectedTab = AppTab.HISTORY }
                )

                AppTab.HISTORY -> HistoryTabContent(
                    alerts = state.recentAlerts,
                    onMarkFalseAlarm = onMarkFalseAlarm,
                    onDeleteAlert = onDeleteAlert,
                    onClearHistory = onClearHistory
                )

                AppTab.SETTINGS -> SettingsTabContent(
                    state = state,
                    hasAudioPermission = !needsAudioPermission,
                    isBatteryUnrestricted = isBatteryUnrestricted,
                    onSetThemeMode = onSetThemeMode,
                    onSetUseDynamicColor = onSetUseDynamicColor,
                    onToggleHeadsetOnly = onToggleHeadsetOnly,
                    onSetMediaAlertBehavior = onSetMediaAlertBehavior,
                    onSelectMic = onSelectMic,
                    onSensitivityChange = onSensitivityChange,
                    onSetFalseAlarmFilterEnabled = onSetFalseAlarmFilterEnabled,
                    onSetCategoryBias = onSetCategoryBias,
                    onResetCategoryBiases = onResetCategoryBiases,
                    onSetCalibrationMode = onSetCalibrationMode,
                    onSetAutoPassThrough = onSetAutoPassThrough,
                    onSetPassThroughGain = onSetPassThroughGain,
                    onSetPassThroughMode = onSetPassThroughMode,
                    onAddCustomSound = onAddCustomSound,
                    onToggleCustomSound = onToggleCustomSound,
                    onDeleteCustomSound = onDeleteCustomSound,
                    selectedMicDeviceInfoProvider = selectedMicDeviceInfoProvider,
                    onPauseMonitoringForEnrollment = onPauseMonitoringForEnrollment,
                    onSetQuietHoursEnabled = onSetQuietHoursEnabled,
                    onSetQuietHoursRange = onSetQuietHoursRange,
                    onSetHeadsetPromptEnabled = onSetHeadsetPromptEnabled,
                    onSetVibrationEnabled = onSetVibrationEnabled,
                    onSetFlashAlertEnabled = onSetFlashAlertEnabled,
                    onPickRingtone = onPickRingtone,
                    onSetTtsEnabled = onSetTtsEnabled,
                    onOpenBatterySettings = onOpenBatterySettings,
                    onReplayOnboarding = onReplayOnboarding
                )
            }
        }
    }
}

@Composable
private fun ShieldTabContent(
    state: MainUiState,
    activeMicTag: String,
    isServiceRequested: Boolean,
    needsAudioPermission: Boolean,
    needsNotificationPermission: Boolean,
    onRequestPermissions: () -> Unit,
    onToggleListening: () -> Unit,
    onSnooze: (Long) -> Unit,
    onResumeSnooze: () -> Unit,
    onTogglePassThrough: () -> Unit,
    onExtendPassThrough: () -> Unit,
    onDismissAlert: () -> Unit,
    onTestAlert: () -> Unit,
    onSelectProfile: (EnvironmentProfile) -> Unit,
    onToggleCategory: (SoundCategory) -> Unit,
    onOpenHistory: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (needsAudioPermission || needsNotificationPermission) {
            item(key = "permissions") {
                PermissionBannerCard(
                    needsAudioPermission = needsAudioPermission,
                    needsNotificationPermission = needsNotificationPermission,
                    onRequestPermissions = onRequestPermissions
                )
            }
        }

        item(key = "alert_takeover") {
            ActiveAlertTakeoverCard(
                alert = if (state.runtime.status == ListeningStatus.ALERT_ACTIVE) {
                    state.runtime.activeAlert
                } else {
                    null
                },
                autoResumeMedia = state.settings.autoResumeMedia,
                isPassThroughActive = state.runtime.isPassThroughActive,
                passThroughEndElapsedMs = state.runtime.passThroughEndElapsedMs,
                onExtendPassThrough = onExtendPassThrough,
                onDismissAlert = onDismissAlert
            )
        }

        item(key = "profile_selector") {
            ProfileSelectorBar(
                activeProfile = state.settings.activeProfile,
                onSelectProfile = onSelectProfile
            )
        }

        item(key = "radar") {
            AcousticRadarControl(
                runtime = state.runtime,
                headsetState = state.headsetState,
                activeMicTag = activeMicTag,
                sensitivity = state.settings.sensitivity,
                isServiceRequested = isServiceRequested,
                onToggleListening = onToggleListening,
                onTestAlert = onTestAlert
            )
        }

        item(key = "quick_snooze") {
            QuickSnoozeBar(
                isMonitoringActive = state.runtime.isMonitoringActive,
                isSnoozed = state.runtime.status == ListeningStatus.STANDBY_SNOOZED,
                snoozeEndElapsedMs = state.runtime.snoozeEndElapsedMs,
                onSnooze = onSnooze,
                onResumeSnooze = onResumeSnooze
            )
        }

        item(key = "manual_pass_through") {
            ManualPassThroughBar(
                isActive = state.runtime.isPassThroughActive && state.runtime.isManualPassThrough,
                isHeadsetConnected = state.headsetState.isConnected,
                gainTag = state.settings.passThroughGain.tag,
                onToggle = onTogglePassThrough
            )
        }

        item(key = "quick_categories") {
            QuickCategoryGrid(
                enabledCategories = state.settings.enabledCategories,
                onToggleCategory = onToggleCategory
            )
        }

        item(key = "latest_alert_peek") {
            LatestAlertPeekRow(
                latestAlert = state.recentAlerts.firstOrNull(),
                onClick = onOpenHistory
            )
        }
    }
}

@Composable
private fun LatestAlertPeekRow(
    latestAlert: AlertEvent?,
    onClick: () -> Unit
) {
    val timeFormatter = remember {
        SimpleDateFormat("HH:mm", Locale.getDefault())
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, hairlineBorderColor()),
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = latestAlert?.let { industrialCategoryIcon(it.category) }
                    ?: Icons.Outlined.History,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = if (latestAlert != null && !latestAlert.isTest) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            Text(
                text = if (latestAlert != null) {
                    val time = timeFormatter.format(Date(latestAlert.timestampMs))
                    val catName = latestAlert.customSoundName?.takeIf { it.isNotBlank() }
                        ?: stringResource(latestAlert.category.displayNameRes)
                    if (latestAlert.isTest) {
                        stringResource(R.string.peek_latest_test, catName, time)
                    } else {
                        stringResource(R.string.peek_latest_alert, catName, time)
                    }
                } else {
                    stringResource(R.string.peek_empty)
                },
                style = MaterialTheme.typography.labelMedium.monoTabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SettingsTabContent(
    state: MainUiState,
    hasAudioPermission: Boolean,
    isBatteryUnrestricted: Boolean,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetUseDynamicColor: (Boolean) -> Unit,
    onToggleHeadsetOnly: (Boolean) -> Unit,
    onSetMediaAlertBehavior: (MediaAlertBehavior) -> Unit,
    onSelectMic: (Int?) -> Unit,
    onSensitivityChange: (Float) -> Unit,
    onSetFalseAlarmFilterEnabled: (Boolean) -> Unit,
    onSetCategoryBias: (SoundCategory, CategorySensitivityBias) -> Unit,
    onResetCategoryBiases: () -> Unit,
    onSetCalibrationMode: (Boolean) -> Unit,
    onSetAutoPassThrough: (Boolean) -> Unit,
    onSetPassThroughGain: (PassThroughGain) -> Unit,
    onSetPassThroughMode: (PassThroughMode) -> Unit,
    onAddCustomSound: (CustomSoundProfile) -> Unit,
    onToggleCustomSound: (String, Boolean) -> Unit,
    onDeleteCustomSound: (String) -> Unit,
    selectedMicDeviceInfoProvider: () -> AudioDeviceInfo?,
    onPauseMonitoringForEnrollment: () -> Unit,
    onSetQuietHoursEnabled: (Boolean) -> Unit,
    onSetQuietHoursRange: (Int, Int) -> Unit,
    onSetHeadsetPromptEnabled: (Boolean) -> Unit,
    onSetVibrationEnabled: (Boolean) -> Unit,
    onSetFlashAlertEnabled: (Boolean) -> Unit,
    onPickRingtone: () -> Unit,
    onSetTtsEnabled: (Boolean) -> Unit,
    onOpenBatterySettings: () -> Unit,
    onReplayOnboarding: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "appearance") {
            AppearanceCard(
                themeMode = state.settings.themeMode,
                useDynamicColor = state.settings.useDynamicColor,
                onSetThemeMode = onSetThemeMode,
                onSetUseDynamicColor = onSetUseDynamicColor
            )
        }

        item(key = "status_bento") {
            StatusBentoRow(
                headsetState = state.headsetState,
                headsetOnlyMode = state.settings.headsetOnlyMode,
                mediaAlertBehavior = state.settings.mediaAlertBehavior,
                onToggleHeadsetOnly = onToggleHeadsetOnly,
                onSetMediaAlertBehavior = onSetMediaAlertBehavior
            )
        }

        item(key = "mic_source") {
            MicSourceCard(
                inputMics = state.inputMics,
                selectedMicDeviceId = state.settings.selectedMicDeviceId,
                onSelectMic = onSelectMic
            )
        }

        item(key = "sensitivity") {
            SensitivityCard(
                sensitivity = state.settings.sensitivity,
                categoryBiases = state.settings.categoryBiases,
                falseAlarmFilterEnabled = state.settings.falseAlarmFilterEnabled,
                onSensitivityChange = onSensitivityChange,
                onSetFalseAlarmFilterEnabled = onSetFalseAlarmFilterEnabled,
                onSetCategoryBias = onSetCategoryBias,
                onResetCategoryBiases = onResetCategoryBiases
            )
        }

        item(key = "custom_sounds") {
            CustomSoundsCard(
                customSounds = state.settings.customSounds,
                hasAudioPermission = hasAudioPermission,
                selectedMicDeviceInfoProvider = selectedMicDeviceInfoProvider,
                onPauseMonitoringForEnrollment = onPauseMonitoringForEnrollment,
                onAddCustomSound = onAddCustomSound,
                onToggleCustomSound = onToggleCustomSound,
                onDeleteCustomSound = onDeleteCustomSound
            )
        }

        item(key = "calibration") {
            CalibrationMonitorCard(
                enabled = state.settings.calibrationModeEnabled,
                sensitivity = state.settings.sensitivity,
                categoryBiases = state.settings.categoryBiases,
                runtime = state.runtime,
                onToggleEnabled = onSetCalibrationMode
            )
        }

        item(key = "pass_through_settings") {
            PassThroughSettingsCard(
                autoPassThrough = state.settings.autoPassThroughOnAlert,
                passThroughGain = state.settings.passThroughGain,
                passThroughMode = state.settings.passThroughMode,
                onSetAutoPassThrough = onSetAutoPassThrough,
                onSetPassThroughGain = onSetPassThroughGain,
                onSetPassThroughMode = onSetPassThroughMode
            )
        }

        item(key = "automation_settings") {
            AutomationSettingsCard(
                quietHoursEnabled = state.settings.quietHoursEnabled,
                quietHoursStartMinutes = state.settings.quietHoursStartMinutes,
                quietHoursEndMinutes = state.settings.quietHoursEndMinutes,
                headsetPromptEnabled = state.settings.headsetPromptEnabled,
                onSetQuietHoursEnabled = onSetQuietHoursEnabled,
                onSetQuietHoursRange = onSetQuietHoursRange,
                onSetHeadsetPromptEnabled = onSetHeadsetPromptEnabled
            )
        }

        item(key = "alert_outputs") {
            AlertOutputsBentoSection(
                vibrationEnabled = state.settings.vibrationEnabled,
                flashAlertEnabled = state.settings.flashAlertEnabled,
                ringtoneTitle = state.settings.ringtoneTitle,
                ttsEnabled = state.settings.ttsEnabled,
                onSetVibrationEnabled = onSetVibrationEnabled,
                onSetFlashAlertEnabled = onSetFlashAlertEnabled,
                onPickRingtone = onPickRingtone,
                onSetTtsEnabled = onSetTtsEnabled
            )
        }

        item(key = "battery_optimization") {
            BatteryOptimizationCard(
                isUnrestricted = isBatteryUnrestricted,
                onOpenSettings = onOpenBatterySettings
            )
        }

        item(key = "about_privacy") {
            AboutPrivacyCard(
                onReplayOnboarding = onReplayOnboarding
            )
        }
    }
}
