package com.zerotoempire.game

internal data class CityExpansionProgress(
    val remainingThisRun: Double,
    val fractionThisRun: Float,
    val previousBest: Double?,
    val secondsAtPermanentRate: Double?,
)

/** Old high-water marks preserve access, but cannot be added to a new run's production. */
internal fun cityExpansionProgress(
    threshold: Double,
    runCapital: Double,
    eraCapital: Double,
    permanentRate: Double,
): CityExpansionProgress? {
    if (!threshold.isFinite() || threshold <= 0.0 || !eraCapital.isFinite() || eraCapital >= threshold) return null
    val earned = if (runCapital.isFinite()) runCapital.coerceIn(0.0, threshold) else return null
    val remaining = threshold - earned
    val seconds = if (permanentRate > 0.0 && permanentRate.isFinite()) {
        (remaining / permanentRate).takeIf { it.isFinite() && it > 0.0 }
    } else null
    return CityExpansionProgress(
        remainingThisRun = remaining,
        fractionThisRun = (earned / threshold).toFloat(),
        previousBest = eraCapital.takeIf { it > earned },
        secondsAtPermanentRate = seconds,
    )
}
