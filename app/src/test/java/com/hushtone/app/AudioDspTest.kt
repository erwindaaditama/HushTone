package com.hushtone.app

import com.hushtone.app.dsp.AudioDspEngine
import com.hushtone.app.dsp.BiquadFilter
import com.hushtone.app.dsp.NoiseGeneratorEngine
import com.hushtone.app.model.NoiseType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class AudioDspTest {

    @Test
    fun peakingBiquad_boostsCenterFrequencyAndRemainsStableAtExtremes() {
        val sr = AudioDspEngine.SAMPLE_RATE.toDouble()
        val filter = BiquadFilter()

        // +6 dB peak at 1000 Hz
        filter.configurePeaking(sampleRate = sr, freqHz = 1000.0, q = 1.414, gainDb = 6.0)
        val responseAt1k = filter.magnitudeResponseDb(1000.0, sr)
        assertEquals(6.0, responseAt1k, 0.15)

        // Low-frequency stability at 31 Hz (+12 dB)
        filter.configurePeaking(sampleRate = sr, freqHz = 31.0, q = 1.414, gainDb = 12.0)
        var peakOutput = 0.0
        for (i in 0 until 8192) {
            val out = filter.processSample(if (i == 0) 1.0 else 0.0)
            assertTrue("Filter output became non-finite at sample $i", out.isFinite())
            if (abs(out) > peakOutput) peakOutput = abs(out)
        }
        assertTrue(peakOutput < 5.0)

        // High-frequency stability at 20 kHz (+12 dB)
        filter.resetState()
        filter.configurePeaking(sampleRate = sr, freqHz = 20000.0, q = 1.414, gainDb = 12.0)
        val responseAt20k = filter.magnitudeResponseDb(20000.0, sr)
        assertEquals(12.0, responseAt20k, 0.25)
    }

    @Test
    fun lowCutAndHighCut_attenuateOutOfBandFrequencies() {
        val sr = AudioDspEngine.SAMPLE_RATE.toDouble()

        val lowCut = BiquadFilter().apply {
            configureHighPass(sampleRate = sr, freqHz = 200.0, q = 0.707)
        }
        assertTrue(lowCut.magnitudeResponseDb(40.0, sr) < -20.0)
        assertEquals(0.0, lowCut.magnitudeResponseDb(2000.0, sr), 0.2)

        val highCut = BiquadFilter().apply {
            configureLowPass(sampleRate = sr, freqHz = 4000.0, q = 0.707)
        }
        assertEquals(0.0, highCut.magnitudeResponseDb(200.0, sr), 0.2)
        assertTrue(highCut.magnitudeResponseDb(16000.0, sr) < -20.0)
    }

    @Test
    fun noiseGenerators_produceFiniteBoundedSamplesAndMatchedRms() {
        val engine = NoiseGeneratorEngine()
        val rmsByType = mutableMapOf<NoiseType, Double>()
        for (type in NoiseType.entries) {
            engine.reset()
            var sumSq = 0.0
            val count = 120_000
            for (i in 0 until count) {
                val sample = engine.nextSample(type)
                assertTrue("Sample is not finite for $type", sample.isFinite())
                assertTrue("Sample out of bounds for $type: $sample", abs(sample) < 2.0)
                sumSq += sample * sample
            }
            val rms = kotlin.math.sqrt(sumSq / count)
            assertTrue("RMS too quiet or silent for $type: $rms", rms > 0.02)
            rmsByType[type] = rms
        }

        val whiteRms = rmsByType.getValue(NoiseType.WHITE)
        val pinkRms = rmsByType.getValue(NoiseType.PINK)
        val brownRms = rmsByType.getValue(NoiseType.BROWN)
        assertEquals("Pink RMS ($pinkRms) should match White RMS ($whiteRms)", whiteRms, pinkRms, whiteRms * 0.12)
        assertTrue(
            "Brown RMS ($brownRms) should be perceptually boosted above White RMS ($whiteRms) with safe headroom",
            brownRms > whiteRms * 1.45 && brownRms < 0.35
        )
    }

    @Test
    fun timerFadeCurve_isSmoothAtEntryBalancedAtMidpointAndSilentAtZero() {
        assertEquals(1.0, AudioDspEngine.computeTimerFadeGain(12_000.0), 1e-6)
        assertEquals(1.0, AudioDspEngine.computeTimerFadeGain(10_000.0), 1e-6)

        // Zero-slope entry: after 1 second (9s remaining), gain stays gently above 0.95 (no abrupt drop)
        val at9s = AudioDspEngine.computeTimerFadeGain(9_000.0)
        assertTrue("Expected gentle entry at 9s, got $at9s", at9s > 0.95 && at9s < 1.0)

        // Smooth perceptual midpoint at 5s: cos^3(pi/4) ~ 0.35355
        val at5s = AudioDspEngine.computeTimerFadeGain(5_000.0)
        assertEquals(0.35355, at5s, 0.002)

        // Deep quiet taper at 1s and exact silence at 0s
        val at1s = AudioDspEngine.computeTimerFadeGain(1_000.0)
        assertTrue("Expected deep quiet taper at 1s, got $at1s", at1s > 0.0 && at1s < 0.01)
        assertEquals(0.0, AudioDspEngine.computeTimerFadeGain(0.0), 1e-9)
    }

    @Test
    fun volumeRampCurve_fadesSmoothlyForMuteUnmuteAndBarTap() {
        // Mute ramp: 0.75 -> 0.0 over normalized progress 0..1
        assertEquals(0.75, AudioDspEngine.computeVolumeRampGain(0.75, 0.0, 0.0), 1e-9)
        assertEquals(0.375, AudioDspEngine.computeVolumeRampGain(0.75, 0.0, 0.5), 1e-9)
        assertEquals(0.0, AudioDspEngine.computeVolumeRampGain(0.75, 0.0, 1.0), 1e-9)

        // Gentle zero-slope start (no abrupt drop in first 10%)
        val after10Percent = AudioDspEngine.computeVolumeRampGain(0.75, 0.0, 0.1)
        assertTrue("Expected gentle mute start near 0.75, got $after10Percent", after10Percent > 0.72)

        // Unmute ramp: 0.0 -> 0.80
        assertEquals(0.0, AudioDspEngine.computeVolumeRampGain(0.0, 0.80, 0.0), 1e-9)
        assertEquals(0.40, AudioDspEngine.computeVolumeRampGain(0.0, 0.80, 0.5), 1e-9)
        assertEquals(0.80, AudioDspEngine.computeVolumeRampGain(0.0, 0.80, 1.0), 1e-9)
    }
}
