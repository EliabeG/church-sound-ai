package com.churchsoundai.app.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoverageMapCalculatorTest {
    @Test
    fun `partial data never produces a heatmap`() {
        val result = CoverageMapCalculator.assess(listOf(measurement(MeasurementPosition.CENTER_FRONT, -30.0)))
        assertFalse(result.valid)
        assertNull(CoverageMapCalculator.estimate(result, .5, .5))
    }

    @Test
    fun `valid session uses median and preserves exact measured values`() {
        val levels = listOf(-35.0, -32.0, -31.0, -30.0, -29.0, -28.0, -20.0)
        val result = CoverageMapCalculator.assess(MeasurementPosition.entries.mapIndexed { index, position ->
            measurement(position, levels[index])
        })
        assertTrue(result.reason, result.valid)
        assertEquals(-30.0, result.referenceDbfs!!, .0001)
        val front = result.points.first { it.position == MeasurementPosition.CENTER_FRONT }
        val estimate = CoverageMapCalculator.estimate(result, front.x, front.y)!!
        assertEquals(-5.0, estimate.deviationDb, .0001)
        assertEquals(1.0, estimate.confidence, .0001)
    }

    @Test
    fun `estimate is masked outside measured convex hull`() {
        val result = CoverageMapCalculator.assess(MeasurementPosition.entries.map { measurement(it, -30.0) })
        assertTrue(result.valid)
        assertNull(CoverageMapCalculator.estimate(result, .02, .02))
        assertTrue(CoverageMapCalculator.estimate(result, .5, .5) != null)
    }

    @Test
    fun `clipping instability and mixed sessions are rejected`() {
        val clipping = MeasurementPosition.entries.map { measurement(it, -30.0, peak = if (it.index == 3) -.2 else -6.0) }
        assertFalse(CoverageMapCalculator.assess(clipping).valid)
        val unstable = MeasurementPosition.entries.map { measurement(it, -30.0, stability = if (it.index == 4) 3.1 else 1.0) }
        assertFalse(CoverageMapCalculator.assess(unstable).valid)
        val mixed = MeasurementPosition.entries.map { measurement(it, -30.0, session = if (it.index == 7) "other" else "session") }
        assertFalse(CoverageMapCalculator.assess(mixed).valid)
    }

    @Test
    fun `muted output low pink match and changed input pipeline are rejected`() {
        val lowMargin = MeasurementPosition.entries.map { measurement(it, -30.0).copy(signalToBaselineDb = 5.9) }
        assertFalse(CoverageMapCalculator.assess(lowMargin).valid)
        val wrongSpectrum = MeasurementPosition.entries.map { measurement(it, -30.0).copy(pinkNoiseMatchScore = .64) }
        assertFalse(CoverageMapCalculator.assess(wrongSpectrum).valid)
        val changedSource = MeasurementPosition.entries.map {
            measurement(it, -30.0).copy(audioSourceName = if (it.index == 7) "MIC" else "UNPROCESSED")
        }
        assertFalse(CoverageMapCalculator.assess(changedSource).valid)
        val changedOutput = MeasurementPosition.entries.map {
            measurement(it, -30.0).copy(systemVolumePercent = if (it.index == 7) 40 else 50)
        }
        assertFalse(CoverageMapCalculator.assess(changedOutput).valid)
    }

    @Test
    fun `legacy measurements cannot claim valid coverage`() {
        val legacy = MeasurementPosition.entries.map { position ->
            measurement(position, -30.0).copy(coverageSessionId = null, frameCount = null)
        }
        assertFalse(CoverageMapCalculator.assess(legacy).valid)
    }

    @Test
    fun `processed capture cannot produce quantitative coverage`() {
        val processed = MeasurementPosition.entries.map {
            measurement(it, -30.0).copy(
                unprocessedCapture = false,
                audioSourceName = "MIC",
                activePreprocessing = listOf("AutomaticGainControl"),
            )
        }
        val result = CoverageMapCalculator.assess(processed)
        assertFalse(result.valid)
        assertTrue(result.reason.contains("processada", ignoreCase = true))
    }

    private fun measurement(
        position: MeasurementPosition,
        level: Double,
        peak: Double = -6.0,
        stability: Double = 1.0,
        session: String = "session",
    ) = AcousticMeasurement(
        id = "measurement-${position.index}",
        position = position,
        microphoneDeviceId = "android-internal-microphone",
        calibrationId = null,
        measuredAtEpochMillis = 1_000L + position.index,
        durationMillis = 8_500L,
        inputLevelDbfs = level,
        spectrum = listOf(SpectrumBin(1_000.0, level)),
        coverageSessionId = session,
        testSignal = CoverageMapCalculator.REQUIRED_SIGNAL,
        testSignalLevelDbfs = CoverageMapCalculator.REQUIRED_SIGNAL_LEVEL_DBFS,
        normalizedX = position.normalizedX,
        normalizedY = position.normalizedY,
        captureSessionId = position.index.toLong(),
        actualInputDeviceId = 1,
        actualInputDeviceType = 15,
        inputDeviceName = "Built-in mic",
        audioSourceName = "UNPROCESSED",
        unprocessedCapture = true,
        sampleRateHz = 48_000,
        frameCount = 90,
        maximumPeakDbfs = peak,
        minimumRmsDbfs = level - stability / 2,
        maximumRmsDbfs = level + stability / 2,
        stabilityDb = stability,
        baselineLevelDbfs = level - 10.0,
        signalToBaselineDb = 10.0,
        pinkNoiseMatchScore = .9,
        stimulusCorrelationScore = .85,
        stimulusModulationDeltaDb = 1.2,
        outputDeviceId = 2,
        outputDeviceType = 3,
        outputDeviceName = "Wired output",
        systemVolumePercent = 50,
    )
}
