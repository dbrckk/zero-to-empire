package com.zerotoempire.game

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class GameSettingsState(
    val musicEnabled: Boolean = true,
    val sfxEnabled: Boolean = true,
    val sfxVolume: Float = 0.85f,
    val hapticsEnabled: Boolean = true,
    val reduceMotion: Boolean = false,
    val autoInvestEnabled: Boolean = true,
    val musicVolume: Float = 0.55f,
    val language: String = "system"
)

/** Small persisted presentation-preferences store (audio, haptics, language). */
object GameSettings {
    const val LANGUAGE_SYSTEM = "system"
    const val LANGUAGE_EN = "en"
    const val LANGUAGE_FR = "fr"
    private const val PREFS = "zero_empire_settings"

    @Volatile private var prefs: SharedPreferences? = null
    private val _state = MutableStateFlow(GameSettingsState())
    val state: StateFlow<GameSettingsState> = _state.asStateFlow()

    fun init(context: Context) {
        val appContext = context.applicationContext
        if (prefs != null) {
            applyAudio(_state.value)
            MotionQuality.setUserReducedMotion(_state.value.reduceMotion)
            return
        }
        val p = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        val loaded = GameSettingsState(
            musicEnabled = p.getBoolean("music_enabled", true),
            sfxEnabled = p.getBoolean("sfx_enabled", true),
            sfxVolume = p.getFloat("sfx_volume", 0.85f).coerceIn(0f, 1f),
            hapticsEnabled = p.getBoolean("haptics_enabled", true),
            reduceMotion = p.getBoolean("reduce_motion", false),
            autoInvestEnabled = p.getBoolean("auto_invest_enabled", true),
            musicVolume = p.getFloat("music_volume", 0.55f).coerceIn(0f, 1f),
            language = p.getString("language", LANGUAGE_SYSTEM) ?: LANGUAGE_SYSTEM
        )
        _state.value = loaded
        applyAudio(loaded)
        MotionQuality.setUserReducedMotion(loaded.reduceMotion)
    }

    fun setMusicEnabled(enabled: Boolean) = update { it.copy(musicEnabled = enabled) }
    fun setSfxEnabled(enabled: Boolean) = update { it.copy(sfxEnabled = enabled) }
    fun setHapticsEnabled(enabled: Boolean) = update { it.copy(hapticsEnabled = enabled) }
    fun setReduceMotion(enabled: Boolean) = update { it.copy(reduceMotion = enabled) }
    fun setAutoInvestEnabled(enabled: Boolean) = update { it.copy(autoInvestEnabled = enabled) }
    fun setMusicVolume(volume: Float) = update { it.copy(musicVolume = volume.coerceIn(0f, 1f)) }
    fun setSfxVolume(volume: Float) = update { it.copy(sfxVolume = volume.coerceIn(0f, 1f)) }

    fun setLanguage(language: String) {
        val normalized = when (language) {
            LANGUAGE_FR, LANGUAGE_EN -> language
            else -> LANGUAGE_SYSTEM
        }
        update { it.copy(language = normalized) }
    }

    /** Reads the selected language without needing [init] (safe from attachBaseContext). */
    fun savedLanguage(context: Context): String =
        prefs?.getString("language", LANGUAGE_SYSTEM)
            ?: context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString("language", LANGUAGE_SYSTEM)
            ?: LANGUAGE_SYSTEM

    private fun update(transform: (GameSettingsState) -> GameSettingsState) {
        val next = transform(_state.value)
        _state.value = next
        prefs?.edit()
            ?.putBoolean("music_enabled", next.musicEnabled)
            ?.putBoolean("sfx_enabled", next.sfxEnabled)
            ?.putFloat("sfx_volume", next.sfxVolume)
            ?.putBoolean("haptics_enabled", next.hapticsEnabled)
            ?.putBoolean("reduce_motion", next.reduceMotion)
            ?.putBoolean("auto_invest_enabled", next.autoInvestEnabled)
            ?.putFloat("music_volume", next.musicVolume)
            ?.putString("language", next.language)
            ?.apply()
        applyAudio(next)
        MotionQuality.setUserReducedMotion(next.reduceMotion)
    }

    private fun applyAudio(settings: GameSettingsState) {
        GameMusicBus.setEnabled(settings.musicEnabled)
        GameMusicBus.setVolume(settings.musicVolume * 0.35f)
        GameSfxBus.setEnabled(settings.sfxEnabled)
        GameSfxBus.setVolume(settings.sfxVolume)
    }
}
