package com.example.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import com.example.game.model.SurfaceType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Low-latency real-time streaming PCM Audio Mixer.
 * Uses ONE persistent AudioTrack (eliminating Android's AudioTrack exhaustion bug
 * that silenced audio after ~15 seconds) to mix footsteps, doors, curtains,
 * secret passages, countdown ticks, catch stings, victory fanfares, and
 * lush ambient music smoothly on Android phones, tablets, and Windows PCs.
 */
class SoundEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sampleRate = 22050
    private val bufferFrames = 1024

    private class ActiveSound(
        val samples: FloatArray,
        val gain: Float,
        var pos: Int = 0,
        val loop: Boolean = false,
    )

    private val activeSounds = CopyOnWriteArrayList<ActiveSound>()
    private var mixerJob: Job? = null
    private var musicEnabled = false
    private var musicChordIdx = 0
    private var musicSamplesUntilNext = 0

    @Volatile var sfxVolume: Float = 0.85f
    @Volatile var musicVolume: Float = 0.35f
    @Volatile var speakerMuted: Boolean = false

    private val chords = listOf(
        doubleArrayOf(196.0, 246.94, 293.66, 392.0), // Gmaj
        doubleArrayOf(164.81, 196.0, 246.94, 329.63), // Em
        doubleArrayOf(130.81, 164.81, 196.0, 261.63), // Cmaj
        doubleArrayOf(146.83, 185.0, 220.0, 293.66),  // Dmaj
    )

    init {
        startMixerIfNeeded()
    }

    @Synchronized
    private fun startMixerIfNeeded() {
        if (mixerJob?.isActive == true) return
        mixerJob = scope.launch {
            var track: AudioTrack? = null
            try {
                val minBytes = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                ).coerceAtLeast(bufferFrames * 4)

                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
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
                    .setBufferSizeInBytes(minBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                track.play()
                val mixFloat = FloatArray(bufferFrames)
                val outPcm = ShortArray(bufferFrames)

                while (isActive) {
                    mixFloat.fill(0f)

                    // Smooth ambient music chord scheduler
                    if (musicEnabled && !speakerMuted && musicVolume > 0.02f) {
                        musicSamplesUntilNext -= bufferFrames
                        if (musicSamplesUntilNext <= 0) {
                            val chord = chords[musicChordIdx % chords.size]
                            musicChordIdx++
                            enqueue(synthPad(chord, 2.8), musicVolume * 0.14f)
                            musicSamplesUntilNext = (sampleRate * 2.55).toInt()
                        }
                    }

                    if (!speakerMuted && activeSounds.isNotEmpty()) {
                        val toRemove = ArrayList<ActiveSound>()
                        for (snd in activeSounds) {
                            val len = snd.samples.size
                            var i = 0
                            while (i < bufferFrames) {
                                if (snd.pos >= len) {
                                    if (snd.loop) snd.pos = 0 else break
                                }
                                mixFloat[i] += snd.samples[snd.pos] * snd.gain
                                snd.pos++
                                i++
                            }
                            if (!snd.loop && snd.pos >= len) {
                                toRemove.add(snd)
                            }
                        }
                        if (toRemove.isNotEmpty()) {
                            activeSounds.removeAll(toRemove.toSet())
                        }
                    }

                    // Soft tanh-like limiter so stacked sounds never clip or distort
                    for (i in 0 until bufferFrames) {
                        val v = mixFloat[i]
                        val limited = when {
                            v > 0.9f -> 0.9f + (v - 0.9f) * 0.15f
                            v < -0.9f -> -0.9f + (v + 0.9f) * 0.15f
                            else -> v
                        }.coerceIn(-0.99f, 0.99f)
                        outPcm[i] = (limited * 32767f).toInt().toShort()
                    }
                    track.write(outPcm, 0, bufferFrames)
                }
            } catch (e: Exception) {
                Log.w("SoundEngine", "Audio mixer unavailable: ${e.message}")
            } finally {
                try {
                    track?.stop()
                    track?.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun enqueue(samples: FloatArray, gain: Float) {
        if (speakerMuted || gain <= 0.004f) return
        if (activeSounds.size > 16) {
            activeSounds.removeAt(0)
        }
        startMixerIfNeeded()
        activeSounds.add(ActiveSound(samples, gain.coerceIn(0f, 1.2f)))
    }

    fun playTestChime() {
        val prevMute = speakerMuted
        speakerMuted = false
        val vol = sfxVolume.coerceAtLeast(0.75f)
        enqueue(synthTone(523.25, 0.18, 9.0), 0.55f * vol)
        enqueue(synthDelayedTone(659.25, 0.12, 0.22, 8.0), 0.55f * vol)
        enqueue(synthDelayedTone(783.99, 0.24, 0.36, 5.5), 0.60f * vol)
        speakerMuted = prevMute
    }

    fun playFootstep(surface: SurfaceType, running: Boolean, gainScale: Float = 1f) {
        val gain = (if (running) 0.52f else 0.32f) * sfxVolume * gainScale
        if (gain < 0.02f) return
        val jitter = 0.92 + Random.nextDouble() * 0.16
        val samples = when (surface) {
            SurfaceType.WOOD -> synthKnock(155.0 * jitter, 0.075, 42.0, noiseMix = 0.28f)
            SurfaceType.TILE -> synthKnock(340.0 * jitter, 0.055, 65.0, noiseMix = 0.36f)
            SurfaceType.GRASS -> synthNoiseBurst(0.095, 0.58f, lowPass = 0.24f)
            SurfaceType.STONE -> synthKnock(260.0 * jitter, 0.065, 55.0, noiseMix = 0.42f)
            SurfaceType.CARPET -> synthKnock(96.0 * jitter, 0.09, 34.0, noiseMix = 0.20f)
            SurfaceType.WATER -> synthNoiseBurst(0.12, 0.52f, lowPass = 0.42f)
        }
        enqueue(samples, gain)
    }

    fun playJump() {
        if (sfxVolume <= 0.01f) return
        enqueue(synthSweep(170.0, 420.0, 0.14), 0.36f * sfxVolume)
    }

    fun playLand(surface: SurfaceType) {
        playFootstep(surface, running = true, gainScale = 1.35f)
    }

    fun playWardrobeDoor(opening: Boolean) {
        if (sfxVolume <= 0.01f) return
        val s = if (opening) synthCreak(220.0, 145.0, 0.26) else synthKnock(118.0, 0.12, 26.0, 0.24f)
        enqueue(s, 0.50f * sfxVolume)
    }

    fun playCurtainRustle(gainScale: Float = 1f) {
        val g = 0.42f * sfxVolume * gainScale
        if (g < 0.02f) return
        enqueue(synthNoiseBurst(0.24, 0.65f, lowPass = 0.20f), g)
    }

    fun playSecretPassage() {
        if (sfxVolume <= 0.01f) return
        enqueue(synthSweep(105.0, 56.0, 0.48), 0.58f * sfxVolume)
    }

    fun playRoundStartHorn() {
        if (sfxVolume <= 0.01f) return
        enqueue(synthTone(293.66, 0.55, 3.8), 0.48f * sfxVolume)
        enqueue(synthDelayedTone(440.0, 0.14, 0.65, 3.2), 0.52f * sfxVolume)
    }

    fun playCountdownTick(urgent: Boolean) {
        if (sfxVolume <= 0.01f) return
        val freq = if (urgent) 960.0 else 660.0
        enqueue(synthTone(freq, 0.08, decay = 26.0), (if (urgent) 0.48f else 0.34f) * sfxVolume)
    }

    fun playCatchSting() {
        if (sfxVolume <= 0.01f) return
        enqueue(synthTone(523.25, 0.16, 9.0), 0.58f * sfxVolume)
        enqueue(synthDelayedTone(392.0, 0.09, 0.32, 6.0), 0.62f * sfxVolume)
    }

    fun playVictoryFanfare() {
        if (sfxVolume <= 0.01f) return
        enqueue(synthTone(523.25, 0.24, 7.0), 0.48f * sfxVolume)
        enqueue(synthDelayedTone(659.25, 0.12, 0.24, 7.0), 0.48f * sfxVolume)
        enqueue(synthDelayedTone(783.99, 0.24, 0.26, 6.5), 0.50f * sfxVolume)
        enqueue(synthDelayedTone(1046.50, 0.36, 0.52, 4.2), 0.56f * sfxVolume)
    }

    fun playUiClick() {
        if (sfxVolume <= 0.01f) return
        enqueue(synthTone(740.0, 0.045, 42.0), 0.22f * sfxVolume)
    }

    fun startAmbientMusic() {
        musicEnabled = true
        musicSamplesUntilNext = 0
        startMixerIfNeeded()
    }

    fun stopAmbientMusic() {
        musicEnabled = false
    }

    private fun synthKnock(freq: Double, duration: Double, decay: Double, noiseMix: Float): FloatArray {
        val count = (sampleRate * duration).toInt()
        val out = FloatArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * decay).toFloat()
            val tone = sin(2.0 * PI * freq * t).toFloat()
            val noise = (Random.nextFloat() * 2f - 1f) * noiseMix
            out[i] = (tone * (1f - noiseMix) + noise) * env
        }
        return out
    }

    private fun synthNoiseBurst(duration: Double, amp: Float, lowPass: Float): FloatArray {
        val count = (sampleRate * duration).toInt()
        val out = FloatArray(count)
        var prev = 0f
        for (i in 0 until count) {
            val env = sin(PI * (i.toDouble() / count)).toFloat()
            val n = Random.nextFloat() * 2f - 1f
            prev += lowPass * (n - prev)
            out[i] = prev * amp * env
        }
        return out
    }

    private fun synthSweep(f0: Double, f1: Double, duration: Double): FloatArray {
        val count = (sampleRate * duration).toInt()
        val out = FloatArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val u = i.toDouble() / count
            val f = f0 + (f1 - f0) * u
            phase += 2.0 * PI * f / sampleRate
            val env = sin(PI * u).toFloat()
            out[i] = sin(phase).toFloat() * env
        }
        return out
    }

    private fun synthCreak(f0: Double, f1: Double, duration: Double): FloatArray {
        val count = (sampleRate * duration).toInt()
        val out = FloatArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val u = i.toDouble() / count
            val vib = sin(u * 26.0) * 18.0
            val f = f0 + (f1 - f0) * u + vib
            phase += 2.0 * PI * f / sampleRate
            val env = sin(PI * u).toFloat()
            out[i] = (sin(phase) * 0.65 + sin(phase * 2.0) * 0.25).toFloat() * env
        }
        return out
    }

    private fun synthTone(freq: Double, duration: Double, decay: Double): FloatArray {
        val count = (sampleRate * duration).toInt()
        val out = FloatArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * decay).toFloat()
            out[i] = (sin(2.0 * PI * freq * t) * 0.8 + sin(4.0 * PI * freq * t) * 0.2).toFloat() * env
        }
        return out
    }

    private fun synthDelayedTone(freq: Double, delaySec: Double, duration: Double, decay: Double): FloatArray {
        val delayCount = (sampleRate * delaySec).toInt()
        val durCount = (sampleRate * duration).toInt()
        val out = FloatArray(delayCount + durCount)
        for (i in 0 until durCount) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * decay).toFloat()
            out[delayCount + i] = (sin(2.0 * PI * freq * t) * 0.8 + sin(4.0 * PI * freq * t) * 0.2).toFloat() * env
        }
        return out
    }

    private fun synthPad(freqs: DoubleArray, duration: Double): FloatArray {
        val count = (sampleRate * duration).toInt()
        val out = FloatArray(count)
        val inv = 1.0 / freqs.size.coerceAtLeast(1)
        for (i in 0 until count) {
            val u = i.toDouble() / count
            val t = i.toDouble() / sampleRate
            val env = sin(PI * u).toFloat()
            var sum = 0.0
            for (f in freqs) sum += sin(2.0 * PI * f * t)
            out[i] = (sum * inv).toFloat() * env
        }
        return out
    }

    fun release() {
        musicEnabled = false
        activeSounds.clear()
        mixerJob?.cancel()
        mixerJob = null
    }
}
