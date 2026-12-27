package com.zerotoempire.game

/**
 * Central deterministic economy rules.
 * Keep balance formulas here so gameplay and offline progress use the same model.
 */
object GameEconomy {
    private val baseMilestoneLevels = intArrayOf(10, 25, 50, 100, 250, 500, 1000)
    private val lateMilestoneBase = baseMilestoneLevels.last()

    private fun baseMilestonesReached(level: Int): Int {
        val found = baseMilestoneLevels.binarySearch(level)
        return if (found >= 0) found + 1 else -found - 1
    }

    /** Each authored milestone doubles production; beyond 1000 the levels themselves double. */
    fun milestoneMultiplier(level: Int): Double {
        if (level < baseMilestoneLevels.first()) return 1.0
        val exponent = if (level < lateMilestoneBase * 2) {
            baseMilestonesReached(level)
        } else {
            // floor(log2(level / 1000)) counts the late doublings with integer arithmetic.
            val lateSteps = Int.SIZE_BITS - 1 - Integer.numberOfLeadingZeros(level / lateMilestoneBase)
            baseMilestoneLevels.size + lateSteps
        }
        return Math.scalb(1.0, exponent)
    }

    /** Single source of truth for the next rewarding level. */
    fun nextMilestoneLevel(level: Int): Int? {
        val authored = baseMilestoneLevels.getOrNull(baseMilestonesReached(level))
        if (authored != null) return authored
        val currentLateTier = Integer.highestOneBit(level / lateMilestoneBase)
        val next = currentLateTier.toLong() * 2L * lateMilestoneBase
        return if (next <= Int.MAX_VALUE.toLong()) next.toInt() else null
    }

    /** Every milestone level at or below [level], ascending. */
    fun milestoneLevelsUpTo(level: Int): List<Int> = buildList {
        val authoredCount = baseMilestonesReached(level)
        for (index in 0 until authoredCount) add(baseMilestoneLevels[index])
        var threshold = 2L * lateMilestoneBase
        while (threshold <= level.toLong()) {
            add(threshold.toInt())
            threshold *= 2L
        }
    }
}
