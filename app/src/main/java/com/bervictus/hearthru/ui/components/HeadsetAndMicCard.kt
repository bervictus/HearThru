package com.bervictus.hearthru.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeDown
import androidx.compose.material.icons.outlined.BluetoothAudio
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.HeadsetOff
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bervictus.hearthru.R
import com.bervictus.hearthru.model.HeadsetState
import com.bervictus.hearthru.model.InputMicOption
import com.bervictus.hearthru.model.MediaAlertBehavior
import com.bervictus.hearthru.ui.theme.accentBorderColor
import com.bervictus.hearthru.ui.theme.hairlineBorderColor
import com.bervictus.hearthru.ui.theme.monoTabular
import com.bervictus.hearthru.ui.theme.warningBorderColor

@Composable
fun StatusBentoRow(
    headsetState: HeadsetState,
    headsetOnlyMode: Boolean,
    mediaAlertBehavior: MediaAlertBehavior,
    onToggleHeadsetOnly: (Boolean) -> Unit,
    onSetMediaAlertBehavior: (MediaAlertBehavior) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Asymmetric wider left tile: Headset status + smart mode toggle
        Surface(
            modifier = Modifier
                .weight(1.22f)
                .fillMaxHeight(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(
                1.dp,
                if (headsetState.isConnected) accentBorderColor() else hairlineBorderColor()
            ),
            shadowElevation = 0.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (headsetState.isConnected) {
                            Icons.Outlined.Headphones
                        } else {
                            Icons.Outlined.HeadsetOff
                        },
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = if (headsetState.isConnected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Switch(
                        checked = headsetOnlyMode,
                        onCheckedChange = onToggleHeadsetOnly,
                        modifier = Modifier.scale(0.84f)
                    )
                }

                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = if (headsetState.isConnected) {
                            headsetState.connectionType ?: stringResource(R.string.headset_connected_fallback)
                        } else {
                            stringResource(R.string.headset_none)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (headsetOnlyMode) {
                            stringResource(R.string.headset_smart_on)
                        } else {
                            stringResource(R.string.headset_smart_off)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Asymmetric compact right tile: 3-state media alert policy selector
        val mediaBorder by animateColorAsState(
            targetValue = when (mediaAlertBehavior) {
                MediaAlertBehavior.PAUSE_RESUME -> hairlineBorderColor()
                MediaAlertBehavior.DUCK -> accentBorderColor()
                MediaAlertBehavior.PAUSE_MANUAL -> warningBorderColor()
            },
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "mediaTileBorder"
        )
        Surface(
            modifier = Modifier
                .weight(0.78f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(18.dp))
                .clickable { onSetMediaAlertBehavior(mediaAlertBehavior.next()) },
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, mediaBorder),
            shadowElevation = 0.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Icon(
                    imageVector = when (mediaAlertBehavior) {
                        MediaAlertBehavior.PAUSE_RESUME -> Icons.Outlined.PlayCircle
                        MediaAlertBehavior.DUCK -> Icons.AutoMirrored.Outlined.VolumeDown
                        MediaAlertBehavior.PAUSE_MANUAL -> Icons.Outlined.PauseCircle
                    },
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = when (mediaAlertBehavior) {
                        MediaAlertBehavior.PAUSE_RESUME -> MaterialTheme.colorScheme.onSurfaceVariant
                        MediaAlertBehavior.DUCK -> MaterialTheme.colorScheme.primary
                        MediaAlertBehavior.PAUSE_MANUAL -> MaterialTheme.colorScheme.tertiary
                    }
                )

                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = when (mediaAlertBehavior) {
                            MediaAlertBehavior.PAUSE_RESUME -> stringResource(R.string.media_auto_value)
                            MediaAlertBehavior.DUCK -> stringResource(R.string.media_duck_value)
                            MediaAlertBehavior.PAUSE_MANUAL -> stringResource(R.string.media_manual_value)
                        },
                        style = MaterialTheme.typography.titleLarge.monoTabular(),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Text(
                        text = when (mediaAlertBehavior) {
                            MediaAlertBehavior.PAUSE_RESUME -> stringResource(R.string.media_auto_label)
                            MediaAlertBehavior.DUCK -> stringResource(R.string.media_duck_label)
                            MediaAlertBehavior.PAUSE_MANUAL -> stringResource(R.string.media_manual_label)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun MicSourceCard(
    inputMics: List<InputMicOption>,
    selectedMicDeviceId: Int?,
    onSelectMic: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedMic = inputMics.firstOrNull { it.deviceId == selectedMicDeviceId }
        ?: inputMics.firstOrNull { it.isBuiltIn }
        ?: inputMics.firstOrNull()

    val hasBluetoothMicAvailable = inputMics.any { it.isBluetooth }
    val isBluetoothMicSelected = selectedMic?.isBluetooth == true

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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.section_mic_source),
                    style = MaterialTheme.typography.labelSmall.monoTabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.mic_count_format, inputMics.size),
                    style = MaterialTheme.typography.labelMedium.monoTabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                inputMics.forEach { mic ->
                    val isSelected = selectedMic?.deviceId == mic.deviceId
                    val rowBg by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLowest
                        },
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "micBg_${mic.deviceId}"
                    )
                    val rowBorder by animateColorAsState(
                        targetValue = if (isSelected) accentBorderColor() else hairlineBorderColor(),
                        label = "micBorder_${mic.deviceId}"
                    )

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectMic(mic.deviceId) },
                        shape = RoundedCornerShape(14.dp),
                        color = rowBg,
                        border = BorderStroke(1.dp, rowBorder),
                        shadowElevation = 0.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = when {
                                    mic.isBuiltIn -> Icons.Outlined.Smartphone
                                    mic.isBluetooth -> Icons.Outlined.BluetoothAudio
                                    else -> Icons.Outlined.Mic
                                },
                                contentDescription = null,
                                modifier = Modifier.size(19.dp),
                                tint = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = mic.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (mic.isRecommended) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainer,
                                            border = BorderStroke(1.dp, accentBorderColor())
                                        ) {
                                            Text(
                                                text = stringResource(R.string.mic_recommended),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = if (mic.isBuiltIn) {
                                        stringResource(R.string.mic_builtin_desc)
                                    } else {
                                        mic.deviceTypeLabel
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = isBluetoothMicSelected || hasBluetoothMicAvailable,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        1.dp,
                        if (isBluetoothMicSelected) warningBorderColor() else hairlineBorderColor()
                    ),
                    shadowElevation = 0.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                            tint = if (isBluetoothMicSelected) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Text(
                            text = if (isBluetoothMicSelected) {
                                stringResource(R.string.mic_bt_warning_selected)
                            } else {
                                stringResource(R.string.mic_bt_hint_available)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
