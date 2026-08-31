package com.churchsoundai.app.runtime

import android.content.Context
import android.media.AudioDeviceInfo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CoverageRepositoryInstrumentedTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun sevenPointSessionSurvivesRepositoryReopenWithAllProvenance() = runBlocking {
        val name = "coverage-reopen-${System.nanoTime()}"
        context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit()
        val repository = ChurchSoundRuntimeRepository(context, name)
        assertTrue(repository.selectMicrophone(microphone()) is RuntimeResult.Saved)
        MeasurementPosition.entries.forEach { position ->
            assertTrue(repository.saveMeasurement(measurement(position)) is RuntimeResult.Saved)
        }

        val reopened = ChurchSoundRuntimeRepository(context, name)
        assertEquals(7, reopened.state.value.measurements.size)
        val restored = reopened.state.value.measurement(MeasurementPosition.RIGHT_REAR)!!
        assertEquals("coverage-session", restored.coverageSessionId)
        assertEquals("UNPROCESSED", restored.audioSourceName)
        assertTrue(restored.activePreprocessing.isEmpty())
        assertEquals(AudioDeviceInfo.TYPE_WIRED_HEADPHONES, restored.outputDeviceType)
        assertEquals(55, restored.systemVolumePercent)
        assertTrue(CoverageMapCalculator.assess(reopened.state.value.measurements).valid)
    }

    @Test
    fun corruptStorageCanBeExplicitlyRecoveredAndUsedAgain() = runBlocking {
        val name = "coverage-recovery-${System.nanoTime()}"
        context.getSharedPreferences(name, Context.MODE_PRIVATE).edit()
            .putString("runtime_state_v1", "{not-valid-json")
            .commit()
        val repository = ChurchSoundRuntimeRepository(context, name)
        assertTrue(repository.state.value.storageError != null)

        assertTrue(repository.clearAllRuntimeData() is RuntimeResult.Saved)
        assertNull(repository.state.value.storageError)
        assertTrue(repository.selectMicrophone(microphone()) is RuntimeResult.Saved)
        assertTrue(repository.saveMeasurement(measurement(MeasurementPosition.CENTER_FRONT)) is RuntimeResult.Saved)

        val reopened = ChurchSoundRuntimeRepository(context, name)
        assertNull(reopened.state.value.storageError)
        assertEquals(1, reopened.state.value.measurements.size)
    }

    private fun microphone() = MicrophoneSelection(
        kind = MicrophoneKind.INTERNAL,
        deviceId = "android-internal-microphone",
        displayName = "Microfone interno",
        sampleRateHz = 48_000,
        bitDepth = null,
        rawCaptureSupported = true,
    )

    private fun measurement(position: MeasurementPosition): AcousticMeasurement {
        val level = -30.0 + position.index
        return AcousticMeasurement(
        id = "measurement-${position.index}",
        position = position,
        microphoneDeviceId = "android-internal-microphone",
        calibrationId = null,
        measuredAtEpochMillis = 1_000L + position.index,
        durationMillis = 8_500L,
        inputLevelDbfs = level,
        spectrum = listOf(SpectrumBin(1_000.0, level)),
        coverageSessionId = "coverage-session",
        testSignal = CoverageMapCalculator.REQUIRED_SIGNAL,
        testSignalLevelDbfs = CoverageMapCalculator.REQUIRED_SIGNAL_LEVEL_DBFS,
        normalizedX = position.normalizedX,
        normalizedY = position.normalizedY,
        captureSessionId = position.index.toLong(),
        actualInputDeviceId = 1,
        actualInputDeviceType = AudioDeviceInfo.TYPE_BUILTIN_MIC,
        inputDeviceName = "Built-in mic",
        audioSourceName = "UNPROCESSED",
        unprocessedCapture = true,
        activePreprocessing = emptyList(),
        sampleRateHz = 48_000,
        frameCount = 90,
        maximumPeakDbfs = -6.0,
        minimumRmsDbfs = level - 1.0,
        maximumRmsDbfs = level + 1.0,
        stabilityDb = 2.0,
        baselineLevelDbfs = level - 12.0,
        signalToBaselineDb = 12.0,
        pinkNoiseMatchScore = .9,
        stimulusCorrelationScore = .85,
        stimulusModulationDeltaDb = 1.2,
        outputDeviceId = 2,
        outputDeviceType = AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        outputDeviceName = "Wired output",
        systemVolumePercent = 55,
    )
    }
}
