package com.churchsoundai.app.runtime

import android.content.Context
import android.media.AudioDeviceInfo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlin.math.log2
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SmartEqRepositoryInstrumentedTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferencesName = "smart-eq-${System.nanoTime()}"

    @After fun clear() { context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE).edit().clear().commit() }

    @Test fun smartCommitIsAtomicPersistsProvenanceAndCanBeUndone() = runTest {
        val repository = ChurchSoundRuntimeRepository(context, preferencesName, clock = { 9_000L })
        assertTrue(repository.selectMicrophone(microphone()) is RuntimeResult.Saved)
        MeasurementPosition.entries.forEachIndexed { index, position ->
            assertTrue(repository.saveMeasurement(measurement(index, position)) is RuntimeResult.Saved)
        }
        val recommendation = SmartEqAdvisor.recommend(repository.state.value.measurements)
        val first = repository.state.value.measurements.first()
        val settings = smartSettings(recommendation, first)

        assertTrue(repository.saveEq15(settings) is RuntimeResult.Saved)
        val reopened = ChurchSoundRuntimeRepository(context, preferencesName)
        assertEquals(Eq15Origin.SMART_RECOMMENDATION, reopened.state.value.eq15.origin)
        assertEquals(recommendation.sourceMeasurementIds, reopened.state.value.eq15.sourceMeasurementIds)
        assertTrue(reopened.restorePreviousEq15() is RuntimeResult.Saved)
        assertEquals(Eq15Frequencies.neutral(), reopened.state.value.eq15.bands)
    }

    @Test fun staleOrForgedRecommendationIsRejected() = runTest {
        val repository = ChurchSoundRuntimeRepository(context, preferencesName)
        repository.selectMicrophone(microphone())
        MeasurementPosition.entries.forEachIndexed { index, position -> repository.saveMeasurement(measurement(index, position)) }
        val recommendation = SmartEqAdvisor.recommend(repository.state.value.measurements)
        val valid = smartSettings(recommendation, repository.state.value.measurements.first())
        assertTrue(repository.saveEq15(valid.copy(sourceMeasurementIds = List(7) { "forged-$it" })) is RuntimeResult.Rejected)
        repository.clearMeasurements()
        assertTrue(repository.saveEq15(valid) is RuntimeResult.Rejected)
    }

    private fun smartSettings(value: SmartEqRecommendation, first: AcousticMeasurement) = Eq15Settings(
        enabled = true, bands = value.gains, origin = Eq15Origin.SMART_RECOMMENDATION,
        sourceMeasurementIds = value.sourceMeasurementIds, sourceCoverageSessionId = value.sessionId,
        recommendationAlgorithm = "SMART_EQ_CUT_ONLY_V1", recommendationConfidence = value.confidence,
        sourceResponse = value.relativeResponse, sourceErrorDb = value.errorDb,
        sourceMicrophoneDeviceId = first.microphoneDeviceId, sourceCalibrationId = first.calibrationId,
        sourceInputDeviceId = first.actualInputDeviceId, sourceOutputDeviceId = first.outputDeviceId,
        sourceSignalLevelDbfs = first.testSignalLevelDbfs,
        sourceProtocolFingerprint = SmartEqAdvisor.protocolFingerprint(first),
    )

    private fun microphone() = MicrophoneSelection(
        MicrophoneKind.INTERNAL, "android-internal-microphone", "Microfone interno", 48_000, 16, true,
    )

    private fun measurement(index: Int, position: MeasurementPosition): AcousticMeasurement {
        val frequencies = listOf(20.0, 25.0, 40.0, 63.0, 100.0, 160.0, 250.0, 400.0, 630.0, 1_000.0, 1_600.0, 2_500.0, 4_000.0, 6_300.0, 10_000.0, 16_000.0, 20_000.0)
        return AcousticMeasurement(
            id = "eq-m-$index", position = position, microphoneDeviceId = "android-internal-microphone", calibrationId = null,
            measuredAtEpochMillis = 1_000L + index, durationMillis = 8_000L, inputLevelDbfs = -30.0,
            spectrum = frequencies.map { hz -> SpectrumBin(hz, -40.0 - 3.01029995664 * log2(hz / 1_000.0) + if (hz == 400.0) 5.0 else 0.0) },
            coverageSessionId = "eq-session", testSignal = CoverageMapCalculator.REQUIRED_SIGNAL,
            testSignalLevelDbfs = -18.0, normalizedX = position.normalizedX, normalizedY = position.normalizedY,
            captureSessionId = 50L, actualInputDeviceId = 1, actualInputDeviceType = AudioDeviceInfo.TYPE_BUILTIN_MIC,
            inputDeviceName = "Built-in mic", audioSourceName = "UNPROCESSED", unprocessedCapture = true,
            activePreprocessing = emptyList(), sampleRateHz = 48_000, frameCount = 80, maximumPeakDbfs = -8.0,
            minimumRmsDbfs = -31.0, maximumRmsDbfs = -29.0, stabilityDb = 1.0,
            baselineLevelDbfs = -45.0, signalToBaselineDb = 15.0, pinkNoiseMatchScore = .9,
            stimulusCorrelationScore = .9, stimulusModulationDeltaDb = 1.5,
            outputDeviceId = 8, outputDeviceType = AudioDeviceInfo.TYPE_USB_DEVICE, outputDeviceName = "USB out",
            systemVolumePercent = 60,
        )
    }
}
