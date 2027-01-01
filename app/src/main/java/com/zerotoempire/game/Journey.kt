package com.zerotoempire.game

import java.time.LocalDate

data class BusinessMastery(val ranks: List<Int> = List(14) { 0 }) {
    fun earned(b: Business) = when {
        b.level >= 500 -> 5
        b.level >= 250 -> 4
        b.level >= 100 -> 3
        b.level >= 50 -> 2
        b.level >= 25 -> 1
        else -> 0
    }

    fun rank(b: Business) = maxOf(earned(b), ranks.getOrElse(b.id) { 0 })
    fun record(businesses: List<Business>): BusinessMastery {
        if (businesses.none { earned(it) > ranks.getOrElse(it.id) { 5 } }) return this
        val next = ranks.toMutableList()
        businesses.forEach { if (it.id in next.indices) next[it.id] = rank(it) }
        return BusinessMastery(next)
    }
}

data class TranscendenceTree(val ranks: List<Int> = listOf(0,0,0)) {
    fun available(cycles: Int) = (minOf(9, cycles) - ranks.sum()).coerceAtLeast(0)
    fun invest(index: Int, cycles: Int): TranscendenceTree {
        if (available(cycles) == 0 || index !in ranks.indices || ranks[index] >= 3) return this
        return copy(ranks = ranks.mapIndexed { i, rank -> if (i == index) rank + 1 else rank })
    }
}

data class CollectionState(val relics: Set<Int> = emptySet(), val shards: Int = 0) {
    fun exchange(id: Int, unlocked: Int): CollectionState =
        if (id in 0..35 && id / 12 <= unlocked && id !in relics && shards >= 5)
            copy(relics = relics + id, shards = shards - 5) else this
}

enum class Gear { ENGINE, CARGO, SCANNER }
data class ExpeditionState(
    val stages: Int = 0,
    val launches: Long = 0,
    val destination: Int = 0,
    val gear: Gear = Gear.ENGINE,
    val exploration: Boolean = false,
    val started: Long = 0,
    val end: Long = 0,
    val spedDay: Long = -1,
    val collection: CollectionState = CollectionState(),
    val lastFind: Int = -1,
    val supplies: List<Int> = listOf(0,0,0),
    val lastYield: Int = 0
) {
    val active get() = end > 0
    val conquered get() = stages / 18
    val sectors get() = stages / 3
    fun ready(now: Long) = active && now >= end
}

object ExpeditionEngine {
    const val HOUR = 3600000L

    fun hours(explore: Boolean, gear: Gear) =
        (if (explore) 24 else 16) - if (gear == Gear.ENGINE) 2 else 0

    fun launch(c: Campaign, now: Long, explore: Boolean, gear: Gear, replay: Int): ExpeditionState {
        val e = c.journey.fleet
        if (c.steps < 30 || e.active || now <= 0 || now > Long.MAX_VALUE - 24 * HOUR) return e
        val destination = if (e.stages < 54) e.conquered else replay.coerceIn(0,2)
        return e.copy(started = now, end = now + hours(explore, gear) * HOUR, gear = gear,
            exploration = explore, destination = destination, launches = e.launches + 1)
    }

    fun speed(e: ExpeditionState, now: Long, day: Long): ExpeditionState {
        if (!e.active || e.end - now < 2 * HOUR || e.spedDay >= day || now < e.started) return e
        return e.copy(end = e.end - 2 * HOUR, spedDay = day)
    }

    // Route choices build or spend local resources. Rewards never change empire currency.
    fun supply(world: Int, stock: Int, explore: Boolean): Pair<Int,Int> = when (world) {
        0 -> { // Balance water and sunlight
            val change = if (explore) 1 else -1
            (stock + change).coerceIn(-3,3) to if (stock * change < 0) 3 else 0
        }
        1 -> if (explore) 0 to stock*2 else minOf(3,stock+1) to 0
        else -> if (explore) minOf(4,stock+2) to 0 else maxOf(0,stock-1) to if (stock > 0) 3 else 0
    }

    fun collect(e: ExpeditionState, now: Long): ExpeditionState {
        if (!e.ready(now)) return e
        val base = e.destination * 12
        val old = e.collection
        val pool = if (e.exploration || e.gear == Gear.SCANNER) 12 else 8
        val roll = base + ((e.launches * 7 + e.destination) % pool).toInt()
        val (stock, premium) = supply(e.destination,e.supplies[e.destination],e.exploration)
        val item = if (e.gear == Gear.SCANNER && roll in old.relics)
            (base until base + 12).firstOrNull { it !in old.relics } ?: roll else roll
        val bonus = premium + (if (item in old.relics) 2 else 0) + (if (e.exploration) 3 else 1) +
            (if (e.gear == Gear.CARGO) 2 else 0)
        return e.copy(stages = minOf(54,e.stages + 1), started = 0, end = 0, lastFind = item, lastYield = bonus,
            supplies = e.supplies.mapIndexed { i,n -> if (i == e.destination) stock else n },
            collection = CollectionState(old.relics + item, minOf(1000000,old.shards + bonus)))
    }
}

data class Journey(
    val mastery: BusinessMastery = BusinessMastery(),
    val tree: TranscendenceTree = TranscendenceTree(),
    val fleet: ExpeditionState = ExpeditionState(),
    val report: ReturnPlan? = null,
    val guide: Int = 0,
    val saveWonder: Boolean = false,
    val saveLevel: Int = 0,
    val slotNames: List<String> = List(3) { "" },
    val daily: List<Long> = List(9) { 0L },
    val weekly: List<Long> = List(9) { 0L },
    val dailySet: Int = -1,
    val weekSet: Int = -1,
    val receipts: List<String> = emptyList(),
    val clock: Long = 0L
) {
    fun receipt(label: String) = copy(receipts = (listOf(label) + receipts).take(16))
    fun count(index: Int, amount: Long = 1): Journey {
        fun add(values: List<Long>) = values.mapIndexed { i, v ->
            if (i != index) v else minOf(1000000000L, v + amount)
        }
        return copy(daily = add(daily), weekly = add(weekly))
    }
}

object ProgressionEngine {
    fun migrate(s: GameState, existingPlayer: Boolean): GameState {
        val j = s.campaign.journey
        return s.withJourney(j.copy(mastery = j.mastery.record(s.businesses),
            guide = if (existingPlayer) 63 else j.guide))
    }

    fun guideStep(s: GameState, m: PlayerMeta): Int {
        val guide = s.campaign.journey.guide
        if (guide == 63) return -1
        return when {
            guide and 1 == 0 && m.totalTaps == 0L -> 0
            guide and 2 == 0 && s.businesses.none { it.level > 0 } -> 1
            guide and 4 == 0 && s.businesses.first().level < 10 &&
                (s.businesses.first().level < 5 || s.businesses[1].level == 0) -> 2
            guide and 8 == 0 && s.hiredManagerIds.isEmpty() -> 3
            guide and 16 == 0 -> 4
            guide and 32 == 0 && m.prestigeCount == 0 && Progression.prestigeReward(s.lifetimeCash) == 0 -> 5
            else -> -1
        }
    }
}

fun GameState.withJourney(j: Journey) = copy(campaign = campaign.copy(journey = j))
