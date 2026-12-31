package com.zerotoempire.game

/**
 * Presentation/progression metadata for the permanent upgrade lab.
 * This layer derives entirely from existing upgrade ranks, so old saves remain compatible.
 */
data class UpgradeProgressNode(
    val id: String,
    val tier: Int,
    val rank: Int,
    val maxRank: Int,
    val progress: Float,
    val state: UpgradeNodeState
)

enum class UpgradeNodeState {
    LOCKED,
    AVAILABLE,
    IN_PROGRESS,
    MASTERED
}

object UpgradeProgression {
    const val TIER_COUNT = 4

    /**
     * Upgrade tiers are deliberately derived from catalog order. No new save fields are required.
     * Each tier becomes available after the previous tier has at least one invested rank.
     */
    fun nodes(state: GameState): List<UpgradeProgressNode> {
        val catalog = Upgrades.catalog
        return catalog.mapIndexed { index, upgrade ->
            val rank = (state.upgradeRanks[upgrade.id] ?: 0).coerceIn(0, upgrade.maxRank)
            val previousUnlocked = index == 0 || run {
                val previous = catalog[index - 1]
                (state.upgradeRanks[previous.id] ?: 0) > 0
            }
            val nodeState = when {
                rank >= upgrade.maxRank -> UpgradeNodeState.MASTERED
                rank > 0 -> UpgradeNodeState.IN_PROGRESS
                previousUnlocked -> UpgradeNodeState.AVAILABLE
                else -> UpgradeNodeState.LOCKED
            }
            UpgradeProgressNode(
                id = upgrade.id,
                tier = index + 1,
                rank = rank,
                maxRank = upgrade.maxRank,
                progress = if (upgrade.maxRank <= 0) 1f else rank.toFloat() / upgrade.maxRank.toFloat(),
                state = nodeState
            )
        }
    }

    /** Skip balance-only ticks; permanent forecasts and gem actions retain all their inputs. */
    internal fun sameLabView(previous: GameState, current: GameState): Boolean =
        previous.gems == current.gems &&
            previous.prestigePoints == current.prestigePoints &&
            previous.upgradeRanks == current.upgradeRanks &&
            previous.businesses == current.businesses &&
            previous.hiredManagerIds == current.hiredManagerIds &&
            previous.transcendenceMultiplier == current.transcendenceMultiplier

    /** For a locked branch, navigate to the first rank the player can actually invest in. */
    internal fun actionablePrerequisite(nodes: List<UpgradeProgressNode>, index: Int): String? {
        if (index !in 1 until nodes.size || nodes[index].state != UpgradeNodeState.LOCKED) return null
        return (index - 1 downTo 0).firstNotNullOfOrNull { prerequisite ->
            nodes[prerequisite].takeIf { it.state == UpgradeNodeState.AVAILABLE }?.id
        }
    }

    fun overallProgress(state: GameState): Float {
        val nodes = nodes(state)
        val totalRanks = nodes.sumOf { it.maxRank }
        if (totalRanks <= 0) return 1f
        return (nodes.sumOf { it.rank }.toFloat() / totalRanks.toFloat()).coerceIn(0f, 1f)
    }

    fun masteredCount(state: GameState): Int = nodes(state).count { it.state == UpgradeNodeState.MASTERED }

    fun unlockedTier(state: GameState): Int = nodes(state)
        .filter { it.state != UpgradeNodeState.LOCKED }
        .maxOfOrNull { it.tier }
        ?: 1

    internal fun trackableId(state: GameState, id: String?): String? {
        if (id == null) return null
        val node = nodes(state).firstOrNull { it.id == id } ?: return null
        return id.takeIf { node.state == UpgradeNodeState.AVAILABLE || node.state == UpgradeNodeState.IN_PROGRESS }
    }

    internal fun resolvePurchase(state: GameState, id: String, expectedRank: Int, shownCost: Int): Upgrade? {
        val upgrade = Upgrades.catalog.firstOrNull { it.id == id } ?: return null
        if (shownCost != upgrade.gemCost || state.gems < shownCost) return null
        val node = nodes(state).firstOrNull { it.id == id } ?: return null
        if (node.rank != expectedRank || node.state == UpgradeNodeState.LOCKED || node.state == UpgradeNodeState.MASTERED) {
            return null
        }
        return upgrade
    }

    /** Preview exact effects using permanent production only; never simulate spending. */
    internal fun forecast(state: GameState, node: UpgradeProgressNode): UpgradeForecast? {
        if (node.rank >= node.maxRank || node.id == "offline") return null
        val base = if (node.id == "prestige" && state.prestigePoints == 0) state.copy(prestigePoints = 1) else state
        val next = base.copy(upgradeRanks = base.upgradeRanks + (node.id to (node.rank + 1)))
        return when (node.id) {
            "tap" -> UpgradeForecast(
                UpgradeMetric.BASE_TAP,
                base.tapValueAtIncome(baseInvestmentInGameRate(base)),
                next.tapValueAtIncome(baseInvestmentInGameRate(next)),
            )
            "income" -> {
                val current = baseInvestmentInGameRate(base)
                if (current > 0) UpgradeForecast(UpgradeMetric.BASE_INCOME, current, baseInvestmentInGameRate(next))
                else UpgradeForecast(UpgradeMetric.INCOME_FACTOR, base.globalUpgradeMultiplier, next.globalUpgradeMultiplier)
            }
            "prestige" -> UpgradeForecast(
                if (state.prestigePoints == 0) UpgradeMetric.FIRST_LEGACY else UpgradeMetric.LEGACY,
                base.prestigeMultiplier, next.prestigeMultiplier,
            )
            else -> null
        }
    }
}


internal enum class UpgradeMetric { BASE_TAP, BASE_INCOME, INCOME_FACTOR, LEGACY, FIRST_LEGACY }

internal data class UpgradeForecast(val metric: UpgradeMetric, val before: Double, val after: Double)
