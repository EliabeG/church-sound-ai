package com.churchsoundai.app.runtime

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.roundToInt

enum class SmartEqConfidence { INSUFFICIENT, LOW, MEDIUM, HIGH }

data class SmartEqBandAdvice(
    val frequencyHz: Int,
    val measuredDeviationDb: Double,
    val spatialSpreadDb: Double,
    val gainDb: Double,
    val reason: String,
)

data class SmartEqRecommendation(
    val bands: List<SmartEqBandAdvice>,
    val confidence: SmartEqConfidence,
    val measurementCount: Int,
    val sessionId: String?,
    val sourceMeasurementIds: List<String>,
    val summary: String,
) {
    /** Saving a system-wide recommendation requires the complete seven-position protocol. */
    val applicable: Boolean get() = confidence == SmartEqConfidence.HIGH
    val gains: List<EqBandGain> get() = bands.map { EqBandGain(it.frequencyHz, it.gainDb) }
    val relativeResponse: List<SpectrumBin> get() = bands.map { SpectrumBin(it.frequencyHz.toDouble(), it.measuredDeviationDb) }
    val errorDb: Double get() = bands.filter { it.frequencyHz !in setOf(25, 40, 16_000) }
        .map { abs(it.measuredDeviationDb) }.average()
}

data class SmartEqValidation(
    val beforeSessionId: String,
    val afterSessionId: String,
    val beforeErrorDb: Double,
    val afterErrorDb: Double,
) {
    val improvementPercent: Int = if (beforeErrorDb <= 1e-9) 0 else
        (((beforeErrorDb - afterErrorDb) / beforeErrorDb) * 100.0).roundToInt().coerceIn(-999, 100)
}

/**
 * Produces conservative operator guidance from one coherent coded-pink-noise measurement session.
 * It never claims to control external hardware and deliberately refuses to boost spatially
 * inconsistent dips, which are commonly acoustic cancellations rather than correctable EQ errors.
 */
object SmartEqAdvisor {
    fun recommend(allMeasurements: List<AcousticMeasurement>): SmartEqRecommendation {
        val sessions = allMeasurements
            .filter { it.coverageSessionId != null && it.testSignal == CoverageMapCalculator.REQUIRED_SIGNAL }
            .groupBy { it.coverageSessionId!! }
        val selected = sessions.maxByOrNull { (_, values) -> values.maxOf { it.measuredAtEpochMillis } }
        val sessionId = selected?.key
        val measurements = selected?.value.orEmpty()
            .filter(::isUsable)
            .distinctBy(AcousticMeasurement::position)
        if (measurements.size < 5 || !compatible(measurements)) return insufficient(measurements.size, sessionId)

        val raw = Eq15Frequencies.values.map { frequency ->
            val values = measurements.mapNotNull { normalizedAt(it.spectrum, frequency.toDouble()) }.sorted()
            if (values.size != measurements.size) return insufficient(measurements.size, sessionId)
            val center = median(values)
            val spread = values.last() - values.first()
            Triple(frequency, center, spread)
        }
        val maximumCut = if (measurements.all { it.unprocessedCapture == true && it.activePreprocessing.isEmpty() }) -4.5 else -3.0
        val corrections = raw.map { (frequency, deviation, spread) ->
            val agreement = measurements.count { measurement ->
                (normalizedAt(measurement.spectrum, frequency.toDouble()) ?: 0.0) > 1.5
            }.toDouble() / measurements.size
            if (deviation >= 1.5 && spread <= 4.0 && agreement >= .75) (-.7 * deviation).coerceIn(maximumCut, 0.0) else 0.0
        }
        val smoothed = corrections.indices.map { index ->
            val left = corrections[(index - 1).coerceAtLeast(0)]
            val center = corrections[index]
            val right = corrections[(index + 1).coerceAtMost(corrections.lastIndex)]
            (left * .25 + center * .5 + right * .25).coerceIn(maximumCut, 0.0)
        }
        val regularized = smoothed.toMutableList()
        repeat(2) {
            for (index in 1..regularized.lastIndex) regularized[index] = regularized[index].coerceIn(regularized[index - 1] - 2.0, regularized[index - 1] + 2.0)
            for (index in regularized.lastIndex - 1 downTo 0) regularized[index] = regularized[index].coerceIn(regularized[index + 1] - 2.0, regularized[index + 1] + 2.0)
        }
        val confidence = when (measurements.size) {
            7 -> SmartEqConfidence.HIGH
            in 5..6 -> SmartEqConfidence.MEDIUM
            else -> SmartEqConfidence.LOW
        }
        val bands = raw.mapIndexed { index, (frequency, deviation, spread) ->
            val agreement = measurements.count { measurement ->
                (normalizedAt(measurement.spectrum, frequency.toDouble()) ?: 0.0) > 1.5
            }.toDouble() / measurements.size
            val eligible = deviation >= 1.5 && spread <= 4.0 && agreement >= .75
            val guarded = when {
                frequency == 25 || frequency == 40 || frequency == 16_000 -> 0.0
                !eligible -> 0.0
                else -> regularized[index]
            }
            val rounded = (guarded * 2.0).roundToInt() / 2.0
            SmartEqBandAdvice(
                frequencyHz = frequency,
                measuredDeviationDb = deviation,
                spatialSpreadDb = spread,
                gainDb = rounded,
                reason = when {
                    deviation < -1.5 -> "Depressão acústica; não elevar"
                    spread > 4.0 -> "Varia muito entre posições; manter"
                    rounded <= -0.5 -> "Excesso consistente; reduzir"
                    rounded >= 0.5 -> "Falta consistente; elevar com limite"
                    else -> "Dentro da tolerância; manter"
                },
            )
        }
        return SmartEqRecommendation(
            bands = bands,
            confidence = confidence,
            measurementCount = measurements.size,
            sessionId = sessionId,
            sourceMeasurementIds = measurements.map(AcousticMeasurement::id).sorted(),
            summary = when (confidence) {
                SmartEqConfidence.HIGH -> "Alta confiança: protocolo completo em 7 posições."
                SmartEqConfidence.MEDIUM -> "Prévia estimada: complete as 7 posições antes de salvar."
                SmartEqConfidence.LOW -> "Prévia bloqueada: evidência espacial insuficiente."
                SmartEqConfidence.INSUFFICIENT -> error("handled above")
            },
        )
    }

    fun validateAfter(settings: Eq15Settings, allMeasurements: List<AcousticMeasurement>): SmartEqValidation? {
        val beforeSession = settings.sourceCoverageSessionId ?: return null
        val beforeError = settings.sourceErrorDb ?: return null
        val appliedAt = settings.updatedAtEpochMillis ?: return null
        val after = recommend(allMeasurements)
        if (!after.applicable || after.sessionId == beforeSession) return null
        val afterSessionMeasurements = allMeasurements.filter { it.coverageSessionId == after.sessionId }
        if (afterSessionMeasurements.size != 7 || afterSessionMeasurements.any { it.measuredAtEpochMillis <= appliedAt }) return null
        val first = afterSessionMeasurements.first()
        if (protocolFingerprint(first) != settings.sourceProtocolFingerprint) return null
        return SmartEqValidation(beforeSession, after.sessionId!!, beforeError, after.errorDb)
    }

    fun protocolFingerprint(value: AcousticMeasurement): String = listOf(
        value.microphoneDeviceId, value.calibrationId ?: "", value.actualInputDeviceId, value.actualInputDeviceType,
        value.inputDeviceName, value.audioSourceName, value.unprocessedCapture, value.activePreprocessing.sorted().joinToString("|"),
        value.sampleRateHz, value.outputDeviceId, value.outputDeviceType, value.outputDeviceName,
        value.systemVolumePercent, value.testSignal, value.testSignalLevelDbfs,
    ).joinToString("\u001f")

    private fun insufficient(count: Int, sessionId: String?) = SmartEqRecommendation(
        bands = Eq15Frequencies.values.map { SmartEqBandAdvice(it, 0.0, 0.0, 0.0, "Sem evidência suficiente") },
        confidence = SmartEqConfidence.INSUFFICIENT,
        measurementCount = count,
        sessionId = sessionId,
        sourceMeasurementIds = emptyList(),
        summary = "Faça ao menos 5 medições válidas e complete 7/7 para salvar a recomendação.",
    )

    private fun isUsable(value: AcousticMeasurement): Boolean =
        value.durationMillis >= CoverageMapCalculator.REQUIRED_DURATION_MILLIS &&
            (value.frameCount ?: 0) >= CoverageMapCalculator.REQUIRED_FRAME_COUNT &&
            (value.pinkNoiseMatchScore ?: 0.0) >= .75 &&
            (value.stimulusCorrelationScore ?: 0.0) >= .65 &&
            (value.signalToBaselineDb ?: 0.0) >= 10.0 &&
            (value.maximumPeakDbfs ?: 0.0) <= -3.0 &&
            (value.stabilityDb ?: Double.POSITIVE_INFINITY) <= 2.0 &&
            value.spectrum.size >= 16 && value.spectrum.all { it.frequencyHz.isFinite() && it.frequencyHz > 0.0 && it.levelDb.isFinite() }

    private fun compatible(values: List<AcousticMeasurement>): Boolean {
        val first = values.first()
        val grid = first.spectrum.map { it.frequencyHz }
        return values.all {
            it.microphoneDeviceId == first.microphoneDeviceId && it.calibrationId == first.calibrationId &&
                it.actualInputDeviceId == first.actualInputDeviceId && it.outputDeviceId == first.outputDeviceId &&
                it.testSignalLevelDbfs == first.testSignalLevelDbfs && it.spectrum.map { bin -> bin.frequencyHz } == grid
        }
    }

    private fun normalizedAt(spectrum: List<SpectrumBin>, frequencyHz: Double): Double? {
        val reference = spectrum.filter { it.frequencyHz in 100.0..10_000.0 }.map { it.levelDb }
        if (reference.isEmpty()) return null
        fun pinkReference(hz: Double) = -3.01029995664 * log2(hz / 1_000.0)
        val correctedReference = spectrum.filter { it.frequencyHz in 100.0..10_000.0 }
            .map { it.levelDb - pinkReference(it.frequencyHz) }.sorted()
        val center = median(correctedReference)
        return interpolate(spectrum, frequencyHz)?.minus(pinkReference(frequencyHz))?.minus(center)
    }

    private fun interpolate(points: List<SpectrumBin>, frequencyHz: Double): Double? {
        val sorted = points.sortedBy(SpectrumBin::frequencyHz)
        if (sorted.isEmpty() || frequencyHz !in sorted.first().frequencyHz..sorted.last().frequencyHz) return null
        val upperIndex = sorted.indexOfFirst { it.frequencyHz >= frequencyHz }
        if (upperIndex <= 0) return sorted.first().levelDb
        val lower = sorted[upperIndex - 1]
        val upper = sorted[upperIndex]
        val denominator = ln(upper.frequencyHz) - ln(lower.frequencyHz)
        if (abs(denominator) < 1e-12) return null
        val ratio = (ln(frequencyHz) - ln(lower.frequencyHz)) / denominator
        return lower.levelDb + (upper.levelDb - lower.levelDb) * ratio
    }

    private fun median(sorted: List<Double>): Double = if (sorted.size % 2 == 1) sorted[sorted.size / 2]
    else (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2.0
}
