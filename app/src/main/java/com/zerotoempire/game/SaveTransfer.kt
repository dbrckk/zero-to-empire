package com.zerotoempire.game

import org.json.JSONArray
import org.json.JSONObject

internal data class SaveImportPreview(
    val state: GameState,
    val meta: PlayerMeta,
    val documentName: String? = null,
)

/**
 * Versioned, sanitized text export/import for the local save.
 * The portable progress payload excludes transaction identifiers and the offline
 * checkpoint; the repository stores those only in its private backup envelope.
 */
object SaveTransfer {
    const val VERSION = 1
    internal const val MAX_RAW_LENGTH = 512_000

    fun encode(state: GameState, meta: PlayerMeta): String {
        val root = JSONObject()
        root.put("version", VERSION)
        root.put("cash", sanitize(state.cash))
        root.put("lifetimeCash", sanitize(state.lifetimeCash))
        root.put("allTimeCash", sanitize(maxOf(state.allTimeCash, state.lifetimeCash)))
        root.put("prestigePoints", state.prestigePoints.coerceAtLeast(0))
        root.put("gems", state.gems.coerceAtLeast(0))
        root.put("boostEndsAtMillis", state.boostEndsAtMillis.coerceAtLeast(0L))
        root.put("businessLevels", JSONArray().apply {
            state.businesses.forEach { put(it.level.coerceAtLeast(0)) }
        })
        root.put("hiredManagerIds", JSONArray().apply {
            state.hiredManagerIds.sorted().forEach { put(it) }
        })
        root.put("upgradeRanks", JSONObject().apply {
            Upgrades.catalog.forEach { upgrade ->
                put(upgrade.id, (state.upgradeRanks[upgrade.id] ?: 0).coerceIn(0, upgrade.maxRank))
            }
        })
        val m = JSONObject()
        m.put("totalTaps", meta.totalTaps.coerceAtLeast(0L))
        m.put("totalPurchases", meta.totalPurchases.coerceAtLeast(0L))
        m.put("prestigeCount", meta.prestigeCount.coerceAtLeast(0))
        m.put("streakDays", meta.streakDays.coerceAtLeast(0))
        m.put("bestDailyStreakDays", meta.dailyStreakRecord)
        m.put("lastDailyClaimEpochDay", meta.lastDailyClaimEpochDay)
        m.put("claimedMissionIds", JSONArray(meta.claimedMissionIds.toList()))
        m.put("claimedAchievementIds", JSONArray(meta.claimedAchievementIds.toList()))
        m.put("claimedChallengeIds", JSONArray(meta.claimedChallengeIds.toList()))
        m.put("challengeWeekKey", meta.challengeWeekKey)
        UpgradeProgression.trackableId(state, meta.trackedUpgradeId)?.let { m.put("trackedUpgradeId", it) }
        m.put("unclaimedPastChallengeIds", JSONArray(meta.unclaimedPastChallengeIds.toList()))
        m.put("challengeWeekTapBase", meta.challengeWeekTapBase.coerceAtLeast(0L))
        m.put("challengeWeekPurchaseBase", meta.challengeWeekPurchaseBase.coerceAtLeast(0L))
        m.put("challengeWeekPrestigeBase", meta.challengeWeekPrestigeBase.coerceAtLeast(0))
        m.put("onboardingCompleted", meta.onboardingCompleted)
        m.put("highestEraSeen", meta.highestEraSeen.coerceIn(0, EmpireEras.catalog.lastIndex))
        m.put("adsRemoved", meta.adsRemoved)
        m.put("starterPackOwned", meta.starterPackOwned)
        root.put("meta", m)
        return root.toString()
    }

    /** Returns a sanitized state/meta pair, or null when the payload is not a valid version 1 export. */
    fun decode(raw: String): Pair<GameState, PlayerMeta>? = decodeSnapshot(raw, portable = false)

    /** Clipboard and document imports must look like an export; private recovery stays tolerant. */
    internal fun inspectPortable(raw: String): SaveImportPreview? =
        decodeSnapshot(raw, portable = true)?.let { (state, meta) -> SaveImportPreview(state, meta) }

    private fun decodeSnapshot(raw: String, portable: Boolean): Pair<GameState, PlayerMeta>? {
        if (portable && raw.length > MAX_RAW_LENGTH) return null
        val text = raw.trim()
        if (text.isEmpty() || text.length > MAX_RAW_LENGTH) return null
        return runCatching {
            val root = JSONObject(text)
            if (root.optInt("version", -1) != VERSION) return null
            if (portable) {
                val levels = root.optJSONArray("businessLevels") ?: return null
                if (levels.length() !in 1..64) return null
                if ((0 until levels.length()).any { levels.optInt(it, -1) < 0 }) return null
                val cash = root.optDouble("cash", Double.NaN)
                val lifetime = root.optDouble("lifetimeCash", Double.NaN)
                if (!cash.isFinite() || cash < 0.0 || !lifetime.isFinite() || lifetime < 0.0) return null
            }
            val cash = sanitize(root.optDouble("cash", 10.0)).coerceAtLeast(0.0)
            val lifetime = sanitize(root.optDouble("lifetimeCash", 10.0)).coerceAtLeast(10.0)
            val allTime = maxOf(sanitize(root.optDouble("allTimeCash", 0.0)), lifetime, cash)
            val levels = root.optJSONArray("businessLevels")
            val businesses = defaultBusinesses().map { business ->
                business.copy(level = (levels?.optInt(business.id, 0) ?: 0).coerceAtLeast(0))
            }
            val managerIdsJson = root.optJSONArray("hiredManagerIds")
            val managerIds = mutableSetOf<Int>()
            if (managerIdsJson != null) {
                for (i in 0 until managerIdsJson.length()) {
                    val id = managerIdsJson.optInt(i, -1)
                    if (Managers.catalog.any { it.businessId == id }) managerIds += id
                }
            }
            val upgradeJson = root.optJSONObject("upgradeRanks")
            val ranks = Upgrades.catalog.associate { upgrade ->
                upgrade.id to (upgradeJson?.optInt(upgrade.id, 0) ?: 0).coerceIn(0, upgrade.maxRank)
            }
            val state = GameState(
                cash = cash.coerceAtMost(EconomyMath.MAX_VALUE),
                lifetimeCash = lifetime.coerceAtMost(EconomyMath.MAX_VALUE),
                prestigePoints = root.optInt("prestigePoints", 0).coerceAtLeast(0),
                businesses = businesses,
                hiredManagerIds = managerIds,
                upgradeRanks = ranks,
                gems = root.optInt("gems", 0).coerceAtLeast(0),
                boostEndsAtMillis = root.optLong("boostEndsAtMillis", 0L).coerceAtLeast(0L),
                allTimeCash = allTime.coerceAtMost(EconomyMath.MAX_VALUE)
            )
            val m = root.optJSONObject("meta") ?: JSONObject()
            val taps = m.optLong("totalTaps", 0L).coerceAtLeast(0L)
            val purchases = m.optLong("totalPurchases", 0L).coerceAtLeast(0L)
            val prestigeCount = m.optInt("prestigeCount", 0).coerceAtLeast(0)
            val meta = PlayerMeta(
                gems = state.gems,
                totalTaps = taps,
                totalPurchases = purchases,
                prestigeCount = prestigeCount,
                streakDays = m.optInt("streakDays", 0).coerceAtLeast(0),
                bestDailyStreakDays = m.optInt("bestDailyStreakDays", 0).coerceAtLeast(0),
                lastDailyClaimEpochDay = m.optLong("lastDailyClaimEpochDay", -1L),
                boostEndsAtMillis = state.boostEndsAtMillis,
                claimedMissionIds = stringSet(m, "claimedMissionIds"),
                claimedAchievementIds = stringSet(m, "claimedAchievementIds"),
                claimedChallengeIds = stringSet(m, "claimedChallengeIds"),
                challengeWeekKey = m.optString("challengeWeekKey", ""),
                trackedUpgradeId = UpgradeProgression.trackableId(state, m.optString("trackedUpgradeId", "")),
                unclaimedPastChallengeIds = stringSet(m, "unclaimedPastChallengeIds")
                    .filterTo(mutableSetOf()) { ChallengeRotation.pastRewardGems(it) != null },
                challengeWeekTapBase = m.optLong("challengeWeekTapBase", 0L).coerceIn(0L, taps),
                challengeWeekPurchaseBase = m.optLong("challengeWeekPurchaseBase", 0L).coerceIn(0L, purchases),
                challengeWeekPrestigeBase = m.optInt("challengeWeekPrestigeBase", 0).coerceIn(0, prestigeCount),
                onboardingCompleted = m.optBoolean("onboardingCompleted", false),
                highestEraSeen = m.optInt("highestEraSeen", 0).coerceIn(0, EmpireEras.catalog.lastIndex),
                adsRemoved = m.optBoolean("adsRemoved", false),
                starterPackOwned = m.optBoolean("starterPackOwned", false)
            )
            state to meta
        }.getOrNull()
    }

    private fun stringSet(obj: JSONObject, key: String): Set<String> {
        val array = obj.optJSONArray(key) ?: return emptySet()
        val result = mutableSetOf<String>()
        for (i in 0 until array.length()) {
            val value = array.optString(i, "")
            if (value.isNotEmpty()) result += value
        }
        return result
    }

    private fun sanitize(value: Double): Double =
        if (value.isFinite() && value >= 0.0) value.coerceAtMost(EconomyMath.MAX_VALUE) else 0.0
}
