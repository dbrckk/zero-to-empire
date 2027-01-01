package com.zerotoempire.game

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class PremiumSfxCue { TAP, PURCHASE, REWARD, MILESTONE, PRESTIGE, UI, HIRE, DISCOVERY }

/**
 * Original resource-free sound design. Short WAVs are synthesized once into cache and loaded through
 * SoundPool for low-latency playback. No third-party audio files or copyrighted samples are used.
 */
class PremiumSfxEngine(context: Context) {
    private val appContext = context.applicationContext
    private val pool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        ).build()
    private val sounds = mutableMapOf<PremiumSfxCue, Int>()
    private val loaded = mutableSetOf<Int>()
    @Volatile private var tapVariant = 0

    init {
        pool.setOnLoadCompleteListener { _, sampleId, status -> if (status == 0) synchronized(loaded) { loaded += sampleId } }
        PremiumSfxCue.entries.forEach { cue ->
            val file = ensureWave(cue)
            sounds[cue] = pool.load(file.absolutePath, 1)
        }
    }

    fun play(cue: PremiumSfxCue, volume: Float = 1f) {
        val id = sounds[cue] ?: return
        if (synchronized(loaded) { id !in loaded }) return
        val v = volume.coerceIn(0f, 1f)
        val rate = when (cue) {
            PremiumSfxCue.TAP -> {
                tapVariant = (tapVariant + 1) % 3
                when (tapVariant) {
                    0 -> 1f
                    1 -> 1.035f
                    else -> 1.07f
                }
            }
            PremiumSfxCue.UI -> 1.025f
            else -> 1f
        }
        pool.play(id, v, v, 1, 0, rate)
    }

    fun release() = pool.release()

    private fun ensureWave(cue: PremiumSfxCue): File {
        val dir = File(appContext.cacheDir, "premium_sfx").apply { mkdirs() }
        val file = File(dir, "${cue.name.lowercase()}_v3.wav")
        if (file.exists() && file.length() > 128) return file
        val pcm = synthesize(cue)
        writeWave(file, pcm, 44_100)
        return file
    }

    private fun synthesize(cue: PremiumSfxCue): ShortArray {
        val sampleRate = 44_100
        val duration = when (cue) {
            PremiumSfxCue.TAP -> .08
            PremiumSfxCue.UI -> .06
            PremiumSfxCue.PURCHASE -> .20
            PremiumSfxCue.REWARD -> .36
            PremiumSfxCue.MILESTONE -> .52
            PremiumSfxCue.PRESTIGE -> .80
            PremiumSfxCue.DISCOVERY -> .68
            PremiumSfxCue.HIRE -> .42
        }
        val n = (sampleRate * duration).toInt()
        val random = Random(cue.ordinal * 7717 + 41)
        return ShortArray(n) { i ->
            val t = i.toDouble() / sampleRate
            val x = i.toDouble() / n
            val attack = (x / .025).coerceIn(0.0, 1.0)
            val decay = exp(-x * when (cue) {
                PremiumSfxCue.TAP, PremiumSfxCue.UI -> 8.5
                PremiumSfxCue.PURCHASE -> 5.8
                PremiumSfxCue.REWARD -> 4.2
                PremiumSfxCue.MILESTONE -> 3.5
                PremiumSfxCue.PRESTIGE -> 2.8
                PremiumSfxCue.DISCOVERY -> 2.6
                PremiumSfxCue.HIRE -> 5.0
            })
            val env = attack * decay
            val signal = when (cue) {
                PremiumSfxCue.TAP ->
                    bell(t, 880.0 - 220.0 * x, 22.0) * .70 + (random.nextDouble() * 2 - 1) * exp(-x * 28.0) * .06
                PremiumSfxCue.UI ->
                    bell(t, 1175.0 + 90.0 * x, 30.0) * .48
                PremiumSfxCue.PURCHASE -> {
                    bell(t, 330.0 + 420.0 * x, 12.0) * .48 +
                        bell(t, 660.0 + 520.0 * x, 14.0) * .26
                }
                PremiumSfxCue.REWARD ->
                    chord(t, x, 523.25, 659.25, 783.99, 1046.5) * .62
                PremiumSfxCue.MILESTONE ->
                    chord(t, x, 392.0, 523.25, 783.99) * .62 + bell(t, 150.0 + 240.0 * x, 6.0) * .22
                PremiumSfxCue.PRESTIGE -> {
                    val sweep = bell(t, 110.0 + 760.0 * x * x, 4.0) * .40
                    val shim = chord(t, x, 440.0, 659.25, 987.77, 1318.5) * .42
                    sweep + shim + (random.nextDouble() * 2 - 1) * .018
                }
                PremiumSfxCue.DISCOVERY -> {
                    val flash = bell(t,480.0 + 420.0 * x,5.0) * .32
                    val shimmer = if (t > .09) bell(t-.09,1250.0 + 95.0*x,5.0) * .24 else 0.0
                    flash + shimmer + (random.nextDouble()-.5) * .05 * exp(-x*16)
                }
                PremiumSfxCue.HIRE ->
                    bell(t, 329.63, 10.0) * .40 + bell(t, 493.88, 11.0) * .28 + bell(t, 659.25, 13.0) * .18
            }
            (kotlin.math.tanh(signal * 1.18) * env * 27_000.0).coerceIn(-32767.0, 32767.0).toInt().toShort()
        }
    }

    private fun bell(t: Double, frequency: Double, decay: Double): Double =
        sin(2 * PI * frequency * t) * exp(-t * decay) +
            .24 * sin(2 * PI * frequency * 2.01 * t) * exp(-t * decay * 1.7)

    private fun chord(t: Double, x: Double, vararg frequencies: Double): Double =
        frequencies.mapIndexed { index, f ->
            sin(2 * PI * (f * (1.0 + x * .018 * (index + 1))) * t)
        }.average()

    private fun writeWave(file: File, pcm: ShortArray, sampleRate: Int) {
        val dataSize = pcm.size * 2
        val buffer = ByteBuffer.allocate(44 + dataSize).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put("RIFF".toByteArray())
        buffer.putInt(36 + dataSize)
        buffer.put("WAVE".toByteArray())
        buffer.put("fmt ".toByteArray())
        buffer.putInt(16)
        buffer.putShort(1)
        buffer.putShort(1)
        buffer.putInt(sampleRate)
        buffer.putInt(sampleRate * 2)
        buffer.putShort(2)
        buffer.putShort(16)
        buffer.put("data".toByteArray())
        buffer.putInt(dataSize)
        pcm.forEach(buffer::putShort)
        file.writeBytes(buffer.array())
    }
}

object GameSfxBus {
    @Volatile private var engine: PremiumSfxEngine? = null
    @Volatile private var enabled = true
    @Volatile private var masterVolume = 1f

    @Synchronized
    fun attach(engine: PremiumSfxEngine) {
        this.engine?.release()
        this.engine = engine
    }

    fun play(cue: PremiumSfxCue, volume: Float = 1f) {
        if (!enabled) return
        engine?.play(cue, (volume * masterVolume).coerceIn(0f, 1f)) ?: Unit
    }

    fun setEnabled(value: Boolean) { enabled = value }
    fun setVolume(value: Float) { masterVolume = value.coerceIn(0f, 1f) }

    @Synchronized
    fun detach(expected: PremiumSfxEngine) {
        if (engine !== expected) return
        engine?.release()
        engine = null
    }

    @Synchronized
    fun detach() {
        engine?.release()
        engine = null
    }
}
