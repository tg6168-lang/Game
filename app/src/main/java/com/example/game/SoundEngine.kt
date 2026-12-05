package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class SoundEffect {
    LASER,
    LIGHT_SHOT,
    CANNON,
    ARTILLERY,
    EXPLOSION_SMALL,
    EXPLOSION_BIG,
    UI_CLICK,
    COMMAND_ACK,
    BUILD_COMPLETE
}

/**
 * Real-time procedural PCM audio synthesizer inspired by 1997 Total Annihilation combat audio.
 * Pre-synthesizes waveforms mathematically into ShortArray buffers and dispatches playback
 * on a dedicated single-threaded audio pool with rate limiting.
 */
class SoundEngine {
    private val sampleRate = 22050
    private val executor = Executors.newFixedThreadPool(4)
    private val buffers = HashMap<SoundEffect, ShortArray>()
    private val lastPlayedMs = ConcurrentHashMap<SoundEffect, Long>()

    @Volatile
    var isMuted: Boolean = false

    init {
        buffers[SoundEffect.LASER] = synthesizeLaser()
        buffers[SoundEffect.LIGHT_SHOT] = synthesizeLightShot()
        buffers[SoundEffect.CANNON] = synthesizeCannon()
        buffers[SoundEffect.ARTILLERY] = synthesizeArtillery()
        buffers[SoundEffect.EXPLOSION_SMALL] = synthesizeExplosion(durationSec = 0.32f, deep = false)
        buffers[SoundEffect.EXPLOSION_BIG] = synthesizeExplosion(durationSec = 0.72f, deep = true)
        buffers[SoundEffect.UI_CLICK] = synthesizeBeep(freqStart = 920f, freqEnd = 1180f, durationSec = 0.055f, amp = 0.25f)
        buffers[SoundEffect.COMMAND_ACK] = synthesizeCommandAck()
        buffers[SoundEffect.BUILD_COMPLETE] = synthesizeBuildComplete()
    }

    fun play(effect: SoundEffect, volume: Float = 1f) {
        if (isMuted) return
        val now = System.currentTimeMillis()
        val minInterval = when (effect) {
            SoundEffect.LASER, SoundEffect.LIGHT_SHOT -> 70L
            SoundEffect.CANNON -> 95L
            SoundEffect.ARTILLERY -> 150L
            SoundEffect.EXPLOSION_SMALL -> 90L
            SoundEffect.EXPLOSION_BIG -> 220L
            SoundEffect.UI_CLICK, SoundEffect.COMMAND_ACK, SoundEffect.BUILD_COMPLETE -> 40L
        }
        val prev = lastPlayedMs[effect] ?: 0L
        if (now - prev < minInterval) return
        lastPlayedMs[effect] = now

        val pcm = buffers[effect] ?: return
        val clampedVol = volume.coerceIn(0.05f, 1f)
        executor.execute {
            try {
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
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
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.setVolume(clampedVol)
                track.play()
                val durationMs = (pcm.size * 1000L) / sampleRate + 60L
                Thread.sleep(durationMs)
                track.stop()
                track.release()
            } catch (_: Throwable) {
                // Ignore audio hardware contention during rapid shutdown/backgrounding
            }
        }
    }

    fun release() {
        executor.shutdownNow()
    }

    private fun synthesizeLaser(): ShortArray {
        val count = (sampleRate * 0.14f).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = 1350.0 * exp(-t * 2.4) + 220.0
            phase += 2.0 * PI * freq / sampleRate
            val env = (1f - t) * exp(-t * 3.0f)
            val wave = 0.65 * sin(phase) + 0.35 * if (sin(phase * 2.0) >= 0) 1.0 else -1.0
            out[i] = (wave * env * 0.38 * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthesizeLightShot(): ShortArray {
        val count = (sampleRate * 0.09f).toInt()
        val out = ShortArray(count)
        val rng = Random(42)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = 520.0 * exp(-t * 4.5) + 120.0
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-t * 6.0f)
            val noise = (rng.nextFloat() * 2f - 1f) * 0.35f
            val sample = (sin(phase).toFloat() * 0.65f + noise) * env * 0.35f
            out[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthesizeCannon(): ShortArray {
        val count = (sampleRate * 0.22f).toInt()
        val out = ShortArray(count)
        val rng = Random(101)
        var phase = 0.0
        var lowPass = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = 190.0 * exp(-t * 5.0) + 48.0
            phase += 2.0 * PI * freq / sampleRate
            val punch = sin(phase).toFloat() * exp(-t * 5.5f)
            val rawNoise = rng.nextFloat() * 2f - 1f
            lowPass += 0.18f * (rawNoise - lowPass)
            val noiseEnv = exp(-t * 8.0f)
            val sample = (punch * 0.75f + lowPass * noiseEnv * 0.55f) * 0.55f
            out[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthesizeArtillery(): ShortArray {
        val count = (sampleRate * 0.42f).toInt()
        val out = ShortArray(count)
        val rng = Random(77)
        var phase = 0.0
        var lowPass = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = 140.0 * exp(-t * 4.2) + 34.0
            phase += 2.0 * PI * freq / sampleRate
            val thump = sin(phase).toFloat() * exp(-t * 3.6f)
            val rawNoise = rng.nextFloat() * 2f - 1f
            lowPass += 0.12f * (rawNoise - lowPass)
            val sample = (thump * 0.8f + lowPass * exp(-t * 4.5f) * 0.65f) * 0.65f
            out[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthesizeExplosion(durationSec: Float, deep: Boolean): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        val out = ShortArray(count)
        val rng = Random(if (deep) 999 else 333)
        var lp = 0f
        var phase = 0.0
        val alpha = if (deep) 0.09f else 0.2f
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val raw = rng.nextFloat() * 2f - 1f
            lp += alpha * (raw - lp)
            val subFreq = if (deep) 62.0 * exp(-t * 2.5) + 24.0 else 105.0 * exp(-t * 3.5) + 38.0
            phase += 2.0 * PI * subFreq / sampleRate
            val sub = sin(phase).toFloat() * exp(-t * 3.2f)
            val env = exp(-t * (if (deep) 2.7f else 4.2f))
            val sample = (lp * 0.78f + sub * 0.45f) * env * (if (deep) 0.72f else 0.52f)
            out[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthesizeBeep(freqStart: Float, freqEnd: Float, durationSec: Float, amp: Float): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = freqStart + (freqEnd - freqStart) * t
            phase += 2.0 * PI * freq / sampleRate
            val env = sin(PI * t).toFloat()
            val sample = sin(phase).toFloat() * env * amp
            out[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthesizeCommandAck(): ShortArray {
        val count = (sampleRate * 0.11f).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = if (t < 0.48f) 660.0 else 880.0
            phase += 2.0 * PI * freq / sampleRate
            val env = if (t < 0.45f || t > 0.52f) 1f else 0.15f
            val fade = 1f - t * 0.5f
            val sample = sin(phase).toFloat() * env * fade * 0.24f
            out[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun synthesizeBuildComplete(): ShortArray {
        val count = (sampleRate * 0.24f).toInt()
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = when {
                t < 0.33f -> 523.25
                t < 0.66f -> 659.25
                else -> 783.99
            }
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-t * 1.8f)
            val sample = sin(phase).toFloat() * env * 0.26f
            out[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }
}
