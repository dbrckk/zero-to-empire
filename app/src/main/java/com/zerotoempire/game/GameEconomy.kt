package com.zerotoempire.game

/**
 * Central deterministic economy rules.
 * Keep balance formulas here so gameplay, offline progress and tests use the same model.
 */
object GameEconomy {
    /** Authored milestones, ascending. Beyond 1000, each doubling multiplies production again. */
    private val baseMilestones = listOf(
        10 to 2.0,
        25 to 4.0,
        50 to 8.0,
        100 to 16.0,
        250 to 32.0,
        500 to 64.0,
        1000 to 128.0
    )

    fun milestoneMultiplier(level: Int): Double {
        if (level < 10) return 1.0
        var multiplier = 1.0
        for ((requiredLevel, value) in baseMilestones) {
            if (level >= requiredLevel) multiplier = value
        }
        if (level < 2000) return multiplier
        var threshold = 2000
        while (threshold <= level) {
            multiplier *= 2.0
            if (threshold > Int.MAX_VALUE / 2) break
            threshold *= 2
        }
        return EconomyMath.finite(multiplier)
    }

    /**
     * Single source of truth for the next rewarding level. Used by the business model,
     * bulk-purchase "next milestone" quoting and UI gauges so none of them can drift.
     */
    fun isOneBuyFromMilestone(level: Int): Boolean {
        val next = nextMilestoneLevel(level) ?: return false
        return next == level + 1
    }

    fun nextMilestoneLevel(level: Int): Int? {
        if (level < 0) return 10
        baseMilestones.firstOrNull { it.first > level }?.let { return it.first }
        var threshold = 2000L
        while (threshold <= level.toLong()) {
            threshold *= 2L
            if (threshold > Int.MAX_VALUE.toLong()) return null
        }
        return threshold.toInt()
    }

    /** Every milestone level at or below [level], ascending. */
    fun milestoneLevelsUpTo(level: Int): List<Int> {
        val result = baseMilestones.map { it.first }.filter { it <= level }.toMutableList()
        var threshold = 2000L
        while (threshold <= level.toLong() && threshold <= Int.MAX_VALUE.toLong()) {
            result += threshold.toInt()
            threshold *= 2L
        }
        return result
    }
}
