package com.churchsoundai.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRouting
import android.media.AudioTrack
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.util.Log
import java.io.Closeable
import java.io.IOException
import java.util.Random
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class RealtimeSignalGenerator(
    context: Context,
) : Closeable {
    private val applicationContext = context.applicationContext
    private val audioManager = applicationContext.getSystemService(AudioManager::class.java)
    private val audioDispatcher = Executors.newSingleThreadExecutor { task ->
        Thread(task, "ChurchSound-SignalAudio")
    }.asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + audioDispatcher)
    private val callbackThread = HandlerThread(
        "ChurchSound-SignalSafety",
        Process.THREAD_PRIORITY_AUDIO,
    ).apply { start() }
    private val callbackHandler = Handler(callbackThread.looper)
    private val lifecycleMutex = Mutex()
    private val activeTrack = AtomicReference<AudioTrack?>(null)
    private val activeFocusRequest = AtomicReference<AudioFocusRequest?>(null)
    private val activeConfig = AtomicReference<SignalGeneratorConfig?>(null)
    private val sessionRevision = AtomicLong(0)
    private val statePublicationLock = Any()
    private val closed = AtomicBoolean(false)
    private var playbackJob: Job? = null

    private val _state = MutableStateFlow<SignalGeneratorState>(SignalGeneratorState.Idle)
    val state: StateFlow<SignalGeneratorState> = _state.asStateFlow()

    suspend fun start(config: SignalGeneratorConfig): Result<Unit> = withContext(Dispatchers.IO) {
        lifecycleMutex.withLock {
        if (closed.get()) return@withLock closedFailure()
        runCatching { config.validate() }.getOrElse {
            val message = it.message ?: "Configuração de sinal inválida."
            return@withLock if (_state.value is SignalGeneratorState.Running && activeTrack.get() != null) {
                Result.failure(AudioBackendException(AudioBackendErrorCode.INVALID_CONFIGURATION, message, it))
            } else {
                fail(AudioBackendErrorCode.INVALID_CONFIGURATION, message, it)
            }
        }

        val current = _state.value as? SignalGeneratorState.Running
        if (current?.config == config && activeTrack.get() != null) {
            return@withLock Result.success(Unit)
        }

        stopLocked(updateState = false)
        _state.value = SignalGeneratorState.Starting(config)
        val session = sessionRevision.incrementAndGet()
        var track: AudioTrack? = null
        var focusRequest: AudioFocusRequest? = null
        try {
            focusRequest = requestAudioFocus(session)
            activeFocusRequest.set(focusRequest)
            ensureSessionActive(session)
            track = createAudioTrack()
            activeTrack.set(track)
            ensureSessionActive(session)
            val volumeResult = track.setVolume(0f)
            if (volumeResult < 0) throw IOException("A saída recusou a rampa de proteção.")
            track.play()
            check(track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                "O dispositivo não iniciou a reprodução."
            }
            val primingSilence = ShortArray(ROUTE_PRIME_SAMPLES)
            val primed = track.write(
                primingSilence,
                0,
                primingSilence.size,
                AudioTrack.WRITE_BLOCKING,
            )
            if (primed != primingSilence.size) {
                throw IOException("A saída não aceitou o quadro inicial de segurança: $primed")
            }
            val initialRoute = track.routedDevice ?: throw AudioBackendException(
                AudioBackendErrorCode.OUTPUT_INITIALIZATION_FAILED,
                "O Android não informou qual saída reproduzirá o teste. Reconecte a saída e tente novamente.",
            )
            check(track.setPreferredDevice(initialRoute)) {
                "O Android não permitiu fixar a saída ${initialRoute.productName}."
            }
            ensureSessionActive(session)
            val startedAtNanos = System.nanoTime()
            val handedOff = synchronized(statePublicationLock) {
                if (sessionRevision.get() != session || closed.get()) {
                    false
                } else {
                    activeConfig.set(config)
                    _state.value = SignalGeneratorState.Running(
                        config = config,
                        framesWritten = 0,
                        startedAtNanos = startedAtNanos,
                        outputDeviceId = initialRoute.id,
                        outputDeviceName = initialRoute.productName.toString(),
                        outputDeviceType = initialRoute.type,
                        systemVolumePercent = systemVolumePercent(),
                    )
                    playbackJob = scope.launch {
                        playbackLoop(
                            track = track,
                            focusRequest = focusRequest,
                            config = config,
                            session = session,
                            expectedRouteId = initialRoute.id,
                            outputDeviceName = initialRoute.productName.toString(),
                            outputDeviceType = initialRoute.type,
                            startedAtNanos = startedAtNanos,
                        )
                    }
                    true
                }
            }
            if (!handedOff) ensureSessionActive(session)
            Result.success(Unit)
        } catch (error: Throwable) {
            safeStopAndRelease(track)
            activeTrack.compareAndSet(track, null)
            activeConfig.set(null)
            focusRequest?.let(::abandonAudioFocus)
            activeFocusRequest.compareAndSet(focusRequest, null)
            if (sessionRevision.get() != session) {
                Result.failure(error)
            } else {
                fail(
                    if (error is AudioBackendException) error.code
                    else AudioBackendErrorCode.OUTPUT_INITIALIZATION_FAILED,
                    if (error is AudioBackendException) error.message
                    else "Não foi possível iniciar a saída de áudio em 48 kHz.",
                    error,
                )
            }
        }
        }
    }

    suspend fun stop() {
        withContext(Dispatchers.IO) {
            lifecycleMutex.withLock { stopLocked(updateState = true) }
        }
    }

    suspend fun updateLevelDbFs(levelDbFs: Float): Result<Unit> = lifecycleMutex.withLock {
        val running = _state.value as? SignalGeneratorState.Running ?: return@withLock Result.success(Unit)
        val updatedConfig = running.config.copy(levelDbFs = levelDbFs)
        runCatching { updatedConfig.validate() }.getOrElse {
            return@withLock Result.failure(
                AudioBackendException(
                    AudioBackendErrorCode.INVALID_CONFIGURATION,
                    it.message ?: "Nível de sinal inválido.",
                    it,
                ),
            )
        }
        val track = activeTrack.get() ?: return@withLock fail(
            AudioBackendErrorCode.IO_FAILURE,
            "A saída de áudio não está mais ativa.",
        )
        val session = sessionRevision.get()
        val published = synchronized(statePublicationLock) {
            val latest = _state.value as? SignalGeneratorState.Running
            if (latest == null || sessionRevision.get() != session || activeTrack.get() !== track) {
                false
            } else {
                val latestConfig = latest.config.copy(levelDbFs = levelDbFs)
                activeConfig.set(latestConfig)
                _state.value = latest.copy(config = latestConfig)
                true
            }
        }
        if (published) {
            Result.success(Unit)
        } else {
            Result.failure(
                AudioBackendException(
                    AudioBackendErrorCode.DEVICE_DISCONNECTED,
                    "A saída deixou de estar disponível antes da alteração de nível.",
                ),
            )
        }
    }

    private fun requestAudioFocus(session: Long): AudioFocusRequest {
        val attributes = playbackAttributes()
        lateinit var request: AudioFocusRequest
        val listener = AudioManager.OnAudioFocusChangeListener { change ->
            if (shouldStopForAudioFocusChange(change)) {
                invalidateSessionImmediately(
                    session = session,
                    failure = AudioBackendFailure(
                        AudioBackendErrorCode.AUDIO_FOCUS_DENIED,
                        "A reprodução foi interrompida porque outro aplicativo assumiu o áudio.",
                    ),
                )
            }
        }
        request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
            .setAudioAttributes(attributes)
            .setAcceptsDelayedFocusGain(false)
            .setWillPauseWhenDucked(true)
            .setOnAudioFocusChangeListener(listener, callbackHandler)
            .build()
        val result = audioManager?.requestAudioFocus(request) ?: AudioManager.AUDIOFOCUS_REQUEST_FAILED
        if (result != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            throw AudioBackendException(
                AudioBackendErrorCode.AUDIO_FOCUS_DENIED,
                "Outro aplicativo está usando a saída de áudio. Tente novamente quando ela estiver livre.",
            )
        }
        return request
    }

    private fun createAudioTrack(): AudioTrack {
        val minimumBuffer = AudioTrack.getMinBufferSize(
            CHURCH_AUDIO_SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minimumBuffer <= 0) throw IOException("AudioTrack.getMinBufferSize=$minimumBuffer")
        val bufferBytes = max(minimumBuffer, PLAYBACK_CHUNK_SAMPLES * Short.SIZE_BYTES * 2)
        val track = AudioTrack.Builder()
            .setAudioAttributes(playbackAttributes())
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(CHURCH_AUDIO_SAMPLE_RATE_HZ)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(bufferBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .build()
        if (track.state != AudioTrack.STATE_INITIALIZED || track.sampleRate != CHURCH_AUDIO_SAMPLE_RATE_HZ) {
            track.release()
            throw IOException("A saída não aceitou 48 kHz.")
        }
        return track
    }

    private suspend fun playbackLoop(
        track: AudioTrack,
        focusRequest: AudioFocusRequest,
        config: SignalGeneratorConfig,
        session: Long,
        expectedRouteId: Int,
        outputDeviceName: String,
        outputDeviceType: Int,
        startedAtNanos: Long,
    ) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
        val renderer = SignalRenderer(config)
        val buffer = ShortArray(PLAYBACK_CHUNK_SAMPLES)
        var appliedGain = 0f
        val routingListener = AudioRouting.OnRoutingChangedListener { router ->
            outputRoutingFailure(expectedRouteId, router.routedDevice?.id)?.let { failure ->
                invalidateSessionImmediately(session, failure, track)
            }
        }
        val deviceCallback = object : AudioDeviceCallback() {
            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
                if (removedDevices.any { it.id == expectedRouteId }) {
                    invalidateSessionImmediately(
                        session = session,
                        failure = AudioBackendFailure(
                            AudioBackendErrorCode.DEVICE_DISCONNECTED,
                            "A saída $outputDeviceName foi desconectada. O sinal foi silenciado por segurança.",
                        ),
                        track = track,
                    )
                }
            }
        }
        var framesWritten = 0L
        var lastPublishedFrames = 0L
        try {
            audioManager?.registerAudioDeviceCallback(deviceCallback, callbackHandler)
            track.addOnRoutingChangedListener(routingListener, callbackHandler)
            outputRoutingFailure(expectedRouteId, track.routedDevice?.id)?.let { failure ->
                throw AudioBackendException(failure.code, failure.userMessage)
            }
            while (scope.isActive && sessionRevision.get() == session && !renderer.finished) {
                val targetGain = levelDbFsToLinear((activeConfig.get() ?: config).levelDbFs)
                // Level reductions are fail-safe and take effect in one short block. Only increases
                // are ramped to avoid an abrupt burst.
                appliedGain = safeNextGain(appliedGain, targetGain)
                if (track.setVolume(appliedGain) < 0) {
                    throw IOException("A saída recusou a atualização do nível digital.")
                }
                outputRoutingFailure(expectedRouteId, track.routedDevice?.id)?.let { failure ->
                    invalidateSessionImmediately(session, failure, track)
                    break
                }
                val generatedSamples = renderer.fill(buffer)
                if (generatedSamples <= 0) break
                var offset = 0
                while (offset < generatedSamples) {
                    if (sessionRevision.get() != session) break
                    val written = track.write(buffer, offset, generatedSamples - offset, AudioTrack.WRITE_BLOCKING)
                    when {
                        written > 0 -> offset += written
                        written == AudioTrack.ERROR_DEAD_OBJECT -> throw IOException("Dispositivo de saída desconectado.")
                        else -> throw IOException("Falha ao reproduzir o sinal: $written")
                    }
                }
                framesWritten += generatedSamples
                if (framesWritten - lastPublishedFrames >= CHURCH_AUDIO_SAMPLE_RATE_HZ / 4L &&
                    sessionRevision.get() == session
                ) {
                    synchronized(statePublicationLock) {
                        if (sessionRevision.get() == session) {
                            _state.value = SignalGeneratorState.Running(
                                config = activeConfig.get() ?: config,
                                framesWritten = framesWritten,
                                startedAtNanos = startedAtNanos,
                                outputDeviceId = expectedRouteId,
                                outputDeviceName = outputDeviceName,
                                outputDeviceType = outputDeviceType,
                                systemVolumePercent = systemVolumePercent(),
                            )
                        }
                    }
                    lastPublishedFrames = framesWritten
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            Log.w(TAG, "Signal playback failed", error)
            synchronized(statePublicationLock) {
                if (sessionRevision.get() != session) return@synchronized
                val backendError = error as? AudioBackendException
                _state.value = SignalGeneratorState.Failed(
                    AudioBackendFailure(
                        code = backendError?.code ?: if (
                            error.message?.contains("desconectado", ignoreCase = true) == true
                        ) AudioBackendErrorCode.DEVICE_DISCONNECTED else AudioBackendErrorCode.IO_FAILURE,
                        userMessage = backendError?.message
                            ?: "A reprodução do sinal foi interrompida. Verifique a saída de áudio e tente novamente.",
                    ),
                )
            }
        } finally {
            runCatching { audioManager?.unregisterAudioDeviceCallback(deviceCallback) }
            runCatching { track.removeOnRoutingChangedListener(routingListener) }
            if (activeTrack.compareAndSet(track, null)) {
                activeConfig.set(null)
                safeStopAndRelease(track)
            }
            if (activeFocusRequest.compareAndSet(focusRequest, null)) abandonAudioFocus(focusRequest)
            if (sessionRevision.get() == session && _state.value is SignalGeneratorState.Running) {
                _state.value = SignalGeneratorState.Idle
            }
        }
    }

    private suspend fun stopLocked(updateState: Boolean) {
        sessionRevision.incrementAndGet()
        val track = activeTrack.getAndSet(null)
        activeConfig.set(null)
        val focusRequest = activeFocusRequest.getAndSet(null)
        val job = playbackJob.also { playbackJob = null }
        runCatching { track?.setVolume(0f) }
        runCatching { if (track?.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop() }
        job?.cancelAndJoin()
        runCatching { track?.release() }
        focusRequest?.let(::abandonAudioFocus)
        if (updateState && !closed.get()) _state.value = SignalGeneratorState.Idle
    }

    /**
     * Synchronously invalidates and mutes an unsafe session on the dedicated audio callback thread.
     * Cleanup remains owned by playbackLoop/finally, so an old callback can never stop a newer
     * session while still guaranteeing that buffered PCM is muted before another write occurs.
     */
    private fun invalidateSessionImmediately(
        session: Long,
        failure: AudioBackendFailure,
        track: AudioTrack? = activeTrack.get(),
    ): Boolean = synchronized(statePublicationLock) {
        if (closed.get() || !sessionRevision.compareAndSet(session, session + 1L)) {
            return@synchronized false
        }
        emergencySilence(track)
        _state.value = SignalGeneratorState.Failed(failure)
        true
    }

    /** Immediate lifecycle interlock; resource cleanup follows asynchronously through [stop]. */
    fun quiesceImmediately() {
        synchronized(statePublicationLock) {
            sessionRevision.incrementAndGet()
            emergencySilence(activeTrack.get())
            if (!closed.get()) {
                _state.value = SignalGeneratorState.Idle
            }
        }
    }

    private fun emergencySilence(track: AudioTrack?) {
        if (track == null) return
        runCatching { track.setVolume(0f) }
        runCatching { track.pause() }
        runCatching { track.flush() }
        runCatching { track.stop() }
    }

    private fun ensureSessionActive(session: Long) {
        if (sessionRevision.get() != session || closed.get()) {
            throw AudioBackendException(
                AudioBackendErrorCode.IO_FAILURE,
                "A inicialização do sinal foi interrompida por segurança.",
            )
        }
    }

    private fun playbackAttributes(): AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    private fun abandonAudioFocus(request: AudioFocusRequest) {
        runCatching { audioManager?.abandonAudioFocusRequest(request) }
    }

    private fun systemVolumePercent(): Int {
        val manager = audioManager ?: return 0
        val maximum = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return (manager.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f / maximum)
            .roundToInt()
            .coerceIn(0, 100)
    }

    private fun fail(
        code: AudioBackendErrorCode,
        message: String,
        cause: Throwable? = null,
    ): Result<Unit> {
        val failure = AudioBackendFailure(code, message)
        _state.value = SignalGeneratorState.Failed(failure)
        if (cause != null) Log.w(TAG, message, cause)
        return Result.failure(AudioBackendException(code, message, cause))
    }

    private fun closedFailure(): Result<Unit> = fail(
        AudioBackendErrorCode.CLOSED,
        "O gerador de sinais já foi encerrado.",
    )

    override fun close() {
        runBlocking {
            lifecycleMutex.withLock {
                if (closed.compareAndSet(false, true)) stopLocked(updateState = false)
            }
        }
        scope.cancel()
        callbackThread.quitSafely()
        audioDispatcher.close()
        _state.value = SignalGeneratorState.Idle
    }

    private fun safeStopAndRelease(track: AudioTrack?) {
        if (track == null) return
        runCatching { track.setVolume(0f) }
        runCatching { if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop() }
        runCatching { track.flush() }
        runCatching { track.release() }
    }

    internal class SignalRenderer(
        private val config: SignalGeneratorConfig,
        private val random: Random = Random(),
    ) {
        private var sampleIndex = 0L
        private var phase = 0.0
        private var pinkB0 = 0.0
        private var pinkB1 = 0.0
        private var pinkB2 = 0.0
        private var pinkB3 = 0.0
        private var pinkB4 = 0.0
        private var pinkB5 = 0.0
        private var pinkB6 = 0.0
        private var coverageEnvelope = 1.0

        val finished: Boolean
            get() = (config.signal as? TestSignal.Sweep)?.let { sweep ->
                !sweep.repeat && sampleIndex >= (sweep.durationSeconds * CHURCH_AUDIO_SAMPLE_RATE_HZ).toLong()
            } ?: false

        fun fill(output: ShortArray): Int {
            val requestedSamples = (config.signal as? TestSignal.Sweep)?.takeIf { !it.repeat }?.let { sweep ->
                val total = (sweep.durationSeconds * CHURCH_AUDIO_SAMPLE_RATE_HZ).toLong().coerceAtLeast(1L)
                (total - sampleIndex).coerceIn(0L, output.size.toLong()).toInt()
            } ?: output.size
            for (index in 0 until requestedSamples) {
                var raw = when (val signal = config.signal) {
                    TestSignal.WhiteNoise -> whiteNoise()
                    TestSignal.PinkNoise -> pinkNoise()
                    is TestSignal.Sine -> sine(signal.frequencyHz.toDouble())
                    is TestSignal.Sweep -> sweep(signal)
                    is TestSignal.Impulse -> impulse(signal.intervalMillis, polarity = false, inverted = false)
                    is TestSignal.Polarity -> impulse(signal.intervalMillis, polarity = true, inverted = signal.inverted)
                }
                if (config.coverageCoded) {
                    val target = if (CoverageStimulusPattern.isOnAtSample(sampleIndex)) 1.0
                    else 10.0.pow(-CoverageStimulusPattern.OFF_ATTENUATION_DB / 20.0)
                    // ~10 ms smoothing avoids switching clicks while retaining the known code.
                    coverageEnvelope += (target - coverageEnvelope) * .002
                    raw *= coverageEnvelope
                }
                // Signal level is controlled by AudioTrack.setVolume so it can be changed live
                // without restarting the waveform or resetting sweep phase.
                output[index] = raw.coerceIn(-1.0, 1.0)
                    .times(Short.MAX_VALUE)
                    .toInt()
                    .toShort()
                sampleIndex += 1
            }
            if (requestedSamples < output.size) output.fill(0, requestedSamples)
            return requestedSamples
        }

        private fun sine(frequencyHz: Double): Double {
            val value = sin(phase)
            phase += 2.0 * PI * frequencyHz / CHURCH_AUDIO_SAMPLE_RATE_HZ
            if (phase >= 2.0 * PI) phase -= 2.0 * PI
            return value
        }

        private fun sweep(signal: TestSignal.Sweep): Double {
            val durationSamples = max(1L, (signal.durationSeconds * CHURCH_AUDIO_SAMPLE_RATE_HZ).toLong())
            val position = if (signal.repeat) sampleIndex % durationSamples else minOf(sampleIndex, durationSamples - 1)
            val denominator = if (signal.repeat) durationSamples else max(1L, durationSamples - 1L)
            val progress = position.toDouble() / denominator
            val frequency = signal.startFrequencyHz *
                (signal.endFrequencyHz / signal.startFrequencyHz).toDouble().pow(progress)
            return sine(frequency)
        }

        private fun whiteNoise(): Double = random.nextDouble() * 2.0 - 1.0

        /** Paul Kellet's compact pinking filter, scaled to stay close to full-scale peak. */
        private fun pinkNoise(): Double {
            val white = whiteNoise()
            pinkB0 = 0.99886 * pinkB0 + white * 0.0555179
            pinkB1 = 0.99332 * pinkB1 + white * 0.0750759
            pinkB2 = 0.96900 * pinkB2 + white * 0.1538520
            pinkB3 = 0.86650 * pinkB3 + white * 0.3104856
            pinkB4 = 0.55000 * pinkB4 + white * 0.5329522
            pinkB5 = -0.7616 * pinkB5 - white * 0.0168980
            val pink = pinkB0 + pinkB1 + pinkB2 + pinkB3 + pinkB4 + pinkB5 + pinkB6 + white * 0.5362
            pinkB6 = white * 0.115926
            return (pink * 0.11).coerceIn(-1.0, 1.0)
        }

        private fun impulse(intervalMillis: Int, polarity: Boolean, inverted: Boolean): Double {
            val period = max(1L, CHURCH_AUDIO_SAMPLE_RATE_HZ * intervalMillis / 1_000L)
            val position = (sampleIndex % period).toInt()
            val shape = if (polarity) POLARITY_PULSE else IMPULSE_PULSE
            val value = shape.getOrElse(position) { 0.0 }
            return if (inverted) -value else value
        }
    }

    private companion object {
        const val TAG = "RealtimeSignalGenerator"
        // 512 frames = 10.7 ms at 48 kHz, bounding route/focus polling latency well below 50 ms.
        const val PLAYBACK_CHUNK_SAMPLES = 512
        const val ROUTE_PRIME_SAMPLES = 256
        val IMPULSE_PULSE = doubleArrayOf(1.0)
        val POLARITY_PULSE = doubleArrayOf(1.0, -0.35, -0.22, -0.14, -0.08, -0.04)
    }
}

internal fun levelDbFsToLinear(levelDbFs: Float): Float =
    10.0.pow(levelDbFs.toDouble() / 20.0).toFloat().coerceIn(0f, 1f)

/** Smooths every requested level change, including start-up, to avoid a sudden full-level burst. */
internal fun rampGain(current: Float, target: Float): Float {
    val boundedTarget = target.coerceIn(0f, 1f)
    val next = current.coerceIn(0f, 1f) + (boundedTarget - current.coerceIn(0f, 1f)) * 0.35f
    return if (kotlin.math.abs(next - boundedTarget) < 0.0001f) boundedTarget else next
}

/** A reduction is immediate for safety; only an increase is gently ramped. */
internal fun safeNextGain(current: Float, target: Float): Float =
    if (target <= current) target.coerceIn(0f, 1f) else rampGain(current, target)

internal fun shouldStopForAudioFocusChange(change: Int): Boolean =
    change < AudioManager.AUDIOFOCUS_GAIN

internal fun outputRoutingFailure(expectedRouteId: Int, routedRouteId: Int?): AudioBackendFailure? =
    if (routedRouteId == expectedRouteId) {
        null
    } else {
        AudioBackendFailure(
            AudioBackendErrorCode.DEVICE_DISCONNECTED,
            "A saída de áudio mudou durante o teste. Verifique a conexão antes de continuar.",
        )
    }
