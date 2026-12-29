package com.example.game

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Upgraded procedural PCM elemental SFX + haptics engine (pure combat SFX, zero background music).
 * Synthesizes distinct layered Fire crackle, Earth seismic crunch, Water splash chime,
 * Air whistling gale, reaction slams, and taiko-like Avatar State gong strikes off the UI thread.
 */
class SoundAndHaptics(context: Context) {
    private val appContext = context.applicationContext
    private val executor = Executors.newFixedThreadPool(2)
    private val sampleRate = 22050

    @Volatile
    var muted: Boolean = false

    private val vibrator: Vibrator? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            appContext.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    } catch (_: Exception) {
        null
    }

    fun playCast(element: ElementType) {
        vibrate(24L, 105)
        if (muted) return
        when (element) {
            ElementType.FIRE -> playElementalLayer(
                startFreq = 390f, endFreq = 120f, subFreq = 95f,
                durationSec = 0.18f, noiseMix = 0.42f, crackle = 0.35f, shimmer = 0f, gain = 0.44f
            )
            ElementType.EARTH -> playElementalLayer(
                startFreq = 150f, endFreq = 52f, subFreq = 62f,
                durationSec = 0.22f, noiseMix = 0.50f, crackle = 0.25f, shimmer = 0f, gain = 0.52f
            )
            ElementType.WATER -> playElementalLayer(
                startFreq = 520f, endFreq = 260f, subFreq = 180f,
                durationSec = 0.20f, noiseMix = 0.32f, crackle = 0f, shimmer = 0.45f, gain = 0.40f
            )
            ElementType.AIR -> playElementalLayer(
                startFreq = 980f, endFreq = 340f, subFreq = 0f,
                durationSec = 0.17f, noiseMix = 0.62f, crackle = 0f, shimmer = 0.22f, gain = 0.34f
            )
        }
    }

    fun playSweep(element: ElementType) {
        vibrate(38L, 145)
        if (muted) return
        when (element) {
            ElementType.FIRE -> playElementalLayer(
                startFreq = 190f, endFreq = 540f, subFreq = 88f,
                durationSec = 0.28f, noiseMix = 0.52f, crackle = 0.48f, shimmer = 0.12f, gain = 0.50f
            )
            ElementType.EARTH -> playElementalLayer(
                startFreq = 75f, endFreq = 165f, subFreq = 54f,
                durationSec = 0.32f, noiseMix = 0.58f, crackle = 0.32f, shimmer = 0f, gain = 0.56f
            )
            ElementType.WATER -> playElementalLayer(
                startFreq = 280f, endFreq = 760f, subFreq = 140f,
                durationSec = 0.28f, noiseMix = 0.42f, crackle = 0f, shimmer = 0.55f, gain = 0.45f
            )
            ElementType.AIR -> playElementalLayer(
                startFreq = 460f, endFreq = 1280f, subFreq = 0f,
                durationSec = 0.26f, noiseMix = 0.68f, crackle = 0f, shimmer = 0.30f, gain = 0.42f
            )
        }
    }

    fun playWallRaise() {
        vibrate(68L, 185)
        if (muted) return
        playElementalLayer(
            startFreq = 68f, endFreq = 185f, subFreq = 48f,
            durationSec = 0.36f, noiseMix = 0.46f, crackle = 0.22f, shimmer = 0.15f, gain = 0.58f
        )
    }

    fun playShockwave() {
        vibrate(90L, 235)
        if (muted) return
        playElementalLayer(
            startFreq = 175f, endFreq = 38f, subFreq = 44f,
            durationSec = 0.44f, noiseMix = 0.52f, crackle = 0.30f, shimmer = 0.10f, gain = 0.65f
        )
    }

    fun playHit(heavy: Boolean = false) {
        vibrate(if (heavy) 72L else 42L, if (heavy) 225 else 160)
        if (muted) return
        playElementalLayer(
            startFreq = if (heavy) 210f else 260f,
            endFreq = if (heavy) 48f else 72f,
            subFreq = if (heavy) 52f else 78f,
            durationSec = if (heavy) 0.25f else 0.17f,
            noiseMix = if (heavy) 0.48f else 0.36f,
            crackle = if (heavy) 0.32f else 0.12f,
            shimmer = 0f,
            gain = if (heavy) 0.62f else 0.48f,
        )
    }

    fun playClash() {
        vibrate(105L, 250)
        if (muted) return
        playChordBurst(
            freqs = floatArrayOf(110f, 220f, 330f, 660f, 990f),
            durationSec = 0.42f,
            noiseMix = 0.38f,
            subPunch = 0.55f,
            gain = 0.62f,
        )
    }

    fun playReflect() {
        vibrate(68L, 230)
        if (muted) return
        playChordBurst(
            freqs = floatArrayOf(587.33f, 880f, 1174.66f, 1760f),
            durationSec = 0.32f,
            noiseMix = 0.08f,
            subPunch = 0.18f,
            gain = 0.52f,
        )
    }

    fun playDash() {
        vibrate(28L, 110)
        if (muted) return
        playElementalLayer(
            startFreq = 860f, endFreq = 210f, subFreq = 0f,
            durationSec = 0.16f, noiseMix = 0.72f, crackle = 0f, shimmer = 0f, gain = 0.30f
        )
    }

    fun playFlightIgnite() {
        vibrate(55L, 165)
        if (muted) return
        playElementalLayer(
            startFreq = 140f, endFreq = 620f, subFreq = 65f,
            durationSec = 0.38f, noiseMix = 0.60f, crackle = 0.25f, shimmer = 0.15f, gain = 0.46f
        )
    }

    fun playCombo() {
        vibrate(95L, 250)
        if (muted) return
        // Crisp elemental reaction slash + taiko sub-impact!
        playChordBurst(
            freqs = floatArrayOf(98f, 293.66f, 440f, 659.25f, 880f),
            durationSec = 0.46f,
            noiseMix = 0.28f,
            subPunch = 0.62f,
            gain = 0.64f,
        )
    }

    fun playReaction(reaction: ElementReaction) {
        vibrate(115L, 255)
        if (muted) return
        val freqs = when (reaction) {
            ElementReaction.STEAM -> floatArrayOf(120f, 520f, 780f, 1320f)
            ElementReaction.MAGMA -> floatArrayOf(65f, 130f, 195f, 390f)
            ElementReaction.SHATTER -> floatArrayOf(180f, 740f, 1109f, 1661f)
            ElementReaction.INFERNO -> floatArrayOf(82f, 246f, 392f, 622f)
            ElementReaction.TEMPEST -> floatArrayOf(110f, 440f, 659f, 987f)
            ElementReaction.DUSTDEVIL -> floatArrayOf(73f, 220f, 329f, 587f)
        }
        playChordBurst(
            freqs = freqs,
            durationSec = 0.50f,
            noiseMix = if (reaction == ElementReaction.STEAM || reaction == ElementReaction.TEMPEST) 0.44f else 0.30f,
            subPunch = 0.68f,
            gain = 0.66f,
        )
    }

    fun playAvatarState() {
        vibrate(160L, 255)
        if (muted) return
        // Massive deep taiko gong strike + pentatonic anime power chord!
        playChordBurst(
            freqs = floatArrayOf(73.42f, 146.83f, 220f, 293.66f, 329.63f, 440f, 587.33f),
            durationSec = 0.78f,
            noiseMix = 0.16f,
            subPunch = 0.85f,
            gain = 0.68f,
        )
    }

    fun playUltimate(element: ElementType) {
        vibrate(140L, 255)
        if (muted) return
        when (element) {
            ElementType.FIRE -> {
                // Roaring flame dragon sweep + deep taiko ember punch
                playElementalLayer(
                    startFreq = 160f, endFreq = 480f, subFreq = 62f,
                    durationSec = 0.72f, noiseMix = 0.56f, crackle = 0.55f, shimmer = 0.14f, gain = 0.66f
                )
                playChordBurst(floatArrayOf(82.4f, 164.8f, 329.6f), 0.55f, 0.25f, 0.78f, 0.52f)
            }
            ElementType.WATER -> {
                // Surging tidal dragon crash + crystalline wave chime
                playElementalLayer(
                    startFreq = 320f, endFreq = 180f, subFreq = 78f,
                    durationSec = 0.68f, noiseMix = 0.58f, crackle = 0f, shimmer = 0.58f, gain = 0.60f
                )
                playChordBurst(floatArrayOf(146.8f, 293.6f, 587.3f, 880f), 0.50f, 0.18f, 0.60f, 0.48f)
            }
            ElementType.EARTH -> {
                // Seismic meteor descent & shattering rock bass boom
                playElementalLayer(
                    startFreq = 140f, endFreq = 36f, subFreq = 40f,
                    durationSec = 0.74f, noiseMix = 0.54f, crackle = 0.45f, shimmer = 0f, gain = 0.72f
                )
                playChordBurst(floatArrayOf(55f, 110f, 165f), 0.62f, 0.34f, 0.90f, 0.56f)
            }
            ElementType.AIR -> {
                // Howling cyclone vortex slash
                playElementalLayer(
                    startFreq = 260f, endFreq = 1320f, subFreq = 0f,
                    durationSec = 0.68f, noiseMix = 0.74f, crackle = 0f, shimmer = 0.42f, gain = 0.56f
                )
                playChordBurst(floatArrayOf(220f, 440f, 659.2f, 987.8f), 0.48f, 0.28f, 0.35f, 0.44f)
            }
        }
    }

    fun playPropBreak(kind: PropKind) {
        vibrate(52L, 190)
        if (muted) return
        when (kind) {
            PropKind.URN -> playElementalLayer(
                startFreq = 680f, endFreq = 140f, subFreq = 90f,
                durationSec = 0.24f, noiseMix = 0.56f, crackle = 0.52f, shimmer = 0.32f, gain = 0.52f
            )
            PropKind.BRAZIER -> playElementalLayer(
                startFreq = 310f, endFreq = 85f, subFreq = 68f,
                durationSec = 0.30f, noiseMix = 0.52f, crackle = 0.48f, shimmer = 0.24f, gain = 0.56f
            )
            PropKind.LANTERN -> playElementalLayer(
                startFreq = 220f, endFreq = 58f, subFreq = 54f,
                durationSec = 0.28f, noiseMix = 0.58f, crackle = 0.36f, shimmer = 0.08f, gain = 0.56f
            )
        }
    }

    fun playMatchEnd(won: Boolean) {
        vibrate(if (won) 130L else 100L, if (won) 215 else 170)
        if (muted) return
        val freqs = if (won) {
            floatArrayOf(196f, 293.66f, 392f, 493.88f, 587.33f, 784f)
        } else {
            floatArrayOf(130.8f, 196f, 233.1f, 261.6f)
        }
        playChordBurst(freqs, 0.68f, noiseMix = 0.05f, subPunch = 0.40f, gain = 0.50f)
    }

    private fun vibrate(ms: Long, amplitude: Int) {
        val v = vibrator ?: return
        try {
            if (!v.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(ms, amplitude.coerceIn(1, 255)))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(ms)
            }
        } catch (_: Exception) {
            // Safe fallback if haptic permission/service unavailable
        }
    }

    private fun playElementalLayer(
        startFreq: Float,
        endFreq: Float,
        subFreq: Float,
        durationSec: Float,
        noiseMix: Float,
        crackle: Float,
        shimmer: Float,
        gain: Float,
    ) {
        executor.execute {
            try {
                val samples = (sampleRate * durationSec).toInt().coerceAtLeast(1)
                val pcm = ShortArray(samples)
                var phase = 0.0
                var subPhase = 0.0
                var shimPhase = 0.0
                var lpNoise = 0f
                for (i in 0 until samples) {
                    val t = i.toFloat() / samples
                    val env = exp(-t * 4.6f) * (1f - exp(-t * 60f))
                    val freq = startFreq + (endFreq - startFreq) * t
                    phase += (2.0 * PI * freq) / sampleRate
                    val tone = sin(phase).toFloat()

                    var sub = 0f
                    if (subFreq > 0f) {
                        val sFreq = subFreq * (1f - t * 0.35f)
                        subPhase += (2.0 * PI * sFreq) / sampleRate
                        sub = sin(subPhase).toFloat() * exp(-t * 6.5f) * 0.55f
                    }

                    var shim = 0f
                    if (shimmer > 0f) {
                        shimPhase += (2.0 * PI * (freq * 2.51f + sin(t * 28f) * 45f)) / sampleRate
                        shim = sin(shimPhase).toFloat() * shimmer * exp(-t * 5.5f)
                    }

                    val rawNoise = Random.nextFloat() * 2f - 1f
                    // Mild low-pass smoothing so wind/water sound lush instead of harsh static
                    lpNoise = lpNoise * 0.62f + rawNoise * 0.38f
                    val crack = if (crackle > 0f && Random.nextFloat() < 0.012f) rawNoise * crackle * 1.9f else 0f

                    val mix = (tone * (1f - noiseMix) + lpNoise * noiseMix + sub + shim + crack) * env * gain
                    val sat = tanh(mix.toDouble()).toFloat()
                    pcm[i] = (sat.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
                }
                writePcm(pcm)
            } catch (_: Exception) {
                // Ignore transient audio track failure
            }
        }
    }

    private fun playChordBurst(
        freqs: FloatArray,
        durationSec: Float,
        noiseMix: Float,
        subPunch: Float,
        gain: Float,
    ) {
        executor.execute {
            try {
                val samples = (sampleRate * durationSec).toInt().coerceAtLeast(1)
                val pcm = ShortArray(samples)
                val phases = DoubleArray(freqs.size)
                var subPhase = 0.0
                val invCount = 1f / freqs.size.coerceAtLeast(1)
                var lpNoise = 0f
                for (i in 0 until samples) {
                    val t = i.toFloat() / samples
                    val env = exp(-t * 3.4f) * (1f - exp(-t * 72f))
                    var sum = 0f
                    for (k in freqs.indices) {
                        phases[k] += (2.0 * PI * freqs[k]) / sampleRate
                        sum += sin(phases[k]).toFloat()
                    }
                    // Taiko/gong transient sub-punch at strike onset
                    val subFreq = 115f * exp(-t * 5.5f) + 42f
                    subPhase += (2.0 * PI * subFreq) / sampleRate
                    val punch = sin(subPhase).toFloat() * exp(-t * 9.5f) * subPunch

                    val rawNoise = Random.nextFloat() * 2f - 1f
                    lpNoise = lpNoise * 0.55f + rawNoise * 0.45f
                    val mix = ((sum * invCount) * (1f - noiseMix) + lpNoise * noiseMix + punch) * env * gain
                    val sat = tanh(mix.toDouble()).toFloat()
                    pcm[i] = (sat.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
                }
                writePcm(pcm)
            } catch (_: Exception) {
                // Ignore transient audio track failure
            }
        }
    }

    private fun writePcm(pcm: ShortArray) {
        val byteSize = pcm.size * 2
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
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(byteSize)
            .build()
        track.write(pcm, 0, pcm.size)
        track.play()
        val sleepMs = ((pcm.size * 1000L) / sampleRate) + 40L
        Thread.sleep(sleepMs)
        track.stop()
        track.release()
    }

    fun release() {
        executor.shutdownNow()
    }
}
