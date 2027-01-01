package com.zerotoempire.game

import java.time.LocalDate

/** Cash has already been credited. Only the undoubled part may be matched. */
data class ReturnPlan(
    val id: Long, val reward: OfflineReward, val match: Double,
    val byBusiness: List<Double>, val missed: Double, val extra: Double
)

data class Order(val id: Int, val levels: Int, val price: Double) {
    val manager get() = levels == 0
    val key get() = id * 2 + if (manager) 1 else 0
}

data class PurchaseBatch(val state: GameState, val orders: List<Order>) {
    val levels get() = orders.sumOf { it.levels.toLong() }
    val spent get() = orders.sumOf { it.price }
}

object RewardSettlement {
    fun away(s: GameState, r: OfflineReward, now: Long): GameState {
        if (!r.eligible) return s
        val j = s.campaign.journey
        val old = j.report
        val total = s.businesses.filter { it.id in s.hiredManagerIds }.sumOf(s::businessIncome)
        val shares = s.businesses.map { b ->
            val weight = if (b.id in s.hiredManagerIds && total > 0) s.businessIncome(b) / total else 0.0
            EconomyMath.safeAdd(old?.byBusiness?.getOrNull(b.id) ?: 0.0, r.cash * weight)
        }
        val earnings = OfflineReward((old?.reward?.elapsedSeconds ?: 0) + r.elapsedSeconds,
            (old?.reward?.paidSeconds ?: 0) + r.paidSeconds, EconomyMath.safeAdd(old?.reward?.cash ?: 0.0,r.cash))
        val base = s.automatedBaseIncomePerSecond * s.offlineRate
        val plan = ReturnPlan(now, earnings, EconomyMath.safeAdd(old?.match ?: 0.0,r.cash), shares,
            EconomyMath.safeAdd(old?.missed ?: 0.0, base * (r.elapsedSeconds - r.paidSeconds)),
            EconomyMath.safeAdd(old?.extra ?: 0.0, (r.cash - base * r.paidSeconds).coerceAtLeast(0.0)))
        return s.copy(cash = EconomyMath.safeAdd(s.cash,r.cash), lifetimeCash = EconomyMath.safeAdd(s.lifetimeCash,r.cash))
            .withJourney(j.copy(report = plan))
    }

    fun double(s: GameState, id: Long): GameState {
        val j = s.campaign.journey
        val plan = j.report ?: return s
        if (plan.id != id || plan.match <= 0) return s
        val plus = plan.match
        return s.copy(cash = EconomyMath.safeAdd(s.cash,plus), lifetimeCash = EconomyMath.safeAdd(s.lifetimeCash,plus))
            .withJourney(j.copy(report = plan.copy(match = 0.0,
                reward = plan.reward.copy(cash = EconomyMath.safeAdd(plan.reward.cash,plus)),
                extra = EconomyMath.safeAdd(plan.extra,plus))))
    }

    fun purchase(s: GameState, order: Order, now: Long): GameState {
        val b = s.businesses[order.id]
        val c = s.campaign
        val j = c.journey
        if (order.manager) return s.copy(cash = s.cash - order.price, hiredManagerIds = s.hiredManagerIds + b.id)
            .withJourney(j.count(0))
        val next = b.copy(level = b.level + order.levels)
        val businesses = s.businesses.map { if (it.id == b.id) next else it }
        val crossed = BulkPurchase.crossedMilestones(b.level,next.level)
        val rewards = crossed.map(RewardChest::milestone)
        val newTiers = j.mastery.rank(next) - j.mastery.rank(b)
        val bonus = if (newTiers > 0 && masteryWeek(java.time.Instant.ofEpochMilli(now)
                .atZone(java.time.ZoneId.systemDefault()).toLocalDate())) 2 * newTiers else 0
        val gems = rewards.sumOf { it.gems } + bonus
        val minutes = rewards.sumOf { it.boostMinutes }
        val end = if (minutes > 0) maxOf(now,s.boostEndsAtMillis)
            .coerceAtMost(Long.MAX_VALUE - minutes * c.boostMinute) + minutes * c.boostMinute else s.boostEndsAtMillis
        var record = j.copy(mastery = j.mastery.record(businesses))
        if (newTiers > 0) record = record.receipt("★ ${b.emoji} +${newTiers * 2}%" +
            if (bonus > 0) " · +$bonus ◆" else "")
        if (b.level == 0) record = record.count(1)
        if (order.levels >= 2) record = record.count(2).copy(guide = record.guide or 16)
        if (crossed.isNotEmpty()) record = record.count(3,crossed.size.toLong()).receipt("▣ +${gems - bonus} ◆ · ×2 $minutes min")
        if (b.id in s.hiredManagerIds) record = record.count(4,order.levels.toLong())
        return s.copy(cash = (s.cash - order.price).coerceAtLeast(0.0), businesses = businesses,
            gems = minOf(Int.MAX_VALUE.toLong(),s.gems.toLong() + gems).toInt(), boostEndsAtMillis = end,
            campaign = c.copy(weeklyChests = c.weeklyChests + crossed.size, journey = record))
    }
}

internal enum class AutoInvestmentWait {
    RETURN_REVIEW, FIRST_MANAGER, EXCLUDED, MANUAL_MILESTONE, SAVINGS, BUDGET, NO_UPGRADES,
}

internal data class AutoInvestmentDecision(
    val batch: PurchaseBatch,
    val protectedCapital: Double,
    val wait: AutoInvestmentWait? = null,
)

object InvestmentPlanner {
    fun reserve(s: GameState, rank: Int, date: LocalDate): Double {
        val c = s.campaign
        val goal = s.businesses.getOrNull(c.savingFor)
        val target = when {
            c.journey.saveWonder -> s.project(date)?.cost ?: 0.0
            goal == null -> 0.0
            c.savingManager && goal.id !in s.hiredManagerIds -> s.hireCost(Managers.catalog[goal.id],date)
            c.journey.saveLevel > goal.level -> BulkPurchase.cost(goal,c.journey.saveLevel - goal.level)
            !c.savingManager && goal.level == 0 -> goal.nextCost
            else -> 0.0
        }
        return maxOf(target, if (rank >= 10) s.cash * (c.reserve / 100.0) else 0.0)
    }

    fun level(b: Business, count: Int): Order? {
        if (count < 1 || b.level > Int.MAX_VALUE - count) return null
        val cost = BulkPurchase.cost(b,count)
        return if (cost > 0 && cost.isFinite()) Order(b.id,count,cost) else null
    }

    fun hire(s: GameState, id: Int, date: LocalDate): Order? {
        if (id in s.hiredManagerIds || (s.businesses.getOrNull(id)?.level ?: 0) == 0) return null
        return Order(id,0,s.hireCost(Managers.catalog[id],date))
    }

    fun score(s: GameState, o: Order): Double {
        val b = s.businesses[o.id]
        val before = s.businessIncome(b)
        val after = if (o.manager) s.copy(hiredManagerIds = s.hiredManagerIds + b.id).businessIncome(b)
            else s.businessIncome(b.copy(level = b.level + o.levels))
        val gain = after - before + if (o.manager) after * s.offlineRate else 0.0
        return gain / o.price
    }

    fun plan(s: GameState, rank: Int, percent: Int, skipped: Set<Int>, now: Long, date: LocalDate,
             previewCash: Double = s.cash): PurchaseBatch {
        val report = s.campaign.journey.report ?: return PurchaseBatch(s,emptyList())
        // Preserve the chantier once its two production requirements are satisfied.
        val construction = s.project(date)?.takeIf {
            it.business.level >= it.required && s.automatedBaseIncomePerSecond >= it.production
        }?.cost ?: 0.0
        // Passive income keeps ticking in the dialog. Never add orders to a reviewed plan.
        val snapshot = s.copy(cash = minOf(s.cash,previewCash))
        val budget = minOf(snapshot.cash - maxOf(construction,reserve(snapshot,rank,date)),
            report.reward.cash * (percent.coerceIn(0,100) / 100.0))
        var current = s
        val orders = mutableListOf<Order>()
        val visible = ContentUnlocks.visibleBusinesses(s).filter { s.campaign.excluded and (1 shl it.id) == 0 }
        while (orders.size < 10) {
            val left = minOf(current.cash,budget - orders.sumOf { it.price })
            if (left <= 0) break
            val candidates = visible.flatMap { initial ->
                val b = current.businesses[initial.id]
                val toTier = BulkPurchase.levelsToNextMilestone(b)
                listOfNotNull(hire(current,b.id,date),level(b,toTier),
                    level(b,minOf(toTier,BulkPurchase.affordableCount(b,left),10)))
            }.filter { o -> o.price <= left && o.key !in skipped && orders.none { it.key == o.key } }
            val best = candidates.maxByOrNull { score(current,it) } ?: break
            orders += best
            current = RewardSettlement.purchase(current,best,now)
        }
        return PurchaseBatch(current,orders)
    }

    internal fun protectedCapital(s: GameState, rank: Int, date: LocalDate): Double {
        val construction = s.project(date)?.takeIf {
            it.business.level >= it.required && s.automatedBaseIncomePerSecond >= it.production
        }?.cost ?: 0.0
        return maxOf(construction, reserve(s, rank, date))
    }

    fun automatic(s: GameState, rank: Int, now: Long, date: LocalDate): PurchaseBatch =
        automaticDecision(s, rank, now, date).batch

    internal fun automaticDecision(s: GameState, rank: Int, now: Long, date: LocalDate): AutoInvestmentDecision {
        val c = s.campaign
        val savings = protectedCapital(s, rank, date)
        fun wait(reason: AutoInvestmentWait) =
            AutoInvestmentDecision(PurchaseBatch(s, emptyList()), savings, reason)
        if (c.journey.report != null) return wait(AutoInvestmentWait.RETURN_REVIEW)
        val strategy = if (rank >= 5) c.strategy else Strategy.BALANCED
        fun allowed(id: Int) = rank < 20 || c.excluded and (1 shl id) == 0
        fun single(o: Order) = AutoInvestmentDecision(
            PurchaseBatch(RewardSettlement.purchase(s, o, now), listOf(o)), savings,
        )
        if (strategy == Strategy.EXPANSION) {
            val b = ContentUnlocks.visibleBusinesses(s).firstOrNull { it.level == 0 && allowed(it.id) }
            if (b != null) level(b, 1)?.takeIf { it.price <= s.cash - savings }?.let { return single(it) }
        }
        if (rank >= 15 && c.hire) Managers.catalog.asReversed().forEach { m ->
            if (allowed(m.businessId)) hire(s, m.businessId, date)?.takeIf { it.price <= s.cash - savings }?.let { return single(it) }
        }
        if (s.hiredManagerIds.isEmpty()) return wait(AutoInvestmentWait.FIRST_MANAGER)
        val managed = s.businesses.filter { it.id in s.hiredManagerIds && allowed(it.id) }
        if (managed.isEmpty()) return wait(AutoInvestmentWait.EXCLUDED)
        val floor = maxOf(savings, s.businesses.filter { it.level == 0 }.minOfOrNull { it.nextCost } ?: 0.0)
        val candidates = managed.filter { b ->
            b.nextMilestone != b.level + 1 || rank >= 3 && c.chests
        }.mapNotNull { level(it, 1) }
        if (candidates.isEmpty()) {
            return wait(if (managed.any { it.level < Int.MAX_VALUE && it.nextMilestone == it.level + 1 }) {
                AutoInvestmentWait.MANUAL_MILESTONE
            } else AutoInvestmentWait.NO_UPGRADES)
        }
        val ordered = when (strategy) {
            Strategy.RETURN -> candidates.sortedByDescending { score(s, it) }
            Strategy.MILESTONES -> candidates.sortedBy { BulkPurchase.levelsToNextMilestone(s.businesses[it.id]) }
            else -> candidates
        }
        var state = s
        val orders = ordered.filter { o ->
            if (state.cash - floor < 2 * o.price) false else {
                state = RewardSettlement.purchase(state, o, now)
                true
            }
        }
        if (orders.isNotEmpty()) return AutoInvestmentDecision(PurchaseBatch(state, orders), savings)
        return wait(if (floor == savings && savings > 0 && candidates.any { s.cash >= 2 * it.price }) {
            AutoInvestmentWait.SAVINGS
        } else AutoInvestmentWait.BUDGET)
    }
}
