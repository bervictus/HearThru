package com.bervictus.hearthru

import com.bervictus.hearthru.audio.AudioDspProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

class AudioDspProcessorTest {

    @Test
    fun silenceStaysAtFloorDbAndZeroNormalized() {
        val dsp = AudioDspProcessor()
        val samples = ShortArray(576) { 0 }

        val (db, normalized) = dsp.processInPlace(samples, samples.size, 1.5f)

        assertEquals(AudioDspProcessor.SILENCE_DB, db, 0.001f)
        assertEquals(0f, normalized, 0.001f)
        assertTrue(samples.all { it == 0.toShort() })
    }

    @Test
    fun softLimiterClampsExtremePeaksWithoutOverflow() {
        val dsp = AudioDspProcessor()
        val samples = ShortArray(576) { idx ->
            if (idx % 2 == 0) Short.MAX_VALUE else (-Short.MAX_VALUE).toShort()
        }

        val (db, normalized) = dsp.processInPlace(samples, samples.size, 2.0f)

        assertTrue(samples.all { it.toInt() in -32767..32767 })
        assertTrue(db in -60f..0f)
        assertTrue(normalized in 0f..1f)
    }

    @Test
    fun gainMonotonicallyIncreasesRmsForModerateTone() {
        val baseTone = ShortArray(1024) { i ->
            (3000.0 * sin(2.0 * PI * 1000.0 * i / 48000.0)).toInt().toShort()
        }

        val s10 = baseTone.copyOf()
        val s15 = baseTone.copyOf()
        val s20 = baseTone.copyOf()

        val (db10, _) = AudioDspProcessor().processInPlace(s10, s10.size, 1.0f)
        val (db15, _) = AudioDspProcessor().processInPlace(s15, s15.size, 1.5f)
        val (db20, _) = AudioDspProcessor().processInPlace(s20, s20.size, 2.0f)

        val rms10 = rmsOf(s10)
        val rms15 = rmsOf(s15)
        val rms20 = rmsOf(s20)

        assertTrue("Expected rms 1.0x ($rms10) < 1.5x ($rms15)", rms10 < rms15)
        assertTrue("Expected rms 1.5x ($rms15) < 2.0x ($rms20)", rms15 < rms20)
        assertTrue("Expected db 1.0x ($db10) < 1.5x ($db15)", db10 < db15)
        assertTrue("Expected db 1.5x ($db15) < 2.0x ($db20)", db15 < db20)
    }

    private fun rmsOf(samples: ShortArray): Double {
        var sum = 0.0
        for (s in samples) {
            val v = s.toDouble()
            sum += v * v
        }
        return sqrt(sum / samples.size)
    }
}
