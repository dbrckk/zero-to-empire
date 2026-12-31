package com.zerotoempire.game

data class RewardDay(val day: Int, val gems: Int, val multiplierMinutes: Int = 0, val special: String? = null)

object LoginCalendar {
    val sevenDay = listOf(
        RewardDay(1, 5), RewardDay(2, 7), RewardDay(3, 10, 5),
        RewardDay(4, 12), RewardDay(5, 15, 10), RewardDay(6, 20),
        RewardDay(7, 50, 30, "LEGENDARY CHEST")
    )
    val month = (1..30).map { day ->
        when (day) {
            28 -> RewardDay(28, 35, 20)
            14, 21, 30 -> RewardDay(day, day * 4, day * 2, "LEGENDARY CHEST")
            else -> sevenDay[(day - 1) % 7].copy(day = day)
        }
    }
    fun rewardFor(streak: Int) = month[(streak.coerceAtLeast(1) - 1) % 30]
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
