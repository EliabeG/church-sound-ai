package com.churchsoundai.app.audio

import android.media.AudioDeviceInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlin.math.roundToLong
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LiveSmartEqPhysicalCaptureInstrumentedTest {
    @Test fun builtInMicrophonePublishesFreshPhysicalFramesContinuously() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val analyzer = RealtimeAudioAnalyzer(context)
        try {
            val started = analyzer.start(
                AudioAnalysisConfig(
                    fftSize = 4_096,
                    preferUnprocessedInput = true,
                    requireBuiltInMicrophone = true,
                ),
            )
            assertTrue(started.exceptionOrNull()?.message ?: "capture did not start", started.isSuccess)
            val samples = withTimeout(8_000) {
                analyzer.state
                    .filterIsInstance<AudioAnalyzerState.Running>()
                    .filter { it.frame != null }
                    .mapNotNull { running -> running.frame?.let { running.input to it } }
                    .take(30)
                    .toList()
            }
            assertEquals(30, samples.size)
            assertTrue(samples.all { (input, _) -> input.deviceType == AudioDeviceInfo.TYPE_BUILTIN_MIC })
            assertTrue(samples.all { (input, _) -> input.unprocessedCapture && input.activePreprocessing.isEmpty() })
            val frames = samples.map { it.second }
            assertTrue(frames.zipWithNext().all { (left, right) -> right.capturedAtNanos > left.capturedAtNanos })
            assertTrue(frames.all { it.sampleRateHz == CHURCH_AUDIO_SAMPLE_RATE_HZ && it.fftSize == 4_096 && it.spectrum.size == 96 })

            val intervalsMs = frames.zipWithNext()
                .map { (left, right) -> (right.capturedAtNanos - left.capturedAtNanos) / 1_000_000.0 }
                .sorted()
            val freshnessMs = (System.nanoTime() - frames.last().capturedAtNanos) / 1_000_000.0
            val p95 = intervalsMs[(intervalsMs.lastIndex * .95).roundToLong().toInt()]
            println("LIVE_EQ_PHYSICAL_FRAME_P95_MS=$p95 LIVE_EQ_LAST_FRAME_AGE_MS=$freshnessMs")
            assertTrue("physical frame p95 ${p95}ms exceeded 200ms", p95 < 200.0)
            assertTrue("last frame age ${freshnessMs}ms exceeded 250ms", freshnessMs < 250.0)
        } finally {
            analyzer.stop()
            analyzer.close()
        }
    }
}
