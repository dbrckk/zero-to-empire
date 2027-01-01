package com.zerotoempire.game

import java.time.*

// Deterministic economy simulation. No gem spending, purchases, videos or daily gifts.
fun main(args: Array<String>) {
    val standFirst = "--stand-first" in args
    val days = if (standFirst) 2 else 180
    val opening = if (standFirst) listOf(10,0) else listOf(5,1)
    for (mode in listOf("manual","return","auto")) for ((sessions, minutes, path) in listOf(Triple(3,5,Specialty.INDUSTRIALIST),
        Triple(1,5,Specialty.INVESTOR), Triple(6,20,Specialty.ENTREPRENEUR))) {
        val assisted = mode == "return"
        val automated = mode != "manual"
        var s = GameState()
        val start = Instant.parse("2026-01-05T09:00:00Z").toEpochMilli()
        var last = start
        var hire = 0
        var reset = 0
        var era = 0
        var first = 0
        var all = 0
        var active = 0
        var colonies = 0
        var returnBuys = 0L
        repeat(days * sessions) { session ->
            val day = session / sessions + 1
            var now = start + session * (86400000L / sessions)
            val away = OfflineProgress.calculate(s,last,now,ZoneOffset.UTC)
            val date = Instant.ofEpochMilli(now).atZone(ZoneOffset.UTC).toLocalDate()
            s = RewardSettlement.away(s,away,now)
            if (assisted && away.eligible) {
                val batch = InvestmentPlanner.plan(s,60,75,emptySet(),now,date)
                returnBuys += batch.levels
                s = batch.state
            }
            s = s.withJourney(s.campaign.journey.copy(report = null))
            if (s.campaign.steps >= 30) {
                val e = ExpeditionEngine.collect(s.campaign.journey.fleet,now)
                s = s.withJourney(s.campaign.journey.copy(fleet = e))
                if (e.stages == 54 && colonies == 0) colonies = day
                if (e.stages < 54 && !e.active) {
                    val fleet = ExpeditionEngine.launch(s.campaign,now,false,Gear.SCANNER,0)
                    s = s.withJourney(s.campaign.journey.copy(fleet = fleet))
                }
            }
            repeat(minutes * 60) tick@{ second ->
                active++
                now += 1000

                val rate = s.businesses.sumOf(s::businessIncome) * s.permanentIncomeMultiplier *
                    (LiveOps.currentEvent(date)?.incomeMultiplier ?: 1.0) * if (s.boostEndsAtMillis > now) 2 else 1
                val tap = s.tapAt(rate)
                val income = rate + if (second % 2 == 0) tap else 0.0
                s = s.copy(cash = s.cash + income, lifetimeCash = s.lifetimeCash + income)
                if (automated && hire > 0) {
                    // Four 250ms manager ticks, with income aggregated once per second.
                    for (tick in 0..3) {
                        val batch = InvestmentPlanner.automatic(s,60,now,date)
                        if (batch.orders.isEmpty()) break
                        s = batch.state
                    }
                }
                check(s.cash.isFinite() && s.cash >= 0 && s.incomeUpgradeRank >= 0 && rate.isFinite())
                if (era == 0 && s.empireLevel == 10) era = day
                if (second % 2 == 1) return@tick
                val next = Progression.prestigeReset(s)
                val late = colonies > 0 && s.campaign.cycles < 10 &&
                    (next != null || s.prestigePoints == Int.MAX_VALUE && s.lifetimeCash >= s.campaign.nextCycle)
                if ((late || next != null && (reset == 0 || next.legacyPower >= 1.25 * s.legacyPower)) &&
                    second < minutes * 60 - 45) {
                    if (reset == 0) reset = active
                    s = s.ascend(path)!!
                    if (late) {
                        val j = s.campaign.journey
                        s = s.withJourney(j.copy(tree = j.tree.invest(s.campaign.cycles % 3,s.campaign.cycles)))
                        check(s.campaign.steps == 30 && j.fleet.stages == 54)
                    }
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
                    s = RewardSettlement.purchase(s,InvestmentPlanner.hire(s,manager.businessId,date)!!,now)
                    return@tick
                }
                val options = ContentUnlocks.visibleBusinesses(s).mapNotNull { b ->
                    if (hire == 0 && b.level >= opening.getOrElse(b.id) { 0 }) return@mapNotNull null
                    val q = BulkPurchase.quote(b,s.cash,if (hire == 0) BuyMode.X1 else BuyMode.X10)
                    if (!q.valid) return@mapNotNull null
                    val upgraded = b.copy(level = b.level + q.count)
                    Triple(upgraded,q.totalCost,(s.businessIncome(upgraded) - s.businessIncome(b)) / q.totalCost)
                }
                val (b,cost) = options.maxByOrNull { it.third } ?: return@tick
                val order = Order(b.id,b.level - s.businesses[b.id].level,cost)
                s = RewardSettlement.purchase(s,order,now)
            }
            last = now
        }
        val j = s.campaign.journey
        println("$path mode=$mode cycles=${s.campaign.cycles} points=${j.tree.ranks.sum()} relics=${j.fleet.collection.relics.size} colonies=$colonies returnLevels=$returnBuys hire=$hire reset=$reset era=$era first=$first all=$all steps=${s.campaign.steps} cash=${s.lifetimeCash} rate=${s.automatedBaseIncomePerSecond} nexus=${s.businesses.last().level}")
    }
}
