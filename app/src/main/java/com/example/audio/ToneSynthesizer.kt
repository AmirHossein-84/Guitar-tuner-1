package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure Kotlin Karplus-Strong plucked-string synthesizer & harmonic in-tune confirmation chime
 * rendered directly to Android AudioTrack (zero external audio dependencies).
 */
class ToneSynthesizer(
    private val scope: CoroutineScope
) {
    private val sampleRate = 44100
    private val activeTracksLock = Any()
    private val activeTracks = mutableListOf<AudioTrack>()

    fun playPluckedString(frequencyHz: Double, durationSec: Double = 1.65) {
        scope.launch(Dispatchers.Default) {
            val pcm = synthesizeKarplusStrong(frequencyHz, durationSec)
            playPcmBuffer(pcm)
        }
    }

    fun playInTuneChime() {
        scope.launch(Dispatchers.Default) {
            val pcm = synthesizeLockChime()
            playPcmBuffer(pcm)
        }
    }

    fun releaseAll() {
        synchronized(activeTracksLock) {
            activeTracks.forEach { track ->
                try {
                    track.stop()
                } catch (_: Throwable) {
                }
                try {
                    track.release()
                } catch (_: Throwable) {
                }
            }
            activeTracks.clear()
        }
    }

    private fun synthesizeKarplusStrong(frequencyHz: Double, durationSec: Double): ShortArray {
        val clampedFreq = frequencyHz.coerceIn(32.0, 2000.0)
        val totalSamples = (sampleRate * durationSec).toInt()
        val output = ShortArray(totalSamples)

        // Exact fractional delay length for accurate pitch tuning
        val exactPeriod = sampleRate.toDouble() / clampedFreq
        val periodInt = exactPeriod.toInt().coerceAtLeast(16)
        val frac = exactPeriod - periodInt

        // Excite delay line with softly filtered white noise (resembles a warm felt/nylon pick)
        val ring = DoubleArray(periodInt + 1)
        val rng = Random(System.nanoTime())
        var prevNoise = 0.0
        val brightness = (0.35 + (clampedFreq / 600.0).coerceIn(0.0, 0.5))
        for (i in 0 until periodInt) {
            val white = rng.nextDouble(-1.0, 1.0)
            // One-pole lowpass shaping on initial pluck excitation
            val shaped = brightness * white + (1.0 - brightness) * prevNoise
            prevNoise = shaped
            // Subtle fundamental sine blend for body warmth on low bass strings
            val bodySine = 0.22 * sin(2.0 * PI * i / periodInt)
            ring[i] = (shaped * 0.85 + bodySine).coerceIn(-1.0, 1.0)
        }

        // Remove DC from initial excitation
        val mean = ring.take(periodInt).average()
        for (i in 0 until periodInt) {
            ring[i] -= mean
        }

        // Frequency-dependent decay so low strings ring naturally and high strings don't buzz
        val decay = (0.9962 - (clampedFreq / 180000.0)).coerceIn(0.988, 0.9972)
        val attackSamples = (sampleRate * 0.004).toInt().coerceAtLeast(1)
        val releaseStart = (totalSamples * 0.78).toInt()

        var ptr = 0
        var prevFiltered = 0.0

        for (i in 0 until totalSamples) {
            val nextPtr = (ptr + 1) % periodInt
            val next2Ptr = (ptr + 2) % periodInt

            // Fractional linear interpolation for pitch accuracy + Karplus-Strong two-point average
            val s0 = ring[ptr]
            val s1 = ring[nextPtr]
            val s2 = ring[next2Ptr]
            val interp0 = s0 * (1.0 - frac) + s1 * frac
            val interp1 = s1 * (1.0 - frac) + s2 * frac
            val avg = 0.5 * (interp0 + interp1) * decay

            // Slight body warmth smoothing
            val sample = 0.82 * avg + 0.18 * prevFiltered
            prevFiltered = sample
            ring[ptr] = sample
            ptr = nextPtr

            // Envelope shaping (clickless attack + smooth tail fade)
            var env = 1.0
            if (i < attackSamples) {
                env = i.toDouble() / attackSamples
            } else if (i > releaseStart) {
                val tailProgress = (i - releaseStart).toDouble() / (totalSamples - releaseStart)
                env = (1.0 - tailProgress).coerceIn(0.0, 1.0)
            }

            val scaled = (sample * env * 0.65 * Short.MAX_VALUE).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            output[i] = scaled.toShort()
        }

        return output
    }

    private fun synthesizeLockChime(): ShortArray {
        val durationSec = 0.36
        val totalSamples = (sampleRate * durationSec).toInt()
        val output = ShortArray(totalSamples)

        // Warm crystalline dyad (A5 = 880 Hz + E6 = 1318.51 Hz) with gentle harmonic sparkle
        val f1 = 880.0
        val f2 = 1318.51
        val attackSamples = (sampleRate * 0.008).toInt()

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val attack = if (i < attackSamples) i.toDouble() / attackSamples else 1.0
            val decay1 = exp(-t * 9.5)
            val decay2 = exp(-t * 13.0)
            val wave = 0.58 * sin(2.0 * PI * f1 * t) * decay1 +
                0.34 * sin(2.0 * PI * f2 * t) * decay2 +
                0.08 * sin(2.0 * PI * (f1 * 2.0) * t) * exp(-t * 18.0)

            val scaled = (wave * attack * 0.28 * Short.MAX_VALUE).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            output[i] = scaled.toShort()
        }
        return output
    }

    private fun playPcmBuffer(pcm: ShortArray) {
        try {
            val byteSize = pcm.size * 2
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(byteSize)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(pcm, 0, pcm.size)

            synchronized(activeTracksLock) {
                // Keep at most 2 concurrent tracks so rapid taps don't exhaust AudioTrack handles
                while (activeTracks.size >= 2) {
                    val oldest = activeTracks.removeAt(0)
                    try {
                        oldest.stop()
                    } catch (_: Throwable) {
                    }
                    try {
                        oldest.release()
                    } catch (_: Throwable) {
                    }
                }
                activeTracks.add(track)
            }

            track.play()
        } catch (_: Throwable) {
            // Gracefully ignore audio focus/hardware failures on headless devices
        }
    }
}
