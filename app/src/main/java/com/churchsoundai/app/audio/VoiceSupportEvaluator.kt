package com.churchsoundai.app.audio

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class VoiceSupportStatus {
    WAITING_FOR_SIGNAL,
    MEASURING,
    NO_VOICE_DETECTED,
    SOURCE_CONFIRMATION_REQUIRED,
    APPROXIMATE_CAPTURE,
    LOW_CONFIDENCE,
    READY,
    CLIPPING,
    STALE,
    INVALID,
}

data class VoiceAnalysisSample(
    val capturedAtNanos: Long,
    val rmsDbFs: Float,
    val peakDbFs: Float,
    val dominantFrequencyHz: Float?,
    val spectrum: List<LogSpectrumBand>,
    val temporalFeatures: VoiceTemporalFeatures? = null,
)

data class VoiceBandShare(
    val label: String,
    val rangeLabel: String,
    val fraction: Float,
)

data class VoiceSupportAssessment(
    val status: VoiceSupportStatus,
    val frameCount: Int,
    val durationMillis: Long,
    val admittedFrameCount: Int,
    val probableVoiceActivityPercent: Int?,
    val dynamicContrastDb: Float?,
    val noiseFloorDbFs: Float?,
    val signalMarginDb: Float?,
    val confidence: Float,
    val averageRmsDbFs: Float?,
    val maximumPeakDbFs: Float?,
    val bands: List<VoiceBandShare>,
    val suggestion: String,
) {
    val ready: Boolean get() = status == VoiceSupportStatus.READY
}

object VoiceSupportEvaluator {
    const val ALGORITHM_VERSION = "voice-support-1.3"
    const val WINDOW_NANOS = 5_000_000_000L
    const val STALE_AFTER_NANOS = 2_000_000_000L
    const val MINIMUM_DURATION_NANOS = 2_500_000_000L
    const val MINIMUM_FRAME_COUNT = 30
    const val MINIMUM_CONFIDENCE = .55f

    private const val CLIPPING_THRESHOLD_DBFS = -.5f
    private const val MINIMUM_SIGNAL_MARGIN_DB = 2f
    private const val ACTIVE_MARGIN_OVER_NOISE_DB = 1.5f
    private val OCTAVES_FOR_TWO_POINT_FIVE_PERCENT = (ln(1.025) / ln(2.0)).toFloat()
    private val OCTAVES_FOR_SIX_PERCENT = (ln(1.06) / ln(2.0)).toFloat()

    private val bandDefinitions = listOf(
        Triple("Corpo vocal", "80–250 Hz", 80f..250f),
        Triple("Fundamentais", "250 Hz–1 kHz", 250f..1_000f),
        Triple("Definição", "1–4 kHz", 1_000f..4_000f),
        Triple("Brilho", "4–8 kHz", 4_000f..8_000f),
    )

    private val movementSignatureRanges = listOf(
        80f..250f,
        250f..500f,
        500f..1_000f,
        1_000f..2_000f,
        2_000f..4_000f,
        4_000f..6_000f,
        6_000f..8_000f,
        8_000f..12_000f,
    )

    fun evaluate(
        samples: List<VoiceAnalysisSample>,
        nowNanos: Long,
        confirmedVoiceOnly: Boolean = false,
        authoritativeCapture: Boolean = true,
        noiseFloorDbFs: Float? = null,
    ): VoiceSupportAssessment {
        if (samples.isEmpty()) return empty(VoiceSupportStatus.WAITING_FOR_SIGNAL)

        val ordered = samples
            .distinctBy { it.capturedAtNanos }
            .sortedBy { it.capturedAtNanos }
            .filter { it.capturedAtNanos >= nowNanos - WINDOW_NANOS }
        if (ordered.isEmpty()) return empty(VoiceSupportStatus.STALE)
        if (ordered.any { !it.isFiniteAndStructured() }) {
            return statistics(ordered, VoiceSupportStatus.INVALID)
        }

        val age = nowNanos - ordered.last().capturedAtNanos
        if (age < -1_000_000_000L) return statistics(ordered, VoiceSupportStatus.INVALID)
        if (age > STALE_AFTER_NANOS) return statistics(ordered, VoiceSupportStatus.STALE)
        if (ordered.maxOf { it.peakDbFs } >= CLIPPING_THRESHOLD_DBFS) {
            return statistics(ordered, VoiceSupportStatus.CLIPPING)
        }

        val duration = ordered.last().capturedAtNanos - ordered.first().capturedAtNanos
        if (ordered.size < MINIMUM_FRAME_COUNT || duration < MINIMUM_DURATION_NANOS) {
            return statistics(ordered, VoiceSupportStatus.MEASURING)
        }

        val rmsValues = ordered.map { it.rmsDbFs.toDouble() }.sorted()
        val noiseReference = noiseFloorDbFs
            ?.takeIf { it.isFinite() && it in -120f..-1f }
            ?: percentile(rmsValues, .1).toFloat()
        val activeThreshold = (noiseReference + ACTIVE_MARGIN_OVER_NOISE_DB).coerceIn(-90f, -12f)
        val contrast = (percentile(rmsValues, .8) - percentile(rmsValues, .2)).toFloat().coerceAtLeast(0f)
        val frameCandidates = ordered.filter { it.isVoiceLike(activeThreshold) }
        val active = frameCandidates.takeIf { it.hasNaturalInterFrameMovement() }.orEmpty()
        val activityFraction = active.size.toFloat() / ordered.size.toFloat()
        val activeAverage = powerAverageDbFs(active.map { it.rmsDbFs })
        val signalMargin = activeAverage?.minus(noiseReference)
        val enoughVoice = active.size >= 6 &&
            activityFraction >= .1f &&
            signalMargin != null &&
            signalMargin >= MINIMUM_SIGNAL_MARGIN_DB

        if (!enoughVoice) {
            val suggestion = if (signalMargin != null && signalMargin < MINIMUM_SIGNAL_MARGIN_DB) {
                "A voz está muito próxima do ruído de referência. Aproxime o celular ou fale um pouco mais forte, sem alterar o ganho da mesa."
            } else {
                "Nenhuma voz provável foi admitida nesta janela. Fale normalmente e evite música, tom de teste ou ruído contínuo."
            }
            return statistics(
                samples = ordered,
                status = VoiceSupportStatus.NO_VOICE_DETECTED,
                admittedFrameCount = active.size,
                contrastDb = contrast,
                noiseFloorDbFs = noiseReference,
                signalMarginDb = signalMargin,
                suggestion = suggestion,
            )
        }

        if (!confirmedVoiceOnly) {
            return statistics(
                samples = ordered,
                status = VoiceSupportStatus.SOURCE_CONFIRMATION_REQUIRED,
                admittedFrameCount = active.size,
                contrastDb = contrast,
                noiseFloorDbFs = noiseReference,
                signalMarginDb = signalMargin,
                suggestion = "O espectro também pode ser produzido por música, especialmente música com vocal. Pause toda música e tons e confirme que há somente fala humana para iniciar uma nova janela.",
            )
        }

        if (!authoritativeCapture) {
            return statistics(
                samples = ordered,
                status = VoiceSupportStatus.APPROXIMATE_CAPTURE,
                admittedFrameCount = active.size,
                contrastDb = contrast,
                noiseFloorDbFs = noiseReference,
                signalMarginDb = signalMargin,
                suggestion = "Esta entrada está processada pelo dispositivo. Use uma captura UNPROCESSED para liberar métricas e recomendações.",
            )
        }

        val confidence = minOf(
            1f,
            ordered.size / 36f,
            active.size / 12f,
            (signalMargin!! / 4f).coerceIn(.25f, 1f),
        )
        if (confidence < MINIMUM_CONFIDENCE) {
            return statistics(
                samples = ordered,
                status = VoiceSupportStatus.LOW_CONFIDENCE,
                admittedFrameCount = active.size,
                contrastDb = contrast,
                noiseFloorDbFs = noiseReference,
                signalMarginDb = signalMargin,
                suggestion = "A janela ainda tem baixa confiança. Continue falando naturalmente; nenhum ajuste é recomendado agora.",
            )
        }

        val bandPowers = bandDefinitions.map { (_, _, range) ->
            active.sumOf { integratedPower(it.spectrum, range) } / active.size
        }
        val totalBandPower = bandPowers.sum().coerceAtLeast(1e-20)
        val bands = bandDefinitions.mapIndexed { index, (label, rangeLabel, _) ->
            VoiceBandShare(label, rangeLabel, (bandPowers[index] / totalBandPower).toFloat().coerceIn(0f, 1f))
        }

        return VoiceSupportAssessment(
            status = VoiceSupportStatus.READY,
            frameCount = ordered.size,
            durationMillis = duration / 1_000_000L,
            admittedFrameCount = active.size,
            probableVoiceActivityPercent = (activityFraction * 100f).roundToInt().coerceIn(0, 100),
            dynamicContrastDb = contrast,
            noiseFloorDbFs = noiseReference,
            signalMarginDb = signalMargin,
            confidence = confidence,
            averageRmsDbFs = powerAverageDbFs(ordered.map { it.rmsDbFs }),
            maximumPeakDbFs = ordered.maxOf { it.peakDbFs },
            bands = bands,
            suggestion = recommendation(bands),
        )
    }

    private fun VoiceAnalysisSample.isFiniteAndStructured(): Boolean {
        if (capturedAtNanos < 0L || !rmsDbFs.isFinite() || !peakDbFs.isFinite()) return false
        if (rmsDbFs !in -120f..0f || peakDbFs !in -120f..0f || peakDbFs + .01f < rmsDbFs) return false
        if (dominantFrequencyHz != null && (!dominantFrequencyHz.isFinite() || dominantFrequencyHz !in 0f..24_000f)) {
            return false
        }
        if (spectrum.size < 16) return false
        if (spectrum.any { band ->
                !band.centerFrequencyHz.isFinite() ||
                    !band.levelDbFs.isFinite() ||
                    !band.lowerFrequencyHz.isFinite() ||
                    !band.upperFrequencyHz.isFinite() ||
                    band.centerFrequencyHz <= 0f ||
                    band.levelDbFs !in -120f..0f
            }
        ) return false
        return temporalFeatures?.isFiniteAndStructured() != false
    }

    private fun VoiceTemporalFeatures.isFiniteAndStructured(): Boolean {
        if (subFrameRmsDbFs.isEmpty()) return false
        if (subFrameRmsDbFs.size != zeroCrossingRates.size ||
            subFrameRmsDbFs.size != normalizedAutocorrelations.size ||
            subFrameRmsDbFs.size != pitchFrequenciesHz.size
        ) return false
        return subFrameRmsDbFs.all { it.isFinite() && it in -120f..0f } &&
            zeroCrossingRates.all { it.isFinite() && it in 0f..1f } &&
            normalizedAutocorrelations.all { it.isFinite() && it in 0f..1f } &&
            pitchFrequenciesHz.all { it.isFinite() && it in 0f..24_000f }
    }

    private fun VoiceAnalysisSample.isVoiceLike(activeThreshold: Float): Boolean {
        if (rmsDbFs < activeThreshold) return false
        val total = integratedPower(spectrum, 80f..12_000f).coerceAtLeast(1e-20)
        val voiceRange = integratedPower(spectrum, 100f..8_000f) / total
        val definitionShare = integratedPower(spectrum, 500f..4_000f) / total
        val narrowestDominance = spectrum.maxOfOrNull { integratedBandPower(it, 80f..12_000f) / total } ?: 1.0
        val voiceBands = spectrum.filter { it.centerFrequencyHz in 100f..8_000f }
        val flatness = spectralFlatness(voiceBands)
        val spectralPeak = voiceBands.maxOfOrNull { it.levelDbFs } ?: return false
        val occupiedBands = voiceBands.count { it.levelDbFs >= spectralPeak - 36f }
        val temporalEvidence = temporalFeatures?.let { temporal ->
            val shortRange = (temporal.subFrameRmsDbFs.maxOrNull() ?: -120f) -
                (temporal.subFrameRmsDbFs.minOrNull() ?: -120f)
            val usefulCrossing = temporal.zeroCrossingRates.count { it in .015f..42f }
            val shortActive = temporal.subFrameRmsDbFs.count { it >= activeThreshold - 1f }
            val voicedPitches = temporal.pitchFrequenciesHz.indices.mapNotNull { index ->
                temporal.pitchFrequenciesHz[index].takeIf {
                    temporal.normalizedAutocorrelations[index] >= .35f && it in 70f..420f
                }
            }
            val coherentPitch = voicedPitches.size >= 3 &&
                voicedPitches.max() / voicedPitches.min().coerceAtLeast(1f) <= 1.35f
            val correlationSpread =
                (temporal.normalizedAutocorrelations.maxOrNull() ?: 0f) -
                    (temporal.normalizedAutocorrelations.minOrNull() ?: 0f)
            val changingAperiodicSpeech = usefulCrossing >= 2 &&
                correlationSpread >= .1f &&
                temporal.normalizedAutocorrelations.any { it < .32f } &&
                temporal.normalizedAutocorrelations.any { it >= .55f } &&
                definitionShare >= .3
            shortActive > 0 && usefulCrossing > 0 && shortRange >= .15f &&
                (coherentPitch || changingAperiodicSpeech)
        } ?: false
        return voiceRange >= .14 &&
            narrowestDominance < .8 &&
            flatness <= .96 &&
            occupiedBands >= 6 &&
            temporalEvidence
    }

    private fun List<VoiceAnalysisSample>.hasNaturalInterFrameMovement(): Boolean {
        if (size < 6) return false
        val signatures = map { it.voiceBandSignature() }
        val transitions = signatures.zipWithNext { first, second ->
            first.indices.map { index -> abs(first[index] - second[index]) }
        }
        val distributedTransitions = transitions.count { deltas ->
            val total = deltas.sum()
            val largestShare = (deltas.maxOrNull() ?: 0f) / total.coerceAtLeast(1e-12f)
            total >= .14f && deltas.count { it >= .012f } >= 3 && largestShare <= .62f
        }
        val maximumMovementByRange = movementSignatureRanges.indices.map { rangeIndex ->
            transitions.maxOfOrNull { it[rangeIndex] } ?: 0f
        }
        val lowMoved = maximumMovementByRange.slice(0..2).max() >= .025f
        val definitionMoved = maximumMovementByRange.slice(3..4).max() >= .025f
        val highMoved = maximumMovementByRange.slice(5..7).max() >= .015f
        return distributedTransitions >= 3 && lowMoved && definitionMoved && highMoved &&
            hasNaturalPitchMovement() && hasNaturalVoicingTexture()
    }

    private fun List<VoiceAnalysisSample>.hasNaturalPitchMovement(): Boolean {
        val pitches = mapNotNull { sample ->
            val temporal = sample.temporalFeatures ?: return@mapNotNull null
            val voiced = temporal.pitchFrequenciesHz.indices.mapNotNull { index ->
                temporal.pitchFrequenciesHz[index].takeIf {
                    temporal.normalizedAutocorrelations[index] >= .35f && it in 70f..420f
                }
            }.sorted()
            voiced.takeIf { it.size >= 3 }?.let { pitchOctavePhase(it[it.size / 2]) }
        }
        if (pitches.size < 6) return false
        val maximumPitchDistance = pitches.indices.maxOf { firstIndex ->
            pitches.indices.maxOf { secondIndex ->
                circularOctaveDistance(pitches[firstIndex], pitches[secondIndex])
            }
        }
        val movingTransitions = pitches.zipWithNext().count { (first, second) ->
            circularOctaveDistance(first, second) >= OCTAVES_FOR_TWO_POINT_FIVE_PERCENT
        }
        return maximumPitchDistance >= OCTAVES_FOR_SIX_PERCENT && movingTransitions >= 3
    }

    private fun pitchOctavePhase(value: Float): Float {
        val octaves = ln(value.toDouble()) / ln(2.0)
        return (octaves - floor(octaves)).toFloat()
    }

    private fun circularOctaveDistance(first: Float, second: Float): Float {
        val direct = abs(second - first)
        return min(direct, 1f - direct)
    }

    private fun List<VoiceAnalysisSample>.hasNaturalVoicingTexture(): Boolean {
        val temporal = mapNotNull { it.temporalFeatures }
        if (temporal.size < 6) return false
        val meanCorrelations = temporal.map { it.normalizedAutocorrelations.average().toFloat() }
        val correlationRange = meanCorrelations.max() - meanCorrelations.min()
        val mixedVoicingFrames = temporal.count { features ->
            val voicedSlices = features.pitchFrequenciesHz.indices.count { index ->
                features.normalizedAutocorrelations[index] >= .35f &&
                    features.pitchFrequenciesHz[index] in 70f..420f
            }
            voicedSlices in 1 until 4
        }
        val aperiodicTransitionFrames = count { sample ->
            val features = sample.temporalFeatures ?: return@count false
            val correlations = features.normalizedAutocorrelations
            val spread = correlations.max() - correlations.min()
            val total = integratedPower(sample.spectrum, 80f..12_000f).coerceAtLeast(1e-20)
            val definition = integratedPower(sample.spectrum, 500f..4_000f) / total
            spread >= .1f && correlations.any { it < .32f } && definition >= .3
        }
        return correlationRange >= .12f &&
            (mixedVoicingFrames >= 2 || aperiodicTransitionFrames >= 2)
    }

    private fun VoiceAnalysisSample.voiceBandSignature(): List<Float> {
        val powers = movementSignatureRanges.map { integratedPower(spectrum, it) }
        val total = powers.sum().coerceAtLeast(1e-20)
        return powers.map { (it / total).toFloat().coerceIn(0f, 1f) }
    }

    fun estimateNoiseFloorDbFs(samples: List<VoiceAnalysisSample>): Float? {
        val valid = samples.asSequence()
            .filter { it.rmsDbFs.isFinite() && it.peakDbFs.isFinite() }
            .filter { it.rmsDbFs in -120f..0f && it.peakDbFs < CLIPPING_THRESHOLD_DBFS }
            .map { it.rmsDbFs.toDouble() }
            .sorted()
            .toList()
        if (valid.size < 8) return null
        return percentile(valid, .2).toFloat().coerceIn(-120f, -1f)
    }

    internal fun integratedPower(spectrum: List<LogSpectrumBand>, range: ClosedFloatingPointRange<Float>): Double =
        spectrum.sumOf { integratedBandPower(it, range) }

    private fun integratedBandPower(band: LogSpectrumBand, range: ClosedFloatingPointRange<Float>): Double {
        val fallbackRatio = 10.0.pow(1.0 / 96.0)
        val low = if (band.lowerFrequencyHz < band.upperFrequencyHz) {
            band.lowerFrequencyHz.toDouble()
        } else {
            band.centerFrequencyHz / sqrt(fallbackRatio)
        }
        val high = if (band.upperFrequencyHz > band.lowerFrequencyHz) {
            band.upperFrequencyHz.toDouble()
        } else {
            band.centerFrequencyHz * sqrt(fallbackRatio)
        }
        val overlap = (min(high, range.endInclusive.toDouble()) - max(low, range.start.toDouble())).coerceAtLeast(0.0)
        return if (overlap == 0.0 || band.levelDbFs <= -119.9f) {
            0.0
        } else {
            10.0.pow(band.levelDbFs / 10.0) * overlap
        }
    }

    private fun spectralFlatness(spectrum: List<LogSpectrumBand>): Double {
        if (spectrum.isEmpty()) return 0.0
        val powers = spectrum.map { 10.0.pow(it.levelDbFs / 10.0).coerceAtLeast(1e-20) }
        val geometric = exp(powers.sumOf { ln(it) } / powers.size)
        val arithmetic = powers.average().coerceAtLeast(1e-20)
        return geometric / arithmetic
    }

    private fun statistics(
        samples: List<VoiceAnalysisSample>,
        status: VoiceSupportStatus,
        admittedFrameCount: Int = 0,
        activityPercent: Int? = null,
        contrastDb: Float? = null,
        noiseFloorDbFs: Float? = null,
        signalMarginDb: Float? = null,
        suggestion: String = defaultSuggestion(status),
    ): VoiceSupportAssessment {
        val duration = if (samples.size > 1) {
            samples.last().capturedAtNanos - samples.first().capturedAtNanos
        } else {
            0L
        }
        return VoiceSupportAssessment(
            status = status,
            frameCount = samples.size,
            durationMillis = duration.coerceAtLeast(0L) / 1_000_000L,
            admittedFrameCount = admittedFrameCount,
            probableVoiceActivityPercent = activityPercent,
            dynamicContrastDb = contrastDb,
            noiseFloorDbFs = noiseFloorDbFs,
            signalMarginDb = signalMarginDb,
            confidence = 0f,
            averageRmsDbFs = samples.takeIf { it.isNotEmpty() }?.let { powerAverageDbFs(it.map(VoiceAnalysisSample::rmsDbFs)) },
            maximumPeakDbFs = samples.maxOfOrNull(VoiceAnalysisSample::peakDbFs),
            bands = bandDefinitions.map { (label, rangeLabel, _) -> VoiceBandShare(label, rangeLabel, 0f) },
            suggestion = suggestion,
        )
    }

    private fun defaultSuggestion(status: VoiceSupportStatus): String = when (status) {
        VoiceSupportStatus.WAITING_FOR_SIGNAL -> "Aguardando um sinal útil."
        VoiceSupportStatus.MEASURING -> "Continue falando naturalmente para completar a janela."
        VoiceSupportStatus.NO_VOICE_DETECTED -> "Fale normalmente; ruído contínuo e tons de teste não são classificados como voz."
        VoiceSupportStatus.SOURCE_CONFIRMATION_REQUIRED -> "Sinal ambíguo: pode ser fala ou música. Confirme somente após pausar música e tons."
        VoiceSupportStatus.APPROXIMATE_CAPTURE -> "A captura está processada; as métricas espectrais permanecem bloqueadas."
        VoiceSupportStatus.LOW_CONFIDENCE -> "Continue falando para aumentar a confiança da janela."
        VoiceSupportStatus.CLIPPING -> "O sinal saturou. Reduza o nível ou afaste o microfone e reinicie."
        VoiceSupportStatus.STALE -> "A captura parou de atualizar. Reinicie a análise."
        VoiceSupportStatus.INVALID -> "A captura produziu dados inválidos. Reinicie a análise."
        VoiceSupportStatus.READY -> "Janela pronta."
    }

    private fun empty(status: VoiceSupportStatus): VoiceSupportAssessment = statistics(emptyList(), status)

    private fun recommendation(bands: List<VoiceBandShare>): String {
        val body = bands[0].fraction
        val fundamentals = bands[1].fraction
        val definition = bands[2].fraction
        val brilliance = bands[3].fraction
        return when {
            body > .36f -> "Energia relativa persistente em 80–250 Hz. Verifique posição, HPF e EQ manualmente; não aplique corte automático."
            fundamentals > .58f -> "Concentração relativa entre 250 Hz e 1 kHz. Confirme ouvindo e faça apenas ajustes pequenos no canal."
            definition < .14f -> "A faixa de 1–4 kHz está relativamente baixa. Verifique primeiro microfone, distância e ganho antes do EQ."
            brilliance > .34f -> "Energia relativa alta entre 4–8 kHz. Verifique sibilância e posição antes de reduzir o canal."
            else -> "Distribuição vocal estável nesta janela. Confirme ouvindo no ambiente antes de alterar o canal."
        }
    }

    private fun percentile(sorted: List<Double>, fraction: Double): Double {
        if (sorted.isEmpty()) return Double.NaN
        val position = ((sorted.lastIndex * fraction).coerceIn(0.0, sorted.lastIndex.toDouble()))
        val low = position.toInt()
        val high = min(low + 1, sorted.lastIndex)
        val blend = position - low
        return sorted[low] * (1.0 - blend) + sorted[high] * blend
    }

    private fun powerAverageDbFs(values: List<Float>): Float? {
        if (values.isEmpty()) return null
        val averagePower = values.sumOf { 10.0.pow(it / 10.0) } / values.size
        return (10.0 * log10(averagePower.coerceAtLeast(1e-12))).toFloat().coerceIn(-120f, 0f)
    }
}
