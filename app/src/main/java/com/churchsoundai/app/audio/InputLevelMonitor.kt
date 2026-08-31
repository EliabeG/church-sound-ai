package com.churchsoundai.app.audio

import java.util.ArrayDeque

data class InputLevelBands(
    val bassDbFs: Float,
    val midDbFs: Float,
    val trebleDbFs: Float,
)

data class InputLevelSample(
    val sessionId: Long,
    val capturedAtNanos: Long,
    val rmsDbFs: Float,
    val peakDbFs: Float,
    val bands: InputLevelBands,
)

data class InputLevelHistoryState(
    val samples: List<InputLevelSample> = emptyList(),
    val activeSessionId: Long? = null,
) {
    val latest: InputLevelSample? get() = samples.lastOrNull()
}

/**
 * Keeps a bounded, real-time history of PCM-derived input levels. The history deliberately lives
 * in the ViewModel instead of Compose so an Activity recreation does not replace measurements
 * with generated values. Nothing is extrapolated while capture is idle or failed.
 */
class InputLevelMonitor(
    private val minimumSampleIntervalNanos: Long = 100_000_000L,
    private val maximumSamples: Int = 1_200,
) {
    private val samples = ArrayDeque<InputLevelSample>()
    private var lastCapturedAtNanos = Long.MIN_VALUE
    private var activeSessionId: Long? = null

    init {
        require(minimumSampleIntervalNanos >= 0L)
        require(maximumSamples > 0)
    }

    @Synchronized
    fun update(sessionId: Long, frame: AudioAnalysisFrame): InputLevelHistoryState {
        if (activeSessionId != sessionId) {
            samples.clear()
            lastCapturedAtNanos = Long.MIN_VALUE
            activeSessionId = sessionId
        }
        if (!frame.rmsDbFs.isFinite() || !frame.peakDbFs.isFinite()) return snapshot(sessionId)
        if (frame.rmsDbFs !in -120f..0f || frame.peakDbFs !in -120f..0f) return snapshot(sessionId)
        if (lastCapturedAtNanos != Long.MIN_VALUE && frame.capturedAtNanos <= lastCapturedAtNanos) return snapshot(sessionId)
        if (lastCapturedAtNanos != Long.MIN_VALUE && frame.capturedAtNanos - lastCapturedAtNanos < minimumSampleIntervalNanos) return snapshot(sessionId)

        val bands = frame.inputBandRmsDbFs ?: return snapshot(sessionId)
        if (listOf(bands.bassDbFs, bands.midDbFs, bands.trebleDbFs).any { !it.isFinite() || it !in -120f..0f }) return snapshot(sessionId)
        samples.addLast(
            InputLevelSample(
                sessionId = sessionId,
                capturedAtNanos = frame.capturedAtNanos,
                rmsDbFs = frame.rmsDbFs.coerceIn(-120f, 0f),
                peakDbFs = frame.peakDbFs.coerceIn(-120f, 0f),
                bands = bands,
            ),
        )
        lastCapturedAtNanos = frame.capturedAtNanos
        while (samples.size > maximumSamples) samples.removeFirst()
        return snapshot(sessionId)
    }

    @Synchronized
    fun snapshot(activeSessionId: Long? = null): InputLevelHistoryState =
        InputLevelHistoryState(samples.filter { activeSessionId == null || it.sessionId == activeSessionId }, activeSessionId)

    @Synchronized
    fun clear(): InputLevelHistoryState {
        samples.clear()
        lastCapturedAtNanos = Long.MIN_VALUE
        activeSessionId = null
        return InputLevelHistoryState()
    }
}
