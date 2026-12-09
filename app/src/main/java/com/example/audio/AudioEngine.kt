package com.example.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

data class AudioFrameSignal(
    val frequencyHz: Double?,
    val confidence: Float,
    val amplitude: Float,
    val isSimulated: Boolean
)

/**
 * Captures real-time microphone audio using Android AudioRecord and feeds YinPitchDetector,
 * OR runs a realistic pitch drift simulator for testing without an instrument.
 */
class AudioEngine(
    private val scope: CoroutineScope,
    private val onSignal: (AudioFrameSignal) -> Unit
) {
    private val sampleRate = 44100
    private val windowSize = 4096
    private val hopSize = 1024

    private val detector = YinPitchDetector(
        sampleRate = sampleRate,
        bufferSize = windowSize
    )

    private var captureJob: Job? = null
    private var simulatorTargetProvider: (() -> Double)? = null

    @Volatile
    private var simResetTrigger: Long = 0L

    fun triggerSimulationPluck() {
        simResetTrigger = System.nanoTime()
    }

    @SuppressLint("MissingPermission")
    fun startMicrophone() {
        stop()
        detector.reset()

        captureJob = scope.launch(Dispatchers.Default) {
            val minBufBytes = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBufBytes <= 0) {
                onSignal(AudioFrameSignal(null, 0f, 0f, isSimulated = false))
                return@launch
            }

            val recordBufBytes = maxOf(minBufBytes * 2, windowSize * 2)
            var audioRecord: AudioRecord? = null
            try {
                audioRecord = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    recordBufBytes
                )
                if (audioRecord.state != AudioRecord.STATE_INITIALIZED) {
                    onSignal(AudioFrameSignal(null, 0f, 0f, isSimulated = false))
                    return@launch
                }

                audioRecord.startRecording()

                val ringBuffer = ShortArray(windowSize)
                val readChunk = ShortArray(hopSize)
                var filled = false
                var fillCount = 0

                while (isActive) {
                    val read = audioRecord.read(readChunk, 0, hopSize)
                    if (read <= 0) {
                        delay(10)
                        continue
                    }

                    // Shift ring buffer left by `read` and copy new samples at end
                    if (read >= windowSize) {
                        System.arraycopy(readChunk, read - windowSize, ringBuffer, 0, windowSize)
                        filled = true
                    } else {
                        System.arraycopy(ringBuffer, read, ringBuffer, 0, windowSize - read)
                        System.arraycopy(readChunk, 0, ringBuffer, windowSize - read, read)
                        fillCount += read
                        if (fillCount >= windowSize) filled = true
                    }

                    if (filled) {
                        val result = detector.detect(ringBuffer)
                        if (result != null) {
                            onSignal(
                                AudioFrameSignal(
                                    frequencyHz = result.frequencyHz,
                                    confidence = result.confidence,
                                    amplitude = result.rmsAmplitude,
                                    isSimulated = false
                                )
                            )
                        } else {
                            onSignal(
                                AudioFrameSignal(
                                    frequencyHz = null,
                                    confidence = 0f,
                                    amplitude = 0f,
                                    isSimulated = false
                                )
                            )
                        }
                    }
                }
            } catch (_: SecurityException) {
                onSignal(AudioFrameSignal(null, 0f, 0f, isSimulated = false))
            } catch (_: Throwable) {
                onSignal(AudioFrameSignal(null, 0f, 0f, isSimulated = false))
            } finally {
                try {
                    audioRecord?.stop()
                } catch (_: Throwable) {
                }
                try {
                    audioRecord?.release()
                } catch (_: Throwable) {
                }
            }
        }
    }

    /**
     * Realistic acoustic tuning simulation:
     * Starts off-pitch (alternating flat & sharp), gradually approaches target like turning a peg,
     * settles smoothly within ±0.8 cents to trigger the in-tune lock, holds, pauses briefly, then cycles.
     */
    fun startSimulator(targetFrequencyProvider: () -> Double) {
        stop()
        simulatorTargetProvider = targetFrequencyProvider

        captureJob = scope.launch(Dispatchers.Default) {
            var phaseSec = 0.0
            var cycleIndex = 0
            var lastTrigger = simResetTrigger
            val initialOffsets = doubleArrayOf(-28.0, 24.0, -19.0, 31.0, -14.0, 18.0)

            while (isActive) {
                if (simResetTrigger != lastTrigger) {
                    lastTrigger = simResetTrigger
                    phaseSec = 0.0
                    cycleIndex++
                }

                val targetHz = simulatorTargetProvider?.invoke() ?: 110.0
                val startCents = initialOffsets[cycleIndex % initialOffsets.size]

                // 6.2 second cycle:
                // 0.0..3.0s: smooth peg turning from startCents toward 0 with tiny natural vibrato
                // 3.0..4.9s: locked steady near 0 cents (±0.5¢)
                // 4.9..5.6s: gentle ring decay / pause
                // > 5.6s: next simulated pluck
                val signal = when {
                    phaseSec < 3.0 -> {
                        val t = phaseSec / 3.0
                        // Smooth ease-out curve with slight human overshoot around t=0.75
                        val eased = 1.0 - (1.0 - t).pow(2.4)
                        val overshoot = sin(t * PI * 1.4) * (1.0 - t) * (if (startCents < 0) 3.5 else -3.5)
                        val vibrato = sin(phaseSec * 14.0) * (1.0 - t * 0.7) * 1.1
                        val cents = startCents * (1.0 - eased) + overshoot + vibrato
                        val freq = targetHz * 2.0.pow(cents / 1200.0)
                        val amp = (0.35f + 0.35f * (1f - (phaseSec / 4.8).toFloat())).coerceIn(0.15f, 0.75f)
                        AudioFrameSignal(freq, 0.96f, amp, isSimulated = true)
                    }

                    phaseSec < 4.9 -> {
                        val microDrift = sin(phaseSec * 7.5) * 0.45
                        val freq = targetHz * 2.0.pow(microDrift / 1200.0)
                        AudioFrameSignal(freq, 0.99f, 0.28f, isSimulated = true)
                    }

                    phaseSec < 5.7 -> {
                        AudioFrameSignal(null, 0f, 0f, isSimulated = true)
                    }

                    else -> {
                        phaseSec = 0.0
                        cycleIndex++
                        AudioFrameSignal(null, 0f, 0f, isSimulated = true)
                    }
                }

                onSignal(signal)
                delay(32)
                phaseSec += 0.032
            }
        }
    }

    fun stop() {
        captureJob?.cancel()
        captureJob = null
        detector.reset()
    }
}
