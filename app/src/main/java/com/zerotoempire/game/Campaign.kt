package com.zerotoempire.game

import kotlin.math.pow

enum class Specialty { NONE, ENTREPRENEUR, INDUSTRIALIST, INVESTOR }
enum class Strategy { BALANCED, RETURN, EXPANSION, MILESTONES }

data class Automation(
    val chests: Boolean = false,
    val reserve: Int = 0,
    val hire: Boolean = false,
    val strategy: Strategy = Strategy.BALANCED,
    val excluded: Int = 0
)

enum class GraphicsQuality { AUTO, LOW, STANDARD, HIGH }

data class Campaign(
    val journey: Journey = Journey(),
    val specialty: Specialty = Specialty.NONE,
    val steps: Int = 0,
    val cycles: Int = 0,
    val history: List<Double> = emptyList(),
    val day: Long = -1,
    val taps: Long = 0,
    val levels: Long = 0,
    val orbs: Int = 0,
    val tier: Int = 1,
    val collected: Int = 0,
    val doubled: Long = -1,
    val sponsored: Long = -1,
    val credit: Int = 0,
    val chests: Boolean = false,
    val reserve: Int = 0,
    val hire: Boolean = false,
    val strategy: Strategy = Strategy.BALANCED,
    val excluded: Int = 0,
    val slots: List<Automation?> = List(3) { null },
    val savingFor: Int = -1,
    val savingManager: Boolean = false,
    val style: Int = 0,
    val quality: GraphicsQuality = GraphicsQuality.AUTO,
    val weekRank: Int = 0,
    val weeklyOrbs: Int = 0,
    val weeklyChests: Int = 0,
    val bestStreak: Int = 0
) {
    fun config() = Automation(chests, reserve, hire, strategy, excluded)
    fun use(config: Automation) = copy(chests = config.chests, reserve = config.reserve,
        hire = config.hire, strategy = config.strategy, excluded = config.excluded)
    fun completed(index: Int) = steps >= (index + 1) * 5
    val boostMinute get() = if (completed(4)) 66000L else 60000L
    val nextCycle get() = 10.0.pow(30 + minOf(6,cycles))
    fun missions(meta: PlayerMeta) = if (journey.dailySet >= 0) ObjectiveEngine.daily(this,meta) else listOf(
        DailyMission("☝", meta.totalTaps - taps, 20 * tier, 4),
        DailyMission("↗", meta.totalPurchases - levels, 15 * tier, 6,5),
        DailyMission("✦", orbs.toLong(), tier, 8,1)
    )
}

data class DailyMission(val icon: String, val progress: Long, val target: Int, val gems: Int,val kind: Int = 0)
internal val Campaign.isComplete: Boolean
    get() = steps >= 30 && journey.fleet.stages >= 54

data class WonderProgress(val index: Int, val stage: Int, val cost: Double, val production: Double,
                          val business: Business, val required: Int) {
    fun ready(s: GameState) = s.cash >= cost && s.automatedBaseIncomePerSecond >= production && business.level >= required
}

fun GameState.project(date: java.time.LocalDate = java.time.LocalDate.now()): WonderProgress? {
    if (empireLevel < 10 || campaign.steps >= 30) return null
    val index = campaign.steps / 5
    val stage = campaign.steps % 5
    val capital = 1.8e35 * 1.128.pow(campaign.steps)
    return WonderProgress(index, stage, capital * (1 - campaign.credit / 100.0) * (if (weekFocus(date) == 2) .9 else 1.0),
        capital / 172800, businesses[8 + index], 10 + stage * 5)
}

fun GameState.ascend(choice: Specialty): GameState? {
    if (choice == Specialty.NONE) return null
    val normal = Progression.prestigeReset(this)
    if (normal == null && (prestigePoints != Int.MAX_VALUE || lifetimeCash < campaign.nextCycle)) return null
    val reset = normal ?: copy(cash = 10.0, lifetimeCash = 10.0, businesses = defaultBusinesses(),
        hiredManagerIds = emptySet(), allTimeCash = eraLifetimeCash)
    return reset.copy(campaign = campaign.copy(specialty = choice,
        cycles = if (normal == null && campaign.cycles < Int.MAX_VALUE) campaign.cycles + 1 else campaign.cycles,
        journey = campaign.journey.copy(mastery = campaign.journey.mastery.record(businesses),saveLevel = 0),
        history = (listOf(lifetimeCash) + campaign.history).take(5)))
}

fun masteryWeek(date: java.time.LocalDate) = Math.floorMod(Math.floorDiv(date.toEpochDay() + 3, 7L), 6L) == 4L

fun weekFocus(date: java.time.LocalDate) = Math.floorMod(Math.floorDiv(date.toEpochDay() + 3, 7L), 3L).toInt()

fun GameState.hireCost(manager: Manager, date: java.time.LocalDate = java.time.LocalDate.now()) =
    manager.cost * (if (campaign.journey.fleet.conquered >= 2) .95 else 1.0) * (if (campaign.completed(1)) .9 else 1.0) * (if (weekFocus(date) == 1) .9 else 1.0)
val GameState.offlineRate get() = .02 * campaign.journey.tree.ranks[2] + if (campaign.specialty == Specialty.INVESTOR) .90 else .75
val GameState.offlineHours get() = (if (campaign.journey.fleet.conquered >= 3) 9 else 8) + (upgradeRanks["offline"] ?: 0).coerceIn(0,8) + if (campaign.completed(3)) 2 else 0
