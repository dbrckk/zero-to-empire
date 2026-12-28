package com.zerotoempire.game

internal data class CityInvestmentQuote(
    val business: Business,
    val count: Int,
    val cost: Double,
    val canBuy: Boolean,
)

/** Static quote inputs do not change when a wallet-only tick arrives. */
internal class CityInvestmentPlan private constructor(
    private val business: Business,
    private val mode: BuyMode,
    private val firstCost: Double,
    private val plannedCount: Int,
    private val plannedCost: Double,
) {
    fun quote(cash: Double, budget: Double): CityInvestmentQuote? {
        // A milestone never executes partially. Fixed-size quotes can also skip
        // the general solver when the full bundle is affordable.
        if (mode != BuyMode.MAX && plannedCost <= budget && plannedCost in 0.0..cash) {
            return CityInvestmentQuote(business, plannedCount, plannedCost, true)
        }
        if (mode != BuyMode.MILESTONE && budget >= firstCost) {
            val executable = BulkPurchase.quote(business, cash, mode)
            if (executable.valid && executable.totalCost <= cash) {
                return CityInvestmentQuote(business, executable.count, executable.totalCost, true)
            }
        }
        return if (plannedCost.isFinite() && plannedCost > 0) {
            CityInvestmentQuote(business, plannedCount, plannedCost, false)
        } else null
    }

    companion object {
        fun create(business: Business, mode: BuyMode): CityInvestmentPlan? {
            val remaining = Int.MAX_VALUE - business.level
            if (remaining <= 0) return null
            val wanted = when (mode) {
                BuyMode.MILESTONE -> BulkPurchase.levelsToNextMilestone(business)
                BuyMode.MAX -> 1
                else -> mode.fixedCount ?: 1
            }.coerceAtMost(remaining)
            val first = business.nextCost
            return CityInvestmentPlan(business, mode, first, wanted, if (wanted == 1) first else BulkPurchase.cost(business, wanted))
        }
    }
}

/** Preserve catalog order for equal prices and prefer an affordable quote to a saving target. */
internal fun chooseCityInvestment(plans: List<CityInvestmentPlan>, cash: Double): CityInvestmentQuote? {
    val budget = EconomyMath.finite(cash)
    var affordable: CityInvestmentQuote? = null
    var fallback: CityInvestmentQuote? = null
    for (plan in plans) {
        val quote = plan.quote(cash, budget) ?: continue
        if (quote.canBuy) {
            if (affordable == null || quote.cost < affordable.cost) affordable = quote
        } else if (fallback == null || quote.cost < fallback.cost) {
            fallback = quote
        }
    }
    return affordable ?: fallback
}
