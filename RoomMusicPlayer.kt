package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.data.PartyCatalog
import com.example.data.RoomMusicTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

data class MusicPlayerState(
    val trackIndex: Int = 0,
    val isPlaying: Boolean = false,
    val volume: Float = 0.35f
) {
    val currentTrack: RoomMusicTrack
        get() = PartyCatalog.musicTracks.getOrElse(trackIndex) { PartyCatalog.musicTracks.first() }
}

class RoomMusicPlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playJob: Job? = null

    private val _state = MutableStateFlow(MusicPlayerState())
    val state: StateFlow<MusicPlayerState> = _state.asStateFlow()

    fun selectTrack(index: Int) {
        val safeIdx = index.coerceIn(0, PartyCatalog.musicTracks.lastIndex)
        val wasPlaying = _state.value.isPlaying
        _state.value = _state.value.copy(trackIndex = safeIdx)
        if (wasPlaying) {
            startPlayback()
        }
    }

    fun togglePlayPause() {
        val next = !_state.value.isPlaying
        _state.value = _state.value.copy(isPlaying = next)
        if (next) {
            startPlayback()
        } else {
            stopPlayback()
        }
    }

    fun nextTrack() {
        val next = (_state.value.trackIndex + 1) % PartyCatalog.musicTracks.size
        selectTrack(next)
    }

    fun previousTrack() {
        val prev = (_state.value.trackIndex - 1 + PartyCatalog.musicTracks.size) % PartyCatalog.musicTracks.size
        selectTrack(prev)
    }

    fun setVolume(volume: Float) {
        _state.value = _state.value.copy(volume = volume.coerceIn(0f, 1f))
    }

    fun stop() {
        _state.value = _state.value.copy(isPlaying = false)
        stopPlayback()
    }

    fun destroy() {
        stop()
        scope.cancel()
    }

    private fun stopPlayback() {
        playJob?.cancel()
        playJob = null
    }

    private fun startPlayback() {
        stopPlayback()
        playJob = scope.launch {
            val sampleRate = 22050
            val bufferSamples = 2048
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(bufferSamples * 2)

            val track = runCatching {
                AudioTrack.Builder()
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
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@launch

            val pcm = ShortArray(bufferSamples)
            var sampleCursor = 0L
            val chordRatios = doubleArrayOf(1.0, 1.25, 1.5, 1.875)

            try {
                track.play()
                while (isActive && _state.value.isPlaying) {
                    val current = _state.value
                    val baseFreq = current.currentTrack.baseFreqHz
                    val vol = current.volume
                    for (i in pcm.indices) {
                        val t = (sampleCursor + i).toDouble() / sampleRate.toDouble()
                        val beatPos = (t * 2.0) % 4.0
                        val barStep = beatPos.toInt()
                        val chordShift = when (barStep) {
                            0 -> 1.0
                            1 -> 1.122
                            2 -> 0.891
                            else -> 1.0
                        }
                        var mix = 0.0
                        for (r in chordRatios) {
                            mix += sin(2.0 * PI * baseFreq * r * chordShift * t)
                        }
                        val envelope = 0.65 + 0.35 * sin(2.0 * PI * 1.0 * t)
                        val sample = ((mix / chordRatios.size) * envelope * vol * 12000.0)
                            .toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        pcm[i] = sample.toShort()
                    }
                    sampleCursor += pcm.size
                    track.write(pcm, 0, pcm.size)
                }
            } catch (_: Throwable) {
                // Gracefully stop if audio device unavailable in container/emulator
            } finally {
                runCatching {
                    track.pause()
                    track.flush()
                    track.release()
                }
            }
        }
    }
}
