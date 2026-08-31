package com.churchsoundai.app.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GainStagingEvaluatorTest {
    private val start = 1_000_000_000L

    @Test
    fun emptyAndShortWindowsNeverBecomeReady() {
        assertEquals(
            GainStagingStatus.WAITING_FOR_SIGNAL,
            GainStagingEvaluator.evaluate(emptyList(), start, GainStagingMode.ACOUSTIC_REFERENCE).status,
        )
        val short = samples(count = 19, rms = -20f, peak = -10f)
        val result = GainStagingEvaluator.evaluate(short, short.last().capturedAtNanos, GainStagingMode.ACOUSTIC_REFERENCE)
        assertEquals(GainStagingStatus.MEASURING, result.status)
        assertFalse(result.isReady)
    }

    @Test
    fun freshStableAcousticWindowIsOnlyAReference() {
        val values = samples(count = 24, rms = -36f, peak = -20f)
        val result = GainStagingEvaluator.evaluate(values, values.last().capturedAtNanos, GainStagingMode.ACOUSTIC_REFERENCE)

        assertEquals(GainStagingStatus.REFERENCE_READY, result.status)
        assertTrue(result.isReady)
        assertEquals(24, result.frameCount)
        assertTrue(result.durationMillis >= 1_500L)
    }

    @Test
    fun electricalWindowClassifiesLowTargetHighAndClippingByPeak() {
        fun status(rms: Float, peak: Float) = samples(24, rms, peak).let {
            GainStagingEvaluator.evaluate(it, it.last().capturedAtNanos, GainStagingMode.ELECTRICAL_INTERFACE).status
        }

        assertEquals(GainStagingStatus.TOO_LOW, status(-30f, -20f))
        assertEquals(GainStagingStatus.TARGET, status(-18f, -9f))
        assertEquals(GainStagingStatus.TOO_HIGH, status(-10f, -4f))
        assertEquals(GainStagingStatus.CLIPPING, status(-18f, -.2f))
    }

    @Test
    fun staleInvalidUnstableAndSilentDataAreRejected() {
        val stable = samples(24, -18f, -9f)
        assertEquals(
            GainStagingStatus.STALE,
            GainStagingEvaluator.evaluate(
                stable,
                stable.last().capturedAtNanos + 2_000_000_001L,
                GainStagingMode.ELECTRICAL_INTERFACE,
            ).status,
        )
        val invalid = stable.toMutableList().apply { this[4] = this[4].copy(rmsDbFs = Float.NaN) }
        assertEquals(
            GainStagingStatus.INVALID,
            GainStagingEvaluator.evaluate(invalid, stable.last().capturedAtNanos, GainStagingMode.ELECTRICAL_INTERFACE).status,
        )
        val unstable = samples(24, -18f, -9f).mapIndexed { index, value ->
            value.copy(rmsDbFs = if (index % 2 == 0) -8f else -38f)
        }
        assertEquals(
            GainStagingStatus.UNSTABLE,
            GainStagingEvaluator.evaluate(unstable, unstable.last().capturedAtNanos, GainStagingMode.ELECTRICAL_INTERFACE).status,
        )
        val silent = samples(24, -110f, -100f)
        assertEquals(
            GainStagingStatus.WAITING_FOR_SIGNAL,
            GainStagingEvaluator.evaluate(silent, silent.last().capturedAtNanos, GainStagingMode.ELECTRICAL_INTERFACE).status,
        )
    }

    @Test
    fun rmsWindowUsesPowerAverageInsteadOfArithmeticDbAverage() {
        val mixed = samples(24, -20f, -8f).mapIndexed { index, value ->
            value.copy(rmsDbFs = if (index % 2 == 0) -10f else -20f)
        }
        val result = GainStagingEvaluator.evaluate(mixed, mixed.last().capturedAtNanos, GainStagingMode.ACOUSTIC_REFERENCE)

        assertEquals(-12.60f, requireNotNull(result.averageRmsDbFs), .05f)
    }

    @Test
    fun audioFrameSlightlyNewerThanUiClockRemainsLive() {
        val values = samples(24, -36f, -20f)
        val uiClockSampledJustBeforeLatestFrame = values.last().capturedAtNanos - 1_000_000L

        val result = GainStagingEvaluator.evaluate(
            values,
            uiClockSampledJustBeforeLatestFrame,
            GainStagingMode.ACOUSTIC_REFERENCE,
        )

        assertEquals(GainStagingStatus.REFERENCE_READY, result.status)
    }

    private fun samples(count: Int, rms: Float, peak: Float): List<GainStagingSample> =
        List(count) { index ->
            GainStagingSample(
                capturedAtNanos = start + index * 100_000_000L,
                rmsDbFs = rms,
                peakDbFs = peak,
            )
        }
}
