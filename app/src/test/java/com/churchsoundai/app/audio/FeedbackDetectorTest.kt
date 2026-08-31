package com.churchsoundai.app.audio

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedbackDetectorTest {
    @Test
    fun persistentNarrowToneConfirmsWithinFourFrames() {
        val detector = FeedbackDetector()
        var state = FeedbackDetectionState()
        repeat(4) { index -> state = detector.update(frame(index, 2_470f)) }

        assertTrue(state.detected)
        assertEquals(2_470f, requireNotNull(state.frequencyHz), 25f)
        assertTrue(state.confidencePercent >= 70)
        assertTrue(state.prominenceDb!! >= FeedbackDetector.MINIMUM_PROMINENCE_DB)
    }

    @Test
    fun shortTransientAndFrequencyHoppingNeverConfirm() {
        val transient = FeedbackDetector()
        repeat(3) { index -> assertFalse(transient.update(frame(index, 1_000f)).detected) }

        val hopping = FeedbackDetector()
        val frequencies = listOf(250f, 630f, 1_000f, 2_470f, 5_000f, 12_000f)
        frequencies.forEachIndexed { index, frequency ->
            assertFalse(hopping.update(frame(index, frequency)).detected)
        }

        val alternating = FeedbackDetector()
        repeat(12) { index ->
            val frequency = if (index % 2 == 0) 1_000f else 2_000f
            assertFalse(alternating.update(frame(index, frequency)).detected)
        }

        val lowFrequencyAlternating = FeedbackDetector()
        repeat(12) { index ->
            val frequency = if (index % 2 == 0) 80f else 92f
            assertFalse(lowFrequencyAlternating.update(frame(index, frequency)).detected)
        }

        val intermittent = FeedbackDetector()
        repeat(12) { index ->
            val state = if (index % 2 == 0) {
                intermittent.update(frame(index, 1_000f))
            } else {
                intermittent.update(frame(index, 1_000f, peakBandDb = -70f, backgroundDb = -70f))
            }
            assertFalse(state.detected)
        }
    }

    @Test
    fun broadbandNoiseNeverConfirmsEvenWhenLoud() {
        val detector = FeedbackDetector()
        repeat(30) { index ->
            val state = detector.update(frame(index, 1_000f, peakBandDb = -18f, backgroundDb = -18f))
            assertFalse(state.detected)
        }
    }

    @Test
    fun releaseOccursWithinSevenHundredMilliseconds() {
        val detector = FeedbackDetector()
        repeat(4) { detector.update(frame(it, 1_000f)) }
        assertTrue(detector.update(frame(4, 1_000f)).detected)

        var state = FeedbackDetectionState()
        repeat(8) { offset ->
            state = detector.update(frame(5 + offset, 1_000f, peakBandDb = -70f, backgroundDb = -70f))
        }
        assertFalse(state.detected)
    }

    @Test
    fun duplicateAndRegressiveTimestampsCannotManufacturePersistence() {
        val detector = FeedbackDetector()
        val first = frame(1, 1_000f)
        repeat(20) { assertFalse(detector.update(first).detected) }
        assertFalse(detector.update(first.copy(capturedAtNanos = first.capturedAtNanos - 1L)).detected)
    }

    @Test
    fun realFftFramesDetectAOneKilohertzToneAndExposeClipping() {
        val processor = FftProcessor(AudioAnalysisConfig())
        val detector = FeedbackDetector()
        var state = FeedbackDetectionState()
        repeat(5) { frameIndex ->
            val samples = FloatArray(4_096) { sampleIndex ->
                (.22 * sin(2.0 * PI * 1_000.0 * sampleIndex / CHURCH_AUDIO_SAMPLE_RATE_HZ)).toFloat()
            }
            state = detector.update(processor.analyze(samples, 1_000_000_000L + frameIndex * FRAME_NANOS))
        }
        assertTrue(state.detected)
        assertEquals(1_000f, requireNotNull(state.frequencyHz), 12f)

        val clipped = frame(6, 1_000f).copy(peakDbFs = -.1f)
        assertTrue(detector.update(clipped).clipping)
        assertNotNull(state.levelDbFs)
    }

    @Test
    fun clippingClearsEvidenceAndRequiresFreshCleanAttack() {
        val detector = FeedbackDetector()
        repeat(3) { assertFalse(detector.update(frame(it, 1_000f)).detected) }

        val clipped = detector.update(frame(3, 1_000f).copy(peakDbFs = -.1f))
        assertTrue(clipped.clipping)
        assertFalse(clipped.detected)
        assertEquals(null, clipped.frequencyHz)

        repeat(3) { offset ->
            assertFalse(detector.update(frame(4 + offset, 1_000f)).detected)
        }
        assertTrue(detector.update(frame(7, 1_000f)).detected)
    }

    @Test
    fun sustainedFrequencyChangeCreatesANewDetectionEdge() {
        val detector = FeedbackDetector()
        repeat(4) { detector.update(frame(it, 1_000f)) }
        assertTrue(detector.update(frame(4, 1_000f)).detected)

        repeat(3) { offset ->
            assertFalse(detector.update(frame(5 + offset, 2_000f)).detected)
        }
        val secondEpisode = detector.update(frame(8, 2_000f))
        assertTrue(secondEpisode.detected)
        assertEquals(2_000f, requireNotNull(secondEpisode.frequencyHz), 25f)
    }

    @Test
    fun frequencyChangeAfterSilentGapStillCreatesANewEdge() {
        val detector = FeedbackDetector()
        repeat(4) { detector.update(frame(it, 1_000f)) }
        assertTrue(detector.update(frame(4, 1_000f)).detected)
        assertTrue(detector.update(frame(5, 1_000f, peakBandDb = -70f, backgroundDb = -70f)).detected)

        repeat(3) { offset -> assertFalse(detector.update(frame(6 + offset, 2_000f)).detected) }
        assertTrue(detector.update(frame(9, 2_000f)).detected)
    }

    @Test
    fun sparseBeepsCannotKeepAConfirmedEpisodeAlive() {
        val detector = FeedbackDetector()
        repeat(4) { detector.update(frame(it, 1_000f)) }
        assertTrue(detector.update(frame(4, 1_000f)).detected)

        var state = FeedbackDetectionState()
        repeat(36) { offset ->
            val index = 5 + offset
            state = if (offset % 6 == 0) {
                detector.update(frame(index, 1_000f))
            } else {
                detector.update(frame(index, 1_000f, peakBandDb = -70f, backgroundDb = -70f))
            }
        }
        assertFalse(state.detected)

        val pairedBeeps = FeedbackDetector()
        repeat(4) { pairedBeeps.update(frame(it, 1_000f)) }
        repeat(36) { offset ->
            val index = 4 + offset
            val inPair = offset % 6 < 2
            state = pairedBeeps.update(
                if (inPair) frame(index, 1_000f)
                else frame(index, 1_000f, peakBandDb = -70f, backgroundDb = -70f),
            )
        }
        assertFalse(state.detected)
    }

    private fun frame(
        index: Int,
        frequencyHz: Float,
        peakBandDb: Float = -12f,
        backgroundDb: Float = -65f,
    ): AudioAnalysisFrame {
        val spectrum = logarithmicSpectrum { center ->
            if (center / frequencyHz in .94f..1.06f) peakBandDb else backgroundDb
        }
        return AudioAnalysisFrame(
            capturedAtNanos = 1_000_000_000L + index * FRAME_NANOS,
            sampleRateHz = CHURCH_AUDIO_SAMPLE_RATE_HZ,
            fftSize = 4_096,
            rms = .1f,
            rmsDbFs = -20f,
            peakDbFs = -8f,
            dominantFrequencyHz = frequencyHz,
            dominantLevelDbFs = peakBandDb,
            spectrum = spectrum,
        )
    }

    private fun logarithmicSpectrum(level: (Float) -> Float): List<LogSpectrumBand> {
        val minimum = 20.0
        val maximum = 20_000.0
        val ratio = maximum / minimum
        return List(96) { index ->
            val low = minimum * exp(ln(ratio) * index / 96.0)
            val high = minimum * exp(ln(ratio) * (index + 1) / 96.0)
            val center = kotlin.math.sqrt(low * high).toFloat()
            LogSpectrumBand(center, level(center), low.toFloat(), high.toFloat())
        }
    }

    private companion object {
        const val FRAME_NANOS = 85_333_333L
    }
}
