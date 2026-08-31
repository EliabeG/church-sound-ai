package com.churchsoundai.app.runtime

/**
 * Persisted runtime models for the parts of the application that are not equipment inventory.
 *
 * Acoustic results deliberately default to null/empty. A value only appears here after a caller
 * supplies a real capture or explicitly saves a configuration.
 */
enum class MicrophoneKind { INTERNAL, USB, AUDIO_INTERFACE }

data class MicrophoneSelection(
    val kind: MicrophoneKind,
    val deviceId: String,
    val displayName: String,
    val sampleRateHz: Int,
    val bitDepth: Int?,
    val rawCaptureSupported: Boolean,
)

data class SpectrumBin(
    val frequencyHz: Double,
    val levelDb: Double,
)

data class MicrophoneCalibration(
    val id: String,
    val microphoneDeviceId: String,
    val measuredAtEpochMillis: Long,
    val noiseFloorDbfs: Double,
    val response: List<SpectrumBin>,
)

enum class MeasurementPosition(
    val index: Int,
    val displayName: String,
    /** Position in the documented seven-point protocol. This is not a dimensioned floor plan. */
    val normalizedX: Double,
    val normalizedY: Double,
) {
    CENTER_FRONT(1, "Centro - Frente", .50, .18),
    LEFT_FRONT(2, "Esquerda - Frente", .24, .22),
    RIGHT_FRONT(3, "Direita - Frente", .76, .22),
    CENTER_MIDDLE(4, "Centro - Meio", .50, .50),
    LEFT_REAR(5, "Esquerda - Fundo", .24, .80),
    RIGHT_REAR(6, "Direita - Fundo", .76, .80),
    CENTER_REAR(7, "Centro - Fundo", .50, .84),
}

data class AcousticMeasurement(
    val id: String,
    val position: MeasurementPosition,
    val microphoneDeviceId: String,
    val calibrationId: String?,
    val measuredAtEpochMillis: Long,
    val durationMillis: Long,
    val inputLevelDbfs: Double,
    val spectrum: List<SpectrumBin>,
    /** Null identifies a legacy capture that cannot support a coverage heatmap. */
    val coverageSessionId: String? = null,
    val testSignal: String? = null,
    val testSignalLevelDbfs: Double? = null,
    val normalizedX: Double? = null,
    val normalizedY: Double? = null,
    val captureSessionId: Long? = null,
    val actualInputDeviceId: Int? = null,
    val actualInputDeviceType: Int? = null,
    val inputDeviceName: String? = null,
    val audioSourceName: String? = null,
    val unprocessedCapture: Boolean? = null,
    val activePreprocessing: List<String> = emptyList(),
    val sampleRateHz: Int? = null,
    val frameCount: Int? = null,
    val maximumPeakDbfs: Double? = null,
    val minimumRmsDbfs: Double? = null,
    val maximumRmsDbfs: Double? = null,
    val stabilityDb: Double? = null,
    val baselineLevelDbfs: Double? = null,
    val signalToBaselineDb: Double? = null,
    val pinkNoiseMatchScore: Double? = null,
    val stimulusCorrelationScore: Double? = null,
    val stimulusModulationDeltaDb: Double? = null,
    val outputDeviceId: Int? = null,
    val outputDeviceType: Int? = null,
    val outputDeviceName: String? = null,
    val systemVolumePercent: Int? = null,
)

enum class GainStagingCaptureMode { ACOUSTIC_REFERENCE, ELECTRICAL_INTERFACE }

enum class GainStagingVerdict { MANUAL_REFERENCE_SAVED, ELECTRICAL_LEVEL_OK, LEGACY_UNVERIFIED }

/** Durable evidence for a completed operator-assisted gain-staging check. */
data class GainStagingSession(
    val id: String,
    val channelLabel: String,
    val mode: GainStagingCaptureMode,
    val microphoneDeviceId: String,
    val actualInputDeviceId: Int,
    val actualInputDeviceType: Int,
    val inputDeviceName: String,
    val audioSourceName: String,
    val unprocessedCapture: Boolean,
    val activePreprocessing: List<String>,
    val sampleRateHz: Int,
    val measuredAtEpochMillis: Long,
    val durationMillis: Long,
    val frameCount: Int,
    val averageRmsDbfs: Double,
    val maximumPeakDbfs: Double,
    val minimumRmsDbfs: Double,
    val maximumRmsDbfs: Double,
    val stabilityDb: Double,
    val gainDb: Double,
    val faderDb: Double,
    val masterDb: Double,
    val confirmedRepresentativeSource: Boolean,
    val confirmedSafeOutput: Boolean,
    val confirmedPflOrDirectOut: Boolean,
    val verdict: GainStagingVerdict,
)

/** Durable summary of one real microphone input-level monitoring session. */
data class InputLevelSession(
    val id: String,
    val microphoneDeviceId: String,
    val actualInputDeviceId: Int,
    val inputDeviceName: String,
    val audioSourceName: String,
    val unprocessedCapture: Boolean,
    val startedAtEpochMillis: Long,
    val endedAtEpochMillis: Long,
    val sampleCount: Int,
    val averageRmsDbfs: Double,
    val minimumRmsDbfs: Double,
    val maximumRmsDbfs: Double,
    val maximumPeakDbfs: Double,
    val averageBassDbfs: Double,
    val averageMidDbfs: Double,
    val averageTrebleDbfs: Double,
)

data class EqBandGain(
    val frequencyHz: Int,
    val gainDb: Double,
)

object Eq15Frequencies {
    val values: List<Int> = listOf(
        25, 40, 63, 100, 160, 250, 400, 630, 1_000, 1_600, 2_500, 4_000, 6_300, 10_000, 16_000,
    )

    fun neutral(): List<EqBandGain> = values.map { EqBandGain(it, 0.0) }
}

data class Eq15Settings(
    val enabled: Boolean = false,
    val bands: List<EqBandGain> = Eq15Frequencies.neutral(),
    val updatedAtEpochMillis: Long? = null,
    val origin: Eq15Origin = Eq15Origin.MANUAL,
    val sourceMeasurementIds: List<String> = emptyList(),
    val sourceCoverageSessionId: String? = null,
    val recommendationAlgorithm: String? = null,
    val recommendationConfidence: SmartEqConfidence? = null,
    val sourceResponse: List<SpectrumBin> = emptyList(),
    val sourceErrorDb: Double? = null,
    val sourceMicrophoneDeviceId: String? = null,
    val sourceCalibrationId: String? = null,
    val sourceInputDeviceId: Int? = null,
    val sourceOutputDeviceId: Int? = null,
    val sourceSignalLevelDbfs: Double? = null,
    val sourceProtocolFingerprint: String? = null,
    val previousEnabled: Boolean? = null,
    val previousBands: List<EqBandGain> = emptyList(),
)

enum class Eq15Origin { MANUAL, SMART_RECOMMENDATION }

data class CrossoverSettings(
    val crossoverHz: Double? = null,
    val recommendedHz: Double? = null,
    val updatedAtEpochMillis: Long? = null,
)

data class DelaySettings(
    val currentDelayMs: Double? = null,
    val recommendedDelayMs: Double? = null,
    val updatedAtEpochMillis: Long? = null,
)

data class SubLevelSettings(
    val currentLevelDb: Double? = null,
    val recommendedLevelDb: Double? = null,
    val updatedAtEpochMillis: Long? = null,
)

data class ParametricEqBand(
    val frequencyHz: Double,
    val gainDb: Double,
    val q: Double,
)

data class ChannelEqSettings(
    val channelId: String,
    val channelName: String,
    val highPassHz: Double?,
    val bands: List<ParametricEqBand>,
    val updatedAtEpochMillis: Long,
)

enum class SoundProfileKind { WORSHIP, SPEECH, ACOUSTIC, SPECIAL_EVENT, CUSTOM }

data class RuntimeConfigurationSnapshot(
    val eq15: Eq15Settings,
    val crossover: CrossoverSettings,
    val delay: DelaySettings,
    val subLevel: SubLevelSettings,
    val channelEqs: List<ChannelEqSettings>,
)

data class SoundProfile(
    val id: String,
    val name: String,
    val kind: SoundProfileKind,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
    val configuration: RuntimeConfigurationSnapshot,
)

enum class FeedbackSeverity { NOTICE, WARNING, CRITICAL }

data class FeedbackIncident(
    val id: String,
    val frequencyHz: Double,
    val channelId: String?,
    val severity: FeedbackSeverity,
    val occurrences: Long,
    val firstOccurredAtEpochMillis: Long,
    val lastOccurredAtEpochMillis: Long,
    /** Android capture session that produced this group. Null only for data created before schema 3. */
    val captureSessionId: String? = null,
    val microphoneDeviceId: String? = null,
    val actualInputDeviceId: Int? = null,
    val inputDeviceName: String? = null,
    val audioSourceName: String? = null,
    val unprocessedCapture: Boolean? = null,
    val activePreprocessing: List<String> = emptyList(),
    val lastLevelDbFs: Double? = null,
    val maximumLevelDbFs: Double? = null,
    val lastProminenceDb: Double? = null,
    val maximumProminenceDb: Double? = null,
    val lastConfidencePercent: Int? = null,
    val maximumConfidencePercent: Int? = null,
    val noticeOccurrences: Long = 0L,
    val warningOccurrences: Long = 0L,
    val criticalOccurrences: Long = 0L,
    val severityDistributionKnown: Boolean = true,
)

data class FinalReport(
    val id: String,
    val churchName: String,
    val generatedAtEpochMillis: Long,
    val microphoneDeviceId: String,
    val calibrationId: String?,
    val measurementIds: List<String>,
    val averageSpectrum: List<SpectrumBin>,
    val minimumInputLevelDbfs: Double,
    val maximumInputLevelDbfs: Double,
    val activeProfileId: String?,
    val configuration: RuntimeConfigurationSnapshot,
    val feedbackIncidentCount: Int,
)

data class ChurchSoundRuntimeState(
    val schemaVersion: Int = 1,
    val revision: Long = 0,
    val microphone: MicrophoneSelection? = null,
    val microphoneCalibration: MicrophoneCalibration? = null,
    val measurements: List<AcousticMeasurement> = emptyList(),
    val gainStagingSessions: List<GainStagingSession> = emptyList(),
    val inputLevelSessions: List<InputLevelSession> = emptyList(),
    val eq15: Eq15Settings = Eq15Settings(),
    val crossover: CrossoverSettings = CrossoverSettings(),
    val delay: DelaySettings = DelaySettings(),
    val subLevel: SubLevelSettings = SubLevelSettings(),
    val channelEqs: List<ChannelEqSettings> = emptyList(),
    val profiles: List<SoundProfile> = emptyList(),
    val activeProfileId: String? = null,
    val notificationsEnabled: Boolean = true,
    val feedbackIncidents: List<FeedbackIncident> = emptyList(),
    val finalReports: List<FinalReport> = emptyList(),
    val lastUpdatedAtEpochMillis: Long? = null,
    val storageError: String? = null,
) {
    fun measurement(position: MeasurementPosition): AcousticMeasurement? =
        measurements.firstOrNull { it.position == position }

    val hasAllSevenMeasurements: Boolean
        get() = MeasurementPosition.entries.all { position -> measurement(position) != null }
}

sealed interface RuntimeResult<out T> {
    data class Saved<T>(val value: T) : RuntimeResult<T>
    data class Rejected(val reason: String) : RuntimeResult<Nothing>
    data class StorageFailure(val reason: String) : RuntimeResult<Nothing>
}
