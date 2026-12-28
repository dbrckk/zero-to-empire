package com.zerotoempire.game

import java.time.Instant
import java.time.ZoneId
import kotlin.math.min

data class OfflineReward(
    val elapsedSeconds: Long,
    val paidSeconds: Long,
    val cash: Double,
    val managerRunBusinesses: Int = 0,
    val temporaryBonusCash: Double = 0.0,
) {
    val hasEarnings: Boolean get() = cash > 0.0
    // Suppress the receipt and rewarded offer for brief task switching, not its income.
    val eligible: Boolean get() = hasEarnings && paidSeconds >= 30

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

object OfflineProgress {
    private const val OFFLINE_RATE = .75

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
        val extraHours = (state.upgradeRanks["offline"] ?: 0).coerceIn(0,8)
        val capSeconds = (8L+extraHours)*3600L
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
        return OfflineReward(elapsed, paid, total, managerRunBusinesses, (total - baseCash).coerceAtLeast(0.0))
    }
}
