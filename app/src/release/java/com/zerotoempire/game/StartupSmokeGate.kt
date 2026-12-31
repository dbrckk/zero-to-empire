package com.zerotoempire.game

import android.content.Context

/** Release has no wait, file access, or diagnostic event. */
@Suppress("UNUSED_PARAMETER")
internal object StartupSmokeGate {
    suspend fun awaitIfArmed(context: Context): Boolean = false

    fun reportCompletion(background: Boolean) = Unit
}
