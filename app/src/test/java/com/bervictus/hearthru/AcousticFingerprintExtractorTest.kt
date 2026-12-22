package com.bervictus.hearthru

import com.bervictus.hearthru.ml.AcousticFingerprintExtractor
import com.bervictus.hearthru.model.AlertUrgency
import com.bervictus.hearthru.model.CustomSoundProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class AcousticFingerprintExtractorTest {

    @Test
    fun silenceReturnsNullExtraction() {
        val silence = ShortArray(16_000) { 0 }
        assertNull(AcousticFingerprintExtractor.extractFromRecording(silence))
    }

    @Test
    fun similarDoorbellChimesMatchHighAndRejectLowRumble() {
        val chime1 = dualTone(f1 = 880.0, f2 = 1320.0, length = 24_000, amp = 9000.0)
        val chime2 = dualTone(f1 = 884.0, f2 = 1318.0, length = 24_000, amp = 8200.0)
        val rumble = dualTone(f1 = 180.0, f2 = 240.0, length = 24_000, amp = 9000.0)

        val fp1 = AcousticFingerprintExtractor.extractFromRecording(chime1)
        val fp2 = AcousticFingerprintExtractor.extractFromRecording(chime2)
        val fpRumble = AcousticFingerprintExtractor.extractFromRecording(rumble)

        assertNotNull(fp1)
        assertNotNull(fp2)
        assertNotNull(fpRumble)

        val sameSim = AcousticFingerprintExtractor.cosineSimilarity(fp1!!.fingerprint, fp2!!.fingerprint)
        val diffSim = AcousticFingerprintExtractor.cosineSimilarity(fp1.fingerprint, fpRumble!!.fingerprint)

        assertTrue("Expected chime self-similarity ($sameSim) > 0.90", sameSim > 0.90f)
        assertTrue("Expected rumble similarity ($diffSim) < 0.50", diffSim < 0.50f)
    }

    @Test
    fun mergeSamplesAcceptsConsistentAndRejectsMismatched() {
        val a = AcousticFingerprintExtractor.extractFromRecording(dualTone(1000.0, 2000.0, 24_000, 9000.0))!!
        val b = AcousticFingerprintExtractor.extractFromRecording(dualTone(1005.0, 1995.0, 24_000, 8500.0))!!
        val c = AcousticFingerprintExtractor.extractFromRecording(dualTone(220.0, 310.0, 24_000, 9000.0))!!

        val ok = AcousticFingerprintExtractor.mergeSamples(a, b)
        val bad = AcousticFingerprintExtractor.mergeSamples(a, c)

        assertTrue(ok is AcousticFingerprintExtractor.MergeResult.Success)
        assertTrue(bad is AcousticFingerprintExtractor.MergeResult.Inconsistent)
    }

    @Test
    fun matchCustomSoundRespectsEnabledFlagAndSensitivity() {
        val chime = AcousticFingerprintExtractor.extractFromRecording(dualTone(950.0, 1900.0, 24_000, 9000.0))!!
        val merged = AcousticFingerprintExtractor.mergeSamples(chime, chime) as AcousticFingerprintExtractor.MergeResult.Success
        val profile = CustomSoundProfile(
            id = "intercom-1",
            name = "Intercom",
            urgency = AlertUrgency.ATTENTION,
            fingerprint = merged.fingerprint,
            minRmsDb = merged.minRmsDb,
            matchThreshold = 0.84f,
            enabled = true
        )

        val match = AcousticFingerprintExtractor.matchCustomSound(chime, listOf(profile), sensitivity = 0.5f)
        assertNotNull(match)
        assertEquals("intercom-1", match?.profile?.id)

        val disabledMatch = AcousticFingerprintExtractor.matchCustomSound(
            chime,
            listOf(profile.copy(enabled = false)),
            sensitivity = 0.9f
        )
        assertNull(disabledMatch)
    }

    private fun dualTone(f1: Double, f2: Double, length: Int, amp: Double): ShortArray {
        return ShortArray(length) { i ->
            val t = i / AcousticFingerprintExtractor.SAMPLE_RATE_HZ.toDouble()
            val v = amp * (0.55 * sin(2.0 * PI * f1 * t) + 0.45 * sin(2.0 * PI * f2 * t))
            v.toInt().coerceIn(-32767, 32767).toShort()
        }
    }
}
