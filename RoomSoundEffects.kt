package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

object RoomSoundEffects {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun playEntryArrivalChime() {
        playChordSequence(
            notesHz = doubleArrayOf(523.25, 659.25, 783.99, 1046.50),
            noteDurationSec = 0.14,
            amplitude = 0.28
        )
    }

    fun playLuxuryGiftChime() {
        playChordSequence(
            notesHz = doubleArrayOf(587.33, 739.99, 880.0, 1174.66),
            noteDurationSec = 0.12,
            amplitude = 0.25
        )
    }

    private fun playChordSequence(
        notesHz: DoubleArray,
        noteDurationSec: Double,
        amplitude: Double
    ) {
        scope.launch {
            val sampleRate = 22050
            val samplesPerNote = (sampleRate * noteDurationSec).toInt().coerceAtLeast(1)
            val totalSamples = samplesPerNote * notesHz.size
            val pcm = ShortArray(totalSamples)
            for (n in notesHz.indices) {
                val freq = notesHz[n]
                val offset = n * samplesPerNote
                for (i in 0 until samplesPerNote) {
                    val t = i.toDouble() / sampleRate.toDouble()
                    val attack = (i / (sampleRate * 0.015)).coerceAtMost(1.0)
                    val decay = exp(-t * 5.2)
                    val wave = sin(2.0 * PI * freq * t) + 0.35 * sin(4.0 * PI * freq * t)
                    val sample = (wave * attack * decay * amplitude * 14000.0)
                        .toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    pcm[offset + i] = sample.toShort()
                }
            }

            val track = runCatching {
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(pcm.size * 2)
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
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
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
            }.getOrNull() ?: return@launch

            try {
                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep(((totalSamples.toDouble() / sampleRate) * 1000.0).toLong() + 80L)
            } catch (_: Throwable) {
                // Gracefully ignore when device audio sink is unavailable
            } finally {
                runCatching {
                    track.stop()
                    track.release()
                }
            }
        }
    }
}
