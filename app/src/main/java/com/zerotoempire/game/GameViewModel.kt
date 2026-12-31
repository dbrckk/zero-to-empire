package com.zerotoempire.game

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.random.Random

class GameViewModel(application: Application) : AndroidViewModel(application) {
    val videoClock = InterstitialFrequencyStore(application)
    val naturalBreaks = MutableSharedFlow<NaturalBreakPoint>(extraBufferCapacity = 1)
    val ready = MutableStateFlow(false)
    private val repository = GameRepository(application.applicationContext)

    private val _state = MutableStateFlow(GameState())
    val state: StateFlow<GameState> = _state.asStateFlow()
    private val _meta = MutableStateFlow(PlayerMeta())
    val meta: StateFlow<PlayerMeta> = _meta.asStateFlow()
    private val _offlineReward = MutableStateFlow<OfflineReward?>(null)
    val offlineReward: StateFlow<OfflineReward?> = _offlineReward.asStateFlow()
    private val _celebration = MutableStateFlow<MajorCelebration?>(null)
    val celebration: StateFlow<MajorCelebration?> = _celebration.asStateFlow()
    private val _buyMode = MutableStateFlow(BuyMode.X1)
    val buyMode: StateFlow<BuyMode> = _buyMode.asStateFlow()
    private val _rewardedRequests = MutableSharedFlow<RewardPlacement>(extraBufferCapacity = 1)
    val rewardedRequests: SharedFlow<RewardPlacement> = _rewardedRequests.asSharedFlow()
    private val _goldenOrb = MutableStateFlow<GoldenOrb?>(null)
    val goldenOrb: StateFlow<GoldenOrb?> = _goldenOrb.asStateFlow()
    private val _goldenOrbReward = MutableStateFlow<GoldenOrbReward?>(null)
    val goldenOrbReward: StateFlow<GoldenOrbReward?> = _goldenOrbReward.asStateFlow()
    private val _manualPurchaseCue = MutableStateFlow(0L)
    val manualPurchaseCue: StateFlow<Long> = _manualPurchaseCue.asStateFlow()
    private var orbSequence = 0
    private var orbRewardJob: Job? = null

    private var loaded = false
    private var saveJob: Job? = null
    private var saveDirty = false
    @Volatile private var appForeground = true
    @Volatile private var resetTickClock = true
    private var backgroundedAtMillis: Long = 0L
    private val offlineRewardAdGate = RewardRequestGate()
    private val profitBoostAdGate = RewardRequestGate()
    private var purchaseCreditLedger = PurchaseCreditLedger()

    init {
        viewModelScope.launch {
            val save = repository.load()
            purchaseCreditLedger = PurchaseCreditLedger(save.creditedPurchaseTokens)
            var restored = save.state
            val reward = OfflineProgress.calculate(restored, save.lastSeenMillis)
            if (reward.eligible) {
                restored = restored.copy(
                    cash = EconomyMath.safeAdd(restored.cash, reward.cash),
                    lifetimeCash = EconomyMath.safeAdd(restored.lifetimeCash, reward.cash)
                )
                _offlineReward.value = reward
            }
            _state.value = restored
            val eraIndex = EmpireEras.current(restored.eraLifetimeCash).index
            _meta.value = save.meta.copy(gems = restored.gems, boostEndsAtMillis = restored.boostEndsAtMillis, highestEraSeen = maxOf(save.meta.highestEraSeen, eraIndex))
            loaded = true
            ready.value = true
            ensureChallengeWeek()
            if (appForeground) persistNow()

            launch {
                var previousTickNanos = SystemClock.elapsedRealtimeNanos()
                while (true) {
                    delay(250L)
                    val nowNanos = SystemClock.elapsedRealtimeNanos()
                    if (!appForeground || resetTickClock) {
                        previousTickNanos = nowNanos
                        resetTickClock = false
                        continue
                    }
                    val elapsedSeconds = (nowNanos - previousTickNanos).coerceAtLeast(0L) / 1_000_000_000.0
                    previousTickNanos = nowNanos
                    val s = _state.value
                    if (_meta.value.onboardingCompleted && _celebration.value == null && _offlineReward.value == null)
                        videoClock.tick((elapsedSeconds * 1000).toLong())
                    val gain = EconomyMath.finite(s.incomePerSecond * elapsedSeconds)
                    if (gain > 0.0) {
                        val updated = s.copy(
                            cash = EconomyMath.safeAdd(s.cash, gain),
                            lifetimeCash = EconomyMath.safeAdd(s.lifetimeCash, gain)
                        )
                        _state.value = updated
                        checkEraUnlock(updated)
                        autoInvest()
                    }
                }
            }
            launch {
                while (true) {
                    delay(30_000L)
                    if (appForeground) {
                        ensureChallengeWeek()
                        persistNow()
                    }
                }
            }
            launch { goldenOrbLoop() }
        }
    }

    private suspend fun goldenOrbLoop() {
        while (true) {
            delay(46_000L + Random.nextLong(0L, 24_000L))
            if (!appForeground || _state.value.incomePerSecond <= 0.0 || _goldenOrb.value != null) continue
            val roll = Random.nextInt(100)
            val kind = when {
                roll < 45 -> GoldenOrbKind.CASH_SURGE
                roll < 80 -> GoldenOrbKind.PROFIT_BOOST
                else -> GoldenOrbKind.GEM_DROP
            }
            orbSequence += 1
            val orb = GoldenOrb(
                id = orbSequence,
                kind = kind,
                spot = Random.nextInt(4),
                expiresAtMillis = System.currentTimeMillis() + 14_000L,
            )
            _goldenOrb.value = orb
            viewModelScope.launch {
                delay(14_200L)
                if (_goldenOrb.value?.id == orb.id) _goldenOrb.value = null
            }
        }
    }

    fun claimGoldenOrb() {
        val orb = _goldenOrb.value ?: return
        _goldenOrb.value = null
        if (System.currentTimeMillis() > orb.expiresAtMillis) return
        ensureChallengeWeek()
        val c = _state.value.campaign
        updateCampaign(c.copy(orbs = c.orbs + 1, weeklyOrbs = c.weeklyOrbs + 1))
        val s = _state.value
        val reward = when (orb.kind) {
            GoldenOrbKind.CASH_SURGE -> {
                val bonus = EconomyMath.finite(maxOf(10.0, s.incomePerSecond * 45.0))
                _state.value = s.copy(
                    cash = EconomyMath.safeAdd(s.cash, bonus),
                    lifetimeCash = EconomyMath.safeAdd(s.lifetimeCash, bonus),
                )
                GoldenOrbReward(GoldenOrbKind.CASH_SURGE, amount = bonus)
            }
            GoldenOrbKind.PROFIT_BOOST -> {
                activateProfitBoost(5)
                GoldenOrbReward(GoldenOrbKind.PROFIT_BOOST, minutes = 5)
            }
            GoldenOrbKind.GEM_DROP -> {
                val gems = 3 + EmpireEras.current(s.eraLifetimeCash).index / 2
                _state.value = s.copy(gems = safeGemAdd(s.gems, gems))
                syncMetaCurrency()
                GoldenOrbReward(GoldenOrbKind.GEM_DROP, gems = gems)
            }
        }
        _goldenOrbReward.value = reward
        scheduleSave()
        orbRewardJob?.cancel()
        orbRewardJob = viewModelScope.launch {
            delay(6_000L)
            if (_goldenOrbReward.value == reward) _goldenOrbReward.value = null
        }
    }

    fun onAppBackgrounded(nowMillis: Long = System.currentTimeMillis()) {
        if (!appForeground) return
        appForeground = false
        resetTickClock = true
        backgroundedAtMillis = nowMillis
        if (loaded) {
            val stateSnapshot = _state.value
            val metaSnapshot = _meta.value
            viewModelScope.launch {
                repository.save(stateSnapshot, metaSnapshot, purchaseCreditLedger.snapshot(), nowMillis)
                // Do not clear saveDirty here: a foreground mutation may have arrived
                // while this background snapshot was being written. The foreground
                // coalescing worker owns that flag and will persist the newer state.
            }
        }
    }

    fun onAppForegrounded(nowMillis: Long = System.currentTimeMillis()) {
        if (appForeground) return
        val startedAt = backgroundedAtMillis
        backgroundedAtMillis = 0L
        appForeground = true
        resetTickClock = true
        if (!loaded || startedAt <= 0L || nowMillis <= startedAt) return

        videoClock.resume(nowMillis - startedAt)
        ensureChallengeWeek()
        val reward = OfflineProgress.calculate(_state.value, startedAt, nowMillis)
        if (reward.eligible) {
            val updated = _state.value.copy(
                cash = EconomyMath.safeAdd(_state.value.cash, reward.cash),
                lifetimeCash = EconomyMath.safeAdd(_state.value.lifetimeCash, reward.cash)
            )
            _state.value = updated
            _offlineReward.value = reward
            checkEraUnlock(updated)
            scheduleSave()
        }
    }

    fun setBuyMode(mode: BuyMode) { _buyMode.value = mode }
    fun completeOnboarding() { if (!_meta.value.onboardingCompleted) { _meta.value = _meta.value.copy(onboardingCompleted = true); scheduleSave() } }
    fun dismissCelebration() {
        val item = _celebration.value ?: return
        _celebration.value = null
        if (appForeground) item.breakPoint()?.let { naturalBreaks.tryEmit(it) }
    }
    fun dismissOfflineReward() {
        offlineRewardAdGate.release()
        _offlineReward.value = null
    }
    fun requestDoubleOfflineAd() {
        if (_rewardedRequests.subscriptionCount.value == 0 || _offlineReward.value?.eligible != true || !offlineRewardAdGate.request()) return
        if (!_rewardedRequests.tryEmit(RewardPlacement.DOUBLE_OFFLINE_EARNINGS)) offlineRewardAdGate.release()
    }
    fun onRewardedUnavailable(placement: RewardPlacement) {
        when (placement) {
            RewardPlacement.DOUBLE_OFFLINE_EARNINGS -> offlineRewardAdGate.release()
            RewardPlacement.PROFIT_BOOST -> profitBoostAdGate.release()
            else -> pendingVideo = null
        }
    }
    fun requestProfitBoostAd() {
        if (_rewardedRequests.subscriptionCount.value == 0 || !profitBoostAdGate.request()) return
        if (!_rewardedRequests.tryEmit(RewardPlacement.PROFIT_BOOST)) profitBoostAdGate.release()
    }
    fun canClaimDaily(): Boolean = _meta.value.lastDailyClaimEpochDay != LocalDate.now().toEpochDay()

    fun ensureChallengeWeek() {
        val key = ChallengeRotation.weeklyKey()
        val m = _meta.value
        val today = LocalDate.now().toEpochDay()
        val c = _state.value.campaign
        if (today != c.day || m.challengeWeekKey != key) {
            val rank = DynastyProgression.status(_state.value, m).rank.level
            val daily = if (today == c.day) c else c.copy(day = today, taps = m.totalTaps,
                levels = m.totalPurchases, orbs = 0, collected = 0, tier = 1 + rank / 20)
            updateCampaign(if (m.challengeWeekKey == key) daily else daily.copy(
                weekRank = rank, weeklyOrbs = 0, weeklyChests = 0))
        }
        if (m.challengeWeekKey == key) return
        _meta.value = m.copy(
            challengeWeekKey = key, claimedChallengeIds = emptySet(),
            challengeWeekTapBase = m.totalTaps,
            challengeWeekPurchaseBase = m.totalPurchases,
            challengeWeekPrestigeBase = m.prestigeCount
        )
        scheduleSave()
    }

    fun claimDaily(): RewardDay? {
        val today = LocalDate.now().toEpochDay(); val meta = _meta.value
        if (meta.lastDailyClaimEpochDay == today) return null
        val nextStreak = if (meta.lastDailyClaimEpochDay == today - 1) meta.streakDays + 1 else 1
        val reward = LoginCalendar.rewardFor(nextStreak); val s = _state.value
        val boostBase = maxOf(System.currentTimeMillis(), s.boostEndsAtMillis)
        val boostEnd = if (reward.multiplierMinutes > 0) boostBase + reward.multiplierMinutes * s.campaign.boostMinute else s.boostEndsAtMillis
        val newGems = safeGemAdd(s.gems, reward.gems)
        _state.value = s.copy(gems = newGems, boostEndsAtMillis = boostEnd)
        updateCampaign(s.campaign.copy(bestStreak = maxOf(nextStreak, s.campaign.bestStreak)))
        _meta.value = meta.copy(gems = newGems, streakDays = nextStreak, lastDailyClaimEpochDay = today, boostEndsAtMillis = boostEnd)
        _celebration.value = MajorCelebration(
            title = "DAILY DROP",
            subtitle = "+${reward.gems} gems",
            icon = "★",
            accent = "DAILY",
            copyId = "daily_drop",
            copyParams = listOf(reward.gems.toString(), reward.multiplierMinutes.toString()),
        )
        scheduleSave(); return reward
    }

    fun missions(): List<Mission> = Progression.missions(_state.value, _meta.value)
    fun achievements(): List<Achievement> = Progression.achievements(_state.value, _meta.value)
    fun challenges(): List<TimedChallenge> { ensureChallengeWeek(); return ChallengeRotation.current(_state.value, _meta.value) }

    fun claimMission(id: String): Boolean { val m=missions().firstOrNull{it.id==id}?:return false; if(!m.completed||m.claimed)return false; val g=safeGemAdd(_state.value.gems,m.rewardGems);_state.value=_state.value.copy(gems=g); _meta.value=_meta.value.copy(gems=g,claimedMissionIds=_meta.value.claimedMissionIds+id); scheduleSave(); return true }
    fun claimAchievement(id: String):Boolean { val a=achievements().firstOrNull{it.id==id}?:return false; if(!a.unlocked||a.claimed)return false; val g=safeGemAdd(_state.value.gems,a.rewardGems);_state.value=_state.value.copy(gems=g); _meta.value=_meta.value.copy(gems=g,claimedAchievementIds=_meta.value.claimedAchievementIds+id); scheduleSave(); return true }
    fun claimAllMissions(): Int {
        val ids = missions().filter { it.completed && !it.claimed }.map { it.id }
        return ids.count { claimMission(it) }
    }

    fun claimAllAchievements(): Int {
        val ids = achievements().filter { it.unlocked && !it.claimed }.map { it.id }
        return ids.count { claimAchievement(it) }
    }

    fun claimAllChallenges(): Int {
        val ids = challenges().filter { it.completed && !it.claimed }.map { it.id }
        return ids.count { claimChallenge(it) }
    }

    fun claimChallenge(id: String): Boolean {
        val week = challenges()
        val challenge = week.firstOrNull { it.id == id } ?: return false
        if (!challenge.completed || challenge.claimed) return false
        val bonus = week.all { it.claimed || it.id == id }
        val gems = challenge.rewardGems + if (bonus) 50 else 0
        if (bonus) activateProfitBoost(15)
        grantGems(gems)
        _meta.value = _meta.value.copy(claimedChallengeIds = _meta.value.claimedChallengeIds + id)
        _celebration.value = MajorCelebration("CHALLENGE COMPLETE", "+$gems gems earned", "★", "WEEKLY",
            copyId = "challenge_complete", copyParams = listOf(gems.toString()))
        scheduleSave()
        return true
    }

    fun applyEntitlements(
        products: Set<StoreProduct>,
        authoritativePermanentEntitlements: Boolean = false
    ) {
        val hadStarter = _meta.value.starterPackOwned
        val hasRemoveAds = PurchaseRecovery.permanentOwned(
            StoreProduct.REMOVE_ADS,
            _meta.value.adsRemoved,
            products,
            authoritativePermanentEntitlements
        )
        val hasStarter = PurchaseRecovery.permanentOwned(
            StoreProduct.STARTER_PACK,
            hadStarter,
            products,
            authoritativePermanentEntitlements
        )
        _meta.value = _meta.value.copy(adsRemoved = hasRemoveAds, starterPackOwned = hasStarter)
        scheduleSave()
    }

    fun persistPurchase(product: StoreProduct, token: String, done: (Boolean) -> Unit) {
        if (!loaded || token.isBlank()) return done(false)
        viewModelScope.launch {
            applyPurchase(product, token)
            done(runCatching { persistNow() }.isSuccess)
        }
    }

    fun applyPurchase(product: StoreProduct, transactionId: String) {
        if (!purchaseCreditLedger.claim(transactionId)) return
        when (product) {
            StoreProduct.REMOVE_ADS -> _meta.value = _meta.value.copy(adsRemoved = true)
            StoreProduct.STARTER_PACK -> if (!_meta.value.starterPackOwned) { _state.value = _state.value.copy(gems = safeGemAdd(_state.value.gems, 250)); _meta.value = _meta.value.copy(gems = _state.value.gems, starterPackOwned = true); activateProfitBoost(30) }
            StoreProduct.GEM_PACK_SMALL -> grantGems(120)
            StoreProduct.GEM_PACK_MEDIUM -> grantGems(650)
        }
        _celebration.value = MajorCelebration("PURCHASE COMPLETE", "Your empire has been upgraded.", "◆", "STORE", copyId = "purchase_complete")
        scheduleSave()
    }

    fun rewardDoubleOffline() {
        if (!offlineRewardAdGate.consume()) return
        val reward = _offlineReward.value ?: return
        if (!reward.eligible) return
        _state.value = _state.value.copy(
            cash = EconomyMath.safeAdd(_state.value.cash, reward.cash),
            lifetimeCash = EconomyMath.safeAdd(_state.value.lifetimeCash, reward.cash)
        )
        _offlineReward.value = null
        _celebration.value = MajorCelebration("OFFLINE PROFITS ×2", "+${EmpireNumberFormat.compact(reward.cash)} bonus cash", "⚡", "REWARDED", copyId = "offline_double", copyParams = listOf(EmpireNumberFormat.compact(reward.cash)))
        scheduleSave()
    }
    fun rewardProfitBoost() {
        if (!profitBoostAdGate.consume()) return
        activateProfitBoost(10)
        _celebration.value = MajorCelebration("OVERDRIVE ACTIVE", "All profits doubled for 10 minutes.", "⚡", "REWARDED", copyId = "overdrive")
    }

    fun tap() {
        ensureChallengeWeek()
        val s=_state.value
        val u=s.copy(
            cash=EconomyMath.safeAdd(s.cash,s.tapValue),
            lifetimeCash=EconomyMath.safeAdd(s.lifetimeCash,s.tapValue)
        )
        _state.value=u; _meta.value=_meta.value.copy(totalTaps=(_meta.value.totalTaps+1).coerceAtLeast(_meta.value.totalTaps)); checkEraUnlock(u); scheduleSave()
    }

    fun buy(id: Int) { buyBulk(id, _buyMode.value) }
    fun bulkQuote(id: Int, mode: BuyMode = _buyMode.value): BulkQuote { val s = _state.value; val b = s.businesses.firstOrNull { it.id == id } ?: return BulkQuote(0, 0.0); return BulkPurchase.quote(b, s.cash, mode) }

    fun buyBulk(id: Int, mode: BuyMode): BulkQuote {
        ensureChallengeWeek()
        val s = _state.value; val b = s.businesses.firstOrNull { it.id == id } ?: return BulkQuote(0, 0.0)
        val quote = BulkPurchase.quote(b, s.cash, mode); if (!quote.valid || quote.totalCost > s.cash) return BulkQuote(0, 0.0)
        val newLevel = if (b.level > Int.MAX_VALUE - quote.count) Int.MAX_VALUE else b.level + quote.count
        val actualCount = newLevel - b.level
        if (actualCount <= 0) return BulkQuote(0, 0.0)
        val actualCost = if (actualCount == quote.count) quote.totalCost else BulkPurchase.cost(b, actualCount)
        val updatedBusiness = b.copy(level = newLevel)
        _state.value = s.copy(cash = (s.cash - actualCost).coerceAtLeast(0.0), businesses = s.businesses.map { if (it.id == id) updatedBusiness else it })
        _meta.value = _meta.value.copy(totalPurchases = safeLongAdd(_meta.value.totalPurchases, actualCount.toLong()))
        _manualPurchaseCue.value = _manualPurchaseCue.value + 1
        val crossed = BulkPurchase.crossedMilestones(b.level, newLevel)
        if (crossed.isNotEmpty()) {
            val top = crossed.last()
            val rewards = crossed.map(RewardChest::milestone)
            val chest = ChestReward(rewards.sumOf { it.gems }, rewards.sumOf { it.boostMinutes }, rewards.last().label)
            updateCampaign(s.campaign.copy(weeklyChests = s.campaign.weeklyChests + crossed.size))
            val after = _state.value
            val newGems = safeGemAdd(after.gems, chest.gems)
            val boostBase = maxOf(System.currentTimeMillis(), after.boostEndsAtMillis)
            val boostEnd = boostBase + chest.boostMinutes * after.campaign.boostMinute
            _state.value = after.copy(gems = newGems, boostEndsAtMillis = boostEnd)
            _meta.value = _meta.value.copy(gems = newGems, boostEndsAtMillis = boostEnd)
            _celebration.value = MajorCelebration(
                "POWER SPIKE ×${GameEconomy.milestoneMultiplier(top).toInt()}",
                "${b.name} LV $top • +${chest.gems} gems • +${chest.boostMinutes} min ×2",
                "◆",
                "MILESTONE",
                businessId = id,
                businessLevel = top,
                copyId = "power_spike",
                copyParams = listOf(
                    GameEconomy.milestoneMultiplier(top).toInt().toString(),
                    chest.gems.toString(),
                    chest.boostMinutes.toString()
                )
            )
        } else if (actualCount >= 10) _celebration.value = MajorCelebration("MASS EXPANSION", "+$actualCount ${b.name} levels", "▲", "EXPANSION", businessId = id, copyId = "mass_expansion", copyParams = listOf(actualCount.toString()))
        scheduleSave(); return BulkQuote(actualCount, actualCost)
    }

    /**
     * Les managers réinvestissent seulement l'excédent :
     * - on garde de quoi acheter le prochain business non possédé ;
     * - on exige deux fois le coût suivant pour ne pas vider la trésorerie ;
     * - on s'arrête juste avant un palier pour laisser le joueur déclencher le coffre.
     */
    private fun autoInvest() {
        val s = _state.value
        if (!GameSettings.state.value.autoInvestEnabled) return
        val c = s.campaign
        val rank = DynastyProgression.status(s, _meta.value).rank.level
        fun allowed(id: Int) = rank < 20 || c.excluded and (1 shl id) == 0
        val goal = s.businesses.getOrNull(c.savingFor)
        val goalCost = when {
            goal == null -> 0.0
            c.savingManager && goal.id !in s.hiredManagerIds -> s.hireCost(Managers.catalog[goal.id])
            !c.savingManager && goal.level == 0 -> goal.nextCost
            else -> 0.0
        }
        val strategy = if (rank >= 5) c.strategy else Strategy.BALANCED
        val savings = maxOf(goalCost, if (rank >= 10) s.cash * (c.reserve / 100.0) else 0.0)
        if (strategy == Strategy.EXPANSION) {
            val next = ContentUnlocks.visibleBusinesses(s).firstOrNull { it.level == 0 && allowed(it.id) }
            if (next != null && next.nextCost <= s.cash - savings) {
                _state.value = s.copy(cash = s.cash - next.nextCost,
                    businesses = s.businesses.map { if (it.id == next.id) it.copy(level = 1) else it })
                _meta.value = _meta.value.copy(totalPurchases = safeLongAdd(_meta.value.totalPurchases,1))
                scheduleSave()
                return
            }
        }
        if (rank >= 15 && c.hire) {
            Managers.catalog.lastOrNull { allowed(it.businessId) && it.businessId !in s.hiredManagerIds &&
                s.businesses[it.businessId].level > 0 && s.hireCost(it) <= s.cash - savings
            }?.let { hireManager(it.businessId); return }
        }
        if (s.hiredManagerIds.isEmpty()) return
        val rewards = mutableListOf<ChestReward>()
        val reserve = s.businesses
            .filter { it.level == 0 && it.id !in s.hiredManagerIds }
            .minOfOrNull { it.nextCost } ?: 0.0
        var cash = s.cash
        var purchases = 0L
        val ordered = when (strategy) {
            Strategy.RETURN -> s.businesses.sortedByDescending {
                (s.businessIncome(it.copy(level = it.level + 1)) - s.businessIncome(it)) / it.nextCost
            }
            Strategy.MILESTONES -> s.businesses.sortedBy(BulkPurchase::levelsToNextMilestone)
            else -> s.businesses
        }
        val updated = ordered.map { b ->
            if (!allowed(b.id) || b.id !in s.hiredManagerIds || b.level >= Int.MAX_VALUE) return@map b
            val next = b.level + 1
            if (b.nextMilestone == next && !(rank >= 3 && c.chests)) return@map b
            val cost = b.nextCost
            if (!cost.isFinite() || cost <= 0.0) return@map b
            val budget = cash - maxOf(reserve, savings)
            if (budget < cost || budget - cost < cost) return@map b
            if (next == b.nextMilestone) rewards += RewardChest.milestone(next)
            cash -= cost
            purchases += 1
            b.copy(level = next)
        }
        if (purchases == 0L) return
        _state.value = s.copy(cash = cash.coerceAtLeast(0.0), businesses = updated.sortedBy { it.id })
        _meta.value = _meta.value.copy(
            totalPurchases = safeLongAdd(_meta.value.totalPurchases, purchases)
        )
        if (rewards.isNotEmpty()) {
            grantGems(rewards.sumOf { it.gems })
            activateProfitBoost(rewards.sumOf { it.boostMinutes })
            updateCampaign(c.copy(weeklyChests = c.weeklyChests + rewards.size))
        }
        checkEraUnlock(_state.value)
        scheduleSave()
    }

    fun hireManager(businessId:Int):Boolean{val s=_state.value;val m=Managers.catalog.firstOrNull{it.businessId==businessId}?:return false;if(businessId in s.hiredManagerIds||s.businesses[businessId].level==0||s.cash<s.hireCost(m))return false;_state.value=s.copy(cash=s.cash-s.hireCost(m),hiredManagerIds=s.hiredManagerIds+businessId);scheduleSave();return true}
    fun buyUpgrade(id:String):Boolean{val s=_state.value;val u=Upgrades.catalog.firstOrNull{it.id==id}?:return false;val r=s.upgradeRanks[id]?:0;if(r>=u.maxRank||s.gems<u.gemCost)return false;_state.value=s.copy(gems=s.gems-u.gemCost,upgradeRanks=s.upgradeRanks+(id to r+1));syncMetaCurrency();scheduleSave();return true}
    fun grantGems(amount:Int){if(amount>0){_state.value=_state.value.copy(gems=safeGemAdd(_state.value.gems,amount));syncMetaCurrency();scheduleSave()}}
    fun activateProfitBoost(){requestProfitBoostAd()}
    fun activateProfitBoost(minutes:Int){if(minutes<=0)return;val s=_state.value;val base=maxOf(System.currentTimeMillis(),s.boostEndsAtMillis);val extension=minutes.toLong()*s.campaign.boostMinute;val end=if(base>Long.MAX_VALUE-extension)Long.MAX_VALUE else base+extension;_state.value=s.copy(boostEndsAtMillis=end);_meta.value=_meta.value.copy(boostEndsAtMillis=end);scheduleSave()}
    fun updateCampaign(c: Campaign) {
        _state.value = _state.value.copy(campaign = c)
        scheduleSave()
    }

    fun buildWonder() {
        val s = _state.value
        val project = s.project() ?: return
        if (!project.ready(s)) return
        _state.value = s.copy(cash = s.cash - project.cost,
            campaign = s.campaign.copy(steps = s.campaign.steps + 1, credit = 0))
        scheduleSave()
    }

    fun collectDaily() {
        ensureChallengeWeek()
        val c = _state.value.campaign
        var mask = c.collected
        c.missions(_meta.value).forEachIndexed { index, mission ->
            val bit = 1 shl index
            if (mask and bit == 0 && mission.progress >= mission.target) {
                mask = mask or bit
                grantGems(mission.gems)
            }
        }
        if (mask == 7 && c.collected != 7) activateProfitBoost(10)
        updateCampaign(c.copy(collected = mask))
    }

    private var pendingVideo: Triple<RewardPlacement,Long,Int>? = null

    fun requestCampaignVideo(placement: RewardPlacement) {
        if (pendingVideo != null || _rewardedRequests.subscriptionCount.value == 0) return
        pendingVideo = Triple(placement, LocalDate.now().toEpochDay(), _state.value.campaign.steps)
        if (!_rewardedRequests.tryEmit(placement)) pendingVideo = null
    }

    fun creditCampaignVideo(placement: RewardPlacement) {
        val pending = pendingVideo ?: return
        pendingVideo = null
        val today = LocalDate.now().toEpochDay()
        if (pending.first != placement || pending.second != today) return
        val c = _state.value.campaign
        if (placement == RewardPlacement.DAILY_BONUS && c.doubled != today && _meta.value.lastDailyClaimEpochDay == today) {
            updateCampaign(c.copy(doubled = today))
            grantGems(LoginCalendar.rewardFor(_meta.value.streakDays).gems)
        } else if (placement == RewardPlacement.EVENT_BONUS && c.sponsored != today &&
            c.steps == pending.third && _state.value.project() != null) {
            updateCampaign(c.copy(sponsored = today, credit = minOf(100, c.credit + 10)))
        }
    }

    fun prestige(choice: Specialty = Specialty.ENTREPRENEUR){
        ensureChallengeWeek()
        val reset = _state.value.ascend(choice) ?: return
        _state.value = reset
        _meta.value = _meta.value.copy(
            prestigeCount = if (_meta.value.prestigeCount == Int.MAX_VALUE) Int.MAX_VALUE else _meta.value.prestigeCount + 1,
            boostEndsAtMillis = reset.boostEndsAtMillis
        )
        _celebration.value = MajorCelebration("ASCENSION COMPLETE","Legacy power permanently increased.","◇","PRESTIGE", copyId = "ascension_complete")
        scheduleSave()
    }

    fun exportSave(): String = SaveTransfer.encode(_state.value, _meta.value.copy(adsRemoved = false, starterPackOwned = false))

    /** Sanitizes and applies an exported save payload. Returns false when the payload is invalid. */
    fun importSave(raw: String): Boolean {
        val (importedState, importedMeta) = SaveTransfer.decode(raw) ?: return false
        val sanitizedMeta = importedMeta.copy(
            adsRemoved = _meta.value.adsRemoved, starterPackOwned = _meta.value.starterPackOwned,
            gems = importedState.gems,
            boostEndsAtMillis = importedState.boostEndsAtMillis,
            highestEraSeen = maxOf(importedMeta.highestEraSeen, EmpireEras.current(importedState.eraLifetimeCash).index),
            onboardingCompleted = true
        )
        pendingVideo = null
        _state.value = importedState
        _meta.value = sanitizedMeta
        ensureChallengeWeek()
        _offlineReward.value = null
        _buyMode.value = BuyMode.X1
        _celebration.value = MajorCelebration("SAVE RESTORED", "Your empire has been imported.", "◆", "SAVE", copyId = "save_restored")
        scheduleSave()
        return true
    }

    /** Wipes all local progress and restarts from a fresh empire after double confirmation in the UI. */
    fun resetSave() {
        viewModelScope.launch {
            saveJob?.cancel()
            saveJob = null
            saveDirty = false

            pendingVideo = null
            _state.value = GameState()
            _meta.value = PlayerMeta(adsRemoved = _meta.value.adsRemoved, starterPackOwned = _meta.value.starterPackOwned)
            ensureChallengeWeek()
            _offlineReward.value = null
            _celebration.value = null
            _buyMode.value = BuyMode.X1
            _goldenOrb.value = null
            _goldenOrbReward.value = null
            if (loaded) persistNow()
        }
    }

    private fun checkEraUnlock(s:GameState){val era=EmpireEras.current(s.eraLifetimeCash);if(era.index>_meta.value.highestEraSeen){_meta.value=_meta.value.copy(highestEraSeen=era.index);_celebration.value=Celebrations.era(era);scheduleSave()}}
    private fun syncMetaCurrency(){_meta.value=_meta.value.copy(gems=_state.value.gems)}
    private fun scheduleSave(){
        if (!loaded) return
        saveDirty = true
        if (saveJob?.isActive == true) return
        saveJob = viewModelScope.launch {
            delay(350L)
            while (appForeground && saveDirty) {
                saveDirty = false
                persistNow()
                if (saveDirty) delay(350L)
            }
        }
    }
    private suspend fun persistNow(){
        if (!loaded) return
        // Clear before taking the snapshot. Mutations that arrive while DataStore writes
        // will set the flag again and force the coalescing worker to perform another pass.
        saveDirty = false
        val stateSnapshot = _state.value
        val metaSnapshot = _meta.value
        repository.save(stateSnapshot, metaSnapshot, purchaseCreditLedger.snapshot())
    }
    private fun safeGemAdd(current:Int, amount:Int):Int = if(amount<=0) current else if(current>Int.MAX_VALUE-amount) Int.MAX_VALUE else current+amount
    private fun safeLongAdd(current:Long, amount:Long):Long = if(amount<=0) current else if(current>Long.MAX_VALUE-amount) Long.MAX_VALUE else current+amount
    override fun onCleared(){if(loaded&&appForeground){val s=_state.value;val m=_meta.value;viewModelScope.launch(kotlinx.coroutines.NonCancellable){repository.save(s,m,purchaseCreditLedger.snapshot())}};super.onCleared()}
}
