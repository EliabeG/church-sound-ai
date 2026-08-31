package com.churchsoundai.app.runtime

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioDeviceInfo
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Durable local source of truth for calibration, measurement and operational screens.
 *
 * Every write is validated and synchronously committed on Dispatchers.IO before StateFlow emits
 * it. Therefore observers never see a value that failed to reach local storage.
 */
class ChurchSoundRuntimeRepository(
    context: Context,
    preferencesName: String = DEFAULT_PREFERENCES_NAME,
    private val clock: () -> Long = System::currentTimeMillis,
    private val idFactory: () -> String = { UUID.randomUUID().toString() },
) {
    private val preferences: SharedPreferences = context.applicationContext.getSharedPreferences(
        preferencesName,
        Context.MODE_PRIVATE,
    )
    private val mutex = Mutex()
    private val _state = MutableStateFlow(loadState())
    val state: StateFlow<ChurchSoundRuntimeState> = _state.asStateFlow()

    suspend fun reload(): ChurchSoundRuntimeState = withContext(Dispatchers.IO) {
        mutex.withLock {
            loadState().also { _state.value = it }
        }
    }

    suspend fun selectMicrophone(
        selection: MicrophoneSelection,
        clearDependentData: Boolean = false,
    ): RuntimeResult<Unit> = mutate { current ->
        validateMicrophone(selection)
        val changingDevice = current.microphone?.deviceId != null && current.microphone.deviceId != selection.deviceId
        val hasDependentData = current.microphoneCalibration != null || current.measurements.isNotEmpty()
        if (changingDevice && hasDependentData && !clearDependentData) {
            reject("Confirme a troca do microfone e a limpeza da calibração e das medições atuais.")
        }
        current.copy(
            microphone = selection,
            microphoneCalibration = if (changingDevice && clearDependentData) null else current.microphoneCalibration,
            measurements = if (changingDevice && clearDependentData) emptyList() else current.measurements,
        ) to Unit
    }

    suspend fun clearMicrophone(clearDependentData: Boolean = false): RuntimeResult<Unit> = mutate { current ->
        if ((current.microphoneCalibration != null || current.measurements.isNotEmpty()) && !clearDependentData) {
            reject("Existem calibração ou medições vinculadas. Confirme a limpeza dos dados dependentes.")
        }
        current.copy(
            microphone = null,
            microphoneCalibration = if (clearDependentData) null else current.microphoneCalibration,
            measurements = if (clearDependentData) emptyList() else current.measurements,
        ) to Unit
    }

    suspend fun saveMicrophoneCalibration(
        calibration: MicrophoneCalibration,
        clearMeasurements: Boolean = false,
    ): RuntimeResult<Unit> = mutate { current ->
        val microphone = current.microphone ?: reject("Selecione um microfone antes de calibrar.")
        if (microphone.deviceId != calibration.microphoneDeviceId) {
            reject("A calibração não pertence ao microfone selecionado.")
        }
        validateCalibration(calibration)
        val replacingCalibration = current.measurements.isNotEmpty() && current.microphoneCalibration?.id != calibration.id
        if (replacingCalibration && current.measurements.isNotEmpty() && !clearMeasurements) {
            reject("Confirme a nova calibração e a limpeza das medições feitas com a calibração anterior.")
        }
        current.copy(
            microphoneCalibration = calibration,
            measurements = if (replacingCalibration && clearMeasurements) emptyList() else current.measurements,
        ) to Unit
    }

    suspend fun clearMicrophoneCalibration(clearMeasurements: Boolean = false): RuntimeResult<Unit> = mutate { current ->
        if (current.measurements.isNotEmpty() && !clearMeasurements) {
            reject("Existem medições vinculadas. Confirme também a limpeza dessas medições.")
        }
        current.copy(
            microphoneCalibration = null,
            measurements = if (clearMeasurements) emptyList() else current.measurements,
        ) to Unit
    }

    suspend fun saveMeasurement(measurement: AcousticMeasurement): RuntimeResult<Unit> = mutate { current ->
        val microphone = current.microphone ?: reject("Selecione um microfone antes de medir.")
        if (microphone.deviceId != measurement.microphoneDeviceId) {
            reject("A medição não pertence ao microfone selecionado.")
        }
        if (current.microphoneCalibration?.id != measurement.calibrationId) {
            reject("A medição deve usar exatamente a referência de microfone ativa.")
        }
        validateMeasurement(measurement)
        val referenceFrequencies = current.measurements.firstOrNull { it.position != measurement.position }
            ?.spectrum?.map(SpectrumBin::frequencyHz)
        if (referenceFrequencies != null && referenceFrequencies != measurement.spectrum.map(SpectrumBin::frequencyHz)) {
            reject("Todas as posições devem usar as mesmas faixas de frequência.")
        }
        val referenceCalibration = current.measurements.firstOrNull { it.position != measurement.position }?.calibrationId
        if (current.measurements.any { it.position != measurement.position } && referenceCalibration != measurement.calibrationId) {
            reject("Todas as posições devem usar a mesma calibração de microfone.")
        }
        val reference = current.measurements.firstOrNull { it.position != measurement.position }
        if (reference != null && (
                reference.coverageSessionId != measurement.coverageSessionId ||
                    reference.testSignal != measurement.testSignal ||
                    reference.testSignalLevelDbfs != measurement.testSignalLevelDbfs ||
                    reference.actualInputDeviceId != measurement.actualInputDeviceId ||
                    reference.actualInputDeviceType != measurement.actualInputDeviceType ||
                    reference.inputDeviceName != measurement.inputDeviceName ||
                    reference.audioSourceName != measurement.audioSourceName ||
                    reference.unprocessedCapture != measurement.unprocessedCapture ||
                    reference.activePreprocessing.sorted() != measurement.activePreprocessing.sorted() ||
                    reference.sampleRateHz != measurement.sampleRateHz ||
                    reference.outputDeviceId != measurement.outputDeviceId ||
                    reference.outputDeviceType != measurement.outputDeviceType ||
                    reference.outputDeviceName != measurement.outputDeviceName ||
                    reference.systemVolumePercent != measurement.systemVolumePercent
                )
        ) reject("Todos os pontos devem pertencer à mesma sessão, sinal e rota de entrada.")
        current.copy(
            measurements = (current.measurements.filterNot { it.position == measurement.position } + measurement)
                .sortedBy { it.position.index },
        ) to Unit
    }

    suspend fun removeMeasurement(position: MeasurementPosition): RuntimeResult<Unit> = mutate { current ->
        current.copy(measurements = current.measurements.filterNot { it.position == position }) to Unit
    }

    suspend fun clearMeasurements(): RuntimeResult<Unit> = mutate { current ->
        current.copy(measurements = emptyList()) to Unit
    }

    suspend fun saveGainStagingSession(session: GainStagingSession): RuntimeResult<Unit> = mutate { current ->
        val microphone = current.microphone ?: reject("Selecione uma entrada antes de salvar a verificação.")
        if (microphone.deviceId != session.microphoneDeviceId) {
            reject("A verificação pertence a outra entrada de áudio.")
        }
        if (session.verdict == GainStagingVerdict.LEGACY_UNVERIFIED) {
            reject("Registros legados não podem ser criados como uma nova verificação.")
        }
        val selectedAndroidDeviceId = microphone.deviceId
            .removePrefix("android-audio-device-")
            .toIntOrNull()
        if (microphone.kind != MicrophoneKind.INTERNAL && selectedAndroidDeviceId != session.actualInputDeviceId) {
            reject("A rota física capturada não corresponde à entrada selecionada.")
        }
        when (microphone.kind) {
            MicrophoneKind.INTERNAL -> if (
                session.mode != GainStagingCaptureMode.ACOUSTIC_REFERENCE ||
                session.actualInputDeviceType != AudioDeviceInfo.TYPE_BUILTIN_MIC
            ) reject("A referência do microfone interno exige a rota física integrada do aparelho.")
            MicrophoneKind.USB -> if (
                session.mode != GainStagingCaptureMode.ACOUSTIC_REFERENCE ||
                session.actualInputDeviceType !in USB_INPUT_DEVICE_TYPES
            ) reject("O microfone USB selecionado não corresponde à proveniência da captura.")
            MicrophoneKind.AUDIO_INTERFACE -> if (
                session.mode != GainStagingCaptureMode.ELECTRICAL_INTERFACE ||
                session.actualInputDeviceType !in INTERFACE_INPUT_DEVICE_TYPES
            ) reject("A interface selecionada exige uma medição elétrica pela própria rota USB.")
        }
        validateGainStagingSession(session)
        current.copy(
            gainStagingSessions = (current.gainStagingSessions.filterNot { it.id == session.id } + session)
                .sortedByDescending(GainStagingSession::measuredAtEpochMillis)
                .take(100),
        ) to Unit
    }

    suspend fun saveEq15(settings: Eq15Settings): RuntimeResult<Unit> = mutate { current ->
        validateEq15(settings, current, enforceCurrentEvidence = true)
        current.copy(eq15 = settings.copy(
            updatedAtEpochMillis = clock(),
            previousEnabled = current.eq15.enabled,
            previousBands = current.eq15.bands,
        )) to Unit
    }

    suspend fun restorePreviousEq15(): RuntimeResult<Unit> = mutate { current ->
        val previousEnabled = current.eq15.previousEnabled ?: reject("Não há ajuste anterior para restaurar.")
        val previousBands = current.eq15.previousBands
        if (previousBands.map(EqBandGain::frequencyHz) != Eq15Frequencies.values) reject("O ajuste anterior é inválido.")
        current.copy(eq15 = Eq15Settings(
            enabled = previousEnabled,
            bands = previousBands,
            updatedAtEpochMillis = clock(),
            previousEnabled = current.eq15.enabled,
            previousBands = current.eq15.bands,
        )) to Unit
    }

    suspend fun saveInputLevelSession(session: InputLevelSession): RuntimeResult<Unit> = mutate { current ->
        val microphone = current.microphone ?: reject("Selecione uma entrada antes de registrar níveis.")
        if (microphone.deviceId != session.microphoneDeviceId) reject("A sessão pertence a outra entrada de áudio.")
        validateInputLevelSession(session)
        current.copy(
            inputLevelSessions = (current.inputLevelSessions.filterNot { it.id == session.id } + session)
                .sortedByDescending(InputLevelSession::endedAtEpochMillis)
                .take(100),
        ) to Unit
    }

    suspend fun clearInputLevelSessions(): RuntimeResult<Unit> = mutate { current ->
        current.copy(inputLevelSessions = emptyList()) to Unit
    }

    suspend fun setEq15Band(frequencyHz: Int, gainDb: Double): RuntimeResult<Unit> = mutate { current ->
        if (frequencyHz !in Eq15Frequencies.values) reject("A frequência não pertence ao equalizador de 15 bandas.")
        requireFiniteInRange(gainDb, -12.0, 12.0, "Ganho do equalizador")
        val updatedBands = current.eq15.bands.map { band ->
            if (band.frequencyHz == frequencyHz) band.copy(gainDb = gainDb) else band
        }
        current.copy(eq15 = current.eq15.copy(bands = updatedBands, updatedAtEpochMillis = clock())) to Unit
    }

    suspend fun saveCrossover(crossoverHz: Double, recommendedHz: Double? = null): RuntimeResult<Unit> = mutate { current ->
        requireFiniteInRange(crossoverHz, 40.0, 200.0, "Crossover")
        recommendedHz?.let { requireFiniteInRange(it, 40.0, 200.0, "Crossover recomendado") }
        current.copy(crossover = CrossoverSettings(crossoverHz, recommendedHz, clock())) to Unit
    }

    suspend fun clearCrossover(): RuntimeResult<Unit> = mutate { current ->
        current.copy(crossover = CrossoverSettings()) to Unit
    }

    suspend fun saveDelay(currentDelayMs: Double, recommendedDelayMs: Double? = null): RuntimeResult<Unit> = mutate { current ->
        requireFiniteInRange(currentDelayMs, -40.0, 20.0, "Delay")
        recommendedDelayMs?.let { requireFiniteInRange(it, -40.0, 20.0, "Delay recomendado") }
        current.copy(delay = DelaySettings(currentDelayMs, recommendedDelayMs, clock())) to Unit
    }

    suspend fun clearDelay(): RuntimeResult<Unit> = mutate { current ->
        current.copy(delay = DelaySettings()) to Unit
    }

    suspend fun saveSubLevel(currentLevelDb: Double, recommendedLevelDb: Double? = null): RuntimeResult<Unit> = mutate { current ->
        requireFiniteInRange(currentLevelDb, -12.0, 12.0, "Nível do subwoofer")
        recommendedLevelDb?.let { requireFiniteInRange(it, -12.0, 12.0, "Nível recomendado do subwoofer") }
        current.copy(subLevel = SubLevelSettings(currentLevelDb, recommendedLevelDb, clock())) to Unit
    }

    suspend fun clearSubLevel(): RuntimeResult<Unit> = mutate { current ->
        current.copy(subLevel = SubLevelSettings()) to Unit
    }

    suspend fun saveChannelEq(settings: ChannelEqSettings): RuntimeResult<Unit> = mutate { current ->
        validateChannelEq(settings)
        val saved = settings.copy(updatedAtEpochMillis = clock())
        current.copy(
            channelEqs = (current.channelEqs.filterNot { it.channelId == saved.channelId } + saved)
                .sortedBy(ChannelEqSettings::channelName),
        ) to Unit
    }

    suspend fun removeChannelEq(channelId: String): RuntimeResult<Unit> = mutate { current ->
        requireIdentifier(channelId, "Canal")
        current.copy(channelEqs = current.channelEqs.filterNot { it.channelId == channelId }) to Unit
    }

    suspend fun createProfile(name: String, kind: SoundProfileKind): RuntimeResult<SoundProfile> = mutate { current ->
        val cleanName = requireVisibleText(name, "Nome do perfil", 80)
        if (current.profiles.any { it.name.equals(cleanName, ignoreCase = true) }) {
            reject("Já existe um perfil com este nome.")
        }
        val now = clock()
        val profile = SoundProfile(
            id = idFactory(),
            name = cleanName,
            kind = kind,
            createdAtEpochMillis = now,
            updatedAtEpochMillis = now,
            configuration = current.configurationSnapshot(),
        )
        current.copy(profiles = current.profiles + profile) to profile
    }

    suspend fun updateProfileFromCurrent(profileId: String, name: String? = null): RuntimeResult<SoundProfile> = mutate { current ->
        requireIdentifier(profileId, "Perfil")
        val existing = current.profiles.firstOrNull { it.id == profileId } ?: reject("Perfil não encontrado.")
        val cleanName = name?.let { requireVisibleText(it, "Nome do perfil", 80) } ?: existing.name
        if (current.profiles.any { it.id != profileId && it.name.equals(cleanName, ignoreCase = true) }) {
            reject("Já existe um perfil com este nome.")
        }
        val updated = existing.copy(
            name = cleanName,
            updatedAtEpochMillis = clock(),
            configuration = current.configurationSnapshot(),
        )
        current.copy(profiles = current.profiles.map { if (it.id == profileId) updated else it }) to updated
    }

    suspend fun activateProfile(profileId: String): RuntimeResult<Unit> = mutate { current ->
        requireIdentifier(profileId, "Perfil")
        val profile = current.profiles.firstOrNull { it.id == profileId } ?: reject("Perfil não encontrado.")
        current.copy(
            activeProfileId = profile.id,
            eq15 = profile.configuration.eq15,
            crossover = profile.configuration.crossover,
            delay = profile.configuration.delay,
            subLevel = profile.configuration.subLevel,
            channelEqs = profile.configuration.channelEqs,
        ) to Unit
    }

    suspend fun deleteProfile(profileId: String): RuntimeResult<Unit> = mutate { current ->
        requireIdentifier(profileId, "Perfil")
        if (current.profiles.none { it.id == profileId }) reject("Perfil não encontrado.")
        current.copy(
            profiles = current.profiles.filterNot { it.id == profileId },
            activeProfileId = current.activeProfileId.takeUnless { it == profileId },
        ) to Unit
    }

    suspend fun setNotificationsEnabled(enabled: Boolean): RuntimeResult<Unit> = mutate { current ->
        current.copy(notificationsEnabled = enabled) to Unit
    }

    suspend fun recordFeedbackIncident(
        frequencyHz: Double,
        channelId: String?,
        severity: FeedbackSeverity,
        captureSessionId: String,
        microphoneDeviceId: String,
        actualInputDeviceId: Int,
        inputDeviceName: String,
        audioSourceName: String,
        unprocessedCapture: Boolean,
        activePreprocessing: List<String>,
        levelDbFs: Double,
        prominenceDb: Double,
        confidencePercent: Int,
        occurredAtEpochMillis: Long = clock(),
    ): RuntimeResult<FeedbackIncident> = mutate { current ->
        requireFiniteInRange(frequencyHz, 20.0, 20_000.0, "Frequência da microfonia")
        channelId?.let { requireIdentifier(it, "Canal") }
        requireIdentifier(captureSessionId, "Sessão de captura")
        requireIdentifier(microphoneDeviceId, "Microfone")
        if (actualInputDeviceId <= 0) reject("Dispositivo de entrada inválido.")
        requireVisibleText(inputDeviceName, "Nome da entrada", 160)
        requireVisibleText(audioSourceName, "Fonte de captura", 160)
        activePreprocessing.forEach { requireVisibleText(it, "Processamento de captura", 160) }
        requireFiniteInRange(levelDbFs, -200.0, 0.0, "Nível capturado")
        requireFiniteInRange(prominenceDb, 0.0, 200.0, "Proeminência")
        if (confidencePercent !in 0..100) reject("Confiança da detecção inválida.")
        if (occurredAtEpochMillis <= 0) reject("Horário da ocorrência inválido.")
        val previous = FeedbackIncidentPolicy.nearestCompatible(
            incidents = current.feedbackIncidents,
            frequencyHz = frequencyHz,
            captureSessionId = captureSessionId,
            microphoneDeviceId = microphoneDeviceId,
            actualInputDeviceId = actualInputDeviceId,
            channelId = channelId,
        )
        val incident = if (previous == null) {
            FeedbackIncident(
                id = idFactory(),
                frequencyHz = frequencyHz,
                channelId = channelId,
                severity = severity,
                occurrences = 1L,
                firstOccurredAtEpochMillis = occurredAtEpochMillis,
                lastOccurredAtEpochMillis = occurredAtEpochMillis,
                captureSessionId = captureSessionId,
                microphoneDeviceId = microphoneDeviceId,
                actualInputDeviceId = actualInputDeviceId,
                inputDeviceName = inputDeviceName,
                audioSourceName = audioSourceName,
                unprocessedCapture = unprocessedCapture,
                activePreprocessing = activePreprocessing,
                lastLevelDbFs = levelDbFs,
                maximumLevelDbFs = levelDbFs,
                lastProminenceDb = prominenceDb,
                maximumProminenceDb = prominenceDb,
                lastConfidencePercent = confidencePercent,
                maximumConfidencePercent = confidencePercent,
                noticeOccurrences = if (severity == FeedbackSeverity.NOTICE) 1L else 0L,
                warningOccurrences = if (severity == FeedbackSeverity.WARNING) 1L else 0L,
                criticalOccurrences = if (severity == FeedbackSeverity.CRITICAL) 1L else 0L,
            )
        } else {
            if (previous.occurrences == Long.MAX_VALUE) reject("Contagem máxima de episódios atingida.")
            val isChronologicallyLatest = occurredAtEpochMillis >= previous.lastOccurredAtEpochMillis
            previous.copy(
                frequencyHz = ((previous.frequencyHz * previous.occurrences) + frequencyHz) / (previous.occurrences + 1),
                severity = maxSeverity(previous.severity, severity),
                occurrences = previous.occurrences + 1,
                firstOccurredAtEpochMillis = minOf(previous.firstOccurredAtEpochMillis, occurredAtEpochMillis),
                lastOccurredAtEpochMillis = maxOf(previous.lastOccurredAtEpochMillis, occurredAtEpochMillis),
                lastLevelDbFs = if (isChronologicallyLatest) levelDbFs else previous.lastLevelDbFs,
                maximumLevelDbFs = maxOf(previous.maximumLevelDbFs ?: levelDbFs, levelDbFs),
                lastProminenceDb = if (isChronologicallyLatest) prominenceDb else previous.lastProminenceDb,
                maximumProminenceDb = maxOf(previous.maximumProminenceDb ?: prominenceDb, prominenceDb),
                lastConfidencePercent = if (isChronologicallyLatest) confidencePercent else previous.lastConfidencePercent,
                maximumConfidencePercent = maxOf(previous.maximumConfidencePercent ?: confidencePercent, confidencePercent),
                noticeOccurrences = previous.noticeOccurrences + if (severity == FeedbackSeverity.NOTICE) 1L else 0L,
                warningOccurrences = previous.warningOccurrences + if (severity == FeedbackSeverity.WARNING) 1L else 0L,
                criticalOccurrences = previous.criticalOccurrences + if (severity == FeedbackSeverity.CRITICAL) 1L else 0L,
            )
        }
        current.copy(
            feedbackIncidents = (current.feedbackIncidents.filterNot { it.id == incident.id } + incident)
                .sortedByDescending(FeedbackIncident::lastOccurredAtEpochMillis),
        ) to incident
    }

    suspend fun clearFeedbackIncidents(): RuntimeResult<Unit> = mutate { current ->
        current.copy(feedbackIncidents = emptyList()) to Unit
    }

    /** Generates a report only from seven real, compatible point measurements. */
    suspend fun generateFinalReport(churchName: String): RuntimeResult<FinalReport> = mutate { current ->
        val cleanName = requireVisibleText(churchName, "Nome da igreja", 120)
        val microphone = current.microphone ?: reject("Selecione o microfone usado nas medições.")
        if (!current.hasAllSevenMeasurements) reject("Conclua os sete pontos de medição antes de gerar o relatório.")
        val ordered = MeasurementPosition.entries.map { position -> requireNotNull(current.measurement(position)) }
        val frequencyVector = ordered.first().spectrum.map(SpectrumBin::frequencyHz)
        if (ordered.any { it.microphoneDeviceId != microphone.deviceId }) {
            reject("As sete medições não pertencem ao microfone selecionado.")
        }
        if (ordered.any { it.spectrum.map(SpectrumBin::frequencyHz) != frequencyVector }) {
            reject("As sete medições não possuem faixas de frequência compatíveis.")
        }
        val average = frequencyVector.indices.map { index ->
            SpectrumBin(
                frequencyHz = frequencyVector[index],
                levelDb = ordered.map { it.spectrum[index].levelDb }.average(),
            )
        }
        val measurementCalibrationIds = ordered.map(AcousticMeasurement::calibrationId).distinct()
        if (measurementCalibrationIds.size != 1) reject("As sete medições não usam a mesma calibração.")
        val report = FinalReport(
            id = idFactory(),
            churchName = cleanName,
            generatedAtEpochMillis = clock(),
            microphoneDeviceId = microphone.deviceId,
            calibrationId = measurementCalibrationIds.single(),
            measurementIds = ordered.map(AcousticMeasurement::id),
            averageSpectrum = average,
            minimumInputLevelDbfs = ordered.minOf(AcousticMeasurement::inputLevelDbfs),
            maximumInputLevelDbfs = ordered.maxOf(AcousticMeasurement::inputLevelDbfs),
            activeProfileId = current.activeProfileId,
            configuration = current.configurationSnapshot(),
            feedbackIncidentCount = current.feedbackIncidents.filter {
                it.microphoneDeviceId == microphone.deviceId &&
                    it.lastOccurredAtEpochMillis >= ordered.minOf(AcousticMeasurement::measuredAtEpochMillis) &&
                    it.firstOccurredAtEpochMillis <= clock()
            }.sumOf(FeedbackIncident::occurrences).coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
        )
        current.copy(finalReports = current.finalReports + report) to report
    }

    suspend fun deleteFinalReport(reportId: String): RuntimeResult<Unit> = mutate { current ->
        requireIdentifier(reportId, "Relatório")
        if (current.finalReports.none { it.id == reportId }) reject("Relatório não encontrado.")
        current.copy(finalReports = current.finalReports.filterNot { it.id == reportId }) to Unit
    }

    /** Explicit recovery operation; never runs automatically over unreadable persisted data. */
    suspend fun clearAllRuntimeData(): RuntimeResult<Unit> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val clean = ChurchSoundRuntimeState(lastUpdatedAtEpochMillis = clock())
            if (preferences.edit().putString(KEY_STATE, RuntimeJsonCodec.encode(clean)).commit()) {
                _state.value = clean
                RuntimeResult.Saved(Unit)
            } else {
                RuntimeResult.StorageFailure("Não foi possível limpar o armazenamento local.")
            }
        }
    }

    private suspend fun <T> mutate(
        transform: (ChurchSoundRuntimeState) -> Pair<ChurchSoundRuntimeState, T>,
    ): RuntimeResult<T> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val current = _state.value
            if (current.storageError != null) {
                return@withLock RuntimeResult.StorageFailure(current.storageError)
            }
            val transformed = try {
                transform(current)
            } catch (rejected: InvalidRuntimeData) {
                return@withLock RuntimeResult.Rejected(rejected.message.orEmpty())
            }
            val next = transformed.first.copy(
                schemaVersion = CURRENT_SCHEMA_VERSION,
                revision = current.revision + 1,
                lastUpdatedAtEpochMillis = clock(),
                storageError = null,
            )
            val encoded = try {
                RuntimeJsonCodec.encode(next)
            } catch (_: Exception) {
                return@withLock RuntimeResult.StorageFailure("Não foi possível preparar os dados para salvar.")
            }
            if (!preferences.edit().putString(KEY_STATE, encoded).commit()) {
                return@withLock RuntimeResult.StorageFailure("Não foi possível salvar os dados neste dispositivo.")
            }
            _state.value = next
            RuntimeResult.Saved(transformed.second)
        }
    }

    private fun loadState(): ChurchSoundRuntimeState {
        val encoded = preferences.getString(KEY_STATE, null) ?: return ChurchSoundRuntimeState()
        return try {
            validatePersistedState(RuntimeJsonCodec.decode(encoded))
        } catch (_: Exception) {
            ChurchSoundRuntimeState(storageError = "Os dados locais desta área estão corrompidos. Limpe-os explicitamente para continuar.")
        }
    }

    private fun ChurchSoundRuntimeState.configurationSnapshot() = RuntimeConfigurationSnapshot(
        eq15 = eq15,
        crossover = crossover,
        delay = delay,
        subLevel = subLevel,
        channelEqs = channelEqs,
    )

    private fun validatePersistedState(value: ChurchSoundRuntimeState): ChurchSoundRuntimeState {
        value.microphone?.let(::validateMicrophone)
        value.microphoneCalibration?.let(::validateCalibration)
        if (value.measurements.map(AcousticMeasurement::position).distinct().size != value.measurements.size) {
            reject("Há posições de medição duplicadas no armazenamento.")
        }
        value.measurements.forEach(::validateMeasurement)
        if (value.measurements.isNotEmpty()) {
            val microphone = value.microphone ?: reject("Há medições sem microfone selecionado.")
            if (value.measurements.any { it.microphoneDeviceId != microphone.deviceId }) {
                reject("As medições persistidas pertencem a outro microfone.")
            }
            if (value.measurements.any { it.calibrationId != value.microphoneCalibration?.id }) {
                reject("As medições persistidas não usam a referência ativa.")
            }
            val frequencies = value.measurements.first().spectrum.map(SpectrumBin::frequencyHz)
            if (value.measurements.any { it.spectrum.map(SpectrumBin::frequencyHz) != frequencies }) {
                reject("As medições persistidas usam faixas de frequência incompatíveis.")
            }
            val modern = value.measurements.filter { it.coverageSessionId != null }
            if (modern.isNotEmpty() && modern.size != value.measurements.size) {
                reject("Há mistura de medições legadas e auditáveis.")
            }
            if (modern.isNotEmpty() && (
                    modern.map { it.coverageSessionId }.distinct().size != 1 ||
                        modern.map { it.testSignal to it.testSignalLevelDbfs }.distinct().size != 1 ||
                        modern.map { listOf(it.actualInputDeviceId, it.actualInputDeviceType, it.inputDeviceName,
                            it.audioSourceName, it.unprocessedCapture, it.activePreprocessing.sorted(), it.sampleRateHz) }.distinct().size != 1 ||
                        modern.map { listOf(it.outputDeviceId, it.outputDeviceType, it.outputDeviceName, it.systemVolumePercent) }.distinct().size != 1
                    )
            ) reject("A sessão persistida mistura sinal ou rota de entrada.")
        }
        if (value.gainStagingSessions.map(GainStagingSession::id).distinct().size != value.gainStagingSessions.size) {
            reject("Há verificações de ganho duplicadas no armazenamento.")
        }
        value.gainStagingSessions.forEach(::validateGainStagingSession)
        if (value.inputLevelSessions.map(InputLevelSession::id).distinct().size != value.inputLevelSessions.size) {
            reject("Há sessões de nível de entrada duplicadas no armazenamento.")
        }
        value.inputLevelSessions.forEach(::validateInputLevelSession)
        validateEq15(value.eq15, value, enforceCurrentEvidence = false)
        value.crossover.crossoverHz?.let { requireFiniteInRange(it, 40.0, 200.0, "Crossover") }
        value.crossover.recommendedHz?.let { requireFiniteInRange(it, 40.0, 200.0, "Crossover recomendado") }
        value.delay.currentDelayMs?.let { requireFiniteInRange(it, -40.0, 20.0, "Delay") }
        value.delay.recommendedDelayMs?.let { requireFiniteInRange(it, -40.0, 20.0, "Delay recomendado") }
        value.subLevel.currentLevelDb?.let { requireFiniteInRange(it, -12.0, 12.0, "Nível do subwoofer") }
        value.subLevel.recommendedLevelDb?.let { requireFiniteInRange(it, -12.0, 12.0, "Nível recomendado do subwoofer") }
        value.channelEqs.forEach(::validateChannelEq)
        if (value.channelEqs.map(ChannelEqSettings::channelId).distinct().size != value.channelEqs.size) {
            reject("Há canais duplicados no armazenamento.")
        }
        if (value.profiles.map(SoundProfile::id).distinct().size != value.profiles.size) reject("Há perfis duplicados.")
        if (value.activeProfileId != null && value.profiles.none { it.id == value.activeProfileId }) {
            reject("O perfil ativo não existe.")
        }
        if (value.feedbackIncidents.map(FeedbackIncident::id).distinct().size != value.feedbackIncidents.size) {
            reject("Há incidentes duplicados no armazenamento.")
        }
        value.feedbackIncidents.forEach { incident ->
            requireIdentifier(incident.id, "Incidente")
            requireFiniteInRange(incident.frequencyHz, 20.0, 20_000.0, "Frequência da microfonia")
            if (incident.occurrences < 1) reject("Contagem de incidentes inválida.")
            if (incident.firstOccurredAtEpochMillis <= 0L ||
                incident.lastOccurredAtEpochMillis < incident.firstOccurredAtEpochMillis
            ) reject("Cronologia do incidente inválida.")
            incident.captureSessionId?.let { requireIdentifier(it, "Sessão do incidente") }
            incident.microphoneDeviceId?.let { requireIdentifier(it, "Microfone do incidente") }
            incident.actualInputDeviceId?.let { if (it <= 0) reject("Entrada do incidente inválida.") }
            incident.inputDeviceName?.let { requireVisibleText(it, "Nome da entrada do incidente", 160) }
            incident.audioSourceName?.let { requireVisibleText(it, "Fonte do incidente", 160) }
            incident.activePreprocessing.forEach { requireVisibleText(it, "Processamento do incidente", 160) }
            incident.lastLevelDbFs?.let { requireFiniteInRange(it, -200.0, 0.0, "Nível do incidente") }
            incident.maximumLevelDbFs?.let { requireFiniteInRange(it, -200.0, 0.0, "Pico do incidente") }
            incident.lastProminenceDb?.let { requireFiniteInRange(it, 0.0, 200.0, "Proeminência do incidente") }
            incident.maximumProminenceDb?.let { requireFiniteInRange(it, 0.0, 200.0, "Proeminência máxima do incidente") }
            incident.lastConfidencePercent?.let { if (it !in 0..100) reject("Confiança do incidente inválida.") }
            incident.maximumConfidencePercent?.let { if (it !in 0..100) reject("Confiança máxima do incidente inválida.") }
            if (incident.noticeOccurrences < 0L || incident.warningOccurrences < 0L || incident.criticalOccurrences < 0L) {
                reject("Distribuição de severidade do incidente inválida.")
            }
            val severityTotal = incident.noticeOccurrences + incident.warningOccurrences + incident.criticalOccurrences
            if ((incident.severityDistributionKnown && severityTotal != incident.occurrences) ||
                (!incident.severityDistributionKnown && severityTotal != 0L)
            ) reject("Distribuição de severidade do incidente inválida.")
        }
        value.finalReports.forEach { report ->
            requireIdentifier(report.id, "Relatório")
            requireVisibleText(report.churchName, "Nome da igreja", 120)
            if (report.measurementIds.size != MeasurementPosition.entries.size) reject("Relatório incompleto.")
            validateSpectrum(report.averageSpectrum)
        }
        return value
    }

    private fun validateMicrophone(value: MicrophoneSelection) {
        requireIdentifier(value.deviceId, "Identificador do microfone")
        requireVisibleText(value.displayName, "Nome do microfone", 120)
        if (value.sampleRateHz !in 8_000..384_000) reject("Taxa de amostragem inválida.")
        if (value.bitDepth != null && value.bitDepth !in 8..64) reject("Profundidade de bits inválida.")
        when (value.kind) {
            MicrophoneKind.INTERNAL -> if (value.deviceId != "android-internal-microphone") {
                reject("Identificador do microfone interno inválido.")
            }
            MicrophoneKind.USB, MicrophoneKind.AUDIO_INTERFACE -> {
                val androidId = value.deviceId.removePrefix("android-audio-device-").toIntOrNull()
                if (androidId == null || androidId <= 0) reject("A entrada externa não possui um dispositivo Android válido.")
            }
        }
    }

    private fun validateCalibration(value: MicrophoneCalibration) {
        requireIdentifier(value.id, "Calibração")
        requireIdentifier(value.microphoneDeviceId, "Microfone")
        if (value.measuredAtEpochMillis <= 0) reject("Horário da calibração inválido.")
        requireFiniteInRange(value.noiseFloorDbfs, -200.0, 20.0, "Ruído de referência")
        validateSpectrum(value.response)
    }

    private fun validateMeasurement(value: AcousticMeasurement) {
        requireIdentifier(value.id, "Medição")
        requireIdentifier(value.microphoneDeviceId, "Microfone")
        value.calibrationId?.let { requireIdentifier(it, "Calibração") }
        if (value.measuredAtEpochMillis <= 0) reject("Horário da medição inválido.")
        if (value.durationMillis !in 1..3_600_000) reject("Duração da medição inválida.")
        requireFiniteInRange(value.inputLevelDbfs, -200.0, 20.0, "Nível de entrada")
        validateSpectrum(value.spectrum)
        value.coverageSessionId?.let {
            requireIdentifier(it, "Sessão de cobertura")
            if (value.testSignal != CoverageMapCalculator.REQUIRED_SIGNAL ||
                value.testSignalLevelDbfs != CoverageMapCalculator.REQUIRED_SIGNAL_LEVEL_DBFS
            ) reject("Sinal de teste de cobertura inválido.")
            if (value.normalizedX != value.position.normalizedX || value.normalizedY != value.position.normalizedY) {
                reject("Coordenada incompatível com o protocolo de sete pontos.")
            }
            if ((value.captureSessionId ?: 0L) <= 0L || (value.actualInputDeviceId ?: 0) <= 0 ||
                (value.actualInputDeviceType ?: 0) <= 0 || value.inputDeviceName.isNullOrBlank() ||
                value.audioSourceName.isNullOrBlank() || (value.sampleRateHz ?: 0) !in 8_000..384_000
            ) reject("Proveniência da captura de cobertura incompleta.")
            if (value.unprocessedCapture != true || value.activePreprocessing.isNotEmpty()) {
                reject("O mapa quantitativo exige captura RAW/UNPROCESSED sem pré-processamento.")
            }
            if ((value.frameCount ?: 0) < CoverageMapCalculator.REQUIRED_FRAME_COUNT ||
                value.durationMillis < CoverageMapCalculator.REQUIRED_DURATION_MILLIS
            ) reject("Janela de cobertura insuficiente.")
            val peak = value.maximumPeakDbfs ?: reject("Pico máximo ausente.")
            val minimum = value.minimumRmsDbfs ?: reject("RMS mínimo ausente.")
            val maximum = value.maximumRmsDbfs ?: reject("RMS máximo ausente.")
            val stability = value.stabilityDb ?: reject("Estabilidade ausente.")
            requireFiniteInRange(peak, -200.0, 0.0, "Pico máximo")
            requireFiniteInRange(minimum, -200.0, 0.0, "RMS mínimo")
            requireFiniteInRange(maximum, -200.0, 0.0, "RMS máximo")
            requireFiniteInRange(stability, 0.0, 120.0, "Estabilidade")
            if (peak >= -.5 || stability > CoverageMapCalculator.MAX_STABILITY_DB ||
                minimum > value.inputLevelDbfs || value.inputLevelDbfs > maximum || maximum > peak
            ) reject("A captura de cobertura contém clipping, instabilidade ou estatísticas incoerentes.")
            value.activePreprocessing.forEach { item -> requireVisibleText(item, "Processamento de captura", 160) }
            val baseline = value.baselineLevelDbfs ?: reject("Baseline acústico ausente.")
            val snr = value.signalToBaselineDb ?: reject("Margem sobre o ambiente ausente.")
            val pinkScore = value.pinkNoiseMatchScore ?: reject("Validação do ruído rosa ausente.")
            val stimulusCorrelation = value.stimulusCorrelationScore ?: reject("Correlação do estímulo ausente.")
            val stimulusDelta = value.stimulusModulationDeltaDb ?: reject("Modulação do estímulo ausente.")
            requireFiniteInRange(baseline, -200.0, 0.0, "Baseline acústico")
            requireFiniteInRange(snr, 0.0, 120.0, "Margem sobre o ambiente")
            requireFiniteInRange(pinkScore, 0.0, 1.0, "Compatibilidade com ruído rosa")
            requireFiniteInRange(stimulusCorrelation, -1.0, 1.0, "Correlação do estímulo")
            requireFiniteInRange(stimulusDelta, -30.0, 30.0, "Modulação do estímulo")
            if (snr < 6.0 || pinkScore < .65 || kotlin.math.abs((value.inputLevelDbfs - baseline) - snr) > .05) {
                reject("O estímulo não foi comprovado acima do ambiente.")
            }
            if (stimulusCorrelation < .55 || stimulusDelta < .7) {
                reject("O código temporal do sinal não foi confirmado pela captura.")
            }
            if ((value.outputDeviceId ?: 0) <= 0 || (value.outputDeviceType ?: 0) <= 0 ||
                value.outputDeviceType == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER || value.outputDeviceName.isNullOrBlank() ||
                (value.systemVolumePercent ?: 0) !in 1..100
            ) reject("A saída do teste não está conectada a uma rota externa válida.")
        }
    }

    private fun validateGainStagingSession(value: GainStagingSession) {
        requireIdentifier(value.id, "Verificação de ganho")
        requireVisibleText(value.channelLabel, "Canal ou asset", 120)
        requireIdentifier(value.microphoneDeviceId, "Entrada selecionada")
        val legacy = value.verdict == GainStagingVerdict.LEGACY_UNVERIFIED
        if (!legacy && value.actualInputDeviceId <= 0) reject("Rota de entrada inválida.")
        requireVisibleText(value.inputDeviceName, "Nome da entrada", 160)
        requireVisibleText(value.audioSourceName, "Fonte de captura", 160)
        value.activePreprocessing.forEach { requireVisibleText(it, "Processamento de captura", 160) }
        if (value.sampleRateHz !in 8_000..384_000) reject("Taxa de captura inválida.")
        if (value.measuredAtEpochMillis <= 0L || value.durationMillis !in 1_500L..60_000L || value.frameCount < 20) {
            reject("A janela de verificação é insuficiente.")
        }
        requireFiniteInRange(value.averageRmsDbfs, -200.0, 0.0, "RMS médio")
        requireFiniteInRange(value.maximumPeakDbfs, -200.0, 0.0, "Pico máximo")
        requireFiniteInRange(value.minimumRmsDbfs, -200.0, 0.0, "RMS mínimo")
        requireFiniteInRange(value.maximumRmsDbfs, -200.0, 0.0, "RMS máximo")
        requireFiniteInRange(value.stabilityDb, 0.0, 120.0, "Estabilidade")
        requireFiniteInRange(value.gainDb, -60.0, 60.0, "Gain informado")
        requireFiniteInRange(value.faderDb, -60.0, 12.0, "Fader informado")
        requireFiniteInRange(value.masterDb, -60.0, 12.0, "Master informado")
        if (value.maximumPeakDbfs >= -0.5) reject("Uma captura com clipping não pode ser salva.")
        if (value.minimumRmsDbfs > value.averageRmsDbfs || value.averageRmsDbfs > value.maximumRmsDbfs ||
            value.maximumRmsDbfs > value.maximumPeakDbfs
        ) reject("As estatísticas da captura são incoerentes.")
        if (legacy) {
            if (value.confirmedRepresentativeSource || value.confirmedSafeOutput || value.confirmedPflOrDirectOut) {
                reject("Um registro legado não verificado não pode conter confirmações inventadas.")
            }
            return
        }
        if (!value.confirmedRepresentativeSource || !value.confirmedSafeOutput) {
            reject("Confirme a fonte representativa e a saída em nível seguro.")
        }
        if (value.mode == GainStagingCaptureMode.ELECTRICAL_INTERFACE &&
            (!value.confirmedPflOrDirectOut || !value.unprocessedCapture || value.activePreprocessing.isNotEmpty() ||
                value.verdict != GainStagingVerdict.ELECTRICAL_LEVEL_OK || value.averageRmsDbfs !in -24.0..-12.0 ||
                value.maximumPeakDbfs > -6.0 || value.stabilityDb > 4.0 || value.actualInputDeviceType !in setOf(
                    AudioDeviceInfo.TYPE_USB_DEVICE,
                    AudioDeviceInfo.TYPE_USB_ACCESSORY,
                ))
        ) reject("A validação elétrica exige PFL/direct-out confirmado, captura estável, não processada e nível seguro.")
        if (value.mode == GainStagingCaptureMode.ACOUSTIC_REFERENCE &&
            (value.verdict != GainStagingVerdict.MANUAL_REFERENCE_SAVED || value.averageRmsDbfs <= -90.0 ||
                value.stabilityDb > 4.0 || value.confirmedPflOrDirectOut)
        ) reject("O microfone acústico só pode salvar uma referência manual estável.")
    }

    private fun validateSpectrum(values: List<SpectrumBin>) {
        if (values.isEmpty() || values.size > 8_192) reject("O espectro deve conter entre 1 e 8192 faixas medidas.")
        var previous = 0.0
        values.forEach { bin ->
            requireFiniteInRange(bin.frequencyHz, 0.01, 100_000.0, "Frequência do espectro")
            requireFiniteInRange(bin.levelDb, -240.0, 120.0, "Nível do espectro")
            if (bin.frequencyHz <= previous) reject("As frequências do espectro devem ser únicas e crescentes.")
            previous = bin.frequencyHz
        }
    }

    private fun validateEq15(value: Eq15Settings, current: ChurchSoundRuntimeState, enforceCurrentEvidence: Boolean) {
        if (value.bands.map(EqBandGain::frequencyHz) != Eq15Frequencies.values) {
            reject("O equalizador deve conter exatamente as 15 bandas padrão, em ordem.")
        }
        value.bands.forEach { requireFiniteInRange(it.gainDb, -12.0, 12.0, "Ganho do equalizador") }
        if (value.origin == Eq15Origin.SMART_RECOMMENDATION) {
            if (value.sourceMeasurementIds.distinct().size != 7) reject("A recomendação inteligente exige 7 medições únicas.")
            requireIdentifier(value.sourceCoverageSessionId ?: reject("A recomendação não informa sua sessão de origem."), "Sessão da recomendação")
            requireVisibleText(value.recommendationAlgorithm ?: reject("A recomendação não informa a versão do algoritmo."), "Versão do recomendador", 80)
            if (value.recommendationConfidence != SmartEqConfidence.HIGH) reject("A recomendação inteligente exige confiança alta.")
            value.bands.forEach { band ->
                if (band.gainDb !in -4.5..0.0 || band.gainDb * 2.0 != (band.gainDb * 2.0).toInt().toDouble()) {
                    reject("A recomendação inteligente aceita apenas cortes de 0,5 dB entre 0 e -4,5 dB.")
                }
            }
            if (enforceCurrentEvidence) {
                val source = current.measurements.filter { it.id in value.sourceMeasurementIds }
                val recomputed = SmartEqAdvisor.recommend(source)
                if (!recomputed.applicable || recomputed.sessionId != value.sourceCoverageSessionId ||
                    recomputed.sourceMeasurementIds != value.sourceMeasurementIds.sorted() || recomputed.gains != value.bands ||
                    recomputed.relativeResponse != value.sourceResponse || recomputed.errorDb != value.sourceErrorDb
                ) reject("A evidência da recomendação mudou. Recalcule antes de salvar.")
                val first = source.first()
                if (value.sourceMicrophoneDeviceId != first.microphoneDeviceId || value.sourceCalibrationId != first.calibrationId ||
                    value.sourceInputDeviceId != first.actualInputDeviceId || value.sourceOutputDeviceId != first.outputDeviceId ||
                    value.sourceSignalLevelDbfs != first.testSignalLevelDbfs
                ) reject("A proveniência da recomendação não corresponde às medições atuais.")
                if (value.sourceProtocolFingerprint != SmartEqAdvisor.protocolFingerprint(first)) {
                    reject("O protocolo completo da recomendação não corresponde às medições atuais.")
                }
            }
        }
    }

    private fun validateChannelEq(value: ChannelEqSettings) {
        requireIdentifier(value.channelId, "Canal")
        requireVisibleText(value.channelName, "Nome do canal", 120)
        value.highPassHz?.let { requireFiniteInRange(it, 20.0, 500.0, "Filtro passa-altas") }
        if (value.bands.size > 24) reject("Use no máximo 24 filtros por canal.")
        value.bands.forEach { band ->
            requireFiniteInRange(band.frequencyHz, 20.0, 20_000.0, "Frequência do filtro")
            requireFiniteInRange(band.gainDb, -18.0, 18.0, "Ganho do filtro")
            requireFiniteInRange(band.q, 0.1, 20.0, "Fator Q")
        }
    }

    private fun requireIdentifier(value: String, label: String): String {
        val clean = value.trim()
        if (clean.isEmpty() || clean.length > 160 || clean.any(Char::isISOControl)) reject("$label inválido.")
        return clean
    }

    private fun requireVisibleText(value: String, label: String, maxLength: Int): String {
        val clean = value.trim().replace(Regex("\\s+"), " ")
        if (clean.isEmpty() || clean.length > maxLength || clean.any(Char::isISOControl)) reject("$label inválido.")
        return clean
    }

    private fun validateInputLevelSession(value: InputLevelSession) {
        requireIdentifier(value.id, "Sessão de nível")
        requireIdentifier(value.microphoneDeviceId, "Microfone da sessão")
        if (value.actualInputDeviceId <= 0) reject("Dispositivo da sessão de nível inválido.")
        requireVisibleText(value.inputDeviceName, "Nome da entrada", 160)
        requireVisibleText(value.audioSourceName, "Fonte de áudio", 160)
        if (value.startedAtEpochMillis <= 0L || value.endedAtEpochMillis < value.startedAtEpochMillis) {
            reject("Cronologia da sessão de nível inválida.")
        }
        if (value.sampleCount !in 5..1_200) reject("Quantidade de amostras da sessão de nível inválida.")
        listOf(
            value.averageRmsDbfs to "RMS médio", value.minimumRmsDbfs to "RMS mínimo",
            value.maximumRmsDbfs to "RMS máximo", value.maximumPeakDbfs to "Pico máximo",
            value.averageBassDbfs to "Graves", value.averageMidDbfs to "Médios",
            value.averageTrebleDbfs to "Agudos",
        ).forEach { (level, label) -> requireFiniteInRange(level, -120.0, 0.0, label) }
        if (value.minimumRmsDbfs > value.averageRmsDbfs || value.averageRmsDbfs > value.maximumRmsDbfs ||
            value.maximumRmsDbfs > value.maximumPeakDbfs
        ) reject("Relação RMS/pico da sessão de nível inválida.")
    }

    private fun requireFiniteInRange(value: Double, minimum: Double, maximum: Double, label: String) {
        if (!value.isFinite() || value !in minimum..maximum) reject("$label fora do intervalo permitido.")
    }

    private fun maxSeverity(first: FeedbackSeverity, second: FeedbackSeverity): FeedbackSeverity =
        if (first.ordinal >= second.ordinal) first else second

    private fun reject(reason: String): Nothing = throw InvalidRuntimeData(reason)

    private class InvalidRuntimeData(message: String) : IllegalArgumentException(message)

    companion object {
        const val DEFAULT_PREFERENCES_NAME = "church_sound_runtime"
        private const val KEY_STATE = "runtime_state_v1"
        private const val CURRENT_SCHEMA_VERSION = 4
        private val USB_INPUT_DEVICE_TYPES = setOf(
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_USB_ACCESSORY,
            AudioDeviceInfo.TYPE_USB_HEADSET,
        )
        private val INTERFACE_INPUT_DEVICE_TYPES = setOf(
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_USB_ACCESSORY,
        )
    }
}

private object RuntimeJsonCodec {
    fun encode(state: ChurchSoundRuntimeState): String = JSONObject().apply {
        put("schemaVersion", state.schemaVersion)
        put("revision", state.revision)
        putNullable("microphone", state.microphone?.let(::microphone))
        putNullable("microphoneCalibration", state.microphoneCalibration?.let(::calibration))
        put("measurements", array(state.measurements, ::measurement))
        put("gainStagingSessions", array(state.gainStagingSessions, ::gainStagingSession))
        put("inputLevelSessions", array(state.inputLevelSessions, ::inputLevelSession))
        put("eq15", eq15(state.eq15))
        put("crossover", crossover(state.crossover))
        put("delay", delay(state.delay))
        put("subLevel", subLevel(state.subLevel))
        put("channelEqs", array(state.channelEqs, ::channelEq))
        put("profiles", array(state.profiles, ::profile))
        putNullable("activeProfileId", state.activeProfileId)
        put("notificationsEnabled", state.notificationsEnabled)
        put("feedbackIncidents", array(state.feedbackIncidents, ::incident))
        put("finalReports", array(state.finalReports, ::report))
        putNullable("lastUpdatedAtEpochMillis", state.lastUpdatedAtEpochMillis)
    }.toString()

    fun decode(encoded: String): ChurchSoundRuntimeState {
        val json = JSONObject(encoded)
        val schema = json.getInt("schemaVersion")
        require(schema in 1..4) { "Unsupported runtime schema" }
        return ChurchSoundRuntimeState(
            schemaVersion = schema,
            revision = json.getLong("revision"),
            microphone = json.objectOrNull("microphone")?.let(::microphone),
            microphoneCalibration = json.objectOrNull("microphoneCalibration")?.let(::calibration),
            measurements = json.arrayOrEmpty("measurements").mapObjects(::measurement),
            gainStagingSessions = json.arrayOrEmpty("gainStagingSessions").mapObjects { gainStagingSession(it, schema) },
            inputLevelSessions = json.arrayOrEmpty("inputLevelSessions").mapObjects(::inputLevelSession),
            eq15 = eq15(json.getJSONObject("eq15")),
            crossover = crossover(json.getJSONObject("crossover")),
            delay = delay(json.getJSONObject("delay")),
            subLevel = subLevel(json.getJSONObject("subLevel")),
            channelEqs = json.arrayOrEmpty("channelEqs").mapObjects(::channelEq),
            profiles = json.arrayOrEmpty("profiles").mapObjects(::profile),
            activeProfileId = json.stringOrNull("activeProfileId"),
            notificationsEnabled = json.getBoolean("notificationsEnabled"),
            feedbackIncidents = json.arrayOrEmpty("feedbackIncidents").mapObjects(::incident),
            finalReports = json.arrayOrEmpty("finalReports").mapObjects(::report),
            lastUpdatedAtEpochMillis = json.longOrNull("lastUpdatedAtEpochMillis"),
        )
    }

    private fun microphone(value: MicrophoneSelection) = JSONObject().apply {
        put("kind", value.kind.name); put("deviceId", value.deviceId); put("displayName", value.displayName)
        put("sampleRateHz", value.sampleRateHz); putNullable("bitDepth", value.bitDepth)
        put("rawCaptureSupported", value.rawCaptureSupported)
    }

    private fun microphone(json: JSONObject) = MicrophoneSelection(
        kind = enumValueOf(json.getString("kind")), deviceId = json.getString("deviceId"),
        displayName = json.getString("displayName"), sampleRateHz = json.getInt("sampleRateHz"),
        bitDepth = json.intOrNull("bitDepth"), rawCaptureSupported = json.getBoolean("rawCaptureSupported"),
    )

    private fun spectrum(value: SpectrumBin) = JSONObject().apply {
        put("frequencyHz", value.frequencyHz); put("levelDb", value.levelDb)
    }

    private fun spectrum(json: JSONObject) = SpectrumBin(json.getDouble("frequencyHz"), json.getDouble("levelDb"))

    private fun calibration(value: MicrophoneCalibration) = JSONObject().apply {
        put("id", value.id); put("microphoneDeviceId", value.microphoneDeviceId)
        put("measuredAtEpochMillis", value.measuredAtEpochMillis); put("noiseFloorDbfs", value.noiseFloorDbfs)
        put("response", array(value.response, ::spectrum))
    }

    private fun calibration(json: JSONObject) = MicrophoneCalibration(
        id = json.getString("id"), microphoneDeviceId = json.getString("microphoneDeviceId"),
        measuredAtEpochMillis = json.getLong("measuredAtEpochMillis"), noiseFloorDbfs = json.getDouble("noiseFloorDbfs"),
        response = json.getJSONArray("response").mapObjects(::spectrum),
    )

    private fun measurement(value: AcousticMeasurement) = JSONObject().apply {
        put("id", value.id); put("position", value.position.name); put("microphoneDeviceId", value.microphoneDeviceId)
        putNullable("calibrationId", value.calibrationId); put("measuredAtEpochMillis", value.measuredAtEpochMillis)
        put("durationMillis", value.durationMillis); put("inputLevelDbfs", value.inputLevelDbfs)
        put("spectrum", array(value.spectrum, ::spectrum))
        putNullable("coverageSessionId", value.coverageSessionId); putNullable("testSignal", value.testSignal)
        putNullable("testSignalLevelDbfs", value.testSignalLevelDbfs)
        putNullable("normalizedX", value.normalizedX); putNullable("normalizedY", value.normalizedY)
        putNullable("captureSessionId", value.captureSessionId); putNullable("actualInputDeviceId", value.actualInputDeviceId)
        putNullable("actualInputDeviceType", value.actualInputDeviceType); putNullable("inputDeviceName", value.inputDeviceName)
        putNullable("audioSourceName", value.audioSourceName); putNullable("unprocessedCapture", value.unprocessedCapture)
        put("activePreprocessing", JSONArray(value.activePreprocessing)); putNullable("sampleRateHz", value.sampleRateHz)
        putNullable("frameCount", value.frameCount); putNullable("maximumPeakDbfs", value.maximumPeakDbfs)
        putNullable("minimumRmsDbfs", value.minimumRmsDbfs); putNullable("maximumRmsDbfs", value.maximumRmsDbfs)
        putNullable("stabilityDb", value.stabilityDb)
        putNullable("baselineLevelDbfs", value.baselineLevelDbfs); putNullable("signalToBaselineDb", value.signalToBaselineDb)
        putNullable("pinkNoiseMatchScore", value.pinkNoiseMatchScore); putNullable("outputDeviceId", value.outputDeviceId)
        putNullable("stimulusCorrelationScore", value.stimulusCorrelationScore)
        putNullable("stimulusModulationDeltaDb", value.stimulusModulationDeltaDb)
        putNullable("outputDeviceType", value.outputDeviceType); putNullable("outputDeviceName", value.outputDeviceName)
        putNullable("systemVolumePercent", value.systemVolumePercent)
    }

    private fun measurement(json: JSONObject) = AcousticMeasurement(
        id = json.getString("id"), position = enumValueOf(json.getString("position")),
        microphoneDeviceId = json.getString("microphoneDeviceId"), calibrationId = json.stringOrNull("calibrationId"),
        measuredAtEpochMillis = json.getLong("measuredAtEpochMillis"), durationMillis = json.getLong("durationMillis"),
        inputLevelDbfs = json.getDouble("inputLevelDbfs"), spectrum = json.getJSONArray("spectrum").mapObjects(::spectrum),
        coverageSessionId = json.stringOrNull("coverageSessionId"), testSignal = json.stringOrNull("testSignal"),
        testSignalLevelDbfs = json.doubleOrNull("testSignalLevelDbfs"), normalizedX = json.doubleOrNull("normalizedX"),
        normalizedY = json.doubleOrNull("normalizedY"), captureSessionId = json.longOrNull("captureSessionId"),
        actualInputDeviceId = json.intOrNull("actualInputDeviceId"), actualInputDeviceType = json.intOrNull("actualInputDeviceType"),
        inputDeviceName = json.stringOrNull("inputDeviceName"), audioSourceName = json.stringOrNull("audioSourceName"),
        unprocessedCapture = json.booleanOrNull("unprocessedCapture"),
        activePreprocessing = json.arrayOrEmpty("activePreprocessing").mapStrings(), sampleRateHz = json.intOrNull("sampleRateHz"),
        frameCount = json.intOrNull("frameCount"), maximumPeakDbfs = json.doubleOrNull("maximumPeakDbfs"),
        minimumRmsDbfs = json.doubleOrNull("minimumRmsDbfs"), maximumRmsDbfs = json.doubleOrNull("maximumRmsDbfs"),
        stabilityDb = json.doubleOrNull("stabilityDb"),
        baselineLevelDbfs = json.doubleOrNull("baselineLevelDbfs"), signalToBaselineDb = json.doubleOrNull("signalToBaselineDb"),
        pinkNoiseMatchScore = json.doubleOrNull("pinkNoiseMatchScore"), outputDeviceId = json.intOrNull("outputDeviceId"),
        stimulusCorrelationScore = json.doubleOrNull("stimulusCorrelationScore"),
        stimulusModulationDeltaDb = json.doubleOrNull("stimulusModulationDeltaDb"),
        outputDeviceType = json.intOrNull("outputDeviceType"), outputDeviceName = json.stringOrNull("outputDeviceName"),
        systemVolumePercent = json.intOrNull("systemVolumePercent"),
    )

    private fun gainStagingSession(value: GainStagingSession) = JSONObject().apply {
        put("id", value.id); put("channelLabel", value.channelLabel); put("mode", value.mode.name)
        put("microphoneDeviceId", value.microphoneDeviceId); put("actualInputDeviceId", value.actualInputDeviceId)
        put("actualInputDeviceType", value.actualInputDeviceType)
        put("inputDeviceName", value.inputDeviceName); put("audioSourceName", value.audioSourceName)
        put("unprocessedCapture", value.unprocessedCapture)
        put("activePreprocessing", JSONArray(value.activePreprocessing)); put("sampleRateHz", value.sampleRateHz)
        put("measuredAtEpochMillis", value.measuredAtEpochMillis); put("durationMillis", value.durationMillis)
        put("frameCount", value.frameCount); put("averageRmsDbfs", value.averageRmsDbfs)
        put("maximumPeakDbfs", value.maximumPeakDbfs); put("minimumRmsDbfs", value.minimumRmsDbfs)
        put("maximumRmsDbfs", value.maximumRmsDbfs); put("stabilityDb", value.stabilityDb)
        put("gainDb", value.gainDb); put("faderDb", value.faderDb); put("masterDb", value.masterDb)
        put("confirmedRepresentativeSource", value.confirmedRepresentativeSource)
        put("confirmedSafeOutput", value.confirmedSafeOutput)
        put("confirmedPflOrDirectOut", value.confirmedPflOrDirectOut)
        put("verdict", value.verdict.name)
    }

    private fun gainStagingSession(json: JSONObject, schema: Int) = GainStagingSession(
        id = json.getString("id"), channelLabel = json.getString("channelLabel"),
        mode = enumValueOf(json.getString("mode")), microphoneDeviceId = json.getString("microphoneDeviceId"),
        actualInputDeviceId = json.getInt("actualInputDeviceId"), actualInputDeviceType = json.intOrNull("actualInputDeviceType") ?: 0,
        inputDeviceName = json.getString("inputDeviceName"),
        audioSourceName = json.getString("audioSourceName"), unprocessedCapture = json.getBoolean("unprocessedCapture"),
        activePreprocessing = json.arrayOrEmpty("activePreprocessing").mapStrings(), sampleRateHz = json.getInt("sampleRateHz"),
        measuredAtEpochMillis = json.getLong("measuredAtEpochMillis"), durationMillis = json.getLong("durationMillis"),
        frameCount = json.getInt("frameCount"), averageRmsDbfs = json.getDouble("averageRmsDbfs"),
        maximumPeakDbfs = json.getDouble("maximumPeakDbfs"), minimumRmsDbfs = json.getDouble("minimumRmsDbfs"),
        maximumRmsDbfs = json.getDouble("maximumRmsDbfs"), stabilityDb = json.getDouble("stabilityDb"),
        gainDb = json.getDouble("gainDb"), faderDb = json.getDouble("faderDb"), masterDb = json.getDouble("masterDb"),
        confirmedRepresentativeSource = json.booleanOrFalse("confirmedRepresentativeSource"),
        confirmedSafeOutput = json.booleanOrFalse("confirmedSafeOutput"),
        confirmedPflOrDirectOut = json.booleanOrFalse("confirmedPflOrDirectOut"),
        verdict = if (schema == 1 &&
            (!json.has("confirmedRepresentativeSource") || !json.has("confirmedSafeOutput") ||
                !json.has("confirmedPflOrDirectOut") || !json.has("actualInputDeviceType"))
        ) GainStagingVerdict.LEGACY_UNVERIFIED else enumValueOf(json.getString("verdict")),
    )

    private fun inputLevelSession(value: InputLevelSession) = JSONObject().apply {
        put("id", value.id); put("microphoneDeviceId", value.microphoneDeviceId)
        put("actualInputDeviceId", value.actualInputDeviceId); put("inputDeviceName", value.inputDeviceName)
        put("audioSourceName", value.audioSourceName); put("unprocessedCapture", value.unprocessedCapture)
        put("startedAtEpochMillis", value.startedAtEpochMillis); put("endedAtEpochMillis", value.endedAtEpochMillis)
        put("sampleCount", value.sampleCount); put("averageRmsDbfs", value.averageRmsDbfs)
        put("minimumRmsDbfs", value.minimumRmsDbfs); put("maximumRmsDbfs", value.maximumRmsDbfs)
        put("maximumPeakDbfs", value.maximumPeakDbfs); put("averageBassDbfs", value.averageBassDbfs)
        put("averageMidDbfs", value.averageMidDbfs); put("averageTrebleDbfs", value.averageTrebleDbfs)
    }

    private fun inputLevelSession(json: JSONObject) = InputLevelSession(
        id = json.getString("id"), microphoneDeviceId = json.getString("microphoneDeviceId"),
        actualInputDeviceId = json.getInt("actualInputDeviceId"), inputDeviceName = json.getString("inputDeviceName"),
        audioSourceName = json.getString("audioSourceName"), unprocessedCapture = json.getBoolean("unprocessedCapture"),
        startedAtEpochMillis = json.getLong("startedAtEpochMillis"), endedAtEpochMillis = json.getLong("endedAtEpochMillis"),
        sampleCount = json.getInt("sampleCount"), averageRmsDbfs = json.getDouble("averageRmsDbfs"),
        minimumRmsDbfs = json.getDouble("minimumRmsDbfs"), maximumRmsDbfs = json.getDouble("maximumRmsDbfs"),
        maximumPeakDbfs = json.getDouble("maximumPeakDbfs"), averageBassDbfs = json.getDouble("averageBassDbfs"),
        averageMidDbfs = json.getDouble("averageMidDbfs"), averageTrebleDbfs = json.getDouble("averageTrebleDbfs"),
    )

    private fun eqBand(value: EqBandGain) = JSONObject().apply {
        put("frequencyHz", value.frequencyHz); put("gainDb", value.gainDb)
    }

    private fun eqBand(json: JSONObject) = EqBandGain(json.getInt("frequencyHz"), json.getDouble("gainDb"))

    private fun eq15(value: Eq15Settings) = JSONObject().apply {
        put("enabled", value.enabled); put("bands", array(value.bands, ::eqBand))
        putNullable("updatedAtEpochMillis", value.updatedAtEpochMillis)
        put("origin", value.origin.name)
        put("sourceMeasurementIds", JSONArray(value.sourceMeasurementIds))
        putNullable("sourceCoverageSessionId", value.sourceCoverageSessionId)
        putNullable("recommendationAlgorithm", value.recommendationAlgorithm)
        putNullable("recommendationConfidence", value.recommendationConfidence?.name)
        put("sourceResponse", array(value.sourceResponse, ::spectrum))
        putNullable("sourceErrorDb", value.sourceErrorDb)
        putNullable("sourceMicrophoneDeviceId", value.sourceMicrophoneDeviceId)
        putNullable("sourceCalibrationId", value.sourceCalibrationId)
        putNullable("sourceInputDeviceId", value.sourceInputDeviceId)
        putNullable("sourceOutputDeviceId", value.sourceOutputDeviceId)
        putNullable("sourceSignalLevelDbfs", value.sourceSignalLevelDbfs)
        putNullable("sourceProtocolFingerprint", value.sourceProtocolFingerprint)
        putNullable("previousEnabled", value.previousEnabled)
        put("previousBands", array(value.previousBands, ::eqBand))
    }

    private fun eq15(json: JSONObject) = Eq15Settings(
        enabled = json.getBoolean("enabled"), bands = json.getJSONArray("bands").mapObjects(::eqBand),
        updatedAtEpochMillis = json.longOrNull("updatedAtEpochMillis"),
        origin = json.optString("origin").takeIf { it.isNotBlank() }?.let(Eq15Origin::valueOf) ?: Eq15Origin.MANUAL,
        sourceMeasurementIds = json.arrayOrEmpty("sourceMeasurementIds").mapStrings(),
        sourceCoverageSessionId = json.stringOrNull("sourceCoverageSessionId"),
        recommendationAlgorithm = json.stringOrNull("recommendationAlgorithm"),
        recommendationConfidence = json.stringOrNull("recommendationConfidence")?.let(SmartEqConfidence::valueOf),
        sourceResponse = json.arrayOrEmpty("sourceResponse").mapObjects(::spectrum),
        sourceErrorDb = json.doubleOrNull("sourceErrorDb"),
        sourceMicrophoneDeviceId = json.stringOrNull("sourceMicrophoneDeviceId"),
        sourceCalibrationId = json.stringOrNull("sourceCalibrationId"),
        sourceInputDeviceId = json.intOrNull("sourceInputDeviceId"),
        sourceOutputDeviceId = json.intOrNull("sourceOutputDeviceId"),
        sourceSignalLevelDbfs = json.doubleOrNull("sourceSignalLevelDbfs"),
        sourceProtocolFingerprint = json.stringOrNull("sourceProtocolFingerprint"),
        previousEnabled = if (json.has("previousEnabled") && !json.isNull("previousEnabled")) json.getBoolean("previousEnabled") else null,
        previousBands = json.arrayOrEmpty("previousBands").mapObjects(::eqBand),
    )

    private fun crossover(value: CrossoverSettings) = JSONObject().apply {
        putNullable("crossoverHz", value.crossoverHz); putNullable("recommendedHz", value.recommendedHz)
        putNullable("updatedAtEpochMillis", value.updatedAtEpochMillis)
    }

    private fun crossover(json: JSONObject) = CrossoverSettings(
        json.doubleOrNull("crossoverHz"), json.doubleOrNull("recommendedHz"), json.longOrNull("updatedAtEpochMillis"),
    )

    private fun delay(value: DelaySettings) = JSONObject().apply {
        putNullable("currentDelayMs", value.currentDelayMs); putNullable("recommendedDelayMs", value.recommendedDelayMs)
        putNullable("updatedAtEpochMillis", value.updatedAtEpochMillis)
    }

    private fun delay(json: JSONObject) = DelaySettings(
        json.doubleOrNull("currentDelayMs"), json.doubleOrNull("recommendedDelayMs"), json.longOrNull("updatedAtEpochMillis"),
    )

    private fun subLevel(value: SubLevelSettings) = JSONObject().apply {
        putNullable("currentLevelDb", value.currentLevelDb); putNullable("recommendedLevelDb", value.recommendedLevelDb)
        putNullable("updatedAtEpochMillis", value.updatedAtEpochMillis)
    }

    private fun subLevel(json: JSONObject) = SubLevelSettings(
        json.doubleOrNull("currentLevelDb"), json.doubleOrNull("recommendedLevelDb"), json.longOrNull("updatedAtEpochMillis"),
    )

    private fun parametricBand(value: ParametricEqBand) = JSONObject().apply {
        put("frequencyHz", value.frequencyHz); put("gainDb", value.gainDb); put("q", value.q)
    }

    private fun parametricBand(json: JSONObject) = ParametricEqBand(
        json.getDouble("frequencyHz"), json.getDouble("gainDb"), json.getDouble("q"),
    )

    private fun channelEq(value: ChannelEqSettings) = JSONObject().apply {
        put("channelId", value.channelId); put("channelName", value.channelName); putNullable("highPassHz", value.highPassHz)
        put("bands", array(value.bands, ::parametricBand)); put("updatedAtEpochMillis", value.updatedAtEpochMillis)
    }

    private fun channelEq(json: JSONObject) = ChannelEqSettings(
        channelId = json.getString("channelId"), channelName = json.getString("channelName"),
        highPassHz = json.doubleOrNull("highPassHz"), bands = json.getJSONArray("bands").mapObjects(::parametricBand),
        updatedAtEpochMillis = json.getLong("updatedAtEpochMillis"),
    )

    private fun configuration(value: RuntimeConfigurationSnapshot) = JSONObject().apply {
        put("eq15", eq15(value.eq15)); put("crossover", crossover(value.crossover)); put("delay", delay(value.delay))
        put("subLevel", subLevel(value.subLevel)); put("channelEqs", array(value.channelEqs, ::channelEq))
    }

    private fun configuration(json: JSONObject) = RuntimeConfigurationSnapshot(
        eq15(json.getJSONObject("eq15")), crossover(json.getJSONObject("crossover")), delay(json.getJSONObject("delay")),
        subLevel(json.getJSONObject("subLevel")), json.getJSONArray("channelEqs").mapObjects(::channelEq),
    )

    private fun profile(value: SoundProfile) = JSONObject().apply {
        put("id", value.id); put("name", value.name); put("kind", value.kind.name)
        put("createdAtEpochMillis", value.createdAtEpochMillis); put("updatedAtEpochMillis", value.updatedAtEpochMillis)
        put("configuration", configuration(value.configuration))
    }

    private fun profile(json: JSONObject) = SoundProfile(
        id = json.getString("id"), name = json.getString("name"), kind = enumValueOf(json.getString("kind")),
        createdAtEpochMillis = json.getLong("createdAtEpochMillis"), updatedAtEpochMillis = json.getLong("updatedAtEpochMillis"),
        configuration = configuration(json.getJSONObject("configuration")),
    )

    private fun incident(value: FeedbackIncident) = JSONObject().apply {
        put("id", value.id); put("frequencyHz", value.frequencyHz); putNullable("channelId", value.channelId)
        put("severity", value.severity.name); put("occurrences", value.occurrences)
        put("firstOccurredAtEpochMillis", value.firstOccurredAtEpochMillis)
        put("lastOccurredAtEpochMillis", value.lastOccurredAtEpochMillis)
        putNullable("captureSessionId", value.captureSessionId); putNullable("microphoneDeviceId", value.microphoneDeviceId)
        putNullable("actualInputDeviceId", value.actualInputDeviceId); putNullable("inputDeviceName", value.inputDeviceName)
        putNullable("audioSourceName", value.audioSourceName); putNullable("unprocessedCapture", value.unprocessedCapture)
        put("activePreprocessing", JSONArray(value.activePreprocessing))
        putNullable("lastLevelDbFs", value.lastLevelDbFs); putNullable("maximumLevelDbFs", value.maximumLevelDbFs)
        putNullable("lastProminenceDb", value.lastProminenceDb); putNullable("maximumProminenceDb", value.maximumProminenceDb)
        putNullable("lastConfidencePercent", value.lastConfidencePercent)
        putNullable("maximumConfidencePercent", value.maximumConfidencePercent)
        put("noticeOccurrences", value.noticeOccurrences); put("warningOccurrences", value.warningOccurrences)
        put("criticalOccurrences", value.criticalOccurrences)
        put("severityDistributionKnown", value.severityDistributionKnown)
    }

    private fun incident(json: JSONObject): FeedbackIncident {
        val distributionKnown = json.has("noticeOccurrences") && json.has("warningOccurrences") &&
            json.has("criticalOccurrences") && (json.booleanOrNull("severityDistributionKnown") ?: true)
        return FeedbackIncident(
            id = json.getString("id"), frequencyHz = json.getDouble("frequencyHz"), channelId = json.stringOrNull("channelId"),
            severity = enumValueOf(json.getString("severity")), occurrences = json.getLong("occurrences"),
            firstOccurredAtEpochMillis = json.getLong("firstOccurredAtEpochMillis"),
            lastOccurredAtEpochMillis = json.getLong("lastOccurredAtEpochMillis"),
            captureSessionId = json.stringOrNull("captureSessionId") ?: json.longOrNull("captureSessionId")?.let { "legacy-session-$it" },
            microphoneDeviceId = json.stringOrNull("microphoneDeviceId"),
            actualInputDeviceId = json.intOrNull("actualInputDeviceId"), inputDeviceName = json.stringOrNull("inputDeviceName"),
            audioSourceName = json.stringOrNull("audioSourceName"), unprocessedCapture = json.booleanOrNull("unprocessedCapture"),
            activePreprocessing = json.arrayOrEmpty("activePreprocessing").mapStrings(),
            lastLevelDbFs = json.doubleOrNull("lastLevelDbFs"), maximumLevelDbFs = json.doubleOrNull("maximumLevelDbFs"),
            lastProminenceDb = json.doubleOrNull("lastProminenceDb"), maximumProminenceDb = json.doubleOrNull("maximumProminenceDb"),
            lastConfidencePercent = json.intOrNull("lastConfidencePercent"),
            maximumConfidencePercent = json.intOrNull("maximumConfidencePercent"),
            noticeOccurrences = if (distributionKnown) json.getLong("noticeOccurrences") else 0L,
            warningOccurrences = if (distributionKnown) json.getLong("warningOccurrences") else 0L,
            criticalOccurrences = if (distributionKnown) json.getLong("criticalOccurrences") else 0L,
            severityDistributionKnown = distributionKnown,
        )
    }

    private fun report(value: FinalReport) = JSONObject().apply {
        put("id", value.id); put("churchName", value.churchName); put("generatedAtEpochMillis", value.generatedAtEpochMillis)
        put("microphoneDeviceId", value.microphoneDeviceId); putNullable("calibrationId", value.calibrationId)
        put("measurementIds", JSONArray(value.measurementIds)); put("averageSpectrum", array(value.averageSpectrum, ::spectrum))
        put("minimumInputLevelDbfs", value.minimumInputLevelDbfs); put("maximumInputLevelDbfs", value.maximumInputLevelDbfs)
        putNullable("activeProfileId", value.activeProfileId); put("configuration", configuration(value.configuration))
        put("feedbackIncidentCount", value.feedbackIncidentCount)
    }

    private fun report(json: JSONObject) = FinalReport(
        id = json.getString("id"), churchName = json.getString("churchName"), generatedAtEpochMillis = json.getLong("generatedAtEpochMillis"),
        microphoneDeviceId = json.getString("microphoneDeviceId"), calibrationId = json.stringOrNull("calibrationId"),
        measurementIds = json.getJSONArray("measurementIds").mapStrings(),
        averageSpectrum = json.getJSONArray("averageSpectrum").mapObjects(::spectrum),
        minimumInputLevelDbfs = json.getDouble("minimumInputLevelDbfs"), maximumInputLevelDbfs = json.getDouble("maximumInputLevelDbfs"),
        activeProfileId = json.stringOrNull("activeProfileId"), configuration = configuration(json.getJSONObject("configuration")),
        feedbackIncidentCount = json.getInt("feedbackIncidentCount"),
    )

    private fun <T> array(values: List<T>, encoder: (T) -> JSONObject) = JSONArray().apply {
        values.forEach { put(encoder(it)) }
    }

    private fun JSONObject.putNullable(key: String, value: Any?) {
        put(key, value ?: JSONObject.NULL)
    }

    private fun JSONObject.objectOrNull(key: String): JSONObject? =
        if (!has(key) || isNull(key)) null else getJSONObject(key)

    private fun JSONObject.stringOrNull(key: String): String? =
        if (!has(key) || isNull(key)) null else getString(key)

    private fun JSONObject.longOrNull(key: String): Long? =
        if (!has(key) || isNull(key)) null else getLong(key)

    private fun JSONObject.intOrNull(key: String): Int? =
        if (!has(key) || isNull(key)) null else getInt(key)

    private fun JSONObject.doubleOrNull(key: String): Double? =
        if (!has(key) || isNull(key)) null else getDouble(key)

    private fun JSONObject.booleanOrNull(key: String): Boolean? =
        if (!has(key) || isNull(key)) null else getBoolean(key)

    private fun JSONObject.booleanOrFalse(key: String): Boolean =
        has(key) && !isNull(key) && getBoolean(key)

    private fun JSONObject.arrayOrEmpty(key: String): JSONArray =
        if (!has(key) || isNull(key)) JSONArray() else getJSONArray(key)

    private fun <T> JSONArray.mapObjects(decoder: (JSONObject) -> T): List<T> =
        List(length()) { index -> decoder(getJSONObject(index)) }

    private fun JSONArray.mapStrings(): List<String> = List(length()) { index -> getString(index) }
}
