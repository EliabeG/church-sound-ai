package com.churchsoundai.app.audio

import android.media.AudioManager
import java.util.Random
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.log10
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RealtimeSignalGeneratorTest {
    @Test
    fun digitalLevelConversionMatchesDbfsAndStaysSafe() {
        assertEquals(1f, levelDbFsToLinear(0f), 0.00001f)
        assertEquals(0.501187f, levelDbFsToLinear(-6f), 0.0001f)
        assertEquals(0.1f, levelDbFsToLinear(-20f), 0.00001f)
        assertEquals(1f, levelDbFsToLinear(12f), 0f)
    }

    @Test
    fun everyContinuousSignalProducesBoundedRealPcm() {
        val signals = listOf<TestSignal>(
            TestSignal.PinkNoise,
            TestSignal.WhiteNoise,
            TestSignal.Sine(1_000f),
            TestSignal.Sweep(20f, 20_000f, durationSeconds = 1f, repeat = true),
        )
        signals.forEach { signal ->
            val output = ShortArray(4_096)
            RealtimeSignalGenerator.SignalRenderer(SignalGeneratorConfig(signal, -18f)).fill(output)
            assertTrue("$signal must generate audio", output.any { it.toInt() != 0 })
            assertTrue(output.all { abs(it.toInt()) <= Short.MAX_VALUE.toInt() })
        }
    }

    @Test
    fun finiteSweepFinishesAndRepeatingSweepDoesNot() {
        val finite = RealtimeSignalGenerator.SignalRenderer(
            SignalGeneratorConfig(TestSignal.Sweep(durationSeconds = 0.1f, repeat = false)),
        )
        var finiteFrames = 0
        val finiteBuffer = ShortArray(2_048)
        while (!finite.finished) {
            val generated = finite.fill(finiteBuffer)
            assertTrue(generated > 0)
            assertTrue(finiteBuffer.drop(generated).all { it == 0.toShort() })
            finiteFrames += generated
        }
        assertTrue(finite.finished)
        assertEquals(4_800, finiteFrames)
        assertEquals(0, finite.fill(finiteBuffer))

        val repeating = RealtimeSignalGenerator.SignalRenderer(
            SignalGeneratorConfig(TestSignal.Sweep(durationSeconds = 0.1f, repeat = true)),
        )
        repeat(6) { repeating.fill(ShortArray(2_048)) }
        assertFalse(repeating.finished)
    }

    @Test
    fun sineFrequencyAndPhaseAreCorrectAcrossChunkBoundaries() {
        val config = SignalGeneratorConfig(TestSignal.Sine(1_000f), -18f)
        val continuous = ShortArray(4_800)
        RealtimeSignalGenerator.SignalRenderer(config).fill(continuous)

        val chunkedRenderer = RealtimeSignalGenerator.SignalRenderer(config)
        val first = ShortArray(2_048)
        val second = ShortArray(2_752)
        chunkedRenderer.fill(first)
        chunkedRenderer.fill(second)
        assertTrue(continuous.contentEquals(first + second))
        assertEquals(1_000f, estimateFrequencyHz(continuous), 2f)

        val high = ShortArray(4_800)
        RealtimeSignalGenerator.SignalRenderer(
            SignalGeneratorConfig(TestSignal.Sine(20_000f), -18f),
        ).fill(high)
        assertTrue(high.any { it != 0.toShort() })
        assertEquals(20_000f, estimateFrequencyHz(high), 220f)
    }

    @Test
    fun logarithmicSweepMovesFromBassToTrebleAndEndsOnTime() {
        val output = ShortArray(48_000)
        val renderer = RealtimeSignalGenerator.SignalRenderer(
            SignalGeneratorConfig(TestSignal.Sweep(20f, 20_000f, durationSeconds = 1f, repeat = false)),
        )
        assertEquals(output.size, renderer.fill(output))
        assertTrue(renderer.finished)
        val early = estimateFrequencyHz(output.copyOfRange(3_000, 7_000))
        val late = estimateFrequencyHz(output.copyOfRange(43_000, 47_000))
        assertTrue("sweep must rise ($early -> $late)", late > early * 40f)
        assertTrue("sweep must reach treble", late > 8_000f)
    }

    @Test
    fun pinkAndWhiteNoiseHaveDifferentExpectedSpectralShape() {
        val white = ShortArray(48_000)
        val pink = ShortArray(48_000)
        RealtimeSignalGenerator.SignalRenderer(
            SignalGeneratorConfig(TestSignal.WhiteNoise),
            Random(7),
        ).fill(white)
        RealtimeSignalGenerator.SignalRenderer(
            SignalGeneratorConfig(TestSignal.PinkNoise),
            Random(7),
        ).fill(pink)
        val whiteTilt = averageTonePower(white, listOf(100, 125, 160)) /
            averageTonePower(white, listOf(6_300, 8_000, 10_000))
        val pinkTilt = averageTonePower(pink, listOf(100, 125, 160)) /
            averageTonePower(pink, listOf(6_300, 8_000, 10_000))
        assertTrue("white noise should stay broadly flat, ratio=$whiteTilt", whiteTilt in 0.08..12.0)
        assertTrue("pink noise should lose energy per Hz, ratio=$pinkTilt", pinkTilt > whiteTilt * 8.0)
    }

    @Test
    fun coveragePinkNoiseCarriesTheDeterministicLowDepthCode() {
        val chipSamples = (CHURCH_AUDIO_SAMPLE_RATE_HZ * CoverageStimulusPattern.CHIP_MILLIS / 1_000L).toInt()
        val output = ShortArray(chipSamples * 16)
        RealtimeSignalGenerator.SignalRenderer(
            SignalGeneratorConfig(TestSignal.PinkNoise, -18f, coverageCoded = true),
            Random(11),
        ).fill(output)
        val levels = (0 until 16).map { chip ->
            val start = chip * chipSamples + chipSamples / 4
            val end = (chip + 1) * chipSamples
            val power = output.sliceArray(start until end).sumOf { sample ->
                val normalized = sample.toDouble() / Short.MAX_VALUE
                normalized * normalized
            } / (end - start)
            10.0 * log10(power.coerceAtLeast(1e-12))
        }
        val on = levels.filterIndexed { index, _ -> CoverageStimulusPattern.isOnAtSample(index.toLong() * chipSamples) }
        val off = levels.filterIndexed { index, _ -> !CoverageStimulusPattern.isOnAtSample(index.toLong() * chipSamples) }
        assertTrue("coded on/off delta=${on.average() - off.average()}", on.average() - off.average() >= .7)
    }

    @Test
    fun impulseAndPolarityRenderTheirRealPulseShapes() {
        val impulse = ShortArray(8)
        RealtimeSignalGenerator.SignalRenderer(
            SignalGeneratorConfig(TestSignal.Impulse(intervalMillis = 100)),
        ).fill(impulse)
        assertEquals(Short.MAX_VALUE, impulse.first())
        assertTrue(impulse.drop(1).all { it.toInt() == 0 })

        val periodic = ShortArray(4_801)
        RealtimeSignalGenerator.SignalRenderer(
            SignalGeneratorConfig(TestSignal.Impulse(intervalMillis = 100)),
        ).fill(periodic)
        assertEquals(Short.MAX_VALUE, periodic[0])
        assertEquals(Short.MAX_VALUE, periodic[4_800])

        val normal = ShortArray(8)
        val inverted = ShortArray(8)
        RealtimeSignalGenerator.SignalRenderer(
            SignalGeneratorConfig(TestSignal.Polarity(inverted = false, intervalMillis = 100)),
        ).fill(normal)
        RealtimeSignalGenerator.SignalRenderer(
            SignalGeneratorConfig(TestSignal.Polarity(inverted = true, intervalMillis = 100)),
        ).fill(inverted)
        normal.indices.forEach { index ->
            assertTrue(
                kotlin.math.abs(-normal[index].toInt() - inverted[index].toInt()) <= 1,
            )
        }
    }

    @Test
    fun outputRouteChangeIsDetectedAsUnsafe() {
        assertNull(outputRoutingFailure(expectedRouteId = 4, routedRouteId = 4))
        val changed = requireNotNull(outputRoutingFailure(expectedRouteId = 4, routedRouteId = 2))
        assertEquals(AudioBackendErrorCode.DEVICE_DISCONNECTED, changed.code)
        assertTrue(changed.userMessage.contains("saída de áudio mudou"))
        assertEquals(
            AudioBackendErrorCode.DEVICE_DISCONNECTED,
            requireNotNull(outputRoutingFailure(expectedRouteId = 4, routedRouteId = null)).code,
        )
    }

    @Test
    fun focusLossIncludingDuckIsFailSafe() {
        assertFalse(shouldStopForAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN))
        assertTrue(shouldStopForAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS))
        assertTrue(shouldStopForAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT))
        assertTrue(shouldStopForAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK))
    }

    @Test
    fun gainRampIsBoundedMonotonicAndConverges() {
        val target = levelDbFsToLinear(-12f)
        var value = 0f
        repeat(30) {
            val previous = value
            value = rampGain(value, target)
            assertTrue(value >= previous)
            assertTrue(value <= target)
        }
        assertEquals(target, value, 0.0002f)
        val lowerTarget = levelDbFsToLinear(-60f)
        assertEquals(lowerTarget, safeNextGain(target, lowerTarget), 0f)
        assertTrue(safeNextGain(0f, target) in 0f..target)
    }

    @Test
    fun unsafeLevelsAndNyquistAreRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            SignalGeneratorConfig(TestSignal.PinkNoise, -5.9f).validate()
        }
        assertThrows(IllegalArgumentException::class.java) {
            SignalGeneratorConfig(TestSignal.Sine(24_000f), -18f).validate()
        }
        SignalGeneratorConfig(TestSignal.Sine(20_000f), -6f).validate()
    }

    private fun estimateFrequencyHz(samples: ShortArray): Float {
        var positiveCrossings = 0
        for (index in 1 until samples.size) {
            if (samples[index - 1] <= 0 && samples[index] > 0) positiveCrossings += 1
        }
        return positiveCrossings * CHURCH_AUDIO_SAMPLE_RATE_HZ.toFloat() / samples.size
    }

    private fun averageTonePower(samples: ShortArray, frequencies: List<Int>): Double =
        frequencies.map { frequency ->
            var real = 0.0
            var imaginary = 0.0
            val radians = 2.0 * Math.PI * frequency / CHURCH_AUDIO_SAMPLE_RATE_HZ
            samples.forEachIndexed { index, sample ->
                val normalized = sample.toDouble() / Short.MAX_VALUE
                real += normalized * cos(radians * index)
                imaginary -= normalized * sin(radians * index)
            }
            real * real + imaginary * imaginary
        }.average()
}
