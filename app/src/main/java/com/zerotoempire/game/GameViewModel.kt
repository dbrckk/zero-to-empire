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
import java.io.IOException
import kotlin.random.Random

internal enum class StartupState { LOADING, ERROR, READY }

class GameViewModel(application: Application) : AndroidViewModel(application) {
    val videoClock = InterstitialFrequencyStore(application)
    val naturalBreaks = MutableSharedFlow<NaturalBreakPoint>(extraBufferCapacity = 1)
    private val _startup = MutableStateFlow(StartupState.LOADING)
    internal val startup = _startup.asStateFlow()
    private var startupJob: Job? = null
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
    private val _rewardedInProgress = MutableStateFlow<RewardPlayback?>(null)
    internal val rewardedInProgress = _rewardedInProgress.asStateFlow()
    private var rewardPlaybackSequence = 0L
    private var rewardPresentationStarted = false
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
        startGame()
    }

    internal fun startGame() {
        if (loaded || startupJob?.isActive == true) return
        _startup.value = StartupState.LOADING
        startupJob = viewModelScope.launch {
            val save = try {
                repository.load()
            } catch (failure: IOException) {
                android.util.Log.w("ZeroEmpire", "Unable to open local progress", failure)
                _startup.value = StartupState.ERROR
                return@launch
            }
            purchaseCreditLedger = PurchaseCreditLedger(save.creditedPurchaseTokens)
            val now = System.currentTimeMillis()
            val reward = OfflineProgress.calculate(save.state, save.lastSeenMillis, now)
            val restored = RewardSettlement.away(save.state,reward,now)
            _offlineReward.value = restored.campaign.journey.report?.reward
            _state.value = restored
            val eraIndex = EmpireEras.current(restored.eraLifetimeCash).index
            _meta.value = save.meta.copy(gems = restored.gems, boostEndsAtMillis = restored.boostEndsAtMillis, highestEraSeen = maxOf(save.meta.highestEraSeen, eraIndex))
            loaded = true
            _startup.value = StartupState.READY
            ensureChallengeWeek()
            if (appForeground) persistNow()

            launch {
                var activeSeconds = 0.0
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
                    if (_meta.value.onboardingCompleted && !videoClock.showing && _offlineReward.value == null) {
                        activeSeconds += elapsedSeconds.coerceAtMost(1.0)
                        if (activeSeconds >= 1.0) {
                            activeSeconds -= 1.0
                            ensureChallengeWeek()
                            val current = _state.value
                            var j = current.campaign.journey.count(5).copy(clock = minOf(1000000000L,current.campaign.journey.clock + 1))
                            if (current.automatedBaseIncomePerSecond > 0) j = j.count(8)
                            if (current.boostMultiplier > 1) j = j.count(7)
                            _state.value = current.withJourney(j)
                        }
                    }
                    val s = _state.value
                    if (_meta.value.onboardingCompleted && _celebration.value == null && _offlineReward.value == null && !inCommerce.value && dynastyPage.value < 0)
                        videoClock.tick((elapsedSeconds * 1000).toLong())
                    val gain = EconomyMath.finite(s.incomePerSecond * elapsedSeconds)
                    if (gain > 0.0) {
                        val updated = s.copy(
                            cash = EconomyMath.safeAdd(s.cash, gain),
                            lifetimeCash = EconomyMath.safeAdd(s.lifetimeCash, gain)
                        )
                        _state.value = updated
                        checkEraUnlock(updated)
                        if (_offlineReward.value == null && !videoClock.showing) autoInvest()
                        advanceGuide()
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
            val creditedTokens = purchaseCreditLedger.snapshot()
            viewModelScope.launch {
                saveSnapshot(stateSnapshot, metaSnapshot, creditedTokens, nowMillis)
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
        if (reward.eligible && !videoClock.showing) {
            val updated = RewardSettlement.away(_state.value,reward,nowMillis)
            _state.value = updated
            _offlineReward.value = updated.campaign.journey.report?.reward
            checkEraUnlock(updated)
            saveTransaction()
        }
    }

    val inCommerce = MutableStateFlow(false)
    val dynastyPage = MutableStateFlow(-1)
    fun showDynasty(page: Int) {
        ensureChallengeWeek()
        dynastyPage.value = page
    }

    private fun saveTransaction() {
        if (loaded) viewModelScope.launch { persistNow() }
    }

    fun setBuyMode(mode: BuyMode) { _buyMode.value = mode }
    fun completeOnboarding() { if (!_meta.value.onboardingCompleted) { _meta.value = _meta.value.copy(onboardingCompleted = true); scheduleSave() } }
    fun dismissCelebration(explicit: Boolean) {
        val item = _celebration.value ?: return
        _celebration.value = null
        if (explicit && !inCommerce.value && appForeground && dynastyPage.value < 0 && _offlineReward.value == null && _meta.value.onboardingCompleted) item.breakPoint()?.let { naturalBreaks.tryEmit(it) }
    }
    private var videoReport = 0L

    fun applyReturn(id: Long, percent: Int, skipped: Set<Int>, expected: List<Order>, previewCash: Double) {
        val s = _state.value
        if (s.campaign.journey.report?.id != id || expected.isEmpty()) return
        val rank = DynastyProgression.status(s,_meta.value).rank.level
        val batch = InvestmentPlanner.plan(s,rank,percent,skipped,System.currentTimeMillis(),LocalDate.now(),previewCash)
        if (expected != batch.orders) return
        commitBatch(batch)
        dismissOfflineReward()
    }

    fun dismissOfflineReward() {
        val j = _state.value.campaign.journey
        val report = j.report ?: return
        _state.value = _state.value.withJourney(j.copy(report = null)
            .receipt("↩ +${EmpireNumberFormat.money(report.reward.cash)}"))
        videoReport = 0L
        saveTransaction()
        offlineRewardAdGate.release()
        _offlineReward.value = null
    }
    fun requestDoubleOfflineAd() {
        if (_offlineReward.value?.eligible != true || !offlineRewardAdGate.request()) return
        videoReport = _state.value.campaign.journey.report?.id ?: 0L
        if (!enqueueReward(RewardPlacement.DOUBLE_OFFLINE_EARNINGS)) offlineRewardAdGate.release()
    }
    private fun enqueueReward(placement: RewardPlacement): Boolean {
        if (!videoClock.reserve()) return false
        rewardPresentationStarted = false
        _rewardedInProgress.value = RewardPlayback(++rewardPlaybackSequence, placement)
        return true
    }

    internal fun beginRewardPresentation(playback: RewardPlayback): Boolean {
        if (_rewardedInProgress.value != playback || rewardPresentationStarted) return false
        rewardPresentationStarted = true
        return true
    }

    internal fun closeReward(playback: RewardPlayback) {
        if (_rewardedInProgress.value != playback) return
        _rewardedInProgress.value = null
        videoClock.closed()
        when (playback.placement) {
            RewardPlacement.DOUBLE_OFFLINE_EARNINGS -> {
                offlineRewardAdGate.release()
                videoReport = 0L
            }
            RewardPlacement.PROFIT_BOOST -> profitBoostAdGate.release()
            else -> pendingVideo = null
        }
    }
    fun requestProfitBoostAd() {
        if (!profitBoostAdGate.request()) return
        if (!enqueueReward(RewardPlacement.PROFIT_BOOST)) profitBoostAdGate.release()
    }
    fun canClaimDaily(): Boolean = _meta.value.lastDailyClaimEpochDay < LocalDate.now().toEpochDay()

    fun ensureChallengeWeek() {
        val key = ChallengeRotation.weeklyKey()
        val m = _meta.value
        val today = LocalDate.now().toEpochDay()
        val c = _state.value.campaign
        if (today < c.day) return
        val date = LocalDate.ofEpochDay(today)
        if (today != c.day || m.challengeWeekKey != key) {
            val rank = DynastyProgression.status(_state.value, m).rank.level
            val daily = if (today == c.day) c else c.copy(day = today, taps = m.totalTaps,
                levels = m.totalPurchases, orbs = 0, collected = 0, tier = 1 + rank / 20,
                journey = c.journey.copy(daily = List(9) { 0L },dailySet = ObjectiveEngine.selection(_state.value,date,false)))
            updateCampaign(if (m.challengeWeekKey == key) daily else daily.copy(
                weekRank = rank, weeklyOrbs = 0, weeklyChests = 0,
                journey = daily.journey.copy(weekly = List(9) { 0L },weekSet = ObjectiveEngine.selection(_state.value,date,true))))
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
        ensureChallengeWeek()
        val today = LocalDate.now().toEpochDay(); val meta = _meta.value
        if (meta.lastDailyClaimEpochDay >= today || today < _state.value.campaign.day) return null
        val nextStreak = if (meta.lastDailyClaimEpochDay == today - 1) meta.streakDays + 1 else 1
        val reward = LoginCalendar.rewardFor(nextStreak); val s = _state.value
        val boostBase = maxOf(System.currentTimeMillis(), s.boostEndsAtMillis)
        val boostEnd = if (reward.multiplierMinutes > 0) boostBase + reward.multiplierMinutes * s.campaign.boostMinute else s.boostEndsAtMillis
        val newGems = safeGemAdd(s.gems, reward.gems)
        _state.value = s.copy(gems = newGems, boostEndsAtMillis = boostEnd)
        updateCampaign(s.campaign.copy(bestStreak = maxOf(nextStreak, s.campaign.bestStreak),
            journey = s.campaign.journey.count(6).receipt("◷ $nextStreak · +${reward.gems} ◆")))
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
    fun collectEverything() {
        val before = _state.value.gems
        if (canClaimDaily()) claimDaily()
        claimAllMissions()
        claimAllAchievements()
        claimAllChallenges()
        collectDaily()
        val gain = _state.value.gems - before
        if (gain > 0) changeJourney { it.receipt("★ +$gain ◆") }
        saveTransaction()
    }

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
            done(persistNow())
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
        _state.value = RewardSettlement.double(_state.value,videoReport)
        _offlineReward.value = _state.value.campaign.journey.report?.reward
        videoReport = 0L
        saveTransaction()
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

    fun buyBulk(
        id: Int,
        mode: BuyMode,
        displayedLevel: Int? = null,
        displayedQuote: BulkQuote? = null,
    ): BulkQuote {
        ensureChallengeWeek()
        val s = _state.value; val b = s.businesses.firstOrNull { it.id == id } ?: return BulkQuote(0, 0.0)
        val quote = BulkPurchase.quote(b, s.cash, mode)
        if (!quote.valid || displayedLevel != null && b.level != displayedLevel) return BulkQuote(0, 0.0)
        // A live balance may fund more levels after composition. Spend only what the button displayed.
        val actualCount = displayedQuote?.count ?: quote.count
        if (actualCount !in 1..quote.count) return BulkQuote(0, 0.0)
        val order = InvestmentPlanner.level(b, actualCount) ?: return BulkQuote(0, 0.0)
        if (order.price > s.cash || displayedQuote != null && order.price != displayedQuote.totalCost) {
            return BulkQuote(0, 0.0)
        }
        val newLevel = b.level + actualCount
        val actualCost = order.price
        val earned = executeOrder(order)
        _manualPurchaseCue.value = _manualPurchaseCue.value + 1
        val crossed = BulkPurchase.crossedMilestones(b.level, newLevel)
        if (crossed.isNotEmpty()) {
            val top = crossed.last()
            val rewards = crossed.map(RewardChest::milestone)
            val chest = ChestReward(earned, rewards.sumOf { it.boostMinutes }, rewards.last().label)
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

    private fun commitBatch(batch: PurchaseBatch) {
        if (batch.orders.isEmpty()) return
        val s = batch.state
        _state.value = s
        _meta.value = _meta.value.copy(totalPurchases = safeLongAdd(_meta.value.totalPurchases,batch.levels),
            gems = s.gems, boostEndsAtMillis = s.boostEndsAtMillis)
        checkEraUnlock(s)
        advanceGuide()
        scheduleSave()
    }

    private fun executeOrder(order: Order): Int {
        val before = _state.value.gems
        val result = RewardSettlement.purchase(_state.value,order,System.currentTimeMillis())
        commitBatch(PurchaseBatch(result,listOf(order)))
        return result.gems - before
    }

    private fun autoInvest() {
        if (!GameSettings.state.value.autoInvestEnabled) return
        val s = _state.value
        if (s.hiredManagerIds.isEmpty() && !s.campaign.hire && s.campaign.strategy != Strategy.EXPANSION) return
        val rank = DynastyProgression.status(s,_meta.value).rank.level
        commitBatch(InvestmentPlanner.automatic(s,rank,System.currentTimeMillis(),LocalDate.now()))
    }

    fun hireManager(businessId: Int): Boolean {
        ensureChallengeWeek()
        val order = InvestmentPlanner.hire(_state.value,businessId,LocalDate.now()) ?: return false
        if (_state.value.cash < order.price) return false
        executeOrder(order)
        return true
    }

    fun skipGuide() {
        val c = _state.value.campaign
        updateCampaign(c.copy(journey = c.journey.copy(guide = 63)))
    }

    private fun advanceGuide() {
        val s = _state.value
        val j = s.campaign.journey
        if (j.guide == 63 || !_meta.value.onboardingCompleted) return
        val next = ProgressionEngine.guideStep(s,_meta.value)
        if (next < 0) {
            _state.value = s.withJourney(j.copy(guide = 63).receipt("★ +20 ◆"))
            grantGems(20)
            saveTransaction()
        } else {
            val done = j.guide or ((1 shl next) - 1)
            if (done != j.guide) updateCampaign(s.campaign.copy(journey = j.copy(guide = done)))
        }
    }

    fun investPoint(index: Int) {
        val c = _state.value.campaign
        changeJourney { it.copy(tree = it.tree.invest(index,c.cycles)) }
    }

    fun changeJourney(change: (Journey) -> Journey) {
        val s = _state.value
        val j = change(s.campaign.journey)
        if (j == s.campaign.journey) return
        _state.value = s.withJourney(j)
        saveTransaction()
    }

    fun launchExpedition(explore: Boolean, gear: Gear, replay: Int) {
        val s = _state.value
        val fleet = ExpeditionEngine.launch(s.campaign,System.currentTimeMillis(),explore,gear,replay)
        changeJourney { it.copy(fleet = fleet) }
    }

    fun collectExpedition() {
        val e = _state.value.campaign.journey.fleet
        val fleet = ExpeditionEngine.collect(e,System.currentTimeMillis())
        if (fleet != e) changeJourney { it.copy(fleet = fleet).receipt("✦ ${fleet.stages}/54 · ◈ ${fleet.lastFind + 1}") }
    }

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
            campaign = s.campaign.copy(steps = s.campaign.steps + 1, credit = 0,
                journey = s.campaign.journey.copy(saveWonder = false).receipt("✦ ${s.campaign.steps + 1}/30")))
        saveTransaction()
    }

    fun collectDaily() {
        ensureChallengeWeek()
        val c = _state.value.campaign
        val before = _state.value.gems
        var mask = c.collected
        c.missions(_meta.value).forEachIndexed { index, mission ->
            val bit = 1 shl index
            if (mask and bit == 0 && mission.progress >= mission.target) {
                mask = mask or bit
                grantGems(mission.gems)
            }
        }
        if (mask == 7 && c.collected != 7) activateProfitBoost(10)
        if (mask != c.collected) {
            updateCampaign(c.copy(collected = mask,journey = c.journey.receipt("☀ +${_state.value.gems - before} ◆")))
            saveTransaction()
        }
    }

    private var pendingVideo: Triple<RewardPlacement,Long,Long>? = null

    fun requestCampaignVideo(placement: RewardPlacement) {
        val today = LocalDate.now().toEpochDay()
        val c = _state.value.campaign
        if (today < c.day || videoClock.showing) return
        if (placement == RewardPlacement.DAILY_BONUS && (c.doubled >= today || _meta.value.lastDailyClaimEpochDay != today)) return
        if (placement == RewardPlacement.EVENT_BONUS && (c.sponsored >= today || c.credit >= 100 || _state.value.project() == null)) return
        if (placement == RewardPlacement.EXPEDITION && (!c.journey.fleet.active || c.journey.fleet.spedDay >= today)) return
        if (pendingVideo != null) return
        pendingVideo = Triple(placement, LocalDate.now().toEpochDay(),
            if (placement == RewardPlacement.EXPEDITION) _state.value.campaign.journey.fleet.started
            else _state.value.campaign.steps.toLong())
        if (!enqueueReward(placement)) pendingVideo = null
    }

    fun creditCampaignVideo(placement: RewardPlacement) {
        val pending = pendingVideo ?: return
        pendingVideo = null
        val today = LocalDate.now().toEpochDay()
        if (pending.first != placement || pending.second != today || today < _state.value.campaign.day) return
        val c = _state.value.campaign
        if (placement == RewardPlacement.EXPEDITION && c.journey.fleet.started == pending.third) {
            changeJourney { it.copy(fleet = ExpeditionEngine.speed(it.fleet,System.currentTimeMillis(),today)) }
        } else if (placement == RewardPlacement.DAILY_BONUS && c.doubled < today && _meta.value.lastDailyClaimEpochDay == today) {
            updateCampaign(c.copy(doubled = today))
            grantGems(LoginCalendar.rewardFor(_meta.value.streakDays).gems)
        } else if (placement == RewardPlacement.EVENT_BONUS && c.sponsored < today &&
            c.steps.toLong() == pending.third && _state.value.project() != null) {
            updateCampaign(c.copy(sponsored = today, credit = minOf(100, c.credit + 10)))
        }
        saveTransaction()
    }

    fun prestige(choice: Specialty = Specialty.ENTREPRENEUR){
        ensureChallengeWeek()
        val reset = _state.value.ascend(choice) ?: return
        _state.value = reset.withJourney(reset.campaign.journey.copy(clock = 0))
        advanceGuide()
        _meta.value = _meta.value.copy(
            prestigeCount = if (_meta.value.prestigeCount == Int.MAX_VALUE) Int.MAX_VALUE else _meta.value.prestigeCount + 1,
            boostEndsAtMillis = reset.boostEndsAtMillis
        )
        _celebration.value = MajorCelebration("ASCENSION COMPLETE","Legacy power permanently increased.","◇","PRESTIGE", copyId = "ascension_complete")
        saveTransaction()
    }

    fun exportSave(): String = SaveTransfer.encode(_state.value, _meta.value.copy(adsRemoved = false, starterPackOwned = false))

    /** Sanitizes and applies an exported save payload. Returns false when the payload is invalid. */
    fun importSave(raw: String, onPersisted: (Boolean) -> Unit): Boolean {
        val (importedState, importedMeta) = SaveTransfer.decode(raw) ?: return false
        val sanitizedMeta = importedMeta.copy(
            adsRemoved = _meta.value.adsRemoved, starterPackOwned = _meta.value.starterPackOwned,
            gems = importedState.gems,
            boostEndsAtMillis = importedState.boostEndsAtMillis,
            highestEraSeen = maxOf(importedMeta.highestEraSeen, EmpireEras.current(importedState.eraLifetimeCash).index),
            onboardingCompleted = true
        )
        pendingVideo = null
        profitBoostAdGate.release()
        _state.value = importedState
        _meta.value = sanitizedMeta
        ensureChallengeWeek()
        offlineRewardAdGate.release()
        videoReport = 0L
        _offlineReward.value = importedState.campaign.journey.report?.reward
        _buyMode.value = BuyMode.X1
        viewModelScope.launch { onPersisted(persistNow()) }
        return true
    }

    /** Wipes all local progress and restarts from a fresh empire after double confirmation in the UI. */
    fun resetSave() {
        viewModelScope.launch {
            saveJob?.cancel()
            saveJob = null
            saveDirty = false

            pendingVideo = null
            offlineRewardAdGate.release()
            profitBoostAdGate.release()
            videoReport = 0L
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
                if (!persistNow()) break
                if (saveDirty) delay(350L)
            }
        }
    }
    private suspend fun persistNow(): Boolean {
        if (!loaded) return false
        // Clear before taking the snapshot. Mutations that arrive while DataStore writes
        // will set the flag again and force the coalescing worker to perform another pass.
        saveDirty = false
        val stateSnapshot = _state.value
        val metaSnapshot = _meta.value
        return saveSnapshot(stateSnapshot, metaSnapshot, purchaseCreditLedger.snapshot())
    }

    private suspend fun saveSnapshot(
        state: GameState,
        meta: PlayerMeta,
        tokens: Set<String>,
        now: Long = System.currentTimeMillis(),
    ): Boolean = try {
        repository.save(state, meta, tokens, now)
        true
    } catch (failure: java.io.IOException) {
        android.util.Log.w("ZeroEmpire", "Unable to write the local save", failure)
        saveDirty = true
        false
    }

    private fun safeGemAdd(current:Int, amount:Int):Int = if(amount<=0) current else if(current>Int.MAX_VALUE-amount) Int.MAX_VALUE else current+amount
    private fun safeLongAdd(current:Long, amount:Long):Long = if(amount<=0) current else if(current>Long.MAX_VALUE-amount) Long.MAX_VALUE else current+amount
    override fun onCleared() {
        if (loaded && appForeground) {
            val state = _state.value
            val meta = _meta.value
            val creditedTokens = purchaseCreditLedger.snapshot()
            viewModelScope.launch(kotlinx.coroutines.NonCancellable) {
                saveSnapshot(state, meta, creditedTokens)
            }
        }
        super.onCleared()
    }
}
