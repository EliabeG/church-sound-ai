package com.churchsoundai.app.audio

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioRouting
import android.media.MediaRecorder
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.util.Log
import java.io.Closeable
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.max
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class RealtimeAudioAnalyzer(
    context: Context,
) : Closeable {
    private val applicationContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lifecycleMutex = Mutex()
    private val activeRecord = AtomicReference<AudioRecord?>(null)
    private val pendingRecord = AtomicReference<AudioRecord?>(null)
    private val admissionRevision = AtomicLong(0)
    private val sessionRevision = AtomicLong(0)
    private val statePublicationLock = Any()
    private val closed = AtomicBoolean(false)
    private val routingThread = HandlerThread("ChurchSoundInputRoute").apply { start() }
    private val routingHandler = Handler(routingThread.looper)
    private var captureJob: Job? = null

    private val _state = MutableStateFlow<AudioAnalyzerState>(AudioAnalyzerState.Idle)
    val state: StateFlow<AudioAnalyzerState> = _state.asStateFlow()

    suspend fun start(config: AudioAnalysisConfig = AudioAnalysisConfig()): Result<Unit> {
        // Reserve admission before waiting for the lifecycle mutex. A synchronous lifecycle
        // quiesce invalidates this token, so an older queued start can never reopen the mic.
        val admission = admissionRevision.incrementAndGet()
        return withContext(Dispatchers.IO) {
            lifecycleMutex.withLock {
                if (admissionRevision.get() != admission) return@withLock Result.success(Unit)
                if (closed.get()) {
                    return@withLock Result.failure(
                        AudioBackendException(AudioBackendErrorCode.CLOSED, "O analisador de áudio já foi encerrado."),
                    )
                }
                runCatching { config.validate() }.getOrElse {
                    return@withLock failIfCurrent(
                        admission = admission,
                        code = AudioBackendErrorCode.INVALID_CONFIGURATION,
                        message = it.message ?: "Configuração de análise inválida.",
                        cause = it,
                    )
                }
                if (applicationContext.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                    return@withLock failIfCurrent(
                        admission = admission,
                        code = AudioBackendErrorCode.PERMISSION_DENIED,
                        message = "Autorize o acesso ao microfone antes de iniciar a medição.",
                    )
                }

            stopLocked(updateState = false)
            val session = synchronized(statePublicationLock) {
                if (admissionRevision.get() != admission) null else {
                    sessionRevision.incrementAndGet().also {
                        _state.value = AudioAnalyzerState.Starting(config)
                    }
                }
            } ?: return@withLock Result.success(Unit)
            var record: AudioRecord? = null
            try {
                val created = createAudioRecord(config)
                record = created.record
                val mayStart = synchronized(statePublicationLock) {
                    if (sessionRevision.get() != session || admissionRevision.get() != admission) false else {
                        pendingRecord.set(record)
                        true
                    }
                }
                if (!mayStart) {
                    safeStopAndRelease(record)
                    return@withLock Result.success(Unit)
                }
                // Never hold the state lock across vendor audio I/O. A lifecycle quiesce can
                // invalidate and release this pending recorder even if startRecording blocks.
                record.startRecording()
                check(record.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    "O dispositivo não iniciou a captura de áudio."
                }
                record.preferredDevice?.id?.let { expectedId ->
                    val routedId = record.routedDevice?.id
                    if (routedId != expectedId) {
                        throw AudioBackendException(
                            AudioBackendErrorCode.INPUT_DEVICE_NOT_FOUND,
                            "O Android roteou a captura para outra entrada. Selecione novamente o microfone.",
                        )
                    }
                }
                val routedDevice = record.routedDevice ?: throw AudioBackendException(
                    AudioBackendErrorCode.INPUT_DEVICE_NOT_FOUND,
                    "O Android não informou qual entrada está capturando. Selecione novamente o microfone.",
                )
                val input = AudioInputDescriptor(
                    deviceId = routedDevice.id,
                    deviceName = routedDevice.productName?.toString()?.takeIf(String::isNotBlank)
                        ?: "Entrada de áudio ${routedDevice.id}",
                    deviceType = routedDevice.type,
                    audioSource = created.audioSource,
                    audioSourceName = audioSourceName(created.audioSource),
                    unprocessedCapture = created.audioSource == MediaRecorder.AudioSource.UNPROCESSED,
                    // Android exposes the selected AudioSource but not a reliable public API that
                    // enumerates every vendor preprocessing effect attached to this AudioRecord.
                    // UNPROCESSED is therefore the only capture source treated as authoritative.
                    activePreprocessing = emptyList(),
                )
                val accepted = synchronized(statePublicationLock) {
                    if (sessionRevision.get() != session || admissionRevision.get() != admission) {
                        false
                    } else {
                        activeRecord.set(record)
                        pendingRecord.compareAndSet(record, null)
                        _state.value = AudioAnalyzerState.Running(config, input, session)
                        true
                    }
                }
                if (!accepted) {
                    safeStopAndRelease(record)
                    return@withLock Result.success(Unit)
                }
                captureJob = scope.launch { captureLoop(record, config, input, session) }
                Result.success(Unit)
            } catch (error: Throwable) {
                pendingRecord.compareAndSet(record, null)
                safeStopAndRelease(record)
                val backendError = error as? AudioBackendException
                failIfCurrent(
                    admission = admission,
                    session = session,
                    code = when {
                        backendError != null -> backendError.code
                        error is SecurityException -> AudioBackendErrorCode.PERMISSION_DENIED
                        else -> AudioBackendErrorCode.INPUT_INITIALIZATION_FAILED
                    },
                    message = when {
                        backendError != null -> backendError.message
                        error is SecurityException -> "O acesso ao microfone foi negado."
                        else -> "Não foi possível iniciar o microfone em 48 kHz."
                    },
                    cause = error,
                )
            }
        }
        }
    }

    suspend fun stop() {
        admissionRevision.incrementAndGet()
        withContext(Dispatchers.IO) {
            lifecycleMutex.withLock { stopLocked(updateState = true) }
        }
    }

    /** Invalidates the capture and stops the physical recorder before lifecycle callbacks return. */
    fun quiesceImmediately() {
        val records = synchronized(statePublicationLock) {
            admissionRevision.incrementAndGet()
            sessionRevision.incrementAndGet()
            if (!closed.get()) _state.value = AudioAnalyzerState.Idle
            activeRecord.get() to pendingRecord.getAndSet(null)
        }
        records.first?.let {
            runCatching {
                if (it.recordingState == AudioRecord.RECORDSTATE_RECORDING) it.stop()
            }
        }
        records.second?.let(::safeStopAndRelease)
    }

    @SuppressLint("MissingPermission")
    private fun createAudioRecord(config: AudioAnalysisConfig): CreatedAudioRecord {
        val minimumBuffer = AudioRecord.getMinBufferSize(
            CHURCH_AUDIO_SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minimumBuffer <= 0) throw IOException("AudioRecord.getMinBufferSize=$minimumBuffer")
        val bufferBytes = max(minimumBuffer, config.fftSize * Short.SIZE_BYTES * 2)
        val audioManager = checkNotNull(applicationContext.getSystemService(AudioManager::class.java)) {
            "AudioManager indisponível."
        }
        val preferredDevice = resolvePreferredInputDevice(
            audioManager = audioManager,
            preferredInputDeviceId = config.preferredInputDeviceId,
            requireBuiltInMicrophone = config.requireBuiltInMicrophone,
        )
        val supportsUnprocessed = audioManager
            .getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED)
            ?.equals("true", ignoreCase = true) == true
        val sources = buildList {
            if (config.preferUnprocessedInput && supportsUnprocessed) add(MediaRecorder.AudioSource.UNPROCESSED)
            add(MediaRecorder.AudioSource.VOICE_RECOGNITION)
            add(MediaRecorder.AudioSource.DEFAULT)
        }.distinct()

        var lastFailure: Throwable? = null
        for (source in sources) {
            val candidate = runCatching {
                AudioRecord.Builder()
                    .setAudioSource(source)
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(CHURCH_AUDIO_SAMPLE_RATE_HZ)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(bufferBytes)
                    .build()
            }.onFailure { lastFailure = it }.getOrNull() ?: continue
            if (candidate.state == AudioRecord.STATE_INITIALIZED &&
                candidate.sampleRate == CHURCH_AUDIO_SAMPLE_RATE_HZ
            ) {
                if (preferredDevice != null && !candidate.setPreferredDevice(preferredDevice)) {
                    candidate.release()
                    throw AudioBackendException(
                        AudioBackendErrorCode.INPUT_DEVICE_NOT_FOUND,
                        "Não foi possível selecionar o dispositivo de entrada ${preferredDevice.id}.",
                    )
                }
                return CreatedAudioRecord(candidate, source)
            }
            candidate.release()
        }
        throw IOException("Nenhuma fonte inicializou em 48 kHz.", lastFailure)
    }

    private fun resolvePreferredInputDevice(
        audioManager: AudioManager,
        preferredInputDeviceId: Int?,
        requireBuiltInMicrophone: Boolean,
    ): AudioDeviceInfo? {
        val inputDevices = audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS)
        if (preferredInputDeviceId != null) {
            return inputDevices.firstOrNull { it.id == preferredInputDeviceId }
                ?: throw AudioBackendException(
                    AudioBackendErrorCode.INPUT_DEVICE_NOT_FOUND,
                    "O dispositivo de entrada $preferredInputDeviceId não está conectado.",
                )
        }
        if (!requireBuiltInMicrophone) return null
        return inputDevices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_MIC }
            ?: throw AudioBackendException(
                AudioBackendErrorCode.INPUT_DEVICE_NOT_FOUND,
                "O microfone interno deste dispositivo não está disponível.",
            )
    }

    private suspend fun captureLoop(
        record: AudioRecord,
        config: AudioAnalysisConfig,
        input: AudioInputDescriptor,
        session: Long,
    ) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
        val shorts = ShortArray(config.fftSize)
        val samples = FloatArray(config.fftSize)
        val processor = FftProcessor(config)
        val expectedRouteId = input.deviceId
        val routingListener =
            AudioRouting.OnRoutingChangedListener { router ->
                routingFailure(expectedRouteId, router.routedDevice?.id)?.let { failure ->
                    // A selected USB/internal input must never silently become another microphone.
                    // Advancing the revision invalidates the session before another frame can be
                    // published; stopping AudioRecord also unblocks a pending blocking read.
                    val invalidated = synchronized(statePublicationLock) {
                        if (sessionRevision.get() == session) {
                            sessionRevision.set(session + 1L)
                            _state.value = AudioAnalyzerState.Failed(failure)
                            true
                        } else false
                    }
                    if (invalidated) {
                        runCatching { record.stop() }
                    }
                }
            }
        var filled = 0
        try {
            record.addOnRoutingChangedListener(routingListener, routingHandler)
            routingFailure(expectedRouteId, record.routedDevice?.id)?.let { failure ->
                throw AudioBackendException(failure.code, failure.userMessage)
            }
            while (scope.isActive && sessionRevision.get() == session) {
                val read = record.read(
                    shorts,
                    filled,
                    shorts.size - filled,
                    AudioRecord.READ_BLOCKING,
                )
                when {
                    read > 0 -> filled += read
                    read == 0 -> continue
                    read == AudioRecord.ERROR_DEAD_OBJECT -> throw IOException("Dispositivo de entrada desconectado.")
                    else -> throw IOException("Falha de leitura do microfone: $read")
                }
                if (filled == shorts.size) {
                    routingFailure(expectedRouteId, record.routedDevice?.id)?.let { failure ->
                        throw AudioBackendException(failure.code, failure.userMessage)
                    }
                    for (index in shorts.indices) samples[index] = shorts[index] / 32768f
                    val frame = processor.analyze(samples, System.nanoTime())
                    synchronized(statePublicationLock) {
                        if (sessionRevision.get() == session && activeRecord.get() === record) {
                            _state.value = AudioAnalyzerState.Running(config, input, session, frame)
                        }
                    }
                    filled = 0
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            Log.w(TAG, "Audio capture failed", error)
            synchronized(statePublicationLock) {
                if (sessionRevision.get() != session) return@synchronized
                val backendError = error as? AudioBackendException
                _state.value = AudioAnalyzerState.Failed(
                    AudioBackendFailure(
                        code = backendError?.code ?: if (
                            error.message?.contains("desconectado", ignoreCase = true) == true
                        ) AudioBackendErrorCode.DEVICE_DISCONNECTED else AudioBackendErrorCode.IO_FAILURE,
                        userMessage = backendError?.message
                            ?: "A captura de áudio foi interrompida. Conecte o dispositivo e tente novamente.",
                    ),
                )
            }
        } finally {
            runCatching { record.removeOnRoutingChangedListener(routingListener) }
            if (activeRecord.compareAndSet(record, null)) safeStopAndRelease(record)
        }
    }

    private suspend fun stopLocked(updateState: Boolean) {
        sessionRevision.incrementAndGet()
        val record = activeRecord.getAndSet(null)
        val pending = pendingRecord.getAndSet(null)
        val job = captureJob.also { captureJob = null }
        runCatching { if (record?.recordingState == AudioRecord.RECORDSTATE_RECORDING) record.stop() }
        job?.cancelAndJoin()
        runCatching { record?.release() }
        if (pending !== record) safeStopAndRelease(pending)
        if (updateState && !closed.get()) _state.value = AudioAnalyzerState.Idle
    }

    private fun fail(
        code: AudioBackendErrorCode,
        message: String,
        cause: Throwable? = null,
    ): Result<Unit> {
        val failure = AudioBackendFailure(code, message)
        _state.value = AudioAnalyzerState.Failed(failure)
        if (cause != null) Log.w(TAG, message, cause)
        return Result.failure(AudioBackendException(code, message, cause))
    }

    private fun failIfCurrent(
        admission: Long,
        code: AudioBackendErrorCode,
        message: String,
        session: Long? = null,
        cause: Throwable? = null,
    ): Result<Unit> = synchronized(statePublicationLock) {
        if (admissionRevision.get() != admission || (session != null && sessionRevision.get() != session)) {
            Result.success(Unit)
        } else {
            fail(code, message, cause)
        }
    }

    override fun close() {
        admissionRevision.incrementAndGet()
        runBlocking {
            lifecycleMutex.withLock {
                if (closed.compareAndSet(false, true)) stopLocked(updateState = false)
            }
        }
        scope.cancel()
        routingThread.quitSafely()
        _state.value = AudioAnalyzerState.Idle
    }

    private fun safeStopAndRelease(record: AudioRecord?) {
        if (record == null) return
        runCatching { if (record.recordingState == AudioRecord.RECORDSTATE_RECORDING) record.stop() }
        runCatching { record.release() }
    }

    private companion object {
        const val TAG = "RealtimeAudioAnalyzer"
    }

    private data class CreatedAudioRecord(
        val record: AudioRecord,
        val audioSource: Int,
    )
}

private fun audioSourceName(source: Int): String = when (source) {
    MediaRecorder.AudioSource.UNPROCESSED -> "Não processada (UNPROCESSED)"
    MediaRecorder.AudioSource.VOICE_RECOGNITION -> "Reconhecimento de voz (aproximada)"
    MediaRecorder.AudioSource.DEFAULT -> "Padrão do Android (aproximada)"
    else -> "Fonte Android $source"
}

internal fun routingFailure(expectedRouteId: Int, routedRouteId: Int?): AudioBackendFailure? =
    if (routedRouteId == expectedRouteId) {
        null
    } else {
        AudioBackendFailure(
            code = AudioBackendErrorCode.DEVICE_DISCONNECTED,
            userMessage = "A entrada de áudio mudou durante a captura. Selecione novamente o microfone.",
        )
    }
