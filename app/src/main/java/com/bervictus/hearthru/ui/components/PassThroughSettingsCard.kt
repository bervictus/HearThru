package com.bervictus.hearthru.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.material.icons.outlined.Hearing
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bervictus.hearthru.R
import com.bervictus.hearthru.model.PassThroughGain
import com.bervictus.hearthru.model.PassThroughMode
import com.bervictus.hearthru.ui.theme.accentBorderColor
import com.bervictus.hearthru.ui.theme.hairlineBorderColor
import com.bervictus.hearthru.ui.theme.monoTabular

@Composable
fun PassThroughSettingsCard(
    autoPassThrough: Boolean,
    passThroughGain: PassThroughGain,
    passThroughMode: PassThroughMode,
    onSetAutoPassThrough: (Boolean) -> Unit,
    onSetPassThroughGain: (PassThroughGain) -> Unit,
    onSetPassThroughMode: (PassThroughMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor by animateColorAsState(
        targetValue = if (autoPassThrough) accentBorderColor() else hairlineBorderColor(),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "passThroughCardBorder"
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
                        imageVector = Icons.Outlined.Hearing,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = if (autoPassThrough) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.section_pass_through),
                            style = MaterialTheme.typography.labelSmall.monoTabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(R.string.pass_through_auto_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Switch(
                    checked = autoPassThrough,
                    onCheckedChange = onSetAutoPassThrough,
                    modifier = Modifier.scale(0.86f)
                )
            }

            Text(
                text = stringResource(R.string.pass_through_auto_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.pass_through_gain_label),
                    style = MaterialTheme.typography.labelSmall.monoTabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PassThroughGain.entries.forEach { option ->
                        val selected = option == passThroughGain
                        val bg by animateColorAsState(
                            targetValue = if (selected) {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLowest
                            },
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "gainBg_${option.name}"
                        )
                        val pillBorder by animateColorAsState(
                            targetValue = if (selected) accentBorderColor() else hairlineBorderColor(),
                            label = "gainBorder_${option.name}"
                        )

                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSetPassThroughGain(option) },
                            shape = RoundedCornerShape(10.dp),
                            color = bg,
                            border = BorderStroke(1.dp, pillBorder),
                            shadowElevation = 0.dp
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = option.tag,
                                    style = MaterialTheme.typography.labelMedium.monoTabular(),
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

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.pass_through_mode_label),
                    style = MaterialTheme.typography.labelSmall.monoTabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val modes = listOf(
                        PassThroughMode.NATURAL to R.string.pass_through_mode_natural,
                        PassThroughMode.VOICE_FOCUS to R.string.pass_through_mode_voice,
                        PassThroughMode.WIND_GUARD to R.string.pass_through_mode_wind
                    )
                    modes.forEach { (mode, labelRes) ->
                        val selected = mode == passThroughMode
                        val bg by animateColorAsState(
                            targetValue = if (selected) {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLowest
                            },
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "ptModeBg_${mode.name}"
                        )
                        val pillBorder by animateColorAsState(
                            targetValue = if (selected) accentBorderColor() else hairlineBorderColor(),
                            label = "ptModeBorder_${mode.name}"
                        )

                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSetPassThroughMode(mode) },
                            shape = RoundedCornerShape(10.dp),
                            color = bg,
                            border = BorderStroke(1.dp, pillBorder),
                            shadowElevation = 0.dp
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(labelRes),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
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

                Text(
                    text = stringResource(
                        when (passThroughMode) {
                            PassThroughMode.NATURAL -> R.string.pass_through_mode_natural_desc
                            PassThroughMode.VOICE_FOCUS -> R.string.pass_through_mode_voice_desc
                            PassThroughMode.WIND_GUARD -> R.string.pass_through_mode_wind_desc
                        }
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                )
            }

            Text(
                text = stringResource(R.string.pass_through_limiter_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )
        }
    }
}
