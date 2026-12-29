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
import kotlin.random.Random

/**
 * Procedural PCM elemental sound engine + Android haptic feedback controller.
 * Zero external audio assets needed; runs synthesis on a background single-thread executor.
 */
class SoundAndHaptics(context: Context) {
    private val appContext = context.applicationContext
    private val executor = Executors.newSingleThreadExecutor()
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
        vibrate(22L, 90)
        if (muted) return
        val baseFreq = when (element) {
            ElementType.FIRE -> 320f
            ElementType.EARTH -> 130f
            ElementType.WATER -> 420f
            ElementType.AIR -> 660f
        }
        playToneBurst(baseFreq, baseFreq * 0.45f, 0.14f, noiseMix = 0.25f, gain = 0.30f)
    }

    fun playSweep(element: ElementType) {
        vibrate(32L, 120)
        if (muted) return
        val f0 = when (element) {
            ElementType.FIRE -> 240f
            ElementType.EARTH -> 95f
            ElementType.WATER -> 340f
            ElementType.AIR -> 540f
        }
        playToneBurst(f0, f0 * 1.9f, 0.24f, noiseMix = 0.40f, gain = 0.34f)
    }

    fun playWallRaise() {
        vibrate(55L, 150)
        if (muted) return
        playToneBurst(85f, 165f, 0.30f, noiseMix = 0.35f, gain = 0.42f)
    }

    fun playShockwave() {
        vibrate(75L, 210)
        if (muted) return
        playToneBurst(150f, 48f, 0.36f, noiseMix = 0.45f, gain = 0.48f)
    }

    fun playHit(heavy: Boolean = false) {
        vibrate(if (heavy) 65L else 38L, if (heavy) 210 else 145)
        if (muted) return
        playToneBurst(if (heavy) 160f else 220f, 65f, 0.18f, noiseMix = 0.35f, gain = 0.44f)
    }

    fun playClash() {
        vibrate(90L, 240)
        if (muted) return
        playChordBurst(floatArrayOf(260f, 390f, 520f), 0.34f, noiseMix = 0.32f, gain = 0.45f)
    }

    fun playReflect() {
        vibrate(60L, 220)
        if (muted) return
        playChordBurst(floatArrayOf(587f, 880f, 1175f), 0.28f, noiseMix = 0.08f, gain = 0.42f)
    }

    fun playDash() {
        vibrate(25L, 95)
        if (muted) return
        playToneBurst(720f, 220f, 0.14f, noiseMix = 0.65f, gain = 0.22f)
    }

    fun playFlightIgnite() {
        vibrate(45L, 140)
        if (muted) return
        playToneBurst(160f, 520f, 0.34f, noiseMix = 0.58f, gain = 0.30f)
    }

    fun playCombo() {
        vibrate(80L, 235)
        if (muted) return
        playChordBurst(floatArrayOf(330f, 495f, 660f, 880f), 0.32f, noiseMix = 0.20f, gain = 0.46f)
    }

    fun playAvatarState() {
        vibrate(140L, 255)
        if (muted) return
        playChordBurst(floatArrayOf(196f, 293.66f, 392f, 587.33f, 784f), 0.62f, noiseMix = 0.14f, gain = 0.50f)
    }

    fun playMatchEnd(won: Boolean) {
        vibrate(if (won) 120L else 95L, if (won) 200 else 160)
        if (muted) return
        val freqs = if (won) floatArrayOf(392f, 493.88f, 587.33f, 784f) else floatArrayOf(261.6f, 233f, 196f)
        playChordBurst(freqs, 0.55f, noiseMix = 0.03f, gain = 0.38f)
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

    private fun playToneBurst(
        startFreq: Float,
        endFreq: Float,
        durationSec: Float,
        noiseMix: Float,
        gain: Float,
    ) {
        executor.execute {
            try {
                val samples = (sampleRate * durationSec).toInt().coerceAtLeast(1)
                val pcm = ShortArray(samples)
                var phase = 0.0
                for (i in 0 until samples) {
                    val t = i.toFloat() / samples
                    val env = exp(-t * 5.2f) * (1f - exp(-t * 45f))
                    val freq = startFreq + (endFreq - startFreq) * t
                    phase += (2.0 * PI * freq) / sampleRate
                    val tone = sin(phase).toFloat()
                    val noise = (Random.nextFloat() * 2f - 1f)
                    val value = (tone * (1f - noiseMix) + noise * noiseMix) * env * gain
                    pcm[i] = (value.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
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
        gain: Float,
    ) {
        executor.execute {
            try {
                val samples = (sampleRate * durationSec).toInt().coerceAtLeast(1)
                val pcm = ShortArray(samples)
                val phases = DoubleArray(freqs.size)
                val invCount = 1f / freqs.size.coerceAtLeast(1)
                for (i in 0 until samples) {
                    val t = i.toFloat() / samples
                    val env = exp(-t * 3.8f) * (1f - exp(-t * 50f))
                    var sum = 0f
                    for (k in freqs.indices) {
                        phases[k] += (2.0 * PI * freqs[k]) / sampleRate
                        sum += sin(phases[k]).toFloat()
                    }
                    val noise = (Random.nextFloat() * 2f - 1f)
                    val value = ((sum * invCount) * (1f - noiseMix) + noise * noiseMix) * env * gain
                    pcm[i] = (value.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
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
