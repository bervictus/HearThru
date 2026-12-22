package com.bervictus.hearthru.ui.components

import android.media.AudioDeviceInfo
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bervictus.hearthru.R
import com.bervictus.hearthru.data.SettingsRepository
import com.bervictus.hearthru.ml.AcousticFingerprintExtractor
import com.bervictus.hearthru.ml.CustomSoundRecorder
import com.bervictus.hearthru.model.AlertUrgency
import com.bervictus.hearthru.model.CustomSoundProfile
import com.bervictus.hearthru.ui.theme.accentBorderColor
import com.bervictus.hearthru.ui.theme.hairlineBorderColor
import com.bervictus.hearthru.ui.theme.monoTabular
import com.bervictus.hearthru.ui.theme.subtleDividerColor
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun CustomSoundsCard(
    customSounds: List<CustomSoundProfile>,
    hasAudioPermission: Boolean,
    selectedMicDeviceInfoProvider: () -> AudioDeviceInfo?,
    onPauseMonitoringForEnrollment: () -> Unit,
    onAddCustomSound: (CustomSoundProfile) -> Unit,
    onToggleCustomSound: (String, Boolean) -> Unit,
    onDeleteCustomSound: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showEnrollDialog by remember { mutableStateOf(false) }
    val canAddMore = customSounds.size < SettingsRepository.MAX_CUSTOM_SOUNDS

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, hairlineBorderColor()),
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.GraphicEq,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = if (customSounds.any { it.enabled }) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Text(
                        text = stringResource(R.string.section_custom_sounds),
                        style = MaterialTheme.typography.labelSmall.monoTabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = stringResource(
                        R.string.custom_sounds_count_format,
                        customSounds.size,
                        SettingsRepository.MAX_CUSTOM_SOUNDS
                    ),
                    style = MaterialTheme.typography.labelSmall.monoTabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (customSounds.isEmpty()) {
                Text(
                    text = stringResource(R.string.custom_sounds_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    customSounds.forEachIndexed { index, sound ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = sound.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (sound.enabled) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(sound.urgency.badgeLabelRes),
                                    style = MaterialTheme.typography.labelSmall.monoTabular(),
                                    color = when {
                                        !sound.enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                        sound.urgency == AlertUrgency.CRITICAL -> MaterialTheme.colorScheme.error
                                        sound.urgency == AlertUrgency.ATTENTION -> MaterialTheme.colorScheme.tertiary
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }

                            Switch(
                                checked = sound.enabled,
                                onCheckedChange = { onToggleCustomSound(sound.id, it) },
                                modifier = Modifier.scale(0.82f)
                            )

                            IconButton(
                                onClick = { onDeleteCustomSound(sound.id) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = stringResource(R.string.action_delete_record),
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (index < customSounds.lastIndex) {
                            HorizontalDivider(thickness = 1.dp, color = subtleDividerColor())
                        }
                    }
                }
            }

            if (canAddMore) {
                OutlinedButton(
                    onClick = { showEnrollDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, accentBorderColor()),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.custom_sound_add_btn),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            } else {
                Text(
                    text = stringResource(R.string.custom_sound_limit_reached),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showEnrollDialog) {
        CustomSoundEnrollDialog(
            hasAudioPermission = hasAudioPermission,
            selectedMicDeviceInfoProvider = selectedMicDeviceInfoProvider,
            onPauseMonitoringForEnrollment = onPauseMonitoringForEnrollment,
            onDismiss = { showEnrollDialog = false },
            onSave = { profile ->
                onAddCustomSound(profile)
                showEnrollDialog = false
            }
        )
    }
}

@Composable
private fun CustomSoundEnrollDialog(
    hasAudioPermission: Boolean,
    selectedMicDeviceInfoProvider: () -> AudioDeviceInfo?,
    onPauseMonitoringForEnrollment: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (CustomSoundProfile) -> Unit
) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var urgency by remember { mutableStateOf(AlertUrgency.ATTENTION) }
    var sample1 by remember { mutableStateOf<AcousticFingerprintExtractor.ExtractionResult?>(null) }
    var merged by remember { mutableStateOf<AcousticFingerprintExtractor.MergeResult.Success?>(null) }
    var isRecording by remember { mutableStateOf(false) }
    var recordProgress by remember { mutableFloatStateOf(0f) }
    var liveLevel by remember { mutableFloatStateOf(0f) }
    var errorRes by remember { mutableStateOf<Int?>(null) }
    var recordJob by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            recordJob?.cancel()
        }
    }

    val currentStep = when {
        merged != null -> 2
        sample1 != null -> 2
        else -> 1
    }

    val startRecording: () -> Unit = {
        if (!hasAudioPermission) {
            errorRes = R.string.custom_sound_error_permission
        } else if (!isRecording) {
            errorRes = null
            isRecording = true
            recordProgress = 0f
            liveLevel = 0f
            recordJob = scope.launch {
                onPauseMonitoringForEnrollment()
                delay(250L)
                val result = CustomSoundRecorder.recordSample(
                    preferredDevice = selectedMicDeviceInfoProvider(),
                    onProgress = { p -> recordProgress = p },
                    onLevel = { lvl -> liveLevel = lvl }
                )
                isRecording = false
                liveLevel = 0f
                if (result == null) {
                    errorRes = R.string.custom_sound_error_quiet
                    return@launch
                }

                val first = sample1
                if (first == null) {
                    sample1 = result
                    recordProgress = 0f
                } else {
                    when (val m = AcousticFingerprintExtractor.mergeSamples(first, result)) {
                        is AcousticFingerprintExtractor.MergeResult.Success -> {
                            merged = m
                            errorRes = null
                        }
                        is AcousticFingerprintExtractor.MergeResult.Inconsistent -> {
                            sample1 = null
                            merged = null
                            recordProgress = 0f
                            errorRes = R.string.custom_sound_error_mismatch
                        }
                    }
                }
            }
        }
    }

    Dialog(
        onDismissRequest = {
            recordJob?.cancel()
            onDismiss()
        },
        properties = DialogProperties(dismissOnBackPress = !isRecording, dismissOnClickOutside = !isRecording)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, hairlineBorderColor()),
            shadowElevation = 0.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.custom_sound_dialog_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.custom_sound_sample_step, currentStep),
                        style = MaterialTheme.typography.labelSmall.monoTabular(),
                        color = if (merged != null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 40) name = it },
                    label = { Text(stringResource(R.string.custom_sound_name_label)) },
                    placeholder = { Text(stringResource(R.string.custom_sound_name_hint)) },
                    singleLine = true,
                    enabled = !isRecording,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.custom_sound_urgency_label),
                        style = MaterialTheme.typography.labelSmall.monoTabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AlertUrgency.entries.forEach { option ->
                            val selected = option == urgency
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = !isRecording) { urgency = option },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLowest
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) accentBorderColor() else hairlineBorderColor()
                                ),
                                shadowElevation = 0.dp
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(option.badgeLabelRes),
                                        style = MaterialTheme.typography.labelSmall.monoTabular(),
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Live recording progress & level bar
                if (isRecording || merged != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(if (merged != null) 1f else recordProgress.coerceIn(0.02f, 1f))
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                        if (isRecording) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(liveLevel.coerceIn(0.02f, 1f))
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.tertiary)
                                )
                            }
                        }
                    }
                }

                if (merged == null) {
                    OutlinedButton(
                        onClick = startRecording,
                        enabled = !isRecording,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, accentBorderColor()),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when {
                                isRecording -> stringResource(R.string.custom_sound_recording)
                                sample1 == null -> stringResource(R.string.custom_sound_record_sample_1)
                                else -> stringResource(R.string.custom_sound_record_sample_2)
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.custom_sound_sample_ready),
                            style = MaterialTheme.typography.labelMedium.monoTabular(),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                errorRes?.let { resId ->
                    Text(
                        text = stringResource(resId),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Text(
                    text = stringResource(R.string.custom_sound_privacy_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
                ) {
                    TextButton(
                        onClick = {
                            recordJob?.cancel()
                            onDismiss()
                        }
                    ) {
                        Text(stringResource(R.string.onboarding_back))
                    }
                    Button(
                        onClick = {
                            val m = merged ?: return@Button
                            val trimmed = name.trim()
                            if (trimmed.isEmpty()) return@Button
                            onSave(
                                CustomSoundProfile(
                                    id = UUID.randomUUID().toString(),
                                    name = trimmed,
                                    urgency = urgency,
                                    fingerprint = m.fingerprint,
                                    minRmsDb = m.minRmsDb,
                                    matchThreshold = 0.84f,
                                    enabled = true,
                                    createdAtMs = System.currentTimeMillis()
                                )
                            )
                        },
                        enabled = merged != null && name.trim().isNotEmpty() && !isRecording,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.custom_sound_save),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}
