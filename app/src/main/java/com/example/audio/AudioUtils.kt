package com.example.audio

import kotlin.math.abs
import kotlin.math.sqrt

object AudioUtils {
    const val INPUT_SAMPLE_RATE = 16_000
    const val OUTPUT_SAMPLE_RATE = 24_000
    const val BAND_COUNT = 16

    fun computePcm16Rms(pcmBytes: ByteArray, length: Int = pcmBytes.size): Float {
        if (length < 2) return 0f
        var sumSq = 0.0
        var sampleCount = 0
        var i = 0
        while (i + 1 < length) {
            val low = pcmBytes[i].toInt() and 0xFF
            val high = pcmBytes[i + 1].toInt()
            val sample = (high shl 8) or low
            val norm = sample / 32768.0
            sumSq += norm * norm
            sampleCount++
            i += 2
        }
        if (sampleCount == 0) return 0f
        val rms = sqrt(sumSq / sampleCount).toFloat()
        return (rms * 3.2f).coerceIn(0f, 1f)
    }

    fun computeSpectrumBands(
        pcmBytes: ByteArray,
        length: Int = pcmBytes.size,
        bandCount: Int = BAND_COUNT
    ): FloatArray {
        val bands = FloatArray(bandCount)
        if (length < 2 || bandCount <= 0) return bands

        val totalSamples = length / 2
        val samplesPerBand = (totalSamples / bandCount).coerceAtLeast(1)

        for (b in 0 until bandCount) {
            val startSample = b * samplesPerBand
            val endSample = ((b + 1) * samplesPerBand).coerceAtMost(totalSamples)
            if (startSample >= endSample) break
            var peak = 0f
            var sum = 0f
            var count = 0
            for (s in startSample until endSample) {
                val idx = s * 2
                if (idx + 1 >= length) break
                val low = pcmBytes[idx].toInt() and 0xFF
                val high = pcmBytes[idx + 1].toInt()
                val sample = ((high shl 8) or low).toFloat() / 32768f
                val mag = abs(sample)
                if (mag > peak) peak = mag
                sum += mag
                count++
            }
            val avg = if (count > 0) sum / count else 0f
            bands[b] = ((avg * 2.4f) + (peak * 0.9f)).coerceIn(0f, 1f)
        }
        return bands
    }
}
