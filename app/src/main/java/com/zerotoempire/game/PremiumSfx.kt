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

enum class PremiumSfxCue { TAP, PURCHASE, REWARD, MILESTONE, PRESTIGE, UI, HIRE }

/**
 * Original resource-free sound design. Short WAVs are synthesized once into cache and loaded through
 * SoundPool for low-latency playback. No third-party audio files or copyrighted samples are used.
 */
private const val SFX_STREAM_LIMIT = 6

class PremiumSfxEngine(context: Context) {
    private val appContext = context.applicationContext
    private val pool = SoundPool.Builder()
        .setMaxStreams(SFX_STREAM_LIMIT)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        ).build()
    private val sounds = mutableMapOf<PremiumSfxCue, Int>()
    private val loaded = mutableSetOf<Int>()
    private data class Stream(val id: Int, val gain: Float)
    private val streams = ArrayDeque<Stream>(SFX_STREAM_LIMIT)
    private var previewId = 0
    private var tapVariant = 0

    init {
        pool.setOnLoadCompleteListener { _, sampleId, status -> if (status == 0) synchronized(loaded) { loaded += sampleId } }
        PremiumSfxCue.entries.forEach { cue ->
            val file = ensureWave(cue)
            sounds[cue] = pool.load(file.absolutePath, 1)
        }
    }

    internal fun play(cue: PremiumSfxCue, gain: Float, master: Float, preview: Boolean = false): Boolean {
        if (preview) stopPreview()
        val id = sounds[cue] ?: return false
        if (synchronized(loaded) { id !in loaded }) return false
        val v = (gain * master).coerceIn(0f, 1f)
        if (v <= 0f) return false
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
        // Evict the oldest tracked stream explicitly before reusing its slot.
        // Completed stream IDs are safe to stop; no hidden stream can outlive mute.
        if (streams.size == SFX_STREAM_LIMIT) {
            val oldest = streams.removeFirst()
            pool.stop(oldest.id)
            if (oldest.id == previewId) previewId = 0
        }
        val stream = pool.play(id, v, v, 1, 0, rate)
        if (stream == 0) return false
        streams.addLast(Stream(stream, gain))
        if (preview) previewId = stream
        return true
    }

    internal fun setMasterVolume(volume: Float) {
        if (volume <= 0f) {
            stopAll()
        } else {
            streams.forEach { stream ->
                val gain = (stream.gain * volume).coerceIn(0f, 1f)
                pool.setVolume(stream.id, gain, gain)
            }
        }
    }

    internal fun stopPreview() {
        if (previewId == 0) return
        pool.stop(previewId)
        streams.removeAll { it.id == previewId }
        previewId = 0
    }

    internal fun stopAll() {
        streams.forEach { pool.stop(it.id) }
        streams.clear()
        previewId = 0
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
    private var engine: PremiumSfxEngine? = null
    private var enabled = true
    private var foreground = false
    private var masterVolume = 1f

    @Synchronized
    fun attach(engine: PremiumSfxEngine) {
        this.engine?.release()
        this.engine = engine
        foreground = false
    }

    @Synchronized
    fun play(cue: PremiumSfxCue, volume: Float = 1f) {
        if (!enabled || !foreground) return
        engine?.play(cue, volume.coerceIn(0f, 1f), masterVolume)
    }

    @Synchronized
    fun preview(): Boolean =
        enabled && foreground &&
            engine?.play(PremiumSfxCue.HIRE, .95f, masterVolume, preview = true) == true

    @Synchronized
    fun stopPreview() { engine?.stopPreview() }

    @Synchronized
    fun setForeground(expected: PremiumSfxEngine, value: Boolean) {
        if (engine !== expected) return
        foreground = value
        if (!value) expected.stopAll()
    }

    @Synchronized
    fun setEnabled(value: Boolean) {
        if (enabled == value) return
        enabled = value
        if (!value) engine?.stopAll()
    }

    @Synchronized
    fun setVolume(value: Float) {
        val volume = value.coerceIn(0f, 1f)
        if (masterVolume == volume) return
        masterVolume = volume
        engine?.setMasterVolume(volume)
    }

    @Synchronized
    fun detach(expected: PremiumSfxEngine) {
        if (engine !== expected) return
        expected.release()
        engine = null
        foreground = false
    }
}
