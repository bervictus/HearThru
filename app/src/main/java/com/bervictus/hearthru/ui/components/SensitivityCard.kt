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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bervictus.hearthru.R
import com.bervictus.hearthru.model.CategorySensitivityBias
import com.bervictus.hearthru.model.SoundCategory
import com.bervictus.hearthru.ui.theme.accentBorderColor
import com.bervictus.hearthru.ui.theme.hairlineBorderColor
import com.bervictus.hearthru.ui.theme.monoTabular
import com.bervictus.hearthru.ui.theme.subtleDividerColor
import kotlin.math.roundToInt

@Composable
fun SensitivityCard(
    sensitivity: Float,
    categoryBiases: Map<SoundCategory, CategorySensitivityBias>,
    falseAlarmFilterEnabled: Boolean,
    onSensitivityChange: (Float) -> Unit,
    onSetFalseAlarmFilterEnabled: (Boolean) -> Unit,
    onSetCategoryBias: (SoundCategory, CategorySensitivityBias) -> Unit,
    onResetCategoryBiases: () -> Unit,
    modifier: Modifier = Modifier
) {
    val percent = (sensitivity * 100f).roundToInt()
    val confidenceThresholdPercent = ((0.80f - sensitivity.coerceIn(0f, 1f) * 0.55f) * 100f).roundToInt()
    var fineTuneExpanded by rememberSaveable { mutableStateOf(false) }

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
                verticalAlignment = Alignment.Top
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.section_sensitivity),
                        style = MaterialTheme.typography.labelSmall.monoTabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(R.string.sensitivity_threshold_format, confidenceThresholdPercent),
                        style = MaterialTheme.typography.bodyMedium.monoTabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = stringResource(R.string.percent_format, percent),
                    style = MaterialTheme.typography.headlineMedium.monoTabular(),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Slider(
                value = sensitivity,
                onValueChange = onSensitivityChange,
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PresetPill(
                    label = stringResource(R.string.preset_low),
                    selected = sensitivity <= 0.30f,
                    onClick = { onSensitivityChange(0.20f) },
                    modifier = Modifier.weight(1f)
                )
                PresetPill(
                    label = stringResource(R.string.preset_balanced),
                    selected = sensitivity > 0.30f && sensitivity < 0.70f,
                    onClick = { onSensitivityChange(0.50f) },
                    modifier = Modifier.weight(1f)
                )
                PresetPill(
                    label = stringResource(R.string.preset_high),
                    selected = sensitivity >= 0.70f,
                    onClick = { onSensitivityChange(0.82f) },
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(thickness = 1.dp, color = subtleDividerColor())

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.false_alarm_filter_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.false_alarm_filter_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = falseAlarmFilterEnabled,
                    onCheckedChange = onSetFalseAlarmFilterEnabled,
                    modifier = Modifier.scale(0.86f)
                )
            }

            HorizontalDivider(thickness = 1.dp, color = subtleDividerColor())

            // Collapsible per-category sensitivity fine-tuning
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { fineTuneExpanded = !fineTuneExpanded }
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = stringResource(R.string.sensitivity_fine_tune_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (categoryBiases.isNotEmpty()) {
                            stringResource(R.string.sensitivity_fine_tune_custom_count, categoryBiases.size)
                        } else {
                            stringResource(R.string.sensitivity_fine_tune_default)
                        },
                        style = MaterialTheme.typography.labelSmall.monoTabular(),
                        color = if (categoryBiases.isNotEmpty()) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                Icon(
                    imageVector = if (fineTuneExpanded) {
                        Icons.Outlined.KeyboardArrowUp
                    } else {
                        Icons.Outlined.KeyboardArrowDown
                    },
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(
                visible = fineTuneExpanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (categoryBiases.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = onResetCategoryBiases) {
                                Text(
                                    text = stringResource(R.string.action_reset),
                                    style = MaterialTheme.typography.labelMedium.monoTabular(),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    SoundCategory.entries.forEach { category ->
                        val currentBias = categoryBiases[category] ?: CategorySensitivityBias.NORMAL
                        val effectivePct = ((0.80f - sensitivity.coerceIn(0f, 1f) * 0.55f + currentBias.thresholdDelta)
                            .coerceIn(0.20f, 0.90f) * 100f).roundToInt()

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                    Icon(
                                        imageVector = industrialCategoryIcon(category),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = if (currentBias != CategorySensitivityBias.NORMAL) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                    Text(
                                        text = stringResource(category.displayNameRes),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.percent_format, effectivePct),
                                    style = MaterialTheme.typography.labelSmall.monoTabular(),
                                    color = if (currentBias != CategorySensitivityBias.NORMAL) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CategorySensitivityBias.entries.forEach { bias ->
                                    val selected = bias == currentBias
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { onSetCategoryBias(category, bias) },
                                        shape = RoundedCornerShape(8.dp),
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
                                                .padding(vertical = 7.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = stringResource(bias.labelRes),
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
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "presetBg_$label"
    )
    val border by animateColorAsState(
        targetValue = if (selected) accentBorderColor() else hairlineBorderColor(),
        label = "presetBorder_$label"
    )

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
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
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}
