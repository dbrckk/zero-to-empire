package com.zerotoempire.game

import kotlin.math.floor
import kotlin.math.ln

enum class BuyMode(val fixedCount: Int?) {
    X1(1), X10(10), X25(25), MILESTONE(null), MAX(null)
}

data class BulkQuote(val count: Int, val totalCost: Double) {
    val valid: Boolean get() = count > 0 && totalCost.isFinite() && totalCost >= 0.0
}

object BulkPurchase {
    private const val GROWTH = 1.15
    private const val MAX_SAFE_LEVELS = 1_000_000

    fun cost(business: Business, count: Int): Double =
        EconomyMath.geometricCost(business.baseCost, business.level, count)

    fun affordableCount(business: Business, cash: Double): Int {
        val available = EconomyMath.finite(cash)
        val first = business.nextCost
        if (available < first) return 0
        if (first >= EconomyMath.MAX_VALUE) return 1

        val inside = 1.0 + available * (GROWTH - 1.0) / first
        if (!inside.isFinite()) return MAX_SAFE_LEVELS
        return floor(ln(inside) / ln(GROWTH)).toInt().coerceIn(1, MAX_SAFE_LEVELS)
    }

    fun levelsToNextMilestone(business: Business): Int {
        val next = GameEconomy.nextMilestoneLevel(business.level) ?: Int.MAX_VALUE
        return (next.toLong() - business.level.toLong()).coerceAtLeast(1L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }

    fun quote(business: Business, cash: Double, mode: BuyMode): BulkQuote {
        val available = EconomyMath.finite(cash)
        val requested = when (mode) {
            BuyMode.MILESTONE -> business.nextMilestone?.minus(business.level) ?: 0
            BuyMode.MAX -> {
                val estimate = affordableCount(business, available)
                // At the exact price of a pack, the logarithm can round just below
                // an integer. Verify the next level against the same geometric cost.
                if (estimate in 1 until MAX_SAFE_LEVELS && estimate < Int.MAX_VALUE - business.level &&
                    business.nextCost < EconomyMath.MAX_VALUE && cost(business, estimate + 1) <= available
                ) estimate + 1 else estimate
            }
            else -> mode.fixedCount ?: 1
        }.coerceAtMost(Int.MAX_VALUE - business.level)
        if (requested <= 0) return BulkQuote(0, 0.0)

        val total = cost(business, requested)
        if (total > 0 && total <= available) return BulkQuote(requested, total)
        if (mode == BuyMode.MILESTONE) return BulkQuote(0, total)

        // The logarithmic estimate can overshoot near floating-point boundaries.
        // Correct it with a bounded binary search instead of decrementing potentially
        // hundreds of thousands of levels one by one.
        var low = 0
        var high = requested
        while (low < high) {
            val mid = low + (high - low + 1) / 2
            if (cost(business, mid) <= available) low = mid else high = mid - 1
        }
        return BulkQuote(low, cost(business, low))
    }

    fun crossedMilestones(fromLevel: Int, toLevel: Int): List<Int> =
        if (toLevel <= fromLevel) emptyList()
        else GameEconomy.milestoneLevelsUpTo(toLevel).filter { it > fromLevel }
}
