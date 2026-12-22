package com.bervictus.hearthru.ui.components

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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bervictus.hearthru.R
import com.bervictus.hearthru.ml.YamnetCategoryMapper
import com.bervictus.hearthru.ml.YamnetLabelLocalizer
import com.bervictus.hearthru.model.CategorySensitivityBias
import com.bervictus.hearthru.model.ListeningStatus
import com.bervictus.hearthru.model.LiveSoundScore
import com.bervictus.hearthru.model.MonitorRuntimeState
import com.bervictus.hearthru.model.SoundCategory
import com.bervictus.hearthru.ui.theme.accentBorderColor
import com.bervictus.hearthru.ui.theme.hairlineBorderColor
import com.bervictus.hearthru.ui.theme.monoTabular
import kotlin.math.roundToInt

@Composable
fun CalibrationMonitorCard(
    enabled: Boolean,
    sensitivity: Float,
    categoryBiases: Map<SoundCategory, CategorySensitivityBias>,
    runtime: MonitorRuntimeState,
    onToggleEnabled: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val mapper = remember { YamnetCategoryMapper() }
    val clamped = sensitivity.coerceIn(0f, 1f)
    val baseConfidenceThreshold = mapper.sensitivityToConfidenceThreshold(clamped)
    val thresholdPercent = (baseConfidenceThreshold * 100f).roundToInt()
    val speechRmsThresholdDb = mapper.effectiveSpeechRmsThresholdDb(clamped, categoryBiases).roundToInt()

    val isLive = runtime.status == ListeningStatus.LISTENING ||
        runtime.status == ListeningStatus.ALERT_ACTIVE

    val borderColor by animateColorAsState(
        targetValue = if (enabled) accentBorderColor() else hairlineBorderColor(),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "calibrationBorder"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, borderColor),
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
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = if (enabled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.section_live_analysis),
                            style = MaterialTheme.typography.labelSmall.monoTabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(R.string.live_analysis_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.scale(0.86f)
                )
            }

            AnimatedVisibility(
                visible = enabled,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // 3-column metrics strip
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, hairlineBorderColor()),
                        shadowElevation = 0.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MetricItem(
                                label = stringResource(R.string.metric_rms),
                                value = if (isLive) {
                                    stringResource(R.string.radar_db_format, runtime.audioLevelDb.roundToInt())
                                } else {
                                    stringResource(R.string.metric_db_placeholder)
                                },
                                modifier = Modifier.weight(1f)
                            )
                            MetricItem(
                                label = stringResource(R.string.metric_threshold),
                                value = stringResource(R.string.percent_format, thresholdPercent),
                                modifier = Modifier.weight(1f)
                            )
                            MetricItem(
                                label = stringResource(R.string.metric_speech),
                                value = stringResource(R.string.radar_db_format, speechRmsThresholdDb),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (!isLive) {
                        Text(
                            text = stringResource(R.string.live_analysis_start_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (runtime.liveTopScores.isEmpty()) {
                        Text(
                            text = stringResource(R.string.live_analysis_waiting),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            runtime.liveTopScores.forEach { entry ->
                                val effectiveThreshold = entry.matchedCategory?.let { cat ->
                                    mapper.effectiveConfidenceThreshold(clamped, cat, categoryBiases)
                                } ?: baseConfidenceThreshold
                                LiveScoreRow(
                                    entry = entry,
                                    threshold = effectiveThreshold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.monoTabular(),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
private fun LiveScoreRow(
    entry: LiveSoundScore,
    threshold: Float
) {
    val pct = (entry.score * 100f).roundToInt()
    val animatedProgress by animateFloatAsState(
        targetValue = entry.score.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "scoreBar_${entry.label}"
    )
    val isTrackedAndHot = entry.matchedCategory != null && entry.score >= threshold
    val barColor = if (isTrackedAndHot) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    }

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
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
                Text(
                    text = YamnetLabelLocalizer.resolveLabelRes(entry.label)?.let { stringResource(it) }
                        ?: entry.label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                entry.matchedCategory?.let { cat ->
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            1.dp,
                            if (isTrackedAndHot) accentBorderColor() else hairlineBorderColor()
                        )
                    ) {
                        Text(
                            text = stringResource(cat.displayNameRes),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isTrackedAndHot) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            Text(
                text = stringResource(R.string.percent_format, pct),
                style = MaterialTheme.typography.labelMedium.monoTabular(),
                color = if (isTrackedAndHot) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.padding(start = 8.dp)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress.coerceAtLeast(0.02f))
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(barColor)
            )
        }
    }
}
