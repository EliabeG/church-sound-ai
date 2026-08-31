package com.churchsoundai.app.runtime

import android.content.Context
import android.media.AudioDeviceInfo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.json.JSONObject

@RunWith(AndroidJUnit4::class)
class GainStagingRepositoryInstrumentedTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferencesName = "gain-staging-test-${System.nanoTime()}"

    @After
    fun clear() {
        context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun validManualReferencePersistsAcrossRepositoryReopen() = runTest {
        val repository = ChurchSoundRuntimeRepository(context, preferencesName, clock = { 5_000L })
        assertTrue(repository.selectMicrophone(internalMicrophone()) is RuntimeResult.Saved)
        val session = validSession()

        assertTrue(repository.saveGainStagingSession(session) is RuntimeResult.Saved)
        val reopened = ChurchSoundRuntimeRepository(context, preferencesName)

        assertEquals(session, reopened.state.value.gainStagingSessions.single())
    }

    @Test
    fun clippingAndFalseElectricalAuthorityAreRejected() = runTest {
        val repository = ChurchSoundRuntimeRepository(context, preferencesName)
        repository.selectMicrophone(internalMicrophone())

        val clipping = repository.saveGainStagingSession(validSession().copy(maximumPeakDbfs = -.1))
        val falseElectrical = repository.saveGainStagingSession(
            validSession().copy(
                mode = GainStagingCaptureMode.ELECTRICAL_INTERFACE,
                verdict = GainStagingVerdict.ELECTRICAL_LEVEL_OK,
                unprocessedCapture = false,
            ),
        )

        assertTrue(clipping is RuntimeResult.Rejected)
        assertTrue(falseElectrical is RuntimeResult.Rejected)
        repository.selectMicrophone(audioInterface())
        val falseLowElectrical = repository.saveGainStagingSession(
            validSession().copy(
                mode = GainStagingCaptureMode.ELECTRICAL_INTERFACE,
                verdict = GainStagingVerdict.ELECTRICAL_LEVEL_OK,
                microphoneDeviceId = "android-audio-device-42",
                actualInputDeviceId = 42,
                actualInputDeviceType = AudioDeviceInfo.TYPE_USB_DEVICE,
                confirmedPflOrDirectOut = true,
                averageRmsDbfs = -80.0,
                minimumRmsDbfs = -81.0,
                maximumRmsDbfs = -79.0,
                maximumPeakDbfs = -70.0,
            ),
        )
        val unstableElectrical = repository.saveGainStagingSession(
            validSession().copy(
                mode = GainStagingCaptureMode.ELECTRICAL_INTERFACE,
                verdict = GainStagingVerdict.ELECTRICAL_LEVEL_OK,
                microphoneDeviceId = "android-audio-device-42",
                actualInputDeviceId = 42,
                actualInputDeviceType = AudioDeviceInfo.TYPE_USB_DEVICE,
                confirmedPflOrDirectOut = true,
                averageRmsDbfs = -18.0,
                minimumRmsDbfs = -19.0,
                maximumRmsDbfs = -17.0,
                stabilityDb = 8.0,
            ),
        )
        assertTrue(falseLowElectrical is RuntimeResult.Rejected)
        assertTrue(unstableElectrical is RuntimeResult.Rejected)
        val validElectrical = repository.saveGainStagingSession(
            validSession().copy(
                id = "gain-session-electrical",
                mode = GainStagingCaptureMode.ELECTRICAL_INTERFACE,
                verdict = GainStagingVerdict.ELECTRICAL_LEVEL_OK,
                microphoneDeviceId = "android-audio-device-42",
                actualInputDeviceId = 42,
                actualInputDeviceType = AudioDeviceInfo.TYPE_USB_DEVICE,
                confirmedPflOrDirectOut = true,
                averageRmsDbfs = -18.0,
                minimumRmsDbfs = -19.0,
                maximumRmsDbfs = -17.0,
                stabilityDb = .8,
            ),
        )
        assertTrue(validElectrical is RuntimeResult.Saved)
        assertEquals(GainStagingVerdict.ELECTRICAL_LEVEL_OK, repository.state.value.gainStagingSessions.single().verdict)
    }

    @Test
    fun contradictorySelectedInputProvenanceIsRejected() = runTest {
        val repository = ChurchSoundRuntimeRepository(context, preferencesName)
        repository.selectMicrophone(internalMicrophone())
        assertTrue(
            repository.saveGainStagingSession(
                validSession().copy(actualInputDeviceType = AudioDeviceInfo.TYPE_USB_DEVICE),
            ) is RuntimeResult.Rejected,
        )

        repository.selectMicrophone(audioInterface())
        assertTrue(
            repository.saveGainStagingSession(
                validSession().copy(
                    microphoneDeviceId = "android-audio-device-42",
                    actualInputDeviceId = 42,
                    actualInputDeviceType = AudioDeviceInfo.TYPE_BUILTIN_MIC,
                ),
            ) is RuntimeResult.Rejected,
        )
        assertTrue(
            repository.saveGainStagingSession(
                validSession().copy(
                    microphoneDeviceId = "android-audio-device-42",
                    actualInputDeviceId = 42,
                    actualInputDeviceType = AudioDeviceInfo.TYPE_USB_DEVICE,
                    mode = GainStagingCaptureMode.ACOUSTIC_REFERENCE,
                ),
            ) is RuntimeResult.Rejected,
        )
    }

    @Test
    fun schemaOneSessionReopensAsUnverifiedWithoutBlockingOtherRuntimeData() = runTest {
        val repository = ChurchSoundRuntimeRepository(context, preferencesName, clock = { 7_000L })
        repository.selectMicrophone(internalMicrophone())
        repository.saveGainStagingSession(validSession())
        repository.saveEq15(
            Eq15Settings(bands = Eq15Frequencies.neutral().map {
                if (it.frequencyHz == 1_000) it.copy(gainDb = -2.0) else it
            }),
        )
        val preferences = context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
        val legacy = JSONObject(requireNotNull(preferences.getString("runtime_state_v1", null))).apply {
            put("schemaVersion", 1)
            getJSONArray("gainStagingSessions").getJSONObject(0).apply {
                remove("actualInputDeviceType")
                remove("confirmedRepresentativeSource")
                remove("confirmedSafeOutput")
                remove("confirmedPflOrDirectOut")
            }
        }
        assertTrue(preferences.edit().putString("runtime_state_v1", legacy.toString()).commit())

        val reopened = ChurchSoundRuntimeRepository(context, preferencesName)

        assertEquals(null, reopened.state.value.storageError)
        assertEquals(GainStagingVerdict.LEGACY_UNVERIFIED, reopened.state.value.gainStagingSessions.single().verdict)
        assertEquals(-2.0, reopened.state.value.eq15.bands.single { it.frequencyHz == 1_000 }.gainDb, .0)
    }

    private fun internalMicrophone() = MicrophoneSelection(
        kind = MicrophoneKind.INTERNAL,
        deviceId = "android-internal-microphone",
        displayName = "Microfone interno",
        sampleRateHz = 48_000,
        bitDepth = 16,
        rawCaptureSupported = false,
    )

    private fun audioInterface() = MicrophoneSelection(
        kind = MicrophoneKind.AUDIO_INTERFACE,
        deviceId = "android-audio-device-42",
        displayName = "Interface USB",
        sampleRateHz = 48_000,
        bitDepth = 24,
        rawCaptureSupported = true,
    )

    private fun validSession() = GainStagingSession(
        id = "gain-session-1",
        channelLabel = "Pastor (Púlpito)",
        mode = GainStagingCaptureMode.ACOUSTIC_REFERENCE,
        microphoneDeviceId = "android-internal-microphone",
        actualInputDeviceId = 7,
        actualInputDeviceType = AudioDeviceInfo.TYPE_BUILTIN_MIC,
        inputDeviceName = "Microfone do aparelho",
        audioSourceName = "Não processada (UNPROCESSED)",
        unprocessedCapture = true,
        activePreprocessing = emptyList(),
        sampleRateHz = 48_000,
        measuredAtEpochMillis = 4_000L,
        durationMillis = 2_100L,
        frameCount = 25,
        averageRmsDbfs = -24.2,
        maximumPeakDbfs = -8.1,
        minimumRmsDbfs = -25.0,
        maximumRmsDbfs = -23.5,
        stabilityDb = .7,
        gainDb = 6.0,
        faderDb = 0.0,
        masterDb = 0.0,
        confirmedRepresentativeSource = true,
        confirmedSafeOutput = true,
        confirmedPflOrDirectOut = false,
        verdict = GainStagingVerdict.MANUAL_REFERENCE_SAVED,
    )
}
