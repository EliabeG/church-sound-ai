package com.churchsoundai.app.audio

import java.util.ArrayDeque
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

enum class FeedbackDetectionPhase { LISTENING, POSSIBLE, DETECTED }

data class FeedbackDetectionState(
    val phase: FeedbackDetectionPhase = FeedbackDetectionPhase.LISTENING,
    val frequencyHz: Float? = null,
    val levelDbFs: Float? = null,
    val prominenceDb: Float? = null,
    val confidencePercent: Int = 0,
    val evidenceFrameCount: Int = 0,
    val clipping: Boolean = false,
    val updatedAtNanos: Long? = null,
) {
    val detected: Boolean get() = phase == FeedbackDetectionPhase.DETECTED
}

/**
 * Detects probable acoustic feedback as a persistent, narrow and frequency-stable tone.
 * A loud dominant FFT bin alone is not feedback: speech and music have dominant bins too.
 */
class FeedbackDetector {
    private data class Candidate(
        val capturedAtNanos: Long,
        val frequencyHz: Float,
        val levelDbFs: Float,
        val prominenceDb: Float,
    )

    private val candidates = ArrayDeque<Candidate>()
    private var lastTimestampNanos = Long.MIN_VALUE
    private var detectedFrequencyHz: Float? = null
    private var lastDetectedEvidenceNanos: Long? = null
    private var state = FeedbackDetectionState()

    fun reset(): FeedbackDetectionState {
        candidates.clear()
        lastTimestampNanos = Long.MIN_VALUE
        detectedFrequencyHz = null
        lastDetectedEvidenceNanos = null
        state = FeedbackDetectionState()
        return state
    }

    fun update(frame: AudioAnalysisFrame): FeedbackDetectionState {
        if (frame.capturedAtNanos <= lastTimestampNanos) return state
        lastTimestampNanos = frame.capturedAtNanos
        while (candidates.isNotEmpty() &&
            frame.capturedAtNanos - candidates.first().capturedAtNanos > EVIDENCE_WINDOW_NANOS
        ) candidates.removeFirst()

        if (frame.peakDbFs >= CLIPPING_DBFS) {
            candidates.clear()
            detectedFrequencyHz = null
            lastDetectedEvidenceNanos = null
            state = FeedbackDetectionState(
                phase = FeedbackDetectionPhase.LISTENING,
                clipping = true,
                updatedAtNanos = frame.capturedAtNanos,
            )
            return state
        }

        val candidate = candidate(frame)
        if (candidate == null) {
            candidates.clear()
        } else {
            if (detectedFrequencyHz?.let { !frequenciesMatch(it, candidate.frequencyHz) } == true) {
                // Compare against the confirmed episode even when an intervening silent/noisy
                // frame already emptied the candidate deque.
                detectedFrequencyHz = null
                lastDetectedEvidenceNanos = null
            }
            // Attack evidence must be consecutive. A competing tone, broadband frame or silence
            // ends the current attack instead of letting intermittent music/beeps accumulate.
            if (candidates.lastOrNull()?.let { !frequenciesMatch(it.frequencyHz, candidate.frequencyHz) } == true) {
                candidates.clear()
            }
            candidates.addLast(candidate)
        }
        val anchor = candidate?.frequencyHz ?: detectedFrequencyHz
        val cluster = if (anchor == null) emptyList() else candidates.filter {
            frequenciesMatch(it.frequencyHz, anchor)
        }
        val evidenceSpan = if (cluster.size < 2) 0L else
            cluster.last().capturedAtNanos - cluster.first().capturedAtNanos
        val stableNow = cluster.size >= REQUIRED_EVIDENCE_FRAMES &&
            evidenceSpan >= MINIMUM_EVIDENCE_SPAN_NANOS && candidate != null &&
            frequenciesMatch(candidate.frequencyHz, anchor!!)

        if (stableNow) {
            val weights = cluster.map { dbToPower(it.levelDbFs) }
            val totalWeight = weights.sum().coerceAtLeast(1e-20)
            detectedFrequencyHz = cluster.indices.sumOf {
                cluster[it].frequencyHz.toDouble() * weights[it]
            }.div(totalWeight).toFloat()
            lastDetectedEvidenceNanos = frame.capturedAtNanos
        }

        val heldDetection = lastDetectedEvidenceNanos?.let {
            frame.capturedAtNanos - it <= RELEASE_NANOS
        } == true
        if (!heldDetection) detectedFrequencyHz = null
        val representative = when {
            heldDetection && cluster.isNotEmpty() -> cluster.last()
            candidate != null -> candidate
            else -> null
        }
        val confidence = when {
            heldDetection -> (
                55f + cluster.size.coerceAtMost(8) * 4f +
                    ((representative?.prominenceDb ?: MINIMUM_PROMINENCE_DB) - MINIMUM_PROMINENCE_DB) * 1.5f
                ).roundToInt().coerceIn(0, 99)
            cluster.size >= 2 -> (cluster.size * 14).coerceIn(0, 54)
            else -> 0
        }
        state = FeedbackDetectionState(
            phase = when {
                heldDetection -> FeedbackDetectionPhase.DETECTED
                cluster.size >= 2 -> FeedbackDetectionPhase.POSSIBLE
                else -> FeedbackDetectionPhase.LISTENING
            },
            frequencyHz = if (heldDetection) detectedFrequencyHz else representative?.frequencyHz,
            levelDbFs = representative?.levelDbFs,
            prominenceDb = representative?.prominenceDb,
            confidencePercent = confidence,
            evidenceFrameCount = cluster.size,
            clipping = frame.peakDbFs >= CLIPPING_DBFS,
            updatedAtNanos = frame.capturedAtNanos,
        )
        return state
    }

    private fun candidate(frame: AudioAnalysisFrame): Candidate? {
        val frequency = frame.dominantFrequencyHz ?: return null
        if (!frequency.isFinite() || frequency !in MINIMUM_FREQUENCY_HZ..MAXIMUM_FREQUENCY_HZ) return null
        if (!frame.dominantLevelDbFs.isFinite() || frame.dominantLevelDbFs < MINIMUM_LEVEL_DBFS) return null
        val spectrum = frame.spectrum.filter {
            it.centerFrequencyHz.isFinite() && it.levelDbFs.isFinite()
        }.sortedBy(LogSpectrumBand::centerFrequencyHz)
        if (spectrum.size < 12) return null
        val peakIndex = spectrum.indices.minByOrNull {
            abs(spectrum[it].centerFrequencyHz - frequency)
        } ?: return null
        val peakLevel = spectrum[peakIndex].levelDbFs
        val localReference = spectrum.indices
            .filter { abs(it - peakIndex) in 2..LOCAL_RADIUS_BANDS }
            .map { spectrum[it].levelDbFs }
            .sorted()
        if (localReference.size < 4) return null
        val prominence = peakLevel - median(localReference)
        if (prominence < MINIMUM_PROMINENCE_DB) return null
        return Candidate(frame.capturedAtNanos, frequency, frame.dominantLevelDbFs, prominence)
    }

    private fun frequenciesMatch(first: Float, second: Float): Boolean =
        abs(first - second) <= max(
            MINIMUM_FREQUENCY_TOLERANCE_HZ,
            max(first, second) * FREQUENCY_TOLERANCE,
        )

    private fun median(sorted: List<Float>): Float = if (sorted.size % 2 == 1) {
        sorted[sorted.size / 2]
    } else {
        (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2f
    }

    private fun dbToPower(db: Float): Double = 10.0.pow(db / 10.0)

    companion object {
        const val MINIMUM_FREQUENCY_HZ = 80f
        const val MAXIMUM_FREQUENCY_HZ = 16_000f
        const val MINIMUM_LEVEL_DBFS = -50f
        const val MINIMUM_PROMINENCE_DB = 10f
        const val FREQUENCY_TOLERANCE = .015f
        const val MINIMUM_FREQUENCY_TOLERANCE_HZ = 5f
        const val REQUIRED_EVIDENCE_FRAMES = 4
        const val EVIDENCE_WINDOW_NANOS = 650_000_000L
        const val MINIMUM_EVIDENCE_SPAN_NANOS = 220_000_000L
        const val RELEASE_NANOS = 600_000_000L
        const val CLIPPING_DBFS = -.5f
        private const val LOCAL_RADIUS_BANDS = 7
    }
}
