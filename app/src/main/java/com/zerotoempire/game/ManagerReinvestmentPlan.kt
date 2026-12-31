package com.zerotoempire.game

internal data class AutoInvestCandidate(val index: Int, val nextCost: Double)

/** Static plan shared by the purchase loop and the network's explanations. */
internal class ManagerReinvestmentPlan private constructor(
    val businesses: List<Business>,
    val hiredIds: Set<Int>,
    val reservedFor: Business?,
    val reserve: Double,
    val cheapestCost: Double,
    val candidates: List<AutoInvestCandidate>,
    val nextManualMilestone: AutoInvestCandidate?,
    val waitingOpenings: Int,
) {
    fun canStart(cash: Double): Boolean {
        if (candidates.isEmpty()) return false
        val budget = cash - reserve
        return budget >= cheapestCost && budget - cheapestCost >= cheapestCost
    }

    /** Can an automatic upgrade compete with saving towards this exact target? */
    fun competesWith(target: Double): Boolean {
        if (candidates.isEmpty() || !target.isFinite() || target <= 0.0) return false
        if (target <= reserve) return false
        // Every purchase leaves at least its own price of extra capital. Use
        // a strict comparison so the floating-point equality stays conservative.
        return target - reserve >= cheapestCost
    }

    /** Advisory only: actual affordability is decided exactly by [canStart]. */
    fun missingForFirstUpgrade(cash: Double): Double? {
        if (candidates.isEmpty() || canStart(cash)) return null
        val target = reserve + cheapestCost + cheapestCost
        if (!target.isFinite() || target > EconomyMath.MAX_VALUE) return null
        return (target - cash).takeIf { it > 0.0 }
    }

    companion object {
        fun create(businesses: List<Business>, hiredIds: Set<Int>): ManagerReinvestmentPlan {
            var reservedFor: Business? = null
            var reserve: Double? = null
            var cheapest = Double.POSITIVE_INFINITY
            var nextManualMilestone: AutoInvestCandidate? = null
            var openings = 0
            val candidates = buildList {
                businesses.forEachIndexed { index, business ->
                    if (business.level == 0) {
                        val openingCost = business.nextCost
                        if (openingCost < (reserve ?: Double.POSITIVE_INFINITY)) reservedFor = business
                        reserve = reserve?.let { minOf(it, openingCost) } ?: openingCost
                        if (business.id in hiredIds) openings++
                        return@forEachIndexed
                    }
                    if (business.id !in hiredIds || business.level < 0 || business.level >= Int.MAX_VALUE) return@forEachIndexed
                    val cost = business.nextCost
                    if (!cost.isFinite() || cost <= 0.0) return@forEachIndexed
                    if (business.nextMilestone == business.level + 1) {
                        if (cost < (nextManualMilestone?.nextCost ?: Double.POSITIVE_INFINITY)) {
                            nextManualMilestone = AutoInvestCandidate(index, cost)
                        }
                        return@forEachIndexed
                    }
                    cheapest = minOf(cheapest, cost)
                    add(AutoInvestCandidate(index, cost))
                }
            }
            return ManagerReinvestmentPlan(businesses, hiredIds, reservedFor, reserve ?: 0.0, cheapest, candidates, nextManualMilestone, openings)
        }
    }
}
