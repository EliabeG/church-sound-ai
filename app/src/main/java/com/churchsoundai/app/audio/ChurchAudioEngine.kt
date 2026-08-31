package com.churchsoundai.app.audio

import android.content.Context
import java.io.Closeable
import kotlinx.coroutines.flow.StateFlow

/**
 * Process-local entry point for real-time audio work.
 *
 * The UI owns this object (normally from a ViewModel or application container), requests the
 * runtime RECORD_AUDIO permission before [startAnalysis], and calls [close] when the owner is
 * permanently destroyed. Capture and signal playback are independent so calibration can analyze
 * a generated test signal through the room and microphone.
 */
class ChurchAudioEngine(context: Context) : Closeable {
    private val analyzer = RealtimeAudioAnalyzer(context)
    private val generator = RealtimeSignalGenerator(context)

    val analysisState: StateFlow<AudioAnalyzerState> get() = analyzer.state
    val generatorState: StateFlow<SignalGeneratorState> get() = generator.state

    suspend fun startAnalysis(config: AudioAnalysisConfig = AudioAnalysisConfig()): Result<Unit> =
        analyzer.start(config)

    suspend fun stopAnalysis() = analyzer.stop()

    /** Stops capture synchronously; release/cleanup is completed by [stopAnalysis]. */
    fun quiesceAnalysisImmediately() = analyzer.quiesceImmediately()

    suspend fun startSignal(config: SignalGeneratorConfig): Result<Unit> = generator.start(config)

    suspend fun updateSignalLevelDbFs(levelDbFs: Float): Result<Unit> =
        generator.updateLevelDbFs(levelDbFs)

    suspend fun stopSignal() = generator.stop()

    /** Mutes a test signal synchronously; release/cleanup is completed by [stopSignal]. */
    fun quiesceSignalImmediately() = generator.quiesceImmediately()

    suspend fun stopAll() {
        generator.stop()
        analyzer.stop()
    }

    override fun close() {
        generator.close()
        analyzer.close()
    }
}
