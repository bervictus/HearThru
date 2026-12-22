package com.bervictus.hearthru.ui.components

import android.app.TimePickerDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Headset
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.bervictus.hearthru.R
import com.bervictus.hearthru.ui.theme.accentBorderColor
import com.bervictus.hearthru.ui.theme.hairlineBorderColor
import com.bervictus.hearthru.ui.theme.monoTabular
import com.bervictus.hearthru.ui.theme.subtleDividerColor
import com.bervictus.hearthru.ui.theme.warningBorderColor
import com.bervictus.hearthru.util.QuietHoursCalculator
import kotlinx.coroutines.delay
import java.util.Calendar

@Composable
fun AutomationSettingsCard(
    quietHoursEnabled: Boolean,
    quietHoursStartMinutes: Int,
    quietHoursEndMinutes: Int,
    headsetPromptEnabled: Boolean,
    onSetQuietHoursEnabled: (Boolean) -> Unit,
    onSetQuietHoursRange: (Int, Int) -> Unit,
    onSetHeadsetPromptEnabled: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var nowMinutes by remember {
        mutableIntStateOf(currentMinutesOfDay())
    }
    LaunchedEffect(quietHoursEnabled) {
        nowMinutes = currentMinutesOfDay()
        if (!quietHoursEnabled) return@LaunchedEffect
        while (true) {
            delay(15_000L)
            nowMinutes = currentMinutesOfDay()
        }
    }
    val isActiveNow = quietHoursEnabled && QuietHoursCalculator.isWithinQuietHours(
        nowMinutes = nowMinutes,
        startMinutes = quietHoursStartMinutes,
        endMinutes = quietHoursEndMinutes
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            if (isActiveNow) warningBorderColor() else hairlineBorderColor()
        ),
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.section_automation),
                style = MaterialTheme.typography.labelSmall.monoTabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Quiet hours toggle row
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
                        imageVector = Icons.Outlined.Bedtime,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp),
                        tint = when {
                            isActiveNow -> MaterialTheme.colorScheme.tertiary
                            quietHoursEnabled -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.quiet_hours_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (isActiveNow) {
                                Text(
                                    text = stringResource(R.string.quiet_hours_active_now),
                                    style = MaterialTheme.typography.labelSmall.monoTabular(),
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.quiet_hours_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = quietHoursEnabled,
                    onCheckedChange = onSetQuietHoursEnabled,
                    modifier = Modifier.scale(0.86f)
                )
            }

            AnimatedVisibility(
                visible = quietHoursEnabled,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TimeSelectorTile(
                        label = stringResource(R.string.quiet_hours_start),
                        minutes = quietHoursStartMinutes,
                        highlighted = isActiveNow,
                        onClick = {
                            val h = (quietHoursStartMinutes.coerceIn(0, 1439)) / 60
                            val m = (quietHoursStartMinutes.coerceIn(0, 1439)) % 60
                            TimePickerDialog(
                                context,
                                { _, pickedHour, pickedMinute ->
                                    onSetQuietHoursRange(pickedHour * 60 + pickedMinute, quietHoursEndMinutes)
                                },
                                h,
                                m,
                                true
                            ).show()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    TimeSelectorTile(
                        label = stringResource(R.string.quiet_hours_end),
                        minutes = quietHoursEndMinutes,
                        highlighted = isActiveNow,
                        onClick = {
                            val h = (quietHoursEndMinutes.coerceIn(0, 1439)) / 60
                            val m = (quietHoursEndMinutes.coerceIn(0, 1439)) % 60
                            TimePickerDialog(
                                context,
                                { _, pickedHour, pickedMinute ->
                                    onSetQuietHoursRange(quietHoursStartMinutes, pickedHour * 60 + pickedMinute)
                                },
                                h,
                                m,
                                true
                            ).show()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            HorizontalDivider(thickness = 1.dp, color = subtleDividerColor())

            // Headset connect quick-start prompt toggle row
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
                        imageVector = Icons.Outlined.Headset,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp),
                        tint = if (headsetPromptEnabled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.headset_prompt_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.headset_prompt_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = headsetPromptEnabled,
                    onCheckedChange = onSetHeadsetPromptEnabled,
                    modifier = Modifier.scale(0.86f)
                )
            }
        }
    }
}

private fun currentMinutesOfDay(): Int {
    val cal = Calendar.getInstance()
    return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
}

@Composable
private fun TimeSelectorTile(
    label: String,
    minutes: Int,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            1.dp,
            if (highlighted) accentBorderColor() else hairlineBorderColor()
        ),
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.monoTabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = QuietHoursCalculator.formatMinutes(minutes),
                style = MaterialTheme.typography.headlineSmall.monoTabular(),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
