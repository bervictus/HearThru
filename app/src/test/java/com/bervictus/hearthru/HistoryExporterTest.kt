package com.bervictus.hearthru

import com.bervictus.hearthru.model.AlertEvent
import com.bervictus.hearthru.model.SoundCategory
import com.bervictus.hearthru.util.HistoryExporter
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.TimeZone

class HistoryExporterTest {

    @Test
    fun emptyListProducesHeaderOnly() {
        val csv = HistoryExporter.buildCsv(
            alerts = emptyList(),
            categoryNameProvider = { it.name },
            timeZone = TimeZone.getTimeZone("UTC")
        )
        assertEquals("timestamp,category,matched_label,confidence_pct,type", csv)
    }

    @Test
    fun formatsAndEscapesAlertRowsProperly() {
        val alerts = listOf(
            AlertEvent(
                id = "1",
                category = SoundCategory.CAR_HORN,
                matchedLabel = "Vehicle horn, \"loud\"",
                confidence = 0.874f,
                timestampMs = 0L,
                isTest = false
            ),
            AlertEvent(
                id = "2",
                category = SoundCategory.DOORBELL,
                matchedLabel = "Doorbell",
                confidence = 0.96f,
                timestampMs = 60_000L,
                isTest = true
            )
        )

        val csv = HistoryExporter.buildCsv(
            alerts = alerts,
            categoryNameProvider = { category ->
                if (category == SoundCategory.CAR_HORN) "Car, Horn" else "Doorbell"
            },
            timeZone = TimeZone.getTimeZone("UTC")
        )

        val expected = listOf(
            "timestamp,category,matched_label,confidence_pct,type",
            "1970-01-01 00:00:00,\"Car, Horn\",\"Vehicle horn, \"\"loud\"\"\",87,real",
            "1970-01-01 00:01:00,Doorbell,Doorbell,96,test"
        ).joinToString("\n")

        assertEquals(expected, csv)
    }
}
