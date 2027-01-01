package com.zerotoempire.game

import android.content.Context
import android.util.AtomicFile
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStoreFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.nio.file.Files
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import org.json.JSONArray

class GameRepository(context: Context) {
    private val context = context.applicationContext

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
        val lastDaily = longPreferencesKey("last_daily")
        val lastSeen = longPreferencesKey("last_seen")
        val boostEnd = longPreferencesKey("boost_end")
        val missions = stringSetPreferencesKey("claimed_missions")
        val achievements = stringSetPreferencesKey("claimed_achievements")
        val challenges = stringSetPreferencesKey("claimed_challenges")
        val campaign = stringPreferencesKey("campaign_v4")
        val challengeWeek = stringPreferencesKey("challenge_week")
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

    private val backupFile = backupFile(this.context)
    private val dataStore = sharedStore(this.context)

    suspend fun load(): Save {
        val prefs = dataStore.data.first()
        if (prefs.asMap().isEmpty()) {
            // Previous releases could replace a damaged primary save with empty preferences.
            // Recover an existing backup, or leave unreadable data for the player to retry.
            val restored = withContext(Dispatchers.IO) { readBackup(backupFile) }
            if (restored != null) {
                save(restored.state, restored.meta, restored.creditedPurchaseTokens, restored.lastSeenMillis)
                return restored
            }
        }
        val p = prefs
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
        val currentWeek = ChallengeRotation.weeklyKey()
        val storedWeek = p[Keys.challengeWeek] ?: ""
        val sameWeek = storedWeek == currentWeek

        val state = GameState(
            campaign = CampaignCodec.read(p[Keys.campaign]),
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
            lastDailyClaimEpochDay = p[Keys.lastDaily] ?: -1L,
            boostEndsAtMillis = state.boostEndsAtMillis,
            claimedMissionIds = p[Keys.missions] ?: emptySet(),
            claimedAchievementIds = p[Keys.achievements] ?: emptySet(),
            claimedChallengeIds = p[Keys.challenges] ?: emptySet(),
            challengeWeekKey = storedWeek,
            challengeWeekTapBase = if (sameWeek) (p[Keys.challengeTapBase] ?: taps).coerceIn(0L, taps) else taps,
            challengeWeekPurchaseBase = if (sameWeek) (p[Keys.challengePurchaseBase] ?: purchases).coerceIn(0L, purchases) else purchases,
            challengeWeekPrestigeBase = if (sameWeek) (p[Keys.challengePrestigeBase] ?: prestigeCount).coerceIn(0, prestigeCount) else prestigeCount,
            onboardingCompleted = p[Keys.onboarding] ?: false,
            highestEraSeen = (p[Keys.highestEra] ?: 0).coerceIn(0, EmpireEras.catalog.lastIndex),
            adsRemoved = p[Keys.adsRemoved] ?: false,
            starterPackOwned = p[Keys.starterPack] ?: false
        )
        val legacy = meta.onboardingCompleted && p[Keys.campaign]?.contains("\"journey\"") != true
        return Save(ProgressionEngine.migrate(state, legacy), meta, (p[Keys.lastSeen] ?: 0L).coerceAtLeast(0L), p[Keys.creditedPurchaseTokens] ?: emptySet())
    }

    suspend fun save(s: GameState, m: PlayerMeta, creditedPurchaseTokens: Set<String>, now: Long = System.currentTimeMillis()) = writes.withLock {
        dataStore.edit { writePreferences(it, s, m, creditedPurchaseTokens, now) }
        val backup = JSONObject(SaveTransfer.encode(s, m)).put("ledger", JSONArray(creditedPurchaseTokens))
            .put("seen", now).toString()
        withContext(Dispatchers.IO) {
            runCatching {
                val stream = backupFile.startWrite()
                try {
                    stream.write(backup.toByteArray(Charsets.UTF_8))
                    backupFile.finishWrite(stream)
                } catch (e: java.io.IOException) {
                    backupFile.failWrite(stream)
                    throw e
                }
            }
        }
    }

    /** Clears the stored save and its JSON backup (used by the explicit reset-save action). */
    suspend fun clear() {
        dataStore.edit { it.clear() }
        withContext(Dispatchers.IO) { runCatching { backupFile.delete() } }
    }

    private companion object {
        const val SAVE_NAME = "zero_empire_save_v2"
        val writes = Mutex()
        var store: DataStore<Preferences>? = null

        fun backupFile(context: Context) = AtomicFile(File(context.filesDir, "zero_empire_backup.json"))

        @Synchronized
        fun sharedStore(context: Context): DataStore<Preferences> =
            store ?: PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { corruption ->
                    // DataStore writes the replacement atomically. If the backup cannot be
                    // read, propagate the failure without touching the corrupt primary.
                    val backup = readBackup(backupFile(context)) ?: throw corruption
                    mutablePreferencesOf().apply {
                        writePreferences(this, backup.state, backup.meta,
                            backup.creditedPurchaseTokens, backup.lastSeenMillis)
                    }
                },
                produceFile = { context.preferencesDataStoreFile(SAVE_NAME) },
            ).also { store = it }

        fun readBackup(file: AtomicFile): Save? {
            val raw = try {
                file.openRead().bufferedReader().use { it.readText() }
            } catch (missing: FileNotFoundException) {
                val path = file.baseFile.toPath()
                val baseMissing = Files.notExists(path)
                val oldMissing = Files.notExists(path.resolveSibling(path.fileName.toString() + ".bak"))
                if (baseMissing && oldMissing) return null
                throw missing
            }
            val (state, meta) = SaveTransfer.decode(raw) ?: throw IOException("Unreadable local backup")
            val backup = JSONObject(raw)
            val ledger = backup.optJSONArray("ledger")
            if (backup.has("ledger") && ledger == null) throw IOException("Unreadable purchase receipts")
            val tokens = buildSet {
                if (ledger != null) for (index in 0 until ledger.length()) {
                    val token = ledger.opt(index) as? String
                    if (token.isNullOrBlank()) throw IOException("Unreadable purchase receipt")
                    add(token)
                }
            }
            return Save(state, meta, backup.optLong("seen").coerceAtLeast(0L), tokens)
        }

        fun writePreferences(
            p: MutablePreferences, s: GameState, m: PlayerMeta, creditedPurchaseTokens: Set<String>, now: Long,
        ) {
            p[Keys.campaign] = CampaignCodec.encode(s.campaign).toString()
            p[Keys.cash] = EconomyMath.finite(s.cash)
            p[Keys.lifetime] = EconomyMath.finite(s.lifetimeCash)
            p[Keys.allTimeCash] = EconomyMath.finite(maxOf(s.allTimeCash, s.lifetimeCash, s.cash))
            p[Keys.prestige] = s.prestigePoints.coerceAtLeast(0)
            p[Keys.gems] = s.gems.coerceAtLeast(0)
            p[Keys.taps] = m.totalTaps.coerceAtLeast(0L)
            p[Keys.purchases] = m.totalPurchases.coerceAtLeast(0L)
            p[Keys.prestigeCount] = m.prestigeCount.coerceAtLeast(0)
            p[Keys.streak] = m.streakDays.coerceAtLeast(0)
            p[Keys.lastDaily] = m.lastDailyClaimEpochDay
            p[Keys.lastSeen] = now.coerceAtLeast(0L)
            p[Keys.boostEnd] = s.boostEndsAtMillis.coerceAtLeast(0L)
            p[Keys.missions] = m.claimedMissionIds
            p[Keys.achievements] = m.claimedAchievementIds
            p[Keys.challenges] = m.claimedChallengeIds
            p[Keys.challengeWeek] = m.challengeWeekKey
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
    }
}
