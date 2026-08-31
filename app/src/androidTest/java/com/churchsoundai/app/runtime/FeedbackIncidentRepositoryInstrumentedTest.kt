package com.churchsoundai.app.runtime

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FeedbackIncidentRepositoryInstrumentedTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferencesName = "feedback-incident-test-${System.nanoTime()}"

    @After
    fun clear() {
        context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun sameCaptureAndDetectorToleranceAggregateWithEvidenceAndClockRegression() = runTest {
        val ids = ArrayDeque(listOf("incident-a", "incident-b"))
        val repository = ChurchSoundRuntimeRepository(context, preferencesName, idFactory = { ids.removeFirst() })

        assertTrue(record(repository, 1_000.0, "process-a-1", 2_000L) is RuntimeResult.Saved)
        assertTrue(record(repository, 1_014.0, "process-a-1", 1_500L, confidence = 96) is RuntimeResult.Saved)

        val incident = repository.state.value.feedbackIncidents.single()
        assertEquals(2L, incident.occurrences)
        assertEquals(1_007.0, incident.frequencyHz, .001)
        assertEquals(1_500L, incident.firstOccurredAtEpochMillis)
        assertEquals(2_000L, incident.lastOccurredAtEpochMillis)
        assertEquals(96, incident.maximumConfidencePercent)
        assertEquals(1L, incident.warningOccurrences)
        assertEquals(1L, incident.criticalOccurrences)
        assertTrue(incident.severityDistributionKnown)
        assertEquals("Microfone físico", incident.inputDeviceName)
    }

    @Test
    fun frequenciesOutsideDetectorToleranceAndGloballyUniqueSessionsStaySeparateAfterReopen() = runTest {
        var id = 0
        val repository = ChurchSoundRuntimeRepository(context, preferencesName, idFactory = { "incident-${++id}" })

        record(repository, 1_000.0, "process-a-1", 1_000L)
        record(repository, 1_016.0, "process-a-1", 2_000L)
        record(repository, 1_000.0, "process-b-1", 3_000L)

        assertEquals(3, repository.state.value.feedbackIncidents.size)
        val reopened = ChurchSoundRuntimeRepository(context, preferencesName)
        assertEquals(3, reopened.state.value.feedbackIncidents.size)
        assertEquals(listOf(3_000L, 2_000L, 1_000L), reopened.state.value.feedbackIncidents.map { it.lastOccurredAtEpochMillis })
        assertEquals(setOf("process-a-1", "process-b-1"), reopened.state.value.feedbackIncidents.mapNotNull { it.captureSessionId }.toSet())
        assertNull(reopened.state.value.storageError)
    }

    @Test
    fun invalidPersistedChronologyIsRejectedAndExplicitRecoveryRestoresWrites() = runTest {
        val repository = ChurchSoundRuntimeRepository(context, preferencesName, idFactory = { "incident-a" })
        record(repository, 2_470.0, "process-a-1", 2_000L)
        val preferences = context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
        val corrupt = JSONObject(requireNotNull(preferences.getString("runtime_state_v1", null))).apply {
            getJSONArray("feedbackIncidents").getJSONObject(0).put("firstOccurredAtEpochMillis", 4_000L)
        }
        assertTrue(preferences.edit().putString("runtime_state_v1", corrupt.toString()).commit())

        val reopened = ChurchSoundRuntimeRepository(context, preferencesName)
        assertNotNull(reopened.state.value.storageError)
        assertTrue(reopened.state.value.feedbackIncidents.isEmpty())
        assertTrue(reopened.clearAllRuntimeData() is RuntimeResult.Saved)
        assertNull(reopened.state.value.storageError)
        assertTrue(record(reopened, 630.0, "process-c-1", 5_000L) is RuntimeResult.Saved)
        assertEquals(630.0, reopened.state.value.feedbackIncidents.single().frequencyHz, .0)
    }

    @Test
    fun schemaThreeBeforeSeverityCountersIsMarkedUnknownWithoutFabricatingCriticalEpisodes() = runTest {
        val repository = ChurchSoundRuntimeRepository(context, preferencesName, idFactory = { "incident-legacy" })
        record(repository, 2_470.0, "process-a-1", 2_000L, confidence = 96)
        val preferences = context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
        val legacy = JSONObject(requireNotNull(preferences.getString("runtime_state_v1", null))).apply {
            getJSONArray("feedbackIncidents").getJSONObject(0).apply {
                remove("noticeOccurrences")
                remove("warningOccurrences")
                remove("criticalOccurrences")
                remove("severityDistributionKnown")
            }
        }
        assertTrue(preferences.edit().putString("runtime_state_v1", legacy.toString()).commit())

        val reopened = ChurchSoundRuntimeRepository(context, preferencesName)
        val incident = reopened.state.value.feedbackIncidents.single()
        assertEquals(1L, incident.occurrences)
        assertEquals(0L, incident.criticalOccurrences)
        assertTrue(!incident.severityDistributionKnown)
        assertNull(reopened.state.value.storageError)
    }

    private suspend fun record(
        repository: ChurchSoundRuntimeRepository,
        frequency: Double,
        captureSessionId: String,
        occurredAt: Long,
        confidence: Int = 82,
    ) = repository.recordFeedbackIncident(
        frequencyHz = frequency,
        channelId = null,
        severity = if (confidence >= 90) FeedbackSeverity.CRITICAL else FeedbackSeverity.WARNING,
        captureSessionId = captureSessionId,
        microphoneDeviceId = "android-internal-microphone",
        actualInputDeviceId = 7,
        inputDeviceName = "Microfone físico",
        audioSourceName = "UNPROCESSED",
        unprocessedCapture = true,
        activePreprocessing = emptyList(),
        levelDbFs = -18.0,
        prominenceDb = 14.0,
        confidencePercent = confidence,
        occurredAtEpochMillis = occurredAt,
    )
}
