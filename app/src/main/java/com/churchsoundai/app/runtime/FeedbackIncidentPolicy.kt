package com.churchsoundai.app.runtime

import kotlin.math.abs
import kotlin.math.max

/** Shared identity policy; its tolerance exactly matches the real-time detector. */
internal object FeedbackIncidentPolicy {
    private const val RELATIVE_TOLERANCE = .015
    private const val MINIMUM_TOLERANCE_HZ = 5.0

    fun frequenciesMatch(firstHz: Double, secondHz: Double): Boolean =
        firstHz.isFinite() && secondHz.isFinite() &&
            abs(firstHz - secondHz) <= max(MINIMUM_TOLERANCE_HZ, max(firstHz, secondHz) * RELATIVE_TOLERANCE)

    fun nearestCompatible(
        incidents: List<FeedbackIncident>,
        frequencyHz: Double,
        captureSessionId: String,
        microphoneDeviceId: String,
        actualInputDeviceId: Int,
        channelId: String?,
    ): FeedbackIncident? = incidents.asSequence().filter {
        it.severityDistributionKnown &&
            it.captureSessionId == captureSessionId &&
            it.microphoneDeviceId == microphoneDeviceId &&
            it.actualInputDeviceId == actualInputDeviceId &&
            it.channelId == channelId &&
            frequenciesMatch(it.frequencyHz, frequencyHz)
    }.minWithOrNull(compareBy<FeedbackIncident> { abs(it.frequencyHz - frequencyHz) }.thenBy { it.id })
}
