package com.bervictus.hearthru

import com.bervictus.hearthru.audio.AudioDspProcessor
import com.bervictus.hearthru.model.PassThroughMode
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

    @Test
    fun windGuardAttenuatesLowFrequencyRumbleMoreThanVoiceBand() {
        val lowRumble = sineWave(freqHz = 80.0, length = 4096, amplitude = 8000.0)
        val speechMid = sineWave(freqHz = 1200.0, length = 4096, amplitude = 8000.0)

        AudioDspProcessor().processInPlace(lowRumble, lowRumble.size, 1.0f, PassThroughMode.WIND_GUARD)
        AudioDspProcessor().processInPlace(speechMid, speechMid.size, 1.0f, PassThroughMode.WIND_GUARD)

        val lowRms = rmsOf(lowRumble.copyOfRange(2048, 4096))
        val midRms = rmsOf(speechMid.copyOfRange(2048, 4096))

        assertTrue("Expected 80 Hz rumble ($lowRms) strongly attenuated below 1.2 kHz ($midRms)", lowRms < midRms * 0.30)
    }

    @Test
    fun voiceFocusEmphasizesSpeechBandAndCutsRumbleAndHiss() {
        val lowRumble = sineWave(freqHz = 100.0, length = 4096, amplitude = 6000.0)
        val speechPresence = sineWave(freqHz = 1800.0, length = 4096, amplitude = 6000.0)
        val highHiss = sineWave(freqHz = 9000.0, length = 4096, amplitude = 6000.0)

        AudioDspProcessor().processInPlace(lowRumble, lowRumble.size, 1.0f, PassThroughMode.VOICE_FOCUS)
        AudioDspProcessor().processInPlace(speechPresence, speechPresence.size, 1.0f, PassThroughMode.VOICE_FOCUS)
        AudioDspProcessor().processInPlace(highHiss, highHiss.size, 1.0f, PassThroughMode.VOICE_FOCUS)

        val lowRms = rmsOf(lowRumble.copyOfRange(2048, 4096))
        val midRms = rmsOf(speechPresence.copyOfRange(2048, 4096))
        val highRms = rmsOf(highHiss.copyOfRange(2048, 4096))

        assertTrue("Expected 1.8 kHz presence ($midRms) > 100 Hz rumble ($lowRms)", midRms > lowRms * 4.0)
        assertTrue("Expected 1.8 kHz presence ($midRms) > 9 kHz hiss ($highRms)", midRms > highRms * 4.0)
    }

    private fun sineWave(freqHz: Double, length: Int, amplitude: Double): ShortArray {
        return ShortArray(length) { i ->
            (amplitude * sin(2.0 * PI * freqHz * i / 48000.0)).toInt().toShort()
        }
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
