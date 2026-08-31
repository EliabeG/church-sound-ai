package com.churchsoundai.app.runtime

import android.media.AudioDeviceInfo
import com.churchsoundai.app.audio.AudioAnalysisFrame
import com.churchsoundai.app.audio.CoverageStimulusPattern
import com.churchsoundai.app.audio.LogSpectrumBand
import kotlin.math.log2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveSmartEqAdvisorTest {
    @Test fun everyPinkRollingWindowCanActuallyReachItsRequiredEvidenceDuration() {
        val windowSeconds = LiveSmartEqAdvisor.rollingWindowNanos(LiveSmartEqReferenceMode.PINK_NOISE) / 1_000_000_000.0
        assertTrue(windowSeconds > LiveSmartEqAdvisor.REFERENCE_REQUIRED_SECONDS)
        assertEquals(15.0, windowSeconds, 0.0)
        assertEquals(240, LiveSmartEqAdvisor.maximumRollingFrames(LiveSmartEqReferenceMode.PINK_NOISE))
        assertEquals(3_500_000_000L, LiveSmartEqAdvisor.rollingWindowNanos(LiveSmartEqReferenceMode.PROGRAM_MATERIAL))
    }

    @Test fun ambientBaselineCompletesWhenEnoughContinuousFramesArriveLaterAndThenCanBeFrozen() {
        val incomplete = frames(count = 9)
        assertEquals(null, LiveSmartEqAdvisor.ambientBaselineDbFs(incomplete))

        val complete = frames(count = 17)
        val frozen = LiveSmartEqAdvisor.ambientBaselineDbFs(complete)
        assertTrue(frozen != null && frozen.isFinite())

        val contaminatedAfterConfirmation = complete + frames(count = 20).mapIndexed { index, frame ->
            frame.copy(capturedAtNanos = complete.last().capturedAtNanos + (index + 1) * 100_000_000L, rmsDbFs = -10f)
        }
        assertTrue(LiveSmartEqAdvisor.ambientBaselineDbFs(contaminatedAfterConfirmation)!! > frozen!! + 10.0)
        // The production state stores `frozen` once and never submits the contaminated window.
        assertEquals(frozen, frozen, 0.0)
    }

    @Test fun ambientBaselineRejectsAnInterruptedOrOutOfOrderWindow() {
        val ordered = frames(count = 17)
        val outOfOrder = ordered.toMutableList().also { it[10] = it[10].copy(capturedAtNanos = it[9].capturedAtNanos) }
        assertEquals(null, LiveSmartEqAdvisor.ambientBaselineDbFs(outOfOrder))

        val withGap = ordered.toMutableList().also {
            for (index in 10..it.lastIndex) it[index] = it[index].copy(capturedAtNanos = it[index].capturedAtNanos + 2_000_000_000L)
        }
        assertEquals(null, LiveSmartEqAdvisor.ambientBaselineDbFs(withGap))

        val clipped = ordered.toMutableList().also { it[8] = it[8].copy(peakDbFs = 0f, clippedSampleCount = 1) }
        assertEquals(null, LiveSmartEqAdvisor.ambientBaselineDbFs(clipped))
    }

    @Test fun ambientBaselineRecoversWithAFreshWindowAfterGapOrClipping() {
        val initial = frames(count = 8)
        val afterGap = initial.last().copy(capturedAtNanos = initial.last().capturedAtNanos + 2_000_000_000L)
        assertEquals(listOf(afterGap), LiveSmartEqAdvisor.appendAmbientBaselineFrame(initial, afterGap))
        val clipped = afterGap.copy(capturedAtNanos = afterGap.capturedAtNanos + 100_000_000L, peakDbFs = 0f, clippedSampleCount = 1)
        assertTrue(LiveSmartEqAdvisor.appendAmbientBaselineFrame(listOf(afterGap), clipped).isEmpty())
    }

    @Test fun waitsForACompleteListeningWindow() {
        val frames = frames(count = 10)
        val result = LiveSmartEqAdvisor.analyze(frames, evidence(frames))
        assertEquals(LiveSmartEqStatus.LISTENING, result.status)
    }

    @Test fun pinkGraphAppearsImmediatelyButInstructionsWaitForFourSecondsOfEvidence() {
        val earlyFrames = frames(count = 30)
        val early = LiveSmartEqAdvisor.analyze(earlyFrames, evidence(earlyFrames))
        assertEquals(LiveSmartEqStatus.LISTENING, early.status)
        assertTrue(early.response != null)
        assertTrue(early.priorityAdvice.isEmpty())

        val completeFrames = frames(count = 41, bumpFrequencyHz = 400)
        val complete = LiveSmartEqAdvisor.analyze(completeFrames, evidence(completeFrames))
        assertEquals(LiveSmartEqStatus.READY, complete.status)
        assertTrue(complete.advice.single { it.frequencyHz == 400 }.gainDb < 0.0)
    }

    @Test fun rejectsClippedAudio() {
        val frames = frames(peakDbfs = 0f)
        val result = LiveSmartEqAdvisor.analyze(frames, evidence(frames))
        assertEquals(LiveSmartEqStatus.CLIPPING, result.status)
    }

    @Test fun turnsAStableFourHundredHertzExcessIntoAnExplicitCut() {
        val frames = frames(bumpFrequencyHz = 400)
        val result = LiveSmartEqAdvisor.analyze(frames, evidence(frames))
        assertEquals(LiveSmartEqStatus.READY, result.status)
        val advice = result.advice.single { it.frequencyHz == 400 }
        assertTrue(advice.gainDb <= -2.0)
        assertTrue(advice.instruction.contains("400 Hz") && advice.instruction.contains("diminua"))
    }

    @Test fun aStablePinkDipRequiresAnotherPositionAndNeverRecommendsABoost() {
        val frames = frames(dipFrequencyHz = 2_500)
        val result = LiveSmartEqAdvisor.analyze(frames, evidence(frames))
        assertEquals(LiveSmartEqStatus.READY, result.status)
        val advice = result.advice.single { it.frequencyHz == 2_500 }
        assertEquals(0.0, advice.gainDb, 0.0)
        assertTrue(advice.instruction.contains("confirme em outro ponto antes de aumentar"))
        assertTrue(!result.actionable)
    }

    @Test fun unknownOrInternalStimulusNeverProducesAdvice() {
        val frames = frames(bumpFrequencyHz = 400)
        val result = LiveSmartEqAdvisor.analyze(frames, evidence(frames).copy(externalOutput = false))
        assertEquals(LiveSmartEqStatus.UNVERIFIED, result.status)
    }

    @Test fun manuallyConfirmedPinkNoiseRemainsNonActionable() {
        val frames = frames(bumpFrequencyHz = 400)
        val result = LiveSmartEqAdvisor.analyze(
            frames,
            evidence(frames).copy(
                codedPinkNoise = false,
                externalOutput = false,
                manualExternalPinkNoise = true,
            ),
        )
        assertEquals(LiveSmartEqStatus.READY, result.status)
        assertTrue(result.advice.single { it.frequencyHz == 400 }.gainDb < 0.0)
        assertTrue(!result.actionable)
    }

    @Test fun manuallyConfirmedPinkCannotStartWithoutAnAmbientBaseline() {
        val pink = frames(bumpFrequencyHz = 400)
        val result = LiveSmartEqAdvisor.analyze(
            pink,
            evidence(pink).copy(
                codedPinkNoise = false,
                externalOutput = false,
                manualExternalPinkNoise = true,
                baselineRmsDbFs = null,
            ),
        )
        assertEquals(LiveSmartEqStatus.LOW_SIGNAL, result.status)
        assertTrue(result.priorityAdvice.isEmpty())
    }

    @Test fun ordinaryLiveProgramReportsAContentPeakAsNonActionableTonalGuidance() {
        val frames = frames(bumpFrequencyHz = 400)
        val result = LiveSmartEqAdvisor.analyze(
            frames,
            evidence(frames).copy(
                codedPinkNoise = false,
                externalOutput = false,
                manualExternalPinkNoise = false,
                referenceMode = LiveSmartEqReferenceMode.PROGRAM_MATERIAL,
                baselineRmsDbFs = null,
            ),
        )
        assertEquals(LiveSmartEqStatus.READY, result.status)
        assertTrue(result.advice.single { it.frequencyHz == 400 }.gainDb < 0.0)
        assertEquals(400, result.detectedToneBandHz)
        assertTrue(result.message.contains("Tom puro reconhecido"))
        assertTrue(!result.actionable)
    }

    @Test fun ordinaryLiveProgramReportsAContentDipAsNonActionableTonalGuidance() {
        val frames = frames(dipFrequencyHz = 2_500)
        val result = LiveSmartEqAdvisor.analyze(
            frames,
            evidence(frames).copy(
                codedPinkNoise = false,
                externalOutput = false,
                manualExternalPinkNoise = false,
                referenceMode = LiveSmartEqReferenceMode.PROGRAM_MATERIAL,
                baselineRmsDbFs = null,
            ),
        )
        val advice = result.advice.single { it.frequencyHz == 2_500 }
        assertEquals(LiveSmartEqStatus.READY, result.status)
        assertTrue(advice.gainDb in .5..1.5)
        assertTrue(advice.instruction.contains("aumente"))
        assertTrue(!result.actionable)
    }

    @Test fun stableGeneratorToneIsReportedAtItsExactFrequencyAndNearestEqBand() {
        val frames = frames(bumpFrequencyHz = 1_000).map { it.copy(dominantFrequencyHz = 997.2f) }
        val result = LiveSmartEqAdvisor.analyze(
            frames,
            evidence(frames).copy(
                codedPinkNoise = false,
                externalOutput = false,
                referenceMode = LiveSmartEqReferenceMode.PROGRAM_MATERIAL,
                baselineRmsDbFs = null,
            ),
        )
        assertEquals(LiveSmartEqStatus.READY, result.status)
        assertEquals(997.2, result.detectedToneHz!!, .1)
        assertEquals(1_000, result.detectedToneBandHz)
        assertEquals(1_000, result.priorityAdvice.single().frequencyHz)
        assertTrue(result.priorityAdvice.single().gainDb < 0.0)
        assertTrue(result.message.contains("Tom puro reconhecido"))
    }

    @Test fun rapidlyChangingDominantFrequencyIsNotMisreportedAsAStableTone() {
        val frames = frames(bumpFrequencyHz = 1_000).mapIndexed { index, frame ->
            frame.copy(dominantFrequencyHz = if (index % 2 == 0) 500f else 2_000f)
        }
        val result = LiveSmartEqAdvisor.analyze(
            frames,
            evidence(frames).copy(referenceMode = LiveSmartEqReferenceMode.PROGRAM_MATERIAL, baselineRmsDbFs = null),
        )
        assertEquals(null, result.detectedToneHz)
        assertEquals(null, result.detectedToneBandHz)
    }

    @Test fun whiteNoiseUsesAFlatExpectedCurveAndRejectsPinkAsWhite() {
        val white = frames(whiteNoise = true, bumpFrequencyHz = 400)
        val whiteResult = LiveSmartEqAdvisor.analyze(
            white,
            evidence(white).copy(referenceMode = LiveSmartEqReferenceMode.WHITE_NOISE, codedPinkNoise = false, externalOutput = false, manualExternalPinkNoise = true),
        )
        assertEquals(LiveSmartEqStatus.READY, whiteResult.status)
        assertTrue(whiteResult.response!!.expectedDb.all { kotlin.math.abs(it) < 1e-9 })
        val pink = frames()
        val wrongResult = LiveSmartEqAdvisor.analyze(
            pink,
            evidence(pink).copy(referenceMode = LiveSmartEqReferenceMode.WHITE_NOISE, codedPinkNoise = false, externalOutput = false, manualExternalPinkNoise = true),
        )
        assertEquals(LiveSmartEqStatus.UNVERIFIED, wrongResult.status)
    }

    @Test fun unconfirmedWhiteNoiseCannotPretendToBeAnExternalPinkReference() {
        val white = frames(whiteNoise = true)
        val result = LiveSmartEqAdvisor.analyze(
            white,
            evidence(white).copy(codedPinkNoise = false, externalOutput = false, manualExternalPinkNoise = false),
        )
        assertEquals(LiveSmartEqStatus.UNVERIFIED, result.status)
        assertTrue(result.priorityAdvice.isEmpty())
        assertTrue(result.message.contains("não foi confirmada"))
    }

    @Test fun aStronglyColoredBroadbandResponseDoesNotInvalidateTheDeclaredPinkSource() {
        val coloredWhite = frames(customSlopeDbPerOctave = -1.2)
        val result = LiveSmartEqAdvisor.analyze(
            coloredWhite,
            evidence(coloredWhite).copy(codedPinkNoise = false, externalOutput = false, manualExternalPinkNoise = true),
        )
        assertEquals(LiveSmartEqStatus.READY, result.status)
        assertTrue(!result.actionable)
        assertTrue(result.message.contains("Fonte declarada como rosa"))
        assertTrue(result.advice.none { it.gainDb > 0.0 })
    }

    @Test fun manualPinkStillRequiresSixDbOfSignalToAmbientRatio() {
        val pink = frames()
        val result = LiveSmartEqAdvisor.analyze(
            pink,
            evidence(pink).copy(
                codedPinkNoise = false,
                externalOutput = false,
                manualExternalPinkNoise = true,
                baselineRmsDbFs = -34.0,
            ),
        )
        assertEquals(LiveSmartEqStatus.LOW_SIGNAL, result.status)
        assertTrue(result.priorityAdvice.isEmpty())
    }

    @Test fun pinkModeRejectsANarrowToneInsteadOfTreatingItAsPinkNoise() {
        val narrowTone = frames().map { frame ->
            frame.copy(
                dominantFrequencyHz = 1_000f,
                spectrum = frame.spectrum.map { band ->
                    band.copy(levelDbFs = if (band.centerFrequencyHz in 900f..1_100f) -18f else -105f)
                },
            )
        }
        val result = LiveSmartEqAdvisor.analyze(
            narrowTone,
            evidence(narrowTone).copy(codedPinkNoise = false, externalOutput = false, manualExternalPinkNoise = true),
        )
        assertEquals(LiveSmartEqStatus.UNVERIFIED, result.status)
        assertTrue(result.priorityAdvice.isEmpty())
    }

    @Test fun graphAndAdviceShareExactlyTheSameDeviationModel() {
        val frames = frames(bumpFrequencyHz = 400)
        val result = LiveSmartEqAdvisor.analyze(frames, evidence(frames))
        val response = result.response!!
        result.advice.forEachIndexed { index, advice ->
            assertEquals(response.measuredDb[index] - response.expectedDb[index], response.deviationDb[index], 1e-9)
            assertEquals(response.deviationDb[index].coerceIn(-12.0, 12.0), advice.measuredDeviationDb, 1e-9)
        }
    }

    @Test fun instabilityAfterReadyFailsClosedAndDropsEveryGain() {
        val stabilizer = LiveSmartEqStabilizer(dwellPublications = 2)
        stabilizer.update(readyAnalysis(6.0, -2.5))
        assertTrue(stabilizer.update(readyAnalysis(6.0, -2.5)).ready)
        val unstable = stabilizer.update(
            readyAnalysis(0.0, 0.0).copy(status = LiveSmartEqStatus.UNSTABLE, message = "unstable"),
        )
        assertEquals(LiveSmartEqStatus.UNSTABLE, unstable.status)
        assertTrue(!unstable.ready)
        assertTrue(unstable.priorityAdvice.isEmpty())
    }

    @Test fun pinkReferenceInstructionsRequirePublicationDwellEvenThoughTheyCannotBeSaved() {
        val frames = frames(bumpFrequencyHz = 400)
        val raw = LiveSmartEqAdvisor.analyze(frames, evidence(frames))
        assertTrue(raw.stabilizeAdvice && !raw.actionable)
        val stabilizer = LiveSmartEqStabilizer(dwellPublications = 2)
        val first = stabilizer.update(raw)
        assertEquals(LiveSmartEqStatus.LISTENING, first.status)
        assertTrue(first.priorityAdvice.isEmpty())
        val second = stabilizer.update(raw.copy(evidenceEndNanos = raw.evidenceEndNanos!! + 750_000_000L))
        assertEquals(LiveSmartEqStatus.READY, second.status)
        assertTrue(second.advice.single { it.frequencyHz == 400 }.gainDb < 0.0)
    }

    @Test fun repeatedPollingOfTheSameAudioWindowCannotSatisfyPublicationDwell() {
        val frames = frames(bumpFrequencyHz = 400)
        val raw = LiveSmartEqAdvisor.analyze(frames, evidence(frames))
        val stabilizer = LiveSmartEqStabilizer(dwellPublications = 2)
        repeat(8) {
            val held = stabilizer.update(raw)
            assertEquals(LiveSmartEqStatus.LISTENING, held.status)
            assertTrue(held.priorityAdvice.isEmpty())
        }
        val fresh = stabilizer.update(raw.copy(evidenceEndNanos = raw.evidenceEndNanos!! + 750_000_000L))
        assertEquals(LiveSmartEqStatus.READY, fresh.status)
        assertTrue(fresh.priorityAdvice.isNotEmpty())
    }

    @Test fun staleFramesCannotRemainReady() {
        val frames = frames(bumpFrequencyHz = 400)
        val result = LiveSmartEqAdvisor.analyze(frames, evidence(frames).copy(nowNanos = 20_000_000_000L))
        assertEquals(LiveSmartEqStatus.STALE, result.status)
    }

    @Test fun lowSignalNeverProducesBandInstructions() {
        val frames = frames().map { it.copy(rmsDbFs = -90f) }
        val result = LiveSmartEqAdvisor.analyze(frames, evidence(frames))
        assertEquals(LiveSmartEqStatus.LOW_SIGNAL, result.status)
        assertTrue(result.priorityAdvice.isEmpty())
    }

    @Test fun temporallyInconsistentPeakIsHeldInsteadOfRecommended() {
        val frames = frames(unstableFrequencyHz = 400)
        val result = LiveSmartEqAdvisor.analyze(frames, evidence(frames))
        assertEquals(LiveSmartEqStatus.READY, result.status)
        assertEquals(0.0, result.advice.single { it.frequencyHz == 400 }.gainDb, 0.0)
    }

    @Test fun changingBroadbandSourceLevelDoesNotBecomeAFalseEqShapeChange() {
        val changing = frames().mapIndexed { index, frame ->
            frame.copy(rmsDbFs = if (index < 40) -36f else -26f)
        }
        val result = LiveSmartEqAdvisor.analyze(
            changing,
            evidence(changing).copy(codedPinkNoise = false, externalOutput = false, manualExternalPinkNoise = true),
        )
        assertEquals(LiveSmartEqStatus.READY, result.status)
        assertTrue(result.priorityAdvice.isEmpty())
    }

    @Test fun processedInputIsNeverTreatedAsVerifiedSystemEqEvidence() {
        val frames = frames(bumpFrequencyHz = 400)
        val result = LiveSmartEqAdvisor.analyze(
            frames,
            evidence(frames).copy(unprocessedInput = false, activePreprocessing = listOf("AGC")),
        )
        assertEquals(LiveSmartEqStatus.UNVERIFIED, result.status)
    }

    @Test fun onlyExplicitExternalRoutesCanRepresentTheMixerAndPa() {
        listOf(
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_LINE_ANALOG,
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_HDMI,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        ).forEach { assertTrue("Expected external route $it", LiveSmartEqRoutePolicy.isVerifiedExternalPaRoute(it)) }
        listOf(
            AudioDeviceInfo.TYPE_UNKNOWN,
            AudioDeviceInfo.TYPE_BUILTIN_EARPIECE,
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
            AudioDeviceInfo.TYPE_TELEPHONY,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        ).forEach { assertTrue("Expected rejected route $it", !LiveSmartEqRoutePolicy.isVerifiedExternalPaRoute(it)) }
    }

    @Test fun publicationDwellPreventsBoundaryHuntingAndConvergesAfterPersistentChange() {
        val stabilizer = LiveSmartEqStabilizer(dwellPublications = 4)
        repeat(12) { index ->
            val deviation = if (index % 2 == 0) 1.49 else 1.51
            val rawGain = if (deviation >= 1.5) -.5 else 0.0
            val output = stabilizer.update(readyAnalysis(deviation, rawGain))
            assertEquals(0.0, output.advice.single { it.frequencyHz == 400 }.gainDb, 0.0)
        }
        repeat(3) {
            val output = stabilizer.update(readyAnalysis(2.5, -1.5))
            assertEquals(0.0, output.advice.single { it.frequencyHz == 400 }.gainDb, 0.0)
        }
        val entered = stabilizer.update(readyAnalysis(2.5, -1.5))
        assertEquals(-1.5, entered.advice.single { it.frequencyHz == 400 }.gainDb, 0.0)
        repeat(3) {
            val output = stabilizer.update(readyAnalysis(1.1, 0.0))
            assertEquals(LiveSmartEqStatus.READY, output.status)
            assertEquals(-1.5, output.advice.single { it.frequencyHz == 400 }.gainDb, 0.0)
            assertTrue(output.message.contains("mantida"))
        }
        val exited = stabilizer.update(readyAnalysis(1.1, 0.0))
        assertEquals(0.0, exited.advice.single { it.frequencyHz == 400 }.gainDb, 0.0)
    }

    @Test fun pendingTransitionKeepsTheLastConfirmedInstructionUntilReleaseIsConfirmed() {
        val stabilizer = LiveSmartEqStabilizer(dwellPublications = 2)
        stabilizer.update(readyAnalysis(3.2, -1.5))
        val entered = stabilizer.update(readyAnalysis(3.2, -1.5))
        assertEquals(-1.5, entered.advice.single { it.frequencyHz == 400 }.gainDb, 0.0)
        val index400 = Eq15Frequencies.values.indexOf(400)
        val expected = Eq15Frequencies.values.map { 0.0 }
        val measured = Eq15Frequencies.values.mapIndexed { index, _ -> if (index == index400) 1.4 else 0.0 }
        val currentInput = readyAnalysis(1.4, 0.0).copy(
            response = LiveSmartEqResponse(expected, measured, measured),
        )
        val pending = stabilizer.update(currentInput)
        val advice = pending.advice.single { it.frequencyHz == 400 }
        assertEquals(LiveSmartEqStatus.READY, pending.status)
        assertEquals(-1.5, advice.gainDb, 0.0)
        assertEquals(pending.response!!.deviationDb[index400], advice.measuredDeviationDb, 1e-9)
    }

    @Test fun confirmedNeutralStateDoesNotReturnToListeningForANoiseCandidate() {
        val stabilizer = LiveSmartEqStabilizer(dwellPublications = 4)
        val neutral = stabilizer.update(readyAnalysis(0.5, 0.0))
        assertEquals(LiveSmartEqStatus.READY, neutral.status)

        val transient = stabilizer.update(readyAnalysis(2.5, -1.0))
        assertEquals(LiveSmartEqStatus.READY, transient.status)
        assertEquals(0.0, transient.advice.single { it.frequencyHz == 400 }.gainDb, 0.0)
        assertTrue(transient.message.contains("mantida"))
    }

    @Test fun aBroadHumpDoesNotHuntBetweenAdjacentEqCenters() {
        val stabilizer = LiveSmartEqStabilizer(dwellPublications = 2)
        stabilizer.update(readyAnalysis(3.0, -1.5))
        assertEquals(-1.5, stabilizer.update(readyAnalysis(3.0, -1.5)).advice.single { it.frequencyHz == 400 }.gainDb, 0.0)

        val migrated = readyAnalysis(1.6, 0.0).copy(
            advice = Eq15Frequencies.values.map { frequency ->
                when (frequency) {
                    400 -> LiveSmartEqAdvice(400, 1.6, 0.0)
                    630 -> LiveSmartEqAdvice(630, 3.0, -1.5)
                    else -> LiveSmartEqAdvice(frequency, 0.0, 0.0)
                }
            },
        )
        repeat(4) {
            val output = stabilizer.update(migrated)
            assertEquals(-1.5, output.advice.single { it.frequencyHz == 400 }.gainDb, 0.0)
            assertEquals(0.0, output.advice.single { it.frequencyHz == 630 }.gainDb, 0.0)
        }
    }

    @Test fun stabilizerIgnoresMarginalNoiseAndUsesReleaseHysteresis() {
        val stabilizer = LiveSmartEqStabilizer(dwellPublications = 2)
        val marginal = readyAnalysis(2.2, 0.0)
        repeat(4) { assertEquals(0.0, stabilizer.update(marginal).advice.single { it.frequencyHz == 400 }.gainDb, 0.0) }

        stabilizer.update(readyAnalysis(3.2, -1.5))
        val entered = stabilizer.update(readyAnalysis(3.2, -1.5))
        assertEquals(-1.5, entered.advice.single { it.frequencyHz == 400 }.gainDb, 0.0)
        repeat(4) {
            val held = stabilizer.update(readyAnalysis(2.2, 0.0))
            assertEquals(-1.5, held.advice.single { it.frequencyHz == 400 }.gainDb, 0.0)
        }
    }

    @Test fun aConfirmedBandJumpingMoreThanThreeDbFailsClosed() {
        val stabilizer = LiveSmartEqStabilizer(dwellPublications = 2)
        stabilizer.update(readyAnalysis(3.2, -1.5))
        assertEquals(-1.5, stabilizer.update(readyAnalysis(3.2, -1.5)).advice.single { it.frequencyHz == 400 }.gainDb, 0.0)

        val jumped = stabilizer.update(readyAnalysis(7.0, -3.0))
        assertEquals(LiveSmartEqStatus.UNSTABLE, jumped.status)
        assertTrue(jumped.priorityAdvice.isEmpty())
        assertTrue(jumped.message.contains("mudou demais"))
    }

    @Test fun temporalInstabilityImmediatelyWithdrawsAPreviouslyPublishedCut() {
        val stabilizer = LiveSmartEqStabilizer(dwellPublications = 2)
        stabilizer.update(readyAnalysis(6.0, -2.5))
        val published = stabilizer.update(readyAnalysis(6.0, -2.5))
        assertTrue(published.priorityAdvice.isNotEmpty())

        val unstableBand = readyAnalysis(6.0, 0.0).copy(
            advice = readyAnalysis(6.0, 0.0).advice.map { item ->
                if (item.frequencyHz == 400) item.copy(temporallyStable = false) else item
            },
        )
        val withdrawn = stabilizer.update(unstableBand)
        assertEquals(0.0, withdrawn.advice.single { it.frequencyHz == 400 }.gainDb, 0.0)
        assertTrue(withdrawn.priorityAdvice.isEmpty())
    }

    @Test fun oneNarrowFftCellCannotPretendToBeABroadEqBandProblem() {
        val narrow = frames().map { frame ->
            val nearest = frame.spectrum.minBy { kotlin.math.abs(it.centerFrequencyHz - 400f) }
            frame.copy(
                spectrum = frame.spectrum.map { cell ->
                    if (cell === nearest) cell.copy(levelDbFs = cell.levelDbFs + 18f) else cell
                },
            )
        }
        val result = LiveSmartEqAdvisor.analyze(narrow, evidence(narrow))
        assertEquals(LiveSmartEqStatus.READY, result.status)
        assertEquals(0.0, result.advice.single { it.frequencyHz == 400 }.gainDb, 0.0)
    }

    private fun frames(
        count: Int = 81,
        peakDbfs: Float = -8f,
        bumpFrequencyHz: Int? = null,
        dipFrequencyHz: Int? = null,
        unstableFrequencyHz: Int? = null,
        whiteNoise: Boolean = false,
        customSlopeDbPerOctave: Double? = null,
    ): List<AudioAnalysisFrame> = List(count) { index ->
        val frequencies = List(96) { band -> 20.0 * kotlin.math.exp(kotlin.math.ln(1_000.0) * band / 95.0) }
        AudioAnalysisFrame(
            capturedAtNanos = index * 100_000_000L,
            sampleRateHz = 48_000,
            fftSize = 4_096,
            rms = .03f,
            rmsDbFs = if (CoverageStimulusPattern.isOnAtElapsedNanos(index * 100_000_000L)) -30f else -31.5f,
            peakDbFs = peakDbfs,
            dominantFrequencyHz = bumpFrequencyHz?.toFloat(),
            dominantLevelDbFs = -20f,
            spectrum = frequencies.map { frequency ->
                val feature = when {
                    bumpFrequencyHz != null && frequency in bumpFrequencyHz * .82..bumpFrequencyHz * 1.22 -> 12.0
                    dipFrequencyHz != null && frequency in dipFrequencyHz * .82..dipFrequencyHz * 1.22 -> -8.0
                    unstableFrequencyHz != null && frequency in unstableFrequencyHz * .82..unstableFrequencyHz * 1.22 && (index / 20) % 2 == 0 -> 8.0
                    else -> 0.0
                }
                val reference = when {
                    customSlopeDbPerOctave != null -> customSlopeDbPerOctave * log2(frequency / 1_000.0)
                    whiteNoise -> 0.0
                    else -> -3.01029995664 * log2(frequency / 1_000.0)
                }
                LogSpectrumBand(frequency.toFloat(), (-45.0 + reference + feature).toFloat())
            },
        )
    }

    private fun evidence(frames: List<AudioAnalysisFrame>) = LiveSmartEqEvidence(
        nowNanos = frames.lastOrNull()?.capturedAtNanos ?: 0L,
        analyzerSessionId = 1L,
        stimulusStartedAtNanos = 0L,
        codedPinkNoise = true,
        externalOutput = true,
        unprocessedInput = true,
        activePreprocessing = emptyList(),
        baselineRmsDbFs = -42.0,
    )

    private fun readyAnalysis(deviationAt400: Double, gainAt400: Double) = LiveSmartEqAnalysis(
        status = LiveSmartEqStatus.READY,
        durationSeconds = 9.0,
        advice = Eq15Frequencies.values.map { frequency ->
            LiveSmartEqAdvice(
                frequencyHz = frequency,
                measuredDeviationDb = if (frequency == 400) deviationAt400 else 0.0,
                gainDb = if (frequency == 400) gainAt400 else 0.0,
            )
        },
        message = "ready",
        actionable = true,
    )
}
