package com.churchsoundai.app.runtime

import com.churchsoundai.app.audio.AudioAnalysisFrame
import com.churchsoundai.app.audio.LogSpectrumBand
import com.churchsoundai.app.audio.CoverageStimulusPattern
import kotlin.math.pow
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpectrumAccumulatorTest {
    @Test
    fun averagesSignalPowerInsteadOfAveragingDecibels() {
        val accumulator = SpectrumAccumulator()
        accumulator.add(frame(-20f))
        accumulator.add(frame(-100f))

        val snapshot = requireNotNull(accumulator.snapshot())

        // 10*log10((10^-2 + 10^-10)/2) = approximately -23.0103 dBFS.
        assertEquals(-23.0103, snapshot.averageRmsDbFs, 0.001)
        assertEquals(-23.0103, snapshot.spectrum.single().levelDb, 0.001)
    }

    @Test
    fun clearRemovesPreviousCaptureCompletely() {
        val accumulator = SpectrumAccumulator()
        accumulator.add(frame(-12f))
        accumulator.clear()

        assertEquals(null, accumulator.snapshot())
    }

    @Test
    fun calibrationRequiresARealWindowAndRejectsSilenceAndClipping() {
        val valid = SpectrumAccumulator()
        repeat(20) { index -> valid.add(frame(-40f, index * 100_000_000L, peakDbFs = -12f)) }
        assertNull(requireNotNull(valid.snapshot()).calibrationRejectionReason())

        val instant = SpectrumAccumulator().also { it.add(frame(-40f, 1L, peakDbFs = -12f)) }
        assertTrue(requireNotNull(instant.snapshot()).calibrationRejectionReason()!!.contains("1,5 segundo"))

        val silent = SpectrumAccumulator()
        repeat(20) { index -> silent.add(frame(-120f, index * 100_000_000L, peakDbFs = -120f)) }
        assertTrue(requireNotNull(silent.snapshot()).calibrationRejectionReason()!!.contains("sinal útil"))

        val clipped = SpectrumAccumulator()
        repeat(20) { index -> clipped.add(frame(-10f, index * 100_000_000L, peakDbFs = 0f)) }
        assertTrue(requireNotNull(clipped.snapshot()).calibrationRejectionReason()!!.contains("clipping"))

        // Retrying starts from a clean accumulator; a prior clipped frame must not poison
        // every subsequent attempt in the same ViewModel session.
        clipped.clear()
        repeat(20) { index -> clipped.add(frame(-40f, index * 100_000_000L, peakDbFs = -12f)) }
        assertNull(requireNotNull(clipped.snapshot()).calibrationRejectionReason())
    }

    @Test
    fun codedCoverageStimulusRequiresTheDeterministicTemporalPattern() {
        val startedAt = 1_000_000_000L
        val coded = SpectrumAccumulator()
        repeat(100) { index ->
            val capturedAt = startedAt + index * 85_000_000L
            val level = if (CoverageStimulusPattern.isOnAtElapsedNanos(capturedAt - startedAt)) -28.5f else -30f
            coded.add(frame(level, capturedAt, peakDbFs = -12f))
        }
        val accepted = requireNotNull(coded.snapshot()).codedStimulusEvidence(startedAt)
        assertTrue(accepted.correlation >= .55)
        assertTrue(accepted.onOffDeltaDb >= .7)

        val unrelatedSources = listOf<(Int) -> Float>(
            // Unmodulated independent pink/white noise with normal frame-to-frame jitter.
            { index -> -30f + ((index * 37) % 11) * .035f },
            // Broadband music-like slow dynamics, not synchronized to the app code.
            { index -> (-30.0 + 2.2 * sin(index * .19)).toFloat() },
        )
        unrelatedSources.forEach { source ->
            val unrelated = SpectrumAccumulator()
            repeat(100) { index ->
                unrelated.add(frame(source(index), startedAt + index * 85_000_000L, peakDbFs = -12f))
            }
            val rejected = requireNotNull(unrelated.snapshot()).codedStimulusEvidence(startedAt)
            assertTrue(rejected.correlation < .55 || rejected.onOffDeltaDb < .7)
        }
    }

    private fun frame(
        levelDbFs: Float,
        capturedAtNanos: Long = 1L,
        peakDbFs: Float = levelDbFs,
    ): AudioAnalysisFrame {
        val amplitude = 10.0.pow(levelDbFs / 20.0).toFloat()
        return AudioAnalysisFrame(
            capturedAtNanos = capturedAtNanos,
            sampleRateHz = 48_000,
            fftSize = 4_096,
            rms = amplitude,
            rmsDbFs = levelDbFs,
            peakDbFs = peakDbFs,
            dominantFrequencyHz = 1_000f,
            dominantLevelDbFs = levelDbFs,
            spectrum = listOf(LogSpectrumBand(1_000f, levelDbFs)),
        )
    }
}
