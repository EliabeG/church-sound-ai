package com.churchsoundai.app.audio

import com.churchsoundai.app.runtime.LiveSmartEqAdvisor
import com.churchsoundai.app.runtime.LiveSmartEqEvidence
import com.churchsoundai.app.runtime.LiveSmartEqReferenceMode
import com.churchsoundai.app.runtime.LiveSmartEqStabilizer
import com.churchsoundai.app.runtime.LiveSmartEqStatus
import com.churchsoundai.app.runtime.Eq15Frequencies
import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Non-circular coverage: real seeded PCM passes through Hann, FFT and log-band averaging. */
class LiveSmartEqPinkPipelineTest {
    @Test fun seededPinkPcmTraversesTheRealFftPipelineBeforeBecomingReady() {
        listOf(7L, 19L, 43L, 67L, 101L, 149L).forEach { seed ->
            val frames = analyzedFrames(TestSignal.PinkNoise, seed)
            val result = LiveSmartEqAdvisor.analyze(frames, manualPinkEvidence(frames))
            assertEquals("seed=$seed ${result.message}", LiveSmartEqStatus.READY, result.status)
            assertTrue(result.response != null)
            assertTrue("seed=$seed ${result.priorityAdvice}", result.priorityAdvice.isEmpty())
        }
    }

    @Test fun everyEqBandToneIsRejectedAsPinkThroughTheRealFftPipeline() {
        Eq15Frequencies.values.forEachIndexed { index, frequency ->
            val frames = analyzedFrames(TestSignal.Sine(frequency.toFloat()), 71L + index)
            val result = LiveSmartEqAdvisor.analyze(frames, manualPinkEvidence(frames))
            assertEquals("$frequency Hz: ${result.message}", LiveSmartEqStatus.UNVERIFIED, result.status)
            assertTrue(result.priorityAdvice.isEmpty())
        }
    }

    @Test fun manualBroadbandDeclarationDoesNotPretendToAuthenticateTheSource() {
        val frames = analyzedFrames(TestSignal.WhiteNoise, 211L)
        val result = LiveSmartEqAdvisor.analyze(frames, manualPinkEvidence(frames))
        assertEquals(result.message, LiveSmartEqStatus.READY, result.status)
        assertTrue(result.message.contains("Fonte declarada como rosa"))
        assertTrue(!result.actionable)
        assertTrue(result.advice.none { it.gainDb > 0.0 })
    }

    @Test fun independentFlatPinkWindowsNeverPublishAFalseCorrection() {
        val stabilizer = LiveSmartEqStabilizer()
        repeat(8) { index ->
            val frames = analyzedFrames(TestSignal.PinkNoise, 300L + index)
            val raw = LiveSmartEqAdvisor.analyze(frames, manualPinkEvidence(frames))
            assertEquals("window=$index ${raw.message}", LiveSmartEqStatus.READY, raw.status)
            val stabilized = stabilizer.update(raw.copy(evidenceEndNanos = index * 1_000_000_000L))
            assertTrue("window=$index ${stabilized.priorityAdvice}", stabilized.priorityAdvice.isEmpty())
        }
    }

    private fun analyzedFrames(signal: TestSignal, seed: Long): List<AudioAnalysisFrame> {
        val renderer = RealtimeSignalGenerator.SignalRenderer(
            SignalGeneratorConfig(signal = signal, levelDbFs = -24f),
            Random(seed),
        )
        // Let the pinking filter reach steady state before measuring it.
        renderer.fill(ShortArray(48_000))
        val processor = FftProcessor(AudioAnalysisConfig())
        return List(52) { index ->
            val pcm = ShortArray(4_096)
            renderer.fill(pcm)
            // SignalRenderer deliberately emits full-scale PCM and production applies level
            // through AudioTrack volume. Model that output gain before feeding the microphone FFT.
            val samples = FloatArray(pcm.size) { sample -> pcm[sample] / 32_768f * .08f }
            processor.analyze(samples, index * 100_000_000L)
        }
    }

    private fun manualPinkEvidence(frames: List<AudioAnalysisFrame>) = LiveSmartEqEvidence(
        nowNanos = frames.last().capturedAtNanos,
        analyzerSessionId = 81L,
        stimulusStartedAtNanos = 0L,
        codedPinkNoise = false,
        externalOutput = false,
        manualExternalPinkNoise = true,
        referenceMode = LiveSmartEqReferenceMode.PINK_NOISE,
        unprocessedInput = true,
        activePreprocessing = emptyList(),
        baselineRmsDbFs = -70.0,
    )
}
