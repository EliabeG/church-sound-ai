package com.churchsoundai.app.audio

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceSupportEvaluatorTest {
    @Test
    fun digitalSilenceNeverProducesAPercentage() {
        val samples = frames(60, rms = { -120f }, peak = { -120f }, spectrum = { flatSpectrum(-120f) })
        val result = VoiceSupportEvaluator.evaluate(
            samples,
            samples.last().capturedAtNanos,
            confirmedVoiceOnly = true,
        )

        assertEquals(VoiceSupportStatus.NO_VOICE_DETECTED, result.status)
        assertNull(result.probableVoiceActivityPercent)
        assertTrue(result.bands.all { it.fraction == 0f })
    }

    @Test
    fun steadyWhiteNoiseIsNotClassifiedAsVoice() {
        val samples = frames(60, rms = { -28f }, peak = { -20f }, spectrum = { flatSpectrum(-30f) })
        val result = VoiceSupportEvaluator.evaluate(
            samples,
            samples.last().capturedAtNanos,
            confirmedVoiceOnly = true,
        )

        assertEquals(VoiceSupportStatus.NO_VOICE_DETECTED, result.status)
        assertNull(result.probableVoiceActivityPercent)
    }

    @Test
    fun pureToneInsideSpeechBandIsNotClassifiedAsVoice() {
        val tone = flatSpectrum(-120f).map { band ->
            if (band.centerFrequencyHz in 950f..1_050f) band.copy(levelDbFs = -6f) else band
        }
        val samples = frames(
            60,
            rms = { if (it % 2 == 0) -36f else -24f },
            peak = { -12f },
            dominant = { 1_000f },
            spectrum = { tone },
        )
        val result = VoiceSupportEvaluator.evaluate(samples, samples.last().capturedAtNanos)

        assertEquals(VoiceSupportStatus.NO_VOICE_DETECTED, result.status)
        assertNull(result.probableVoiceActivityPercent)
    }

    @Test
    fun multiFrameVoiceLikeSignalProducesLiteralActivityAndBandwidthShares() {
        val samples = frames(
            60,
            rms = { if (it % 2 == 0) -42f else -30f },
            peak = { if (it % 2 == 0) -30f else -16f },
            dominant = { 140f + (it % 12) * 110f },
            spectrum = { speechLikeSpectrum(it) },
        )
        val result = VoiceSupportEvaluator.evaluate(
            samples,
            samples.last().capturedAtNanos,
            confirmedVoiceOnly = true,
        )
        assertEquals(VoiceSupportStatus.READY, result.status)
        assertTrue(requireNotNull(result.probableVoiceActivityPercent) in 35..65)
        assertTrue(requireNotNull(result.dynamicContrastDb) >= 8f)
        assertEquals(1f, result.bands.sumOf { it.fraction.toDouble() }.toFloat(), .001f)
        assertTrue(result.confidence >= .55f)
    }

    @Test
    fun ambiguousMusicLikeSpectrumRequiresOperatorVoiceOnlyConfirmation() {
        val musicLike = frames(
            60,
            rms = { if (it % 2 == 0) -42f else -30f },
            peak = { if (it % 2 == 0) -30f else -16f },
            dominant = { 180f + (it % 16) * 135f },
            spectrum = { speechLikeSpectrum(it) },
        )

        val result = VoiceSupportEvaluator.evaluate(
            musicLike,
            musicLike.last().capturedAtNanos,
            confirmedVoiceOnly = false,
        )

        assertEquals(VoiceSupportStatus.SOURCE_CONFIRMATION_REQUIRED, result.status)
        assertNull(result.probableVoiceActivityPercent)
        assertTrue(result.bands.all { it.fraction == 0f })
    }

    @Test
    fun processedCaptureCannotPublishResultOrRecommendation() {
        val samples = frames(
            60,
            rms = { if (it % 2 == 0) -42f else -30f },
            peak = { -16f },
            spectrum = { speechLikeSpectrum(it) },
        )

        val result = VoiceSupportEvaluator.evaluate(
            samples,
            samples.last().capturedAtNanos,
            confirmedVoiceOnly = true,
            authoritativeCapture = false,
        )

        assertEquals(VoiceSupportStatus.APPROXIMATE_CAPTURE, result.status)
        assertNull(result.probableVoiceActivityPercent)
        assertTrue(result.suggestion.contains("UNPROCESSED"))
    }

    @Test
    fun lowConfidenceWindowCannotPublishReady() {
        val samples = frames(
            30,
            rms = { if (it % 2 == 0) -45f else -30f },
            peak = { if (it % 2 == 0) -35f else -16f },
            spectrum = { speechLikeSpectrum(it) },
        )

        val result = VoiceSupportEvaluator.evaluate(
            samples,
            samples.last().capturedAtNanos,
            confirmedVoiceOnly = true,
            noiseFloorDbFs = -32f,
        )

        assertEquals(VoiceSupportStatus.LOW_CONFIDENCE, result.status)
        assertNull(result.probableVoiceActivityPercent)
    }

    @Test
    fun confirmedContinuousVoiceThreeDbAboveFrozenRoomFloorCanPublishReady() {
        val samples = frames(
            48,
            rms = { if (it % 3 == 0) -30.5f else -29f },
            peak = { -18f },
            spectrum = { speechLikeSpectrum(it) },
        )

        val result = VoiceSupportEvaluator.evaluate(
            samples = samples,
            nowNanos = samples.last().capturedAtNanos,
            confirmedVoiceOnly = true,
            authoritativeCapture = true,
            noiseFloorDbFs = -32f,
        )

        assertEquals(VoiceSupportStatus.READY, result.status)
        assertTrue(requireNotNull(result.signalMarginDb) >= 2.5f)
        assertTrue(result.confidence >= VoiceSupportEvaluator.MINIMUM_CONFIDENCE)
    }

    @Test
    fun clippingAndStaleFramesFailClosed() {
        val clipping = frames(
            60,
            rms = { -24f },
            peak = { if (it == 20) -.1f else -10f },
            spectrum = { speechLikeSpectrum() },
        )
        assertEquals(
            VoiceSupportStatus.CLIPPING,
            VoiceSupportEvaluator.evaluate(clipping, clipping.last().capturedAtNanos).status,
        )

        val normal = frames(60, rms = { -30f }, peak = { -12f }, spectrum = { speechLikeSpectrum() })
        assertEquals(
            VoiceSupportStatus.STALE,
            VoiceSupportEvaluator.evaluate(
                normal,
                normal.last().capturedAtNanos + VoiceSupportEvaluator.STALE_AFTER_NANOS + 1L,
            ).status,
        )
    }

    @Test
    fun invalidFutureOrNonFiniteDataFailsClosed() {
        val invalid = frames(35, rms = { Float.NaN }, peak = { -10f }, spectrum = { speechLikeSpectrum() })
        assertEquals(
            VoiceSupportStatus.INVALID,
            VoiceSupportEvaluator.evaluate(invalid, invalid.last().capturedAtNanos).status,
        )

        val valid = frames(35, rms = { -30f }, peak = { -10f }, spectrum = { speechLikeSpectrum() })
        assertEquals(
            VoiceSupportStatus.INVALID,
            VoiceSupportEvaluator.evaluate(valid, valid.last().capturedAtNanos - 2_000_000_000L).status,
        )

        val invalidDominant = frames(
            35,
            rms = { -30f },
            peak = { -10f },
            dominant = { Float.NaN },
            spectrum = { speechLikeSpectrum() },
        )
        assertEquals(
            VoiceSupportStatus.INVALID,
            VoiceSupportEvaluator.evaluate(
                invalidDominant,
                invalidDominant.last().capturedAtNanos,
            ).status,
        )
    }

    @Test
    fun integratedPowerUsesHertzWidthInsteadOfCountingLogBands() {
        val white = flatSpectrum(-30f)
        val part = VoiceSupportEvaluator.integratedPower(white, 1_000f..4_000f)
        val total = VoiceSupportEvaluator.integratedPower(white, 80f..8_000f)

        assertEquals(3_000.0 / 7_920.0, part / total, .02)
    }

    @Test
    fun preSpeechNoiseFloorUsesQuietTailAndIgnoresEarlySpokenFrames() {
        val samples = frames(
            60,
            rms = { if (it < 15) -70f else -55f },
            peak = { if (it < 15) -60f else -42f },
            spectrum = { speechLikeSpectrum() },
        )

        assertEquals(-70f, requireNotNull(VoiceSupportEvaluator.estimateNoiseFloorDbFs(samples)), .1f)
    }

    @Test
    fun realPcmPipelineDetectsContinuousVoiceEvenWithStrongerLowFrequencyRumble() {
        val samples = analyzedPcmFrames(60) { frame, sample, time ->
            syntheticSpokenPhrase(frame, sample, time) +
                .018 * sin(2.0 * PI * 23.4375 * time)
        }
        // The regression fixture intentionally keeps the global FFT peak below 80 Hz.
        assertTrue(samples.count { (it.dominantFrequencyHz ?: 1_000f) < 80f } >= 30)

        val result = VoiceSupportEvaluator.evaluate(
            samples = samples,
            nowNanos = samples.last().capturedAtNanos,
            confirmedVoiceOnly = true,
            authoritativeCapture = true,
            noiseFloorDbFs = -66f,
        )
        assertEquals(VoiceSupportStatus.READY, result.status)
        assertTrue(result.admittedFrameCount >= 8)
        assertTrue(requireNotNull(result.signalMarginDb) >= 2f)
    }

    @Test
    fun realPcmPipelineStillRejectsStationaryToneAndWhiteNoise() {
        val tone = analyzedPcmFrames(48) { _, _, time ->
            .05 * sin(2.0 * PI * 1_000.0 * time)
        }
        val toneResult = VoiceSupportEvaluator.evaluate(
            tone,
            tone.last().capturedAtNanos,
            confirmedVoiceOnly = true,
            noiseFloorDbFs = -70f,
        )
        assertEquals(VoiceSupportStatus.NO_VOICE_DETECTED, toneResult.status)

        var noiseState = 0x12345678
        val white = analyzedPcmFrames(48) { _, _, _ ->
            noiseState = noiseState * 1_664_525 + 1_013_904_223
            ((noiseState ushr 8) / 8_388_607.5 - 1.0) * .035
        }
        val noiseResult = VoiceSupportEvaluator.evaluate(
            white,
            white.last().capturedAtNanos,
            confirmedVoiceOnly = true,
            noiseFloorDbFs = -70f,
        )
        assertEquals(VoiceSupportStatus.NO_VOICE_DETECTED, noiseResult.status)
    }

    @Test
    fun correlatedFanNoiseWithAmplitudeModulationNeverPublishesReady() {
        var randomState = 0x2468ACE
        var correlated = 0.0
        val fanNoise = analyzedPcmFrames(60) { _, _, time ->
            randomState = randomState * 1_664_525 + 1_013_904_223
            val white = (randomState ushr 8) / 8_388_607.5 - 1.0
            correlated = .94 * correlated + .06 * white
            val modulation = .72 + .28 * sin(2.0 * PI * 2.3 * time)
            correlated * modulation * .18
        }

        val result = VoiceSupportEvaluator.evaluate(
            samples = fanNoise,
            nowNanos = fanNoise.last().capturedAtNanos,
            confirmedVoiceOnly = true,
            authoritativeCapture = true,
            noiseFloorDbFs = -70f,
        )

        assertEquals(
            "admitted=${result.admittedFrameCount}; temporal=" + fanNoise.take(8).joinToString { sample ->
                val temporal = requireNotNull(sample.temporalFeatures)
                "corr=${temporal.normalizedAutocorrelations.maxOrNull()},pitch=${temporal.pitchFrequenciesHz}"
            },
            VoiceSupportStatus.NO_VOICE_DETECTED,
            result.status,
        )
        assertTrue(result.admittedFrameCount < 6)
        assertNull(result.probableVoiceActivityPercent)
    }

    @Test
    fun pinkNoiseNeverPublishesReady() {
        var randomState = 0x13579BDF
        var b0 = 0.0
        var b1 = 0.0
        var b2 = 0.0
        var b3 = 0.0
        var b4 = 0.0
        var b5 = 0.0
        var b6 = 0.0
        val pink = analyzedPcmFrames(60) { _, _, _ ->
            randomState = randomState * 1_664_525 + 1_013_904_223
            val white = (randomState ushr 8) / 8_388_607.5 - 1.0
            b0 = .99886 * b0 + white * .0555179
            b1 = .99332 * b1 + white * .0750759
            b2 = .96900 * b2 + white * .1538520
            b3 = .86650 * b3 + white * .3104856
            b4 = .55000 * b4 + white * .5329522
            b5 = -.7616 * b5 - white * .0168980
            val value = b0 + b1 + b2 + b3 + b4 + b5 + b6 + white * .5362
            b6 = white * .115926
            value * .018
        }
        val result = VoiceSupportEvaluator.evaluate(
            samples = pink,
            nowNanos = pink.last().capturedAtNanos,
            confirmedVoiceOnly = true,
            authoritativeCapture = true,
            noiseFloorDbFs = -70f,
        )

        assertEquals(VoiceSupportStatus.NO_VOICE_DETECTED, result.status)
        assertTrue(result.admittedFrameCount < 6)
        assertNull(result.probableVoiceActivityPercent)
    }

    @Test
    fun tonalFanBladePassNoiseNeverPublishesReady() {
        var randomState = 0x1A2B3C4D
        var correlated = 0.0
        val tonalFan = analyzedPcmFrames(60) { _, _, time ->
            randomState = randomState * 1_664_525 + 1_013_904_223
            val white = (randomState ushr 8) / 8_388_607.5 - 1.0
            correlated = .94 * correlated + .06 * white
            val envelope = .72 + .28 * sin(2.0 * PI * 2.3 * time)
            envelope * (.006 * sin(2.0 * PI * 180.0 * time) + .020 * correlated)
        }
        val result = VoiceSupportEvaluator.evaluate(
            samples = tonalFan,
            nowNanos = tonalFan.last().capturedAtNanos,
            confirmedVoiceOnly = true,
            authoritativeCapture = true,
            noiseFloorDbFs = -70f,
        )

        assertEquals(VoiceSupportStatus.NO_VOICE_DETECTED, result.status)
        assertEquals(0, result.admittedFrameCount)
        assertNull(result.probableVoiceActivityPercent)
    }

    @Test
    fun variableSpeedTonalFanNeverPublishesReady() {
        data class FanCase(val depth: Double, val rateHz: Double, val spoolHzPerSecond: Double)
        val cases = listOf(
            FanCase(.04, .4, 0.0),
            FanCase(.08, .5, 0.0),
            FanCase(.08, 1.0, 0.0),
            FanCase(.03, .35, 2.0),
        )
        cases.forEachIndexed { caseIndex, fanCase ->
            var randomState = 0x2A3B4C5D + caseIndex * 97
            var correlated = 0.0
            var phase = 0.0
            val fan = analyzedPcmFrames(60) { _, _, time ->
                randomState = randomState * 1_664_525 + 1_013_904_223
                val white = (randomState ushr 8) / 8_388_607.5 - 1.0
                correlated = .94 * correlated + .06 * white
                val bladeFrequency = 180.0 *
                    (1.0 + fanCase.depth * sin(2.0 * PI * fanCase.rateHz * time)) +
                    fanCase.spoolHzPerSecond * time
                phase += 2.0 * PI * bladeFrequency / CHURCH_AUDIO_SAMPLE_RATE_HZ
                val envelope = .72 + .28 * sin(2.0 * PI * 2.3 * time)
                envelope * (.006 * sin(phase) + .020 * correlated)
            }
            val result = VoiceSupportEvaluator.evaluate(
                samples = fan,
                nowNanos = fan.last().capturedAtNanos,
                confirmedVoiceOnly = true,
                authoritativeCapture = true,
                noiseFloorDbFs = -70f,
            )
            assertEquals("case=$fanCase admitted=${result.admittedFrameCount}", VoiceSupportStatus.NO_VOICE_DETECTED, result.status)
            assertEquals("case=$fanCase", 0, result.admittedFrameCount)
            assertNull(result.probableVoiceActivityPercent)
        }
    }

    @Test
    fun harmonicallyModulatedFanNeverPublishesReady() {
        data class HarmonicCase(
            val harmonicAmplitude: Double,
            val modulationRateHz: Double,
            val switchedLoad: Boolean = false,
        )
        val cases = listOf(
            HarmonicCase(.003, .3),
            HarmonicCase(.003, .6),
            HarmonicCase(.006, .6),
            HarmonicCase(.006, 1.0),
            HarmonicCase(.006, .45, switchedLoad = true),
        )
        cases.forEachIndexed { caseIndex, fanCase ->
            var randomState = 0x3A4B5C6D + caseIndex * 131
            var correlated = 0.0
            val fan = analyzedPcmFrames(60) { _, _, time ->
                randomState = randomState * 1_664_525 + 1_013_904_223
                val white = (randomState ushr 8) / 8_388_607.5 - 1.0
                correlated = .94 * correlated + .06 * white
                val bladeEnvelope = .72 + .28 * sin(2.0 * PI * 2.3 * time)
                val harmonicEnvelope = if (fanCase.switchedLoad) {
                    if ((time * fanCase.modulationRateHz).toInt() % 2 == 0) 1.0 else .15
                } else {
                    .5 + .5 * sin(2.0 * PI * fanCase.modulationRateHz * time)
                }
                bladeEnvelope * (
                    .006 * sin(2.0 * PI * 180.0 * time) +
                        fanCase.harmonicAmplitude * harmonicEnvelope * sin(2.0 * PI * 720.0 * time) +
                        .020 * correlated
                    )
            }
            val result = VoiceSupportEvaluator.evaluate(
                samples = fan,
                nowNanos = fan.last().capturedAtNanos,
                confirmedVoiceOnly = true,
                authoritativeCapture = true,
                noiseFloorDbFs = -70f,
            )
            assertEquals("case=$fanCase admitted=${result.admittedFrameCount}", VoiceSupportStatus.NO_VOICE_DETECTED, result.status)
            assertEquals("case=$fanCase", 0, result.admittedFrameCount)
            assertNull(result.probableVoiceActivityPercent)
        }
    }

    @Test
    fun multiHarmonicLoadModulatedFanNeverPublishesReady() {
        data class MultiHarmonicCase(val amplitude: Double, val modulationRateHz: Double)
        val cases = listOf(
            MultiHarmonicCase(.0018, .3),
            MultiHarmonicCase(.0018, .6),
            MultiHarmonicCase(.0018, 1.0),
            MultiHarmonicCase(.0025, .6),
        )
        cases.forEachIndexed { caseIndex, fanCase ->
            var randomState = 0x4A5B6C7D + caseIndex * 157
            var correlated = 0.0
            val fan = analyzedPcmFrames(60) { _, _, time ->
                randomState = randomState * 1_664_525 + 1_013_904_223
                val white = (randomState ushr 8) / 8_388_607.5 - 1.0
                correlated = .94 * correlated + .06 * white
                val bladeEnvelope = .72 + .28 * sin(2.0 * PI * 2.3 * time)
                val load = .5 + .5 * sin(2.0 * PI * fanCase.modulationRateHz * time)
                bladeEnvelope * (
                    .006 * sin(2.0 * PI * 180.0 * time) +
                        fanCase.amplitude * load * sin(2.0 * PI * 720.0 * time) +
                        fanCase.amplitude * load * sin(2.0 * PI * 1_800.0 * time) +
                        fanCase.amplitude * load * sin(2.0 * PI * 5_040.0 * time) +
                        .020 * correlated
                    )
            }
            val result = VoiceSupportEvaluator.evaluate(
                samples = fan,
                nowNanos = fan.last().capturedAtNanos,
                confirmedVoiceOnly = true,
                authoritativeCapture = true,
                noiseFloorDbFs = -70f,
            )
            assertEquals("case=$fanCase admitted=${result.admittedFrameCount}", VoiceSupportStatus.NO_VOICE_DETECTED, result.status)
            assertEquals("case=$fanCase", 0, result.admittedFrameCount)
            assertNull(result.probableVoiceActivityPercent)
        }
    }

    @Test
    fun variableSpeedMultiHarmonicFanNeverPublishesReady() {
        data class CombinedFanCase(
            val harmonicAmplitude: Double,
            val speedRateHz: Double,
        )
        val cases = listOf(
            CombinedFanCase(.0018, .4),
            CombinedFanCase(.0025, .8),
            CombinedFanCase(.0035, .8),
        )
        cases.forEachIndexed { caseIndex, fanCase ->
            var randomState = 0x2468ACE1 + caseIndex * 197
            var correlated = 0.0
            var bladePhase = 0.0
            val fan = analyzedPcmFrames(60) { _, _, time ->
                randomState = randomState * 1_664_525 + 1_013_904_223
                val white = (randomState ushr 8) / 8_388_607.5 - 1.0
                correlated = .94 * correlated + .06 * white
                val bladeFrequency = 180.0 *
                    (1.0 + .08 * sin(2.0 * PI * fanCase.speedRateHz * time))
                bladePhase += 2.0 * PI * bladeFrequency / CHURCH_AUDIO_SAMPLE_RATE_HZ
                val bladeEnvelope = .72 + .28 * sin(2.0 * PI * 2.3 * time)
                val load = .5 + .5 * sin(2.0 * PI * .6 * time)
                bladeEnvelope * (
                    .006 * sin(bladePhase) +
                        fanCase.harmonicAmplitude * load * sin(4.0 * bladePhase) +
                        fanCase.harmonicAmplitude * load * sin(10.0 * bladePhase) +
                        fanCase.harmonicAmplitude * load * sin(28.0 * bladePhase) +
                        .020 * correlated
                    )
            }
            val result = VoiceSupportEvaluator.evaluate(
                samples = fan,
                nowNanos = fan.last().capturedAtNanos,
                confirmedVoiceOnly = true,
                authoritativeCapture = true,
                noiseFloorDbFs = -70f,
            )
            assertEquals("case=$fanCase admitted=${result.admittedFrameCount}", VoiceSupportStatus.NO_VOICE_DETECTED, result.status)
            assertEquals("case=$fanCase", 0, result.admittedFrameCount)
            assertNull(result.probableVoiceActivityPercent)
        }
    }

    private fun frames(
        count: Int,
        rms: (Int) -> Float,
        peak: (Int) -> Float,
        dominant: (Int) -> Float? = { 500f + (it % 8) * 120f },
        spectrum: (Int) -> List<LogSpectrumBand>,
    ): List<VoiceAnalysisSample> = List(count) { index ->
        VoiceAnalysisSample(
            capturedAtNanos = 1_000_000_000L + index * 100_000_000L,
            rmsDbFs = rms(index),
            peakDbFs = peak(index),
            dominantFrequencyHz = dominant(index),
            spectrum = spectrum(index),
            temporalFeatures = VoiceTemporalFeatures(
                subFrameRmsDbFs = listOf(rms(index), rms(index) + .4f, rms(index) - .2f, rms(index) + .2f)
                    .map { it.coerceIn(-120f, 0f) },
                zeroCrossingRates = listOf(.08f, .10f, .09f, .11f),
                // The odd frames are the active (-30 dBFS) frames in the fixtures above.
                // Put the mixed voiced/unvoiced texture on those frames so the fixture
                // represents connected speech instead of attaching speech evidence only
                // to the quiet reference frames.
                normalizedAutocorrelations = if (index % 4 == 1) {
                    listOf(.45f, .42f, .40f, .10f)
                } else {
                    listOf(.75f, .72f, .70f, .68f)
                },
                pitchFrequenciesHz = (145f + (index % 9) * 4f).let { pitch ->
                    listOf(pitch - 1.5f, pitch + 1f, pitch, pitch + .5f)
                },
            ),
        )
    }

    private fun analyzedPcmFrames(
        count: Int,
        sampleValue: (frame: Int, sample: Int, timeSeconds: Double) -> Double,
    ): List<VoiceAnalysisSample> {
        val fftSize = 4_096
        val processor = FftProcessor(AudioAnalysisConfig(fftSize = fftSize))
        return List(count) { frameIndex ->
            val pcm = FloatArray(fftSize) { sampleIndex ->
                val absoluteSample = frameIndex.toLong() * fftSize + sampleIndex
                val time = absoluteSample / CHURCH_AUDIO_SAMPLE_RATE_HZ.toDouble()
                sampleValue(frameIndex, sampleIndex, time).coerceIn(-.95, .95).toFloat()
            }
            val capturedAt = 1_000_000_000L + frameIndex * 100_000_000L
            val analyzed = processor.analyze(pcm, capturedAt)
            VoiceAnalysisSample(
                capturedAtNanos = analyzed.capturedAtNanos,
                rmsDbFs = analyzed.rmsDbFs,
                peakDbFs = analyzed.peakDbFs,
                dominantFrequencyHz = analyzed.dominantFrequencyHz,
                spectrum = analyzed.spectrum,
                temporalFeatures = analyzed.voiceTemporalFeatures,
            )
        }
    }

    private fun syntheticSpokenPhrase(frame: Int, sample: Int, time: Double): Double {
        val fundamental = 105.0 + (frame % 18) * 4.5
        val formantOne = 520.0 + (frame % 5) * 85.0
        val formantTwo = 1_350.0 + (frame % 7) * 120.0
        var voiced = 0.0
        var harmonic = 1
        while (harmonic * fundamental < 7_500.0) {
            val frequency = harmonic * fundamental
            val f1 = exp(-((frequency - formantOne) * (frequency - formantOne)) / (2.0 * 230.0 * 230.0))
            val f2 = exp(-((frequency - formantTwo) * (frequency - formantTwo)) / (2.0 * 390.0 * 390.0))
            val weight = (.18 + 1.8 * f1 + 1.25 * f2) / harmonic
            voiced += weight * sin(2.0 * PI * frequency * time)
            harmonic++
        }
        val syllableEnvelope = .20 + .80 * kotlin.math.abs(sin(2.0 * PI * 2.4 * time))
        val consonant = if ((frame / 3) % 4 == 1) {
            (((sample * 1_103_515_245 + frame * 12_345) ushr 10) and 0xFFFF) / 32_767.5 - 1.0
        } else 0.0
        return (.022 * voiced + .006 * consonant) * syllableEnvelope
    }

    private fun speechLikeSpectrum(phonemeIndex: Int = 0): List<LogSpectrumBand> = logarithmicSpectrum { frequency ->
        val phase = phonemeIndex % 3
        when {
            frequency < 80f -> -90f
            frequency < 250f -> listOf(-34f, -43f, -38f)[phase]
            frequency < 1_000f -> listOf(-28f, -36f, -29f)[phase]
            frequency < 4_000f -> listOf(-38f, -27f, -31f)[phase]
            frequency < 8_000f -> listOf(-47f, -40f, -35f)[phase]
            else -> -75f
        }
    }

    private fun flatSpectrum(level: Float): List<LogSpectrumBand> = logarithmicSpectrum { level }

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
}
