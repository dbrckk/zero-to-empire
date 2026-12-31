package com.zerotoempire.game

import java.time.DayOfWeek
import java.time.LocalDate

data class LiveEvent(
    val id: String,
    val name: String,
    val description: String,
    val incomeMultiplier: Double,
    val icon: String
)

object LiveOps {
    private val friday = LiveEvent("friday_rush", "Friday Rush", "Global profits are doubled today.", 2.0, "⚡")
    private val saturday = LiveEvent("golden_saturday", "Golden Saturday", "Build your empire with +50% production.", 1.5, "✨")
    private val sunday = LiveEvent("legacy_sunday", "Legacy Sunday", "Prestige runs generate faster progress.", 1.35, "👑")

    fun currentEvent(date: LocalDate = LocalDate.now()): LiveEvent? = when (date.dayOfWeek) {
        DayOfWeek.FRIDAY -> friday
        DayOfWeek.SATURDAY -> saturday
        DayOfWeek.SUNDAY -> sunday
        else -> null
    }
}
