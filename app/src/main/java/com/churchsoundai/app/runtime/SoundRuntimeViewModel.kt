package com.churchsoundai.app.runtime

import android.media.AudioDeviceInfo
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.churchsoundai.app.audio.AudioAnalysisConfig
import com.churchsoundai.app.audio.AudioAnalysisFrame
import com.churchsoundai.app.audio.AudioAnalyzerState
import com.churchsoundai.app.audio.ChurchAudioEngine
import com.churchsoundai.app.audio.CoverageStimulusPattern
import com.churchsoundai.app.audio.FeedbackDetectionState
import com.churchsoundai.app.audio.FeedbackDetector
import com.churchsoundai.app.audio.InputLevelHistoryState
import com.churchsoundai.app.audio.InputLevelMonitor
import com.churchsoundai.app.audio.SignalGeneratorConfig
import com.churchsoundai.app.audio.SignalGeneratorState
import com.churchsoundai.app.audio.TestSignal
import java.util.UUID
import java.util.ArrayDeque
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Coordinates the real audio backend with the durable runtime repository used by the UI. */
class SoundRuntimeViewModel(
    private val repository: ChurchSoundRuntimeRepository,
    private val audioEngine: ChurchAudioEngine,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    val runtimeState: StateFlow<ChurchSoundRuntimeState> = repository.state
    val analyzerState: StateFlow<AudioAnalyzerState> = audioEngine.analysisState
    val generatorState: StateFlow<SignalGeneratorState> = audioEngine.generatorState
    private val feedbackDetector = FeedbackDetector()
    private val _feedbackDetection = MutableStateFlow(FeedbackDetectionState())
    val feedbackDetection: StateFlow<FeedbackDetectionState> = _feedbackDetection.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()
    private val _calibrationSaveState = MutableStateFlow<CalibrationSaveState>(CalibrationSaveState.Idle)
    val calibrationSaveState: StateFlow<CalibrationSaveState> = _calibrationSaveState.asStateFlow()
    private val _gainStagingSaveState = MutableStateFlow<GainStagingSaveState>(GainStagingSaveState.Idle)
    val gainStagingSaveState: StateFlow<GainStagingSaveState> = _gainStagingSaveState.asStateFlow()
    private val _eq15SaveState = MutableStateFlow<Eq15SaveState>(Eq15SaveState.Idle)
    val eq15SaveState: StateFlow<Eq15SaveState> = _eq15SaveState.asStateFlow()
    private val eq15SaveMutex = Mutex()
    private var pendingEq15Settings: Eq15Settings? = null
    private val _captureStartState = MutableStateFlow<CaptureStartState>(CaptureStartState.Idle)
    val captureStartState: StateFlow<CaptureStartState> = _captureStartState.asStateFlow()
    private val measurementSaveGate = AtomicBoolean(false)
    private val _measurementSaving = MutableStateFlow(false)
    val measurementSaving: StateFlow<Boolean> = _measurementSaving.asStateFlow()
    private val inputLevelMonitor = InputLevelMonitor()
    private val _inputLevelHistory = MutableStateFlow(InputLevelHistoryState())
    val inputLevelHistory: StateFlow<InputLevelHistoryState> = _inputLevelHistory.asStateFlow()
    private val _inputLevelPersistenceState = MutableStateFlow<InputLevelPersistenceState>(InputLevelPersistenceState.Idle)
    val inputLevelPersistenceState: StateFlow<InputLevelPersistenceState> = _inputLevelPersistenceState.asStateFlow()
    private var pendingInputLevelSession: InputLevelSession? = null
    private val inputLevelPersistenceMutex = Mutex()
    private var inputLevelMonitoring = false

    private val accumulator = SpectrumAccumulator()
    private var captureStartedAt = 0L
    private var coverageSessionId: String? = null
    private var coverageBaselineLevelDbfs: Double? = null
    private var feedbackMonitoring = false
    private val captureRevision = AtomicLong(0)
    private val signalCommandRevision = AtomicLong(0)
    private val signalCommandMutex = Mutex()
    private var signalLevelJob: Job? = null
    private val processCaptureIdentity = UUID.randomUUID().toString()
    private val pendingFeedbackWrites = ArrayDeque<suspend () -> RuntimeResult<FeedbackIncident>>()
    private val feedbackPersistenceMutex = Mutex()
    private val feedbackWriteGeneration = AtomicLong(0)
    private val _unsavedFeedbackIncidentCount = MutableStateFlow(0)
    val unsavedFeedbackIncidentCount: StateFlow<Int> = _unsavedFeedbackIncidentCount.asStateFlow()
    private val _feedbackPersistenceError = MutableStateFlow<String?>(null)
    val feedbackPersistenceError: StateFlow<String?> = _feedbackPersistenceError.asStateFlow()

    init {
        viewModelScope.launch {
            analyzerState.collectLatest { state ->
                val frame = (state as? AudioAnalyzerState.Running)?.frame
                if (inputLevelMonitoring && state is AudioAnalyzerState.Running && frame != null) {
                    _inputLevelHistory.value = inputLevelMonitor.update(state.sessionId, frame)
                }
                if (frame == null) {
                    if (feedbackMonitoring) {
                        _feedbackDetection.value = feedbackDetector.reset()
                    }
                    return@collectLatest
                }
                accumulator.add(frame)
                if (feedbackMonitoring) {
                    val wasDetected = _feedbackDetection.value.detected
                    val detection = feedbackDetector.update(frame)
                    _feedbackDetection.value = detection
                    if (detection.detected && !wasDetected) maybeRecordFeedback(detection)
                }
            }
        }
    }

    fun selectInternalMicrophone() {
        viewModelScope.launch {
            report(
                repository.selectMicrophone(
                    MicrophoneSelection(
                        kind = MicrophoneKind.INTERNAL,
                        deviceId = "android-internal-microphone",
                        displayName = "Microfone interno",
                        sampleRateHz = 48_000,
                        bitDepth = 16,
                        rawCaptureSupported = false,
                    ),
                ),
            )
        }
    }

    fun selectMicrophone(selection: MicrophoneSelection, clearDependentData: Boolean = false) {
        viewModelScope.launch { report(repository.selectMicrophone(selection, clearDependentData)) }
    }

    fun selectMicrophoneAndStartCapture(
        selection: MicrophoneSelection,
        preferredInputDeviceId: Int? = selection.deviceId.removePrefix("android-audio-device-").toIntOrNull(),
        onStarted: () -> Unit = {},
        feedback: Boolean = false,
    ) {
        audioEngine.quiesceAnalysisImmediately()
        val request = captureRevision.incrementAndGet()
        _captureStartState.value = CaptureStartState.Pending
        accumulator.clear()
        captureStartedAt = clock()
        feedbackMonitoring = feedback
        _feedbackDetection.value = feedbackDetector.reset()
        viewModelScope.launch {
            if (captureRevision.get() != request) return@launch
            val selectionResult = repository.selectMicrophone(selection)
            report(selectionResult)
            if (selectionResult !is RuntimeResult.Saved) {
                if (captureRevision.get() == request) {
                    _captureStartState.value = CaptureStartState.Error(
                        when (selectionResult) {
                            is RuntimeResult.Rejected -> selectionResult.reason
                            is RuntimeResult.StorageFailure -> selectionResult.reason
                            is RuntimeResult.Saved -> "Não foi possível selecionar a entrada de áudio."
                        },
                    )
                }
                return@launch
            }
            // Persistence is a suspension point. A lifecycle stop or newer selection may have
            // invalidated this command while the commit was in flight; never reopen capture.
            if (captureRevision.get() != request) return@launch
            audioEngine.startAnalysis(
                AudioAnalysisConfig(
                    preferredInputDeviceId = preferredInputDeviceId,
                    requireBuiltInMicrophone = selection.kind == MicrophoneKind.INTERNAL,
                ),
            ).onSuccess {
                if (captureRevision.get() == request) {
                    _captureStartState.value = CaptureStartState.Idle
                    onStarted()
                }
            }.onFailure {
                if (captureRevision.get() == request) {
                    val reason = it.message ?: "Não foi possível iniciar o microfone selecionado."
                    _message.value = reason
                    _captureStartState.value = CaptureStartState.Error(reason)
                }
            }
        }
    }

    fun startCapture(feedback: Boolean = false) {
        audioEngine.quiesceAnalysisImmediately()
        val request = captureRevision.incrementAndGet()
        _captureStartState.value = CaptureStartState.Pending
        accumulator.clear()
        captureStartedAt = clock()
        feedbackMonitoring = feedback
        _feedbackDetection.value = feedbackDetector.reset()
        val preferredInputDeviceId = runtimeState.value.microphone
            ?.deviceId
            ?.removePrefix("android-audio-device-")
            ?.toIntOrNull()
        val requireBuiltInMicrophone = runtimeState.value.microphone?.kind == MicrophoneKind.INTERNAL
        viewModelScope.launch {
            if (captureRevision.get() != request) return@launch
            audioEngine.startAnalysis(
                AudioAnalysisConfig(
                    preferredInputDeviceId = preferredInputDeviceId,
                    requireBuiltInMicrophone = requireBuiltInMicrophone,
                ),
            ).onSuccess {
                if (captureRevision.get() == request) _captureStartState.value = CaptureStartState.Idle
            }.onFailure {
                if (captureRevision.get() == request) {
                    val reason = it.message ?: "Não foi possível iniciar o microfone."
                    _message.value = reason
                    _captureStartState.value = CaptureStartState.Error(reason)
                }
            }
        }
    }

    /** Ensures first-run feedback detection has a durable microphone identity before recording. */
    fun startFeedbackCapture() {
        val selected = runtimeState.value.microphone
        if (selected != null) {
            startCapture(feedback = true)
            return
        }
        selectMicrophoneAndStartCapture(
            selection = MicrophoneSelection(
                kind = MicrophoneKind.INTERNAL,
                deviceId = "android-internal-microphone",
                displayName = "Microfone interno",
                sampleRateHz = 48_000,
                bitDepth = 16,
                rawCaptureSupported = false,
            ),
            preferredInputDeviceId = null,
            feedback = true,
        )
    }

    fun startGainStagingCapture() {
        startSelectedOrInternalCapture()
    }

    fun startInputLevelCapture() {
        if (inputLevelMonitoring && analyzerState.value is AudioAnalyzerState.Running) return
        inputLevelMonitoring = true
        _inputLevelHistory.value = inputLevelMonitor.clear()
        startSelectedOrInternalCapture()
    }

    /** Forces a new analysis session, including when Android still reports a frozen one as running. */
    fun restartInputLevelCapture() {
        inputLevelMonitoring = false
        stopCapture()
        startInputLevelCapture()
    }

    fun stopInputLevelCapture() {
        if (!inputLevelMonitoring) {
            stopCapture()
            return
        }
        inputLevelMonitoring = false
        val running = analyzerState.value as? AudioAnalyzerState.Running
        val snapshot = inputLevelMonitor.snapshot(running?.sessionId)
        val microphone = runtimeState.value.microphone
        if (running != null && microphone != null && snapshot.samples.size >= 5) {
            val samples = snapshot.samples
            val durationMillis = ((samples.last().capturedAtNanos - samples.first().capturedAtNanos)
                .coerceAtLeast(0L) / 1_000_000L)
            val meanPower: (List<Float>) -> Double = { levels ->
                10.0 * log10(max(levels.sumOf { 10.0.pow(it.toDouble() / 10.0) } / levels.size, 1e-12))
            }
            val ended = clock()
            val session = InputLevelSession(
                id = UUID.randomUUID().toString(),
                microphoneDeviceId = microphone.deviceId,
                actualInputDeviceId = running.input.deviceId,
                inputDeviceName = running.input.deviceName,
                audioSourceName = running.input.audioSourceName,
                unprocessedCapture = running.input.unprocessedCapture,
                startedAtEpochMillis = (ended - durationMillis).coerceAtLeast(1L),
                endedAtEpochMillis = ended,
                sampleCount = samples.size,
                averageRmsDbfs = meanPower(samples.map { it.rmsDbFs }),
                minimumRmsDbfs = samples.minOf { it.rmsDbFs.toDouble() },
                maximumRmsDbfs = samples.maxOf { it.rmsDbFs.toDouble() },
                maximumPeakDbfs = samples.maxOf { it.peakDbFs.toDouble() },
                averageBassDbfs = meanPower(samples.map { it.bands.bassDbFs }),
                averageMidDbfs = meanPower(samples.map { it.bands.midDbFs }),
                averageTrebleDbfs = meanPower(samples.map { it.bands.trebleDbFs }),
            )
            pendingInputLevelSession = session
            saveInputLevelSession(session)
        }
        stopCapture()
    }

    fun clearInputLevelHistory() {
        viewModelScope.launch {
            inputLevelPersistenceMutex.withLock {
                _inputLevelPersistenceState.value = InputLevelPersistenceState.Working(InputLevelOperation.CLEAR)
                val result = repository.clearInputLevelSessions()
                report(result)
                if (result is RuntimeResult.Saved) {
                    pendingInputLevelSession = null
                    _inputLevelHistory.value = inputLevelMonitor.clear()
                    _inputLevelPersistenceState.value = InputLevelPersistenceState.Succeeded(InputLevelOperation.CLEAR)
                } else {
                    _inputLevelPersistenceState.value = InputLevelPersistenceState.Error(InputLevelOperation.CLEAR, result.failureReason())
                }
            }
        }
    }

    private fun saveInputLevelSession(session: InputLevelSession) {
        viewModelScope.launch {
            inputLevelPersistenceMutex.withLock {
                _inputLevelPersistenceState.value = InputLevelPersistenceState.Working(InputLevelOperation.SAVE)
                val result = repository.saveInputLevelSession(session)
                report(result)
                if (result is RuntimeResult.Saved) {
                    if (pendingInputLevelSession?.id == session.id) pendingInputLevelSession = null
                    _inputLevelPersistenceState.value = InputLevelPersistenceState.Succeeded(InputLevelOperation.SAVE)
                } else {
                    pendingInputLevelSession = session
                    _inputLevelPersistenceState.value = InputLevelPersistenceState.Error(InputLevelOperation.SAVE, result.failureReason())
                }
            }
        }
    }

    fun retryInputLevelPersistence() {
        val state = _inputLevelPersistenceState.value as? InputLevelPersistenceState.Error ?: return
        if (state.operation == InputLevelOperation.CLEAR) clearInputLevelHistory()
        else pendingInputLevelSession?.let(::saveInputLevelSession)
    }

    private fun RuntimeResult<*>.failureReason(): String = when (this) {
        is RuntimeResult.Rejected -> reason
        is RuntimeResult.StorageFailure -> reason
        is RuntimeResult.Saved -> ""
    }

    /** Starts the persisted input, selecting the phone microphone only on a true first run. */
    fun startVoiceSupportCapture() {
        startSelectedOrInternalCapture()
    }

    private fun startSelectedOrInternalCapture() {
        val selected = runtimeState.value.microphone
        if (selected == null) {
            selectMicrophoneAndStartCapture(
                MicrophoneSelection(
                    kind = MicrophoneKind.INTERNAL,
                    deviceId = "android-internal-microphone",
                    displayName = "Microfone interno",
                    sampleRateHz = 48_000,
                    bitDepth = 16,
                    rawCaptureSupported = false,
                ),
                preferredInputDeviceId = null,
            )
        } else {
            startCapture()
        }
    }

    fun stopCapture() {
        val request = captureRevision.incrementAndGet()
        _captureStartState.value = CaptureStartState.Idle
        feedbackMonitoring = false
        _feedbackDetection.value = feedbackDetector.reset()
        audioEngine.quiesceAnalysisImmediately()
        viewModelScope.launch {
            if (captureRevision.get() == request) audioEngine.stopAnalysis()
        }
    }

    fun saveMicrophoneCalibration(
        clearMeasurements: Boolean = false,
        onSaved: () -> Unit = {},
    ) {
        if (_calibrationSaveState.value is CalibrationSaveState.Saving) return
        _calibrationSaveState.value = CalibrationSaveState.Saving
        viewModelScope.launch {
            val microphone = runtimeState.value.microphone
            val snapshot = accumulator.snapshot()
            if (microphone == null) {
                calibrationSaveFailed("Selecione um microfone antes de calibrar.")
                return@launch
            }
            if (snapshot == null) {
                calibrationSaveFailed("Ainda não há áudio suficiente para salvar a calibração.")
                return@launch
            }
            snapshot.calibrationRejectionReason()?.let { reason ->
                calibrationSaveFailed(reason)
                return@launch
            }
            val result = repository.saveMicrophoneCalibration(
                    MicrophoneCalibration(
                        id = UUID.randomUUID().toString(),
                        microphoneDeviceId = microphone.deviceId,
                        measuredAtEpochMillis = clock(),
                        noiseFloorDbfs = snapshot.averageRmsDbFs,
                        response = snapshot.spectrum,
                    ),
                    clearMeasurements = clearMeasurements,
                )
            report(result)
            if (result is RuntimeResult.Saved) {
                _calibrationSaveState.value = CalibrationSaveState.Saved
                audioEngine.stopAnalysis()
                onSaved()
            } else {
                val failureReason = when (result) {
                    is RuntimeResult.Rejected -> result.reason
                    is RuntimeResult.StorageFailure -> result.reason
                    is RuntimeResult.Saved -> "Não foi possível salvar a calibração."
                }
                calibrationSaveFailed(failureReason)
            }
        }
    }

    fun clearCalibrationSaveState() {
        _calibrationSaveState.value = CalibrationSaveState.Idle
    }

    fun saveGainStagingSession(session: GainStagingSession) {
        if (_gainStagingSaveState.value is GainStagingSaveState.Saving) return
        _gainStagingSaveState.value = GainStagingSaveState.Saving
        viewModelScope.launch {
            val result = repository.saveGainStagingSession(session)
            report(result)
            _gainStagingSaveState.value = when (result) {
                is RuntimeResult.Saved -> {
                    audioEngine.quiesceAnalysisImmediately()
                    audioEngine.stopAnalysis()
                    GainStagingSaveState.Saved
                }
                is RuntimeResult.Rejected -> GainStagingSaveState.Error(result.reason)
                is RuntimeResult.StorageFailure -> GainStagingSaveState.Error(result.reason)
            }
        }
    }

    fun clearGainStagingSaveState() {
        _gainStagingSaveState.value = GainStagingSaveState.Idle
    }

    fun saveMeasurement(position: MeasurementPosition, onResult: (Boolean) -> Unit = {}) {
        if (!measurementSaveGate.compareAndSet(false, true)) {
            _message.value = "A medição deste ponto já está sendo salva."
            onResult(false)
            return
        }
        _measurementSaving.value = true
        val state = runtimeState.value
        val microphone = state.microphone
        val snapshot = accumulator.snapshot()
        if (microphone == null || snapshot == null) {
            _message.value = "Selecione o microfone e capture áudio antes de salvar este ponto."
            finishMeasurementSave(false, onResult)
            return
        }
        snapshot.coverageRejectionReason()?.let {
            _message.value = it
            finishMeasurementSave(false, onResult)
            return
        }
        val analyzer = analyzerState.value as? AudioAnalyzerState.Running
        val generator = generatorState.value as? SignalGeneratorState.Running
        if (analyzer == null || generator?.config?.signal != TestSignal.PinkNoise || !generator.config.coverageCoded ||
            kotlin.math.abs(generator.config.levelDbFs - CoverageMapCalculator.REQUIRED_SIGNAL_LEVEL_DBFS.toFloat()) > .1f
        ) {
            _message.value = "Mantenha o ruído rosa do app em -18 dBFS durante toda a medição."
            finishMeasurementSave(false, onResult)
            return
        }
        val baseline = coverageBaselineLevelDbfs
        if (baseline == null || snapshot.averageRmsDbFs - baseline < 6.0) {
            _message.value = "O ruído rosa precisa ficar pelo menos 6 dB acima do ambiente. Aumente o PA com segurança."
            finishMeasurementSave(false, onResult)
            return
        }
        val pinkScore = snapshot.pinkNoiseMatchScore()
        if (pinkScore < .65) {
            _message.value = "O áudio capturado não tem assinatura suficiente de ruído rosa vindo do PA."
            finishMeasurementSave(false, onResult)
            return
        }
        val codedEvidence = snapshot.codedStimulusEvidence(generator.startedAtNanos)
        if (codedEvidence.correlation < .55 || codedEvidence.onOffDeltaDb < .7) {
            _message.value = "O microfone não confirmou o código do ruído rosa enviado pelo app. Confira a ligação com a mesa/PA."
            finishMeasurementSave(false, onResult)
            return
        }
        if (generator.outputDeviceType == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER || generator.systemVolumePercent <= 0) {
            _message.value = "Conecte a saída do celular à mesa; o alto-falante interno não mede a cobertura do PA."
            finishMeasurementSave(false, onResult)
            return
        }
        val sessionId = coverageSessionId
            ?: state.measurements.firstOrNull()?.coverageSessionId
            ?: UUID.randomUUID().toString().also { coverageSessionId = it }
        viewModelScope.launch {
            val result = runCatching { repository.saveMeasurement(
                AcousticMeasurement(
                    id = UUID.randomUUID().toString(),
                    position = position,
                    microphoneDeviceId = microphone.deviceId,
                    calibrationId = state.microphoneCalibration?.id,
                    measuredAtEpochMillis = clock(),
                    durationMillis = (clock() - captureStartedAt).coerceAtLeast(1L),
                    inputLevelDbfs = snapshot.averageRmsDbFs,
                    spectrum = snapshot.spectrum,
                    coverageSessionId = sessionId,
                    testSignal = CoverageMapCalculator.REQUIRED_SIGNAL,
                    testSignalLevelDbfs = CoverageMapCalculator.REQUIRED_SIGNAL_LEVEL_DBFS,
                    normalizedX = position.normalizedX,
                    normalizedY = position.normalizedY,
                    captureSessionId = analyzer.sessionId,
                    actualInputDeviceId = analyzer.input.deviceId,
                    actualInputDeviceType = analyzer.input.deviceType,
                    inputDeviceName = analyzer.input.deviceName,
                    audioSourceName = analyzer.input.audioSourceName,
                    unprocessedCapture = analyzer.input.unprocessedCapture,
                    activePreprocessing = analyzer.input.activePreprocessing,
                    sampleRateHz = analyzer.frame?.sampleRateHz ?: microphone.sampleRateHz,
                    frameCount = snapshot.frameCount,
                    maximumPeakDbfs = snapshot.maximumPeakDbFs,
                    minimumRmsDbfs = snapshot.minimumRmsDbFs,
                    maximumRmsDbfs = snapshot.maximumRmsDbFs,
                    stabilityDb = snapshot.maximumRmsDbFs - snapshot.minimumRmsDbFs,
                    baselineLevelDbfs = baseline,
                    signalToBaselineDb = snapshot.averageRmsDbFs - baseline,
                    pinkNoiseMatchScore = pinkScore,
                    stimulusCorrelationScore = codedEvidence.correlation,
                    stimulusModulationDeltaDb = codedEvidence.onOffDeltaDb,
                    outputDeviceId = generator.outputDeviceId,
                    outputDeviceType = generator.outputDeviceType,
                    outputDeviceName = generator.outputDeviceName,
                    systemVolumePercent = generator.systemVolumePercent,
                ),
            ) }.getOrElse { error ->
                _message.value = error.message ?: "Falha inesperada ao salvar a medição."
                finishMeasurementSave(false, onResult)
                return@launch
            }
            report(result)
            if (result is RuntimeResult.Saved) {
                audioEngine.stopAnalysis()
                finishMeasurementSave(true, onResult)
            } else {
                finishMeasurementSave(false, onResult)
            }
        }
    }

    private fun finishMeasurementSave(saved: Boolean, onResult: (Boolean) -> Unit) {
        measurementSaveGate.set(false)
        _measurementSaving.value = false
        onResult(saved)
    }

    fun startNewCoverageSession(onReady: () -> Unit = {}) {
        viewModelScope.launch {
            when (val result = repository.clearMeasurements()) {
                is RuntimeResult.Saved -> {
                    coverageSessionId = UUID.randomUUID().toString()
                    coverageBaselineLevelDbfs = null
                    onReady()
                }
                is RuntimeResult.Rejected -> _message.value = result.reason
                is RuntimeResult.StorageFailure -> _message.value = result.reason
            }
        }
    }

    /** Captures the ambient baseline, then starts the fixed coverage stimulus without restarting input. */
    fun beginCoverageStimulus() {
        if (generatorState.value is SignalGeneratorState.Running) return
        val baseline = accumulator.snapshot()
        if (baseline == null || baseline.frameCount < 10 || baseline.durationMillis < 1_000L) {
            _message.value = "Aguarde o microfone medir o ambiente antes de iniciar o ruído rosa."
            return
        }
        coverageBaselineLevelDbfs = baseline.averageRmsDbFs
        accumulator.clear()
        captureStartedAt = clock()
        startSignal(TestSignal.PinkNoise, CoverageMapCalculator.REQUIRED_SIGNAL_LEVEL_DBFS.toFloat(), coverageCoded = true)
    }

    fun startSignal(signal: TestSignal, levelDbFs: Float, coverageCoded: Boolean = false) {
        signalLevelJob?.cancel()
        val request = signalCommandRevision.incrementAndGet()
        // Latest intent wins immediately, including while an older start is still doing I/O.
        audioEngine.quiesceSignalImmediately()
        viewModelScope.launch {
            signalCommandMutex.withLock {
                if (signalCommandRevision.get() != request) return@withLock
                audioEngine.startSignal(SignalGeneratorConfig(signal, levelDbFs, coverageCoded)).onFailure {
                    if (signalCommandRevision.get() == request) {
                        _message.value = it.message ?: "Não foi possível reproduzir o sinal."
                    }
                }
                // The next intent cannot enter this mutex until this stale output is silenced.
                if (signalCommandRevision.get() != request) {
                    audioEngine.quiesceSignalImmediately()
                    audioEngine.stopSignal()
                }
            }
        }
    }

    fun stopSignal() {
        signalLevelJob?.cancel()
        val request = signalCommandRevision.incrementAndGet()
        // Never wait behind a pending start before muting the physical AudioTrack.
        audioEngine.quiesceSignalImmediately()
        viewModelScope.launch {
            signalCommandMutex.withLock {
                if (signalCommandRevision.get() == request) {
                    audioEngine.stopSignal()
                }
            }
        }
    }

    fun updateSignalLevel(levelDbFs: Float) {
        val request = signalCommandRevision.get()
        signalLevelJob?.cancel()
        signalLevelJob = viewModelScope.launch {
            signalCommandMutex.withLock {
                if (signalCommandRevision.get() != request) return@withLock
                audioEngine.updateSignalLevelDbFs(levelDbFs).onFailure {
                    if (signalCommandRevision.get() == request) {
                        _message.value = it.message ?: "Não foi possível alterar o nível do sinal."
                    }
                }
            }
        }
    }

    /** Fail-safe used by the Activity lifecycle so no capture or test signal survives backgrounding. */
    fun stopAllAudio() {
        signalLevelJob?.cancel()
        val captureStopRequest = captureRevision.incrementAndGet()
        val signalStopRequest = signalCommandRevision.incrementAndGet()
        feedbackMonitoring = false
        _feedbackDetection.value = feedbackDetector.reset()
        audioEngine.quiesceSignalImmediately()
        audioEngine.quiesceAnalysisImmediately()
        viewModelScope.launch {
            // Configuration changes can resume the new Activity and start a fresh audio session
            // before this asynchronous cleanup gets the mutex. Never let the old Activity's
            // delayed stop tear down that newer, explicitly requested session.
            if (captureRevision.get() == captureStopRequest) audioEngine.stopAnalysis()
            signalCommandMutex.withLock {
                if (signalCommandRevision.get() == signalStopRequest) audioEngine.stopSignal()
            }
        }
    }

    fun saveEq15(bands: List<EqBandGain>, enabled: Boolean = true, onSaved: () -> Unit = {}) {
        saveEq15Settings(Eq15Settings(enabled, bands), onSaved)
    }

    fun saveSmartEq15(recommendation: SmartEqRecommendation, onSaved: () -> Unit = {}) {
        if (!recommendation.applicable || recommendation.sessionId == null) {
            _eq15SaveState.value = Eq15SaveState.Error("Complete 7 medições válidas antes de salvar a recomendação.")
            return
        }
        val sourceFirst = runtimeState.value.measurements.firstOrNull { it.id in recommendation.sourceMeasurementIds }
            ?: run { _eq15SaveState.value = Eq15SaveState.Error("As medições da recomendação não estão mais disponíveis."); return }
        saveEq15Settings(
            Eq15Settings(
                enabled = true,
                bands = recommendation.gains,
                origin = Eq15Origin.SMART_RECOMMENDATION,
                sourceMeasurementIds = recommendation.sourceMeasurementIds,
                sourceCoverageSessionId = recommendation.sessionId,
                recommendationAlgorithm = "SMART_EQ_CUT_ONLY_V1",
                recommendationConfidence = recommendation.confidence,
                sourceResponse = recommendation.relativeResponse,
                sourceErrorDb = recommendation.errorDb,
                sourceMicrophoneDeviceId = sourceFirst.microphoneDeviceId,
                sourceCalibrationId = sourceFirst.calibrationId,
                sourceInputDeviceId = sourceFirst.actualInputDeviceId,
                sourceOutputDeviceId = sourceFirst.outputDeviceId,
                sourceSignalLevelDbfs = sourceFirst.testSignalLevelDbfs,
                sourceProtocolFingerprint = SmartEqAdvisor.protocolFingerprint(sourceFirst),
            ),
            onSaved,
        )
    }

    private fun saveEq15Settings(settings: Eq15Settings, onSaved: () -> Unit) {
        if (_eq15SaveState.value is Eq15SaveState.Saving) return
        pendingEq15Settings = settings
        _eq15SaveState.value = Eq15SaveState.Saving
        viewModelScope.launch {
            eq15SaveMutex.withLock {
                val result = repository.saveEq15(settings)
                report(result)
                when (result) {
                    is RuntimeResult.Saved -> { pendingEq15Settings = null; _eq15SaveState.value = Eq15SaveState.Saved; onSaved() }
                    is RuntimeResult.Rejected -> _eq15SaveState.value = Eq15SaveState.Error(result.reason)
                    is RuntimeResult.StorageFailure -> _eq15SaveState.value = Eq15SaveState.Error(result.reason)
                }
            }
        }
    }

    fun retryEq15Save() {
        val settings = pendingEq15Settings ?: return
        if (_eq15SaveState.value !is Eq15SaveState.Error) return
        saveEq15Settings(settings) {}
    }

    fun clearEq15SaveState() {
        if (_eq15SaveState.value !is Eq15SaveState.Saving) _eq15SaveState.value = Eq15SaveState.Idle
    }

    fun restorePreviousEq15() {
        if (_eq15SaveState.value is Eq15SaveState.Saving) return
        _eq15SaveState.value = Eq15SaveState.Saving
        viewModelScope.launch {
            val result = repository.restorePreviousEq15()
            report(result)
            _eq15SaveState.value = when (result) {
                is RuntimeResult.Saved -> Eq15SaveState.Restored
                is RuntimeResult.Rejected -> Eq15SaveState.Error(result.reason)
                is RuntimeResult.StorageFailure -> Eq15SaveState.Error(result.reason)
            }
        }
    }

    fun saveCrossover(currentHz: Double, recommendedHz: Double? = null) {
        viewModelScope.launch { report(repository.saveCrossover(currentHz, recommendedHz)) }
    }

    fun saveDelay(currentMs: Double, recommendedMs: Double? = null) {
        viewModelScope.launch { report(repository.saveDelay(currentMs, recommendedMs)) }
    }

    fun saveSubLevel(currentDb: Double, recommendedDb: Double? = null) {
        viewModelScope.launch { report(repository.saveSubLevel(currentDb, recommendedDb)) }
    }

    fun saveChannelEq(settings: ChannelEqSettings) {
        viewModelScope.launch { report(repository.saveChannelEq(settings)) }
    }

    fun activateProfile(profileId: String) {
        viewModelScope.launch { report(repository.activateProfile(profileId)) }
    }

    fun createProfile(name: String, kind: SoundProfileKind) {
        viewModelScope.launch { report(repository.createProfile(name, kind)) }
    }

    fun saveOrUpdateProfile(name: String, kind: SoundProfileKind) {
        viewModelScope.launch {
            val existing = runtimeState.value.profiles.firstOrNull { it.name.equals(name, ignoreCase = true) }
            report(
                if (existing == null) repository.createProfile(name, kind)
                else repository.updateProfileFromCurrent(existing.id, name),
            )
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { report(repository.setNotificationsEnabled(enabled)) }
    }

    fun generateFinalReport(churchName: String) {
        viewModelScope.launch { report(repository.generateFinalReport(churchName)) }
    }

    fun clearFeedbackIncidents() {
        val generation = cancelPendingFeedbackWrites()
        viewModelScope.launch {
            feedbackPersistenceMutex.withLock {
                if (feedbackWriteGeneration.get() == generation) report(repository.clearFeedbackIncidents())
            }
        }
    }

    fun recoverLocalStorage() {
        val generation = cancelPendingFeedbackWrites()
        viewModelScope.launch {
            feedbackPersistenceMutex.withLock {
                if (feedbackWriteGeneration.get() == generation) report(repository.clearAllRuntimeData())
            }
        }
    }

    fun retryUnsavedFeedbackIncidents() {
        if (pendingFeedbackWrites.isEmpty()) return
        val generation = feedbackWriteGeneration.get()
        viewModelScope.launch {
            feedbackPersistenceMutex.withLock {
                if (feedbackWriteGeneration.get() != generation) return@withLock
                val retrying = buildList {
                    while (pendingFeedbackWrites.isNotEmpty()) add(pendingFeedbackWrites.removeFirst())
                }
                var lastFailure: String? = null
                retrying.forEach { write ->
                    if (feedbackWriteGeneration.get() != generation) return@forEach
                    when (val result = write()) {
                        is RuntimeResult.Saved -> Unit
                        is RuntimeResult.Rejected -> lastFailure = result.reason
                        is RuntimeResult.StorageFailure -> { pendingFeedbackWrites.addLast(write); lastFailure = result.reason }
                    }
                }
                _unsavedFeedbackIncidentCount.value = pendingFeedbackWrites.size
                _feedbackPersistenceError.value = lastFailure
            }
        }
    }

    private fun cancelPendingFeedbackWrites(): Long {
        val generation = feedbackWriteGeneration.incrementAndGet()
        pendingFeedbackWrites.clear()
        _unsavedFeedbackIncidentCount.value = 0
        _feedbackPersistenceError.value = null
        return generation
    }

    fun clearMessage() { _message.value = null }

    fun clearCaptureStartState() { _captureStartState.value = CaptureStartState.Idle }

    private fun calibrationSaveFailed(reason: String) {
        _message.value = reason
        _calibrationSaveState.value = CalibrationSaveState.Error(reason)
    }

    private fun maybeRecordFeedback(detection: FeedbackDetectionState) {
        val frequency = detection.frequencyHz?.toDouble() ?: return
        val level = detection.levelDbFs ?: return
        val prominence = detection.prominenceDb ?: return
        val running = analyzerState.value as? AudioAnalyzerState.Running ?: return
        val microphone = runtimeState.value.microphone ?: return
        if (detection.clipping) return
        val occurredAt = clock()
        val write: suspend () -> RuntimeResult<FeedbackIncident> = {
            repository.recordFeedbackIncident(
                    frequencyHz = frequency,
                    channelId = null,
                    severity = when {
                        detection.confidencePercent >= 90 && level > -12f -> FeedbackSeverity.CRITICAL
                        detection.confidencePercent >= 75 -> FeedbackSeverity.WARNING
                        else -> FeedbackSeverity.NOTICE
                    },
                    captureSessionId = "$processCaptureIdentity-${running.sessionId}",
                    microphoneDeviceId = microphone.deviceId,
                    actualInputDeviceId = running.input.deviceId,
                    inputDeviceName = running.input.deviceName,
                    audioSourceName = running.input.audioSourceName,
                    unprocessedCapture = running.input.unprocessedCapture,
                    activePreprocessing = running.input.activePreprocessing,
                    levelDbFs = level.toDouble(),
                    prominenceDb = prominence.toDouble(),
                    confidencePercent = detection.confidencePercent,
                    occurredAtEpochMillis = occurredAt,
                )
        }
        val generation = feedbackWriteGeneration.get()
        viewModelScope.launch {
            feedbackPersistenceMutex.withLock {
                if (feedbackWriteGeneration.get() != generation) return@withLock
                when (val result = write()) {
                    is RuntimeResult.Saved -> Unit
                    is RuntimeResult.Rejected -> _feedbackPersistenceError.value = result.reason
                    is RuntimeResult.StorageFailure -> {
                        if (feedbackWriteGeneration.get() == generation) {
                            pendingFeedbackWrites.addLast(write)
                            _unsavedFeedbackIncidentCount.value = pendingFeedbackWrites.size
                            _feedbackPersistenceError.value = result.reason
                        }
                    }
                }
            }
        }
    }

    private fun report(result: RuntimeResult<*>) {
        _message.value = when (result) {
            is RuntimeResult.Saved -> null
            is RuntimeResult.Rejected -> result.reason
            is RuntimeResult.StorageFailure -> result.reason
        }
    }

    override fun onCleared() {
        // The application container owns this process-wide engine. Stop active work here, but do
        // not close the singleton permanently; a recreated Activity/ViewModel must be able to use it.
        kotlinx.coroutines.runBlocking { audioEngine.stopAll() }
        super.onCleared()
    }

    class Factory(
        private val repository: ChurchSoundRuntimeRepository,
        private val audioEngine: ChurchAudioEngine,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SoundRuntimeViewModel(repository, audioEngine) as T
    }
}

internal data class SpectrumSnapshot(
    val averageRmsDbFs: Double,
    val spectrum: List<SpectrumBin>,
    val frameCount: Int,
    val durationMillis: Long,
    val maximumPeakDbFs: Double,
    val minimumRmsDbFs: Double,
    val maximumRmsDbFs: Double,
    val capturedAtNanos: List<Long>,
    val temporalRmsDbFs: List<Double>,
)

internal data class CodedStimulusEvidence(val correlation: Double, val onOffDeltaDb: Double)

internal fun SpectrumSnapshot.codedStimulusEvidence(startedAtNanos: Long): CodedStimulusEvidence {
    if (capturedAtNanos.size != temporalRmsDbFs.size || capturedAtNanos.size < 40) return CodedStimulusEvidence(0.0, 0.0)
    var best = CodedStimulusEvidence(0.0, 0.0)
    // Acoustic and Android I/O latency varies; search a bounded physical delay without changing the code.
    for (lagMillis in 0L..1_000L step 25L) {
        val pairs = capturedAtNanos.indices.mapNotNull { index ->
            val elapsed = capturedAtNanos[index] - startedAtNanos - lagMillis * 1_000_000L
            if (elapsed < 0L) null else (if (CoverageStimulusPattern.isOnAtElapsedNanos(elapsed)) 1.0 else 0.0) to temporalRmsDbFs[index]
        }
        val on = pairs.filter { it.first == 1.0 }.map { it.second }
        val off = pairs.filter { it.first == 0.0 }.map { it.second }
        if (on.size < 12 || off.size < 12) continue
        val xMean = pairs.map { it.first }.average()
        val yMean = pairs.map { it.second }.average()
        val numerator = pairs.sumOf { (it.first - xMean) * (it.second - yMean) }
        val xEnergy = pairs.sumOf { (it.first - xMean) * (it.first - xMean) }
        val yEnergy = pairs.sumOf { (it.second - yMean) * (it.second - yMean) }
        val correlation = if (xEnergy > 0.0 && yEnergy > 0.0) numerator / kotlin.math.sqrt(xEnergy * yEnergy) else 0.0
        val evidence = CodedStimulusEvidence(correlation.coerceIn(-1.0, 1.0), on.average() - off.average())
        if (evidence.correlation > best.correlation) best = evidence
    }
    return best
}

internal fun SpectrumSnapshot.coverageRejectionReason(): String? = when {
    frameCount < CoverageMapCalculator.REQUIRED_FRAME_COUNT || durationMillis < CoverageMapCalculator.REQUIRED_DURATION_MILLIS ->
        "Capture pelo menos 8 segundos de ruído rosa estável."
    maximumPeakDbFs >= -.5 -> "A entrada saturou (clipping). Reduza o nível e refaça este ponto."
    averageRmsDbFs <= -90.0 -> "Não há sinal útil do PA. Confira a rota do ruído rosa."
    maximumRmsDbFs - minimumRmsDbFs > CoverageMapCalculator.MAX_STABILITY_DB ->
        "O nível variou mais de 3 dB. Pause outros sons e mantenha os ganhos fixos."
    else -> calibrationRejectionReason()
}

internal fun SpectrumSnapshot.pinkNoiseMatchScore(): Double {
    val usable = spectrum.filter { it.frequencyHz in 80.0..10_000.0 && it.levelDb.isFinite() }
    if (usable.size < 12) return 0.0
    val sorted = usable.map(SpectrumBin::levelDb).sorted()
    val median = sorted[sorted.size / 2]
    val broadbandFraction = usable.count { kotlin.math.abs(it.levelDb - median) <= 15.0 }.toDouble() / usable.size
    val narrowPeakPenalty = if (usable.maxOf { it.levelDb } - median > 18.0) .35 else 0.0
    return (broadbandFraction - narrowPeakPenalty).coerceIn(0.0, 1.0)
}

sealed interface CalibrationSaveState {
    data object Idle : CalibrationSaveState
    data object Saving : CalibrationSaveState
    data object Saved : CalibrationSaveState
    data class Error(val reason: String) : CalibrationSaveState
}

sealed interface GainStagingSaveState {
    data object Idle : GainStagingSaveState
    data object Saving : GainStagingSaveState
    data object Saved : GainStagingSaveState
    data class Error(val reason: String) : GainStagingSaveState
}

sealed interface Eq15SaveState {
    data object Idle : Eq15SaveState
    data object Saving : Eq15SaveState
    data object Saved : Eq15SaveState
    data object Restored : Eq15SaveState
    data class Error(val reason: String) : Eq15SaveState
}

enum class InputLevelOperation { SAVE, CLEAR }

sealed interface InputLevelPersistenceState {
    data object Idle : InputLevelPersistenceState
    data class Working(val operation: InputLevelOperation) : InputLevelPersistenceState
    data class Succeeded(val operation: InputLevelOperation) : InputLevelPersistenceState
    data class Error(val operation: InputLevelOperation, val reason: String) : InputLevelPersistenceState
}

sealed interface CaptureStartState {
    data object Idle : CaptureStartState
    data object Pending : CaptureStartState
    data class Error(val reason: String) : CaptureStartState
}

internal fun SpectrumSnapshot.calibrationRejectionReason(): String? = when {
    frameCount < 20 || durationMillis < 1_500L ->
        "Capture pelo menos 1,5 segundo de áudio estável antes de salvar."
    maximumPeakDbFs >= -0.5 ->
        "O sinal saturou (clipping). Reduza o nível ou afaste a fonte sonora e tente novamente."
    averageRmsDbFs <= -100.0 ->
        "O microfone não recebeu sinal útil. Produza algum som e tente novamente."
    !averageRmsDbFs.isFinite() || !maximumPeakDbFs.isFinite() ||
        spectrum.isEmpty() || spectrum.any { !it.frequencyHz.isFinite() || !it.levelDb.isFinite() } ->
        "A captura contém dados inválidos. Reinicie a medição."
    else -> null
}

internal class SpectrumAccumulator {
    private var frameCount = 0
    private var rmsPowerSum = 0.0
    private var frequencies = DoubleArray(0)
    private var bandPowerSums = DoubleArray(0)
    private var firstCapturedAtNanos = 0L
    private var lastCapturedAtNanos = 0L
    private var maximumPeakDbFs = -120.0
    private var minimumRmsDbFs = 0.0
    private var maximumRmsDbFs = -120.0
    private val capturedAtNanos = mutableListOf<Long>()
    private val temporalRmsDbFs = mutableListOf<Double>()

    @Synchronized
    fun clear() {
        frameCount = 0
        rmsPowerSum = 0.0
        frequencies = DoubleArray(0)
        bandPowerSums = DoubleArray(0)
        firstCapturedAtNanos = 0L
        lastCapturedAtNanos = 0L
        maximumPeakDbFs = -120.0
        minimumRmsDbFs = 0.0
        maximumRmsDbFs = -120.0
        capturedAtNanos.clear()
        temporalRmsDbFs.clear()
    }

    @Synchronized
    fun add(frame: AudioAnalysisFrame) {
        if (frequencies.size != frame.spectrum.size) {
            frequencies = DoubleArray(frame.spectrum.size) { frame.spectrum[it].centerFrequencyHz.toDouble() }
            bandPowerSums = DoubleArray(frame.spectrum.size)
            frameCount = 0
            rmsPowerSum = 0.0
            firstCapturedAtNanos = 0L
            lastCapturedAtNanos = 0L
            maximumPeakDbFs = -120.0
            minimumRmsDbFs = 0.0
            maximumRmsDbFs = -120.0
            capturedAtNanos.clear()
            temporalRmsDbFs.clear()
        }
        if (frameCount == 0) firstCapturedAtNanos = frame.capturedAtNanos
        lastCapturedAtNanos = frame.capturedAtNanos
        maximumPeakDbFs = max(maximumPeakDbFs, frame.peakDbFs.toDouble())
        minimumRmsDbFs = kotlin.math.min(minimumRmsDbFs, frame.rmsDbFs.toDouble())
        maximumRmsDbFs = max(maximumRmsDbFs, frame.rmsDbFs.toDouble())
        capturedAtNanos += frame.capturedAtNanos
        temporalRmsDbFs += frame.rmsDbFs.toDouble()
        frame.spectrum.forEachIndexed { index, band ->
            bandPowerSums[index] += 10.0.pow(band.levelDbFs.toDouble() / 10.0)
        }
        rmsPowerSum += frame.rms.toDouble() * frame.rms.toDouble()
        frameCount += 1
    }

    @Synchronized
    fun snapshot(): SpectrumSnapshot? {
        if (frameCount == 0) return null
        return SpectrumSnapshot(
            averageRmsDbFs = 10.0 * log10(max(rmsPowerSum / frameCount, 1e-12)),
            spectrum = frequencies.indices.map { index ->
                SpectrumBin(
                    frequencies[index],
                    10.0 * log10(max(bandPowerSums[index] / frameCount, 1e-12)),
                )
            },
            frameCount = frameCount,
            durationMillis = ((lastCapturedAtNanos - firstCapturedAtNanos).coerceAtLeast(0L) / 1_000_000L),
            maximumPeakDbFs = maximumPeakDbFs,
            minimumRmsDbFs = minimumRmsDbFs,
            maximumRmsDbFs = maximumRmsDbFs,
            capturedAtNanos = capturedAtNanos.toList(),
            temporalRmsDbFs = temporalRmsDbFs.toList(),
        )
    }
}
