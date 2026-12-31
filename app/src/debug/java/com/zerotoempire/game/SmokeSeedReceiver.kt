package com.zerotoempire.game

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

/** Debug-only state seeder used by the emulator functional smoke. */
class SmokeSeedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SEED) return
        val requestedCash = (intent.getStringExtra(EXTRA_CASH_TEXT)?.trim()?.toDoubleOrNull()
            ?: intent.getLongExtra(EXTRA_CASH, DEFAULT_CASH).toDouble())
            .takeIf { it.isFinite() }
            ?.coerceIn(0.0, EconomyMath.MAX_VALUE)
            ?: DEFAULT_CASH.toDouble()

        val overnightWorkshop = intent.getBooleanExtra("overnightWorkshopPreview", false)
        val fundedWorkshop = intent.getBooleanExtra("fundedWorkshopPreview", false)
        val splitWorkshop = overnightWorkshop && intent.getBooleanExtra("splitWorkshopCredit", false)
        val fundedAva = intent.getBooleanExtra("fundedAvaCityHire", false)
        val fundedLeo = intent.getBooleanExtra("fundedLeoCityHire", false)
        val fundedNova = intent.getBooleanExtra("fundedNovaCityHire", false)
        val fundedAtlas = intent.getBooleanExtra("fundedAtlasCityHire", false)
        val marsBudget = intent.getBooleanExtra("marsConstructionBudget", false)
        val marsBudgetCompetes = marsBudget && intent.getBooleanExtra("competingReinvestment", false)
        val noahProfileSaving = intent.getBooleanExtra("noahProfileSaving", false)
        val noahIntermediatePack = intent.getBooleanExtra("noahIntermediatePack", false)
        val offlineRepeatFrontier = intent.getBooleanExtra("offlineRepeatFrontier", false)
        val offlineBudgetDrops = intent.getBooleanExtra("offlineBudgetDrops", false)
        val offlineAfterAscension = intent.getBooleanExtra("offlineAfterAscension", false)
        val offlineFundsMars = intent.getBooleanExtra("offlineFundsMars", false)
        val offlineFundsNoah = intent.getBooleanExtra("offlineFundsNoah", false)
        val careerIncomeMission = fundedAva && intent.getBooleanExtra("careerIncomeMission", false)
        val finishPurchaseMission = fundedAva && intent.getBooleanExtra("finishPurchaseMission", false)
        if (overnightWorkshop || fundedWorkshop || fundedAva || fundedLeo || fundedNova || fundedAtlas || offlineFundsNoah || offlineFundsMars || offlineAfterAscension || offlineRepeatFrontier || offlineBudgetDrops || noahIntermediatePack || marsBudget || noahProfileSaving) {
            // Keep fixtures free of automatic upgrades unless they explicitly exercise them.
            // Production settings and the real reinvestment path are untouched.
            GameSettings.init(context.applicationContext)
            GameSettings.setAutoInvestEnabled(offlineBudgetDrops || marsBudget || noahProfileSaving)
        }

        runBlocking(Dispatchers.IO) {
            val repository = GameRepository(context.applicationContext)
            val save = repository.load()
            if (intent.getBooleanExtra("expiredDailyStreak", false)) {
                repository.save(
                    s = GameState(),
                    m = PlayerMeta(
                        totalTaps = 50L,
                        streakDays = 30,
                        lastDailyClaimEpochDay = java.time.LocalDate.now().minusDays(2).toEpochDay(),
                        onboardingCompleted = true,
                    ),
                    creditedPurchaseTokens = save.creditedPurchaseTokens,
                    requireBackup = true,
                )
                return@runBlocking
            }
            if (marsBudget) {
                val standLevel = if (marsBudgetCompetes) 100 else 9
                val businesses = defaultBusinesses().map { business ->
                    when (business.id) {
                        0 -> business.copy(level = standLevel)
                        6 -> business.copy(level = 9)
                        else -> business
                    }
                }
                val state = GameState(cash = 6_000_000_000.0, lifetimeCash = 100_000_000_000.0,
                    businesses = businesses, hiredManagerIds = setOf(0, 6))
                val nextLot = (firstIndustrialFrontier(state) as? IndustrialFrontier.Expand)?.nextLot
                check(nextLot?.id == 7)
                val plan = ManagerReinvestmentPlan.create(businesses, state.hiredManagerIds)
                check(plan.reservedFor?.id == 1 && plan.competesWith(BulkPurchase.cost(businesses[7], 1)) == marsBudgetCompetes)
                repository.save(
                    s = state,
                    m = PlayerMeta(totalPurchases = standLevel + 9L, onboardingCompleted = true,
                        highestEraSeen = EmpireEras.current(state.eraLifetimeCash).index),
                    creditedPurchaseTokens = save.creditedPurchaseTokens,
                    requireBackup = true,
                )
                return@runBlocking
            }
            if (noahProfileSaving) {
                val businesses = defaultBusinesses().map { business ->
                    when (business.id) {
                        0 -> business.copy(level = 45)
                        1 -> business.copy(level = 1)
                        else -> business
                    }
                }
                val capital = 600.0
                val hired = setOf(0)
                val plan = ManagerReinvestmentPlan.create(businesses, hired)
                check(plan.competesWith(Managers.catalog.first { it.businessId == 1 }.cost))
                check(!plan.canStart(capital))
                repository.save(
                    s = GameState(cash = capital, lifetimeCash = capital, businesses = businesses,
                        hiredManagerIds = hired),
                    m = PlayerMeta(totalPurchases = 46L, onboardingCompleted = true),
                    creditedPurchaseTokens = save.creditedPurchaseTokens,
                    requireBackup = true,
                )
                return@runBlocking
            }
            if (noahIntermediatePack) {
                val businesses = defaultBusinesses().map { business ->
                    when (business.id) {
                        0 -> business.copy(level = 23)
                        1 -> business.copy(level = 10)
                        else -> business
                    }
                }
                val capital = 4_250.0
                val state = GameState(cash = capital, lifetimeCash = capital, businesses = businesses,
                    hiredManagerIds = setOf(0))
                val rate = baseInvestmentInGameRate(state)
                val options = noahInvestmentOptions(state, rate)
                val cost = Managers.catalog.first { it.businessId == 1 }.cost
                val quote = checkNotNull(chooseNoahInvestment(options, capital, cost, rate))
                check(quote.option.business.id == 1 && quote.option.count in 2..14)
                check(nearNoahMilestone(options, capital, cost, rate, quote) == null)
                repository.save(
                    s = state,
                    m = PlayerMeta(totalPurchases = 33L, onboardingCompleted = true),
                    creditedPurchaseTokens = save.creditedPurchaseTokens,
                    requireBackup = true,
                )
                return@runBlocking
            }
            if (offlineRepeatFrontier || offlineBudgetDrops) {
                val now = System.currentTimeMillis()
                val awaySeconds = if (offlineBudgetDrops) 45L else 30L
                val left = now - awaySeconds * 1_000L
                val isDoubleEvent = LiveOps.currentEvent()?.incomeMultiplier == 2.0
                val levels = if (offlineBudgetDrops) listOf(45, 0, 0) else listOf(1, 1, if (isDoubleEvent) 19 else 25)
                val businesses = defaultBusinesses().map { it.copy(level = levels.getOrElse(it.id) { 0 }) }
                val career = 5_000_000.0
                val state = GameState(
                    cash = if (offlineBudgetDrops) 0.0 else 20_000.0,
                    lifetimeCash = career,
                    businesses = businesses,
                    hiredManagerIds = if (offlineBudgetDrops) setOf(0) else setOf(0, 1, 2),
                )
                val earned = OfflineProgress.calculate(state, left, now).cash
                val factoryCost = BulkPurchase.cost(businesses[3], 1)
                val techCost = BulkPurchase.cost(businesses[4], 1)
                val capital = if (offlineBudgetDrops) factoryCost - earned + 150.0 else state.cash
                check(capital in 0.0..<factoryCost)
                check(capital + earned in factoryCost..<techCost)
                val before = state.copy(cash = capital)
                val first = before.copy(cash = capital + earned)
                check(offlineConstructionOpportunity(before, first) == 3)
                repository.save(
                    s = before,
                    m = PlayerMeta(totalPurchases = levels.sum().toLong(), onboardingCompleted = true,
                        highestEraSeen = EmpireEras.current(career).index),
                    creditedPurchaseTokens = save.creditedPurchaseTokens,
                    now = left,
                    requireBackup = true,
                )
                return@runBlocking
            }
            if (offlineAfterAscension) {
                val businesses = defaultBusinesses().map { business ->
                    if (business.id == 0) business.copy(level = 9) else business
                }
                val capital = 1_400.0
                val career = 1_000_000.0
                val state = GameState(
                    cash = capital,
                    lifetimeCash = capital + BulkPurchase.cost(defaultBusinesses().first(), 9) + Managers.catalog.first().cost,
                    allTimeCash = career,
                    prestigePoints = 1,
                    businesses = businesses,
                    hiredManagerIds = setOf(0),
                )
                val workshopCost = BulkPurchase.cost(businesses[2], 1)
                check(BulkPurchase.cost(businesses[1], 1) < capital && capital < workshopCost)
                check(OfflineProgress.cashAtRate(state.automatedBaseIncomePerSecond, 90.0) > workshopCost - capital)
                repository.save(
                    s = state,
                    m = PlayerMeta(totalPurchases = 9L, onboardingCompleted = true,
                        highestEraSeen = EmpireEras.current(career).index),
                    creditedPurchaseTokens = save.creditedPurchaseTokens,
                    now = System.currentTimeMillis() - 90_000L,
                    requireBackup = true,
                )
                return@runBlocking
            }
            if (offlineFundsMars) {
                val businesses = defaultBusinesses().map { business ->
                    if (business.id in setOf(0, 5, 6)) business.copy(level = 1) else business
                }
                val capital = Managers.catalog.first { it.businessId == 5 }.cost - 1_000_000_000.0
                val lifetime = capital + 96_000_000_000.0
                val state = GameState(
                    cash = capital,
                    lifetimeCash = lifetime,
                    businesses = businesses,
                    hiredManagerIds = setOf(0, 6),
                )
                // An older shop is already affordable; the grant funds both Atlas and Mars.
                check(BulkPurchase.cost(businesses[1], 1) < capital)
                check(OfflineProgress.cashAtRate(state.automatedBaseIncomePerSecond, 7_200.0) > BulkPurchase.cost(businesses[7], 1) - capital)
                repository.save(
                    s = state,
                    m = PlayerMeta(totalPurchases = 3L, onboardingCompleted = true,
                        highestEraSeen = EmpireEras.current(lifetime).index),
                    creditedPurchaseTokens = save.creditedPurchaseTokens,
                    now = System.currentTimeMillis() - 7_200_000L,
                    requireBackup = true,
                )
                return@runBlocking
            }
            if (fundedNova || fundedAtlas) {
                val target = if (fundedAtlas) 5 else 4
                val businesses = defaultBusinesses().map { business ->
                    when (business.id) {
                        0 -> business.copy(level = 9)
                        in 1 until target -> business.copy(level = 1)
                        else -> business
                    }
                }
                val district = businesses.first { it.id == target }
                val manager = Managers.catalog.first { it.businessId == target }
                val capital = BulkPurchase.cost(district, 1) + manager.cost + 100.0
                repository.save(
                    s = GameState(
                        cash = capital,
                        lifetimeCash = capital,
                        businesses = businesses,
                        hiredManagerIds = (0 until target).toSet(),
                    ),
                    m = PlayerMeta(totalPurchases = target + 8L, onboardingCompleted = true),
                    creditedPurchaseTokens = save.creditedPurchaseTokens,
                )
                return@runBlocking
            }
            if (fundedLeo) {
                val businesses = defaultBusinesses().map { business ->
                    when (business.id) {
                        0 -> business.copy(level = 9)
                        1, 2 -> business.copy(level = 1)
                        else -> business
                    }
                }
                val factory = businesses.first { it.id == 3 }
                val leo = Managers.catalog.first { it.businessId == factory.id }
                val capital = BulkPurchase.cost(factory, 1) + leo.cost + 100.0
                repository.save(
                    s = GameState(
                        cash = capital,
                        lifetimeCash = capital,
                        businesses = businesses,
                        hiredManagerIds = setOf(0, 1, 2),
                    ),
                    m = PlayerMeta(totalPurchases = 11L, onboardingCompleted = true),
                    creditedPurchaseTokens = save.creditedPurchaseTokens,
                )
                return@runBlocking
            }
            if (intent.getBooleanExtra("eraArrival", false)) {
                val threshold = EmpireEras.catalog[1].requiredLifetimeCash
                repository.save(
                    s = GameState(cash = threshold - 1.0, lifetimeCash = threshold - 1.0),
                    m = PlayerMeta(onboardingCompleted = true),
                    creditedPurchaseTokens = save.creditedPurchaseTokens,
                )
                return@runBlocking
            }
            if (intent.getBooleanExtra("trackedUpgradeFunding", false)) {
                val today = java.time.LocalDate.now()
                val pastWeek = ChallengeRotation.weeklyKey(today.minusWeeks(1))
                repository.save(
                    s = GameState(
                        cash = 10.0, lifetimeCash = 10.0, gems = 3,
                        businesses = defaultBusinesses().map { it.copy(level = 0) },
                        upgradeRanks = mapOf("offline" to 2),
                    ),
                    m = PlayerMeta(
                        totalTaps = 50, challengeWeekTapBase = 50,
                        challengeWeekKey = ChallengeRotation.weeklyKey(today),
                        unclaimedPastChallengeIds = setOf("$pastWeek:tap"),
                        trackedUpgradeId = "offline",
                        onboardingCompleted = true,
                    ),
                    creditedPurchaseTokens = save.creditedPurchaseTokens,
                )
                return@runBlocking
            }
            if (intent.getBooleanExtra("weeklyLimitedWallet", false)) {
                repository.save(
                    s = GameState(
                        cash = 100.0,
                        lifetimeCash = ChallengeRotation.WEEKLY_WEALTH_TARGET,
                        gems = Int.MAX_VALUE - 55,
                    ),
                    m = PlayerMeta(
                        totalTaps = 500,
                        totalPurchases = 150,
                        challengeWeekKey = ChallengeRotation.weeklyKey(),
                        onboardingCompleted = true,
                    ),
                    creditedPurchaseTokens = save.creditedPurchaseTokens,
                )
                return@runBlocking
            }
            if (intent.getBooleanExtra("weeklyCarryover", false)) {
                val previous = ChallengeRotation.weeklyKey(java.time.LocalDate.now().minusWeeks(1))
                repository.save(
                    s = GameState(cash = 100.0, lifetimeCash = 100.0, gems = 3),
                    m = PlayerMeta(
                        totalTaps = 502,
                        challengeWeekTapBase = 2,
                        totalPurchases = 149,
                        challengeWeekKey = previous,
                        onboardingCompleted = true,
                    ),
                    creditedPurchaseTokens = save.creditedPurchaseTokens,
                )
                return@runBlocking
            }
            if (intent.getBooleanExtra(EXTRA_OFFLINE_CAP, false)) {
                val businesses = defaultBusinesses().map { business ->
                    if (business.id == 0) business.copy(level = 10) else business
                }
                repository.save(
                    s = GameState(
                        cash = 100.0,
                        lifetimeCash = 100.0,
                        businesses = businesses,
                        hiredManagerIds = setOf(0),
                        upgradeRanks = mapOf("offline" to 2),
                        gems = 20,
                    ),
                    m = PlayerMeta(onboardingCompleted = true),
                    creditedPurchaseTokens = save.creditedPurchaseTokens,
                    now = System.currentTimeMillis() - 12L * 3_600_000L,
                )
                return@runBlocking
            }
            if (intent.getBooleanExtra(EXTRA_DISTRICT_OPENING, false)) {
                val businesses = defaultBusinesses()
                val tech = businesses.first { it.id == 4 }
                val capital = tech.nextCost * 2.4
                // Enough for multiple levels, below the next unlock, no other income
                // before opening. Set equal balances so lifetime minus cash is spending.
                check(BulkPurchase.quote(tech, capital, BuyMode.MAX).count > 1)
                check(capital >= ContentUnlocks.thresholdForBusiness(tech.id) &&
                    capital < ContentUnlocks.thresholdForBusiness(tech.id + 1))
                repository.save(
                    s = GameState(cash = capital, lifetimeCash = capital, businesses = businesses),
                    m = PlayerMeta(onboardingCompleted = true, highestEraSeen = EmpireEras.current(capital).index),
                    creditedPurchaseTokens = save.creditedPurchaseTokens,
                )
                return@runBlocking
            }
            if (intent.getBooleanExtra(EXTRA_GUIDE_MILESTONE, false)) {
                val businesses = defaultBusinesses().map { business ->
                    if (business.id == 0) business.copy(level = 1) else business
                }
                val milestoneCost = BulkPurchase.cost(businesses.first(), 9)
                // Keep one explicit shop opening affordable after reaching level 10.
                val cash = milestoneCost + businesses.first { it.id == 1 }.nextCost + 5.0
                check(cash < Managers.catalog.first().cost)
                repository.save(
                    s = GameState(cash = cash, lifetimeCash = cash, businesses = businesses),
                    m = PlayerMeta(totalPurchases = 1L, onboardingCompleted = false),
                    creditedPurchaseTokens = save.creditedPurchaseTokens,
                )
                return@runBlocking
            }
            if (intent.getBooleanExtra(EXTRA_INVESTMENT_RETURN, false)) {
                val businesses = defaultBusinesses().map { business ->
                    when (business.id) {
                        0 -> business.copy(level = 14)
                        1 -> business.copy(level = 1)
                        else -> business
                    }
                }
                val stand = businesses.first()
                val shop = businesses[1]
                // Prevent a manager from buying while we compare the two manual offers.
                // This debug-only scenario is last; its setting never touches a real save.
                check(context.getSharedPreferences("zero_empire_settings", Context.MODE_PRIVATE)
                    .edit().putBoolean("auto_invest_enabled", false).commit())
                val capital = if (intent.getBooleanExtra(EXTRA_INVESTMENT_PACK, false)) {
                    BulkPurchase.cost(shop, 10) + 10.0
                } else {
                    shop.nextCost + stand.nextCost + 5.0
                }
                repository.save(
                    s = GameState(
                        cash = capital,
                        lifetimeCash = capital,
                        businesses = businesses,
                        hiredManagerIds = setOf(stand.id, shop.id),
                    ),
                    m = PlayerMeta(totalPurchases = 15L, onboardingCompleted = true),
                    creditedPurchaseTokens = save.creditedPurchaseTokens,
                )
                return@runBlocking
            }
            if (overnightWorkshop || fundedWorkshop || fundedAva || fundedLeo || offlineFundsNoah || intent.getBooleanExtra("noahCityHire", false)) {
                val businesses = defaultBusinesses().map { business ->
                    when (business.id) {
                        0 -> business.copy(level = if (finishPurchaseMission) 22 else 9)
                        1 -> business.copy(level = 1)
                        2 -> if (fundedAva) business.copy(level = 1) else business
                        else -> business
                    }
                }
                val managerId = if (fundedAva) 2 else 1
                val capital = if (careerIncomeMission) 50_000.0 else Managers.catalog.first { it.businessId == managerId }.cost
                repository.save(
                    s = GameState(
                        cash = when {
                            overnightWorkshop -> 0.0
                            fundedWorkshop -> businesses.first { it.id == 2 }.nextCost
                            offlineFundsNoah -> capital - 100.0
                            else -> capital
                        },
                        lifetimeCash = capital,
                        allTimeCash = if (careerIncomeMission) 90_000.0 else capital,
                        businesses = businesses,
                        hiredManagerIds = if (overnightWorkshop || fundedWorkshop || fundedAva) setOf(0, 1) else setOf(0),
                    ),
                    m = PlayerMeta(
                        totalPurchases = if (finishPurchaseMission) 24L else if (fundedAva) 11L else 10L,
                        onboardingCompleted = true,
                        claimedMissionIds = when {
                            careerIncomeMission -> setOf("tap_50", "buy_25")
                            fundedAva -> setOf("tap_50", "earn_100k")
                            else -> emptySet()
                        },
                    ),
                    creditedPurchaseTokens = save.creditedPurchaseTokens,
                    now = System.currentTimeMillis() - when {
                        splitWorkshop -> 33_000L
                        overnightWorkshop -> 180_000L
                        offlineFundsNoah -> 80_000L
                        else -> 0L
                    },
                )
                return@runBlocking
            }
            if (intent.getBooleanExtra(EXTRA_FIRST_EXPANSION, false)) {
                val businesses = defaultBusinesses().map { business ->
                    if (business.id == 0) business.copy(level = 9) else business
                }
                val stand = businesses.first()
                val shop = businesses.first { it.id == 1 }
                val capital = shop.nextCost * 3.0
                // Maya stops before the stand milestone. Cash and lifetime start
                // equal so their difference verifies the exact manual shop debit.
                check(stand.nextMilestone == 10 && BulkPurchase.quote(shop, capital, BuyMode.MAX).count > 1)
                repository.save(
                    s = GameState(
                        cash = capital,
                        lifetimeCash = capital,
                        businesses = businesses,
                        hiredManagerIds = setOf(stand.id),
                    ),
                    m = PlayerMeta(totalPurchases = 9L, onboardingCompleted = true),
                    creditedPurchaseTokens = save.creditedPurchaseTokens,
                )
                return@runBlocking
            }
            if (intent.getBooleanExtra(EXTRA_MAYA_BEFORE_STAND, false)) {
                val businesses = defaultBusinesses().map { it.copy(level = 0) }
                val stand = businesses.first { it.id == 0 }
                // Restore an intentional pre-hire and a hidden guide. The player
                // still has to restore guidance and open the stand by hand.
                repository.save(
                    s = GameState(
                        cash = stand.nextCost + 20.0,
                        businesses = businesses,
                        hiredManagerIds = setOf(stand.id),
                    ),
                    m = PlayerMeta(onboardingCompleted = true),
                    creditedPurchaseTokens = save.creditedPurchaseTokens,
                )
                return@runBlocking
            }
            if (intent.getBooleanExtra(EXTRA_INVESTMENT_MILESTONE, false)) {
                val businesses = defaultBusinesses().map { business ->
                    if (business.id == 0) business.copy(level = 9) else business
                }
                // The stand can reach its first milestone, while a hired shop manager
                // still has a closed business. Both actions must be initiated by the UI.
                val stand = businesses.first { it.id == 0 }
                val shop = businesses.first { it.id == 1 }
                val nextUnhired = businesses.filter { it.level == 0 && it.id != shop.id }.minOf { it.nextCost }
                // Give the old automatic opener enough to buy even after its reserve.
                // Staying unopened is now evidence of the rule, not of insufficient cash.
                repository.save(
                    s = GameState(
                        cash = stand.nextCost + nextUnhired + 3 * shop.nextCost,
                        lifetimeCash = ContentUnlocks.thresholdForBusiness(shop.id),
                        businesses = businesses,
                        hiredManagerIds = setOf(shop.id),
                        boostEndsAtMillis = System.currentTimeMillis() + 300_000L,
                    ),
                    m = PlayerMeta(onboardingCompleted = true),
                    creditedPurchaseTokens = save.creditedPurchaseTokens,
                )
                return@runBlocking
            }
            if (intent.getBooleanExtra(EXTRA_WEEKLY_AFTER_ASCENSION, false)) {
                val week = ChallengeRotation.weeklyKey()
                val taps = maxOf(save.meta.totalTaps, 350L)
                // Model the saved post-ascension state: low run cash,
                // already collected wealth badge, and one live 70% goal.
                repository.save(
                    s = save.state.copy(cash = 10.0, lifetimeCash = 10.0),
                    m = save.meta.copy(
                        totalTaps = taps,
                        challengeWeekKey = week,
                        challengeWeekTapBase = taps - 350,
                        challengeWeekPurchaseBase = save.meta.totalPurchases,
                        challengeWeekPrestigeBase = save.meta.prestigeCount,
                        claimedChallengeIds = save.meta.claimedChallengeIds
                            .filterNot { it.startsWith("$week:") }.toSet() + "$week:wealth",
                    ),
                    creditedPurchaseTokens = save.creditedPurchaseTokens,
                )
                return@runBlocking
            }
            val seededCash = maxOf(save.state.cash, requestedCash)
            repository.save(
                s = save.state.copy(
                    cash = seededCash,
                    lifetimeCash = maxOf(save.state.lifetimeCash, seededCash),
                    allTimeCash = maxOf(save.state.allTimeCash, seededCash),
                ),
                m = if (intent.getBooleanExtra(EXTRA_KEEP_GUIDE, false)) save.meta
                    else save.meta.copy(onboardingCompleted = true),
                creditedPurchaseTokens = save.creditedPurchaseTokens
            )
        }
    }

    companion object {
        const val ACTION_SEED = "com.zerotoempire.game.DEBUG_SMOKE_SEED"
        private const val EXTRA_OFFLINE_CAP = "offlineCap"
        private const val EXTRA_DISTRICT_OPENING = "districtOpening"
        private const val EXTRA_GUIDE_MILESTONE = "guideMilestone"
        private const val EXTRA_INVESTMENT_RETURN = "investmentReturn"
        private const val EXTRA_INVESTMENT_PACK = "investmentPack"
        private const val EXTRA_FIRST_EXPANSION = "firstExpansion"
        private const val EXTRA_MAYA_BEFORE_STAND = "mayaBeforeStand"
        private const val EXTRA_KEEP_GUIDE = "keepGuide"
        private const val EXTRA_WEEKLY_AFTER_ASCENSION = "weeklyAfterAscension"
        private const val EXTRA_INVESTMENT_MILESTONE = "investmentMilestone"
        const val EXTRA_CASH = "cash"
        const val EXTRA_CASH_TEXT = "cashText"
        const val DEFAULT_CASH = 3_000L
    }
}
