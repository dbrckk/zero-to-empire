package com.zerotoempire.game

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import java.util.Locale

class MainActivity : ComponentActivity() {
    private lateinit var sfxEngine: PremiumSfxEngine
    private lateinit var musicEngine: AdaptiveMusicEngine
    private var motionPolicyReceiverRegistered = false

    override fun attachBaseContext(newBase: Context) {
        val language = GameSettings.savedLanguage(newBase)
        if (language == GameSettings.LANGUAGE_FR || language == GameSettings.LANGUAGE_EN) {
            val locale = Locale.forLanguageTag(language)
            Locale.setDefault(locale)
            val configuration = Configuration(newBase.resources.configuration)
            configuration.setLocale(locale)
            super.attachBaseContext(newBase.createConfigurationContext(configuration))
        } else {
            super.attachBaseContext(newBase)
        }
    }

    private val motionPolicyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == PowerManager.ACTION_POWER_SAVE_MODE_CHANGED) {
                MotionQuality.refresh(this@MainActivity)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Dark game chrome needs light status/nav icons. The default auto style
        // follows the system theme and can paint dark icons onto #050914.
        val barScrim = Color.parseColor("#050914")
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(barScrim),
        )
        MotionQuality.refresh(this)
        GameSettings.init(applicationContext)
        registerMotionPolicyReceiver()

        sfxEngine = PremiumSfxEngine(applicationContext)
        musicEngine = AdaptiveMusicEngine(applicationContext)
        GameSfxBus.attach(sfxEngine)
        GameMusicBus.attach(musicEngine)
        setContent { GrowthRuntimeRoot() }
    }

    override fun onStart() {
        super.onStart()
        GameMusicBus.resume()
    }

    override fun onResume() {
        super.onResume()
        // Re-read animator settings after returning from Android Settings or Developer Options.
        MotionQuality.refresh(this)
    }

    override fun onStop() {
        GameMusicBus.pause()
        super.onStop()
    }

    override fun onDestroy() {
        unregisterMotionPolicyReceiver()
        GameMusicBus.detach(musicEngine)
        GameSfxBus.detach(sfxEngine)
        super.onDestroy()
    }

    private fun registerMotionPolicyReceiver() {
        if (motionPolicyReceiverRegistered) return
        val filter = IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(motionPolicyReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(motionPolicyReceiver, filter)
        }
        motionPolicyReceiverRegistered = true
    }

    private fun unregisterMotionPolicyReceiver() {
        if (!motionPolicyReceiverRegistered) return
        unregisterReceiver(motionPolicyReceiver)
        motionPolicyReceiverRegistered = false
    }
}
