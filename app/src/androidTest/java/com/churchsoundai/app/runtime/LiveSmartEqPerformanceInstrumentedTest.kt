package com.churchsoundai.app.runtime

import com.churchsoundai.app.audio.AudioAnalysisFrame
import com.churchsoundai.app.audio.CoverageStimulusPattern
import com.churchsoundai.app.audio.LogSpectrumBand
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4

@RunWith(AndroidJUnit4::class)
class LiveSmartEqPerformanceInstrumentedTest {
    @Test fun continuousWindowAnalysisIsReadyAndStaysInsideBackgroundBudget() {
        val frames = frames()
        val evidence = LiveSmartEqEvidence(
            nowNanos = frames.last().capturedAtNanos,
            analyzerSessionId = 7L,
            stimulusStartedAtNanos = 0L,
            codedPinkNoise = true,
            externalOutput = true,
            unprocessedInput = true,
            activePreprocessing = emptyList(),
            baselineRmsDbFs = -42.0,
        )
        repeat(3) { LiveSmartEqAdvisor.analyze(frames, evidence) }
        val durations = List(30) {
            val started = System.nanoTime()
            val result = LiveSmartEqAdvisor.analyze(frames, evidence)
            assertEquals(LiveSmartEqStatus.READY, result.status)
            (System.nanoTime() - started) / 1_000_000.0
        }.sorted()
        val p95 = durations[(durations.size * .95).toInt().coerceAtMost(durations.lastIndex)]
        println("LIVE_EQ_PERF_P95_MS=$p95")
        // Production publishes every 250 ms. The worst-case 240-frame reference window
        // must leave at least 100 ms for rendering, capture and scheduler jitter.
        assertTrue("Live EQ p95 ${p95}ms exceeded 150ms real-time budget", p95 < 150.0)
    }

    private fun frames(): List<AudioAnalysisFrame> = List(240) { index ->
        val capturedAt = index * 60_000_000L
        val frequencies = List(96) { band -> 20.0 * exp(ln(1_000.0) * band / 95.0) }
        AudioAnalysisFrame(
            capturedAtNanos = capturedAt,
            sampleRateHz = 48_000,
            fftSize = 4_096,
            rms = .03f,
            rmsDbFs = if (CoverageStimulusPattern.isOnAtElapsedNanos(capturedAt)) -30f else -31.5f,
            peakDbFs = -8f,
            dominantFrequencyHz = 400f,
            dominantLevelDbFs = -20f,
            spectrum = frequencies.map { frequency ->
                val bump = if (frequency in 330.0..490.0) 6.0 else 0.0
                LogSpectrumBand(frequency.toFloat(), (-45.0 - 3.01029995664 * log2(frequency / 1_000.0) + bump).toFloat())
            },
        )
    }
}
