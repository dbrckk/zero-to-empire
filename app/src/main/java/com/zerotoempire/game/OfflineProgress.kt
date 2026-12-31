package com.zerotoempire.game

import java.time.Instant
import java.time.ZoneId
import kotlin.math.min

private const val OFFLINE_RECEIPT_MIN_SECONDS = 30L

/**
 * A warm return uses the economy that was in force when the player left.
 * A late ad or store callback may change the live state, but it does not
 * rewrite the payout or business breakdown for the completed absence.
 */
internal class OfflineDeparture(private val atMillis: Long, private val state: GameState) {
    fun rewardAt(nowMillis: Long): OfflineReward = OfflineProgress.calculate(state, atMillis, nowMillis)
}

data class OfflineBusinessRate(val business: Business, val cashPerMinute: Double)

data class OfflineReward(
    val elapsedSeconds: Long,
    val paidSeconds: Long,
    val cash: Double,
    val managerRunBusinesses: Int = 0,
    val temporaryBonusCash: Double = 0.0,
    val businessRates: List<OfflineBusinessRate> = emptyList(),
) {
    val hasEarnings: Boolean get() = cash > 0.0
    // Suppress the receipt and rewarded offer for brief task switching, not its income.
    val eligible: Boolean get() = hasEarnings && paidSeconds >= OFFLINE_RECEIPT_MIN_SECONDS

    private fun payableCash(wallet: Double): Double {
        val balance = EconomyMath.finite(wallet)
        val amount = cash.coerceIn(0.0, EconomyMath.MAX_VALUE - balance)
        return if (EconomyMath.safeAdd(balance, amount) > balance) amount else 0.0
    }

    /** Keep the promise of doubling: an offer requires room for the entire extra payout. */
    fun canDoubleInto(wallet: Double): Boolean = eligible && payableCash(wallet) == cash

    /** Receipt details are limited to what the wallet can actually accept, base first. */
    fun limitedToWallet(wallet: Double): OfflineReward {
        val amount = payableCash(wallet)
        if (amount == cash) return this
        return copy(cash = amount, temporaryBonusCash = (temporaryBonusCash - (cash - amount)).coerceAtLeast(0.0))
    }
}

/** Report a real readiness transition, not just a district that was already affordable. */
internal fun offlineConstructionOpportunity(before: GameState, after: GameState): Int? {
    if (after.cash <= before.cash || before.businesses.none { it.level > 0 }) return null
    fun becameReady(next: Business): Boolean {
        val price = BulkPurchase.cost(next, 1)
        if (!price.isFinite() || price <= 0.0) return false
        val wasReady = before.cash >= price && ContentUnlocks.isBusinessVisible(next.id, before.eraLifetimeCash)
        val isReady = after.cash >= price && ContentUnlocks.isBusinessVisible(next.id, after.eraLifetimeCash)
        return isReady && !wasReady
    }
    // A cheaper skipped lot must not hide the goal the city is already following.
    val frontier = (firstIndustrialFrontier(before) as? IndustrialFrontier.Expand)?.nextLot
    if (frontier != null && becameReady(frontier)) return frontier.id
    // After ascension and in other portfolios without a guided expansion,
    // a skipped lot that was already affordable must not stop the search.
    return before.businesses.firstOrNull { it.id > 0 && it.level == 0 && becameReady(it) }?.id
}

/** An offline payout may fund a real hire, but never recommends an unopened business. */
internal fun fundedOfflineManager(state: GameState, businessId: Int): Manager? =
    offlineManagerPreview(state, businessId)?.takeIf { state.cash >= it.cost }

/** A funded receipt may remain open while reinvestment changes the live wallet. */
internal fun offlineManagerPreview(state: GameState, businessId: Int): Manager? =
    Managers.catalog.firstOrNull {
        it.businessId == businessId && businessId !in state.hiredManagerIds &&
            state.businesses.any { business -> business.id == businessId && business.level > 0 } &&
            ContentUnlocks.isBusinessVisible(businessId, state.eraLifetimeCash)
    }

internal fun offlineHiringOpportunity(before: GameState, after: GameState): Int? {
    if (after.cash <= before.cash) return null
    fun becameReady(businessId: Int): Boolean =
        fundedOfflineManager(before, businessId) == null && fundedOfflineManager(after, businessId) != null
    val frontier = (firstIndustrialFrontier(before) as? IndustrialFrontier.Hire)?.manager?.businessId
    if (frontier != null && becameReady(frontier)) return frontier
    return Managers.catalog.firstOrNull { becameReady(it.businessId) }?.businessId
}

/** Display-only: no ad quote, purchase routes, or credit methods. */
internal data class OfflineReport(
    val totalCash: Double,
    val paidSeconds: Long,
    val initialBusinessRates: List<OfflineBusinessRate>,
    val initialCash: Double,
    val initialBoostCash: Double,
    val additionalCash: Double,
    val additionalPaidSeconds: Long,
    val additionalReturns: Int,
)

/** Keep the ad quote tied to the first receipt, even across another background gap. */
internal data class OfflineReceipt(
    val reward: OfflineReward,
    val additionalCash: Double = 0.0,
    val additionalPaidSeconds: Long = 0L,
    val additionalReturns: Int = 0,
    val readyDistrictId: Int? = null,
    val readyManagerId: Int? = null,
) {
    fun toReport(): OfflineReport = OfflineReport(
        EconomyMath.safeAdd(reward.cash, additionalCash),
        reward.paidSeconds + additionalPaidSeconds.coerceIn(0L, Long.MAX_VALUE - reward.paidSeconds),
        initialBusinessRates = reward.businessRates,
        initialCash = reward.cash,
        initialBoostCash = reward.temporaryBonusCash,
        additionalCash = additionalCash,
        additionalPaidSeconds = additionalPaidSeconds,
        additionalReturns = additionalReturns,
    )

    fun withAdditionalReward(
        credited: OfflineReward,
        newlyReadyDistrictId: Int? = null,
        newlyReadyManagerId: Int? = null,
        frontier: IndustrialFrontier? = null,
    ): OfflineReceipt {
        if (!credited.hasEarnings) return this
        // New investment options may appear while the receipt is open.
        // They should not displace a shortcut to the still-active city goal.
        fun preferred(previous: Int?, newlyReady: Int?, active: Int?): Int? =
            if (previous != null && previous == active) previous else newlyReady ?: previous
        val activeDistrictId = (frontier as? IndustrialFrontier.Expand)?.nextLot?.id
        val activeManagerId = (frontier as? IndustrialFrontier.Hire)?.manager?.businessId
        val seconds = credited.paidSeconds.coerceIn(0L, Long.MAX_VALUE - additionalPaidSeconds)
        return copy(
            additionalCash = EconomyMath.safeAdd(additionalCash, credited.cash),
            readyDistrictId = preferred(readyDistrictId, newlyReadyDistrictId, activeDistrictId),
            readyManagerId = preferred(readyManagerId, newlyReadyManagerId, activeManagerId),
            additionalPaidSeconds = additionalPaidSeconds + seconds,
            additionalReturns = if (additionalReturns < Int.MAX_VALUE) additionalReturns + 1 else additionalReturns,
        )
    }
}

object OfflineProgress {
    private const val OFFLINE_RATE = .75
    private const val BASE_CAP_HOURS = 8
    private const val MAX_EXTRA_HOURS = 8

    internal fun capHours(rank: Int): Int = BASE_CAP_HOURS + rank.coerceIn(0, MAX_EXTRA_HOURS)
    internal fun nextCapHours(rank: Int): Int? =
        capHours(rank).takeIf { it < BASE_CAP_HOURS + MAX_EXTRA_HOURS }?.plus(1)

    internal fun cashAtRate(incomePerSecond: Double, seconds: Double): Double =
        EconomyMath.finite(incomePerSecond * seconds * OFFLINE_RATE)

    /** Forecast for one open business, before or after hiring, excluding temporary boosts. */
    internal fun managerCashPerMinute(business: Business?, manager: Manager, permanentMultiplier: Double): Double {
        if (business == null || business.id != manager.businessId || business.level <= 0) return 0.0
        val managedRate = EconomyMath.finite(business.rawIncomePerSecond * manager.incomeMultiplier)
        return cashAtRate(EconomyMath.finite(managedRate * permanentMultiplier), 60.0)
    }

    fun calculate(
        state: GameState,
        lastSeenMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): OfflineReward {
        if (lastSeenMillis <= 0 || nowMillis <= lastSeenMillis) return OfflineReward(0,0,0.0)
        val elapsed = ((nowMillis-lastSeenMillis)/1000L).coerceAtLeast(0)
        val capSeconds = capHours(state.upgradeRanks["offline"] ?: 0) * 3600L
        val paid = min(elapsed,capSeconds)
        if (paid <= 0) return OfflineReward(elapsed, paid, 0.0)
        val automatedBase = state.automatedBaseIncomePerSecond
        if (automatedBase <= 0.0) return OfflineReward(elapsed, paid, 0.0)

        val paidEndMillis = lastSeenMillis + paid * 1000L
        var cursor = lastSeenMillis
        var cash = 0.0

        // Integrate only across boundaries that can change the multiplier: local midnight and boost expiry.
        while (cursor < paidEndMillis) {
            val zoned = Instant.ofEpochMilli(cursor).atZone(zoneId)
            val date = zoned.toLocalDate()
            val nextMidnight = date.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
            var segmentEnd = min(paidEndMillis, nextMidnight)
            if (state.boostEndsAtMillis > cursor && state.boostEndsAtMillis < segmentEnd) {
                segmentEnd = state.boostEndsAtMillis
            }
            if (segmentEnd <= cursor) segmentEnd = min(paidEndMillis, cursor + 1000L)

            val seconds = (segmentEnd - cursor) / 1000.0
            val boost = if (cursor < state.boostEndsAtMillis) 2.0 else 1.0
            val event = LiveOps.currentEvent(date)?.incomeMultiplier ?: 1.0
            val segmentCash = cashAtRate(automatedBase * boost * event, seconds)
            cash = EconomyMath.safeAdd(cash, segmentCash)
            cursor = segmentEnd
        }

        val total = EconomyMath.finite(cash)
        val baseCash = cashAtRate(automatedBase, paid.toDouble())
        val managerRunBusinesses = state.businesses.count { it.level > 0 && it.id in state.hiredManagerIds }
        // Only visible receipts need a source breakdown. Capture the rates now,
        // before the resumed economy changes levels, managers or multipliers.
        val businessRates = if (paid >= OFFLINE_RECEIPT_MIN_SECONDS && total > 0.0) {
            val permanent = state.permanentIncomeMultiplier
            state.businesses.asSequence()
                .filter { it.level > 0 && it.id in state.hiredManagerIds }
                .map { business ->
                    val baseRate = EconomyMath.finite(state.businessIncome(business) * permanent)
                    OfflineBusinessRate(business, cashAtRate(baseRate, 60.0))
                }
                .filter { it.cashPerMinute > 0.0 }
                .sortedWith(compareByDescending<OfflineBusinessRate> { it.cashPerMinute }.thenBy { it.business.id })
                .toList()
        } else emptyList()
        return OfflineReward(
            elapsed, paid, total, managerRunBusinesses,
            (total - baseCash).coerceAtLeast(0.0), businessRates,
        )
    }
}
