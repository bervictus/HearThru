package com.bervictus.hearthru.util

import android.content.Context
import android.content.Intent
import com.bervictus.hearthru.R
import com.bervictus.hearthru.model.AlertEvent
import com.bervictus.hearthru.model.SoundCategory
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

object HistoryExporter {

    private const val CSV_HEADER = "timestamp,category,matched_label,confidence_pct,type"

    fun buildCsv(
        alerts: List<AlertEvent>,
        categoryNameProvider: (SoundCategory) -> String,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply {
            this.timeZone = timeZone
        }
        val sb = StringBuilder()
        sb.append(CSV_HEADER)
        for (event in alerts) {
            sb.append('\n')
            val timestamp = formatter.format(Date(event.timestampMs))
            val category = escapeCsvField(
                event.customSoundName?.takeIf { it.isNotBlank() }
                    ?: categoryNameProvider(event.category)
            )
            val matchedLabel = escapeCsvField(event.matchedLabel)
            val confidencePct = (event.confidence * 100f).roundToInt()
            val type = if (event.isTest) "test" else "real"
            sb.append(timestamp)
                .append(',')
                .append(category)
                .append(',')
                .append(matchedLabel)
                .append(',')
                .append(confidencePct)
                .append(',')
                .append(type)
        }
        return sb.toString()
    }

    fun shareHistoryCsv(context: Context, alerts: List<AlertEvent>) {
        if (alerts.isEmpty()) return
        val csv = buildCsv(
            alerts = alerts,
            categoryNameProvider = { category -> context.getString(category.displayNameRes) }
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.history_export_subject))
            putExtra(Intent.EXTRA_TEXT, csv)
        }
        val chooser = Intent.createChooser(sendIntent, context.getString(R.string.history_share_chooser))
        runCatching { context.startActivity(chooser) }
    }

    private fun escapeCsvField(value: String): String {
        val needsQuotes = value.contains(',') ||
            value.contains('"') ||
            value.contains('\n') ||
            value.contains('\r')
        if (!needsQuotes) return value
        return "\"${value.replace("\"", "\"\"")}\""
    }
}
