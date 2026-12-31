package com.zerotoempire.game

import java.time.LocalDate

data class Business(
    val id: Int,
    val name: String,
    val emoji: String,
    val baseCost: Double,
    val baseIncome: Double,
    val level: Int = 0
) {
    val nextCost: Double get() = EconomyMath.growthCost(baseCost, level)
    val rawIncomePerSecond: Double get() = EconomyMath.finite(baseIncome * level.coerceAtLeast(0) * GameEconomy.milestoneMultiplier(level))
    val nextMilestone: Int? get() = GameEconomy.nextMilestoneLevel(level)
}

data class GameState(
    val cash: Double = 10.0,
    val lifetimeCash: Double = 10.0,
    val prestigePoints: Int = 0,
    val businesses: List<Business> = defaultBusinesses(),
    val hiredManagerIds: Set<Int> = emptySet(),
    val upgradeRanks: Map<String, Int> = emptyMap(),
    val gems: Int = 0,
    val boostEndsAtMillis: Long = 0L,
    /**
     * Best run-lifetime capital ever reached. Survives ascensions and keeps the
     * empire era, endgame atmosphere and transcendence bonus persistent.
     * Defaults to the current run lifetime so pure state constructions behave as before.
     */
    val allTimeCash: Double = lifetimeCash,
    val campaign: Campaign = Campaign()
) {
    /** Era/title/transcendence reference: never decreases when a new run starts. */
    val eraLifetimeCash: Double get() = EconomyMath.finite(maxOf(lifetimeCash, allTimeCash))
    val prestigeUpgradeRank: Int get() = upgradeRanks["prestige"] ?: 0
    val incomeUpgradeRank: Int get() = upgradeRanks["income"] ?: 0
    val tapUpgradeRank: Int get() = upgradeRanks["tap"] ?: 0
    val prestigeMultiplier: Double get() = EconomyMath.finite(1.0 + prestigePoints.coerceAtLeast(0) * (0.12 * (1.0 + prestigeUpgradeRank * .08)))
    val legacyMasteryMultiplier: Double get() = EconomyMath.finite(LateGame.legacyMasteryMultiplier(prestigePoints))
    val portfolioDepthMultiplier: Double get() = EconomyMath.finite(LateGame.portfolioDepthMultiplier(businesses))
    val transcendenceMultiplier: Double get() = EconomyMath.finite(EndgameProgression.transcendenceMultiplier(eraLifetimeCash))
    val globalUpgradeMultiplier: Double get() = EconomyMath.finite(1.0 + incomeUpgradeRank * .10)
    val boostMultiplier: Double get() = if (System.currentTimeMillis() < boostEndsAtMillis) 2.0 else 1.0
    val eventMultiplier: Double get() = LiveOps.currentEvent(LocalDate.now())?.incomeMultiplier ?: 1.0

    fun businessIncome(b: Business): Double {
        val manager = Managers.catalog.firstOrNull { it.businessId == b.id && it.businessId in hiredManagerIds }
        val factor = if (manager == null) 1.0 else manager.incomeMultiplier *
            (if (campaign.specialty == Specialty.INDUSTRIALIST) 1.15 else 1.0) *
            (if (campaign.completed(5)) 1.10 else 1.0)
        return EconomyMath.finite(b.rawIncomePerSecond * factor * (1.0 + .02 * campaign.journey.mastery.rank(b)))
    }

    val permanentIncomeMultiplier: Double
        get() = EconomyMath.finite(legacyPower * (1 + .03 * campaign.journey.tree.ranks[0]) *
            (if (campaign.journey.fleet.conquered >= 1) 1.05 else 1.0) * (if (campaign.completed(0)) 1.05 else 1.0) * portfolioDepthMultiplier * transcendenceMultiplier * globalUpgradeMultiplier)

    private val globalIncomeMultiplier: Double
        get() = EconomyMath.finite(permanentIncomeMultiplier * boostMultiplier * eventMultiplier)

    /** All owned businesses generate while the player is active. */
    val incomePerSecond: Double
        get() = EconomyMath.finite(businesses.sumOf(::businessIncome) * globalIncomeMultiplier)

    /** Base automated income before temporary boost/event multipliers. */
    val automatedBaseIncomePerSecond: Double
        get() = EconomyMath.finite(businesses.filter { it.id in hiredManagerIds }.sumOf(::businessIncome) * permanentIncomeMultiplier)

    /** Only manager-operated businesses continue generating while the app is away. */
    val automatedIncomePerSecond: Double
        get() = EconomyMath.finite(automatedBaseIncomePerSecond * boostMultiplier * eventMultiplier)

    val legacyPower: Double get() {
        val raw = prestigeMultiplier * legacyMasteryMultiplier
        return if (raw <= 2) raw else 2 + kotlin.math.ln(raw / 2)
    }
    val tapValue: Double get() = tapAt(incomePerSecond)
    fun tapAt(rate: Double): Double {
        val share = if (campaign.specialty == Specialty.ENTREPRENEUR) .30 else .05
        return EconomyMath.finite((legacyPower * transcendenceMultiplier + rate * share) *
            (1 + tapUpgradeRank * .25) * (1 + .05 * campaign.journey.tree.ranks[1]) * if (campaign.completed(2)) 1.10 else 1.0)
    }
    val empireLevel: Int get() = EmpireEras.current(eraLifetimeCash).index
}

fun defaultBusinesses() = listOf(
    Business(0, "Street Stand", "☕", 10.0, 1.0),
    Business(1, "Corner Shop", "🏪", 120.0, 8.0),
    Business(2, "Workshop", "🔧", 1_500.0, 70.0),
    Business(3, "Factory", "🏭", 25_000.0, 900.0),
    Business(4, "Tech Company", "💻", 500_000.0, 15_000.0),
    Business(5, "Megacity", "🌆", 15_000_000.0, 400_000.0),
    Business(6, "Moon Colony", "🌕", 800_000_000.0, 18_000_000.0),
    Business(7, "Mars Empire", "🔴", 75_000_000_000.0, 1_200_000_000.0),
    Business(8, "Dyson Network", "☀️", 12_000_000_000_000.0, 160_000_000_000.0),
    Business(9, "Galactic Exchange", "🌌", 4.0e15, 3.5e13),
    Business(10, "Intergalactic Gateway", "◎", 2.0e18, 1.8e16),
    Business(11, "Cosmic Foundry", "◇", 8.0e21, 8.5e19),
    Business(12, "Reality Engine", "✦", 3.0e25, 4.2e23),
    Business(13, "Transcendent Nexus", "✧", 1.2e29, 2.4e27)
).map { b ->
    if (b.id < 2) b else b.copy(baseIncome = b.baseIncome * .58 * Math.pow(.76, (b.id - 3).coerceAtLeast(0).toDouble()))
}
