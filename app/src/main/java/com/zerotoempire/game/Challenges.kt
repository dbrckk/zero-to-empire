package com.zerotoempire.game

import java.time.LocalDate
import java.time.temporal.WeekFields
import kotlin.math.min

enum class ChallengeMetric { TAPS, PURCHASES, LIFETIME_CASH, PRESTIGES }

data class TimedChallenge(
    val id: String,
    val title: String,
    val description: String,
    val metric: ChallengeMetric,
    val target: Double,
    val rewardGems: Int,
    val progress: Double,
    val claimed: Boolean
) {
    // A collected reward is historical completion, even if ascension resets run cash.
    val completed: Boolean get() = claimed || progress >= target
    val displayProgress: Double get() = if (completed) target else progress.coerceAtLeast(0.0)
    val fraction: Float get() = min(1.0, displayProgress / target).toFloat()
}

object ChallengeRotation {
    internal const val WEEKLY_WEALTH_TARGET = 10_000_000.0
    fun weeklyKey(date: LocalDate = LocalDate.now()): String {
        val wf = WeekFields.ISO
        return "${date.get(wf.weekBasedYear())}-W${date.get(wf.weekOfWeekBasedYear())}"
    }

    fun current(state: GameState, meta: PlayerMeta, date: LocalDate = LocalDate.now()): List<TimedChallenge> {
        val key = weeklyKey(date)
        return forWeek(state, meta, key)
    }

    private fun forWeek(state: GameState, meta: PlayerMeta, key: String): List<TimedChallenge> {
        val baselineReady = meta.challengeWeekKey == key
        fun claimed(suffix: String) = "$key:$suffix" in meta.claimedChallengeIds
        val weeklyTaps = if (baselineReady) (meta.totalTaps - meta.challengeWeekTapBase).coerceAtLeast(0L).toDouble() else 0.0
        val weeklyPurchases = if (baselineReady) (meta.totalPurchases - meta.challengeWeekPurchaseBase).coerceAtLeast(0L).toDouble() else 0.0
        val weeklyPrestiges = if (baselineReady) (meta.prestigeCount - meta.challengeWeekPrestigeBase).coerceAtLeast(0).toDouble() else 0.0
        return listOf(
            TimedChallenge("$key:tap", "Tap Storm", "Generate capital manually 500 times this week.", ChallengeMetric.TAPS, 500.0, rewardGemsBySuffix.getValue("tap"), weeklyTaps, claimed("tap")),
            TimedChallenge("$key:scale", "Scale Up", "Purchase 150 business levels this week.", ChallengeMetric.PURCHASES, 150.0, rewardGemsBySuffix.getValue("scale"), weeklyPurchases, claimed("scale")),
            TimedChallenge("$key:wealth", "Capital Surge", "Reach 10M lifetime cash in the current run.", ChallengeMetric.LIFETIME_CASH, WEEKLY_WEALTH_TARGET, rewardGemsBySuffix.getValue("wealth"), state.lifetimeCash, claimed("wealth")),
            TimedChallenge("$key:ascend", "Legacy Run", "Complete 2 ascensions this week.", ChallengeMetric.PRESTIGES, 2.0, rewardGemsBySuffix.getValue("ascend"), weeklyPrestiges, claimed("ascend"))
        )
    }

    private val weekKeyPattern = Regex("""(\d{4})-W([1-9]|[1-4]\d|5[0-3])""")

    private fun weekOrder(key: String): Int? {
        val match = weekKeyPattern.matchEntire(key) ?: return null
        return match.groupValues[1].toInt() * 100 + match.groupValues[2].toInt()
    }

    private val rewardGemsBySuffix = mapOf("tap" to 20, "scale" to 30, "wealth" to 40, "ascend" to 50)

    internal fun pastRewardGems(id: String): Int? {
        if (weekOrder(id.substringBefore(':')) == null) return null
        return rewardGemsBySuffix[id.substringAfter(':', "")]
    }

    /** Freeze earned rewards before changing the baseline. Unfinished progress never carries over. */
    internal fun rollWeek(state: GameState, meta: PlayerMeta, date: LocalDate = LocalDate.now()): PlayerMeta {
        val next = weeklyKey(date)
        if (meta.challengeWeekKey == next) return meta
        val oldOrder = weekOrder(meta.challengeWeekKey)
        val nextOrder = weekOrder(next) ?: return meta
        // Crossing a time-zone boundary must not erase the stored week's progress.
        if (oldOrder != null && oldOrder > nextOrder) return meta
        val earned = if (oldOrder == null) emptyList() else forWeek(state, meta, meta.challengeWeekKey)
            .filter { it.completed && !it.claimed }
            .map { it.id }
        return meta.copy(
            unclaimedPastChallengeIds = meta.unclaimedPastChallengeIds + earned,
            challengeWeekKey = next,
            challengeWeekTapBase = meta.totalTaps,
            challengeWeekPurchaseBase = meta.totalPurchases,
            challengeWeekPrestigeBase = meta.prestigeCount,
        )
    }

    internal fun pastRewards(meta: PlayerMeta): List<Pair<String, Int>> =
        meta.unclaimedPastChallengeIds.mapNotNull { id ->
            val gems = pastRewardGems(id)
            if (gems == null || id in meta.claimedChallengeIds) null else id to gems
        }

    internal fun pastRewardQuote(rewards: List<Pair<String, Int>>, wallet: Int): List<Pair<String, Int>> =
        affordableGoalRewardQuote(rewards, wallet)
}

/** Collect the largest number of whole rewards; equal amounts keep their display order. */
internal fun affordableGoalRewardQuote(rewards: List<Pair<String, Int>>, wallet: Int): List<Pair<String, Int>> {
    var space = Int.MAX_VALUE - wallet.coerceAtLeast(0)
    return rewards.sortedBy { it.second }.filter { (_, gems) ->
        if (gems <= 0 || gems > space) false else {
            space -= gems
            true
        }
    }
}

object ChallengeOrdering {
    /** Use catalog order for equal progress so the recommendation does not jump around. */
    fun nextInProgress(challenges: List<TimedChallenge>): TimedChallenge? =
        challenges.filterNot { it.completed }.maxByOrNull { it.progress / it.target }

    fun forCommandCenter(challenges: List<TimedChallenge>): List<TimedChallenge> =
        challenges.sortedBy { challenge ->
            when {
                challenge.completed && !challenge.claimed -> 0
                !challenge.completed -> 1
                else -> 2
            }
        }
}

object BalanceGuard {
    fun recommendedPrestigeWindowSeconds(lifetimeCash: Double): Long = when {
        lifetimeCash < 1e6 -> 900L
        lifetimeCash < 1e9 -> 1_800L
        lifetimeCash < 1e12 -> 3_600L
        lifetimeCash < 1e15 -> 7_200L
        else -> 10_800L
    }

    fun economyHealth(state: GameState): Double {
        if (state.incomePerSecond <= 0.0) return 0.0
        val nextAffordable = state.businesses.minOfOrNull { it.nextCost } ?: return 0.0
        return (state.incomePerSecond / nextAffordable).coerceIn(0.0, 1.0)
    }
}
