package com.bervictus.hearthru

import com.bervictus.hearthru.ml.TemporalConfirmationTracker
import com.bervictus.hearthru.ml.YamnetCategoryMapper
import com.bervictus.hearthru.model.SoundCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TemporalConfirmationTrackerTest {

    @Test
    fun instantHazardsPassOnFirstHop() {
        val tracker = TemporalConfirmationTracker()
        val horn = YamnetCategoryMapper.MatchResult(SoundCategory.CAR_HORN, "Vehicle horn, car horn, honking", 0.75f)
        val glass = YamnetCategoryMapper.MatchResult(SoundCategory.GLASS_BREAK, "Shatter", 0.80f)
        val doorbell = YamnetCategoryMapper.MatchResult(SoundCategory.DOORBELL, "Doorbell", 0.72f)
        val shout = YamnetCategoryMapper.MatchResult(SoundCategory.HUMAN_CALLING, "Shout", 0.70f)

        assertNotNull(tracker.evaluate(horn, enabled = true, nowElapsedMs = 1_000L))
        assertNotNull(tracker.evaluate(glass, enabled = true, nowElapsedMs = 2_000L))
        assertNotNull(tracker.evaluate(doorbell, enabled = true, nowElapsedMs = 3_000L))
        assertNotNull(tracker.evaluate(shout, enabled = true, nowElapsedMs = 4_000L))
    }

    @Test
    fun sustainedSoundsRequireTwoConsecutiveHops() {
        val tracker = TemporalConfirmationTracker()
        val siren = YamnetCategoryMapper.MatchResult(SoundCategory.SIREN, "Siren", 0.78f)
        val speech = YamnetCategoryMapper.MatchResult(SoundCategory.HUMAN_CALLING, YamnetCategoryMapper.SPEECH_LABEL, 0.85f)

        assertNull(tracker.evaluate(siren, enabled = true, nowElapsedMs = 1_000L))
        assertEquals(siren, tracker.evaluate(siren, enabled = true, nowElapsedMs = 1_500L))

        assertNull(tracker.evaluate(speech, enabled = true, nowElapsedMs = 2_000L))
        assertEquals(speech, tracker.evaluate(speech, enabled = true, nowElapsedMs = 2_500L))
    }

    @Test
    fun gapTimeoutAndNullResetPendingMatch() {
        val tracker = TemporalConfirmationTracker()
        val bark = YamnetCategoryMapper.MatchResult(SoundCategory.DOG_BARK, "Bark", 0.74f)

        assertNull(tracker.evaluate(bark, enabled = true, nowElapsedMs = 1_000L))
        assertNull(tracker.evaluate(null, enabled = true, nowElapsedMs = 1_500L))
        assertNull(tracker.evaluate(bark, enabled = true, nowElapsedMs = 2_000L))
        // Exceed MAX_HOP_GAP_MS (1600ms)
        assertNull(tracker.evaluate(bark, enabled = true, nowElapsedMs = 4_000L))
        assertEquals(bark, tracker.evaluate(bark, enabled = true, nowElapsedMs = 4_500L))
    }

    @Test
    fun disabledFilterPassesSustainedSoundsImmediately() {
        val tracker = TemporalConfirmationTracker()
        val baby = YamnetCategoryMapper.MatchResult(SoundCategory.BABY_CRY, "Baby cry, infant cry", 0.76f)
        assertEquals(baby, tracker.evaluate(baby, enabled = false, nowElapsedMs = 1_000L))
    }
}
