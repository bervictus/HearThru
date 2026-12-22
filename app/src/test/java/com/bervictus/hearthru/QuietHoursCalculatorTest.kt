package com.bervictus.hearthru

import com.bervictus.hearthru.util.QuietHoursCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuietHoursCalculatorTest {

    @Test
    fun overnightRangeHandlesBeforeAndAfterMidnight() {
        val start = 23 * 60
        val end = 7 * 60

        assertTrue(QuietHoursCalculator.isWithinQuietHours(23 * 60, start, end))
        assertTrue(QuietHoursCalculator.isWithinQuietHours(23 * 60 + 59, start, end))
        assertTrue(QuietHoursCalculator.isWithinQuietHours(0, start, end))
        assertTrue(QuietHoursCalculator.isWithinQuietHours(6 * 60 + 59, start, end))

        assertFalse(QuietHoursCalculator.isWithinQuietHours(7 * 60, start, end))
        assertFalse(QuietHoursCalculator.isWithinQuietHours(12 * 60, start, end))
        assertFalse(QuietHoursCalculator.isWithinQuietHours(22 * 60 + 59, start, end))
    }

    @Test
    fun daytimeRangeRespectsStartInclusiveAndEndExclusive() {
        val start = 13 * 60
        val end = 15 * 60

        assertFalse(QuietHoursCalculator.isWithinQuietHours(12 * 60 + 59, start, end))
        assertTrue(QuietHoursCalculator.isWithinQuietHours(13 * 60, start, end))
        assertTrue(QuietHoursCalculator.isWithinQuietHours(14 * 60 + 30, start, end))
        assertFalse(QuietHoursCalculator.isWithinQuietHours(15 * 60, start, end))
    }

    @Test
    fun equalStartAndEndNeverActivates() {
        assertFalse(QuietHoursCalculator.isWithinQuietHours(9 * 60, 9 * 60, 9 * 60))
        assertFalse(QuietHoursCalculator.isWithinQuietHours(0, 9 * 60, 9 * 60))
    }

    @Test
    fun formatsMinutesAsZeroPadded24hString() {
        assertEquals("00:00", QuietHoursCalculator.formatMinutes(0))
        assertEquals("07:05", QuietHoursCalculator.formatMinutes(7 * 60 + 5))
        assertEquals("23:30", QuietHoursCalculator.formatMinutes(23 * 60 + 30))
        assertEquals("00:00", QuietHoursCalculator.formatMinutes(24 * 60))
    }

    @Test
    fun formatsSnoozeCountdownAsMmSs() {
        assertEquals("00:00", QuietHoursCalculator.formatCountdownMs(0L))
        assertEquals("00:05", QuietHoursCalculator.formatCountdownMs(5_000L))
        assertEquals("00:02", QuietHoursCalculator.formatCountdownMs(1_500L))
        assertEquals("29:45", QuietHoursCalculator.formatCountdownMs(29 * 60_000L + 45_000L))
        assertEquals("60:00", QuietHoursCalculator.formatCountdownMs(60 * 60_000L))
    }
}
