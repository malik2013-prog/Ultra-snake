package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Self-contained procedural PCM audio synthesizer built on Android AudioTrack.
 * Generates organic wood/stone ticks, pentatonic combo plucks, crystalline chimes,
 * wall-shatter noise bursts, portal whooshes, impact thuds, and a gentle ambient bed.
 */
class ProceduralAudioEngine {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    var sfxMuted: Boolean = false

    @Volatile
    var ambientMuted: Boolean = false
        set(value) {
            field = value
            if (value) stopAmbient()
        }

    private var ambientJob: Job? = null
    private var ambientTrack: AudioTrack? = null
    private val pentatonicSemitones = intArrayOf(0, 2, 4, 7, 9, 12, 14, 16, 19, 21)

    // Pre-synthesized zero-allocation short SFX PCM buffers
    private val bufTurn: ShortArray by lazy { synthTurnClick() }
    private val bufGold: ShortArray by lazy { synthGoldChime() }
    private val bufCrusher: ShortArray by lazy { synthCrusherNut() }
    private val bufPhase: ShortArray by lazy { synthPhaseShimmer() }
    private val bufRot: ShortArray by lazy { synthRotCrunch() }
    private val bufWallBreak: ShortArray by lazy { synthWallBreak() }
    private val bufPortal: ShortArray by lazy { synthPortalWhoosh() }
    private val bufDash: ShortArray by lazy { synthDashBurst() }
    private val bufFever: ShortArray by lazy { synthFeverChord() }
    private val bufHit: ShortArray by lazy { synthImpactHit() }
    private val bufUiTap: ShortArray by lazy { synthUiTap() }
    private val bufBoomerang: ShortArray by lazy { synthBoomerangFlip() }
    private val bufMagnet: ShortArray by lazy { synthMagnetHum() }
    private val bufFreeze: ShortArray by lazy { synthFreezeGlass() }
    private val bufShieldPickup: ShortArray by lazy { synthShieldBell() }
    private val bufShieldBreak: ShortArray by lazy { synthShieldShatter() }
    private val bufNearMiss: ShortArray by lazy { synthNearMissZip() }
    private val bufFrenzy: ShortArray by lazy { synthFrenzyFanfare() }
    private val bufOrbSmash: ShortArray by lazy { synthOrbSmash() }
    private val bufOuroboros: ShortArray by lazy { synthOuroborosChime() }

    fun playTurn() = playPcm(bufTurn, volume = 0.28f)
    fun playEatGold() = playPcm(bufGold, volume = 0.55f)
    fun playEatCrusher() = playPcm(bufCrusher, volume = 0.6f)
    fun playEatPhase() = playPcm(bufPhase, volume = 0.52f)
    fun playEatRot() = playPcm(bufRot, volume = 0.55f)
    fun playEatMagnet() = playPcm(bufMagnet, volume = 0.52f)
    fun playEatFreeze() = playPcm(bufFreeze, volume = 0.56f)
    fun playEatShield() = playPcm(bufShieldPickup, volume = 0.56f)
    fun playShieldBreak() = playPcm(bufShieldBreak, volume = 0.72f)
    fun playNearMiss() = playPcm(bufNearMiss, volume = 0.42f)
    fun playEatFrenzy() = playPcm(bufFrenzy, volume = 0.6f)
    fun playOrbSmash() = playPcm(bufOrbSmash, volume = 0.68f)
    fun playOuroboros() = playPcm(bufOuroboros, volume = 0.66f)
    fun playWallBreak() = playPcm(bufWallBreak, volume = 0.62f)
    fun playPortal() = playPcm(bufPortal, volume = 0.5f)
    fun playDash() = playPcm(bufDash, volume = 0.45f)
    fun playFeverStart() = playPcm(bufFever, volume = 0.58f)
    fun playHit() = playPcm(bufHit, volume = 0.72f)
    fun playUiTap() = playPcm(bufUiTap, volume = 0.35f)
    fun playBoomerangFlip() = playPcm(bufBoomerang, volume = 0.5f)

    fun playEatNormal(combo: Int) {
        if (sfxMuted) return
        val idx = (combo - 1).coerceIn(0, pentatonicSemitones.lastIndex)
        val semi = pentatonicSemitones[idx]
        val baseFreq = 329.63 * Math.pow(2.0, semi / 12.0) // E4 ascending pentatonic
        scope.launch {
            val pcm = synthPluck(baseFreq, durationSec = 0.17)
            playPcmSync(pcm, volume = 0.52f)
        }
    }

    fun startAmbient() {
        if (ambientMuted || ambientJob?.isActive == true) return
        ambientJob = scope.launch {
            val chunkSamples = sampleRate / 2
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(chunkSamples * 2)

            val track = try {
                AudioTrack.Builder()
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
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Throwable) {
                return@launch
            }

            ambientTrack = track
            val chunk = ShortArray(chunkSamples)
            var t = 0.0
            val dt = 1.0 / sampleRate
            try {
                track.setVolume(0.11f)
                track.play()
                while (isActive && !ambientMuted) {
                    for (i in 0 until chunkSamples) {
                        val lfo = 0.65 + 0.35 * sin(2.0 * PI * 0.08 * t)
                        val drone = sin(2.0 * PI * 110.0 * t) * 0.35 + // A2
                            sin(2.0 * PI * 164.81 * t) * 0.25 + // E3
                            sin(2.0 * PI * 220.5 * t) * 0.16 * lfo // Soft detuned A3
                        val breath = sin(2.0 * PI * 329.63 * t) * 0.08 *
                            (0.5 + 0.5 * sin(2.0 * PI * 0.045 * t + 1.1))
                        chunk[i] = ((drone + breath) * 7000.0).toInt().coerceIn(-32767, 32767).toShort()
                        t += dt
                    }
                    track.write(chunk, 0, chunk.size)
                }
            } catch (_: Throwable) {
                // Safe ignore on headless/stopped audio devices
            } finally {
                runCatching {
                    track.stop()
                    track.release()
                }
                if (ambientTrack === track) ambientTrack = null
            }
        }
    }

    fun stopAmbient() {
        ambientJob?.cancel()
        ambientJob = null
        runCatching {
            ambientTrack?.pause()
            ambientTrack?.flush()
            ambientTrack?.release()
        }
        ambientTrack = null
    }

    fun release() {
        stopAmbient()
        scope.cancel()
    }

    private fun playPcm(pcm: ShortArray, volume: Float) {
        if (sfxMuted) return
        scope.launch {
            playPcmSync(pcm, volume)
        }
    }

    private fun playPcmSync(pcm: ShortArray, volume: Float) {
        if (sfxMuted) return
        try {
            val bytes = pcm.size * 2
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
                .setBufferSizeInBytes(bytes)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(pcm, 0, pcm.size)
            track.setVolume(volume.coerceIn(0f, 1f))
            track.play()
            val sleepMs = ((pcm.size * 1000L) / sampleRate) + 35L
            Thread.sleep(sleepMs)
            track.stop()
            track.release()
        } catch (_: Throwable) {
            // Gracefully no-op in headless/test environments without audio sink
        }
    }

    private fun synthTurnClick(): ShortArray {
        val n = (sampleRate * 0.045).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 95.0)
            val freq = 240.0 + 380.0 * exp(-t * 70.0)
            out[i] = (sin(2.0 * PI * freq * t) * env * 14000.0).toInt().toShort()
        }
        return out
    }

    private fun synthUiTap(): ShortArray {
        val n = (sampleRate * 0.065).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 58.0)
            val s = sin(2.0 * PI * 520.0 * t) * 0.7 + sin(2.0 * PI * 780.0 * t) * 0.3
            out[i] = (s * env * 15000.0).toInt().toShort()
        }
        return out
    }

    private fun synthPluck(freq: Double, durationSec: Double): ShortArray {
        val n = (sampleRate * durationSec).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / sampleRate
            val attack = (t / 0.006).coerceAtMost(1.0)
            val env = attack * exp(-t * 16.0)
            val s = sin(2.0 * PI * freq * t) * 0.68 +
                sin(2.0 * PI * freq * 2.0 * t) * 0.22 * exp(-t * 25.0) +
                sin(2.0 * PI * (freq * 1.005) * t) * 0.1
            out[i] = (s * env * 22000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthGoldChime(): ShortArray {
        val n = (sampleRate * 0.42).toInt()
        val out = ShortArray(n)
        val freqs = doubleArrayOf(587.33, 739.99, 880.0, 1174.66) // D major shimmer
        for (i in 0 until n) {
            val t = i.toDouble() / sampleRate
            var sum = 0.0
            for (k in freqs.indices) {
                val start = k * 0.055
                if (t >= start) {
                    val lt = t - start
                    sum += sin(2.0 * PI * freqs[k] * lt) * exp(-lt * 10.0) * 0.32
                }
            }
            out[i] = (sum * 22000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthCrusherNut(): ShortArray {
        val n = (sampleRate * 0.26).toInt()
        val out = ShortArray(n)
        val rng = Random(7)
        for (i in 0 until n) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 15.0)
            val sub = sin(2.0 * PI * (165.0 - 95.0 * (t / 0.26)) * t) * 0.65
            val ring = sin(2.0 * PI * 412.0 * t) * 0.22 * exp(-t * 22.0)
            val crunch = (rng.nextDouble() * 2.0 - 1.0) * 0.28 * exp(-t * 32.0)
            out[i] = ((sub + ring + crunch) * env * 24000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthPhaseShimmer(): ShortArray {
        val n = (sampleRate * 0.36).toInt()
        val out = ShortArray(n)
        var phase = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / sampleRate
            val p = t / 0.36
            val freq = 380.0 + 740.0 * p + sin(2.0 * PI * 18.0 * t) * 45.0
            phase += 2.0 * PI * freq / sampleRate
            val env = sin(PI * p) * exp(-t * 3.0)
            out[i] = (sin(phase) * env * 20000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthRotCrunch(): ShortArray {
        val n = (sampleRate * 0.22).toInt()
        val out = ShortArray(n)
        val rng = Random(19)
        for (i in 0 until n) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 16.0)
            val buzz = sin(2.0 * PI * 145.0 * t) * sin(2.0 * PI * 27.0 * t) * 0.55
            val noise = (rng.nextDouble() * 2.0 - 1.0) * 0.45 * exp(-t * 22.0)
            out[i] = ((buzz + noise) * env * 22000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthWallBreak(): ShortArray {
        val n = (sampleRate * 0.28).toInt()
        val out = ShortArray(n)
        val rng = Random(31)
        var lp = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 13.0)
            val white = rng.nextDouble() * 2.0 - 1.0
            lp = lp * 0.65 + white * 0.35
            val thud = sin(2.0 * PI * (120.0 * exp(-t * 8.0)) * t) * 0.6
            out[i] = ((lp * 0.65 + thud) * env * 27000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthPortalWhoosh(): ShortArray {
        val n = (sampleRate * 0.30).toInt()
        val out = ShortArray(n)
        var phase = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / sampleRate
            val p = t / 0.30
            val arch = sin(PI * p)
            val freq = 220.0 + 620.0 * arch
            phase += 2.0 * PI * freq / sampleRate
            val s = sin(phase) * 0.6 + sin(phase * 1.5) * 0.28
            out[i] = (s * arch * 20000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthDashBurst(): ShortArray {
        val n = (sampleRate * 0.16).toInt()
        val out = ShortArray(n)
        val rng = Random(13)
        var lp = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / sampleRate
            val p = t / 0.16
            val env = sin(PI * p).coerceAtLeast(0.0) * exp(-t * 9.0)
            lp = lp * 0.72 + (rng.nextDouble() * 2.0 - 1.0) * 0.28
            val punch = sin(2.0 * PI * (180.0 - 110.0 * p) * t) * 0.45
            out[i] = ((lp * 0.75 + punch) * env * 22000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthFeverChord(): ShortArray {
        val n = (sampleRate * 0.55).toInt()
        val out = ShortArray(n)
        val chord = doubleArrayOf(329.63, 415.30, 493.88, 659.25, 739.99) // E major 9
        for (i in 0 until n) {
            val t = i.toDouble() / sampleRate
            val env = (t / 0.03).coerceAtMost(1.0) * exp(-t * 4.5)
            var sum = 0.0
            for (f in chord) {
                sum += sin(2.0 * PI * f * t) * 0.22
            }
            out[i] = (sum * env * 22000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthImpactHit(): ShortArray {
        val n = (sampleRate * 0.34).toInt()
        val out = ShortArray(n)
        val rng = Random(42)
        for (i in 0 until n) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 10.5)
            val freq = 150.0 * exp(-t * 9.0) + 38.0
            val boom = sin(2.0 * PI * freq * t) * 0.78
            val crack = (rng.nextDouble() * 2.0 - 1.0) * 0.4 * exp(-t * 28.0)
            out[i] = ((boom + crack) * env * 29000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthBoomerangFlip(): ShortArray {
        val n = (sampleRate * 0.22).toInt()
        val out = ShortArray(n)
        var phase = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / sampleRate
            val p = t / 0.22
            val freq = 520.0 - 240.0 * p + 180.0 * sin(PI * p)
            phase += 2.0 * PI * freq / sampleRate
            val env = sin(PI * p)
            out[i] = (sin(phase) * env * 19000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthMagnetHum(): ShortArray {
        val n = (sampleRate * 0.30).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / sampleRate
            val p = t / 0.30
            val env = sin(PI * p) * exp(-t * 2.5)
            val s = sin(2.0 * PI * 220.0 * t) * 0.45 +
                sin(2.0 * PI * 330.0 * t) * 0.35 * (0.5 + 0.5 * sin(2.0 * PI * 24.0 * t)) +
                sin(2.0 * PI * 660.0 * t) * 0.2
            out[i] = (s * env * 21000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthFreezeGlass(): ShortArray {
        val n = (sampleRate * 0.42).toInt()
        val out = ShortArray(n)
        val notes = doubleArrayOf(1046.5, 1318.5, 1568.0)
        for (i in 0 until n) {
            val t = i.toDouble() / sampleRate
            var s = 0.0
            for (k in notes.indices) {
                val start = k * 0.04
                if (t >= start) {
                    val lt = t - start
                    s += sin(2.0 * PI * notes[k] * lt) * exp(-lt * 11.0) * 0.34
                }
            }
            out[i] = (s * 22000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthShieldBell(): ShortArray {
        val n = (sampleRate * 0.38).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / sampleRate
            val env = (t / 0.01).coerceAtMost(1.0) * exp(-t * 6.2)
            val s = sin(2.0 * PI * 440.0 * t) * 0.5 +
                sin(2.0 * PI * 880.0 * t) * 0.28 +
                sin(2.0 * PI * 1318.5 * t) * 0.22
            out[i] = (s * env * 21000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthShieldShatter(): ShortArray {
        val n = (sampleRate * 0.36).toInt()
        val out = ShortArray(n)
        val rng = Random(91)
        for (i in 0 until n) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 9.5)
            val bell = sin(2.0 * PI * (620.0 - 380.0 * (t / 0.36)) * t) * 0.5
            val hiss = (rng.nextDouble() * 2.0 - 1.0) * 0.45 * exp(-t * 16.0)
            out[i] = ((bell + hiss) * env * 26000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthNearMissZip(): ShortArray {
        val n = (sampleRate * 0.11).toInt()
        val out = ShortArray(n)
        var phase = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / sampleRate
            val p = t / 0.11
            phase += 2.0 * PI * (720.0 + 680.0 * p) / sampleRate
            val env = sin(PI * p) * 0.8
            out[i] = (sin(phase) * env * 18000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthFrenzyFanfare(): ShortArray {
        val n = (sampleRate * 0.48).toInt()
        val out = ShortArray(n)
        val freqs = doubleArrayOf(523.25, 659.25, 783.99, 1046.5, 1318.5)
        for (i in 0 until n) {
            val t = i.toDouble() / sampleRate
            var s = 0.0
            for (k in freqs.indices) {
                val st = k * 0.045
                if (t >= st) {
                    val lt = t - st
                    s += sin(2.0 * PI * freqs[k] * lt) * exp(-lt * 8.5) * 0.25
                }
            }
            out[i] = (s * 24000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthOrbSmash(): ShortArray {
        val n = (sampleRate * 0.34).toInt()
        val out = ShortArray(n)
        val rng = Random(57)
        for (i in 0 until n) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 11.0)
            val impact = sin(2.0 * PI * (190.0 * exp(-t * 6.0)) * t) * 0.65
            val sparkle = sin(2.0 * PI * 987.77 * t) * exp(-t * 14.0) * 0.28
            val noise = (rng.nextDouble() * 2.0 - 1.0) * 0.35 * exp(-t * 24.0)
            out[i] = ((impact + sparkle + noise) * env * 27000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthOuroborosChime(): ShortArray {
        val n = (sampleRate * 0.85).toInt()
        val out = ShortArray(n)
        // Symmetrical cyclic fifths evoking endless Ouroboros resonance
        val tones = doubleArrayOf(220.0, 329.63, 440.0, 554.37, 659.25, 880.0)
        for (i in 0 until n) {
            val t = i.toDouble() / sampleRate
            val p = t / 0.85
            val swell = sin(PI * p) * exp(-t * 1.4)
            var sum = 0.0
            for (k in tones.indices) {
                val wobble = 1.0 + 0.004 * sin(2.0 * PI * (2.5 + k * 0.4) * t)
                sum += sin(2.0 * PI * tones[k] * wobble * t) * (0.24 - k * 0.02)
            }
            out[i] = (sum * swell * 26000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }
}
