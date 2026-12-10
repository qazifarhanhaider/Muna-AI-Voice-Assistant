package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

class SoundEffectsPlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun playConnectChime(enabled: Boolean) {
        if (!enabled) return
        playSweep(startHz = 520.0, endHz = 880.0, durationMs = 150, volume = 0.22f)
    }

    fun playListeningCue(enabled: Boolean) {
        if (!enabled) return
        playSweep(startHz = 660.0, endHz = 990.0, durationMs = 110, volume = 0.18f)
    }

    fun playDisconnectCue(enabled: Boolean) {
        if (!enabled) return
        playSweep(startHz = 620.0, endHz = 320.0, durationMs = 170, volume = 0.20f)
    }

    fun playToolCue(enabled: Boolean) {
        if (!enabled) return
        playSweep(startHz = 780.0, endHz = 1120.0, durationMs = 95, volume = 0.14f)
    }

    private fun playSweep(
        startHz: Double,
        endHz: Double,
        durationMs: Int,
        volume: Float
    ) {
        scope.launch {
            var track: AudioTrack? = null
            try {
                val sampleRate = 24_000
                val sampleCount = (sampleRate * durationMs) / 1000
                val samples = ShortArray(sampleCount)
                var phase = 0.0
                for (i in 0 until sampleCount) {
                    val progress = i.toDouble() / sampleCount
                    val freq = startHz + (endHz - startHz) * progress
                    val envelope = sin(PI * progress)
                    phase += 2.0 * PI * freq / sampleRate
                    val value = sin(phase) * envelope * volume * Short.MAX_VALUE
                    samples[i] = value.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }

                val bufferBytes = samples.size * 2
                track = AudioTrack.Builder()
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
                    .setBufferSizeInBytes(bufferBytes)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(samples, 0, samples.size)
                track.play()
                kotlinx.coroutines.delay(durationMs.toLong() + 40L)
            } catch (_: Exception) {
            } finally {
                try {
                    track?.stop()
                    track?.release()
                } catch (_: Exception) {
                }
            }
        }
    }
}
