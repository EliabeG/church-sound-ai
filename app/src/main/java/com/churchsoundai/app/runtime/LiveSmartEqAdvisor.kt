package com.churchsoundai.app.runtime

import android.media.AudioDeviceInfo
import com.churchsoundai.app.audio.AudioAnalysisFrame
import com.churchsoundai.app.audio.CoverageStimulusPattern
import com.churchsoundai.app.audio.LogSpectrumBand
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt

enum class LiveSmartEqStatus { WAITING, LISTENING, LOW_SIGNAL, CLIPPING, UNVERIFIED, UNSTABLE, STALE, READY }
enum class LiveSmartEqReferenceMode { PROGRAM_MATERIAL, PINK_NOISE, WHITE_NOISE }

data class LiveSmartEqEvidence(
    val nowNanos: Long,
    val analyzerSessionId: Long,
    val stimulusStartedAtNanos: Long,
    val codedPinkNoise: Boolean,
    val externalOutput: Boolean,
    val manualExternalPinkNoise: Boolean = false,
    val referenceMode: LiveSmartEqReferenceMode = LiveSmartEqReferenceMode.PINK_NOISE,
    val unprocessedInput: Boolean,
    val activePreprocessing: List<String>,
    val baselineRmsDbFs: Double?,
)

data class LiveSmartEqAdvice(
    val frequencyHz: Int,
    val measuredDeviationDb: Double,
    val gainDb: Double,
    val temporallyStable: Boolean = true,
) {
    val instruction: String
        get() = when {
            gainDb >= .5 -> "${formatFrequency(frequencyHz)}: ${formatAmount(abs(measuredDeviationDb))} dB abaixo → aumente ${formatAmount(gainDb)} dB"
            gainDb <= -.5 -> "${formatFrequency(frequencyHz)}: ${formatAmount(abs(measuredDeviationDb))} dB acima → diminua ${formatAmount(abs(gainDb))} dB"
            measuredDeviationDb <= -2.0 -> "Falta em ${formatFrequency(frequencyHz)} — confirme em outro ponto antes de aumentar"
            else -> "Mantenha ${formatFrequency(frequencyHz)}"
        }

    private fun formatFrequency(value: Int): String = if (value >= 1_000) {
        val khz = value / 1_000.0
        "${if (khz % 1.0 == 0.0) khz.toInt().toString() else "%.1f".format(khz)} kHz"
    } else "$value Hz"

    private fun formatAmount(value: Double): String = if (value % 1.0 == 0.0) value.toInt().toString() else "%.1f".format(value)
}

data class LiveSmartEqAnalysis(
    val status: LiveSmartEqStatus,
    val durationSeconds: Double,
    val advice: List<LiveSmartEqAdvice>,
    val message: String,
    val response: LiveSmartEqResponse? = null,
    /** True only when the result may be copied to the editable EQ. */
    val actionable: Boolean = false,
    val detectedToneHz: Double? = null,
    val detectedToneBandHz: Int? = null,
    /** Apply publication dwell even though the live guidance is deliberately non-persistable. */
    val stabilizeAdvice: Boolean = false,
    /** Timestamp of the newest audio frame represented by this analysis. */
    val evidenceEndNanos: Long? = null,
) {
    val ready: Boolean get() = status == LiveSmartEqStatus.READY
    val gains: List<EqBandGain> get() = advice.map { EqBandGain(it.frequencyHz, it.gainDb) }
    val priorityAdvice: List<LiveSmartEqAdvice> get() = advice
        .filter { abs(it.gainDb) >= .5 }
        .sortedByDescending { maxOf(abs(it.gainDb), abs(it.measuredDeviationDb) * .5) }
        .take(4)
}

/** One immutable numerical model shared by the graph and the recommendations. */
data class LiveSmartEqResponse(
    val expectedDb: List<Double>,
    val measuredDb: List<Double>,
    val deviationDb: List<Double>,
) {
    init {
        require(expectedDb.size == Eq15Frequencies.values.size)
        require(measuredDb.size == expectedDb.size)
        require(deviationDb.size == expectedDb.size)
        require(expectedDb.indices.all { index ->
            abs((measuredDb[index] - expectedDb[index]) - deviationDb[index]) < 1e-6
        })
    }
}

object LiveSmartEqRoutePolicy {
    fun isVerifiedExternalPaRoute(deviceType: Int): Boolean = deviceType in setOf(
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_LINE_ANALOG,
        AudioDeviceInfo.TYPE_LINE_DIGITAL,
        AudioDeviceInfo.TYPE_AUX_LINE,
        AudioDeviceInfo.TYPE_USB_DEVICE,
        AudioDeviceInfo.TYPE_USB_ACCESSORY,
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_HDMI,
        AudioDeviceInfo.TYPE_HDMI_ARC,
        AudioDeviceInfo.TYPE_HDMI_EARC,
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLE_HEADSET,
        AudioDeviceInfo.TYPE_BLE_SPEAKER,
        AudioDeviceInfo.TYPE_BLE_BROADCAST,
    )
}

/** Publication dwell prevents a live instruction from hunting around a boundary. */
class LiveSmartEqStabilizer(private val dwellPublications: Int = 4) {
    private val current = DoubleArray(Eq15Frequencies.values.size)
    private val candidate = DoubleArray(Eq15Frequencies.values.size)
    private val candidateCount = IntArray(Eq15Frequencies.values.size)
    private val publishedDeviation = DoubleArray(Eq15Frequencies.values.size)
    private var hasPublishedState = false
    private var instabilityHoldPublications = 0
    private var lastCountedEvidenceNanos: Long? = null

    init { require(dwellPublications >= 2) }

    fun reset() {
        current.fill(0.0)
        candidate.fill(0.0)
        candidateCount.fill(0)
        publishedDeviation.fill(0.0)
        hasPublishedState = false
        instabilityHoldPublications = 0
        lastCountedEvidenceNanos = null
    }

    fun update(input: LiveSmartEqAnalysis): LiveSmartEqAnalysis {
        if (!input.ready) {
            reset()
            return input
        }
        // Program-material guidance follows the microphone immediately, preserving the
        // approved Ao vivo behavior. Random-noise reference estimates opt into dwell so
        // a threshold crossing cannot flicker into a pink-noise instruction.
        if (!input.actionable && !input.stabilizeAdvice) {
            reset()
            return input
        }
        // Temporal instability is a safety veto, not a transition candidate. A previously
        // published cut must disappear immediately when its band starts fluctuating; release
        // hysteresis must never resurrect guidance that the current acoustic evidence rejected.
        current.indices.forEach { index ->
            if (!input.advice[index].temporallyStable) {
                current[index] = 0.0
                candidate[index] = 0.0
                candidateCount[index] = 0
                publishedDeviation[index] = 0.0
            }
        }
        if (instabilityHoldPublications > 0) {
            instabilityHoldPublications--
            return input.copy(
                status = LiveSmartEqStatus.UNSTABLE,
                advice = input.advice.map { it.copy(gainDb = 0.0) },
                message = "A resposta mudou demais. Mantenha o celular e a fonte parados enquanto a análise readquire.",
            )
        }
        val confirmedShapeJumped = current.indices.any { index ->
            abs(current[index]) >= .5 &&
                abs(input.advice[index].measuredDeviationDb - publishedDeviation[index]) > 3.0
        }
        if (confirmedShapeJumped) {
            current.fill(0.0)
            candidate.fill(0.0)
            candidateCount.fill(0)
            publishedDeviation.fill(0.0)
            hasPublishedState = false
            instabilityHoldPublications = dwellPublications * 3
            return input.copy(
                status = LiveSmartEqStatus.UNSTABLE,
                advice = input.advice.map { it.copy(gainDb = 0.0) },
                message = "A resposta mudou demais. Mantenha o celular e a fonte parados enquanto a análise readquire.",
            )
        }
        val independentEvidence = input.evidenceEndNanos?.let { newest ->
            val previous = lastCountedEvidenceNanos
            previous == null || newest - previous >= 750_000_000L
        } ?: true
        if (independentEvidence) lastCountedEvidenceNanos = input.evidenceEndNanos
        val desiredGains = input.advice.map { it.gainDb }.toDoubleArray()
        current.indices.forEach { index ->
            val published = current[index]
            if (abs(published) < .5 || abs(desiredGains[index]) >= .5) return@forEach
            val deviation = input.advice[index].measuredDeviationDb
            val releaseThreshold = if (input.stabilizeAdvice) 3.0 else 2.0
            val stillAboveReleaseThreshold = (published < 0.0 && deviation > releaseThreshold) ||
                (published > 0.0 && deviation < -releaseThreshold)
            if (stillAboveReleaseThreshold) {
                desiredGains[index] = published
                return@forEach
            }
            val stillSupportsRegion = (published < 0.0 && deviation > 1.25) ||
                (published > 0.0 && deviation < -1.25)
            if (!stillSupportsRegion) return@forEach
            val migratedNeighbor = ((index - 1).coerceAtLeast(0)..(index + 1).coerceAtMost(current.lastIndex))
                .firstOrNull { neighbor ->
                    neighbor != index && abs(desiredGains[neighbor]) >= .5 && desiredGains[neighbor] * published > 0.0
                }
            if (migratedNeighbor != null) {
                // Treat an adjacent winning band as the same broad EQ region. Keep its
                // established center until the original band's measured excess/dip has
                // genuinely cleared, instead of chasing sub-dB random differences.
                desiredGains[index] = published
                desiredGains[migratedNeighbor] = 0.0
            }
        }
        var pendingTransition = false
        val stabilized = input.advice.mapIndexed { index, raw ->
            val desired = desiredGains[index]
            if (desired == current[index]) {
                candidateCount[index] = 0
                candidate[index] = desired
            } else if (independentEvidence) {
                if (candidate[index] == desired) candidateCount[index] += 1 else {
                    candidate[index] = desired
                    candidateCount[index] = 1
                }
                if (candidateCount[index] >= dwellPublications) {
                    current[index] = desired
                    publishedDeviation[index] = if (abs(desired) >= .5) raw.measuredDeviationDb else 0.0
                    candidateCount[index] = 0
                } else {
                    pendingTransition = true
                }
            } else {
                pendingTransition = true
            }
            raw.copy(
                // Never replace the current measured value: it is the exact value
                // plotted by input.response and used in the visible instruction.
                // Keep the last confirmed instruction while a new candidate is being
                // checked. Hiding every confirmed band because one unrelated band moved
                // made random-noise guidance visibly blink and hunt.
                gainDb = current[index],
            )
        }
        current.indices.forEach { index ->
            if (abs(current[index]) >= .5) {
                publishedDeviation[index] = publishedDeviation[index] * .9 +
                    input.advice[index].measuredDeviationDb * .1
            }
        }
        val coherent = stabilized.mapIndexed { index, item ->
            val magnitude = abs(item.gainDb)
            val dominated = ((index - 2).coerceAtLeast(0)..(index + 2).coerceAtMost(stabilized.lastIndex))
                .filter { it != index }
                .any { neighbor ->
                    val other = abs(stabilized[neighbor].gainDb)
                    other > magnitude + .25 || (other == magnitude && other >= .5 && neighbor < index)
                }
            if (magnitude >= .5 && dominated) item.copy(gainDb = 0.0) else item
        }
        val hasConfirmedInstruction = coherent.any { abs(it.gainDb) >= .5 }
        val initialConfirmationPending = pendingTransition && !hasPublishedState && !hasConfirmedInstruction
        if (!pendingTransition || hasConfirmedInstruction) hasPublishedState = true
        return input.copy(
            status = if (initialConfirmationPending) LiveSmartEqStatus.LISTENING else LiveSmartEqStatus.READY,
            advice = coherent,
            message = when {
                initialConfirmationPending -> "Confirmando a estabilidade das recomendações…"
                pendingTransition -> "Recomendação estável mantida; verificando pequenas variações…"
                else -> input.message
            },
        )
    }
}

/** Conservative, single-position tonal guidance from a stable live microphone window. */
object LiveSmartEqAdvisor {
    const val REQUIRED_SECONDS = 1.5
    private const val MINIMUM_FRAME_COUNT = 12
    const val REFERENCE_REQUIRED_SECONDS = 4.0
    private const val REFERENCE_MINIMUM_FRAME_COUNT = 40

    fun rollingWindowNanos(mode: LiveSmartEqReferenceMode): Long =
        if (mode == LiveSmartEqReferenceMode.PROGRAM_MATERIAL) 3_500_000_000L else 15_000_000_000L

    fun maximumRollingFrames(mode: LiveSmartEqReferenceMode): Int =
        if (mode == LiveSmartEqReferenceMode.PROGRAM_MATERIAL) 80 else 240

    /**
     * Produces one immutable ambient reference from a continuous physical capture window.
     * Once the UI accepts this value it must stop adding frames, otherwise the time between
     * switching on the external reference and tapping the confirmation button contaminates
     * the ambient baseline with the very pink noise that is about to be measured.
     */
    fun ambientBaselineDbFs(frames: List<AudioAnalysisFrame>): Double? {
        if (frames.size < MINIMUM_FRAME_COUNT) return null
        if (frames.zipWithNext().any { (left, right) -> right.capturedAtNanos <= left.capturedAtNanos }) return null
        if (frames.zipWithNext().any { (left, right) -> right.capturedAtNanos - left.capturedAtNanos > 500_000_000L }) return null
        if (frames.any { it.clippedSampleCount > 0 || it.peakDbFs >= -.5f }) return null
        val duration = (frames.last().capturedAtNanos - frames.first().capturedAtNanos) / 1_000_000_000.0
        if (duration < REQUIRED_SECONDS) return null
        val levels = frames.map { it.rmsDbFs.toDouble() }
        if (levels.any { !it.isFinite() }) return null
        return powerAverage(levels)
    }

    /** Starts a fresh ambient window after a gap and drops clipped baseline frames immediately. */
    fun appendAmbientBaselineFrame(
        frames: List<AudioAnalysisFrame>,
        frame: AudioAnalysisFrame,
    ): List<AudioAnalysisFrame> {
        if (frame.clippedSampleCount > 0 || frame.peakDbFs >= -.5f || !frame.rmsDbFs.isFinite()) return emptyList()
        val last = frames.lastOrNull() ?: return listOf(frame)
        val delta = frame.capturedAtNanos - last.capturedAtNanos
        return if (delta !in 1L..500_000_000L) listOf(frame) else (frames + frame).takeLast(80)
    }

    fun analyze(frames: List<AudioAnalysisFrame>, evidence: LiveSmartEqEvidence? = null): LiveSmartEqAnalysis {
        val mode = evidence?.referenceMode ?: LiveSmartEqReferenceMode.PROGRAM_MATERIAL
        if (frames.zipWithNext().any { (left, right) -> right.capturedAtNanos <= left.capturedAtNanos }) {
            return result(LiveSmartEqStatus.STALE, 0.0, "Fluxo de áudio fora de ordem. Reinicie a análise.")
        }
        val ordered = frames.distinctBy(AudioAnalysisFrame::capturedAtNanos)
        if (ordered.isEmpty()) return result(LiveSmartEqStatus.WAITING, 0.0, "Toque em Medir ambiente.")
        val useful = ordered.filter { it.rmsDbFs > -75f && it.spectrum.size >= 16 }
        val response = responseModel(useful, mode)
        fun fail(status: LiveSmartEqStatus, duration: Double, message: String) =
            result(status, duration, message, response, ordered.lastOrNull()?.capturedAtNanos)
        if (evidence != null && evidence.nowNanos - ordered.last().capturedAtNanos > 2_000_000_000L) {
            return fail(LiveSmartEqStatus.STALE, 0.0, "A captura parou de atualizar. Reinicie a análise.")
        }
        if (ordered.zipWithNext().any { (left, right) -> right.capturedAtNanos - left.capturedAtNanos > 2_000_000_000L }) {
            return fail(LiveSmartEqStatus.STALE, 0.0, "A captura teve uma interrupção. Reinicie a análise.")
        }
        val duration = ((ordered.last().capturedAtNanos - ordered.first().capturedAtNanos).coerceAtLeast(0L) / 1_000_000_000.0)
        if (ordered.any { it.clippedSampleCount > 0 || it.peakDbFs >= -.5f }) {
            return fail(LiveSmartEqStatus.CLIPPING, duration, "Clipping detectado. Reduza o nível e recomece.")
        }
        if (useful.size < ordered.size * .7) {
            return fail(LiveSmartEqStatus.LOW_SIGNAL, duration, "Sinal muito baixo. Aumente o PA com segurança.")
        }
        val referenceMode = mode != LiveSmartEqReferenceMode.PROGRAM_MATERIAL
        val manualPink = mode == LiveSmartEqReferenceMode.PINK_NOISE && evidence?.manualExternalPinkNoise == true
        val requiredSeconds = if (referenceMode) REFERENCE_REQUIRED_SECONDS else REQUIRED_SECONDS
        val minimumFrameCount = if (referenceMode) REFERENCE_MINIMUM_FRAME_COUNT else MINIMUM_FRAME_COUNT
        if (duration < requiredSeconds || useful.size < minimumFrameCount) {
            return fail(
                LiveSmartEqStatus.LISTENING,
                duration,
                "Analisando continuamente (${String.format("%.1f", duration)}/${String.format("%.1f", requiredSeconds)} s)…",
            )
        }
        if (useful.size / duration < 8.0) {
            return fail(LiveSmartEqStatus.STALE, duration, "A captura não teve continuidade suficiente. Reinicie a análise.")
        }

        if (evidence == null) {
            return fail(LiveSmartEqStatus.UNVERIFIED, duration, "A origem da análise não foi confirmada.")
        }
        if (!evidence.unprocessedInput || evidence.activePreprocessing.isNotEmpty()) {
            return fail(LiveSmartEqStatus.UNVERIFIED, duration, "A entrada aplica processamento automático; use uma entrada sem AGC ou efeitos.")
        }
        if (response == null) return fail(LiveSmartEqStatus.LOW_SIGNAL, duration, "O espectro capturado está incompleto.")

        val codedReference = mode == LiveSmartEqReferenceMode.PINK_NOISE && evidence.codedPinkNoise && evidence.externalOutput
        if (referenceMode && !evidence.manualExternalPinkNoise && !codedReference) {
            return fail(LiveSmartEqStatus.UNVERIFIED, duration, "A reprodução da referência externa não foi confirmada.")
        }
        val averageRms = powerAverage(useful.map { it.rmsDbFs.toDouble() })
        val signalAboveAmbientDb = evidence.baselineRmsDbFs?.let { averageRms - it }
        if (referenceMode && (signalAboveAmbientDb == null || signalAboveAmbientDb < 6.0)) {
            val detail = signalAboveAmbientDb?.let { "Agora ela está apenas ${String.format("%.1f", it)} dB acima." }
                ?: "A medição do ambiente não foi concluída."
            return fail(
                LiveSmartEqStatus.LOW_SIGNAL,
                duration,
                "A referência precisa ficar pelo menos 6 dB acima do ambiente. $detail Pare e meça novamente com a fonte desligada.",
            )
        }
        val coded = if (evidence.codedPinkNoise) codedEvidence(useful, evidence.stimulusStartedAtNanos) else 1.0 to 1.0
        if (mode == LiveSmartEqReferenceMode.PINK_NOISE &&
            !evidence.manualExternalPinkNoise && (coded.first < .55 || coded.second < .7)
        ) {
            return fail(LiveSmartEqStatus.UNVERIFIED, duration, "O microfone não confirmou a referência codificada vindo do PA.")
        }

        val spectra = useful.map { frame ->
            frame.spectrum.filter { it.centerFrequencyHz > 0f && it.levelDbFs.isFinite() }
                .sortedBy(LogSpectrumBand::centerFrequencyHz)
        }
        val deviations = response.deviationDb
        val usefulIndices = Eq15Frequencies.values.indices.filter { Eq15Frequencies.values[it] in 100..10_000 }
        if (referenceMode) {
            val compatible = if (manualPink) {
                // Manual confirmation proves operator intent, not the spectrum arriving at
                // the phone. Do not gate on captured slope: PA, room and microphone coloration
                // are the transfer function this mode is meant to reveal, so a slope check
                // creates false negatives on precisely the systems that most need adjustment.
                // We can still reject tones/narrowband sources through broadband occupancy.
                val levels = usefulIndices.map { bandIndex ->
                    robustPowerAverage(spectra.mapNotNull { fractionalEqBandPeak(it, bandIndex) })
                }
                val peak = levels.maxOrNull() ?: Double.NEGATIVE_INFINITY
                val narrowTone = stableTone(useful)?.takeIf { it.prominenceDb >= 24.0 }
                narrowTone == null && levels.count { it >= peak - 36.0 } >= 9
            } else {
                val tiltPoints = usefulIndices.map { log2(Eq15Frequencies.values[it] / 1_000.0) to deviations[it] }
                val xMean = tiltPoints.map { it.first }.average()
                val yMean = tiltPoints.map { it.second }.average()
                val tiltSlope = tiltPoints.sumOf { (it.first - xMean) * (it.second - yMean) } /
                    tiltPoints.sumOf { (it.first - xMean) * (it.first - xMean) }.coerceAtLeast(1e-9)
                val maximumResidualTilt = if (mode == LiveSmartEqReferenceMode.PINK_NOISE) 1.25 else 2.0
                deviations.count { abs(it) <= 15.0 } >= 12 &&
                    deviations.maxOf { abs(it) } <= 18.0 && abs(tiltSlope) <= maximumResidualTilt
            }
            if (!compatible) {
                val expectedName = if (mode == LiveSmartEqReferenceMode.PINK_NOISE) "ruído rosa" else "ruído branco"
                return fail(LiveSmartEqStatus.UNVERIFIED, duration, "O sinal não é compatível com $expectedName de banda larga.")
            }
        }
        val temporalSpreads = if (referenceMode) {
            // Normalize every frame by its own broadband offset before comparing time
            // chunks. Source-volume movement changes all bands together and must not be
            // mistaken for a change in frequency response.
            val normalizedShapes = spectra.mapNotNull { spectrum ->
                val levels = Eq15Frequencies.values.indices.map { bandIndex ->
                    fractionalEqBandLevel(spectrum, bandIndex) ?: return@mapNotNull null
                }
                val residual = levels.indices.map { index -> levels[index] - response.expectedDb[index] }
                val frameCenter = median(usefulIndices.map { residual[it] }.sorted())
                smoothEqCurve(residual.map { it - frameCenter })
            }
            Eq15Frequencies.values.indices.map { bandIndex ->
                val chunks = normalizedShapes.chunked((normalizedShapes.size / 4).coerceAtLeast(1)).take(4)
                val values = chunks.mapNotNull { chunk ->
                    chunk.map { it[bandIndex] }.takeIf { it.isNotEmpty() }?.average()
                }
                if (values.size < 3) Double.POSITIVE_INFINITY else values.max() - values.min()
            }
        } else {
            Eq15Frequencies.values.map { frequency ->
                val bandIndex = Eq15Frequencies.values.indexOf(frequency)
                val chunks = spectra.chunked((spectra.size / 4).coerceAtLeast(1)).take(4)
                val values = chunks.mapNotNull { chunk ->
                    val levels = chunk.mapNotNull { fractionalEqBandLevel(it, bandIndex) }
                    levels.takeIf { it.isNotEmpty() }?.let(::powerAverage)
                }
                if (values.size < 3) Double.POSITIVE_INFINITY else values.max() - values.min()
            }
        }
        if (!referenceMode) {
            stableTone(useful)?.let { tone ->
                val toneDeviation = tone.prominenceDb.coerceIn(3.0, 12.0)
                val toneIndex = Eq15Frequencies.values.indexOf(tone.bandHz)
                val toneExpected = response.expectedDb
                val toneDeviations = Eq15Frequencies.values.indices.map { index -> if (index == toneIndex) toneDeviation else 0.0 }
                val toneResponse = LiveSmartEqResponse(
                    expectedDb = toneExpected,
                    measuredDb = toneExpected.indices.map { index -> toneExpected[index] + toneDeviations[index] },
                    deviationDb = toneDeviations,
                )
                val toneCut = (-.5 * toneDeviation).coerceIn(-6.0, -1.0)
                return LiveSmartEqAnalysis(
                    status = LiveSmartEqStatus.READY,
                    durationSeconds = duration,
                    advice = Eq15Frequencies.values.mapIndexed { index, frequency ->
                        LiveSmartEqAdvice(
                            frequencyHz = frequency,
                            measuredDeviationDb = toneDeviations[index],
                            gainDb = if (index == toneIndex) (toneCut * 2.0).roundToInt() / 2.0 else 0.0,
                        )
                    },
                    message = "Tom puro reconhecido e associado à banda correta do equalizador.",
                    response = toneResponse,
                    actionable = false,
                    detectedToneHz = tone.frequencyHz,
                    detectedToneBandHz = tone.bandHz,
                    evidenceEndNanos = ordered.lastOrNull()?.capturedAtNanos,
                )
            }
        }
        val threshold = when (mode) {
            LiveSmartEqReferenceMode.PINK_NOISE -> 4.0
            LiveSmartEqReferenceMode.WHITE_NOISE -> 2.5
            LiveSmartEqReferenceMode.PROGRAM_MATERIAL -> 3.0
        }
        val stableLimit = if (referenceMode) 2.0 else 2.75
        val maximumCut = if (referenceMode) -4.0 else -3.0
        // A phone microphone at one position cannot distinguish a PA deficiency from
        // microphone coloration or a spatial cancellation. Pink mode therefore never
        // recommends a boost; a dip remains visible and asks for another position.
        val maximumBoost = when (mode) {
            LiveSmartEqReferenceMode.PINK_NOISE -> 0.0
            LiveSmartEqReferenceMode.WHITE_NOISE -> 2.0
            LiveSmartEqReferenceMode.PROGRAM_MATERIAL -> 1.5
        }
        val rawGains = deviations.mapIndexed { index, deviation ->
            val frequency = Eq15Frequencies.values[index]
            when {
                frequency !in 100..10_000 || temporalSpreads[index] > stableLimit || abs(deviation) < threshold -> 0.0
                deviation > 0.0 -> (-.6 * deviation).coerceIn(maximumCut, 0.0)
                frequency in 160..6_300 -> (-.35 * deviation).coerceIn(0.0, maximumBoost)
                else -> 0.0
            }
        }
        val gainModel = if (referenceMode) rawGains else rawGains.indices.map { index ->
            val left = rawGains[(index - 1).coerceAtLeast(0)]
            val right = rawGains[(index + 1).coerceAtMost(rawGains.lastIndex)]
            val center = rawGains[index]
            // Adjacent advice of the opposite sign must not cancel this band's
            // instruction; that used to erase valid boost recommendations.
            val compatibleLeft = left.takeIf { center == 0.0 || it == 0.0 || it * center > 0.0 } ?: 0.0
            val compatibleRight = right.takeIf { center == 0.0 || it == 0.0 || it * center > 0.0 } ?: 0.0
            (compatibleLeft * .2 + center * .6 + compatibleRight * .2).coerceIn(maximumCut, maximumBoost)
        }
        val provisionalAdvice = Eq15Frequencies.values.indices.map { index ->
            val frequency = Eq15Frequencies.values[index]
            val eligible = frequency in 100..10_000 && abs(deviations[index]) >= threshold && temporalSpreads[index] <= stableLimit
            val guarded = when {
                !eligible -> 0.0
                deviations[index] > 0.0 -> gainModel[index].coerceAtMost(0.0)
                frequency in 160..6_300 -> gainModel[index].coerceAtLeast(0.0)
                else -> 0.0
            }
            LiveSmartEqAdvice(
                frequencyHz = frequency,
                measuredDeviationDb = deviations[index].coerceIn(-12.0, 12.0),
                gainDb = (guarded * 2.0).roundToInt() / 2.0,
                temporallyStable = temporalSpreads[index] <= stableLimit,
            )
        }
        val advice = provisionalAdvice.mapIndexed { index, item ->
            val magnitude = abs(item.gainDb)
            val dominated = ((index - 2).coerceAtLeast(0)..(index + 2).coerceAtMost(provisionalAdvice.lastIndex))
                .filter { it != index }
                .any { neighbor ->
                    val other = abs(provisionalAdvice[neighbor].gainDb)
                    other > magnitude + .25 || (other == magnitude && other >= .5 && neighbor < index)
                }
            if (magnitude >= .5 && dominated) item.copy(gainDb = 0.0) else item
        }
        return LiveSmartEqAnalysis(
            status = LiveSmartEqStatus.READY,
            durationSeconds = duration,
            advice = advice,
            message = when {
                !referenceMode && advice.any { abs(it.gainDb) >= .5 } -> "Sugestões instantâneas do equilíbrio tonal atual; acompanhe enquanto o som muda."
                !referenceMode -> "O áudio atual está próximo da tendência estimada."
                mode == LiveSmartEqReferenceMode.PINK_NOISE && advice.any { abs(it.gainDb) >= .5 } ->
                    "Fonte declarada como rosa; sinal de banda larga detectado. Somente cortes; confirme em outros pontos."
                mode == LiveSmartEqReferenceMode.PINK_NOISE ->
                    "Fonte declarada como rosa; sinal de banda larga detectado. Faltas exigem outro ponto antes de aumentar."
                advice.any { abs(it.gainDb) >= .5 } -> "Referência manual: aumentos e cortes ao vivo; confirme em outros pontos."
                else -> "Resposta próxima da referência dentro da tolerância."
            },
            response = response,
            actionable = false,
            stabilizeAdvice = referenceMode,
            evidenceEndNanos = ordered.lastOrNull()?.capturedAtNanos,
        )
    }

    private fun result(
        status: LiveSmartEqStatus,
        duration: Double,
        message: String,
        response: LiveSmartEqResponse? = null,
        evidenceEndNanos: Long? = null,
    ) = LiveSmartEqAnalysis(
        status,
        duration,
        Eq15Frequencies.values.map { LiveSmartEqAdvice(it, 0.0, 0.0) },
        message,
        response,
        evidenceEndNanos = evidenceEndNanos,
    )

    private fun responseModel(frames: List<AudioAnalysisFrame>, mode: LiveSmartEqReferenceMode): LiveSmartEqResponse? {
        if (frames.isEmpty()) return null
        val spectra = frames.map { frame ->
            frame.spectrum.filter { it.centerFrequencyHz > 0f && it.levelDbFs.isFinite() }
                .sortedBy(LogSpectrumBand::centerFrequencyHz)
        }
        val measuredRaw = Eq15Frequencies.values.indices.map { bandIndex ->
            val levels = spectra.mapNotNull { fractionalEqBandLevel(it, bandIndex) }
            if (levels.size < frames.size * .8) return null
            robustPowerAverage(levels)
        }
        val useful = Eq15Frequencies.values.indices.filter { Eq15Frequencies.values[it] in 100..10_000 }
        val expectedRaw = when (mode) {
            LiveSmartEqReferenceMode.PINK_NOISE -> Eq15Frequencies.values.map { -3.01029995664 * log2(it / 1_000.0) }
            LiveSmartEqReferenceMode.WHITE_NOISE -> Eq15Frequencies.values.map { 0.0 }
            LiveSmartEqReferenceMode.PROGRAM_MATERIAL -> {
                val xs = useful.map { log2(Eq15Frequencies.values[it] / 1_000.0) }
                val ys = useful.map { measuredRaw[it] }
                val xMean = xs.average()
                val yMean = ys.average()
                val slope = xs.indices.sumOf { (xs[it] - xMean) * (ys[it] - yMean) } /
                    xs.sumOf { (it - xMean) * (it - xMean) }.coerceAtLeast(1e-9)
                Eq15Frequencies.values.map { frequency -> yMean + slope * (log2(frequency / 1_000.0) - xMean) }
            }
        }
        if (mode == LiveSmartEqReferenceMode.PROGRAM_MATERIAL) {
            val residual = measuredRaw.indices.map { measuredRaw[it] - expectedRaw[it] }
            return LiveSmartEqResponse(
                expectedDb = residual.map { 0.0 },
                measuredDb = residual,
                deviationDb = residual,
            )
        }
        val expectedCenter = median(useful.map { expectedRaw[it] }.sorted())
        val offset = median(useful.map { measuredRaw[it] - expectedRaw[it] }.sorted())
        val expected = expectedRaw.map { it - expectedCenter }
        val normalizedMeasured = measuredRaw.map { it - offset - expectedCenter }
        val smoothedDeviation = smoothEqCurve(normalizedMeasured.indices.map { index ->
            normalizedMeasured[index] - expected[index]
        })
        val measured = expected.indices.map { index -> expected[index] + smoothedDeviation[index] }
        return LiveSmartEqResponse(
            expectedDb = expected,
            measuredDb = measured,
            deviationDb = smoothedDeviation,
        )
    }

    /** Models the overlap of adjacent constant-fraction filters in a 15-band graphic EQ. */
    private fun smoothEqCurve(values: List<Double>): List<Double> = values.indices.map { index ->
        var weighted = values[index] * .5
        var weight = .5
        if (index > 0) {
            weighted += values[index - 1] * .25
            weight += .25
        }
        if (index < values.lastIndex) {
            weighted += values[index + 1] * .25
            weight += .25
        }
        weighted / weight
    }

    private fun powerAverage(levels: List<Double>): Double =
        10.0 * log10(levels.sumOf { 10.0.pow(it / 10.0) } / levels.size)

    /**
     * Random-noise FFT power follows a long-tailed distribution. A small symmetric trim
     * rejects one-off impulses without changing the relative pink-noise slope because the
     * same estimator is used for every EQ band.
     */
    private fun robustPowerAverage(levels: List<Double>): Double {
        if (levels.size < 10) return powerAverage(levels)
        val sorted = levels.sorted()
        val trim = (sorted.size / 10).coerceAtMost((sorted.size - 3) / 2)
        return powerAverage(sorted.subList(trim, sorted.size - trim))
    }

    /**
     * A 15-band equalizer changes a broad constant-fraction region, not one FFT ordinate.
     * Integrating all log-spectrum cells between adjacent geometric midpoints makes the
     * displayed curve and the advice represent the bandwidth the operator can actually
     * adjust. It also removes the narrow comb-filter/null hunting seen with point sampling.
     */
    private fun fractionalEqBandLevel(points: List<LogSpectrumBand>, bandIndex: Int): Double? {
        if (points.isEmpty() || bandIndex !in Eq15Frequencies.values.indices) return null
        val cells = fractionalEqBandCells(points, bandIndex)
        if (cells.isEmpty()) return interpolateSorted(points, Eq15Frequencies.values[bandIndex].toDouble())
        val levels = cells.map { it.levelDbFs.toDouble() }.sorted()
        // Fractional-octave smoothing is deliberately robust in frequency as well as
        // time: a single narrow room comb peak must not trigger a broad 15-band EQ cut.
        val usable = if (levels.size >= 5) levels.subList(1, levels.lastIndex) else levels
        return usable.average()
    }

    private fun fractionalEqBandPeak(points: List<LogSpectrumBand>, bandIndex: Int): Double? {
        val cells = fractionalEqBandCells(points, bandIndex)
        return cells.maxOfOrNull { it.levelDbFs.toDouble() }
            ?: interpolateSorted(points, Eq15Frequencies.values[bandIndex].toDouble())
    }

    private fun fractionalEqBandCells(points: List<LogSpectrumBand>, bandIndex: Int): List<LogSpectrumBand> {
        if (points.isEmpty() || bandIndex !in Eq15Frequencies.values.indices) return emptyList()
        val centers = Eq15Frequencies.values
        val center = centers[bandIndex].toDouble()
        val lower = if (bandIndex == 0) center / kotlin.math.sqrt(centers[1].toDouble() / center)
        else kotlin.math.sqrt(centers[bandIndex - 1].toDouble() * center)
        val upper = if (bandIndex == centers.lastIndex) center * kotlin.math.sqrt(center / centers[bandIndex - 1].toDouble())
        else kotlin.math.sqrt(center * centers[bandIndex + 1].toDouble())
        return points.filter { point ->
            val cellLow = point.lowerFrequencyHz.toDouble().takeIf { it > 0.0 }
                ?: point.centerFrequencyHz.toDouble()
            val cellHigh = point.upperFrequencyHz.toDouble().takeIf { it > 0.0 }
                ?: point.centerFrequencyHz.toDouble()
            cellHigh > lower && cellLow < upper && point.levelDbFs.isFinite()
        }
    }

    private data class StableTone(val frequencyHz: Double, val bandHz: Int, val prominenceDb: Double)

    private fun stableTone(frames: List<AudioAnalysisFrame>): StableTone? {
        val recent = frames.takeLast(12).mapNotNull { frame ->
            val frequency = frame.dominantFrequencyHz?.toDouble()?.takeIf { it.isFinite() && it in 20.0..20_000.0 }
                ?: return@mapNotNull null
            if (!frame.dominantLevelDbFs.isFinite() || frame.dominantLevelDbFs < -70f) return@mapNotNull null
            val spectralFloor = frame.spectrum.map { it.levelDbFs.toDouble() }.filter(Double::isFinite).sorted()
                .takeIf { it.size >= 16 }?.let(::median) ?: return@mapNotNull null
            Triple(frequency, frame.dominantLevelDbFs.toDouble(), frame.dominantLevelDbFs - spectralFloor)
        }
        if (recent.size < 5) return null
        val cluster = recent.maxBy { candidate ->
            val tolerance = maxOf(15.0, candidate.first * .04)
            recent.count { abs(it.first - candidate.first) <= tolerance }
        }.let { center ->
            val tolerance = maxOf(15.0, center.first * .04)
            recent.filter { abs(it.first - center.first) <= tolerance }
        }
        if (cluster.size < maxOf(5, (recent.size * .6).roundToInt())) return null
        val frequency = median(cluster.map { it.first }.sorted())
        val prominence = median(cluster.map { it.third }.sorted())
        if (prominence < 6.0) return null
        val band = Eq15Frequencies.values.minBy { abs(ln(it / frequency)) }
        return StableTone(frequency, band, prominence)
    }

    private fun codedEvidence(frames: List<AudioAnalysisFrame>, startedAtNanos: Long): Pair<Double, Double> {
        var best = 0.0 to 0.0
        for (lagMillis in 0L..1_000L step 25L) {
            val pairs = frames.mapNotNull { frame ->
                val elapsed = frame.capturedAtNanos - startedAtNanos - lagMillis * 1_000_000L
                if (elapsed < 0L) null else (if (CoverageStimulusPattern.isOnAtElapsedNanos(elapsed)) 1.0 else 0.0) to frame.rmsDbFs.toDouble()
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
            val candidate = correlation.coerceIn(-1.0, 1.0) to (on.average() - off.average())
            if (candidate.first > best.first) best = candidate
        }
        return best
    }

    private fun median(sorted: List<Double>): Double = if (sorted.size % 2 == 1) sorted[sorted.size / 2]
    else (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2.0

    private fun interpolateSorted(points: List<LogSpectrumBand>, frequencyHz: Double): Double? {
        if (points.isEmpty() || frequencyHz !in points.first().centerFrequencyHz.toDouble()..points.last().centerFrequencyHz.toDouble()) return null
        val upperIndex = points.indexOfFirst { it.centerFrequencyHz >= frequencyHz }
        if (upperIndex <= 0) return points.first().levelDbFs.toDouble()
        val lower = points[upperIndex - 1]
        val upper = points[upperIndex]
        if (upper.centerFrequencyHz <= lower.centerFrequencyHz) return null
        val ratio = (ln(frequencyHz) - ln(lower.centerFrequencyHz.toDouble())) /
            (ln(upper.centerFrequencyHz.toDouble()) - ln(lower.centerFrequencyHz.toDouble()))
        return lower.levelDbFs + (upper.levelDbFs - lower.levelDbFs) * ratio
    }
}
