package com.zerotoempire.game

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.io.FileNotFoundException
import java.io.File

private val recoveryRequiredKey = booleanPreferencesKey("recovery_required")

private val Context.gameDataStore by preferencesDataStore(
    name = "zero_empire_save_v2",
    // Remember corruption across retries and restarts. Empty preferences alone
    // are otherwise indistinguishable from a genuine first installation.
    corruptionHandler = ReplaceFileCorruptionHandler { preferencesOf(recoveryRequiredKey to true) }
)

class GameRepository(private val context: Context) {
    private object Keys {
        val cash = doublePreferencesKey("cash")
        val lifetime = doublePreferencesKey("lifetime")
        val allTimeCash = doublePreferencesKey("all_time_cash")
        val prestige = intPreferencesKey("prestige")
        val gems = intPreferencesKey("gems")
        val taps = longPreferencesKey("taps")
        val purchases = longPreferencesKey("purchases")
        val prestigeCount = intPreferencesKey("prestige_count")
        val streak = intPreferencesKey("streak")
        val bestDailyStreak = intPreferencesKey("daily_streak_best")
        val lastDaily = longPreferencesKey("last_daily")
        val lastSeen = longPreferencesKey("last_seen")
        val boostEnd = longPreferencesKey("boost_end")
        val missions = stringSetPreferencesKey("claimed_missions")
        val achievements = stringSetPreferencesKey("claimed_achievements")
        val challenges = stringSetPreferencesKey("claimed_challenges")
        val challengeWeek = stringPreferencesKey("challenge_week")
        val pastChallengeRewards = stringSetPreferencesKey("unclaimed_past_challenges")
        val trackedUpgrade = stringPreferencesKey("tracked_upgrade")
        val challengeTapBase = longPreferencesKey("challenge_tap_base")
        val challengePurchaseBase = longPreferencesKey("challenge_purchase_base")
        val challengePrestigeBase = intPreferencesKey("challenge_prestige_base")
        val onboarding = booleanPreferencesKey("onboarding_completed")
        val highestEra = intPreferencesKey("highest_era_seen")
        val adsRemoved = booleanPreferencesKey("ads_removed")
        val starterPack = booleanPreferencesKey("starter_pack_owned")
        val creditedPurchaseTokens = stringSetPreferencesKey("credited_purchase_tokens")
        fun level(id: Int) = intPreferencesKey("business_${id}_level")
        fun manager(id: Int) = booleanPreferencesKey("manager_$id")
        fun upgrade(id: String) = intPreferencesKey("upgrade_$id")
    }

    data class Save(val state: GameState, val meta: PlayerMeta, val lastSeenMillis: Long, val creditedPurchaseTokens: Set<String>)

    private val saveLock = Mutex()
    private val backupFile = AtomicFile(File(context.filesDir, "zero_empire_backup.json"))

    // The local checkpoint includes bookkeeping deliberately excluded from clipboard exports.
    private fun readBackup(raw: String): Save? {
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        if (!root.has("privateBackupVersion")) {
            val (state, meta) = SaveTransfer.decode(raw) ?: return null
            return Save(state, meta, 0L, emptySet())
        }
        if (root.optInt("privateBackupVersion") != 1) return null
        val (state, meta) = SaveTransfer.decode(root.optString("progress")) ?: return null
        val tokens = root.optJSONArray("creditedPurchases") ?: return null
        val ledger = buildSet {
            for (i in 0 until tokens.length()) {
                tokens.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
            }
        }
        return Save(state, meta, root.optLong("lastSeenMillis", 0L).coerceAtLeast(0L), ledger)
    }

    suspend fun load(): Save {
        val p = context.gameDataStore.data.first()
        val recoveryRequired = p[recoveryRequiredKey] == true
        if (recoveryRequired || p.asMap().isEmpty()) {
            val rawBackup = withContext(Dispatchers.IO) {
                try {
                    backupFile.readFully().toString(Charsets.UTF_8)
                } catch (missing: FileNotFoundException) {
                    // A missing file is normal only for a fresh installation.
                    if (recoveryRequired || backupFile.baseFile.exists()) throw missing
                    null
                }
            }
            if (rawBackup != null) {
                val restored = readBackup(rawBackup) ?: throw IOException("Local checkpoint unreadable")
                save(restored.state, restored.meta, restored.creditedPurchaseTokens, restored.lastSeenMillis)
                return restored
            }
        }
        val businesses = defaultBusinesses().map { business ->
            business.copy(level = (p[Keys.level(business.id)] ?: 0).coerceAtLeast(0))
        }
        val managers = Managers.catalog.filter { p[Keys.manager(it.businessId)] == true }.map { it.businessId }.toSet()
        val upgrades = Upgrades.catalog.associate { upgrade ->
            upgrade.id to (p[Keys.upgrade(upgrade.id)] ?: 0).coerceIn(0, upgrade.maxRank)
        }
        val rawCash = p[Keys.cash] ?: 10.0
        val rawLifetime = p[Keys.lifetime] ?: 10.0
        val cash = if (rawCash.isFinite() && rawCash >= 0.0) rawCash.coerceAtMost(EconomyMath.MAX_VALUE) else 10.0
        val lifetime = if (rawLifetime.isFinite() && rawLifetime >= 0.0) rawLifetime.coerceIn(10.0, EconomyMath.MAX_VALUE) else maxOf(10.0, cash)
        val rawAllTime = p[Keys.allTimeCash] ?: 0.0
        val storedAllTime = if (rawAllTime.isFinite() && rawAllTime >= 0.0) rawAllTime.coerceAtMost(EconomyMath.MAX_VALUE) else 0.0
        val allTime = maxOf(storedAllTime, lifetime, cash)
        val gems = (p[Keys.gems] ?: 0).coerceAtLeast(0)
        val taps = (p[Keys.taps] ?: 0L).coerceAtLeast(0L)
        val purchases = (p[Keys.purchases] ?: 0L).coerceAtLeast(0L)
        val prestigeCount = (p[Keys.prestigeCount] ?: 0).coerceAtLeast(0)
        val storedWeek = p[Keys.challengeWeek] ?: ""

        val state = GameState(
            cash = cash,
            lifetimeCash = maxOf(lifetime, cash),
            prestigePoints = (p[Keys.prestige] ?: 0).coerceAtLeast(0),
            businesses = businesses,
            hiredManagerIds = managers,
            upgradeRanks = upgrades,
            gems = gems,
            boostEndsAtMillis = (p[Keys.boostEnd] ?: 0L).coerceAtLeast(0L),
            allTimeCash = allTime
        )
        val meta = PlayerMeta(
            gems = gems,
            totalTaps = taps,
            totalPurchases = purchases,
            prestigeCount = prestigeCount,
            streakDays = (p[Keys.streak] ?: 0).coerceAtLeast(0),
            bestDailyStreakDays = (p[Keys.bestDailyStreak] ?: 0).coerceAtLeast(0),
            lastDailyClaimEpochDay = p[Keys.lastDaily] ?: -1L,
            boostEndsAtMillis = state.boostEndsAtMillis,
            claimedMissionIds = p[Keys.missions] ?: emptySet(),
            claimedAchievementIds = p[Keys.achievements] ?: emptySet(),
            claimedChallengeIds = p[Keys.challenges] ?: emptySet(),
            unclaimedPastChallengeIds = p[Keys.pastChallengeRewards] ?: emptySet(),
            trackedUpgradeId = UpgradeProgression.trackableId(state, p[Keys.trackedUpgrade]),
            challengeWeekKey = storedWeek,
            challengeWeekTapBase = (p[Keys.challengeTapBase] ?: taps).coerceIn(0L, taps),
            challengeWeekPurchaseBase = (p[Keys.challengePurchaseBase] ?: purchases).coerceIn(0L, purchases),
            challengeWeekPrestigeBase = (p[Keys.challengePrestigeBase] ?: prestigeCount).coerceIn(0, prestigeCount),
            onboardingCompleted = p[Keys.onboarding] ?: false,
            highestEraSeen = (p[Keys.highestEra] ?: 0).coerceIn(0, EmpireEras.catalog.lastIndex),
            adsRemoved = p[Keys.adsRemoved] ?: false,
            starterPackOwned = p[Keys.starterPack] ?: false
        )
        return Save(state, meta, (p[Keys.lastSeen] ?: 0L).coerceAtLeast(0L), p[Keys.creditedPurchaseTokens] ?: emptySet())
    }

    suspend fun save(
        s: GameState,
        m: PlayerMeta,
        creditedPurchaseTokens: Set<String>,
        now: Long = System.currentTimeMillis(),
        requireBackup: Boolean = false
    ) = saveLock.withLock {
        context.gameDataStore.edit { p ->
            p.remove(recoveryRequiredKey)
            p[Keys.cash] = EconomyMath.finite(s.cash)
            p[Keys.lifetime] = EconomyMath.finite(s.lifetimeCash)
            p[Keys.allTimeCash] = EconomyMath.finite(maxOf(s.allTimeCash, s.lifetimeCash, s.cash))
            p[Keys.prestige] = s.prestigePoints.coerceAtLeast(0)
            p[Keys.gems] = s.gems.coerceAtLeast(0)
            p[Keys.taps] = m.totalTaps.coerceAtLeast(0L)
            p[Keys.purchases] = m.totalPurchases.coerceAtLeast(0L)
            p[Keys.prestigeCount] = m.prestigeCount.coerceAtLeast(0)
            p[Keys.streak] = m.streakDays.coerceAtLeast(0)
            p[Keys.bestDailyStreak] = m.dailyStreakRecord
            p[Keys.lastDaily] = m.lastDailyClaimEpochDay
            p[Keys.lastSeen] = now.coerceAtLeast(0L)
            p[Keys.boostEnd] = s.boostEndsAtMillis.coerceAtLeast(0L)
            p[Keys.missions] = m.claimedMissionIds
            p[Keys.achievements] = m.claimedAchievementIds
            p[Keys.challenges] = m.claimedChallengeIds
            p[Keys.challengeWeek] = m.challengeWeekKey
            p[Keys.pastChallengeRewards] = m.unclaimedPastChallengeIds
            val trackedUpgrade = UpgradeProgression.trackableId(s, m.trackedUpgradeId)
            if (trackedUpgrade == null) p.remove(Keys.trackedUpgrade)
            else p[Keys.trackedUpgrade] = trackedUpgrade
            p[Keys.challengeTapBase] = m.challengeWeekTapBase.coerceAtLeast(0L)
            p[Keys.challengePurchaseBase] = m.challengeWeekPurchaseBase.coerceAtLeast(0L)
            p[Keys.challengePrestigeBase] = m.challengeWeekPrestigeBase.coerceAtLeast(0)
            p[Keys.onboarding] = m.onboardingCompleted
            p[Keys.highestEra] = m.highestEraSeen.coerceIn(0, EmpireEras.catalog.lastIndex)
            p[Keys.adsRemoved] = m.adsRemoved
            p[Keys.starterPack] = m.starterPackOwned
            p[Keys.creditedPurchaseTokens] = creditedPurchaseTokens
            s.businesses.forEach { p[Keys.level(it.id)] = it.level.coerceAtLeast(0) }
            Managers.catalog.forEach { p[Keys.manager(it.businessId)] = it.businessId in s.hiredManagerIds }
            Upgrades.catalog.forEach { upgrade -> p[Keys.upgrade(upgrade.id)] = (s.upgradeRanks[upgrade.id] ?: 0).coerceIn(0, upgrade.maxRank) }
        }
        withContext(Dispatchers.IO) {
            val checkpoint = JSONObject()
                .put("privateBackupVersion", 1)
                .put("progress", SaveTransfer.encode(s, m))
                .put("lastSeenMillis", now.coerceAtLeast(0L))
                .put("creditedPurchases", JSONArray(creditedPurchaseTokens.toList()))
            val bytes = checkpoint.toString().toByteArray(Charsets.UTF_8)
            try {
                val stream = backupFile.startWrite()
                try {
                    stream.write(bytes)
                    backupFile.finishWrite(stream)
                } catch (error: IOException) {
                    backupFile.failWrite(stream)
                    throw error
                }
                if (requireBackup && !backupFile.readFully().contentEquals(bytes)) {
                    throw IOException("Local backup confirmation failed")
                }
            } catch (error: IOException) {
                if (requireBackup) throw error
                // DataStore has already committed the full snapshot. Keep the older backup intact.
                Log.w("ZeroEmpireSave", "Local backup write failed")
            }
        }
    }
}
