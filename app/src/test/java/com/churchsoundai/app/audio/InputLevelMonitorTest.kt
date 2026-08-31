package com.churchsoundai.app.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InputLevelMonitorTest {
    @Test
    fun historyUsesOnlyRealFiniteFramesAndIsBounded() {
        val monitor = InputLevelMonitor(minimumSampleIntervalNanos = 100L, maximumSamples = 3)
        repeat(5) { index -> monitor.update(7L, frame(index * 100L, -30f + index, -20f + index)) }
        monitor.update(7L, frame(600L, Float.NaN, -10f))

        val state = monitor.snapshot(7L)
        assertEquals(3, state.samples.size)
        assertEquals(listOf(2L, 3L, 4L), state.samples.map { it.capturedAtNanos / 100L })
        assertTrue(state.samples.all { it.rmsDbFs.isFinite() && it.peakDbFs.isFinite() })
    }

    @Test
    fun cadenceRejectsDuplicateOrTooFastFrames() {
        val monitor = InputLevelMonitor(minimumSampleIntervalNanos = 100L)
        monitor.update(1L, frame(1_000L, -30f, -20f))
        monitor.update(1L, frame(1_050L, -10f, -5f))
        assertEquals(1, monitor.snapshot().samples.size)
        assertEquals(-30f, monitor.snapshot().latest!!.rmsDbFs)
    }

    @Test
    fun sessionChangeCannotMixSamplesAndRejectsRegressingTime() {
        val monitor = InputLevelMonitor(minimumSampleIntervalNanos = 0L)
        monitor.update(1L, frame(1_000L, -30f, -20f))
        monitor.update(2L, frame(500L, -25f, -15f))
        monitor.update(2L, frame(499L, -10f, -5f))
        val state = monitor.snapshot(2L)
        assertEquals(1, state.samples.size)
        assertEquals(2L, state.latest!!.sessionId)
        assertEquals(-25f, state.latest!!.rmsDbFs)
    }

    @Test
    fun missingOrInvalidBandsNeverBecomeInventedSilence() {
        val monitor = InputLevelMonitor(minimumSampleIntervalNanos = 0L)
        monitor.update(1L, frame(1L, -30f, -20f).copy(inputBandRmsDbFs = null))
        monitor.update(1L, frame(2L, -30f, -20f).copy(inputBandRmsDbFs = InputLevelBands(Float.NaN, -30f, -40f)))
        assertTrue(monitor.snapshot(1L).samples.isEmpty())
    }

    private fun frame(at: Long, rms: Float, peak: Float) = AudioAnalysisFrame(
        capturedAtNanos = at, sampleRateHz = 48_000, fftSize = 4_096,
        rms = .1f, rmsDbFs = rms, peakDbFs = peak,
        dominantFrequencyHz = null, dominantLevelDbFs = -120f, spectrum = emptyList(),
        inputBandRmsDbFs = InputLevelBands(-40f, -35f, -45f),
    )
}
