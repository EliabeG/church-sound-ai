package com.churchsoundai.app.audio

import kotlin.math.sqrt
import kotlin.math.log10
import kotlin.math.pow

data class GainStagingSample(
    val capturedAtNanos: Long,
    val rmsDbFs: Float,
    val peakDbFs: Float,
)

enum class GainStagingMode {
    /** Relative acoustic reference from the phone or another microphone. */
    ACOUSTIC_REFERENCE,

    /** Electrical PFL/direct-out reference received through an audio interface. */
    ELECTRICAL_INTERFACE,
}

enum class GainStagingStatus {
    WAITING_FOR_SIGNAL,
    MEASURING,
    UNSTABLE,
    TOO_LOW,
    TARGET,
    TOO_HIGH,
    CLIPPING,
    STALE,
    INVALID,
    REFERENCE_READY,
}

data class GainStagingAssessment(
    val status: GainStagingStatus,
    val frameCount: Int,
    val durationMillis: Long,
    val averageRmsDbFs: Float?,
    val maximumPeakDbFs: Float?,
    val minimumRmsDbFs: Float?,
    val maximumRmsDbFs: Float?,
    val stabilityDb: Float?,
) {
    val isReady: Boolean
        get() = status == GainStagingStatus.TARGET || status == GainStagingStatus.REFERENCE_READY
}

data class GainStagingThresholds(
    val minimumFrames: Int = 20,
    val minimumDurationNanos: Long = 1_500_000_000L,
    val staleAfterNanos: Long = 2_000_000_000L,
    val usefulSignalFloorDbFs: Float = -90f,
    val targetMinimumRmsDbFs: Float = -24f,
    val targetMaximumRmsDbFs: Float = -12f,
    val maximumSafePeakDbFs: Float = -6f,
    val clippingPeakDbFs: Float = -0.5f,
    val maximumStandardDeviationDb: Float = 4f,
)

/**
 * Evaluates a bounded capture window without pretending that microphone dBFS is mixer telemetry.
 * The electrical mode can validate a PFL/direct-out feed; the acoustic mode only validates that
 * a fresh, useful and stable relative reference was captured.
 */
object GainStagingEvaluator {
    fun evaluate(
        samples: List<GainStagingSample>,
        nowNanos: Long,
        mode: GainStagingMode,
        thresholds: GainStagingThresholds = GainStagingThresholds(),
    ): GainStagingAssessment {
        if (samples.isEmpty()) return empty(GainStagingStatus.WAITING_FOR_SIGNAL)
        if (samples.any { !it.rmsDbFs.isFinite() || !it.peakDbFs.isFinite() || it.capturedAtNanos <= 0L }) {
            return empty(GainStagingStatus.INVALID)
        }
        val ordered = samples.distinctBy(GainStagingSample::capturedAtNanos).sortedBy(GainStagingSample::capturedAtNanos)
        // The UI clock is sampled independently from the audio thread. A frame can legitimately
        // arrive a few milliseconds after that sampled value; treat that as age zero instead of
        // briefly flashing a false STALE state between live frames.
        val latestFrameAge = (nowNanos - ordered.last().capturedAtNanos).coerceAtLeast(0L)
        if (latestFrameAge > thresholds.staleAfterNanos) {
            return statistics(ordered, GainStagingStatus.STALE)
        }
        val duration = ordered.last().capturedAtNanos - ordered.first().capturedAtNanos
        val maximumPeak = ordered.maxOf(GainStagingSample::peakDbFs)
        if (maximumPeak >= thresholds.clippingPeakDbFs) {
            return statistics(ordered, GainStagingStatus.CLIPPING)
        }
        if (ordered.size < thresholds.minimumFrames || duration < thresholds.minimumDurationNanos) {
            return statistics(ordered, GainStagingStatus.MEASURING)
        }
        val average = powerAverageDbFs(ordered.map(GainStagingSample::rmsDbFs))
        if (average <= thresholds.usefulSignalFloorDbFs) {
            return statistics(ordered, GainStagingStatus.WAITING_FOR_SIGNAL)
        }
        val variance = ordered.sumOf {
            val delta = it.rmsDbFs.toDouble() - average
            delta * delta
        } / ordered.size
        if (sqrt(variance).toFloat() > thresholds.maximumStandardDeviationDb) {
            return statistics(ordered, GainStagingStatus.UNSTABLE)
        }
        val status = when (mode) {
            GainStagingMode.ACOUSTIC_REFERENCE -> GainStagingStatus.REFERENCE_READY
            GainStagingMode.ELECTRICAL_INTERFACE -> when {
                maximumPeak > thresholds.maximumSafePeakDbFs || average > thresholds.targetMaximumRmsDbFs ->
                    GainStagingStatus.TOO_HIGH
                average < thresholds.targetMinimumRmsDbFs -> GainStagingStatus.TOO_LOW
                else -> GainStagingStatus.TARGET
            }
        }
        return statistics(ordered, status)
    }

    private fun statistics(samples: List<GainStagingSample>, status: GainStagingStatus): GainStagingAssessment {
        if (samples.isEmpty()) return empty(status)
        val rmsValues = samples.map(GainStagingSample::rmsDbFs)
        val average = powerAverageDbFs(rmsValues)
        val variance = rmsValues.sumOf {
            val delta = it.toDouble() - average
            delta * delta
        } / rmsValues.size
        return GainStagingAssessment(
            status = status,
            frameCount = samples.size,
            durationMillis = ((samples.last().capturedAtNanos - samples.first().capturedAtNanos).coerceAtLeast(0L)) / 1_000_000L,
            averageRmsDbFs = average,
            maximumPeakDbFs = samples.maxOf(GainStagingSample::peakDbFs),
            minimumRmsDbFs = rmsValues.minOrNull(),
            maximumRmsDbFs = rmsValues.maxOrNull(),
            stabilityDb = sqrt(variance).toFloat(),
        )
    }

    private fun empty(status: GainStagingStatus) = GainStagingAssessment(
        status = status,
        frameCount = 0,
        durationMillis = 0L,
        averageRmsDbFs = null,
        maximumPeakDbFs = null,
        minimumRmsDbFs = null,
        maximumRmsDbFs = null,
        stabilityDb = null,
    )

    private fun powerAverageDbFs(values: List<Float>): Float =
        (10.0 * log10(values.map { 10.0.pow(it.toDouble() / 10.0) }.average().coerceAtLeast(1e-12))).toFloat()
}
