package com.churchsoundai.app.audio

import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

internal class FftProcessor(
    private val config: AudioAnalysisConfig,
) {
    private val size = config.fftSize
    private val real = DoubleArray(size)
    private val imaginary = DoubleArray(size)
    private val magnitudes = DoubleArray(size / 2 + 1)
    private val window = DoubleArray(size) { index ->
        0.5 - 0.5 * cos(2.0 * PI * index / (size - 1).toDouble())
    }
    private val windowSum = window.sum()

    fun analyze(samples: FloatArray, capturedAtNanos: Long): AudioAnalysisFrame {
        require(samples.size == size)
        var sumSquares = 0.0
        var peak = 0.0
        var clippedSampleCount = 0
        for (index in samples.indices) {
            if (samples[index] <= -1f || samples[index] >= 1f) clippedSampleCount++
            val sample = samples[index].toDouble().coerceIn(-1.0, 1.0)
            sumSquares += sample * sample
            peak = max(peak, kotlin.math.abs(sample))
            real[index] = sample * window[index]
            imaginary[index] = 0.0
        }

        fftInPlace(real, imaginary)
        for (bin in magnitudes.indices) {
            val rawMagnitude = sqrt(real[bin] * real[bin] + imaginary[bin] * imaginary[bin])
            magnitudes[bin] = if (bin == 0) rawMagnitude / windowSum else 2.0 * rawMagnitude / windowSum
        }

        val rms = sqrt(sumSquares / size)
        val firstUsefulBin = max(1, frequencyToBinCeiling(config.minimumSpectrumFrequencyHz))
        val lastUsefulBin = min(size / 2, frequencyToBin(config.maximumSpectrumFrequencyHz))
        var dominantBin = firstUsefulBin
        for (bin in firstUsefulBin + 1..lastUsefulBin) {
            if (magnitudes[bin] > magnitudes[dominantBin]) dominantBin = bin
        }
        val dominantLevel = amplitudeToDbFs(magnitudes[dominantBin])
        val dominantFrequency = if (dominantLevel > DOMINANT_DETECTION_FLOOR_DBFS) {
            interpolatedFrequency(dominantBin)
                .coerceIn(
                    config.minimumSpectrumFrequencyHz.toDouble(),
                    config.maximumSpectrumFrequencyHz.toDouble(),
                )
                .toFloat()
        } else {
            null
        }

        return AudioAnalysisFrame(
            capturedAtNanos = capturedAtNanos,
            sampleRateHz = CHURCH_AUDIO_SAMPLE_RATE_HZ,
            fftSize = size,
            rms = rms.toFloat(),
            rmsDbFs = amplitudeToDbFs(rms),
            peakDbFs = amplitudeToDbFs(peak),
            clippedSampleCount = clippedSampleCount,
            dominantFrequencyHz = dominantFrequency,
            dominantLevelDbFs = dominantLevel,
            spectrum = logarithmicSpectrum(firstUsefulBin, lastUsefulBin),
            voiceTemporalFeatures = shortTimeVoiceFeatures(samples),
            inputBandRmsDbFs = InputLevelBands(
                bassDbFs = integratedBandRmsDbFs(20.0, 250.0),
                midDbFs = integratedBandRmsDbFs(250.0, 2_000.0),
                trebleDbFs = integratedBandRmsDbFs(2_000.0, 10_000.0),
            ),
        )
    }

    /**
     * Integrates one-sided FFT power. `magnitudes` uses coherent-gain amplitude normalization;
     * dividing by the Hann equivalent noise bandwidth makes the summed power match time RMS.
     */
    private fun integratedBandRmsDbFs(minimumHz: Double, maximumHz: Double): Float {
        val first = max(1, frequencyToBinCeiling(minimumHz.toFloat()))
        val lastExclusive = frequencyToBinCeiling(maximumHz.toFloat()).coerceAtMost(magnitudes.size)
        if (first >= lastExclusive) return DB_FLOOR_DBFS
        var power = 0.0
        for (bin in first until lastExclusive) power += magnitudes[bin] * magnitudes[bin]
        power /= (2.0 * HANN_EQUIVALENT_NOISE_BANDWIDTH_BINS)
        return (10.0 * log10(max(power, DB_FLOOR_AMPLITUDE * DB_FLOOR_AMPLITUDE)))
            .coerceIn(DB_FLOOR_DBFS.toDouble(), 0.0).toFloat()
    }

    /**
     * Keeps four 20 ms views of every FFT block. The long FFT remains useful for the graph, while
     * these slices preserve speech modulation and periodicity that an 85.3 ms average would erase.
     */
    private fun shortTimeVoiceFeatures(samples: FloatArray): VoiceTemporalFeatures {
        val blockCount = samples.size / VOICE_SUB_FRAME_SIZE
        val rmsValues = ArrayList<Float>(blockCount)
        val crossingRates = ArrayList<Float>(blockCount)
        val autocorrelations = ArrayList<Float>(blockCount)
        val pitchFrequencies = ArrayList<Float>(blockCount)
        repeat(blockCount) { block ->
            val start = block * VOICE_SUB_FRAME_SIZE
            val end = start + VOICE_SUB_FRAME_SIZE
            var mean = 0.0
            for (index in start until end) mean += samples[index].toDouble()
            mean /= VOICE_SUB_FRAME_SIZE

            var sumSquares = 0.0
            var crossings = 0
            var previous = samples[start].toDouble() - mean
            for (index in start until end) {
                val centered = samples[index].toDouble() - mean
                sumSquares += centered * centered
                if (index > start && ((centered >= 0.0) != (previous >= 0.0))) crossings++
                previous = centered
            }
            rmsValues += amplitudeToDbFs(sqrt(sumSquares / VOICE_SUB_FRAME_SIZE))
            crossingRates += (crossings.toFloat() / (VOICE_SUB_FRAME_SIZE - 1)).coerceIn(0f, 1f)
            val pitch = maximumNormalizedAutocorrelation(samples, start, mean)
            autocorrelations += pitch.correlation
            pitchFrequencies += pitch.frequencyHz
        }
        return VoiceTemporalFeatures(rmsValues, crossingRates, autocorrelations, pitchFrequencies)
    }

    private data class PitchCorrelation(val correlation: Float, val frequencyHz: Float)

    private fun maximumNormalizedAutocorrelation(
        samples: FloatArray,
        start: Int,
        mean: Double,
    ): PitchCorrelation {
        var maximum = 0.0
        var maximumLag = 0
        var lag = VOICE_MIN_PITCH_LAG
        while (lag <= VOICE_MAX_PITCH_LAG) {
            var correlation = 0.0
            var leftEnergy = 0.0
            var rightEnergy = 0.0
            val count = VOICE_SUB_FRAME_SIZE - lag
            for (offset in 0 until count) {
                val left = samples[start + offset].toDouble() - mean
                val right = samples[start + offset + lag].toDouble() - mean
                correlation += left * right
                leftEnergy += left * left
                rightEnergy += right * right
            }
            val denominator = sqrt(leftEnergy * rightEnergy)
            if (denominator > 1e-16) {
                val normalized = correlation / denominator
                if (normalized > maximum) {
                    maximum = normalized
                    maximumLag = lag
                }
            }
            lag += VOICE_PITCH_LAG_STEP
        }
        return PitchCorrelation(
            correlation = maximum.coerceIn(0.0, 1.0).toFloat(),
            frequencyHz = if (maximumLag == 0) 0f else
                CHURCH_AUDIO_SAMPLE_RATE_HZ.toFloat() / maximumLag,
        )
    }

    private fun logarithmicSpectrum(firstBin: Int, lastBin: Int): List<LogSpectrumBand> {
        val bandCount = config.logarithmicBandCount
        val minimum = config.minimumSpectrumFrequencyHz.toDouble()
        val maximum = config.maximumSpectrumFrequencyHz.toDouble()
        val ratio = maximum / minimum
        val powerSums = DoubleArray(bandCount)
        val counts = IntArray(bandCount)

        for (bin in firstBin..lastBin) {
            val frequency = binToFrequency(bin)
            val normalized = ln(frequency / minimum) / ln(ratio)
            val band = (normalized * bandCount).toInt().coerceIn(0, bandCount - 1)
            powerSums[band] += magnitudes[bin] * magnitudes[bin]
            counts[band] += 1
        }

        return List(bandCount) { band ->
            val low = minimum * exp(ln(ratio) * band / bandCount)
            val high = minimum * exp(ln(ratio) * (band + 1) / bandCount)
            val amplitude = if (counts[band] == 0) {
                interpolatedMagnitude(sqrt(low * high), firstBin, lastBin)
            } else {
                sqrt(powerSums[band] / counts[band])
            }
            LogSpectrumBand(
                centerFrequencyHz = sqrt(low * high).toFloat(),
                levelDbFs = amplitudeToDbFs(amplitude),
                lowerFrequencyHz = low.toFloat(),
                upperFrequencyHz = high.toFloat(),
            )
        }
    }

    /**
     * Narrow logarithmic bands below the native FFT-bin spacing may contain no bin at all.
     * Interpolation represents the resolved spectrum there instead of fabricating a -120 dBFS
     * notch merely because the requested display grid is denser than the FFT grid.
     */
    private fun interpolatedMagnitude(frequencyHz: Double, firstBin: Int, lastBin: Int): Double {
        val binPosition = frequencyHz * size / CHURCH_AUDIO_SAMPLE_RATE_HZ.toDouble()
        val lower = binPosition.toInt().coerceIn(firstBin, lastBin)
        val upper = (lower + 1).coerceIn(firstBin, lastBin)
        val fraction = (binPosition - lower).coerceIn(0.0, 1.0)
        return magnitudes[lower] * (1.0 - fraction) + magnitudes[upper] * fraction
    }

    private fun interpolatedFrequency(bin: Int): Double {
        if (bin <= 0 || bin >= magnitudes.lastIndex) return binToFrequency(bin)
        val left = magnitudes[bin - 1]
        val center = magnitudes[bin]
        val right = magnitudes[bin + 1]
        val denominator = left - 2.0 * center + right
        val offset = if (kotlin.math.abs(denominator) < 1e-20) 0.0 else {
            (0.5 * (left - right) / denominator).coerceIn(-0.5, 0.5)
        }
        return (bin + offset) * CHURCH_AUDIO_SAMPLE_RATE_HZ / size.toDouble()
    }

    private fun frequencyToBin(frequencyHz: Float): Int =
        (frequencyHz * size / CHURCH_AUDIO_SAMPLE_RATE_HZ).toInt().coerceIn(0, size / 2)

    private fun frequencyToBinCeiling(frequencyHz: Float): Int =
        ceil(frequencyHz * size / CHURCH_AUDIO_SAMPLE_RATE_HZ.toDouble()).toInt().coerceIn(0, size / 2)

    private fun binToFrequency(bin: Int): Double = bin * CHURCH_AUDIO_SAMPLE_RATE_HZ / size.toDouble()

    private fun amplitudeToDbFs(amplitude: Double): Float =
        (20.0 * log10(max(amplitude, DB_FLOOR_AMPLITUDE)))
            .coerceIn(DB_FLOOR_DBFS.toDouble(), 0.0)
            .toFloat()

    private fun fftInPlace(real: DoubleArray, imaginary: DoubleArray) {
        val n = real.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val realValue = real[i]
                real[i] = real[j]
                real[j] = realValue
                val imaginaryValue = imaginary[i]
                imaginary[i] = imaginary[j]
                imaginary[j] = imaginaryValue
            }
        }

        var length = 2
        while (length <= n) {
            val angle = -2.0 * PI / length
            val rootReal = cos(angle)
            val rootImaginary = sin(angle)
            var start = 0
            while (start < n) {
                var twiddleReal = 1.0
                var twiddleImaginary = 0.0
                for (offset in 0 until length / 2) {
                    val even = start + offset
                    val odd = even + length / 2
                    val oddReal = real[odd] * twiddleReal - imaginary[odd] * twiddleImaginary
                    val oddImaginary = real[odd] * twiddleImaginary + imaginary[odd] * twiddleReal
                    real[odd] = real[even] - oddReal
                    imaginary[odd] = imaginary[even] - oddImaginary
                    real[even] += oddReal
                    imaginary[even] += oddImaginary

                    val nextReal = twiddleReal * rootReal - twiddleImaginary * rootImaginary
                    twiddleImaginary = twiddleReal * rootImaginary + twiddleImaginary * rootReal
                    twiddleReal = nextReal
                }
                start += length
            }
            length = length shl 1
        }
    }

    private companion object {
        const val DB_FLOOR_DBFS = -120f
        const val DB_FLOOR_AMPLITUDE = 1e-6
        const val DOMINANT_DETECTION_FLOOR_DBFS = -100f
        const val HANN_EQUIVALENT_NOISE_BANDWIDTH_BINS = 1.5
        const val VOICE_SUB_FRAME_SIZE = 960 // 20 ms at 48 kHz
        const val VOICE_MIN_PITCH_LAG = 120 // 400 Hz
        const val VOICE_MAX_PITCH_LAG = 686 // approximately 70 Hz
        const val VOICE_PITCH_LAG_STEP = 4
    }
}
