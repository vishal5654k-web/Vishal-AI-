package com.example.media

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.data.MusicMood
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Pure Kotlin procedural music synthesizer that generates warm royalty-free
 * background music tracks matching each story mood at 44.1 kHz 16-bit mono PCM.
 */
object MusicSynthesizer {
    const val SAMPLE_RATE = 44100

    private var previewJob: Job? = null
    private var previewTrack: AudioTrack? = null

    fun generateMoodPcm(
        mood: MusicMood,
        durationSec: Int,
        volume: Float = 0.25f
    ): ShortArray {
        val totalSamples = (durationSec.coerceIn(1, 180) * SAMPLE_RATE)
        val out = ShortArray(totalSamples)
        val clampedVol = volume.coerceIn(0f, 1f)

        val scale = when (mood) {
            // Warm Indian fairytale pentatonic/major-flavored note frequencies (Hz)
            MusicMood.MAGIC -> doubleArrayOf(523.25, 587.33, 659.25, 783.99, 880.0, 1046.5)
            MusicMood.ADVENTURE -> doubleArrayOf(293.66, 329.63, 392.0, 440.0, 523.25, 587.33)
            MusicMood.HAPPY -> doubleArrayOf(392.0, 440.0, 493.88, 523.25, 587.33, 659.25, 783.99)
            MusicMood.EMOTIONAL -> doubleArrayOf(261.63, 329.63, 392.0, 493.88, 523.25, 659.25)
            MusicMood.MYSTERY -> doubleArrayOf(220.0, 261.63, 311.13, 329.63, 392.0, 440.0)
        }
        val pattern = when (mood) {
            MusicMood.MAGIC -> intArrayOf(0, 2, 4, 5, 3, 2, 4, 1)
            MusicMood.ADVENTURE -> intArrayOf(0, 2, 3, 4, 5, 3, 2, 4)
            MusicMood.HAPPY -> intArrayOf(0, 2, 4, 2, 5, 4, 3, 1)
            MusicMood.EMOTIONAL -> intArrayOf(0, 1, 2, 4, 3, 2, 1, 0)
            MusicMood.MYSTERY -> intArrayOf(0, 2, 1, 3, 4, 2, 1, 0)
        }
        val noteDurationSec = when (mood) {
            MusicMood.ADVENTURE -> 0.36
            MusicMood.HAPPY -> 0.34
            MusicMood.MAGIC -> 0.50
            MusicMood.EMOTIONAL -> 0.72
            MusicMood.MYSTERY -> 0.58
        }
        val samplesPerNote = (noteDurationSec * SAMPLE_RATE).toInt().coerceAtLeast(1)

        val bassFreq = scale.first() * 0.5
        val fadeSamples = (SAMPLE_RATE * 1.2).toInt().coerceAtMost(totalSamples / 4)

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            val noteIndex = (i / samplesPerNote) % pattern.size
            val localPos = (i % samplesPerNote).toDouble() / samplesPerNote
            val freq = scale[pattern[noteIndex] % scale.size]

            val attack = (localPos / 0.06).coerceIn(0.0, 1.0)
            val decay = when (mood) {
                MusicMood.MAGIC -> exp(-localPos * 4.2)
                MusicMood.EMOTIONAL -> exp(-localPos * 2.2)
                else -> exp(-localPos * 3.2)
            }
            val envelope = attack * decay

            val melody = (
                sin(2.0 * PI * freq * t) * 0.72 +
                    sin(2.0 * PI * (freq * 2.0) * t) * 0.20 +
                    sin(2.0 * PI * (freq * 3.0) * t) * 0.08
                ) * envelope

            // Soft warm drone / pad chord underneath
            val pad = (
                sin(2.0 * PI * bassFreq * t) * 0.16 +
                    sin(2.0 * PI * (bassFreq * 1.5) * t) * 0.08
                ) * (0.75 + 0.25 * sin(2.0 * PI * 0.22 * t))

            var fade = 1.0
            if (fadeSamples > 0) {
                if (i < fadeSamples) fade = i.toDouble() / fadeSamples
                else if (i > totalSamples - fadeSamples) fade = (totalSamples - i).toDouble() / fadeSamples
            }

            val sample = ((melody * 0.65 + pad) * clampedVol * fade)
                .coerceIn(-0.95, 0.95)
            out[i] = (sample * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    fun startPreview(scope: CoroutineScope, mood: MusicMood, volume: Float) {
        stopPreview()
        previewJob = scope.launch(Dispatchers.IO) {
            val pcm = generateMoodPcm(mood, durationSec = 10, volume = volume.coerceIn(0.08f, 0.75f))
            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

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
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            previewTrack = track
            try {
                track.play()
                val chunkSize = 2048
                var offset = 0
                while (isActive && offset < pcm.size) {
                    val count = (pcm.size - offset).coerceAtMost(chunkSize)
                    track.write(pcm, offset, count)
                    offset += count
                }
            } catch (_: Exception) {
            } finally {
                try {
                    track.stop()
                    track.release()
                } catch (_: Exception) {
                }
                if (previewTrack === track) previewTrack = null
            }
        }
    }

    fun stopPreview() {
        previewJob?.cancel()
        previewJob = null
        try {
            previewTrack?.stop()
            previewTrack?.release()
        } catch (_: Exception) {
        }
        previewTrack = null
    }
}
