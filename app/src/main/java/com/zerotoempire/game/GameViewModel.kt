package com.zerotoempire.game

import android.app.Application
import android.os.SystemClock
import android.util.Log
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.io.IOException
import kotlin.random.Random

internal enum class SaveImportStatus { IDLE, WRITING, SAVED, UNSAVED }

internal data class DistrictOpeningReceipt(val businessId: Int, val baseIncomePerSecond: Double)

/** A snapshot of the purchase, not the live rate shown elsewhere on the district card. */
internal data class DistrictConstructionResult(
    val paid: Double,
    val addedInGamePerSecond: Double,
    val addedOfflinePerSecond: Double,
)

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = GameRepository(application.applicationContext)

    private val _state = MutableStateFlow(GameState())
    val state: StateFlow<GameState> = _state.asStateFlow()
    private val _meta = MutableStateFlow(PlayerMeta())
    val meta: StateFlow<PlayerMeta> = _meta.asStateFlow()
    private val _offlineReceipt = MutableStateFlow<OfflineReceipt?>(null)
    internal val offlineReceipt: StateFlow<OfflineReceipt?> = _offlineReceipt.asStateFlow()
    private val _lastOfflineReport = MutableStateFlow<OfflineReport?>(null)
    internal val lastOfflineReport: StateFlow<OfflineReport?> = _lastOfflineReport.asStateFlow()

    private fun showOfflineReceipt(receipt: OfflineReceipt) {
        _lastOfflineReport.value = receipt.toReport()
        _offlineReceipt.value = receipt
    }

    private val _briefOfflineCredit = MutableStateFlow<Double?>(null)
    internal val briefOfflineCredit: StateFlow<Double?> = _briefOfflineCredit.asStateFlow()
    private var briefReturnGeneration = 0L

    private fun clearBriefOfflineCredit() {
        briefReturnGeneration++
        _briefOfflineCredit.value = null
    }

    private val _celebration = MutableStateFlow<MajorCelebration?>(null)
    val celebration: StateFlow<MajorCelebration?> = _celebration.asStateFlow()
    private val _districtOpening = MutableStateFlow<DistrictOpeningReceipt?>(null)
    internal val districtOpening: StateFlow<DistrictOpeningReceipt?> = _districtOpening.asStateFlow()
    private var districtOpeningExpiry: Job? = null
    private val _buyMode = MutableStateFlow(BuyMode.X1)
    val buyMode: StateFlow<BuyMode> = _buyMode.asStateFlow()
    private val _rewardedRequests = MutableSharedFlow<RewardedRequest>(extraBufferCapacity = 1)
    internal val rewardedRequests: SharedFlow<RewardedRequest> = _rewardedRequests.asSharedFlow()
    private val _goldenOrb = MutableStateFlow<GoldenOrb?>(null)
    val goldenOrb: StateFlow<GoldenOrb?> = _goldenOrb.asStateFlow()
    private val _goldenOrbReward = MutableStateFlow<GoldenOrbReward?>(null)
    val goldenOrbReward: StateFlow<GoldenOrbReward?> = _goldenOrbReward.asStateFlow()
    private val _manualPurchaseCue = MutableStateFlow(0L)
    val manualPurchaseCue: StateFlow<Long> = _manualPurchaseCue.asStateFlow()
    private val orbSurfaceActive = MutableStateFlow(false)
    private var orbVisibleSpots = 0
    private var orbExpiryJob: Job? = null
    private var orbVisibleDeadline = 0L
    private var orbRemainingMillis = 0L
    private var orbSequence = 0
    private var orbRewardJob: Job? = null

    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()
    private val loaded get() = _ready.value
    private val _loadFailed = MutableStateFlow(false)
    internal val loadFailed: StateFlow<Boolean> = _loadFailed.asStateFlow()
    private var loadInProgress = false
    private val _saveImportStatus = MutableStateFlow(SaveImportStatus.IDLE)
    internal val saveImportStatus: StateFlow<SaveImportStatus> = _saveImportStatus.asStateFlow()
    private var saveJob: Job? = null
    private var manualSaveRetryJob: Job? = null
    private val _saveRetryAvailable = MutableStateFlow(false)
    internal val saveRetryAvailable: StateFlow<Boolean> = _saveRetryAvailable.asStateFlow()
    private var saveDirty = false
    private var checkpointVerificationPending = false
    private val foreground = MutableStateFlow(true)
    private val appForeground: Boolean get() = foreground.value
    @Volatile private var resetTickClock = true
    private var offlineDeparture: OfflineDeparture? = null
    private val rewardedGate = RewardRequestGate()
    private var purchaseCreditLedger = PurchaseCreditLedger()

    init { retrySaveLoad() }

    internal fun retrySaveLoad() {
        if (loaded || loadInProgress) return
        loadInProgress = true
        _loadFailed.value = false
        viewModelScope.launch {
            val save = try {
                repository.load()
            } catch (_: IOException) {
                loadInProgress = false
                _loadFailed.value = true
                Log.w("ZeroEmpireSave", "Save unavailable on startup; progress not overwritten")
                return@launch
            }
            val startupSmokeHeld = StartupSmokeGate.awaitIfArmed(getApplication<Application>())
            loadInProgress = false
            purchaseCreditLedger = PurchaseCreditLedger(save.creditedPurchaseTokens)
            var restored = save.state
            val rolledMeta = ChallengeRotation.rollWeek(restored, save.meta)
            val restoredAt = System.currentTimeMillis()
            val applyStartupOffline = appForeground
            val startupReward = if (applyStartupOffline) {
                OfflineProgress.calculate(restored, save.lastSeenMillis, restoredAt)
            } else {
                // A slow load can finish after Android has sent STOP. Defer the full
                // interval to START, anchored to the saved timestamp, instead of
                // paying any part of it twice or applying the offline cap twice.
                offlineDeparture = OfflineDeparture(save.lastSeenMillis, restored)
                null
            }
            if (startupReward != null && startupReward.hasEarnings) {
                val beforeOffline = restored
                val receipt = startupReward.limitedToWallet(beforeOffline.cash)
                restored = restored.copy(
                    cash = EconomyMath.safeAdd(restored.cash, receipt.cash),
                    lifetimeCash = EconomyMath.safeAdd(restored.lifetimeCash, startupReward.cash)
                )
                if (receipt.eligible) {
                    showOfflineReceipt(OfflineReceipt(
                        receipt,
                        readyDistrictId = offlineConstructionOpportunity(beforeOffline, restored),
                        readyManagerId = offlineHiringOpportunity(beforeOffline, restored),
                    ))
                }
            }
            _state.value = restored
            val eraIndex = EmpireEras.current(restored.eraLifetimeCash).index
            _meta.value = rolledMeta.copy(gems = restored.gems, boostEndsAtMillis = restored.boostEndsAtMillis, highestEraSeen = maxOf(save.meta.highestEraSeen, eraIndex))
            _ready.value = true
            if (startupSmokeHeld) StartupSmokeGate.reportCompletion(background = !applyStartupOffline)
            if (applyStartupOffline) {
                if (startupReward?.hasEarnings == true) persistProgressCheckpoint(restoredAt)
                else persistNow(restoredAt)
            }

            launch {
                var previousTickNanos = SystemClock.elapsedRealtimeNanos()
                while (true) {
                    // In the background, offline accounting owns this interval.
                    // Park the foreground loop instead of waking four times a second.
                    if (!appForeground) foreground.first { it }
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
                    val gain = EconomyMath.finite(ongoingIncome(s) * elapsedSeconds)
                    if (gain > 0.0) {
                        // Attribute the crossing of the weekly wealth threshold to the live week.
                        if (s.lifetimeCash < ChallengeRotation.WEEKLY_WEALTH_TARGET &&
                            EconomyMath.safeAdd(s.lifetimeCash, gain) >= ChallengeRotation.WEEKLY_WEALTH_TARGET
                        ) ensureChallengeWeek()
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

    private data class IncomePortfolio(
        val businesses: List<Business>,
        val hiredIds: Set<Int>,
        val businessRate: Double,
        val portfolioDepth: Double,
    )

    private var incomePortfolio: IncomePortfolio? = null

    private fun ongoingIncome(s: GameState): Double {
        val portfolio = incomePortfolio?.takeIf {
            it.businesses === s.businesses && it.hiredIds === s.hiredManagerIds
        } ?: IncomePortfolio(
            businesses = s.businesses,
            hiredIds = s.hiredManagerIds,
            businessRate = s.businesses.sumOf(s::businessIncome),
            portfolioDepth = s.portfolioDepthMultiplier,
        ).also { incomePortfolio = it }
        return s.ongoingIncomePerSecond(portfolio.businessRate, portfolio.portfolioDepth)
    }

    private suspend fun goldenOrbLoop() {
        while (true) {
            delay(46_000L + Random.nextLong(0L, 24_000L))
            orbSurfaceActive.first { it }
            if (!orbSurfaceActive.value || ongoingIncome(_state.value) <= 0.0 || _goldenOrb.value != null) continue
            val spots = (0 until GOLDEN_ORB_SPOT_COUNT).filter { (orbVisibleSpots and (1 shl it)) != 0 }
            if (spots.isEmpty()) continue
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
                spot = spots.random(),
            )
            orbRemainingMillis = 14_000L
            _goldenOrb.value = orb
            syncGoldenOrbClock()
        }
    }

    internal fun setGoldenOrbVisibleSpots(spots: Int) {
        if (orbVisibleSpots == spots) return
        orbVisibleSpots = spots
        syncGoldenOrbClock()
    }

    private fun syncGoldenOrbClock() {
        val cityUsable = appForeground && _offlineReceipt.value == null
        orbSurfaceActive.value = cityUsable && orbVisibleSpots != 0
        val orb = _goldenOrb.value ?: return
        val active = cityUsable && (orbVisibleSpots and (1 shl orb.spot)) != 0
        val now = SystemClock.elapsedRealtime()
        if (!active && orbVisibleDeadline != 0L) {
            orbExpiryJob?.cancel()
            orbExpiryJob = null
            orbRemainingMillis = (orbVisibleDeadline - now).coerceAtLeast(0L)
            orbVisibleDeadline = 0L
            if (orbRemainingMillis == 0L) clearGoldenOrb()
        } else if (active && orbVisibleDeadline == 0L) {
            if (orbRemainingMillis <= 0L) {
                clearGoldenOrb()
                return
            }
            orbVisibleDeadline = now + orbRemainingMillis
            orbExpiryJob = viewModelScope.launch {
                delay(orbRemainingMillis)
                if (_goldenOrb.value?.id == orb.id) {
                    // Do not cancel the expiry coroutine from inside itself.
                    orbExpiryJob = null
                    if (BuildConfig.DEBUG) Log.d("ZeroEmpireOrb", "ORB_EXPIRED id=${orb.id}")
                    clearGoldenOrb()
                }
            }
        }
    }

    private fun clearGoldenOrb() {
        orbExpiryJob?.cancel()
        orbExpiryJob = null
        orbVisibleDeadline = 0L
        orbRemainingMillis = 0L
        _goldenOrb.value = null
    }

    fun claimGoldenOrb(orbId: Int): Boolean {
        val orb = _goldenOrb.value?.takeIf { it.id == orbId }
        if (orb == null || !orbSurfaceActive.value || orbVisibleDeadline == 0L) {
            if (BuildConfig.DEBUG) Log.d("ZeroEmpireOrb", "CLAIM_REJECTED id=$orbId active=${orb != null} visible=${orbVisibleDeadline != 0L}")
            return false
        }
        val remaining = orbVisibleDeadline - SystemClock.elapsedRealtime()
        clearGoldenOrb()
        if (remaining <= 0L) {
            if (BuildConfig.DEBUG) Log.d("ZeroEmpireOrb", "CLAIM_EXPIRED id=$orbId")
            return false
        }
        val s = _state.value
        val reward = when (orb.kind) {
            GoldenOrbKind.CASH_SURGE -> {
                val bonus = EconomyMath.finite(maxOf(10.0, ongoingIncome(s) * 45.0))
                val creditedBalance = EconomyMath.safeAdd(s.cash, bonus)
                _state.value = s.copy(
                    cash = creditedBalance,
                    lifetimeCash = EconomyMath.safeAdd(s.lifetimeCash, bonus),
                )
                GoldenOrbReward(GoldenOrbKind.CASH_SURGE, amount = (creditedBalance - s.cash).coerceAtLeast(0.0))
            }
            GoldenOrbKind.PROFIT_BOOST -> {
                activateProfitBoost(5)
                GoldenOrbReward(GoldenOrbKind.PROFIT_BOOST, minutes = 5)
            }
            GoldenOrbKind.GEM_DROP -> {
                val gems = 3 + EmpireEras.current(s.eraLifetimeCash).index / 2
                val creditedBalance = safeGemAdd(s.gems, gems)
                _state.value = s.copy(gems = creditedBalance)
                syncMetaCurrency()
                GoldenOrbReward(GoldenOrbKind.GEM_DROP, gems = creditedBalance - s.gems)
            }
        }
        val receipt = reward.copy(spot = orb.spot)
        _goldenOrbReward.value = receipt
        if (BuildConfig.DEBUG) Log.d("ZeroEmpireOrb", "CLAIM_CREDITED id=$orbId kind=${orb.kind} remainingMs=$remaining")
        // A successful tap is a deliberate payout, not a routine tick. Save both
        // copies now, using the same write-only retry as purchases and other rewards.
        viewModelScope.launch {
            val saved = persistProgressCheckpoint()
            if (BuildConfig.DEBUG && saved) {
                Log.d("ZeroEmpireOrb", "CLAIM_CHECKPOINT_SAVED id=$orbId kind=${orb.kind}")
            }
        }
        orbRewardJob?.cancel()
        orbRewardJob = viewModelScope.launch {
            delay(12_000L)
            if (_goldenOrbReward.value == receipt) _goldenOrbReward.value = null
        }
        return true
    }

    fun onAppBackgrounded(nowMillis: Long = System.currentTimeMillis()) {
        if (!appForeground) return
        clearBriefOfflineCredit()
        resetTickClock = true
        foreground.value = false
        syncGoldenOrbClock()
        offlineDeparture = if (loaded) OfflineDeparture(nowMillis, _state.value) else null
        if (loaded) viewModelScope.launch { persistNow(nowMillis) }
    }

    fun onAppForegrounded(nowMillis: Long = System.currentTimeMillis()) {
        if (appForeground) return
        val departure = offlineDeparture
        offlineDeparture = null
        resetTickClock = true
        foreground.value = true
        if (!loaded || departure == null) {
            syncGoldenOrbClock()
            return
        }

        ensureChallengeWeek()
        val reward = departure.rewardAt(nowMillis)
        if (reward.hasEarnings) {
            val before = _state.value
            val receipt = reward.limitedToWallet(before.cash)
            val updated = before.copy(
                cash = EconomyMath.safeAdd(before.cash, receipt.cash),
                lifetimeCash = EconomyMath.safeAdd(before.lifetimeCash, reward.cash)
            )
            _state.value = updated
            // A second absence must not replace an open receipt or change an ad quote.
            // Show new income separately: it was already added, including short gaps.
            val openReceipt = _offlineReceipt.value
            if (receipt.hasEarnings && (openReceipt != null || receipt.eligible)) {
                val newlyReadyDistrict = offlineConstructionOpportunity(before, updated)
                val newlyReadyManager = offlineHiringOpportunity(before, updated)
                val nextReceipt = if (openReceipt != null) {
                    openReceipt.withAdditionalReward(
                        receipt, newlyReadyDistrict, newlyReadyManager,
                        frontier = if (newlyReadyDistrict != null || newlyReadyManager != null) {
                            firstIndustrialFrontier(updated)
                        } else null,
                    )
                } else {
                    OfflineReceipt(receipt, readyDistrictId = newlyReadyDistrict, readyManagerId = newlyReadyManager)
                }
                showOfflineReceipt(nextReceipt)
            }
            checkEraUnlock(updated)
            // Commit the credited balance and its checkpoint together, without waiting
            // for the periodic save or for the player to dismiss the reward dialog.
            val generation = briefReturnGeneration
            val showBriefCredit = openReceipt == null && !reward.eligible && receipt.paidSeconds >= 3L
            val credited = (updated.cash - before.cash).coerceAtLeast(0.0)
            viewModelScope.launch {
                val saved = persistProgressCheckpoint(nowMillis)
                if (BuildConfig.DEBUG && saved && !reward.eligible && credited > 0) {
                    Log.d("ZeroEmpireOffline", "BRIEF_OFFLINE_CREDIT_SAVED")
                }
                if (saved && showBriefCredit && credited > 0 && appForeground &&
                    generation == briefReturnGeneration
                ) {
                    _briefOfflineCredit.value = credited
                    delay(10_000L)
                    if (generation == briefReturnGeneration) _briefOfflineCredit.value = null
                }
            }
        }
        syncGoldenOrbClock()
    }

    fun setBuyMode(mode: BuyMode) { _buyMode.value = mode }
    fun completeOnboarding() { if (loaded && !_meta.value.onboardingCompleted) { _meta.value = _meta.value.copy(onboardingCompleted = true); scheduleSave() } }

    /** Restore guidance only; never reset an empire or charge its currency. */
    internal fun restoreFirstEmpireGuide(): Boolean {
        if (!loaded || !_meta.value.onboardingCompleted || !_state.value.canRestoreFirstEmpireGuide) return false
        _meta.value = _meta.value.copy(onboardingCompleted = false)
        scheduleSave()
        return true
    }
    fun dismissCelebration() { _celebration.value = null }
    fun dismissOfflineReward() {
        rewardedGate.cancel(RewardPlacement.DOUBLE_OFFLINE_EARNINGS)
        _offlineReceipt.value = null
        syncGoldenOrbClock()
    }

    fun requestDoubleOfflineAd() {
        val reward = _offlineReceipt.value?.reward ?: return
        if (reward.canDoubleInto(_state.value.cash)) requestRewarded(RewardPlacement.DOUBLE_OFFLINE_EARNINGS)
    }

    fun requestProfitBoostAd() = requestRewarded(RewardPlacement.PROFIT_BOOST)

    private fun requestRewarded(placement: RewardPlacement) {
        // A replay-free flow accepts and silently discards sends with no collector.
        if (_rewardedRequests.subscriptionCount.value == 0) return
        val request = rewardedGate.request(placement) ?: return
        if (!_rewardedRequests.tryEmit(request)) rewardedGate.consume(request)
    }

    internal fun isCurrentRewardRequest(request: RewardedRequest): Boolean = rewardedGate.isCurrent(request)

    internal fun onRewardedUnavailable(request: RewardedRequest) {
        rewardedGate.consume(request)
    }

    internal fun onRewardedEarned(request: RewardedRequest) {
        if (!rewardedGate.consume(request)) return
        when (request.placement) {
            RewardPlacement.DOUBLE_OFFLINE_EARNINGS -> rewardDoubleOffline()
            RewardPlacement.PROFIT_BOOST -> rewardProfitBoost()
            else -> Unit
        }
    }

    fun canClaimDaily(): Boolean = loaded &&
        dailyRewardOffer(_meta.value, _state.value.gems, LocalDate.now().toEpochDay())?.claimable == true

    fun ensureChallengeWeek() {
        if (!loaded) return
        val meta = _meta.value
        val rolled = ChallengeRotation.rollWeek(_state.value, meta)
        if (rolled === meta) return
        _meta.value = rolled
        scheduleSave()
    }

    fun claimDaily(): RewardDay? = claimDailyOn(LocalDate.now().toEpochDay())

    /** A pointer held through a local-day rollover cannot collect a different day's reward. */
    internal fun claimDailyQuote(shownDay: Long, shownOffer: DailyRewardOffer): RewardDay? {
        val today = LocalDate.now().toEpochDay()
        if (today != shownDay || !shownOffer.claimable) return null
        return claimDailyOn(today, expectedOffer = shownOffer)
    }

    private fun claimDailyOn(today: Long, expectedOffer: DailyRewardOffer? = null): RewardDay? {
        if (!loaded) return null
        val meta = _meta.value
        val s = _state.value
        val offer = dailyRewardOffer(meta, s.gems, today)?.takeIf { it.claimable } ?: return null
        if (expectedOffer != null && offer != expectedOffer) return null
        val nextStreak = offer.nextStreak
        val reward = offer.reward
        val boostEnd = extendProfitBoost(s.boostEndsAtMillis, System.currentTimeMillis(), reward.multiplierMinutes)
        val newGems = s.gems + reward.gems
        _state.value = s.copy(gems = newGems, boostEndsAtMillis = boostEnd)
        _meta.value = meta.recordDailyClaim(today, nextStreak).copy(
            gems = newGems, boostEndsAtMillis = boostEnd,
        )
        _celebration.value = MajorCelebration(
            title = "DAILY DROP",
            subtitle = "+${reward.gems} gems",
            icon = "★",
            accent = "DAILY",
            copyId = "daily_drop",
            copyParams = listOf(reward.gems.toString(), reward.multiplierMinutes.toString()),
        )
        checkpointProgressSoon()
        return reward
    }

    fun missions(): List<Mission> = Progression.missions(_state.value, _meta.value)
    fun achievements(): List<Achievement> = Progression.achievements(_state.value, _meta.value)
    fun challenges(): List<TimedChallenge> { ensureChallengeWeek(); return ChallengeRotation.current(_state.value, _meta.value) }

    fun claimMission(id: String): Boolean {
        val mission = missions().firstOrNull { it.id == id && it.completed && !it.claimed } ?: return false
        return claimSingleGoal(mission.rewardGems) { it.copy(claimedMissionIds = it.claimedMissionIds + id) }
    }

    fun claimAchievement(id: String): Boolean {
        val achievement = achievements().firstOrNull { it.id == id && it.unlocked && !it.claimed } ?: return false
        return claimSingleGoal(achievement.rewardGems) { it.copy(claimedAchievementIds = it.claimedAchievementIds + id) }
    }

    private fun claimSingleGoal(reward: Int, markClaimed: (PlayerMeta) -> PlayerMeta): Boolean {
        val state = _state.value
        if (!loaded || !goalRewardFitsWallet(state.gems, reward.toLong())) return false
        val gems = state.gems + reward
        _state.value = state.copy(gems = gems)
        _meta.value = markClaimed(_meta.value).copy(gems = gems)
        checkpointProgressSoon()
        return true
    }

    internal fun claimAllMissions(shown: List<Pair<String, Int>>): Int = grantGoalBatch(
        shown, missions().filter { it.completed && !it.claimed }.map { it.id to it.rewardGems },
    ) { meta, ids -> meta.copy(claimedMissionIds = meta.claimedMissionIds + ids) }

    internal fun claimAllAchievements(shown: List<Pair<String, Int>>): Int = grantGoalBatch(
        shown, achievements().filter { it.unlocked && !it.claimed }.map { it.id to it.rewardGems },
    ) { meta, ids -> meta.copy(claimedAchievementIds = meta.claimedAchievementIds + ids) }

    internal fun claimAllChallenges(shown: List<Pair<String, Int>>): Int = grantGoalBatch(
        shown, challenges().filter { it.completed && !it.claimed }.map { it.id to it.rewardGems },
    ) { meta, ids -> meta.copy(claimedChallengeIds = meta.claimedChallengeIds + ids) }

    internal fun claimPastWeeklyRewards(shown: List<Pair<String, Int>>): Int {
        if (!loaded || shown.isEmpty()) return 0
        ensureChallengeWeek()
        return grantGoalBatch(shown, ChallengeRotation.pastRewards(_meta.value)) { meta, ids ->
            meta.copy(
                unclaimedPastChallengeIds = meta.unclaimedPastChallengeIds - ids,
                claimedChallengeIds = meta.claimedChallengeIds + ids,
            )
        }
    }

    internal fun claimTrackedUpgradeFunding(shown: UpgradeFundingQuote): Boolean {
        if (!loaded || shown.count == 0) return false
        ensureChallengeWeek()
        val state = _state.value
        val meta = _meta.value
        val campaign = readyGoalBundle(
            Progression.missions(state, meta),
            Progression.achievements(state, meta),
            ChallengeRotation.current(state, meta),
        )
        val current = upgradeFundingQuote(campaign, ChallengeRotation.pastRewards(meta), state.gems)
        if (!shown.matches(current) || !goalRewardFitsWallet(state.gems, current.gems.toLong())) return false
        applyGoalCredit(state, current.markClaimed(meta), current.count, current.gems)
        return true
    }

    internal fun claimAllGoals(shown: ReadyGoalBundle): Int {
        if (!loaded) return 0
        ensureChallengeWeek()
        val state = _state.value
        val meta = _meta.value
        val bundle = readyGoalBundle(
            Progression.missions(state, meta),
            Progression.achievements(state, meta),
            ChallengeRotation.current(state, meta),
        )
        // A newly completed goal is not part of this tap. If any displayed
        // reward is gone, leave the rest untouched and let the UI refresh.
        if (!bundle.hasMultipleCategories || !shown.fitsWallet(state.gems) || !shown.stillAvailableIn(bundle)) return 0
        applyGoalCredit(state, shown.updateClaims(meta), shown.count, shown.gemTotal)
        return shown.count
    }

    private fun grantGoalBatch(
        shown: List<Pair<String, Int>>,
        current: List<Pair<String, Int>>,
        markClaimed: (PlayerMeta, Set<String>) -> PlayerMeta,
    ): Int {
        if (!loaded || shown.isEmpty() || !quotedRewardsAreReady(shown, current)) return 0
        val state = _state.value
        val total = goalRewardTotal(shown.map { it.second })
        if (!goalRewardFitsWallet(state.gems, total)) return 0
        val ids = shown.mapTo(mutableSetOf()) { it.first }
        applyGoalCredit(state, markClaimed(_meta.value, ids), shown.size, total.toInt())
        return shown.size
    }

    private fun applyGoalCredit(state: GameState, meta: PlayerMeta, count: Int, credited: Int) {
        val balance = state.gems + credited
        _state.value = state.copy(gems = balance)
        _meta.value = meta.copy(gems = balance)
        _celebration.value = MajorCelebration(
            "REWARDS CLAIMED",
            "Goals: $count • Gems: +$credited",
            "★",
            "GOALS",
            copyId = "goal_batch",
            copyParams = listOf(count.toString(), credited.toString()),
        )
        checkpointProgressSoon()
    }

    fun claimChallenge(id: String): Boolean {
        val challenge = challenges().firstOrNull { it.id == id && it.completed && !it.claimed } ?: return false
        if (!claimSingleGoal(challenge.rewardGems) { it.copy(claimedChallengeIds = it.claimedChallengeIds + id) }) return false
        _celebration.value = MajorCelebration(
            "CHALLENGE COMPLETE", "+${challenge.rewardGems} gems earned", "★", "WEEKLY",
            copyId = "challenge_complete", copyParams = listOf(challenge.rewardGems.toString()),
        )
        return true
    }

    /** Return the exact space still needed for an owned Starter Pack, if its bonus must wait. */
    fun applyEntitlements(
        products: Set<StoreProduct>,
        authoritativePermanentEntitlements: Boolean = false
    ): Int {
        val hadStarter = _meta.value.starterPackOwned
        val starter = StoreProduct.STARTER_PACK
        val waitingStarter = starter in products && !hadStarter
        val missingSpace = if (waitingStarter) starter.missingGemWalletSpace(_state.value.gems) else 0
        val restoredStarter = waitingStarter && missingSpace == 0
        val hasRemoveAds = PurchaseRecovery.permanentOwned(
            StoreProduct.REMOVE_ADS,
            _meta.value.adsRemoved,
            products,
            authoritativePermanentEntitlements
        )
        // Play ownership and local delivery are different facts. Keep the saved
        // delivery bit false until the entire bonus can be recorded with the wallet.
        val hasDeliveredStarter = restoredStarter || (hadStarter && PurchaseRecovery.permanentOwned(
            starter, hadStarter, products, authoritativePermanentEntitlements,
        ))
        if (restoredStarter) _state.value = _state.value.copy(gems = _state.value.gems + starter.gemAmount)
        _meta.value = _meta.value.copy(gems = _state.value.gems, adsRemoved = hasRemoveAds, starterPackOwned = hasDeliveredStarter)
        if (restoredStarter) {
            activateProfitBoost(30)
            _celebration.value = MajorCelebration(
                "PURCHASE RECOVERED", "Starter Pack and purchase rewards restored.", "◆", "STORE",
                copyId = "purchase_recovered", copyParams = listOf(starter.gemAmount.toString(), "1"),
            )
            viewModelScope.launch { persistNow(requireBackup = true) }
        }
        scheduleSave()
        return missingSpace
    }

    /** Play must keep a consumable recoverable until both credit and receipt are on disk. */
    internal suspend fun persistConsumablePurchase(product: StoreProduct, transactionId: String): Boolean {
        if (!loaded || !product.consumable || transactionId.isBlank()) return false
        if (transactionId !in purchaseCreditLedger) {
            // Do not register an underpaid pack or tell Play to consume it.
            // Retrying an already credited transaction may persist the ledger
            // even if its own credit filled the wallet on the previous attempt.
            if (!product.fitsGemWallet(_state.value.gems)) return false
            if (purchaseCreditLedger.claim(transactionId)) grantGems(product.gemAmount)
        }
        // If a previous attempt credited this token in memory but failed to save,
        // the ledger skips the credit and this call retries the same durable snapshot.
        return persistNow(requireBackup = true)
    }

    /** A positive result means Play confirmed the Starter Pack, but no bonus was delivered yet. */
    fun applyPurchase(product: StoreProduct, transactionId: String): Int {
        if (product.consumable || transactionId.isBlank()) return 0
        val needsStarterCredit = product == StoreProduct.STARTER_PACK && !_meta.value.starterPackOwned
        if (needsStarterCredit) {
            val missingSpace = product.missingGemWalletSpace(_state.value.gems)
            if (missingSpace > 0) return missingSpace
        }
        if (!purchaseCreditLedger.claim(transactionId)) return 0
        when (product) {
            StoreProduct.REMOVE_ADS -> _meta.value = _meta.value.copy(adsRemoved = true)
            StoreProduct.STARTER_PACK -> if (needsStarterCredit) {
                _state.value = _state.value.copy(gems = _state.value.gems + product.gemAmount)
                _meta.value = _meta.value.copy(gems = _state.value.gems, starterPackOwned = true)
                activateProfitBoost(30)
            }
            else -> return 0
        }
        _celebration.value = MajorCelebration("PURCHASE COMPLETE", "Your empire has been upgraded.", "◆", "STORE", copyId = "purchase_complete")
        if (needsStarterCredit) viewModelScope.launch { persistNow(requireBackup = true) }
        scheduleSave()
        return 0
    }

    private fun rewardDoubleOffline() {
        val reward = _offlineReceipt.value?.reward ?: return
        if (!reward.eligible) return
        val before = _state.value
        val credited = reward.limitedToWallet(before.cash).cash
        val updated = before.copy(
            cash = EconomyMath.safeAdd(before.cash, credited),
            lifetimeCash = EconomyMath.safeAdd(before.lifetimeCash, credited)
        )
        _state.value = updated
        _offlineReceipt.value = null
        syncGoldenOrbClock()
        checkEraUnlock(updated)
        val full = credited == reward.cash
        val amount = EmpireNumberFormat.compact(credited)
        _celebration.value = MajorCelebration(
            if (full) "OFFLINE PROFITS ×2" else "OFFLINE BONUS · CASH LIMIT",
            "+$amount bonus cash",
            "⚡", "REWARDED",
            copyId = if (full) "offline_double" else "offline_bonus_capped",
            copyParams = listOf(amount),
        )
        checkpointProgressSoon()
    }
    private fun rewardProfitBoost() {
        activateProfitBoost(10)
        _celebration.value = MajorCelebration("OVERDRIVE ACTIVE", "Added 10 minutes at ×2.", "⚡", "REWARDED", copyId = "overdrive")
        checkpointProgressSoon()
    }

    /** Return the amount this tap actually added to the wallet for display. */
    fun tap(): Double {
        if (!loaded) return 0.0
        ensureChallengeWeek()
        val s=_state.value
        // A boost may expire between lookups. Credit the same captured value
        // to the wallet and the run record, reusing the existing portfolio cache.
        val creditedTap = s.tapValueAtIncome(ongoingIncome(s))
        val u = s.copy(
            cash = EconomyMath.safeAdd(s.cash, creditedTap),
            lifetimeCash = EconomyMath.safeAdd(s.lifetimeCash, creditedTap),
        )
        _state.value=u; _meta.value=_meta.value.copy(totalTaps=(_meta.value.totalTaps+1).coerceAtLeast(_meta.value.totalTaps)); checkEraUnlock(u); scheduleSave()
        return (u.cash - s.cash).coerceAtLeast(0.0)
    }

    fun buy(id: Int) { buyBulk(id, _buyMode.value) }
    fun bulkQuote(id: Int, mode: BuyMode = _buyMode.value): BulkQuote { val s = _state.value; val b = s.businesses.firstOrNull { it.id == id } ?: return BulkQuote(0, 0.0); return BulkPurchase.quote(b, s.cash, mode) }

    fun buyBulk(id: Int, mode: BuyMode): BulkQuote {
        if (!loaded) return BulkQuote(0, 0.0)
        ensureChallengeWeek()
        val s = _state.value; val b = s.businesses.firstOrNull { it.id == id } ?: return BulkQuote(0, 0.0)
        val quote = BulkPurchase.quote(b, s.cash, mode); if (!quote.valid || quote.totalCost > s.cash) return BulkQuote(0, 0.0)
        return commitBusinessPurchase(s, b, quote)
    }

    /** The advisor is a displayed quote, not permission to recompute a larger MAX buy. */
    internal fun buyInvestmentQuote(id: Int, expectedLevel: Int, shownCount: Int, shownCost: Double): Boolean {
        if (!loaded || shownCount <= 0 || !shownCost.isFinite() || shownCost <= 0.0) return false
        val s = _state.value
        val b = s.businesses.firstOrNull { it.id == id } ?: return false
        if (b.level != expectedLevel || shownCount > Int.MAX_VALUE - b.level) return false
        val cost = BulkPurchase.cost(b, shownCount)
        if (!cost.isFinite() || cost <= 0.0 || cost > shownCost || cost > s.cash) return false
        ensureChallengeWeek()
        return commitBusinessPurchase(s, b, BulkQuote(shownCount, cost)).valid
    }

    /** A delayed dock click must not spend the money that now lets the player hire Maya. */
    internal fun buyFirstGuideStandQuote(expectedLevel: Int, shownCount: Int, shownCost: Double): Boolean {
        if (!loaded || _meta.value.onboardingCompleted) return false
        val s = _state.value
        val stand = s.businesses.firstOrNull { it.id == 0 } ?: return false
        val maya = Managers.catalog.first { it.businessId == stand.id }
        // A restored guide may need to open the stand for an already hired
        // Maya. Block stale upgrades only once her stand is actually open.
        if (stand.level > 0 && stand.id in s.hiredManagerIds) return false
        if (firstGuideSavingForMaya(s, stand, maya.cost)) return false
        val firstMilestone = GameEconomy.nextMilestoneLevel(0) ?: 10
        if (shownCount != 1 && (stand.level <= 0 || shownCount != firstMilestone - stand.level)) return false
        return buyInvestmentQuote(stand.id, expectedLevel, shownCount, shownCost)
    }

    /** Recheck the exact offer and its benefit; a stale press never buys a substitute. */
    internal fun buyFirstGuideFastTrackQuote(shown: FirstManagerInvestment): Boolean {
        if (!loaded || _meta.value.onboardingCompleted) return false
        val s = _state.value
        val stand = s.businesses.firstOrNull { it.id == 0 } ?: return false
        val maya = Managers.catalog.first { it.businessId == stand.id }
        if (!firstGuideSavingForMaya(s, stand, maya.cost) || s.cash >= maya.cost) return false
        val visibleShop = s.businesses.firstOrNull { it.id == 1 && ContentUnlocks.isBusinessVisible(it.id, s.eraLifetimeCash) }
        val rate = baseInvestmentInGameRate(s)
        val current = firstManagerInvestmentOptions(s, stand, visibleShop, rate).firstOrNull {
            it.business.id == shown.business.id && it.business.level == shown.business.level &&
                it.count == shown.count && it.cost == shown.cost
        } ?: return false
        if (firstManagerInvestmentTimeSaved(current, s.cash, maya.cost - s.cash, rate) == null) return false
        return buyInvestmentQuote(current.business.id, current.business.level, current.count, current.cost)
    }

    /** No stale advice may consume the money now available to hire Noah. */
    internal fun buyNoahFastTrackQuote(shown: FirstManagerInvestment): Boolean {
        if (BuildConfig.DEBUG) {
            Log.d("ZeroEmpireBuy", "NOAH_BUTTON id=${shown.business.id} from=${shown.business.level} count=${shown.count}")
        }
        if (!loaded || GameSettings.state.value.autoInvestEnabled) return false
        val state = _state.value
        val noah = Managers.catalog.first { it.businessId == 1 }
        if (state.cash >= noah.cost) return false
        val rate = baseInvestmentInGameRate(state)
        val current = stillActionableNoahInvestment(
            shown, noahInvestmentOptions(state, rate), state.cash, noah.cost, rate,
        ) ?: return false
        return buyInvestmentQuote(current.business.id, current.business.level, current.count, current.cost)
    }

    /** Recheck both the mission and the price before spending on the smaller pack. */
    internal fun buyMissionCompletionQuote(
        missionId: String,
        businessId: Int,
        expectedLevel: Int,
        shownCount: Int,
        shownCost: Double,
    ): Boolean {
        if (missionId.substringBefore('_') !in setOf("buy", "levels") || expectedLevel <= 0) return false
        val mission = Progression.missions(_state.value, _meta.value).firstOrNull { it.id == missionId } ?: return false
        if (mission.claimed || mission.completed || mission.target - mission.progress != shownCount.toDouble()) return false
        return buyInvestmentQuote(businessId, expectedLevel, shownCount, shownCost)
    }

    /** A map preview may open an unlocked, empty lot at its exact shown price once. */
    internal fun buyDistrictOpeningQuote(id: Int, shownCost: Double): DistrictConstructionResult? {
        val before = _state.value
        val lot = before.businesses.firstOrNull { it.id == id } ?: return null
        if (lot.level != 0 || !ContentUnlocks.isBusinessVisible(id, before.eraLifetimeCash)) return null
        if (BulkPurchase.cost(lot, 1) != shownCost) return null
        if (!buyInvestmentQuote(id, expectedLevel = 0, shownCount = 1, shownCost = shownCost)) return null
        val after = _state.value
        return DistrictConstructionResult(
            paid = shownCost,
            addedInGamePerSecond = EconomyMath.finite(baseInvestmentInGameRate(after) - baseInvestmentInGameRate(before)),
            addedOfflinePerSecond = EconomyMath.finite(
                after.automatedBaseIncomePerSecond - before.automatedBaseIncomePerSecond,
            ),
        )
    }

    private fun commitBusinessPurchase(s: GameState, b: Business, quote: BulkQuote): BulkQuote {
        val id = b.id
        val newLevel = if (b.level > Int.MAX_VALUE - quote.count) Int.MAX_VALUE else b.level + quote.count
        val actualCount = newLevel - b.level
        if (actualCount <= 0) return BulkQuote(0, 0.0)
        val actualCost = if (actualCount == quote.count) quote.totalCost else BulkPurchase.cost(b, actualCount)
        val updatedBusiness = b.copy(level = newLevel)
        _state.value = s.copy(cash = (s.cash - actualCost).coerceAtLeast(0.0), businesses = s.businesses.map { if (it.id == id) updatedBusiness else it })
        _meta.value = _meta.value.copy(totalPurchases = safeLongAdd(_meta.value.totalPurchases, actualCount.toLong()))
        _manualPurchaseCue.value = _manualPurchaseCue.value + 1
        if (BuildConfig.DEBUG) {
            Log.d("ZeroEmpireBuy", "MANUAL_COMMIT id=$id from=${b.level} to=$newLevel")
        }
        val crossed = BulkPurchase.crossedMilestones(b.level, newLevel)
        if (crossed.isNotEmpty()) {
            val top = crossed.last()
            val chest = RewardChest.milestone(top)
            val after = _state.value
            val newGems = safeGemAdd(after.gems, chest.gems)
            val boostEnd = extendProfitBoost(after.boostEndsAtMillis, System.currentTimeMillis(), chest.boostMinutes)
            val creditedGems = newGems - after.gems
            _state.value = after.copy(gems = newGems, boostEndsAtMillis = boostEnd)
            _meta.value = _meta.value.copy(gems = newGems, boostEndsAtMillis = boostEnd)
            _celebration.value = MajorCelebration(
                "POWER SPIKE ×${GameEconomy.milestoneMultiplier(top).toInt()}",
                "${b.name} LV $top • +${creditedGems} gems • +${chest.boostMinutes} min ×2",
                "◆",
                "MILESTONE",
                businessId = id,
                businessLevel = top,
                copyId = "power_spike",
                copyParams = listOf(
                    GameEconomy.milestoneMultiplier(top).toInt().toString(),
                    creditedGems.toString(),
                    chest.boostMinutes.toString()
                )
            )
        } else if (actualCount >= 10) _celebration.value = MajorCelebration("MASS EXPANSION", "+$actualCount ${b.name} levels", "▲", "EXPANSION", businessId = id, copyId = "mass_expansion", copyParams = listOf(actualCount.toString()))
        if (id == 0 && b.level == 0) {
            // Complete the same goal whichever came first: hiring Maya or opening the stand.
            completeFirstManagerGuide(_state.value, showReceipt = crossed.isEmpty())
        }
        if (b.level == 0) showDistrictOpening(updatedBusiness, _state.value)
        // Openings and milestone rewards are material, even if the player leaves immediately.
        if (b.level == 0 || crossed.isNotEmpty()) checkpointProgressSoon() else scheduleSave()
        return BulkQuote(actualCount, actualCost)
    }

    private fun showDistrictOpening(business: Business, state: GameState) {
        clearDistrictOpening()
        _districtOpening.value = DistrictOpeningReceipt(
            business.id,
            scaledPortfolioIncome(state.businessIncome(business), state.permanentIncomeMultiplier),
        )
        districtOpeningExpiry = viewModelScope.launch {
            delay(9_000)
            _districtOpening.value = null
        }
    }

    private fun clearDistrictOpening() {
        districtOpeningExpiry?.cancel()
        districtOpeningExpiry = null
        _districtOpening.value = null
    }

    private var autoInvestPlan: ManagerReinvestmentPlan? = null

    /** Refresh only on portfolio changes; passive cash ticks do not alter any quote. */
    private fun autoInvestPlanFor(s: GameState): ManagerReinvestmentPlan {
        autoInvestPlan?.let {
            if (it.businesses === s.businesses && it.hiredIds === s.hiredManagerIds) return it
        }
        return ManagerReinvestmentPlan.create(s.businesses, s.hiredManagerIds).also { autoInvestPlan = it }
    }

    private fun autoInvest() {
        val s = _state.value
        if (s.hiredManagerIds.isEmpty() || !GameSettings.state.value.autoInvestEnabled) return
        val plan = autoInvestPlanFor(s)
        // On ordinary saving ticks, skip the scan and allocate no replacement list.
        if (!plan.canStart(s.cash)) return

        var cash = s.cash
        var purchases = 0L
        var updated: MutableList<Business>? = null
        for (candidate in plan.candidates) {
            val cost = candidate.nextCost
            val budget = cash - plan.reserve
            if (budget < cost || budget - cost < cost) continue
            val businesses = updated ?: s.businesses.toMutableList().also { updated = it }
            val business = businesses[candidate.index]
            businesses[candidate.index] = business.copy(level = business.level + 1)
            cash -= cost
            purchases += 1
        }
        val completed = updated ?: return
        ensureChallengeWeek()
        _state.value = s.copy(cash = cash.coerceAtLeast(0.0), businesses = completed)
        _meta.value = _meta.value.copy(
            totalPurchases = safeLongAdd(_meta.value.totalPurchases, purchases)
        )
        checkEraUnlock(_state.value)
        scheduleSave()
    }

    /** A city shortcut cannot hire for a closed district or at a different price. */
    internal fun hireOpenedManagerQuote(businessId: Int, shownCost: Double): Boolean {
        val manager = Managers.catalog.firstOrNull { it.businessId == businessId } ?: return false
        if (manager.cost != shownCost || _state.value.businesses.none { it.id == businessId && it.level > 0 }) {
            return false
        }
        return hireManager(businessId)
    }

    fun hireManager(businessId: Int): Boolean {
        if (!loaded) return false
        val s = _state.value
        val manager = Managers.catalog.firstOrNull { it.businessId == businessId } ?: return false
        if (businessId in s.hiredManagerIds || s.cash < manager.cost) return false
        val updated = s.copy(cash = s.cash - manager.cost, hiredManagerIds = s.hiredManagerIds + businessId)
        _state.value = updated
        if (businessId == 0) completeFirstManagerGuide(updated)
        checkpointProgressSoon()
        return true
    }

    private fun completeFirstManagerGuide(state: GameState, showReceipt: Boolean = true) {
        if (_meta.value.onboardingCompleted || 0 !in state.hiredManagerIds) return
        val stand = state.businesses.firstOrNull { it.id == 0 && it.level > 0 } ?: return
        completeOnboarding()
        if (!showReceipt) return
        val maya = Managers.catalog.first { it.businessId == stand.id }
        val rate = OfflineProgress.managerCashPerMinute(stand, maya, state.permanentIncomeMultiplier)
        _celebration.value = MajorCelebration(
            "MAYA AT WORK", "Your stand now earns while you're away.", "★", "GUIDE",
            copyId = "first_manager",
            copyParams = listOf(EmpireNumberFormat.compact(rate))
        )
    }

    internal fun trackUpgrade(id: String): Boolean {
        if (!loaded || UpgradeProgression.trackableId(_state.value, id) == null) return false
        if (_meta.value.trackedUpgradeId == id) return true
        _meta.value = _meta.value.copy(trackedUpgradeId = id)
        viewModelScope.launch { persistNow() }
        return true
    }

    internal fun stopTrackingUpgrade(expectedId: String) {
        if (!loaded || _meta.value.trackedUpgradeId != expectedId) return
        _meta.value = _meta.value.copy(trackedUpgradeId = null)
        viewModelScope.launch { persistNow() }
    }

    internal fun buyUpgradeQuote(id: String, expectedRank: Int, shownCost: Int): Boolean {
        if (!loaded) return false
        val current = _state.value
        val upgrade = UpgradeProgression.resolvePurchase(current, id, expectedRank, shownCost) ?: return false
        _state.value = current.copy(
            gems = current.gems - upgrade.gemCost,
            upgradeRanks = current.upgradeRanks + (id to (expectedRank + 1)),
        )
        val meta = _meta.value
        _meta.value = meta.copy(
            gems = _state.value.gems,
            trackedUpgradeId = meta.trackedUpgradeId?.takeUnless { it == id },
        )
        _manualPurchaseCue.value += 1
        checkpointProgressSoon()
        return true
    }
    private fun grantGems(amount:Int){if(amount>0){_state.value=_state.value.copy(gems=safeGemAdd(_state.value.gems,amount));syncMetaCurrency();scheduleSave()}}
    fun activateProfitBoost(){requestProfitBoostAd()}
    fun activateProfitBoost(minutes: Int) {
        if (minutes <= 0) return
        val current = _state.value
        val end = extendProfitBoost(current.boostEndsAtMillis, System.currentTimeMillis(), minutes)
        _state.value = current.copy(boostEndsAtMillis = end)
        _meta.value = _meta.value.copy(boostEndsAtMillis = end)
        scheduleSave()
    }
    internal fun collectRewardsAtRiskBeforeAscension(shown: ReadyGoalBundle): Int {
        if (!loaded) return 0
        val before = _state.value
        val reset = Progression.prestigeReset(before) ?: return 0
        ensureChallengeWeek()
        val meta = _meta.value
        val current = ascensionRewardsAtRisk(before, meta, reset, LocalDate.now())
        if (!shown.fitsWallet(before.gems) || !shown.stillAvailableIn(current)) return 0
        applyGoalCredit(before, shown.updateClaims(meta), shown.count, shown.gemTotal)
        return shown.gemTotal
    }

    internal fun prestige(acceptedLoss: AscensionRewardLoss?): Boolean {
        if (!loaded || Progression.prestigeReward(_state.value.lifetimeCash) <= _state.value.prestigePoints) return false
        ensureChallengeWeek()
        val reset = prepareAscensionReset(_state.value, _meta.value, LocalDate.now(), acceptedLoss) ?: return false
        clearBriefOfflineCredit()
        clearDistrictOpening()
        rewardedGate.cancel()
        _offlineReceipt.value = null
        clearGoldenOrb()
        orbRewardJob?.cancel()
        _goldenOrbReward.value = null
        _state.value = reset
        _buyMode.value = BuyMode.X1
        _meta.value = _meta.value.copy(
            prestigeCount = if (_meta.value.prestigeCount == Int.MAX_VALUE) Int.MAX_VALUE else _meta.value.prestigeCount + 1,
            boostEndsAtMillis = reset.boostEndsAtMillis
        )
        _celebration.value = MajorCelebration("ASCENSION COMPLETE","Legacy power permanently increased.","◇","PRESTIGE", copyId = "ascension_complete")
        checkpointProgressSoon()
        return true
    }

    fun exportSave(): String = SaveTransfer.encode(_state.value, _meta.value)

    /** Applies a reviewed portable save, then confirms Android's durable write. */
    internal fun importSave(reviewed: SaveImportPreview) {
        if (!loaded || _saveImportStatus.value == SaveImportStatus.WRITING) return
        // Apply exactly the validated snapshot shown in the confirmation.
        _lastOfflineReport.value = null
        clearBriefOfflineCredit()
        val (importedState, importedMeta) = reviewed
        val sanitizedMeta = importedMeta.copy(
            gems = importedState.gems,
            boostEndsAtMillis = importedState.boostEndsAtMillis,
            highestEraSeen = maxOf(importedMeta.highestEraSeen, EmpireEras.current(importedState.eraLifetimeCash).index),
            onboardingCompleted = true,
            adsRemoved = _meta.value.adsRemoved,
            starterPackOwned = _meta.value.starterPackOwned
        )
        _state.value = importedState
        _meta.value = ChallengeRotation.rollWeek(importedState, sanitizedMeta)
        clearDistrictOpening()
        rewardedGate.cancel()
        _offlineReceipt.value = null
        orbRewardJob?.cancel()
        clearGoldenOrb()
        _goldenOrbReward.value = null
        _celebration.value = null
        _buyMode.value = BuyMode.X1
        saveImportedProgress()
    }

    internal fun retryImportedSave() {
        if (_saveImportStatus.value == SaveImportStatus.UNSAVED) saveImportedProgress()
    }

    internal fun clearImportNotice() {
        if (_saveImportStatus.value == SaveImportStatus.SAVED) {
            _saveImportStatus.value = SaveImportStatus.IDLE
        }
    }

    private fun saveImportedProgress() {
        _saveImportStatus.value = SaveImportStatus.WRITING
        viewModelScope.launch {
            if (persistNow(requireBackup = true)) {
                _saveImportStatus.value = SaveImportStatus.SAVED
                _celebration.value = MajorCelebration(
                    "SAVE RESTORED", "Your empire has been imported.", "◆", "SAVE", copyId = "save_restored",
                )
            } else {
                _saveImportStatus.value = SaveImportStatus.UNSAVED
            }
        }
    }

    /** Wipes all local progress and restarts from a fresh empire after double confirmation in the UI. */
    fun resetSave() {
        if (_saveImportStatus.value == SaveImportStatus.WRITING) return
        _saveImportStatus.value = SaveImportStatus.IDLE
        viewModelScope.launch {
            saveJob?.cancel()
            saveJob = null
            saveDirty = false
            // Reset the empire, not Play's delivery history. Persist both in one write.
            clearDistrictOpening()
            rewardedGate.cancel()
            val previousMeta = _meta.value
            _state.value = GameState()
            _meta.value = PlayerMeta(
                adsRemoved = previousMeta.adsRemoved,
                starterPackOwned = previousMeta.starterPackOwned
            )
            _offlineReceipt.value = null
            _celebration.value = null
            _buyMode.value = BuyMode.X1
            clearGoldenOrb()
            _goldenOrbReward.value = null
            if (loaded) persistNow()
        }
    }

    private fun checkEraUnlock(s:GameState){val era=EmpireEras.current(s.eraLifetimeCash);if(era.index>_meta.value.highestEraSeen){_meta.value=_meta.value.copy(highestEraSeen=era.index);_celebration.value=Celebrations.era(era);scheduleSave()}}
    private fun syncMetaCurrency(){_meta.value=_meta.value.copy(gems=_state.value.gems)}
    /**
     * Skip the routine debounce for a consequential voluntary action. Save the wallet,
     * game state and earned rewards with the existing atomic recovery checkpoint.
     */
    private fun checkpointProgressSoon() {
        viewModelScope.launch { persistProgressCheckpoint() }
    }

    /** Retry only a write. Never replay a purchase, payout, or ascension. */
    internal fun retryProgressSave() {
        if (!loaded || !_saveRetryAvailable.value || manualSaveRetryJob?.isActive == true) return
        if (BuildConfig.DEBUG) Log.d("ZeroEmpireSave", "MANUAL_SAVE_RETRY_REQUESTED")
        manualSaveRetryJob = viewModelScope.launch { persistProgressCheckpoint() }
    }

    private suspend fun persistProgressCheckpoint(nowMillis: Long = System.currentTimeMillis()): Boolean =
        persistNow(nowMillis, requireBackup = true).also { saved ->
            if (!saved) scheduleSave()
        }

    private fun scheduleSave(){
        if (!loaded) return
        saveDirty = true
        if (saveJob?.isActive == true) return
        saveJob = viewModelScope.launch {
            delay(350L)
            var checkpointFailures = 0
            while (appForeground && saveDirty) {
                if (!persistNow()) {
                    if (!checkpointVerificationPending || ++checkpointFailures >= 3) break
                    delay(1_000L)
                } else {
                    checkpointFailures = 0
                    if (saveDirty) delay(350L)
                }
            }
        }
    }
    private suspend fun persistNow(
        nowMillis: Long = System.currentTimeMillis(),
        requireBackup: Boolean = false
    ): Boolean {
        if (!loaded) return false
        // Capture the economy and delivery ledger together on the ViewModel dispatcher.
        saveDirty = false
        val verifyBackup = requireBackup || checkpointVerificationPending
        checkpointVerificationPending = false
        return try {
            repository.save(_state.value, _meta.value, purchaseCreditLedger.snapshot(), nowMillis, verifyBackup)
            if (verifyBackup && !checkpointVerificationPending) _saveRetryAvailable.value = false
            true
        } catch (_: IOException) {
            saveDirty = true
            _saveRetryAvailable.value = true
            // A retry must still verify recovery; a successful DataStore write alone is not enough.
            checkpointVerificationPending = true
            Log.w("ZeroEmpireSave", "Save unavailable; will retry")
            false
        }
    }
    private fun safeGemAdd(current:Int, amount:Int):Int = if(amount<=0) current else if(current>Int.MAX_VALUE-amount) Int.MAX_VALUE else current+amount
    private fun safeLongAdd(current:Long, amount:Long):Long = if(amount<=0) current else if(current>Long.MAX_VALUE-amount) Long.MAX_VALUE else current+amount
}

internal val GameState.canRestoreFirstEmpireGuide: Boolean
    get() = prestigePoints == 0 && (0 !in hiredManagerIds || businesses.none { it.id == 0 && it.level > 0 })
