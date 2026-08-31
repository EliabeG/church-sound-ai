package com.churchsoundai.app.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedbackIncidentPolicyTest {
    @Test
    fun toleranceExactlyMatchesDetectorBoundary() {
        assertTrue(FeedbackIncidentPolicy.frequenciesMatch(1_000.0, 1_015.0))
        assertFalse(FeedbackIncidentPolicy.frequenciesMatch(1_000.0, 1_016.0))
        assertTrue(FeedbackIncidentPolicy.frequenciesMatch(100.0, 105.0))
        assertFalse(FeedbackIncidentPolicy.frequenciesMatch(100.0, 105.01))
    }

    @Test
    fun differentPersistentSessionOrInputNeverMerges() {
        val base = incident("a", 1_000.0, "process-a-1", 7)
        assertEquals(base, FeedbackIncidentPolicy.nearestCompatible(listOf(base), 1_004.0, "process-a-1", "mic", 7, null))
        assertEquals(null, FeedbackIncidentPolicy.nearestCompatible(listOf(base), 1_004.0, "process-b-1", "mic", 7, null))
        assertEquals(null, FeedbackIncidentPolicy.nearestCompatible(listOf(base), 1_004.0, "process-a-1", "mic", 8, null))
    }

    @Test
    fun closestCompatibleGroupWinsDeterministically() {
        val low = incident("low", 1_000.0, "process-a-1", 7)
        val high = incident("high", 1_029.0, "process-a-1", 7)
        val selected = FeedbackIncidentPolicy.nearestCompatible(listOf(low, high), 1_015.0, "process-a-1", "mic", 7, null)
        assertEquals(high, selected)
    }

    private fun incident(id: String, frequency: Double, session: String, input: Int) = FeedbackIncident(
        id = id,
        frequencyHz = frequency,
        channelId = null,
        severity = FeedbackSeverity.WARNING,
        occurrences = 1L,
        firstOccurredAtEpochMillis = 1_000L,
        lastOccurredAtEpochMillis = 1_000L,
        captureSessionId = session,
        microphoneDeviceId = "mic",
        actualInputDeviceId = input,
        warningOccurrences = 1L,
    )
}
