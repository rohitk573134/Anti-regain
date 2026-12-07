package com.example.service

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

enum class SoundscapeType(val displayName: String) {
    OFF("Off"),
    RAIN("Soft Rain"),
    WHITE_NOISE("White Noise"),
    BROWN_NOISE("Brown Noise"),
    DEEP_SPACE("Deep Space");

    companion object {
        fun fromKey(key: String): SoundscapeType =
            entries.firstOrNull { it.name == key } ?: OFF
    }
}

class AmbientSoundPlayer {
    private var playJob: Job? = null
    private var audioTrack: AudioTrack? = null
    private var currentType: SoundscapeType = SoundscapeType.OFF

    fun start(scope: CoroutineScope, type: SoundscapeType) {
        if (type == SoundscapeType.OFF) {
            stop()
            return
        }
        if (currentType == type && playJob?.isActive == true) return
        stop()
        currentType = type

        playJob = scope.launch(Dispatchers.Default) {
            val sampleRate = 22050
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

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
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@launch

            audioTrack = track
            runCatching { track.play() }.onFailure {
                runCatching { track.release() }
                audioTrack = null
                return@launch
            }

            val samples = ShortArray(2048)
            var lastOut = 0.0
            var brownState = 0.0
            var phase1 = 0.0
            var phase2 = 0.0
            var lfoPhase = 0.0
            var rainEnv = 0.0

            while (isActive) {
                for (i in samples.indices) {
                    val sampleDouble = when (type) {
                        SoundscapeType.WHITE_NOISE -> {
                            val raw = Random.nextDouble(-1.0, 1.0)
                            lastOut = lastOut * 0.72 + raw * 0.28
                            lastOut * 0.35
                        }
                        SoundscapeType.BROWN_NOISE -> {
                            val white = Random.nextDouble(-1.0, 1.0)
                            brownState = (brownState + 0.025 * white) / 1.02
                            (brownState * 2.2).coerceIn(-0.85, 0.85) * 0.45
                        }
                        SoundscapeType.RAIN -> {
                            val white = Random.nextDouble(-1.0, 1.0)
                            brownState = (brownState + 0.03 * white) / 1.03
                            if (Random.nextDouble() < 0.0025) {
                                rainEnv = Random.nextDouble(0.2, 0.6)
                            }
                            rainEnv *= 0.996
                            val drop = white * rainEnv * 0.45
                            val wash = brownState * 1.6
                            ((wash + drop) * 0.35).coerceIn(-0.9, 0.9)
                        }
                        SoundscapeType.DEEP_SPACE -> {
                            phase1 += 2.0 * PI * 110.0 / sampleRate
                            phase2 += 2.0 * PI * 164.81 / sampleRate
                            lfoPhase += 2.0 * PI * 0.15 / sampleRate
                            if (phase1 > 2.0 * PI) phase1 -= 2.0 * PI
                            if (phase2 > 2.0 * PI) phase2 -= 2.0 * PI
                            if (lfoPhase > 2.0 * PI) lfoPhase -= 2.0 * PI
                            val mod = 0.75 + 0.25 * sin(lfoPhase)
                            val tone = 0.6 * sin(phase1) + 0.4 * sin(phase2)
                            tone * mod * 0.22
                        }
                        SoundscapeType.OFF -> 0.0
                    }
                    samples[i] = (sampleDouble * Short.MAX_VALUE).toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                val written = runCatching { track.write(samples, 0, samples.size) }.getOrDefault(-1)
                if (written < 0) break
            }
        }
    }

    fun stop() {
        currentType = SoundscapeType.OFF
        playJob?.cancel()
        playJob = null
        audioTrack?.let { track ->
            runCatching {
                track.pause()
                track.flush()
                track.release()
            }
        }
        audioTrack = null
    }
}
