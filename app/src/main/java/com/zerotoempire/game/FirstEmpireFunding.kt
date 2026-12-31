package com.zerotoempire.game

import kotlin.math.ceil

internal data class FirstEmpireFunding(
    val tapCount: Int? = null,
    val seconds: Int? = null,
    val minutes: Int? = null,
    val earnsInForeground: Boolean = false,
)

/** Use short tap guidance first; longer forecasts use only permanent foreground income. */
internal fun firstEmpireFunding(shortfall: Double, tapValue: Double, permanentRate: Double): FirstEmpireFunding {
    if (!shortfall.isFinite() || shortfall <= 0.0) return FirstEmpireFunding()
    val earns = permanentRate.isFinite() && permanentRate > 0.0
    if (tapValue.isFinite() && tapValue > 0.0) {
        val taps = ceil(shortfall / tapValue).coerceAtLeast(1.0)
        if (taps <= (if (earns) 12.0 else 99.0)) {
            return FirstEmpireFunding(tapCount = taps.toInt(), earnsInForeground = earns)
        }
    }
    if (!earns) return FirstEmpireFunding()
    val wait = shortfall / permanentRate
    return when {
        wait <= 60.0 -> FirstEmpireFunding(seconds = (ceil(wait / 5.0).toInt().coerceAtLeast(1)) * 5, earnsInForeground = true)
        wait <= 99.0 * 60.0 -> FirstEmpireFunding(minutes = ceil(wait / 60.0).toInt(), earnsInForeground = true)
        else -> FirstEmpireFunding(earnsInForeground = true)
    }
}
