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

/** An exact same-size forecast, using the permanent rates in the main card. */
internal data class InvestmentAlternative(
    val business: Business,
    val count: Int,
    val cost: Double,
    val inGameGain: Double,
    val offlineGain: Double,
) {
    val paybackSeconds: Double get() = cost / inGameGain
}

internal fun chooseInvestmentAlternative(
    options: List<InvestmentAlternative>,
    primary: CityInvestmentQuote,
    cash: Double,
    primaryGain: Double,
    primaryOffline: Double,
): InvestmentAlternative? {
    val primaryCost = primary.cost
    if (!primary.canBuy || primary.count <= 0 || primary.business.level <= 0 ||
        !cash.isFinite() || !primaryCost.isFinite() || !primaryGain.isFinite() || !primaryOffline.isFinite() ||
        primaryCost <= 0.0 || primaryGain <= 0.0 || cash < primaryCost
    ) return null
    val primaryPayback = primaryCost / primaryGain
    if (!primaryPayback.isFinite() || primaryPayback <= 0.0) return null
    // Keep the alternative genuinely distinct: at least 20% shorter payback
    // and no loss of quoted offline yield, with at most twice the first price.
    var best: InvestmentAlternative? = null
    for (option in options) {
        if (option.count != primary.count || option.business.id == primary.business.id ||
            option.business.level <= 0 || option.cost !in primaryCost..cash || option.cost / primaryCost > 2.0 ||
            !option.inGameGain.isFinite() || !option.offlineGain.isFinite() ||
            option.inGameGain <= primaryGain || option.offlineGain < primaryOffline ||
            !option.paybackSeconds.isFinite() || option.paybackSeconds > primaryPayback * .8
        ) continue
        val previous = best
        if (previous == null || option.paybackSeconds < previous.paybackSeconds ||
            (option.paybackSeconds == previous.paybackSeconds && option.cost < previous.cost)
        ) best = option
    }
    return best
}

internal data class InvestmentIncomeGain(val currentInGameBase: Double, val inGame: Double, val offline: Double)

/** Compare permanent portfolio income before and after the exact quoted purchase. */
internal fun portfolioWithBusinessLevel(state: GameState, businessId: Int, nextLevel: Int): GameState =
    state.copy(businesses = state.businesses.map { candidate ->
        if (candidate.id == businessId) candidate.copy(level = nextLevel) else candidate
    })

/** Open as soon as affordable, then save at the new permanent rate. No other spending. */
internal fun districtAutomationWait(
    cash: Double,
    openingCost: Double,
    hiringCost: Double,
    rateBefore: Double,
    rateAfter: Double,
): Double? {
    if (!cash.isFinite() || cash < 0.0 ||
        !openingCost.isFinite() || openingCost <= 0.0 ||
        !hiringCost.isFinite() || hiringCost <= 0.0
    ) return null
    val buildShortfall = (openingCost - cash).coerceAtLeast(0.0)
    val hireShortfall = (hiringCost - (cash - openingCost).coerceAtLeast(0.0)).coerceAtLeast(0.0)
    fun wait(shortfall: Double, rate: Double): Double? = when {
        shortfall == 0.0 -> 0.0
        rate.isFinite() && rate > 0.0 -> shortfall / rate
        else -> null
    }
    return ((wait(buildShortfall, rateBefore) ?: return null) +
        (wait(hireShortfall, rateAfter) ?: return null)).takeIf { it.isFinite() }
}

internal data class InvestmentBaseRates(val inGame: Double, val offline: Double)

internal fun baseInvestmentInGameRate(state: GameState): Double =
    EconomyMath.finite(state.businesses.sumOf(state::businessIncome) * state.permanentIncomeMultiplier)

/** Preview the real portfolio difference without applying a boost or buying anything. */
internal fun managerInGameBaseGain(state: GameState, manager: Manager, currentRate: Double): Double {
    if (manager.businessId in state.hiredManagerIds ||
        state.businesses.none { it.id == manager.businessId && it.level > 0 }
    ) return 0.0
    val hypotheticalHire = state.copy(hiredManagerIds = state.hiredManagerIds + manager.businessId)
    return EconomyMath.finite(baseInvestmentInGameRate(hypotheticalHire) - currentRate)
}

/**
 * Same first purchase in the read-only confirmation and the live restart card.
 * Calculate the rate from the post-purchase portfolio, not from the old city's
 * income or a temporary boost.
 */
internal data class AscensionStandQuote(val stand: Business, val cost: Double, val inGameBase: Double)

internal fun ascensionStandQuote(restart: GameState): AscensionStandQuote? {
    if (restart.prestigePoints <= 0 || restart.businesses.any { it.level > 0 }) return null
    val stand = restart.businesses.firstOrNull { it.id == 0 && it.level == 0 } ?: return null
    val cost = BulkPurchase.cost(stand, 1)
    if (!cost.isFinite() || cost <= 0.0) return null
    val afterOpening = portfolioWithBusinessLevel(restart, stand.id, 1)
    return AscensionStandQuote(stand, cost, baseInvestmentInGameRate(afterOpening))
}

internal fun baseInvestmentRates(state: GameState): InvestmentBaseRates =
    InvestmentBaseRates(baseInvestmentInGameRate(state), state.automatedBaseIncomePerSecond)

internal fun projectedInvestmentIncome(
    state: GameState,
    business: Business,
    nextLevel: Int,
    baseline: InvestmentBaseRates = baseInvestmentRates(state),
): InvestmentIncomeGain {
    val updated = portfolioWithBusinessLevel(state, business.id, nextLevel)
    return InvestmentIncomeGain(
        currentInGameBase = baseline.inGame,
        inGame = EconomyMath.finite(baseInvestmentInGameRate(updated) - baseline.inGame),
        offline = EconomyMath.finite(updated.automatedBaseIncomePerSecond - baseline.offline),
    )
}

internal data class FirstManagerInvestment(
    val business: Business, val count: Int, val cost: Double, val baseGain: Double, val offlineGain: Double = 0.0,
)
internal data class FirstManagerFastTrack(val option: FirstManagerInvestment, val secondsSaved: Double)

/** Compare real upgrades in the two early districts, never locked construction. */
internal fun firstManagerInvestmentOptions(
    state: GameState,
    stand: Business,
    visibleShop: Business?,
    baseIncome: Double,
    includeNoahPacks: Boolean = false,
): List<FirstManagerInvestment> {
    val baseline = InvestmentBaseRates(baseIncome, state.automatedBaseIncomePerSecond)
    return buildList {
        fun addQuote(business: Business, count: Int) {
            if (count <= 0 || count > Int.MAX_VALUE - business.level) return
            val price = BulkPurchase.cost(business, count)
            if (!price.isFinite() || price <= 0.0) return
            val gain = projectedInvestmentIncome(state, business, business.level + count, baseline)
            if (gain.inGame.isFinite() && gain.inGame > 0.0) {
                add(FirstManagerInvestment(business, count, price, gain.inGame, gain.offline))
            }
        }
        fun addThroughMilestone(business: Business, includeMilestone: Boolean) {
            addQuote(business, 1)
            if (!includeMilestone) return
            val remaining = business.nextMilestone?.minus(business.level) ?: return
            if (includeNoahPacks) {
                // Prices compound while most levels add linear output. The best
                // path to Noah can be a small pack short of the next multiplier.
                for (count in 2..minOf(remaining, 15)) addQuote(business, count)
            } else if (remaining in 2..15) {
                addQuote(business, remaining)
            }
        }
        // Keep Maya's shortlist unchanged; never propose a pack to open a lot.
        visibleShop?.let { addThroughMilestone(it, includeNoahPacks && it.level > 0) }
        addThroughMilestone(stand, includeMilestone = true)
    }
}

/** Shared by the dock and the execution guard, including the moment Maya becomes affordable. */
internal fun firstGuideSavingForMaya(state: GameState, stand: Business, mayaCost: Double): Boolean =
    stand.id !in state.hiredManagerIds && stand.level > 0 &&
        (stand.level >= (GameEconomy.nextMilestoneLevel(0) ?: 10) || state.cash >= mayaCost)

/** Same no-boost calculation in the advice and in its optional purchase readout. */
internal fun firstManagerWaitAfterInvestment(
    option: FirstManagerInvestment,
    cash: Double,
    shortfall: Double,
    baseIncome: Double,
): Double? {
    if (!cash.isFinite() || !shortfall.isFinite() || shortfall <= 0.0 || !baseIncome.isFinite() || baseIncome <= 0.0 ||
        !option.cost.isFinite() || option.cost <= 0.0 || option.cost > cash ||
        !option.baseGain.isFinite() || option.baseGain <= 0.0
    ) return null
    val afterRate = baseIncome + option.baseGain
    if (!afterRate.isFinite()) return null
    return ((shortfall + option.cost) / afterRate).takeIf { it.isFinite() && it > 0.0 }
}

internal fun firstManagerInvestmentTimeSaved(
    option: FirstManagerInvestment,
    cash: Double,
    shortfall: Double,
    baseIncome: Double,
): Double? {
    val waitWithPurchase = firstManagerWaitAfterInvestment(option, cash, shortfall, baseIncome) ?: return null
    val waitWithoutPurchase = shortfall / baseIncome
    val saved = waitWithoutPurchase - waitWithPurchase
    return saved.takeIf { it.isFinite() && it >= 5.0 }
}

/** Rank by time left until Maya after spending the quoted capital, not by raw revenue. */
internal fun bestFirstManagerInvestment(
    options: List<FirstManagerInvestment>,
    cash: Double,
    shortfall: Double,
    baseIncome: Double,
): FirstManagerFastTrack? {
    var best: FirstManagerFastTrack? = null
    for (option in options) {
        val saved = firstManagerInvestmentTimeSaved(option, cash, shortfall, baseIncome) ?: continue
        if (saved > (best?.secondsSaved ?: 0.0)) best = FirstManagerFastTrack(option, saved)
    }
    return best
}

/** Noah's optional shortcut never touches unopened districts or replaces saving. */
internal fun noahInvestmentOptions(state: GameState, baseIncome: Double): List<FirstManagerInvestment> {
    if (state.prestigePoints != 0 || state.hiredManagerIds != setOf(0) ||
        state.businesses.any { it.id > 1 && it.level > 0 }
    ) return emptyList()
    val stand = state.businesses.firstOrNull { it.id == 0 && it.level > 0 } ?: return emptyList()
    val shop = state.businesses.firstOrNull { it.id == 1 && it.level > 0 } ?: return emptyList()
    return firstManagerInvestmentOptions(state, stand, shop, baseIncome, includeNoahPacks = true)
}

internal fun noahInvestmentTimeSaved(
    option: FirstManagerInvestment,
    cash: Double,
    hireCost: Double,
    baseIncome: Double,
): Double? {
    if (!cash.isFinite() || !hireCost.isFinite() || cash >= hireCost) return null
    val shortfall = hireCost - cash
    val saved = firstManagerInvestmentTimeSaved(option, cash, shortfall, baseIncome) ?: return null
    // Do not encourage extra purchases for marginal, rounding-sensitive differences.
    return saved.takeIf { it >= maxOf(10.0, 0.15 * shortfall / baseIncome) }
}

internal fun chooseNoahInvestment(
    options: List<FirstManagerInvestment>,
    cash: Double,
    hireCost: Double,
    baseIncome: Double,
): FirstManagerFastTrack? {
    var best: FirstManagerFastTrack? = null
    for (option in options) {
        val saved = noahInvestmentTimeSaved(option, cash, hireCost, baseIncome) ?: continue
        val current = best
        if (current == null || saved > current.secondsSaved ||
            (saved == current.secondsSaved && option.cost < current.option.cost)
        ) best = FirstManagerFastTrack(option, saved)
    }
    return best
}

/**
 * A cash tick may make a larger pack rank first between drawing and tapping.
 * Honor the exact displayed pack if it still saves meaningful time, never
 * substitute the newer pack or ignore a clearly better milestone wait.
 */
internal fun stillActionableNoahInvestment(
    shown: FirstManagerInvestment,
    options: List<FirstManagerInvestment>,
    cash: Double,
    hireCost: Double,
    baseIncome: Double,
): FirstManagerInvestment? {
    val current = options.firstOrNull {
        it.business.id == shown.business.id && it.business.level == shown.business.level &&
            it.count == shown.count && it.cost == shown.cost
    } ?: return null
    if (noahInvestmentTimeSaved(current, cash, hireCost, baseIncome) == null) return null
    val immediate = chooseNoahInvestment(options, cash, hireCost, baseIncome)
    return current.takeIf { nearNoahMilestone(options, cash, hireCost, baseIncome, immediate) == null }
}

internal data class NoahMilestoneWait(
    val option: FirstManagerInvestment,
    val secondsToBudget: Double,
    val secondsToHire: Double,
    val secondsSavedOverImmediate: Double,
)

/** Wait only briefly for a milestone that beats both saving alone and buying now. */
internal fun nearNoahMilestone(
    options: List<FirstManagerInvestment>,
    cash: Double,
    hireCost: Double,
    baseIncome: Double,
    immediate: FirstManagerFastTrack?,
): NoahMilestoneWait? {
    if (!cash.isFinite() || !hireCost.isFinite() || cash < 0.0 || cash >= hireCost ||
        !baseIncome.isFinite() || baseIncome <= 0.0
    ) return null
    val savingWait = (hireCost - cash) / baseIncome
    val currentWait = savingWait - (immediate?.secondsSaved ?: 0.0)
    if (!currentWait.isFinite() || currentWait <= 0.0) return null
    // Measure the value of spending against saving alone. Then compare the
    // qualifying paths by ETA, so a newly found pack cannot hide a faster wait.
    val minimumGain = maxOf(20.0, savingWait * .10)
    var best: NoahMilestoneWait? = null
    for (option in options) {
        val nextMilestone = option.business.nextMilestone ?: continue
        if (option.business.level <= 0 || option.count != nextMilestone - option.business.level ||
            !option.cost.isFinite() || option.cost <= cash || option.cost >= hireCost ||
            !option.baseGain.isFinite() || option.baseGain <= 0.0
        ) continue
        val budgetWait = (option.cost - cash) / baseIncome
        if (!budgetWait.isFinite() || budgetWait > 35.0) continue
        val higherRate = baseIncome + option.baseGain
        if (!higherRate.isFinite()) continue
        // Saving to the exact price leaves zero cash after the optional purchase.
        val projectedWait = budgetWait + hireCost / higherRate
        val gain = currentWait - projectedWait
        if (gain.isFinite() && gain > (best?.secondsSavedOverImmediate ?: 0.0) &&
            savingWait - projectedWait >= minimumGain
        ) {
            best = NoahMilestoneWait(option, budgetWait, projectedWait, gain)
        }
    }
    return best
}

/** One first-run city goal at a time: hire in a built district or inspect its successor. */
internal sealed interface IndustrialFrontier {
    data class Hire(val district: Business, val manager: Manager) : IndustrialFrontier
    data class Expand(val district: Business, val nextLot: Business, val manager: Manager) : IndustrialFrontier
}

internal fun firstIndustrialFrontier(state: GameState): IndustrialFrontier? {
    if (state.prestigePoints != 0) return null
    // After the industrial introduction, follow where the player actually built.
    // Skipping an older manager should not erase a later city's route.
    val latest = state.businesses.asSequence()
        .filter { it.id >= 5 && it.level > 0 && ContentUnlocks.isBusinessVisible(it.id, state.eraLifetimeCash) }
        .maxByOrNull(Business::id)
    if (latest != null) {
        val manager = Managers.catalog.firstOrNull { it.businessId == latest.id } ?: return null
        if (manager.businessId !in state.hiredManagerIds) return IndustrialFrontier.Hire(latest, manager)
        val nextLot = state.businesses.firstOrNull { it.id == latest.id + 1 && it.level == 0 } ?: return null
        return IndustrialFrontier.Expand(latest, nextLot, manager)
    }
    val n = state.hiredManagerIds.size
    if (n < 2 || (0 until n).any { it !in state.hiredManagerIds }) return null
    val nextManager = Managers.catalog.firstOrNull { it.businessId == n } ?: return null
    if (state.businesses.none { it.id > n && it.level > 0 }) {
        val district = state.businesses.firstOrNull { it.id == n && it.level > 0 }
        if (district != null) return IndustrialFrontier.Hire(district, nextManager)
    }
    // The existing Noah-to-workshop card handles the n=2 expansion.
    if (n < 3 || state.businesses.any { it.id >= n && it.level > 0 }) return null
    val district = state.businesses.firstOrNull { it.id == n - 1 && it.level > 0 } ?: return null
    val nextLot = state.businesses.firstOrNull { it.id == n && it.level == 0 } ?: return null
    val manager = Managers.catalog.firstOrNull { it.businessId == district.id } ?: return null
    return IndustrialFrontier.Expand(district, nextLot, manager)
}
