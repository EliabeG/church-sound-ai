package com.churchsoundai.app.audio

import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FftProcessorTest {
    private val config = AudioAnalysisConfig(
        fftSize = 4_096,
        logarithmicBandCount = 96,
        minimumSpectrumFrequencyHz = 20f,
        maximumSpectrumFrequencyHz = 20_000f,
    )

    @Test
    fun sineReportsRealRmsAndDominantFrequencyInsideConfiguredRange() {
        val samples = FloatArray(config.fftSize) { index ->
            (0.5 * sin(2.0 * PI * 1_000.0 * index / CHURCH_AUDIO_SAMPLE_RATE_HZ)).toFloat()
        }

        val frame = FftProcessor(config).analyze(samples, capturedAtNanos = 1L)

        assertEquals(-9.03f, frame.rmsDbFs, 0.15f)
        val dominantFrequencyHz = requireNotNull(frame.dominantFrequencyHz)
        assertEquals(1_000f, dominantFrequencyHz, 8f)
        assertTrue(dominantFrequencyHz in 20f..20_000f)
        assertEquals(96, frame.spectrum.size)
        assertEquals(20f, frame.spectrum.first().lowerFrequencyHz, .01f)
        assertEquals(20_000f, frame.spectrum.last().upperFrequencyHz, 1f)
        assertEquals(0, frame.clippedSampleCount)
    }

    @Test
    fun silenceAndDigitalRailsHaveDeterministicPeakAndClippingEvidence() {
        val silence = FftProcessor(config).analyze(FloatArray(config.fftSize), 10L)
        assertEquals(-120f, silence.rmsDbFs, 0f)
        assertEquals(-120f, silence.peakDbFs, 0f)
        assertEquals(0, silence.clippedSampleCount)

        val rails = FloatArray(config.fftSize) { if (it % 2 == 0) 1f else -1f }
        val fullScale = FftProcessor(config).analyze(rails, 11L)
        assertEquals(0f, fullScale.rmsDbFs, .001f)
        assertEquals(0f, fullScale.peakDbFs, .001f)
        assertEquals(config.fftSize, fullScale.clippedSampleCount)
    }

    @Test
    fun impulseDoesNotCreateArtificialNotchesInBandsNarrowerThanFftBins() {
        val samples = FloatArray(config.fftSize)
        samples[config.fftSize / 2] = 1f

        val frame = FftProcessor(config).analyze(samples, capturedAtNanos = 2L)
        val levels = frame.spectrum.map(LogSpectrumBand::levelDbFs)

        assertTrue("all logarithmic bands must represent resolved FFT energy", levels.min() > -80f)
        assertTrue("a flat impulse spectrum must remain flat", levels.max() - levels.min() < 0.2f)
        frame.dominantFrequencyHz?.let { assertTrue(it in 20f..20_000f) }
    }

    @Test
    fun configuredSpectrumNeverReadsBinsBelowItsMinimumFrequency() {
        val firstBinFrequency = CHURCH_AUDIO_SAMPLE_RATE_HZ.toDouble() / config.fftSize
        val samples = FloatArray(config.fftSize) { index ->
            (0.5 * sin(2.0 * PI * firstBinFrequency * index / CHURCH_AUDIO_SAMPLE_RATE_HZ)).toFloat()
        }

        val frame = FftProcessor(config).analyze(samples, capturedAtNanos = 3L)

        // 20 Hz is below FFT bin 2 (23.4375 Hz). The first displayed bands must use
        // the first in-range bin, never interpolate energy from bin 1 (11.71875 Hz).
        assertTrue(frame.spectrum.first().levelDbFs < -11f)
    }

    @Test
    fun routeChangeIsRejectedInsteadOfSilentlyAcceptingAnotherMicrophone() {
        assertEquals(null, routingFailure(expectedRouteId = 7, routedRouteId = 7))
        val disconnected = requireNotNull(routingFailure(expectedRouteId = 7, routedRouteId = 9))
        assertEquals(AudioBackendErrorCode.DEVICE_DISCONNECTED, disconnected.code)
        assertTrue(disconnected.userMessage.contains("mudou durante a captura"))
        assertEquals(
            AudioBackendErrorCode.DEVICE_DISCONNECTED,
            requireNotNull(routingFailure(expectedRouteId = 7, routedRouteId = null)).code,
        )
    }

    @Test
    fun broadBandMetersIntegrateTonePowerIntoTheCorrectRange() {
        listOf(
            100.0 to { frame: AudioAnalysisFrame -> requireNotNull(frame.inputBandRmsDbFs).bassDbFs },
            1_000.0 to { frame: AudioAnalysisFrame -> requireNotNull(frame.inputBandRmsDbFs).midDbFs },
            5_000.0 to { frame: AudioAnalysisFrame -> requireNotNull(frame.inputBandRmsDbFs).trebleDbFs },
        ).forEach { (frequency, level) ->
            val samples = FloatArray(config.fftSize) { index ->
                (0.5 * sin(2.0 * PI * frequency * index / CHURCH_AUDIO_SAMPLE_RATE_HZ)).toFloat()
            }
            val frame = FftProcessor(config).analyze(samples, capturedAtNanos = frequency.toLong())
            assertEquals("$frequency Hz band RMS", frame.rmsDbFs, level(frame), .35f)
        }
    }
}
