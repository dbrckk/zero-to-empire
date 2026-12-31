package com.zerotoempire.game

/** Presentation only. No changes to the business economy or the save format. */
internal fun districtTier(level: Int, managed: Boolean): Int = when {
    level <= 0 -> 0
    managed -> 3
    level >= 10 -> 2
    else -> 1
}

internal fun districtTrafficBudget(occupied: Int, managed: Boolean): Int =
    if (occupied <= 0) 0 else (1 + (occupied - 1) / 2 + if (managed) 1 else 0).coerceAtMost(5)

internal enum class DistrictArchitecture { STREET, INDUSTRIAL, TOWER, ORBITAL }

internal fun districtArchitecture(era: Int): DistrictArchitecture = when (era) {
    in 0..1 -> DistrictArchitecture.STREET
    2 -> DistrictArchitecture.INDUSTRIAL
    3 -> DistrictArchitecture.TOWER
    else -> DistrictArchitecture.ORBITAL
}
