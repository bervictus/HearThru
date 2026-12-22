package com.bervictus.hearthru.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bervictus.hearthru.R
import com.bervictus.hearthru.model.AlertEvent
import com.bervictus.hearthru.model.SoundCategory
import com.bervictus.hearthru.ui.theme.accentBorderColor
import com.bervictus.hearthru.ui.theme.hairlineBorderColor
import com.bervictus.hearthru.ui.theme.monoTabular
import com.bervictus.hearthru.ui.theme.subtleDividerColor
import com.bervictus.hearthru.util.HistoryExporter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HistoryTabContent(
    alerts: List<AlertEvent>,
    onMarkFalseAlarm: (String) -> Unit,
    onDeleteAlert: (String) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategory by rememberSaveable { mutableStateOf<SoundCategory?>(null) }
    var hideTests by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current

    val baseAlerts = remember(alerts, hideTests) {
        if (hideTests) alerts.filterNot { it.isTest } else alerts
    }

    val filteredAlerts = remember(baseAlerts, selectedCategory) {
        if (selectedCategory == null) baseAlerts
        else baseAlerts.filter { it.category == selectedCategory }
    }

    val topEntry = remember(baseAlerts) {
        baseAlerts.groupingBy { it.category }.eachCount().maxByOrNull { it.value }
    }

    val last24hCount = remember(baseAlerts) {
        val cutoffMs = System.currentTimeMillis() - 86_400_000L
        baseAlerts.count { it.timestampMs >= cutoffMs }
    }

    val timeFormatter = remember {
        SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    }
    val dateFormatter = remember {
        SimpleDateFormat("dd MMM", Locale.getDefault())
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 2-tile summary Bento header
        item(key = "summary") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(0.9f)
                        .fillMaxHeight(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, hairlineBorderColor()),
                    shadowElevation = 0.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.history_total_alerts),
                            style = MaterialTheme.typography.labelSmall.monoTabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${baseAlerts.size}",
                            style = MaterialTheme.typography.headlineMedium.monoTabular(),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.history_last_24h_format, last24hCount),
                            style = MaterialTheme.typography.labelSmall.monoTabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(1.3f)
                        .fillMaxHeight(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, hairlineBorderColor()),
                    shadowElevation = 0.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.history_top_sound),
                            style = MaterialTheme.typography.labelSmall.monoTabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = topEntry?.key?.displayNameRes?.let { stringResource(it) }
                                ?: stringResource(R.string.history_none),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (topEntry != null) {
                            Text(
                                text = stringResource(R.string.history_count_format, topEntry.value),
                                style = MaterialTheme.typography.labelSmall.monoTabular(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Category filter pills
        item(key = "filters") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterTagPill(
                        label = stringResource(R.string.history_hide_tests),
                        selected = hideTests,
                        onClick = { hideTests = !hideTests }
                    )
                }
                item {
                    FilterTagPill(
                        label = stringResource(R.string.history_filter_all),
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null }
                    )
                }
                items(SoundCategory.entries) { category ->
                    FilterTagPill(
                        label = stringResource(category.displayNameRes),
                        selected = selectedCategory == category,
                        onClick = {
                            selectedCategory = if (selectedCategory == category) null else category
                        }
                    )
                }
            }
        }

        // Log header row
        item(key = "log_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.history_records_format, filteredAlerts.size),
                    style = MaterialTheme.typography.labelSmall.monoTabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (alerts.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (filteredAlerts.isNotEmpty()) {
                            TextButton(
                                onClick = { HistoryExporter.shareHistoryCsv(context, filteredAlerts) }
                            ) {
                                Text(
                                    text = stringResource(R.string.action_share),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        TextButton(onClick = onClearHistory) {
                            Text(
                                text = stringResource(R.string.action_clear),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Grouped industrial log panel
        item(key = "log_panel") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, hairlineBorderColor()),
                shadowElevation = 0.dp
            ) {
                if (filteredAlerts.isEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (selectedCategory == null && !hideTests) {
                                stringResource(R.string.history_empty_all)
                            } else {
                                stringResource(R.string.history_empty_filtered)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        filteredAlerts.forEachIndexed { index, event ->
                            key(event.id) {
                                val confidencePct = (event.confidence * 100f).roundToInt()
                                val date = remember(event.timestampMs) { Date(event.timestampMs) }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = industrialCategoryIcon(event.category),
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                        tint = if (event.isTest) {
                                            MaterialTheme.colorScheme.tertiary
                                        } else {
                                            MaterialTheme.colorScheme.error
                                        }
                                    )

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = event.customSoundName?.takeIf { it.isNotBlank() }
                                                    ?: stringResource(event.category.displayNameRes),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = if (event.isFalseAlarm) {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (event.isTest) {
                                                Text(
                                                    text = stringResource(R.string.tag_test),
                                                    style = MaterialTheme.typography.labelSmall.monoTabular(),
                                                    color = MaterialTheme.colorScheme.tertiary
                                                )
                                            } else if (event.isFalseAlarm) {
                                                Text(
                                                    text = stringResource(R.string.tag_false_alarm),
                                                    style = MaterialTheme.typography.labelSmall.monoTabular(),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${event.matchedLabel}  •  ${dateFormatter.format(date)} ${timeFormatter.format(date)}",
                                            style = MaterialTheme.typography.bodyMedium.monoTabular(),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!event.isTest && !event.isFalseAlarm) {
                                            Text(
                                                text = stringResource(R.string.action_mark_false_alarm),
                                                style = MaterialTheme.typography.labelSmall.monoTabular(),
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .clickable { onMarkFalseAlarm(event.id) }
                                                    .padding(top = 4.dp, bottom = 2.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = stringResource(R.string.percent_format, confidencePct),
                                        style = MaterialTheme.typography.labelLarge.monoTabular(),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )

                                    IconButton(
                                        onClick = { onDeleteAlert(event.id) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = stringResource(R.string.action_delete_record),
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                if (index < filteredAlerts.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                        thickness = 1.dp,
                                        color = subtleDividerColor()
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

@Composable
private fun FilterTagPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            1.dp,
            if (selected) accentBorderColor() else hairlineBorderColor()
        ),
        shadowElevation = 0.dp
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
        )
    }
}
