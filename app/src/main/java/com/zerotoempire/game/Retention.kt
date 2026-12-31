package com.zerotoempire.game

data class RewardDay(val day: Int, val gems: Int, val multiplierMinutes: Int = 0, val special: String? = null)

object LoginCalendar {
    val sevenDay = listOf(
        RewardDay(1, 5), RewardDay(2, 7), RewardDay(3, 10, 5),
        RewardDay(4, 12), RewardDay(5, 15, 10), RewardDay(6, 20),
        RewardDay(7, 50, 30, "LEGENDARY CHEST")
    )
    fun rewardFor(streak: Int) = sevenDay[(streak.coerceAtLeast(1) - 1) % sevenDay.size]
}

internal data class DailyRewardOffer(
    val reward: RewardDay,
    val nextStreak: Int,
    val missingGemSpace: Int,
) {
    val claimable: Boolean get() = missingGemSpace == 0
}

internal fun dailyRewardOffer(meta: PlayerMeta, gems: Int, today: Long): DailyRewardOffer? {
    if (!meta.canClaimDailyOn(today)) return null
    val streak = meta.nextDailyStreakOn(today)
    val reward = LoginCalendar.rewardFor(streak)
    val room = Int.MAX_VALUE - gems.coerceAtLeast(0)
    return DailyRewardOffer(reward, streak, (reward.gems - room).coerceAtLeast(0))
}

data class ChestReward(val gems: Int, val boostMinutes: Int, val label: String)

object RewardChest {
    fun milestone(level: Int): ChestReward = when {
        level >= 1000 -> ChestReward(100, 60, "COSMIC VAULT")
        level >= 500 -> ChestReward(50, 30, "EMPIRE VAULT")
        level >= 100 -> ChestReward(20, 15, "GOLD VAULT")
        else -> ChestReward(5, 5, "SUPPLY DROP")
    }
}
