package com.zerotoempire.game

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin

/** Resource-free adaptive soundtrack synthesized at runtime. */
class AdaptiveMusicEngine(context: Context) {
    private val running = AtomicBoolean(false)
    private val foreground = AtomicBoolean(true)
    private val hasAudioFocus = AtomicBoolean(false)
    @Volatile private var intensity = 0
    @Volatile private var volume = .18f
    @Volatile private var focusVolumeMultiplier = 1f
    private var worker: Thread? = null

    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    private val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(audioAttributes)
        .setOnAudioFocusChangeListener { change ->
            when (change) {
                AudioManager.AUDIOFOCUS_GAIN -> {
                    focusVolumeMultiplier = 1f
                    hasAudioFocus.set(true)
                    if (running.get() && foreground.get()) runCatching { track.play() }
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                    // Keep rendering and playing, but make room for short system/navigation audio.
                    // This avoids flushing the stream for every notification and resumes seamlessly.
                    focusVolumeMultiplier = .25f
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                    // Preserve the short queued buffer so a temporary interruption resumes cleanly.
                    // The render loop sleeps while focus is absent, so no additional audio is queued.
                    focusVolumeMultiplier = 1f
                    hasAudioFocus.set(false)
                    runCatching { track.pause() }
                }
                AudioManager.AUDIOFOCUS_LOSS -> {
                    focusVolumeMultiplier = 1f
                    hasAudioFocus.set(false)
                    runCatching { track.pause() }
                    runCatching { track.flush() }
                }
            }
        }
        .build()

    private val sampleRate = 22_050
    private val bufferSize = AudioTrack.getMinBufferSize(
        sampleRate,
        AudioFormat.CHANNEL_OUT_STEREO,
        AudioFormat.ENCODING_PCM_16BIT
    ).coerceAtLeast(4096)

    private val track = AudioTrack.Builder()
        .setAudioAttributes(audioAttributes)
        .setAudioFormat(
            AudioFormat.Builder()
                .setSampleRate(sampleRate)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                .build()
        )
        .setBufferSizeInBytes(bufferSize * 2)
        .setTransferMode(AudioTrack.MODE_STREAM)
        .build()

    fun start() {
        if (!running.compareAndSet(false, true)) return
        foreground.set(true)
        requestAudioFocusAndPlay()
        worker = thread(name = "EmpireAdaptiveMusic", isDaemon = true) { renderLoop() }
    }

    fun resumePlayback() {
        if (!running.get()) return
        foreground.set(true)
        requestAudioFocusAndPlay()
    }

    fun pausePlayback() {
        if (!running.get()) return
        foreground.set(false)
        focusVolumeMultiplier = 1f
        hasAudioFocus.set(false)
        runCatching { track.pause() }
        runCatching { track.flush() }
        runCatching { audioManager.abandonAudioFocusRequest(focusRequest) }
    }

    fun setEmpireLevel(level: Int) { intensity = level.coerceIn(0, 10) }
    fun setVolume(value: Float) { volume = value.coerceIn(0f, .35f) }

    fun release() {
        foreground.set(false)
        focusVolumeMultiplier = 1f
        hasAudioFocus.set(false)
        running.set(false)
        runCatching { audioManager.abandonAudioFocusRequest(focusRequest) }
        worker?.join(250)
        worker = null
        runCatching { track.pause() }
        runCatching { track.flush() }
        track.release()
    }

    private fun requestAudioFocusAndPlay() {
        val granted = runCatching { audioManager.requestAudioFocus(focusRequest) }
            .getOrDefault(AudioManager.AUDIOFOCUS_REQUEST_FAILED) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        focusVolumeMultiplier = 1f
        hasAudioFocus.set(granted)
        if (granted && foreground.get()) runCatching { track.play() }
    }

    private fun renderLoop() {
        val frames = (bufferSize / 4).coerceAtLeast(512)
        val pcm = ShortArray(frames * 2)
        var sampleCursor = 0L
        while (running.get()) {
            if (!foreground.get() || !hasAudioFocus.get()) {
                try { Thread.sleep(50) } catch (_: InterruptedException) { Thread.currentThread().interrupt() }
                continue
            }
            val tier = intensity
            val root = when (tier) {
                0, 1 -> 55.0
                2, 3 -> 65.41
                4, 5 -> 73.42
                6, 7 -> 82.41
                else -> 98.0
            }
            val bpm = 68.0 + tier * 2.2
            for (frame in 0 until frames) {
                val t = sampleCursor.toDouble() / sampleRate
                val beat = (t * bpm / 60.0) % 4.0
                val pulse = if (beat % 1.0 < .12) (1.0 - (beat % 1.0) / .12) else 0.0
                val pad = sin(2 * PI * root * t) * .32 +
                    sin(2 * PI * root * 1.5 * t) * .18 +
                    sin(2 * PI * root * 2.0 * t) * .10
                val shimmer = if (tier >= 4) sin(2 * PI * root * 4.0 * t) * .06 else 0.0
                val arpPhase = ((t * bpm / 60.0) * 2.0) % 1.0
                val arpEnvelope = exp(-arpPhase * 7.0) * (1.0 - arpPhase).coerceAtLeast(0.0)
                val arp = if (tier >= 2) {
                    (sin(2 * PI * root * 3.0 * t) * .022 + sin(2 * PI * root * 4.0 * t) * .018) * arpEnvelope
                } else 0.0
                val drive = if (tier >= 7) sin(2 * PI * root * .5 * t) * pulse * .22 else pulse * .08
                val effectiveVolume = volume.toDouble() * focusVolumeMultiplier
                val ambience = ambientLayer(t, tier, root)
                val stereoMotion = sin(2 * PI * .08 * t + root * .01) * .045
                val leftSignal = pad + shimmer + arp + drive + ambience + stereoMotion
                val rightSignal = pad + shimmer + arp + drive + ambience - stereoMotion
                val left = (effectiveVolume * leftSignal * 26_000.0).coerceIn(-32767.0, 32767.0).toInt().toShort()
                val right = (effectiveVolume * rightSignal * 26_000.0).coerceIn(-32767.0, 32767.0).toInt().toShort()
                pcm[frame * 2] = left
                pcm[frame * 2 + 1] = right
                sampleCursor++
            }
            if (foreground.get() && hasAudioFocus.get()) {
                track.write(pcm, 0, pcm.size, AudioTrack.WRITE_BLOCKING)
            }
        }
    }

    /** Lit d'ambiance doux : ville, industrie, données, cosmos, transcendance. */
    private fun ambientLayer(t: Double, tier: Int, root: Double): Double {
        val wind = (valueNoise(t * .35, 1.3) - .5) * .045
        return when (tier) {
            0, 1 -> wind + distantBell(t) * .030
            2, 3 -> wind + machineHum(t, root) * .040 + machinePulse(t) * .035 + steamHiss(t) * .018
            4, 5 -> wind + dataChirp(t) * .028 + machineHum(t, root * 2.0) * .022
            6, 7, 8 -> wind + cosmicSwell(t, root) * .060 + orbitalBeacon(t) * .014
            else -> wind + cosmicSwell(t, root) * .045 + choir(t, root) * .040
        }
    }

    private fun valueNoise(t: Double, seed: Double): Double {
        val i = floor(t).toLong()
        val f = t - floor(t)
        fun hash(n: Long): Double {
            val v = sin((n * 127.1 + seed * 311.7) * 12.9898) * 43758.5453
            return v - floor(v)
        }
        val a = hash(i)
        val b = hash(i + 1)
        val u = f * f * (3.0 - 2.0 * f)
        return a + (b - a) * u
    }

    private fun distantBell(t: Double): Double {
        val p = t % 9.0
        return if (p < 1.4) sin(2 * PI * 523.25 * t) * exp(-p * 3.2) else 0.0
    }

    private fun machineHum(t: Double, root: Double): Double =
        sin(2 * PI * root * .75 * t) * .35 + sin(2 * PI * root * 1.5 * t) * .18

    private fun machinePulse(t: Double): Double {
        val p = (t * 1.25) % 1.0
        return if (p < .10) sin(2 * PI * 55.0 * t) * (1.0 - p / .10) else 0.0
    }

    private fun steamHiss(t: Double): Double =
        (valueNoise(t * 6.0, 9.7) - .5) * (.5 + .5 * sin(2 * PI * .11 * t))

    private fun dataChirp(t: Double): Double {
        val p = t % 5.0
        return if (p < .25) sin(2 * PI * (1200.0 + 600.0 * p) * t) * exp(-p * 10.0) else 0.0
    }

    private fun cosmicSwell(t: Double, root: Double): Double =
        sin(2 * PI * root * 1.5 * t + sin(t * .11)) * .30 +
            sin(2 * PI * root * 3.0 * t) * .14

    private fun orbitalBeacon(t: Double): Double =
        sin(2 * PI * 1318.5 * t) * (.5 + .5 * sin(2 * PI * .07 * t)) * .20

    private fun choir(t: Double, root: Double): Double =
        (sin(2 * PI * root * 2.0 * t) + sin(2 * PI * root * 2.5 * t) + sin(2 * PI * root * 3.0 * t)) / 3.0 * .60
}

object GameMusicBus {
    @Volatile private var engine: AdaptiveMusicEngine? = null
    @Volatile private var enabled = true

    @Synchronized
    fun attach(engine: AdaptiveMusicEngine) {
        this.engine?.release()
        this.engine = engine
        engine.start()
        if (!enabled) engine.pausePlayback()
    }

    fun resume() {
        if (enabled) engine?.resumePlayback()
    }
    fun pause() = engine?.pausePlayback() ?: Unit
    fun setEmpireLevel(level: Int) = engine?.setEmpireLevel(level) ?: Unit
    fun setVolume(volume: Float) = engine?.setVolume(volume) ?: Unit

    fun setEnabled(value: Boolean) {
        enabled = value
        val current = engine ?: return
        if (value) current.resumePlayback() else current.pausePlayback()
    }

    @Synchronized
    fun detach(expected: AdaptiveMusicEngine) {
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
