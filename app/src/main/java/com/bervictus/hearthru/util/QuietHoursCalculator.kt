package com.bervictus.hearthru.util

import com.bervictus.hearthru.model.AppSettings
import java.util.Calendar
import java.util.Locale

object QuietHoursCalculator {
    private const val MINUTES_PER_DAY = 24 * 60

    fun isWithinQuietHours(nowMinutes: Int, startMinutes: Int, endMinutes: Int): Boolean {
        val now = normalizeMinutes(nowMinutes)
        val start = normalizeMinutes(startMinutes)
        val end = normalizeMinutes(endMinutes)
        if (start == end) return false
        return if (start < end) {
            now in start until end
        } else {
            // Overnight window crossing midnight (e.g., 23:00 -> 07:00)
            now >= start || now < end
        }
    }

    fun isQuietHoursNow(
        settings: AppSettings,
        calendar: Calendar = Calendar.getInstance()
    ): Boolean {
        if (!settings.quietHoursEnabled) return false
        val nowMinutes = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
        return isWithinQuietHours(
            nowMinutes = nowMinutes,
            startMinutes = settings.quietHoursStartMinutes,
            endMinutes = settings.quietHoursEndMinutes
        )
    }

    fun formatMinutes(minutesOfDay: Int): String {
        val safe = normalizeMinutes(minutesOfDay)
        val hour = safe / 60
        val minute = safe % 60
        return String.format(Locale.US, "%02d:%02d", hour, minute)
    }

    fun formatCountdownMs(remainingMs: Long): String {
        val clampedMs = remainingMs.coerceAtLeast(0L)
        val totalSeconds = (clampedMs + 999L) / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }

    private fun normalizeMinutes(minutes: Int): Int {
        val mod = minutes % MINUTES_PER_DAY
        return if (mod < 0) mod + MINUTES_PER_DAY else mod
    }
}
