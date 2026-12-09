package com.example.audio

import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.sqrt

data class PitchResult(
    val frequencyHz: Double,
    val confidence: Float,
    val rmsAmplitude: Float
)

/**
 * Pure Kotlin implementation of the YIN fundamental frequency estimator
 * (de Cheveigné & Kawahara, 2002) with parabolic interpolation,
 * 5-frame median filtering, and adaptive exponential moving average smoothing.
 */
class YinPitchDetector(
    private val sampleRate: Int = 44100,
    private val bufferSize: Int = 4096,
    private val minFrequencyHz: Double = 36.0,
    private val maxFrequencyHz: Double = 1400.0,
    private val yinThreshold: Float = 0.15f,
    private val noiseGateRms: Float = 0.0085f
) {
    private val halfBuffer = bufferSize / 2
    private val tauMin = (sampleRate / maxFrequencyHz).toInt().coerceAtLeast(2)
    private val tauMax = (sampleRate / minFrequencyHz).toInt().coerceAtMost(halfBuffer - 1)

    // Pre-allocated scratch buffers to avoid GC allocations on the audio thread
    private val diffBuffer = FloatArray(halfBuffer)
    private val cmndfBuffer = FloatArray(halfBuffer)
    private val floatWindow = FloatArray(bufferSize)

    // 5-frame median filter ring buffer
    private val medianWindow = DoubleArray(5)
    private val sortedScratch = DoubleArray(5)
    private var medianCount = 0
    private var medianCursor = 0

    // Adaptive EMA state
    private var smoothedHz: Double = -1.0
    private var silentFrames: Int = 0

    fun reset() {
        medianCount = 0
        medianCursor = 0
        smoothedHz = -1.0
        silentFrames = 0
    }

    fun detect(pcmSamples: ShortArray): PitchResult? {
        if (pcmSamples.size < bufferSize) return null

        // 1. Convert PCM-16 to normalized [-1, 1] floats, remove DC offset, compute RMS
        var mean = 0.0
        for (i in 0 until bufferSize) {
            val v = pcmSamples[i] / 32768.0
            floatWindow[i] = v.toFloat()
            mean += v
        }
        val dcOffset = (mean / bufferSize).toFloat()

        var sumSquares = 0.0
        for (i in 0 until bufferSize) {
            val centered = floatWindow[i] - dcOffset
            floatWindow[i] = centered
            sumSquares += centered * centered
        }
        val rms = sqrt(sumSquares / bufferSize).toFloat()

        if (rms < noiseGateRms) {
            silentFrames++
            if (silentFrames >= 6) {
                reset()
            }
            return null
        }
        silentFrames = 0

        // 2. YIN Difference Function d(tau)
        val integrationLen = halfBuffer
        diffBuffer[0] = 0f
        for (tau in 1..tauMax) {
            var sum = 0f
            var j = 0
            while (j < integrationLen) {
                val delta = floatWindow[j] - floatWindow[j + tau]
                sum += delta * delta
                j++
            }
            diffBuffer[tau] = sum
        }

        // 3. Cumulative Mean Normalized Difference Function (CMNDF)
        cmndfBuffer[0] = 1f
        var runningSum = 0f
        for (tau in 1..tauMax) {
            runningSum += diffBuffer[tau]
            cmndfBuffer[tau] = if (runningSum > 1e-9f) {
                diffBuffer[tau] * tau / runningSum
            } else {
                1f
            }
        }

        // 4. Absolute threshold search for first local minimum below yinThreshold
        var tauEstimate = -1
        var tau = tauMin
        while (tau < tauMax) {
            if (cmndfBuffer[tau] < yinThreshold) {
                while (tau + 1 < tauMax && cmndfBuffer[tau + 1] < cmndfBuffer[tau]) {
                    tau++
                }
                tauEstimate = tau
                break
            }
            tau++
        }

        // Fallback: if strong periodic signal exists slightly above strict threshold
        if (tauEstimate == -1) {
            var minVal = Float.MAX_VALUE
            var minIdx = -1
            for (t in tauMin until tauMax) {
                if (cmndfBuffer[t] < minVal) {
                    minVal = cmndfBuffer[t]
                    minIdx = t
                }
            }
            if (minIdx != -1 && minVal < 0.24f) {
                tauEstimate = minIdx
            } else {
                return null
            }
        }

        val confidence = (1f - cmndfBuffer[tauEstimate]).coerceIn(0f, 1f)

        // 5. Parabolic interpolation for sub-sample precision
        val betterTau = parabolicInterpolation(tauEstimate)
        val rawHz = sampleRate.toDouble() / betterTau
        if (rawHz < minFrequencyHz || rawHz > maxFrequencyHz) return null

        // 6. 5-frame median filter to eliminate harmonic/octave jumps
        val medianHz = pushAndComputeMedian(rawHz)

        // 7. Adaptive EMA smoothing: snap quickly on new string (> 150 cents), smooth tightly on same string
        val finalHz = if (smoothedHz <= 0.0) {
            smoothedHz = medianHz
            medianHz
        } else {
            val centsJump = abs(1200.0 * log2(medianHz / smoothedHz))
            if (centsJump > 150.0) {
                // User plucked a different string — reset smoothing immediately
                smoothedHz = medianHz
                medianHz
            } else {
                val alpha = if (centsJump < 12.0) 0.26 else 0.42
                smoothedHz = smoothedHz + alpha * (medianHz - smoothedHz)
                smoothedHz
            }
        }

        return PitchResult(
            frequencyHz = finalHz,
            confidence = confidence,
            rmsAmplitude = rms
        )
    }

    private fun parabolicInterpolation(tau: Int): Double {
        if (tau <= 1 || tau >= tauMax) return tau.toDouble()
        val s0 = cmndfBuffer[tau - 1].toDouble()
        val s1 = cmndfBuffer[tau].toDouble()
        val s2 = cmndfBuffer[tau + 1].toDouble()
        val denom = 2.0 * (s0 - 2.0 * s1 + s2)
        if (abs(denom) < 1e-12) return tau.toDouble()
        val shift = (s0 - s2) / denom
        return tau.toDouble() + shift.coerceIn(-0.5, 0.5)
    }

    private fun pushAndComputeMedian(hz: Double): Double {
        // If new sample is a dramatic string switch, clear median history for instant responsiveness
        if (medianCount > 0) {
            val prev = medianWindow[(medianCursor + 4) % 5]
            val jump = abs(1200.0 * log2(hz / prev))
            if (jump > 180.0) {
                medianCount = 0
                medianCursor = 0
            }
        }
        medianWindow[medianCursor] = hz
        medianCursor = (medianCursor + 1) % 5
        if (medianCount < 5) medianCount++

        for (i in 0 until medianCount) {
            sortedScratch[i] = medianWindow[i]
        }
        // Insertion sort on tiny <= 5 array (zero allocations)
        for (i in 1 until medianCount) {
            val key = sortedScratch[i]
            var j = i - 1
            while (j >= 0 && sortedScratch[j] > key) {
                sortedScratch[j + 1] = sortedScratch[j]
                j--
            }
            sortedScratch[j + 1] = key
        }
        return sortedScratch[medianCount / 2]
    }
}
