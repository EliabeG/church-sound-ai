package com.churchsoundai.app.runtime

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InputLevelRepositoryInstrumentedTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferencesName = "input-level-test-${System.nanoTime()}"

    @After fun clear() {
        context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test fun realSessionPersistsAndClearIsExplicit() = runTest {
        val repository = ChurchSoundRuntimeRepository(context, preferencesName, clock = { 9_000L })
        repository.selectMicrophone(microphone())
        val session = validSession()

        assertTrue(repository.saveInputLevelSession(session) is RuntimeResult.Saved)
        assertEquals(session, ChurchSoundRuntimeRepository(context, preferencesName).state.value.inputLevelSessions.single())
        assertTrue(repository.clearInputLevelSessions() is RuntimeResult.Saved)
        assertTrue(repository.state.value.inputLevelSessions.isEmpty())
    }

    @Test fun invalidChronologyAndNonFiniteLevelsAreRejected() = runTest {
        val repository = ChurchSoundRuntimeRepository(context, preferencesName)
        repository.selectMicrophone(microphone())
        assertTrue(repository.saveInputLevelSession(validSession().copy(endedAtEpochMillis = 100L)) is RuntimeResult.Rejected)
        assertTrue(repository.saveInputLevelSession(validSession().copy(averageRmsDbfs = Double.NaN)) is RuntimeResult.Rejected)
    }

    private fun microphone() = MicrophoneSelection(
        MicrophoneKind.INTERNAL, "android-internal-microphone", "Microfone interno", 48_000, 16, false,
    )

    private fun validSession() = InputLevelSession(
        id = "input-session-1", microphoneDeviceId = "android-internal-microphone",
        actualInputDeviceId = 7, inputDeviceName = "Microfone do aparelho",
        audioSourceName = "Não processada (UNPROCESSED)", unprocessedCapture = true,
        startedAtEpochMillis = 1_000L, endedAtEpochMillis = 3_000L, sampleCount = 20,
        averageRmsDbfs = -24.0, minimumRmsDbfs = -30.0, maximumRmsDbfs = -20.0,
        maximumPeakDbfs = -8.0, averageBassDbfs = -32.0, averageMidDbfs = -25.0,
        averageTrebleDbfs = -34.0,
    )
}
