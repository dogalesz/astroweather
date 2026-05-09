package com.astroweather.domain

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.PI
import kotlin.math.sin

class RadarBeeper {
    private var audioTrack: AudioTrack? = null
    private var beepJob: Job? = null
    private val sampleRate = 44100

    fun start(scope: CoroutineScope, errorFlow: StateFlow<Double>, mutedFlow: StateFlow<Boolean>) {
        beepJob = scope.launch(Dispatchers.IO) {
            errorFlow.collect { error ->
                if (mutedFlow.value) {
                    audioTrack?.pause()
                    return@collect
                }

                val freqHz = when {
                    error > 20.0 -> 660
                    error > 5.0 -> 880
                    else -> 1100
                }

                val intervalMs = when {
                    error > 30.0 -> 1800L
                    error > 20.0 -> 1200L
                    error > 10.0 -> 700L
                    error > 5.0 -> 350L
                    error > 2.0 -> 150L
                    error > 0.5 -> 60L
                    else -> 0L // continuous
                }

                releaseTrack()

                if (intervalMs == 0L) {
                    // Continuous tone
                    playTone(freqHz, 200)
                } else {
                    playTone(freqHz, 40)
                    delay(intervalMs)
                }
            }
        }
    }

    fun stop() {
        beepJob?.cancel()
        beepJob = null
        releaseTrack()
    }

    private fun releaseTrack() {
        try {
            audioTrack?.stop()
        } catch (_: Exception) {}
        try {
            audioTrack?.release()
        } catch (_: Exception) {}
        audioTrack = null
    }

    private fun playTone(freqHz: Int, durationMs: Int) {
        try {
            val samples = generateTone(freqHz, durationMs)
            val bufferSize = samples.size * 2

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufferSize.coerceAtLeast(AudioTrack.getMinBufferSize(
                    sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
                )))
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(samples, 0, samples.size)
            track.play()
            audioTrack = track
        } catch (_: Exception) {}
    }

    private fun generateTone(freqHz: Int, durationMs: Int): ShortArray {
        val numSamples = (sampleRate * durationMs / 1000.0).toInt()
        val samples = ShortArray(numSamples)
        val twoPiF = 2.0 * PI * freqHz / sampleRate
        for (i in samples.indices) {
            val amplitude = if (i < 200 || i > numSamples - 200) {
                // Fade in/out to avoid clicks
                val fadePos = if (i < 200) i else numSamples - i
                (fadePos / 200.0).coerceIn(0.0, 1.0)
            } else 1.0
            samples[i] = (sin(twoPiF * i) * Short.MAX_VALUE * 0.5 * amplitude).toInt().toShort()
        }
        return samples
    }
}
