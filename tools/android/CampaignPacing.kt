package com.zerotoempire.game

import java.time.*

// Deterministic economy simulation. No gem spending, purchases, videos or daily gifts.
fun main() {
    for ((sessions, minutes, path) in listOf(Triple(3,5,Specialty.INDUSTRIALIST),
        Triple(1,5,Specialty.INVESTOR), Triple(6,20,Specialty.ENTREPRENEUR))) {
        var s = GameState()
        val start = Instant.parse("2026-01-05T09:00:00Z").toEpochMilli()
        var last = start
        var hire = 0
        var reset = 0
        var era = 0
        var first = 0
        var all = 0
        var active = 0
        repeat(90 * sessions) { session ->
            val day = session / sessions + 1
            var now = start + session * (86400000L / sessions)
            val away = OfflineProgress.calculate(s,last,now,ZoneOffset.UTC).cash
            s = s.copy(cash = s.cash + away, lifetimeCash = s.lifetimeCash + away)
            repeat(minutes * 60) tick@{ second ->
                active++
                now += 1000
                val date = Instant.ofEpochMilli(now).atZone(ZoneOffset.UTC).toLocalDate()
                val rate = s.businesses.sumOf(s::businessIncome) * s.permanentIncomeMultiplier *
                    (LiveOps.currentEvent(date)?.incomeMultiplier ?: 1.0) * if (s.boostEndsAtMillis > now) 2 else 1
                val tap = s.legacyPower * s.transcendenceMultiplier + rate *
                    if (s.campaign.specialty == Specialty.ENTREPRENEUR) .30 else .05
                val income = rate + if (second % 2 == 0) tap else 0.0
                s = s.copy(cash = s.cash + income, lifetimeCash = s.lifetimeCash + income)
                if (era == 0 && s.empireLevel == 10) era = day
                if (second % 2 == 1) return@tick
                val next = Progression.prestigeReset(s)
                if (next != null && (reset == 0 || next.legacyPower >= 1.25 * s.legacyPower) &&
                    second < minutes * 60 - 45) {
                    if (reset == 0) reset = active
                    s = s.ascend(path)!!
                    return@tick
                }
                val project = s.project(date)
                if (project != null && project.ready(s)) {
                    s = s.copy(cash = s.cash - project.cost, campaign = s.campaign.copy(steps = s.campaign.steps + 1))
                    if (s.campaign.steps == 5) first = day
                    if (s.campaign.steps == 30) all = day
                    return@tick
                }
                val manager = Managers.catalog.lastOrNull { it.businessId !in s.hiredManagerIds &&
                    s.businesses[it.businessId].level > 0 && s.hireCost(it,date) <= s.cash }
                if (manager != null) {
                    if (hire == 0) hire = active
                    s = s.copy(cash = s.cash - s.hireCost(manager,date), hiredManagerIds = s.hiredManagerIds + manager.businessId)
                    return@tick
                }
                val options = ContentUnlocks.visibleBusinesses(s).mapNotNull { b ->
                    if (hire == 0 && b.level >= (if (b.id == 0) 5 else 1)) return@mapNotNull null
                    val q = BulkPurchase.quote(b,s.cash,if (hire == 0) BuyMode.X1 else BuyMode.X10)
                    if (!q.valid) return@mapNotNull null
                    val upgraded = b.copy(level = b.level + q.count)
                    Triple(upgraded,q.totalCost,(s.businessIncome(upgraded) - s.businessIncome(b)) / q.totalCost)
                }
                val (b,cost) = options.maxByOrNull { it.third } ?: return@tick
                val boost = BulkPurchase.crossedMilestones(s.businesses[b.id].level,b.level)
                    .sumOf { RewardChest.milestone(it).boostMinutes }
                s = s.copy(cash = s.cash - cost,businesses = s.businesses.map { if (it.id == b.id) b else it },
                    boostEndsAtMillis = maxOf(now,s.boostEndsAtMillis) + boost * s.campaign.boostMinute)
            }
            last = now
        }
        println("$path hire=$hire reset=$reset era=$era first=$first all=$all steps=${s.campaign.steps} cash=${s.lifetimeCash} rate=${s.automatedBaseIncomePerSecond} nexus=${s.businesses.last().level}")
    }
}
