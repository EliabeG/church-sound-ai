package com.churchsoundai.app.runtime

import kotlin.math.abs
import kotlin.math.sqrt

data class CoveragePoint(
    val position: MeasurementPosition,
    val x: Double,
    val y: Double,
    val levelDbfs: Double,
    val deviationDb: Double,
)

data class CoverageEstimate(
    val deviationDb: Double,
    /** 0..1, derived only from distance to a measured point. */
    val confidence: Double,
)

data class CoverageAssessment(
    val valid: Boolean,
    val reason: String,
    val referenceDbfs: Double?,
    val points: List<CoveragePoint>,
    val processedCapture: Boolean = false,
) {
    val withinThreeDbCount: Int get() = points.count { abs(it.deviationDb) <= 3.0 }
    val beyondSixDbCount: Int get() = points.count { abs(it.deviationDb) > 6.0 }
}

/**
 * Numerical policy for the seven-point coverage protocol.
 *
 * The result is relative dBFS uniformity. It is intentionally not an SPL conversion: that would
 * require a traceable acoustic calibrator and a microphone sensitivity value in Pa/full-scale.
 */
object CoverageMapCalculator {
    const val REQUIRED_DURATION_MILLIS = 8_000L
    const val REQUIRED_FRAME_COUNT = 70
    const val MAX_STABILITY_DB = 3.0
    const val MAX_SESSION_SPAN_MILLIS = 45 * 60 * 1_000L
    const val REQUIRED_SIGNAL = "CODED_PINK_NOISE_V1"
    const val REQUIRED_SIGNAL_LEVEL_DBFS = -18.0

    fun assess(measurements: List<AcousticMeasurement>): CoverageAssessment {
        val latest = measurements.groupBy { it.position }.mapNotNull { (_, values) ->
            values.maxByOrNull(AcousticMeasurement::measuredAtEpochMillis)
        }
        val missing = MeasurementPosition.entries.filter { position -> latest.none { it.position == position } }
        if (missing.isNotEmpty()) return invalid("Meça os 7 pontos: faltam ${missing.joinToString { it.index.toString() }}.")

        val sessionIds = latest.mapNotNull(AcousticMeasurement::coverageSessionId).distinct()
        if (sessionIds.size != 1 || latest.any { it.coverageSessionId == null }) {
            return invalid("As medições não pertencem à mesma sessão de cobertura.")
        }
        if (latest.map { it.microphoneDeviceId }.distinct().size != 1 ||
            latest.map { it.calibrationId }.distinct().size != 1
        ) return invalid("Use o mesmo microfone e a mesma referência nos 7 pontos.")
        if (latest.any { it.testSignal != REQUIRED_SIGNAL || abs((it.testSignalLevelDbfs ?: 99.0) - REQUIRED_SIGNAL_LEVEL_DBFS) > .1 }) {
            return invalid("A sessão exige ruído rosa fixo em -18 dBFS nos 7 pontos.")
        }
        val span = latest.maxOf { it.measuredAtEpochMillis } - latest.minOf { it.measuredAtEpochMillis }
        if (span > MAX_SESSION_SPAN_MILLIS) return invalid("A sessão excedeu 45 minutos; refaça-a sem alterar o sistema.")
        if (latest.any { (it.durationMillis < REQUIRED_DURATION_MILLIS) || (it.frameCount ?: 0) < REQUIRED_FRAME_COUNT }) {
            return invalid("Cada ponto precisa de pelo menos 8 segundos de áudio válido.")
        }
        if (latest.any { (it.maximumPeakDbfs ?: 0.0) >= -.5 }) return invalid("Há clipping em uma ou mais medições.")
        if (latest.any { (it.stabilityDb ?: Double.POSITIVE_INFINITY) > MAX_STABILITY_DB }) {
            return invalid("O nível variou mais de 3 dB em uma ou mais medições.")
        }
        if (latest.any { it.inputLevelDbfs <= -90.0 || !it.inputLevelDbfs.isFinite() }) {
            return invalid("Há ponto sem sinal útil do sistema.")
        }
        val routeIds = latest.map { it.actualInputDeviceId }.distinct()
        if (routeIds.size != 1 || routeIds.single() == null) return invalid("A rota física de entrada mudou durante a sessão.")
        val inputFingerprints = latest.map {
            listOf(it.actualInputDeviceId, it.actualInputDeviceType, it.inputDeviceName, it.audioSourceName,
                it.unprocessedCapture, it.activePreprocessing.sorted(), it.sampleRateHz)
        }.distinct()
        if (inputFingerprints.size != 1) return invalid("A fonte ou o processamento da entrada mudou durante a sessão.")
        if (latest.any { it.unprocessedCapture != true || it.activePreprocessing.isNotEmpty() }) {
            return invalid("A captura Android está processada; use uma entrada RAW/UNPROCESSED para gerar o mapa quantitativo.")
        }
        val outputFingerprints = latest.map {
            listOf(it.outputDeviceId, it.outputDeviceType, it.outputDeviceName, it.systemVolumePercent)
        }.distinct()
        if (outputFingerprints.size != 1 || latest.any { (it.outputDeviceId ?: 0) <= 0 || (it.outputDeviceType ?: 0) <= 0 }) {
            return invalid("A rota ou o volume físico de saída mudou durante a sessão.")
        }
        if (latest.any { (it.signalToBaselineDb ?: Double.NEGATIVE_INFINITY) < 6.0 }) {
            return invalid("O ruído rosa não ficou pelo menos 6 dB acima do ambiente.")
        }
        if (latest.any { (it.pinkNoiseMatchScore ?: 0.0) < .65 }) {
            return invalid("O espectro capturado não corresponde ao ruído rosa de teste.")
        }
        if (latest.any { (it.stimulusCorrelationScore ?: 0.0) < .55 || (it.stimulusModulationDeltaDb ?: 0.0) < .7 }) {
            return invalid("O código temporal do sinal não foi confirmado pelo microfone nos 7 pontos.")
        }
        if (latest.any { it.normalizedX == null || it.normalizedY == null }) return invalid("Faltam coordenadas do protocolo.")

        val sorted = latest.map { it.inputLevelDbfs }.sorted()
        val reference = sorted[sorted.size / 2]
        val points = latest.sortedBy { it.position.index }.map {
            CoveragePoint(it.position, it.normalizedX!!, it.normalizedY!!, it.inputLevelDbfs, it.inputLevelDbfs - reference)
        }
        return CoverageAssessment(
            true,
            "7 pontos válidos da mesma sessão.",
            reference,
            points,
            false,
        )
    }

    /** Inverse-distance estimate, restricted to the convex hull of actual measurement points. */
    fun estimate(assessment: CoverageAssessment, x: Double, y: Double): CoverageEstimate? {
        if (!assessment.valid || assessment.points.size < 3 || x !in 0.0..1.0 || y !in 0.0..1.0) return null
        val hull = convexHull(assessment.points.map { it.x to it.y })
        if (!insideConvexPolygon(x, y, hull)) return null
        assessment.points.firstOrNull { squaredDistance(x, y, it.x, it.y) < 1e-10 }?.let {
            return CoverageEstimate(it.deviationDb, 1.0)
        }
        val weighted = assessment.points.map { point ->
            val distanceSquared = squaredDistance(x, y, point.x, point.y).coerceAtLeast(1e-6)
            point.deviationDb to (1.0 / distanceSquared)
        }
        val estimate = weighted.sumOf { it.first * it.second } / weighted.sumOf { it.second }
        val nearest = sqrt(assessment.points.minOf { squaredDistance(x, y, it.x, it.y) })
        val confidence = (1.0 - nearest / .42).coerceIn(0.0, 1.0)
        return CoverageEstimate(estimate, confidence)
    }

    private fun invalid(reason: String) = CoverageAssessment(false, reason, null, emptyList())

    private fun squaredDistance(x1: Double, y1: Double, x2: Double, y2: Double) =
        (x1 - x2) * (x1 - x2) + (y1 - y2) * (y1 - y2)

    private fun convexHull(points: List<Pair<Double, Double>>): List<Pair<Double, Double>> {
        val sorted = points.distinct().sortedWith(compareBy<Pair<Double, Double>> { it.first }.thenBy { it.second })
        if (sorted.size <= 2) return sorted
        fun cross(o: Pair<Double, Double>, a: Pair<Double, Double>, b: Pair<Double, Double>) =
            (a.first - o.first) * (b.second - o.second) - (a.second - o.second) * (b.first - o.first)
        val lower = mutableListOf<Pair<Double, Double>>()
        for (point in sorted) {
            while (lower.size >= 2 && cross(lower[lower.lastIndex - 1], lower.last(), point) <= 0.0) lower.removeAt(lower.lastIndex)
            lower += point
        }
        val upper = mutableListOf<Pair<Double, Double>>()
        for (point in sorted.asReversed()) {
            while (upper.size >= 2 && cross(upper[upper.lastIndex - 1], upper.last(), point) <= 0.0) upper.removeAt(upper.lastIndex)
            upper += point
        }
        return (lower.dropLast(1) + upper.dropLast(1))
    }

    private fun insideConvexPolygon(x: Double, y: Double, polygon: List<Pair<Double, Double>>): Boolean {
        if (polygon.size < 3) return false
        var sign = 0
        polygon.indices.forEach { index ->
            val a = polygon[index]
            val b = polygon[(index + 1) % polygon.size]
            val cross = (b.first - a.first) * (y - a.second) - (b.second - a.second) * (x - a.first)
            if (abs(cross) > 1e-9) {
                val current = if (cross > 0) 1 else -1
                if (sign != 0 && sign != current) return false
                sign = current
            }
        }
        return true
    }
}
