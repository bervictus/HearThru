package com.bervictus.hearthru.ui.components

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.Doorbell
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.HeadsetOff
import androidx.compose.material.icons.outlined.Hearing
import androidx.compose.material.icons.outlined.Kitchen
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.PhoneInTalk
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Snooze
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bervictus.hearthru.R
import com.bervictus.hearthru.model.AlertEvent
import com.bervictus.hearthru.model.EnvironmentProfile
import com.bervictus.hearthru.model.HeadsetState
import com.bervictus.hearthru.model.ListeningStatus
import com.bervictus.hearthru.model.MonitorRuntimeState
import com.bervictus.hearthru.model.SoundCategory
import com.bervictus.hearthru.ui.theme.accentBorderColor
import com.bervictus.hearthru.ui.theme.errorBorderColor
import com.bervictus.hearthru.ui.theme.hairlineBorderColor
import com.bervictus.hearthru.ui.theme.monoTabular
import com.bervictus.hearthru.ui.theme.warningBorderColor
import com.bervictus.hearthru.util.QuietHoursCalculator
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun ProfileSelectorBar(
    activeProfile: EnvironmentProfile,
    onSelectProfile: (EnvironmentProfile) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        EnvironmentProfile.entries.forEach { profile ->
            val selected = profile == activeProfile
            val bg by animateColorAsState(
                targetValue = if (selected) {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "profileBg_${profile.name}"
            )
            val border by animateColorAsState(
                targetValue = if (selected) accentBorderColor() else hairlineBorderColor(),
                label = "profileBorder_${profile.name}"
            )

            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelectProfile(profile) },
                shape = RoundedCornerShape(10.dp),
                color = bg,
                border = BorderStroke(1.dp, border),
                shadowElevation = 0.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(profile.shortTagRes),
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

@Composable
fun AcousticRadarControl(
    runtime: MonitorRuntimeState,
    headsetState: HeadsetState,
    activeMicTag: String,
    sensitivity: Float,
    isServiceRequested: Boolean,
    onToggleListening: () -> Unit,
    onTestAlert: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRunning = isServiceRequested || runtime.isMonitoringActive

    val isLive = runtime.status == ListeningStatus.LISTENING ||
        runtime.status == ListeningStatus.ALERT_ACTIVE

    val thresholdPercent = ((0.80f - sensitivity.coerceIn(0f, 1f) * 0.55f) * 100f).roundToInt()

    val signalColor by animateColorAsState(
        targetValue = when (runtime.status) {
            ListeningStatus.ALERT_ACTIVE -> MaterialTheme.colorScheme.error
            ListeningStatus.LISTENING -> MaterialTheme.colorScheme.primary
            ListeningStatus.STANDBY_NO_HEADSET,
            ListeningStatus.STANDBY_IN_CALL,
            ListeningStatus.STANDBY_QUIET_HOURS,
            ListeningStatus.STANDBY_SNOOZED -> MaterialTheme.colorScheme.tertiary
            ListeningStatus.ERROR -> MaterialTheme.colorScheme.error
            ListeningStatus.IDLE -> MaterialTheme.colorScheme.outline
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "radarSignalColor"
    )

    val animatedLevel by animateFloatAsState(
        targetValue = when (runtime.status) {
            ListeningStatus.LISTENING -> runtime.normalizedLevel.coerceIn(0f, 1f)
            ListeningStatus.ALERT_ACTIVE -> 0.92f
            ListeningStatus.STANDBY_NO_HEADSET,
            ListeningStatus.STANDBY_IN_CALL,
            ListeningStatus.STANDBY_QUIET_HOURS,
            ListeningStatus.STANDBY_SNOOZED -> 0.14f
            else -> 0f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "radarPulseLevel"
    )

    val ringStrokeColor = hairlineBorderColor()
    val buttonSurface by animateColorAsState(
        targetValue = when (runtime.status) {
            ListeningStatus.ALERT_ACTIVE -> MaterialTheme.colorScheme.error
            ListeningStatus.LISTENING -> MaterialTheme.colorScheme.primary
            ListeningStatus.STANDBY_NO_HEADSET,
            ListeningStatus.STANDBY_IN_CALL,
            ListeningStatus.STANDBY_QUIET_HOURS,
            ListeningStatus.STANDBY_SNOOZED -> MaterialTheme.colorScheme.surfaceContainerHigh
            ListeningStatus.ERROR -> MaterialTheme.colorScheme.errorContainer
            ListeningStatus.IDLE -> MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "radarButtonBg"
    )
    val buttonContent by animateColorAsState(
        targetValue = when (runtime.status) {
            ListeningStatus.ALERT_ACTIVE -> MaterialTheme.colorScheme.onError
            ListeningStatus.LISTENING -> MaterialTheme.colorScheme.onPrimary
            ListeningStatus.STANDBY_NO_HEADSET,
            ListeningStatus.STANDBY_IN_CALL,
            ListeningStatus.STANDBY_QUIET_HOURS,
            ListeningStatus.STANDBY_SNOOZED -> MaterialTheme.colorScheme.tertiary
            ListeningStatus.ERROR -> MaterialTheme.colorScheme.onErrorContainer
            ListeningStatus.IDLE -> MaterialTheme.colorScheme.onSurface
        },
        label = "radarButtonFg"
    )
    val buttonBorder by animateColorAsState(
        targetValue = when (runtime.status) {
            ListeningStatus.ALERT_ACTIVE -> errorBorderColor()
            ListeningStatus.LISTENING -> MaterialTheme.colorScheme.primary
            ListeningStatus.STANDBY_NO_HEADSET,
            ListeningStatus.STANDBY_IN_CALL,
            ListeningStatus.STANDBY_QUIET_HOURS,
            ListeningStatus.STANDBY_SNOOZED -> warningBorderColor()
            ListeningStatus.ERROR -> errorBorderColor()
            ListeningStatus.IDLE -> hairlineBorderColor()
        },
        label = "radarButtonBorder"
    )

    val statusHeadline = when (runtime.status) {
        ListeningStatus.LISTENING -> stringResource(R.string.radar_headline_listening)
        ListeningStatus.STANDBY_NO_HEADSET -> stringResource(R.string.radar_headline_standby)
        ListeningStatus.STANDBY_IN_CALL -> stringResource(R.string.radar_headline_in_call)
        ListeningStatus.STANDBY_QUIET_HOURS -> stringResource(R.string.radar_headline_quiet)
        ListeningStatus.STANDBY_SNOOZED -> stringResource(R.string.radar_headline_snoozed)
        ListeningStatus.ALERT_ACTIVE -> stringResource(R.string.radar_headline_alert)
        ListeningStatus.ERROR -> stringResource(R.string.radar_headline_error)
        ListeningStatus.IDLE -> stringResource(R.string.radar_headline_idle)
    }

    val levelPart = if (isLive) {
        stringResource(R.string.radar_db_format, runtime.audioLevelDb.roundToInt())
    } else {
        stringResource(R.string.radar_ready)
    }
    val telemetryLine = stringResource(R.string.radar_telemetry_format, levelPart, thresholdPercent)

    val locale = Locale.getDefault()
    val headsetTag = if (headsetState.isConnected) {
        (headsetState.connectionType ?: stringResource(R.string.radar_headset_connected_fallback))
            .uppercase(locale)
    } else {
        stringResource(R.string.radar_headset_none)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, hairlineBorderColor()),
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top technical hardware strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(
                                if (headsetState.isConnected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline
                            )
                    )
                    Text(
                        text = "$headsetTag  •  ${activeMicTag.uppercase(locale)}",
                        style = MaterialTheme.typography.labelSmall.monoTabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onTestAlert,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, hairlineBorderColor()),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.height(34.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = stringResource(R.string.action_test),
                        style = MaterialTheme.typography.labelSmall.monoTabular()
                    )
                }
            }

            // Concentric acoustic radar canvas + central tactile hardware button
            Box(
                modifier = Modifier.size(248.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val maxRadius = size.minDimension / 2f - 4.dp.toPx()
                    val innerBase = 68.dp.toPx()
                    val ringRadii = listOf(
                        innerBase + (maxRadius - innerBase) * 0.30f,
                        innerBase + (maxRadius - innerBase) * 0.65f,
                        maxRadius
                    )

                    // 3 crisp concentric hardware rings
                    ringRadii.forEach { radius ->
                        drawCircle(
                            color = ringStrokeColor,
                            radius = radius,
                            center = center,
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }

                    // 12 radial technical tick marks along outer ring
                    val tickInner = maxRadius - 6.dp.toPx()
                    val tickOuter = maxRadius + 2.dp.toPx()
                    for (i in 0 until 12) {
                        val angleRad = Math.toRadians(i * 30.0)
                        val start = Offset(
                            center.x + (tickInner * cos(angleRad)).toFloat(),
                            center.y + (tickInner * sin(angleRad)).toFloat()
                        )
                        val end = Offset(
                            center.x + (tickOuter * cos(angleRad)).toFloat(),
                            center.y + (tickOuter * sin(angleRad)).toFloat()
                        )
                        drawLine(
                            color = if (i % 3 == 0 && isRunning) signalColor.copy(alpha = 0.85f) else ringStrokeColor,
                            start = start,
                            end = end,
                            strokeWidth = if (i % 3 == 0) 1.5.dp.toPx() else 1.dp.toPx(),
                            cap = StrokeCap.Butt
                        )
                    }

                    // Live acoustic pulse rings reacting to normalized dBFS level
                    if (isRunning || animatedLevel > 0.01f) {
                        val primaryPulseRadius = innerBase + (maxRadius - innerBase) * (0.18f + animatedLevel * 0.80f)
                        drawCircle(
                            color = signalColor.copy(alpha = (0.35f + animatedLevel * 0.55f).coerceIn(0f, 0.90f)),
                            radius = primaryPulseRadius,
                            center = center,
                            style = Stroke(width = 1.8.dp.toPx())
                        )

                        val secondaryPulseRadius = innerBase + (maxRadius - innerBase) * (0.10f + animatedLevel * 0.52f)
                        drawCircle(
                            color = signalColor.copy(alpha = (0.16f + animatedLevel * 0.25f).coerceIn(0f, 0.45f)),
                            radius = secondaryPulseRadius,
                            center = center,
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }
                }

                // Tactile circular power/shield button
                Surface(
                    modifier = Modifier
                        .size(132.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onToggleListening),
                    shape = CircleShape,
                    color = buttonSurface,
                    border = BorderStroke(1.5.dp, buttonBorder),
                    shadowElevation = 0.dp
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = when (runtime.status) {
                                ListeningStatus.LISTENING -> Icons.Outlined.GraphicEq
                                ListeningStatus.STANDBY_NO_HEADSET -> Icons.Outlined.HeadsetOff
                                ListeningStatus.STANDBY_IN_CALL -> Icons.Outlined.PhoneInTalk
                                ListeningStatus.STANDBY_QUIET_HOURS -> Icons.Outlined.Bedtime
                                ListeningStatus.STANDBY_SNOOZED -> Icons.Outlined.Snooze
                                ListeningStatus.ALERT_ACTIVE -> Icons.Outlined.NotificationsActive
                                ListeningStatus.ERROR -> Icons.Outlined.PowerSettingsNew
                                ListeningStatus.IDLE -> Icons.Outlined.PowerSettingsNew
                            },
                            contentDescription = null,
                            modifier = Modifier.size(34.dp),
                            tint = buttonContent
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = when (runtime.status) {
                                ListeningStatus.LISTENING -> stringResource(R.string.radar_btn_active)
                                ListeningStatus.STANDBY_NO_HEADSET,
                                ListeningStatus.STANDBY_IN_CALL,
                                ListeningStatus.STANDBY_QUIET_HOURS,
                                ListeningStatus.STANDBY_SNOOZED -> stringResource(R.string.radar_btn_standby)
                                ListeningStatus.ALERT_ACTIVE -> stringResource(R.string.radar_btn_alert)
                                ListeningStatus.ERROR -> stringResource(R.string.radar_btn_retry)
                                ListeningStatus.IDLE -> stringResource(R.string.radar_btn_start)
                            },
                            style = MaterialTheme.typography.labelSmall.monoTabular(),
                            fontWeight = FontWeight.Bold,
                            color = buttonContent
                        )
                    }
                }
            }

            // Status headline + live monospaced telemetry
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = statusHeadline,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (runtime.status == ListeningStatus.ERROR) {
                        runtime.errorMessage ?: telemetryLine
                    } else {
                        telemetryLine
                    },
                    style = MaterialTheme.typography.labelMedium.monoTabular(),
                    color = if (runtime.status == ListeningStatus.ERROR) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun QuickSnoozeBar(
    isMonitoringActive: Boolean,
    isSnoozed: Boolean,
    snoozeEndElapsedMs: Long,
    onSnooze: (Long) -> Unit,
    onResumeSnooze: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = isMonitoringActive,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier
    ) {
        var remainingMs by remember(snoozeEndElapsedMs, isSnoozed) {
            mutableLongStateOf(
                if (isSnoozed && snoozeEndElapsedMs > 0L) {
                    (snoozeEndElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                } else {
                    0L
                }
            )
        }

        LaunchedEffect(snoozeEndElapsedMs, isSnoozed) {
            if (!isSnoozed || snoozeEndElapsedMs <= 0L) return@LaunchedEffect
            while (true) {
                val left = (snoozeEndElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                remainingMs = left
                if (left == 0L) break
                delay(1_000L)
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(
                1.dp,
                if (isSnoozed) warningBorderColor() else hairlineBorderColor()
            ),
            shadowElevation = 0.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Snooze,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = if (isSnoozed) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )

                if (isSnoozed) {
                    Text(
                        text = stringResource(
                            R.string.snooze_active_format,
                            QuietHoursCalculator.formatCountdownMs(remainingMs)
                        ),
                        style = MaterialTheme.typography.labelMedium.monoTabular(),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onResumeSnooze),
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, accentBorderColor()),
                        shadowElevation = 0.dp
                    ) {
                        Text(
                            text = stringResource(R.string.action_resume_snooze),
                            style = MaterialTheme.typography.labelSmall.monoTabular(),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            maxLines = 1
                        )
                    }
                } else {
                    Text(
                        text = stringResource(R.string.snooze_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    val options = listOf(
                        R.string.snooze_15m to 15 * 60_000L,
                        R.string.snooze_30m to 30 * 60_000L,
                        R.string.snooze_1h to 60 * 60_000L
                    )
                    options.forEach { (labelRes, durationMs) ->
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSnooze(durationMs) },
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, hairlineBorderColor()),
                            shadowElevation = 0.dp
                        ) {
                            Text(
                                text = stringResource(labelRes),
                                style = MaterialTheme.typography.labelSmall.monoTabular(),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ManualPassThroughBar(
    isActive: Boolean,
    isHeadsetConnected: Boolean,
    gainTag: String,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (isActive) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "manualPtBg"
    )
    val border by animateColorAsState(
        targetValue = if (isActive) accentBorderColor() else hairlineBorderColor(),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "manualPtBorder"
    )
    val contentAlpha = if (isHeadsetConnected || isActive) 1f else 0.55f

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onToggle),
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Hearing,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = if (isActive) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha)
                }
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = stringResource(R.string.pass_through_btn_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        isActive -> stringResource(R.string.pass_through_btn_active, gainTag)
                        !isHeadsetConnected -> stringResource(R.string.pass_through_btn_need_headset)
                        else -> stringResource(R.string.pass_through_btn_ready)
                    },
                    style = MaterialTheme.typography.labelSmall.monoTabular(),
                    color = if (isActive) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isActive -> MaterialTheme.colorScheme.primary
                            isHeadsetConnected -> MaterialTheme.colorScheme.outlineVariant
                            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                        }
                    )
            )
        }
    }
}

@Composable
fun ActiveAlertTakeoverCard(
    alert: AlertEvent?,
    autoResumeMedia: Boolean,
    isPassThroughActive: Boolean,
    passThroughEndElapsedMs: Long,
    onExtendPassThrough: () -> Unit,
    onDismissAlert: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = alert != null,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier
    ) {
        if (alert == null) return@AnimatedVisibility

        val hasLiveCountdown = isPassThroughActive && passThroughEndElapsedMs > 0L
        var remainingMs by remember(alert.id, hasLiveCountdown, passThroughEndElapsedMs) {
            mutableLongStateOf(
                if (hasLiveCountdown) {
                    (passThroughEndElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                } else {
                    4_000L
                }
            )
        }
        var totalWindowMs by remember(alert.id, hasLiveCountdown) {
            mutableFloatStateOf(if (hasLiveCountdown) remainingMs.toFloat().coerceAtLeast(5_000f) else 4_000f)
        }

        LaunchedEffect(alert.id, hasLiveCountdown, passThroughEndElapsedMs) {
            if (hasLiveCountdown) {
                val nowRemaining = (passThroughEndElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                if (nowRemaining > totalWindowMs) {
                    totalWindowMs = nowRemaining.toFloat()
                }
                while (true) {
                    val left = (passThroughEndElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                    remainingMs = left
                    if (left == 0L) break
                    delay(50L)
                }
            } else {
                val stepMs = 50L
                var left = 4_000L
                remainingMs = left
                totalWindowMs = 4_000f
                while (left > 0L) {
                    delay(stepMs)
                    left = (left - stepMs).coerceAtLeast(0L)
                    remainingMs = left
                }
            }
        }

        val progress = (remainingMs.toFloat() / totalWindowMs.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val remainingSec = remainingMs / 1000f
        val confidencePct = (alert.confidence * 100f).roundToInt()

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.errorContainer,
            border = BorderStroke(1.5.dp, errorBorderColor()),
            shadowElevation = 0.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val urgencyLabel = stringResource(alert.effectiveUrgency.badgeLabelRes)
                    Text(
                        text = if (alert.isTest) {
                            stringResource(R.string.alert_kicker_test, urgencyLabel)
                        } else {
                            stringResource(R.string.alert_kicker_real, urgencyLabel)
                        },
                        style = MaterialTheme.typography.labelSmall.monoTabular(),
                        color = MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = stringResource(R.string.alert_confidence_format, confidencePct),
                        style = MaterialTheme.typography.labelSmall.monoTabular(),
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = alert.customSoundName?.takeIf { it.isNotBlank() }
                            ?: stringResource(alert.category.displayNameRes),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        text = alert.matchedLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.error.copy(alpha = 0.22f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress.coerceIn(0f, 1f))
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.error)
                        )
                    }
                    Text(
                        text = when {
                            hasLiveCountdown -> stringResource(R.string.pass_through_alert_live, remainingSec)
                            autoResumeMedia -> stringResource(R.string.alert_countdown_auto, remainingSec)
                            else -> stringResource(R.string.alert_countdown_manual)
                        },
                        style = MaterialTheme.typography.labelSmall.monoTabular(),
                        color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
                    )
                }

                if (hasLiveCountdown) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onExtendPassThrough,
                            modifier = Modifier
                                .weight(0.4f)
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, errorBorderColor()),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            )
                        ) {
                            Text(
                                text = stringResource(R.string.action_extend_5s),
                                style = MaterialTheme.typography.labelLarge.monoTabular()
                            )
                        }
                        Button(
                            onClick = onDismissAlert,
                            modifier = Modifier
                                .weight(0.6f)
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.VolumeOff,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.action_silence_upper), style = MaterialTheme.typography.labelLarge.monoTabular())
                        }
                    }
                } else {
                    Button(
                        onClick = onDismissAlert,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.VolumeOff,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_silence_upper), style = MaterialTheme.typography.labelLarge.monoTabular())
                    }
                }
            }
        }
    }
}

@Composable
fun QuickCategoryGrid(
    enabledCategories: Set<SoundCategory>,
    onToggleCategory: (SoundCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.section_quick_filters),
                style = MaterialTheme.typography.labelSmall.monoTabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${enabledCategories.size}/${SoundCategory.entries.size}",
                style = MaterialTheme.typography.labelSmall.monoTabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        val rows = SoundCategory.entries.chunked(2)
        rows.forEach { pair ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { category ->
                    val active = category in enabledCategories
                    val bg by animateColorAsState(
                        targetValue = if (active) {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "quickCatBg_${category.name}"
                    )
                    val border by animateColorAsState(
                        targetValue = if (active) accentBorderColor() else hairlineBorderColor(),
                        label = "quickCatBorder_${category.name}"
                    )

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onToggleCategory(category) },
                        shape = RoundedCornerShape(12.dp),
                        color = bg,
                        border = BorderStroke(1.dp, border),
                        shadowElevation = 0.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = industrialCategoryIcon(category),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = if (active) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                Text(
                                    text = stringResource(category.displayNameRes),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (active) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(category.urgency.badgeLabelRes),
                                    style = MaterialTheme.typography.labelSmall.monoTabular(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (active) 0.85f else 0.6f),
                                    maxLines = 1
                                )
                            }
                            // Crisp hardware LED dot indicator
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (active) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant
                                    )
                            )
                        }
                    }
                }
            }
        }
    }
}

fun industrialCategoryIcon(category: SoundCategory): ImageVector = when (category) {
    SoundCategory.CAR_HORN -> Icons.Outlined.Campaign
    SoundCategory.SIREN -> Icons.Outlined.NotificationsActive
    SoundCategory.GLASS_BREAK -> Icons.Outlined.WarningAmber
    SoundCategory.HUMAN_CALLING -> Icons.Outlined.RecordVoiceOver
    SoundCategory.BABY_CRY -> Icons.Outlined.ChildCare
    SoundCategory.DOG_BARK -> Icons.Outlined.Pets
    SoundCategory.DOORBELL -> Icons.Outlined.Doorbell
    SoundCategory.APPLIANCE_ALERT -> Icons.Outlined.Kitchen
}
