package com.churchsoundai.app.audio

/** The hardware rate used by both capture and playback throughout the app. */
const val CHURCH_AUDIO_SAMPLE_RATE_HZ: Int = 48_000

data class AudioAnalysisConfig(
    val fftSize: Int = 4_096,
    val logarithmicBandCount: Int = 96,
    val minimumSpectrumFrequencyHz: Float = 20f,
    val maximumSpectrumFrequencyHz: Float = 20_000f,
    val preferUnprocessedInput: Boolean = true,
    /** Android [android.media.AudioDeviceInfo.id] to bind, or null for system routing. */
    val preferredInputDeviceId: Int? = null,
    /** Refuse implicit rerouting when the selected source is the phone's built-in microphone. */
    val requireBuiltInMicrophone: Boolean = false,
) {
    internal fun validate() {
        require(fftSize in 1_024..16_384 && fftSize.countOneBits() == 1) {
            "fftSize deve ser uma potência de dois entre 1024 e 16384."
        }
        require(logarithmicBandCount in 16..256) {
            "logarithmicBandCount deve ficar entre 16 e 256."
        }
        require(minimumSpectrumFrequencyHz.isFinite() && minimumSpectrumFrequencyHz > 0f)
        require(maximumSpectrumFrequencyHz.isFinite() &&
            maximumSpectrumFrequencyHz > minimumSpectrumFrequencyHz &&
            maximumSpectrumFrequencyHz <= CHURCH_AUDIO_SAMPLE_RATE_HZ / 2f)
    }
}

data class LogSpectrumBand(
    val centerFrequencyHz: Float,
    val levelDbFs: Float,
    /** Exact logarithmic limits used to average this FFT band. */
    val lowerFrequencyHz: Float = centerFrequencyHz,
    val upperFrequencyHz: Float = centerFrequencyHz,
)

/**
 * Short-time measurements preserved from the PCM before the 4096-sample FFT window averages
 * away syllable attacks and voiced/unvoiced transitions. Each entry represents a 20 ms slice.
 */
data class VoiceTemporalFeatures(
    val subFrameRmsDbFs: List<Float>,
    val zeroCrossingRates: List<Float>,
    val normalizedAutocorrelations: List<Float>,
    /** Pitch candidate associated with each NCCF maximum; 0 when no reliable lag exists. */
    val pitchFrequenciesHz: List<Float> = List(subFrameRmsDbFs.size) { 0f },
) {
    val subFrameCount: Int get() = subFrameRmsDbFs.size
}

data class AudioAnalysisFrame(
    val capturedAtNanos: Long,
    val sampleRateHz: Int,
    val fftSize: Int,
    /** Linear full-scale RMS, where 1.0 is the maximum representable sample. */
    val rms: Float,
    val rmsDbFs: Float,
    val peakDbFs: Float,
    /** Number of input samples that reached either digital full-scale rail in this frame. */
    val clippedSampleCount: Int = 0,
    /** Null when the frame is below the useful detection floor. */
    val dominantFrequencyHz: Float?,
    val dominantLevelDbFs: Float,
    val spectrum: List<LogSpectrumBand>,
    val voiceTemporalFeatures: VoiceTemporalFeatures? = null,
    /** Parseval-consistent, Hann-ENBW-corrected RMS levels integrated over broad ranges. */
    val inputBandRmsDbFs: InputLevelBands? = null,
)

/** Provenance of the Android capture path that produced the current analysis session. */
data class AudioInputDescriptor(
    val deviceId: Int,
    val deviceName: String,
    val deviceType: Int,
    val audioSource: Int,
    val audioSourceName: String,
    val unprocessedCapture: Boolean,
    val activePreprocessing: List<String>,
)

sealed interface AudioAnalyzerState {
    data object Idle : AudioAnalyzerState
    data class Starting(val config: AudioAnalysisConfig) : AudioAnalyzerState
    data class Running(
        val config: AudioAnalysisConfig,
        val input: AudioInputDescriptor,
        val sessionId: Long,
        val frame: AudioAnalysisFrame? = null,
    ) : AudioAnalyzerState
    data class Failed(val failure: AudioBackendFailure) : AudioAnalyzerState
}

sealed interface TestSignal {
    data object PinkNoise : TestSignal
    data object WhiteNoise : TestSignal
    data class Sine(val frequencyHz: Float = 1_000f) : TestSignal
    data class Sweep(
        val startFrequencyHz: Float = 20f,
        val endFrequencyHz: Float = 20_000f,
        val durationSeconds: Float = 10f,
        val repeat: Boolean = false,
    ) : TestSignal
    data class Impulse(val intervalMillis: Int = 1_000) : TestSignal
    /** A positive-dominant asymmetric pulse. Set [inverted] to emit the inverse reference. */
    data class Polarity(
        val inverted: Boolean = false,
        val intervalMillis: Int = 1_000,
    ) : TestSignal
}

data class SignalGeneratorConfig(
    val signal: TestSignal = TestSignal.PinkNoise,
    /** Peak target. Defaults to a conservative level suitable for initial system checks. */
    val levelDbFs: Float = -18f,
    /** Deterministic low-depth level code used only to prove the coverage stimulus path. */
    val coverageCoded: Boolean = false,
) {
    internal fun validate() {
        require(levelDbFs.isFinite() && levelDbFs in -90f..-6f) {
            "levelDbFs deve ficar entre -90 e -6 dBFS."
        }
        when (val value = signal) {
            TestSignal.PinkNoise,
            TestSignal.WhiteNoise,
            -> Unit
            is TestSignal.Sine -> requireValidFrequency(value.frequencyHz, "frequencyHz")
            is TestSignal.Sweep -> {
                requireValidFrequency(value.startFrequencyHz, "startFrequencyHz")
                requireValidFrequency(value.endFrequencyHz, "endFrequencyHz")
                require(value.endFrequencyHz > value.startFrequencyHz)
                require(value.durationSeconds.isFinite() && value.durationSeconds in 0.1f..300f)
            }
            is TestSignal.Impulse -> require(value.intervalMillis in 50..10_000)
            is TestSignal.Polarity -> require(value.intervalMillis in 50..10_000)
        }
        require(!coverageCoded || signal == TestSignal.PinkNoise) {
            "A codificação de cobertura só pode ser aplicada ao ruído rosa."
        }
    }

    private fun requireValidFrequency(frequencyHz: Float, field: String) {
        require(frequencyHz.isFinite() && frequencyHz in 1f..20_000f) {
            "$field deve ficar entre 1 Hz e 20000 Hz."
        }
    }
}

sealed interface SignalGeneratorState {
    data object Idle : SignalGeneratorState
    data class Starting(val config: SignalGeneratorConfig) : SignalGeneratorState
    data class Running(
        val config: SignalGeneratorConfig,
        val framesWritten: Long,
        val startedAtNanos: Long,
        val outputDeviceId: Int,
        val outputDeviceName: String,
        val outputDeviceType: Int,
        val systemVolumePercent: Int,
    ) : SignalGeneratorState
    data class Failed(val failure: AudioBackendFailure) : SignalGeneratorState
}

/** Shared deterministic code used by the renderer and the microphone-side correlation gate. */
object CoverageStimulusPattern {
    const val CHIP_MILLIS: Long = 250L
    const val OFF_ATTENUATION_DB: Double = 1.5
    private val chips = booleanArrayOf(
        true, false, true, true, false, false, true, false,
        false, true, false, true, true, true, false, false,
    )

    fun isOnAtElapsedNanos(elapsedNanos: Long): Boolean {
        if (elapsedNanos < 0L) return false
        val chip = ((elapsedNanos / 1_000_000L) / CHIP_MILLIS).toInt()
        return chips[chip % chips.size]
    }

    fun isOnAtSample(sampleIndex: Long): Boolean {
        val chipSamples = CHURCH_AUDIO_SAMPLE_RATE_HZ * CHIP_MILLIS / 1_000L
        return chips[((sampleIndex / chipSamples) % chips.size).toInt()]
    }
}

enum class AudioBackendErrorCode {
    PERMISSION_DENIED,
    INVALID_CONFIGURATION,
    INPUT_DEVICE_NOT_FOUND,
    INPUT_INITIALIZATION_FAILED,
    OUTPUT_INITIALIZATION_FAILED,
    AUDIO_FOCUS_DENIED,
    DEVICE_DISCONNECTED,
    IO_FAILURE,
    CLOSED,
}

data class AudioBackendFailure(
    val code: AudioBackendErrorCode,
    val userMessage: String,
)

class AudioBackendException(
    val code: AudioBackendErrorCode,
    override val message: String,
    cause: Throwable? = null,
) : IllegalStateException(message, cause)
