package com.zerotoempire.game

/**
 * Shared compact money formatter used by every world-scene surface.
 * Delegates to [EmpireNumberFormat] so all screens share one suffix scale (up to Dc),
 * one decimal policy and one locale (US) instead of diverging per file.
 */
internal val moneyV2: (Double) -> String = { value -> EmpireNumberFormat.compact(value) }
