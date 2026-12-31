package com.zerotoempire.game

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

/**
 * One-use, private-file gate for the emulator. No Intent can enable it, and
 * timeout always lets startup continue if the host disconnects mid-scenario.
 */
internal object StartupSmokeGate {
    private const val TAG = "ZteStartupSmoke"

    suspend fun awaitIfArmed(context: Context): Boolean = withContext(Dispatchers.IO) {
        val gate = File(context.filesDir, "smoke-hold-loaded-save")
        if (!gate.isFile) return@withContext false
        Log.d(TAG, "OFFLINE_LOAD_HELD")
        val released = withTimeoutOrNull(20_000L) {
            while (gate.isFile) delay(50L)
            true
        } == true
        if (!released) {
            gate.delete()
            Log.w(TAG, "OFFLINE_LOAD_GATE_TIMED_OUT")
        }
        released
    }

    fun reportCompletion(background: Boolean) {
        Log.d(TAG, "OFFLINE_LOAD_COMPLETED_BACKGROUND=$background")
    }
}
