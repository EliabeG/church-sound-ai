package com.churchsoundai.app.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.log2

class SmartEqAdvisorTest {
    @Test fun refusesMixedLegacyOrInsufficientEvidence() {
        val result = SmartEqAdvisor.recommend(listOf(measurement(0, session = null)))
        assertFalse(result.applicable)
        assertEquals(SmartEqConfidence.INSUFFICIENT, result.confidence)
        assertTrue(result.gains.all { it.gainDb == 0.0 })
    }

    @Test fun completeSessionProducesBoundedSmoothedAdvice() {
        val measurements = MeasurementPosition.entries.mapIndexed { index, position ->
            measurement(index, position = position) { hz -> if (hz in 350.0..700.0) 6.0 else 0.0 }
        }
        val result = SmartEqAdvisor.recommend(measurements)
        assertEquals(SmartEqConfidence.HIGH, result.confidence)
        assertEquals(15, result.bands.size)
        assertTrue(result.gains.all { it.gainDb in -6.0..2.0 && it.gainDb * 2 == (it.gainDb * 2).toInt().toDouble() })
        assertTrue(result.bands.single { it.frequencyHz == 400 }.gainDb < 0.0)
        assertTrue(result.bands.single { it.frequencyHz == 630 }.gainDb < 0.0)
    }

    @Test fun smoothingNeverCreatesCutsWithoutBandEvidence() {
        val result = SmartEqAdvisor.recommend(MeasurementPosition.entries.mapIndexed { index, position ->
            measurement(index, position = position) { hz -> if (hz == 400.0) 6.0 else 0.0 }
        })
        assertTrue(result.bands.single { it.frequencyHz == 400 }.gainDb < 0.0)
        assertEquals(0.0, result.bands.single { it.frequencyHz == 250 }.gainDb, 0.0)
        assertEquals(0.0, result.bands.single { it.frequencyHz == 630 }.gainDb, 0.0)
    }

    @Test fun spatiallyInconsistentNullIsNeverBoosted() {
        val measurements = MeasurementPosition.entries.take(5).mapIndexed { index, position ->
            measurement(index, position = position) { hz -> if (hz in 900.0..1_100.0) if (index < 2) -12.0 else 2.0 else 0.0 }
        }
        val band = SmartEqAdvisor.recommend(measurements).bands.single { it.frequencyHz == 1_000 }
        assertTrue(band.spatialSpreadDb > 4.0)
        assertTrue(band.gainDb <= 0.0)
        assertTrue(band.reason.contains("Varia muito"))
    }

    @Test fun incompleteProtocolCannotBeAppliedAndSuppressesAllBoosts() {
        val result = SmartEqAdvisor.recommend(MeasurementPosition.entries.take(5).mapIndexed { index, position ->
            measurement(index, position = position) { hz -> if (hz in 900.0..1_100.0) -5.0 else 0.0 }
        })
        assertEquals(SmartEqConfidence.MEDIUM, result.confidence)
        assertFalse(result.applicable)
        assertTrue(result.gains.all { it.gainDb <= 0.0 })
    }

    @Test fun validationRequiresCompatibleCompleteNewSession() {
        val beforeMeasurements = MeasurementPosition.entries.mapIndexed { index, position ->
            measurement(index, session = "before", position = position) { hz -> if (hz == 400.0) 6.0 else 0.0 }
        }
        val before = SmartEqAdvisor.recommend(beforeMeasurements)
        val first = beforeMeasurements.first()
        val settings = Eq15Settings(
            enabled = true, bands = before.gains, updatedAtEpochMillis = 1_010L, origin = Eq15Origin.SMART_RECOMMENDATION,
            sourceMeasurementIds = before.sourceMeasurementIds, sourceCoverageSessionId = before.sessionId,
            recommendationAlgorithm = "SMART_EQ_CUT_ONLY_V1", recommendationConfidence = before.confidence,
            sourceResponse = before.relativeResponse, sourceErrorDb = before.errorDb,
            sourceMicrophoneDeviceId = first.microphoneDeviceId, sourceCalibrationId = first.calibrationId,
            sourceInputDeviceId = first.actualInputDeviceId, sourceOutputDeviceId = first.outputDeviceId,
            sourceSignalLevelDbfs = first.testSignalLevelDbfs,
            sourceProtocolFingerprint = SmartEqAdvisor.protocolFingerprint(first),
        )
        val after = MeasurementPosition.entries.mapIndexed { index, position ->
            measurement(index + 20, session = "after", position = position) { hz -> if (hz == 400.0) 2.0 else 0.0 }
        }
        val validation = SmartEqAdvisor.validateAfter(settings, after)
        assertTrue(validation != null)
        assertTrue(requireNotNull(validation).afterErrorDb < validation.beforeErrorDb)
        assertTrue(SmartEqAdvisor.validateAfter(settings, after.map { it.copy(actualInputDeviceId = 99) }) == null)
        assertTrue(SmartEqAdvisor.validateAfter(settings, after.map { it.copy(systemVolumePercent = 61) }) == null)
        assertTrue(SmartEqAdvisor.validateAfter(settings, after.map { it.copy(activePreprocessing = listOf("AGC")) }) == null)
        assertTrue(SmartEqAdvisor.validateAfter(settings.copy(updatedAtEpochMillis = 2_000L), after) == null)
        assertTrue(SmartEqAdvisor.validateAfter(settings.copy(updatedAtEpochMillis = after.minOf { it.measuredAtEpochMillis }), after) == null)
    }

    private fun measurement(
        index: Int,
        session: String? = "session-a",
        position: MeasurementPosition = MeasurementPosition.entries[index.coerceAtMost(6)],
        deviation: (Double) -> Double = { 0.0 },
    ): AcousticMeasurement {
        val frequencies = listOf(20.0, 25.0, 40.0, 63.0, 100.0, 160.0, 250.0, 400.0, 630.0, 1_000.0, 1_600.0, 2_500.0, 4_000.0, 6_300.0, 10_000.0, 16_000.0, 20_000.0)
        return AcousticMeasurement(
            id = "m-$index", position = position, microphoneDeviceId = "mic", calibrationId = null,
            measuredAtEpochMillis = 1_000L + index, durationMillis = 8_000L, inputLevelDbfs = -30.0,
            spectrum = frequencies.map { SpectrumBin(it, -40.0 - 3.01029995664 * log2(it / 1_000.0) + deviation(it)) },
            coverageSessionId = session, testSignal = if (session == null) null else CoverageMapCalculator.REQUIRED_SIGNAL,
            frameCount = 80, stabilityDb = 1.0, pinkNoiseMatchScore = .9,
            stimulusCorrelationScore = .9, signalToBaselineDb = 15.0, maximumPeakDbfs = -8.0,
            actualInputDeviceId = 1, outputDeviceId = 2, testSignalLevelDbfs = -18.0,
        )
    }
}
