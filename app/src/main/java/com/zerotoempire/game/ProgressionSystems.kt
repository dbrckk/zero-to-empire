package com.zerotoempire.game

import kotlin.math.floor
import kotlin.math.min
import kotlin.math.pow

data class Mission(
    val id: String,
    val title: String,
    val target: Double,
    val rewardGems: Int,
    val progress: Double = 0.0,
    val claimed: Boolean = false
) {
    val completed: Boolean get() = progress >= target
    val fraction: Float get() = min(1.0, progress / target).toFloat()
}

data class Achievement(
    val id: String,
    val title: String,
    val description: String,
    val unlocked: Boolean = false,
    val claimed: Boolean = false,
    val rewardGems: Int = 10
)

data class PlayerMeta(
    val gems: Int = 0,
    val totalTaps: Long = 0,
    val totalPurchases: Long = 0,
    val prestigeCount: Int = 0,
    val streakDays: Int = 0,
    val lastDailyClaimEpochDay: Long = -1L,
    val boostEndsAtMillis: Long = 0L,
    val claimedMissionIds: Set<String> = emptySet(),
    val claimedAchievementIds: Set<String> = emptySet(),
    val claimedChallengeIds: Set<String> = emptySet(),
    val unclaimedPastChallengeIds: Set<String> = emptySet(),
    val trackedUpgradeId: String? = null,
    val challengeWeekKey: String = "",
    val challengeWeekTapBase: Long = 0L,
    val challengeWeekPurchaseBase: Long = 0L,
    val challengeWeekPrestigeBase: Int = 0,
    val onboardingCompleted: Boolean = false,
    val highestEraSeen: Int = 0,
    val adsRemoved: Boolean = false,
    val starterPackOwned: Boolean = false,
    val bestDailyStreakDays: Int = 0,
)

internal val PlayerMeta.dailyStreakRecord: Int
    get() = maxOf(
        0, streakDays, bestDailyStreakDays,
        when {
            "streak_90" in claimedAchievementIds -> 90
            "streak_30" in claimedAchievementIds -> 30
            "streak_14" in claimedAchievementIds -> 14
            else -> 0
        },
    )

/** A missed day restarts the daily calendar, not the player's earned milestones. */
internal fun PlayerMeta.recordDailyClaim(today: Long, nextStreak: Int): PlayerMeta = copy(
    streakDays = nextStreak,
    lastDailyClaimEpochDay = today,
    bestDailyStreakDays = maxOf(dailyStreakRecord, nextStreak),
)

object Progression {
    fun prestigeReward(lifetimeCash: Double): Int {
        if (lifetimeCash.isNaN() || lifetimeCash <= 0.0) return 0
        if (lifetimeCash == Double.POSITIVE_INFINITY) return Int.MAX_VALUE
        val reward = floor((lifetimeCash.coerceAtMost(EconomyMath.MAX_VALUE) / 1_000_000.0).pow(0.42))
        if (!reward.isFinite() || reward >= Int.MAX_VALUE.toDouble()) return Int.MAX_VALUE
        return reward.toInt().coerceAtLeast(0)
    }

    /** UI target for earning a legacy point this run; actual eligibility uses prestigeReward. */
    fun nextLegacyCashTarget(currentPoints: Int): Double? {
        if (currentPoints >= Int.MAX_VALUE) return null
        val nextPoint = currentPoints.coerceAtLeast(0) + 1
        val target = 1_000_000.0 * nextPoint.toDouble().pow(1.0 / 0.42)
        // The inverse power may be one or more ULPs below the forward threshold.
        return if (prestigeReward(target) >= nextPoint) target else target * (1.0 + 1e-12)
    }

    /**
     * Produces the next run after an ascension. Run-local cash, lifetime cash,
     * business levels and managers reset. Premium/permanent currency, upgrades,
     * accumulated legacy points and an already-earned timed boost survive.
     * Returns null when the run has not earned any additional legacy point.
     */
    fun prestigeReset(state: GameState): GameState? {
        val totalPoints = prestigeReward(state.lifetimeCash)
        if (totalPoints <= state.prestigePoints) return null
        return GameState(
            prestigePoints = totalPoints,
            gems = state.gems.coerceAtLeast(0),
            upgradeRanks = state.upgradeRanks,
            boostEndsAtMillis = state.boostEndsAtMillis.coerceAtLeast(0L),
            allTimeCash = maxOf(state.allTimeCash, state.lifetimeCash)
        )
    }

    fun dailyReward(day: Int): Int = listOf(5, 7, 10, 15, 20, 30, 50)[day.coerceIn(0, 6)]

    fun missions(state: GameState, meta: PlayerMeta): List<Mission> {
        val claimed = meta.claimedMissionIds
        val careerCash = maxOf(state.allTimeCash, state.lifetimeCash)
        val totalLevels = state.businesses.sumOf { it.level.toLong() }
        val hired = state.hiredManagerIds.size.toDouble()
        val eraSeen = maxOf(meta.highestEraSeen, EmpireEras.current(state.eraLifetimeCash).index)
        fun m(id: String, title: String, target: Double, gems: Int, progress: Double) =
            Mission(id, title, target, gems, progress, id in claimed)
        return listOf(
            // First sessions
            m("tap_50", "Tap the Power Core 50 times", 50.0, 5, meta.totalTaps.toDouble()),
            m("buy_25", "Buy 25 asset levels", 25.0, 8, meta.totalPurchases.toDouble()),
            m("earn_100k", "Earn 100K total cash", 100_000.0, 12, careerCash),
            m("tap_500", "Tap 500 times", 500.0, 8, meta.totalTaps.toDouble()),
            // Early expansion
            m("buy_100", "Buy 100 asset levels", 100.0, 12, meta.totalPurchases.toDouble()),
            m("hired_3", "Hire 3 managers in one run", 3.0, 15, hired),
            m("levels_100", "Own 100 asset levels in one run", 100.0, 20, totalLevels.toDouble()),
            m("prestige_1", "Ascend once", 1.0, 20, meta.prestigeCount.toDouble()),
            // Mid campaign
            m("earn_1m", "Earn 1M total cash", 1_000_000.0, 20, careerCash),
            m("tap_5000", "Tap 5,000 times", 5_000.0, 25, meta.totalTaps.toDouble()),
            m("era_industrial", "Reach the Industrial Age", 2.0, 25, eraSeen.toDouble()),
            m("buy_500", "Buy 500 asset levels", 500.0, 30, meta.totalPurchases.toDouble()),
            m("hired_8", "Hire 8 managers in one run", 8.0, 30, hired),
            m("prestige_10", "Ascend 10 times", 10.0, 35, meta.prestigeCount.toDouble()),
            m("earn_1b", "Earn 1B total cash", 1_000_000_000.0, 35, careerCash),
            // Long campaign
            m("era_planetary", "Reach the Planetary Age", 4.0, 45, eraSeen.toDouble()),
            m("buy_5000", "Buy 5,000 asset levels", 5_000.0, 55, meta.totalPurchases.toDouble()),
            m("earn_1t", "Earn 1T total cash", 1_000_000_000_000.0, 65, careerCash),
            m("era_galactic", "Reach the Galactic Age", 6.0, 70, eraSeen.toDouble()),
            m("tap_50000", "Tap 50,000 times", 50_000.0, 80, meta.totalTaps.toDouble())
        )
    }

    fun achievements(state: GameState, meta: PlayerMeta): List<Achievement> {
        val ids = meta.claimedAchievementIds
        val totalLevels = state.businesses.sumOf { it.level.toLong() }
        val dynasty = DynastyProgression.status(state, meta).rank.level
        val streakRecord = meta.dailyStreakRecord
        fun a(id: String, title: String, description: String, unlocked: Boolean, reward: Int) =
            Achievement(id, title, description, unlocked, id in ids, reward)

        return listOf(
            // First-session / early campaign
            a("first", "First Step", "Own your first asset", state.businesses.any { it.level > 0 }, 5),
            a("tap_500", "Hands On", "Tap the Power Core 500 times", meta.totalTaps >= 500L, 8),
            a("buy_100", "Builder", "Purchase 100 asset levels across your career", meta.totalPurchases >= 100L, 10),
            a("million", "Millionaire", "Earn 1M lifetime cash in a run", state.lifetimeCash >= 1e6, 10),
            a("century", "Industrial Machine", "Own 100 total asset levels in one run", totalLevels >= 100L, 15),
            a("manager_1", "Delegation", "Hire your first manager", state.hiredManagerIds.isNotEmpty(), 10),
            a("reborn", "Reborn", "Ascend for the first time", meta.prestigeCount > 0, 20),

            // Mid campaign
            a("tap_5000", "Capital Pulse", "Tap the Power Core 5,000 times", meta.totalTaps >= 5_000L, 15),
            a("buy_1000", "Mass Expansion", "Purchase 1,000 asset levels across your career", meta.totalPurchases >= 1_000L, 20),
            a("managers_5", "Executive Board", "Hire 5 managers in one run", state.hiredManagerIds.size >= 5, 20),
            a("levels_1000", "Vertical Integration", "Own 1,000 total asset levels in one run", totalLevels >= 1_000L, 25),
            a("prestige_10", "Iterative Empire", "Complete 10 ascensions", meta.prestigeCount >= 10, 30),
            a("streak_14", "Two Week Operator", "Maintain a 14 day login streak", streakRecord >= 14, 20),
            a("era_planetary", "Off-World Balance Sheet", "Reach the Planetary era", meta.highestEraSeen >= 4 || state.empireLevel >= 4, 25),

            // Long campaign
            a("tap_50000", "Human Metronome", "Tap the Power Core 50,000 times", meta.totalTaps >= 50_000L, 35),
            a("buy_10000", "Empire Logistics", "Purchase 10,000 asset levels across your career", meta.totalPurchases >= 10_000L, 40),
            a("prestige_50", "Legacy Engine", "Complete 50 ascensions", meta.prestigeCount >= 50, 50),
            a("streak_30", "Monthly Discipline", "Maintain a 30 day login streak", streakRecord >= 30, 40),
            a("era_galactic", "Galactic Balance Sheet", "Reach the Galactic era", meta.highestEraSeen >= 6 || state.empireLevel >= 6, 45),
            a("all_managers", "Board of Fourteen", "Hire every manager in one run", state.hiredManagerIds.size >= Managers.catalog.size, 60),

            // Dynasty ladder: persistent multi-month status targets
            a("dynasty_5", "Dynasty: Established", "Reach Dynasty Rank 5", dynasty >= 5, 15),
            a("dynasty_10", "Dynasty: Influential", "Reach Dynasty Rank 10", dynasty >= 10, 25),
            a("dynasty_20", "Dynasty: Dominant", "Reach Dynasty Rank 20", dynasty >= 20, 50),
            a("dynasty_30", "Dynasty: Sovereign", "Reach Dynasty Rank 30", dynasty >= 30, 75),
            a("dynasty_45", "Dynasty: Eternal", "Reach Dynasty Rank 45", dynasty >= 45, 120),
            a("dynasty_60", "Dynasty: Apex", "Reach the maximum Dynasty Rank 60", dynasty >= 60, 200),

            // Endgame
            a("prestige_250", "Century of Rebirths", "Complete 250 ascensions", meta.prestigeCount >= 250, 125),
            a("streak_90", "Quarter-Year Empire", "Maintain a 90 day login streak", streakRecord >= 90, 100),
            a("beyond_everything", "Beyond Everything", "Reach the Transcendent era and the current frontier of Zero → Empire", state.lifetimeCash >= 1e30 || meta.highestEraSeen >= EmpireEras.catalog.lastIndex, 150)
        )
    }
}

/** Completed rewards are kept claimable unless their full payout fits. */
internal fun goalRewardFitsWallet(gems: Int, reward: Long): Boolean =
    reward in 1L..(Int.MAX_VALUE.toLong() - gems.coerceAtLeast(0))

internal fun goalRewardTotal(rewards: Iterable<Int>): Long =
    rewards.sumOf { it.coerceAtLeast(0).toLong() }

/** Match only displayed payouts. New rewards can wait for the next collection. */
internal fun quotedRewardsAreReady(
    shown: List<Pair<String, Int>>,
    current: List<Pair<String, Int>>,
): Boolean {
    val amounts = current.toMap()
    return shown.distinctBy { it.first }.size == shown.size &&
        shown.all { (id, amount) -> amount > 0 && amounts[id] == amount }
}

/** Shared campaign focus: payable reward, active task, then a wallet-blocked reward. */
internal fun nextCampaignMission(missions: List<Mission>, gems: Int): Mission? =
    missions.firstOrNull { !it.claimed && it.completed && goalRewardFitsWallet(gems, it.rewardGems.toLong()) }
        ?: missions.firstOrNull { !it.claimed && !it.completed }
        ?: missions.firstOrNull { !it.claimed }

/** A single receipt across categories; IDs are only unique within their own catalog. */
internal data class ReadyGoalBundle(
    val missions: List<Mission>,
    val achievements: List<Achievement>,
    val weekly: List<TimedChallenge>,
) {
    val count: Int get() = missions.size + achievements.size + weekly.size
    val hasMultipleCategories: Boolean
        get() = listOf(missions.isNotEmpty(), achievements.isNotEmpty(), weekly.isNotEmpty()).count { it } > 1
    val gemTotal: Int
        get() = missions.sumOf { it.rewardGems } + achievements.sumOf { it.rewardGems } + weekly.sumOf { it.rewardGems }

    fun fitsWallet(wallet: Int): Boolean = goalRewardFitsWallet(wallet, gemTotal.toLong())

    fun canCollect(wallet: Int): Boolean = hasMultipleCategories && fitsWallet(wallet)

    fun stillAvailableIn(current: ReadyGoalBundle): Boolean =
        quotedRewardsAreReady(missions.map { it.id to it.rewardGems }, current.missions.map { it.id to it.rewardGems }) &&
            quotedRewardsAreReady(
                achievements.map { it.id to it.rewardGems }, current.achievements.map { it.id to it.rewardGems },
            ) &&
            quotedRewardsAreReady(weekly.map { it.id to it.rewardGems }, current.weekly.map { it.id to it.rewardGems })

    /** Preserve category identity when selecting whole rewards that fit. */
    fun fittingWallet(wallet: Int): ReadyGoalBundle {
        if (count == 0 || fitsWallet(wallet)) return this
        val payable = affordableGoalRewardQuote(
            missions.map { "mission:${it.id}" to it.rewardGems } +
                achievements.map { "achievement:${it.id}" to it.rewardGems } +
                weekly.map { "weekly:${it.id}" to it.rewardGems },
            wallet,
        ).mapTo(mutableSetOf()) { it.first }
        return ReadyGoalBundle(
            missions.filter { "mission:${it.id}" in payable },
            achievements.filter { "achievement:${it.id}" in payable },
            weekly.filter { "weekly:${it.id}" in payable },
        )
    }

    fun updateClaims(meta: PlayerMeta): PlayerMeta = meta.copy(
        claimedMissionIds = meta.claimedMissionIds + missions.map { it.id },
        claimedAchievementIds = meta.claimedAchievementIds + achievements.map { it.id },
        claimedChallengeIds = meta.claimedChallengeIds + weekly.map { it.id },
    )
}

internal fun readyGoalBundle(
    missions: List<Mission>,
    achievements: List<Achievement>,
    challenges: List<TimedChallenge>,
): ReadyGoalBundle = ReadyGoalBundle(
    missions.filter { it.completed && !it.claimed },
    achievements.filter { it.unlocked && !it.claimed },
    challenges.filter { it.completed && !it.claimed },
)

/** Explicit wallet credit from the upgrade tracker, never an upgrade purchase. */
internal data class UpgradeFundingQuote(
    val campaign: ReadyGoalBundle,
    val pastWeekly: List<Pair<String, Int>>,
) {
    val count: Int get() = campaign.count + pastWeekly.size
    val gems: Int get() = (campaign.gemTotal + goalRewardTotal(pastWeekly.map { it.second })).toInt()

    fun markClaimed(meta: PlayerMeta): PlayerMeta {
        val updated = campaign.updateClaims(meta)
        val pastIds = pastWeekly.mapTo(mutableSetOf()) { it.first }
        return updated.copy(
            claimedChallengeIds = updated.claimedChallengeIds + pastIds,
            unclaimedPastChallengeIds = updated.unclaimedPastChallengeIds - pastIds,
        )
    }

    /** Compare claims, not live progress that may rise while this card is on screen. */
    fun matches(other: UpgradeFundingQuote): Boolean =
        gems == other.gems &&
            campaign.missions.map { it.id to it.rewardGems } == other.campaign.missions.map { it.id to it.rewardGems } &&
            campaign.achievements.map { it.id to it.rewardGems } == other.campaign.achievements.map { it.id to it.rewardGems } &&
            campaign.weekly.map { it.id to it.rewardGems } == other.campaign.weekly.map { it.id to it.rewardGems } &&
            pastWeekly == other.pastWeekly
}

internal fun upgradeFundingQuote(
    bundle: ReadyGoalBundle,
    pastWeekly: List<Pair<String, Int>>,
    gems: Int,
): UpgradeFundingQuote {
    val campaign = if (bundle.fitsWallet(gems)) bundle else ReadyGoalBundle(emptyList(), emptyList(), emptyList())
    val campaignIds = campaign.weekly.mapTo(mutableSetOf()) { it.id }
    val carried = ChallengeRotation.pastRewardQuote(
        pastWeekly.filterNot { it.first in campaignIds },
        gems.coerceAtLeast(0) + campaign.gemTotal,
    )
    return UpgradeFundingQuote(campaign, carried)
}

/** Preview only rewards whose eligibility actually disappears with this exact reset. */
internal fun ascensionRewardsAtRisk(
    state: GameState,
    meta: PlayerMeta,
    reset: GameState,
    date: java.time.LocalDate,
): ReadyGoalBundle {
    val afterMeta = meta.copy(prestigeCount = meta.prestigeCount.coerceAtMost(Int.MAX_VALUE - 1) + 1)
    val missionsKept = Progression.missions(reset, afterMeta).filter { it.completed }.mapTo(mutableSetOf()) { it.id }
    val achievementsKept = Progression.achievements(reset, afterMeta).filter { it.unlocked }.mapTo(mutableSetOf()) { it.id }
    val weeklyKept = ChallengeRotation.current(reset, afterMeta, date).filter { it.completed }.mapTo(mutableSetOf()) { it.id }
    return readyGoalBundle(
        Progression.missions(state, meta).filterNot { it.id in missionsKept },
        Progression.achievements(state, meta).filterNot { it.id in achievementsKept },
        ChallengeRotation.current(state, meta, date).filterNot { it.id in weeklyKept },
    )
}

/** Only IDs and payouts are consented to; live progress is not part of the decision. */
internal data class AscensionRewardLoss(
    val missions: Set<Pair<String, Int>>,
    val achievements: Set<Pair<String, Int>>,
    val weekly: Set<Pair<String, Int>>,
)

internal fun ReadyGoalBundle.ascensionRewardLoss(): AscensionRewardLoss? =
    if (count == 0) null else AscensionRewardLoss(
        missions.mapTo(mutableSetOf()) { it.id to it.rewardGems },
        achievements.mapTo(mutableSetOf()) { it.id to it.rewardGems },
        weekly.mapTo(mutableSetOf()) { it.id to it.rewardGems },
    )

/** Recheck the exact reward loss against live state before resetting anything. */
internal fun prepareAscensionReset(
    state: GameState,
    meta: PlayerMeta,
    date: java.time.LocalDate,
    acceptedLoss: AscensionRewardLoss?,
): GameState? {
    val reset = Progression.prestigeReset(state) ?: return null
    val currentLoss = ascensionRewardsAtRisk(state, meta, reset, date).ascensionRewardLoss()
    return reset.takeIf { currentLoss == null || currentLoss == acceptedLoss }
}
