package com.zerotoempire.game

import android.widget.Toast
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.lazy.rememberLazyListState
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.sin
import kotlinx.coroutines.delay

private const val CITY_STAGE_KEY = "empire-city-stage"

private data class CityIncomeReadout(
    val permanent: Double,
    val boost: Double,
    val event: Double,
) {
    val multiplier: Double get() = permanent * boost * event
    fun businessRate(base: Double): Double = base * permanent * boost * event
}

private val CORE_ERA_SPRITES = intArrayOf(
 R.drawable.zte_power_core_t0_final,
 R.drawable.zte_power_core_t1_final,
 R.drawable.zte_power_core_t2_final,
 R.drawable.zte_power_core_t3_final,
 R.drawable.zte_power_core_t4_final,
 R.drawable.zte_power_core_t5_final,
 R.drawable.zte_power_core_t6_final
)

/** World-first Empire surface defined by AAA_WORLD_SPRITE_BIBLE.md.
 * Economy and save behavior remain delegated to the existing GameViewModel.
 */
@Composable
internal fun AscendantCityEmpireWorld(
    vm: GameViewModel,
    buyMode: BuyMode,
    initialListIndex: Int = 0,
    initialListOffset: Int = 0,
    missionRoute: MissionRoute? = null,
    onMissionRouteHandled: () -> Unit = {},
    onReturnToInvestmentMission: (() -> Unit)? = null,
    investmentMissionId: String? = null,
    cityCovered: Boolean = false,
    returnInspectedLotId: Int? = null,
    onInspectedLotRestored: () -> Unit = {},
    revealHiringGoalId: Int? = null,
    onHiringGoalHandoff: (Int?) -> Unit = {},
    onOpenDistrictManager: (Int, Int, Int, Boolean) -> Unit = { _, _, _, _ -> },
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val settings by GameSettings.state.collectAsStateWithLifecycle()
    val lastOpening by vm.districtOpening.collectAsStateWithLifecycle()
    val openingReceipt = lastOpening.takeUnless { cityCovered }

    // A cash tick changes neither the business list nor its manager assignments.
    val depth = remember(state.businesses) { state.portfolioDepthMultiplier }
    val businessRate = remember(state.businesses, state.hiredManagerIds) {
        state.businesses.sumOf(state::businessIncome)
    }
    val readout = CityIncomeReadout(
        state.permanentIncomeMultiplierAtDepth(depth),
        state.boostMultiplier,
        state.eventMultiplier,
    )
    val incomeRate = scaledPortfolioIncome(businessRate, readout.multiplier)
    val coreTap = state.tapValueAtIncome(incomeRate)
    val bracket = ContentUnlocks.businessVisibilityBracket(state.eraLifetimeCash)
    val (visible, nextLocked) = remember(state.businesses, bracket) {
        val visibleBusinesses = state.businesses.filter { ContentUnlocks.isBusinessVisible(it.id, bracket) }
        val nextHidden = state.businesses.firstOrNull { !ContentUnlocks.isBusinessVisible(it.id, bracket) }
        visibleBusinesses to nextHidden
    }
    // After the first hire, expose one concrete expansion instead of repeatedly
    // suggesting cheaper stand upgrades. End the handoff once another district
    // beyond the shop is operating or Noah (or another manager) is hired.
    val firstExpansionShop = remember(visible, state.businesses, state.hiredManagerIds, state.prestigePoints) {
        if (state.prestigePoints == 0 && state.hiredManagerIds == setOf(0) &&
            state.businesses.any { it.id == 0 && it.level > 0 } &&
            state.businesses.none { it.id > 1 && it.level > 0 }
        ) visible.firstOrNull { it.id == 1 } else null
    }
    val firstShopOpeningPlan = remember(firstExpansionShop) {
        firstExpansionShop?.takeIf { it.level == 0 }?.let { CityInvestmentPlan.create(it, BuyMode.X1) }
    }
    val reinvestmentPlan = remember(state.businesses, state.hiredManagerIds) {
        ManagerReinvestmentPlan.create(state.businesses, state.hiredManagerIds)
    }
    val activeReinvestment = reinvestmentPlan.takeIf { settings.autoInvestEnabled }
    val shopReserveProtected = firstShopOpeningPlan != null && reinvestmentPlan.reservedFor?.id == 1
    val manualReinvestmentGate = if (
        settings.autoInvestEnabled && firstExpansionShop == null && reinvestmentPlan.candidates.isEmpty()
    ) {
        reinvestmentPlan.nextManualMilestone?.let { state.businesses.getOrNull(it.index) }
    } else null
    val firstShopManager = remember(firstExpansionShop?.level) {
        if ((firstExpansionShop?.level ?: 0) > 0) Managers.catalog.firstOrNull { it.businessId == 1 }
        else null
    }
    val afterNoah = remember(state.businesses, state.hiredManagerIds, state.prestigePoints) {
        if (state.prestigePoints != 0 || (0 !in state.hiredManagerIds || 1 !in state.hiredManagerIds) ||
            state.businesses.none { it.id == 0 && it.level > 0 } ||
            state.businesses.any { it.id > 1 && it.level > 0 }
        ) null
        else {
            val shop = state.businesses.firstOrNull { it.id == 1 && it.level > 0 }
            val workshop = state.businesses.firstOrNull { it.id == 2 && it.level == 0 }
            val noah = Managers.catalog.firstOrNull { it.businessId == 1 }
            if (shop != null && workshop != null && noah != null) Triple(shop, workshop, noah) else null
        }
    }
    val industrialGoal = remember(state.businesses, state.hiredManagerIds, state.prestigePoints, bracket) {
        firstIndustrialFrontier(state)
    }
    val industrialHiringGoal = industrialGoal as? IndustrialFrontier.Hire
    val managedIndustrialGoal = industrialGoal as? IndustrialFrontier.Expand
    val newestDistrict = visible.lastOrNull()?.takeIf { visible.size > 4 }
    val era = EmpireEras.current(state.eraLifetimeCash)
    var showSettings by rememberSaveable { mutableStateOf(false) }
    // Keep an open preview tied to the same district even if idle income unlocks it.
    var inspectedLotId by rememberSaveable { mutableStateOf<Int?>(null) }
    LaunchedEffect(returnInspectedLotId, cityCovered) {
        if (returnInspectedLotId != null && !cityCovered) {
            inspectedLotId = returnInspectedLotId
            onInspectedLotRestored()
        }
    }
    val inspectedLot = remember(inspectedLotId, state.businesses) {
        inspectedLotId?.let { id -> state.businesses.firstOrNull { it.id == id } }
    }
    val listState = rememberLazyListState(initialListIndex, initialListOffset)
    val scope = rememberCoroutineScope()
    val ascensionReady = LateGame.recommendedPrestige(state.prestigePoints, state.lifetimeCash)
    val context = LocalContext.current
    val reducedMotion = MotionQuality.reducedMotion(context)
    val showAscensionProgress: () -> Unit = {
        // Ascension is the last real entry; the dock already reserves its own space.
        val target = listState.layoutInfo.totalItemsCount - 1
        if (target >= 0) {
            scope.launch {
                if (reducedMotion) listState.scrollToItem(target)
                else listState.animateScrollToItem(target)
            }
        }
    }
    val reopeningStand = remember(
        state.prestigePoints, state.businesses, state.hiredManagerIds,
        state.upgradeRanks, state.transcendenceMultiplier,
    ) { ascensionStandQuote(state) }
    // Pausing from the roster must always have a visible way to resume at
    // the top of the city, even while the more specific Noah goal is active.
    val showReinvestmentBanner = state.hiredManagerIds.isNotEmpty() && !settings.autoInvestEnabled
    // HUD plus the optional sections that precede the city stage.
    val stageIndex = 1 + listOf(showReinvestmentBanner, ascensionReady, reopeningStand != null).count { it }
    // The goals shortcut must land at the quantity controls immediately above
    // the advisor, not at an early recruitment or automatic-purchase card.
    val hasEarlyDistrictGoal = firstShopManager != null || afterNoah != null ||
        industrialHiringGoal != null || managedIndustrialGoal != null
    val purchaseModeIndex = stageIndex + 1 +
        (if (hasEarlyDistrictGoal) 1 else 0) +
        (if (manualReinvestmentGate != null) 1 else 0)
    val openingHiringGoalId = when {
        firstShopOpeningPlan != null -> firstExpansionShop?.id
        afterNoah != null && state.hiredManagerIds == setOf(0, 1) -> afterNoah.second.id
        else -> managedIndustrialGoal?.nextLot?.id
    }
    val visibleHiringGoalId = firstShopManager?.businessId ?: industrialHiringGoal?.manager?.businessId
    val cityReadyForHandoff = !cityCovered && !showSettings && inspectedLotId == null && returnInspectedLotId == null
    LaunchedEffect(revealHiringGoalId, visibleHiringGoalId, cityReadyForHandoff, stageIndex) {
        val pending = revealHiringGoalId
        if (pending != null && cityReadyForHandoff) {
            // Keep the paid construction receipt in place inside the lot. Once
            // it closes, land on the corresponding hiring goal, not the advisor.
            if (pending == visibleHiringGoalId) listState.requestScrollToItem(stageIndex + 1)
            onHiringGoalHandoff(null)
        }
    }
    LaunchedEffect(missionRoute, cityCovered) {
        if (missionRoute == null || cityCovered) return@LaunchedEffect
        val count = snapshotFlow { listState.layoutInfo.totalItemsCount }.first { it > 0 }
        val target = when (missionRoute) {
            MissionRoute.CORE -> stageIndex
            MissionRoute.DISTRICTS -> purchaseModeIndex
            MissionRoute.ASCENSION -> count - 1
            MissionRoute.MANAGERS -> 0
        }
        listState.scrollToItem(target.coerceIn(0, count - 1))
        onMissionRouteHandled()
    }
    val stageOnscreen by remember(listState) {
        derivedStateOf { listState.layoutInfo.visibleItemsInfo.any { it.key == CITY_STAGE_KEY } }
    }
    val orb by vm.goldenOrb.collectAsStateWithLifecycle()
    val orbReward by vm.goldenOrbReward.collectAsStateWithLifecycle()
    val orbSpotsVisible by remember(listState) {
        derivedStateOf {
            val layout = listState.layoutInfo
            val stage = layout.visibleItemsInfo.firstOrNull { it.key == CITY_STAGE_KEY }
                ?: return@derivedStateOf 0
            var visibleSpots = 0
            for (spot in 0 until GOLDEN_ORB_SPOT_COUNT) {
                val center = stage.offset + stage.size * goldenOrbVerticalFraction(spot)
                // Include space for the touch target and its caption.
                if (center - stage.size * .13f >= layout.viewportStartOffset &&
                    center + stage.size * .16f <= layout.viewportEndOffset
                ) visibleSpots = visibleSpots or (1 shl spot)
            }
            visibleSpots
        }
    }
    var cityPostcardPreview by remember { mutableStateOf<EmpireSharePayload?>(null) }
    var inspectedEraIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    val cityInteractive = !showSettings && !cityCovered && inspectedLot == null &&
        cityPostcardPreview == null && inspectedEraIndex == null
    DisposableEffect(vm, cityInteractive, orbSpotsVisible) {
        vm.setGoldenOrbVisibleSpots(if (cityInteractive) orbSpotsVisible else 0)
        onDispose { vm.setGoldenOrbVisibleSpots(0) }
    }
    val cityClock = rememberCityWorldClock(
        reducedMotion = reducedMotion,
        stageVisible = stageOnscreen && cityInteractive,
    )
    CompositionLocalProvider(LocalCityClock provides cityClock) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "city-hud") { AscendantCompactHud(state, incomeRate, readout.multiplier, onOpenSettings = { showSettings = true }) }
        // Keep the way back to automatic purchases above the city, even on a
        // small screen or with large text. No extra panel in the default mode.
        if (showReinvestmentBanner) {
            item(key = "city-reinvestment-paused") { InvestmentSavingControl(autoReinvests = false) }
        }
        if (ascensionReady) {
            // The only production path to ascension used to live in an unused
            // private tab. Surface it at the top and scroll to the real card.
            item {
                EmpirePanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .clickable(role = Role.Button, onClick = showAscensionProgress),
                    shape = RoundedCornerShape(14.dp),
                    accent = EmpireColors.Gold,
                    strong = true,
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.ascension_ready), color = EmpireColors.GoldBright, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
                            Text(stringResource(R.string.ascension_ready_hint), color = EmpireColors.TextSecondary, fontSize = 10.sp)
                        }
                        Text(stringResource(R.string.view_arrow), color = EmpireColors.Gold, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
        // A new run can keep a late era while all lots are empty. Give it a
        // clear first action without replaying the original onboarding.
        if (reopeningStand != null) {
            item(key = "city-new-run") {
                AscensionRestartCard(vm, reopeningStand, state.cash)
            }
        }
        item(key = CITY_STAGE_KEY) {
            val configuration = LocalConfiguration.current
            val stageHeight = CitySceneLayout.stageHeightDp(configuration.screenWidthDp, configuration.screenHeightDp)
            BoxWithConstraints(Modifier.fillMaxWidth().height(stageHeight)) {
                AscendantCityStage(
                    eraIndex = era.index,
                    modifier = Modifier.fillMaxSize(),
                    state = state,
                    clock = cityClock,
                    heroLotCount = if (nextLocked != null) 4 else visible.take(4).size,
                )
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    EraChip(era.index + 1, eraName(era))
                    EmpireStatChip(
                        label = stringResource(R.string.city_districts_built, state.businesses.count { it.level > 0 }, state.businesses.size),
                        accent = EmpireColors.Cyan,
                    )
                }
                // Local oval pedestal vignette under the Power Core: calms the busiest
                // center strip while leaving the side cards and flanking street readable.
                Canvas(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(146.dp)) {
                    val cx = size.width * .5f
                    val cy = size.height * .72f
                    val radius = size.width * .52f
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xE0081120), Color(0x8C081120), Color.Transparent),
                            center = Offset(cx, cy),
                            radius = radius,
                        ),
                        topLeft = Offset(size.width * .10f, size.height * .04f),
                        size = Size(size.width * .80f, size.height * .96f),
                    )
                }
                visible.take(4).forEachIndexed { index, business ->
                    val slot = CitySceneLayout.heroLots[index]
                    val position = heroLotOffset(slot, maxWidth, maxHeight)
                    AscendantHeroLot(
                        vm = vm,
                        business = business,
                        state = state,
                        mode = buyMode,
                        onInspect = { inspectedLotId = business.id },
                        modifier = Modifier.offset(x = position.x, y = position.y),
                        openingReceipt = openingReceipt?.takeIf { it.businessId == business.id },
                    )
                }
                if (nextLocked != null && visible.size < 4) {
                    val slot = CitySceneLayout.heroLots[visible.take(4).size.coerceIn(0, 3)]
                    val position = heroLotOffset(slot, maxWidth, maxHeight)
                    AscendantLockedLot(
                        business = nextLocked,
                        runCapital = state.lifetimeCash,
                        onInspect = { inspectedLotId = nextLocked.id },
                        modifier = Modifier.offset(x = position.x, y = position.y),
                    )
                }
                AscendantCorePlaza(eraIndex = era.index, tapValue = coreTap, tap = vm::tap, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp))
                GoldenOrbOverlay(
                    orb = orb?.takeIf { cityInteractive && (orbSpotsVisible and (1 shl it.spot)) != 0 },
                    reward = orbReward.takeIf { cityInteractive },
                    onClaim = vm::claimGoldenOrb,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        // This goal stays above the live adviser: changes to an affordable MAX
        // pack must not move either of Noah's touch targets while the player taps.
        if (firstExpansionShop != null && firstShopManager != null) {
            item(key = "city-first-shop-hire") {
                FirstExpansionHiringCard(
                    business = firstExpansionShop,
                    manager = firstShopManager,
                    state = state,
                    autoReinvests = settings.autoInvestEnabled,
                    autoCanCompete = settings.autoInvestEnabled && reinvestmentPlan.competesWith(firstShopManager.cost),
                    onHire = { vm.hireOpenedManagerQuote(firstShopManager.businessId, firstShopManager.cost) },
                    onBuyFasterQuote = vm::buyNoahFastTrackQuote,
                    onViewManager = {
                        onOpenDistrictManager(
                            firstShopManager.businessId, listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset, false,
                        )
                    },
                )
            }
        } else if (afterNoah != null) {
            val (shop, workshop, noah) = afterNoah
            // Reuse the hiring card's slot so it turns into the next goal in place.
            item(key = "city-first-shop-hire") {
                FirstManagedExpansionCard(
                    shop = shop,
                    workshop = workshop,
                    noah = noah,
                    permanentMultiplier = state.permanentIncomeMultiplier,
                    eraCapital = state.eraLifetimeCash,
                    runCapital = state.lifetimeCash,
                    wallet = state.cash,
                    permanentRate = scaledPortfolioIncome(businessRate, readout.permanent),
                    autoReinvests = settings.autoInvestEnabled,
                    budgetProtected = reinvestmentPlan.reserve >= BulkPurchase.cost(workshop, 1),
                    autoCanCompete = settings.autoInvestEnabled &&
                        reinvestmentPlan.competesWith(BulkPurchase.cost(workshop, 1)),
                    onInspect = { inspectedLotId = workshop.id },
                )
            }
        } else if (industrialHiringGoal != null) {
            val (district, manager) = industrialHiringGoal
            item(key = "city-first-shop-hire") {
                IndustrialHiringGoalCard(
                    district = district,
                    manager = manager,
                    state = state,
                    permanentMultiplier = readout.permanent,
                    autoReinvests = settings.autoInvestEnabled,
                    autoCanCompete = settings.autoInvestEnabled && reinvestmentPlan.competesWith(manager.cost),
                    onHire = { vm.hireOpenedManagerQuote(manager.businessId, manager.cost) },
                    onViewManager = {
                        onOpenDistrictManager(
                            manager.businessId, listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset, false,
                        )
                    },
                )
            }
        } else if (managedIndustrialGoal != null) {
            val (district, nextLot, manager) = managedIndustrialGoal
            item(key = "city-first-shop-hire") {
                ManagedIndustrialExpansionCard(
                    district = district,
                    nextLot = nextLot,
                    manager = manager,
                    state = state,
                    permanentRate = scaledPortfolioIncome(businessRate, readout.permanent),
                    autoReinvests = settings.autoInvestEnabled,
                    budgetProtected = reinvestmentPlan.reserve >= BulkPurchase.cost(nextLot, 1),
                    autoCanCompete = settings.autoInvestEnabled &&
                        reinvestmentPlan.competesWith(BulkPurchase.cost(nextLot, 1)),
                    onInspect = { inspectedLotId = nextLot.id },
                )
            }
        }
        // Make the economy playable without hunting through a long district list.
        // Quotes and purchases use the same ViewModel path as every business lot.
        if (manualReinvestmentGate != null) {
            item(key = "city-manual-reinvestment-gate") {
                CityManualReinvestmentGate(state, manualReinvestmentGate) {
                    onOpenDistrictManager(
                        manualReinvestmentGate.id, listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset, false,
                    )
                }
            }
        }
        item(key = "city-purchase-mode") {
            Column {
                if (onReturnToInvestmentMission != null) {
                    TextButton(
                        onClick = onReturnToInvestmentMission,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).heightIn(min = 48.dp),
                    ) {
                        Text(
                            stringResource(R.string.city_investment_return_to_goals),
                            color = EmpireColors.Cyan, fontWeight = FontWeight.Bold,
                        )
                    }
                }
                PurchaseModeRailWorld(vm, buyMode)
            }
        }
        item(key = "city-investment-advisor") {
            val plans = remember(visible, newestDistrict?.id, buyMode) {
                visible.mapNotNull { business ->
                    // The newly introduced district always opens one level at a time.
                    val mode = if (business.id == newestDistrict?.id && business.level == 0) BuyMode.X1 else buyMode
                    CityInvestmentPlan.create(business, mode)
                }
            }
            val openingQuote = firstShopOpeningPlan?.quote(state.cash, EconomyMath.finite(state.cash))
            val nextInvestment = openingQuote ?: chooseCityInvestment(plans, state.cash)
            nextInvestment?.let { quote ->
                val business = quote.business
                var staleQuote by remember(business.id) { mutableStateOf(false) }
                val canBuy = quote.canBuy
                val nextLevel = business.level + quote.count
                val openingFirstShop = openingQuote != null
                val buyLabel = if (openingFirstShop) {
                    stringResource(R.string.first_expansion_open, moneyV2(quote.cost))
                } else cityPurchaseLabel(quote.count, quote.cost)
                val milestoneFactor = remember(business.level, nextLevel) {
                    val before = GameEconomy.milestoneMultiplier(business.level)
                    val after = GameEconomy.milestoneMultiplier(nextLevel)
                    (after / before).toLong()
                }
                val gains = remember(
                    state.businesses, state.hiredManagerIds, state.upgradeRanks, state.prestigePoints,
                    state.transcendenceMultiplier, business.id, nextLevel,
                ) {
                    projectedInvestmentIncome(state, business, nextLevel)
                }
                val remaining = (quote.cost - state.cash).coerceAtLeast(0.0)
                val autoReinvests = state.hiredManagerIds.isNotEmpty() && settings.autoInvestEnabled
                val waitLabel = when {
                    canBuy -> null
                    autoReinvests && openingFirstShop && shopReserveProtected ->
                        stringResource(R.string.first_expansion_reserve)
                    autoReinvests -> stringResource(R.string.investment_auto_saving_notice)
                    gains.currentInGameBase <= 0.0 -> null
                    else -> {
                        val seconds = remaining / gains.currentInGameBase
                        investmentDuration(seconds)?.let { stringResource(R.string.investment_base_eta, it) }
                    }
                }
                // This is a base earn-back estimate, not the saving time or a boost promise.
                val paybackSeconds = if (gains.inGame > 0.0) quote.cost / gains.inGame else Double.POSITIVE_INFINITY
                val payback = if (canBuy) investmentPaybackDuration(paybackSeconds)?.let {
                    stringResource(R.string.investment_base_payback, it)
                } else null
                EmpirePanel(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp),
                    shape = RoundedCornerShape(18.dp),
                    accent = if (canBuy) EmpireColors.Gold else EmpireColors.Cyan,
                    strong = canBuy,
                    shimmer = canBuy,
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        val stackPrice = LocalDensity.current.fontScale >= 1.2f ||
                            LocalConfiguration.current.screenWidthDp < 360
                        val detail: @Composable (Modifier) -> Unit = { layoutModifier ->
                            Column(layoutModifier) {
                                Text(
                                    stringResource(R.string.next_investment),
                                    color = EmpireColors.Gold,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 1.4.sp,
                                )
                                Text(
                                    businessName(business),
                                    color = EmpireColors.TextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    if (openingFirstShop) stringResource(R.string.first_expansion_reason)
                                    else stringResource(R.string.city_level_transition, business.level, nextLevel),
                                    color = EmpireColors.Cyan,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (staleQuote) {
                                    Text(
                                        stringResource(R.string.investment_quote_changed),
                                        color = EmpireColors.GoldBright,
                                        fontSize = 11.sp,
                                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                    )
                                }
                                if (milestoneFactor > 1L) {
                                    Text(
                                        stringResource(R.string.investment_milestone_factor, milestoneFactor),
                                        color = EmpireColors.GoldBright,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                if (gains.inGame > 0.0) {
                                    Text(
                                        stringResource(R.string.investment_base_gain, moneyV2(gains.inGame)),
                                        color = EmpireColors.TextSecondary,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                if (state.hiredManagerIds.isNotEmpty()) {
                                    Text(
                                        if (gains.offline > 0.0) {
                                            stringResource(R.string.investment_offline_gain, moneyV2(gains.offline))
                                        } else {
                                            stringResource(R.string.investment_no_offline_gain)
                                        },
                                        color = if (gains.offline > 0.0) EmpireColors.Success else EmpireColors.TextSecondary,
                                        fontSize = 10.sp,
                                    )
                                }
                                payback?.let {
                                    Text(
                                        it,
                                        color = EmpireColors.TextSecondary,
                                        fontSize = 10.sp,
                                    )
                                }
                            }
                        }
                        val price: @Composable () -> Unit = {
                            if (!canBuy) {
                                Column(horizontalAlignment = if (stackPrice) Alignment.Start else Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        moneyV2(quote.cost),
                                        color = EmpireColors.TextPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Black,
                                    )
                                    Text(
                                        stringResource(R.string.investment_shortfall, moneyV2(remaining)),
                                        color = EmpireColors.TextSecondary,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black,
                                    )
                                    waitLabel?.let {
                                        Text(
                                            it,
                                            color = EmpireColors.Cyan,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = if (stackPrice) androidx.compose.ui.text.style.TextAlign.Start else androidx.compose.ui.text.style.TextAlign.End,
                                        )
                                    }
                                }
                            }
                        }
                        val header = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)
                        if (stackPrice) {
                            Column(header, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                detail(Modifier.fillMaxWidth())
                                price()
                            }
                        } else {
                            Row(header, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                detail(Modifier.weight(1f))
                                price()
                            }
                        }
                        if (investmentMissionId != null) {
                            InvestmentMissionForecast(
                                vm = vm,
                                state = state,
                                missionId = investmentMissionId,
                                business = business,
                                quotedCount = quote.count,
                                quoteAffordable = canBuy,
                            )
                        }
                        if (!openingFirstShop) {
                            DistrictGrowthPreview(
                                business, nextLevel,
                                Modifier.padding(horizontal = 14.dp).padding(bottom = 5.dp),
                            )
                        }
                        if (canBuy && buyLabel != null) {
                            Button(
                                onClick = {
                                    val bought = vm.buyInvestmentQuote(business.id, business.level, quote.count, quote.cost)
                                    staleQuote = !bought
                                    if (bought && business.level == 0 && business.id == openingHiringGoalId) {
                                        onHiringGoalHandoff(business.id)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(bottom = 10.dp).heightIn(min = 48.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmpireColors.Gold,
                                    contentColor = Color(0xFF202034),
                                ),
                            ) {
                                Text(buyLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (openingFirstShop) {
                            // Keep the paid opening above the optional funding details.
                            // The forecast is read-only and uses the same level-one
                            // manager rate as the direct district quote.
                            DistrictOpeningForecast(
                                district = business,
                                state = state,
                                price = quote.cost,
                                showWalletShortfall = true,
                                modifier = Modifier.padding(horizontal = 14.dp).padding(bottom = 10.dp),
                                showOpeningReturn = false,
                                activeReinvestment = activeReinvestment,
                            )
                            DistrictGrowthPreview(
                                business, nextLevel,
                                Modifier.padding(horizontal = 14.dp).padding(bottom = 5.dp),
                            )
                        }
                    }
                }
                if (autoReinvests && !canBuy && firstShopManager == null) {
                    InvestmentSavingControl(autoReinvests = true)
                }
                // Compare exact, equally sized purchases. Do not compare a partial pack,
                // MAX, or milestone mode where the district can change the quantity.
                val packSize = buyMode.fixedCount
                if (canBuy && packSize != null && quote.count == packSize &&
                    firstExpansionShop == null && business.level > 0
                ) {
                    val options = remember(
                        visible, state.businesses, state.hiredManagerIds, state.upgradeRanks,
                        state.prestigePoints, state.transcendenceMultiplier, packSize, business.id,
                    ) {
                        val baseline = baseInvestmentRates(state)
                        visible.mapNotNull { other ->
                            if (other.id == business.id || other.level <= 0 || other.level > Int.MAX_VALUE - packSize) {
                                return@mapNotNull null
                            }
                            val cost = BulkPurchase.cost(other, packSize)
                            if (!cost.isFinite() || cost <= 0.0) return@mapNotNull null
                            val forecast = projectedInvestmentIncome(state, other, other.level + packSize, baseline)
                            InvestmentAlternative(other, packSize, cost, forecast.inGame, forecast.offline)
                        }
                    }
                    val alternative = chooseInvestmentAlternative(
                        options, quote, state.cash, gains.inGame, gains.offline,
                    )
                    alternative?.let { choice ->
                        InvestmentAlternativeCard(choice, paybackSeconds) { offer ->
                            if (!vm.buyInvestmentQuote(offer.business.id, offer.business.level, offer.count, offer.cost)) {
                                Toast.makeText(context, R.string.investment_quote_changed, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            }
        }
        item { EmpirePulseBar(state) }
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EmpireSectionHeader(
                    title = stringResource(R.string.district_network),
                    modifier = Modifier.weight(1f).padding(vertical = 4.dp),
                )
                TextButton(
                    onClick = showAscensionProgress,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        stringResource(R.string.ascension_progress_shortcut),
                        color = EmpireColors.Cyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        if (visible.size >= 4 && (nextLocked != null || era.index < EmpireEras.catalog.lastIndex)) {
            item(key = "city-next-district") {
                CityExpansionCard(
                    district = nextLocked,
                    nextEra = EmpireEras.catalog.getOrNull(era.index + 1),
                    runCapital = state.lifetimeCash,
                    eraCapital = state.eraLifetimeCash,
                    permanentRate = scaledPortfolioIncome(businessRate, readout.permanent),
                    onInspectDistrict = { inspectedLotId = it },
                    onInspectEra = { inspectedEraIndex = it },
                )
            }
        }
        if (newestDistrict != null) {
            item(key = "city-new-district-heading") {
                EmpireSectionHeader(
                    title = stringResource(
                        if (newestDistrict.level == 0) R.string.city_district_now_available else R.string.city_district_latest,
                    ),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            item(key = newestDistrict.id) {
                AscendantWorldLot(
                    vm, newestDistrict, state, readout, buyMode, newestDistrict.id, featured = true,
                    activeReinvestment = activeReinvestment,
                    openingReceipt = openingReceipt?.takeIf { it.businessId == newestDistrict.id },
                )
            }
            val manager = if (newestDistrict.level > 0 && newestDistrict.id !in state.hiredManagerIds) {
                Managers.catalog.firstOrNull { it.businessId == newestDistrict.id }
            } else null
            if (manager != null) {
                item(key = "city-new-district-manager") {
                    TextButton(
                        onClick = {
                            onOpenDistrictManager(
                                manager.businessId,
                                listState.firstVisibleItemIndex,
                                listState.firstVisibleItemScrollOffset,
                                false,
                            )
                        },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).heightIn(min = 48.dp),
                    ) {
                        Text(
                            stringResource(R.string.city_district_view_manager, manager.name, moneyV2(manager.cost)),
                            color = EmpireColors.Cyan,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
        if (cityPostcardUnlocked(state.businesses)) {
            item(key = "city-progress-postcard") {
                val meta by vm.meta.collectAsStateWithLifecycle()
                CityProgressPostcard(state, meta) { cityPostcardPreview = it }
            }
        }
        visible.drop(4).forEach { business ->
            if (business.id != newestDistrict?.id) {
                item(key = business.id) {
                    AscendantWorldLot(
                        vm, business, state, readout, buyMode, business.id,
                        openingReceipt = openingReceipt?.takeIf { it.businessId == business.id },
                    )
                }
            }
        }
        item(key = "city-ascension-advisor") { AscensionAdvisor(state, Modifier.padding(horizontal = 14.dp)) }
        item(key = "city-ascension") {
            Box(Modifier.padding(horizontal = 14.dp)) {
                PremiumAscensionCard(vm, state, onAscended = {
                    scope.launch { listState.scrollToItem(0) }
                })
            }
        }
    }
    }
    if (showSettings) SettingsDialog(vm = vm, state = state, onDismiss = { showSettings = false })
    if (!cityCovered && !showSettings && inspectedLot == null && cityPostcardPreview == null) {
        inspectedEraIndex?.let { EmpireEras.catalog.getOrNull(it) }?.let { inspectedEra ->
            CityEraPreviewDialog(
                era = inspectedEra,
                runCapital = state.lifetimeCash,
                eraCapital = state.eraLifetimeCash,
                permanentRate = scaledPortfolioIncome(businessRate, readout.permanent),
                onClose = { inspectedEraIndex = null },
            )
        }
    }
    if (!cityCovered && !showSettings && inspectedEraIndex == null) {
        cityPostcardPreview?.let { payload ->
            EmpirePostcardPreview(payload) { cityPostcardPreview = null }
        }
    }
    if (!cityCovered && !showSettings && inspectedLot != null) {
        val meta by vm.meta.collectAsStateWithLifecycle()
        DistrictDetails(
            district = inspectedLot,
            runCapital = state.lifetimeCash,
            eraCapital = state.eraLifetimeCash,
            permanentRate = scaledPortfolioIncome(businessRate, readout.permanent),
            state = state,
            activeReinvestment = activeReinvestment,
            onBuild = { businessId, price ->
                vm.buyDistrictOpeningQuote(businessId, price).also { receipt ->
                    if (receipt != null && businessId == openingHiringGoalId) onHiringGoalHandoff(businessId)
                }
            },
            onViewManager = {
                onOpenDistrictManager(
                    inspectedLot.id, listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset, true,
                )
            },
            meta = meta,
            postcardShowing = cityPostcardPreview != null,
            onShowPostcard = { cityPostcardPreview = it },
            dismiss = { inspectedLotId = null },
        )
    }
}

@Composable
private fun AscensionRestartCard(vm: GameViewModel, quote: AscensionStandQuote, cash: Double) {
    val stand = quote.stand
    val price = quote.cost
    EmpirePanel(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        shape = RoundedCornerShape(14.dp),
        accent = EmpireColors.Cyan,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                stringResource(R.string.ascension_restart_title),
                color = EmpireColors.Cyan, fontSize = 12.sp, fontWeight = FontWeight.Black,
            )
            Text(
                stringResource(R.string.ascension_restart_detail),
                color = EmpireColors.TextSecondary, fontSize = 11.sp,
            )
            Text(
                stringResource(R.string.ascension_restart_base_income, moneyV2(quote.inGameBase)),
                color = EmpireColors.TextPrimary, fontSize = 11.sp,
            )
            if (cash >= price) {
                Button(
                    onClick = { vm.buyInvestmentQuote(stand.id, stand.level, 1, price) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmpireColors.Gold,
                        contentColor = Color(0xFF202034),
                    ),
                ) {
                    Text(
                        stringResource(R.string.ascension_reopen_stand, moneyV2(price)),
                        fontWeight = FontWeight.Bold,
                    )
                }
            } else {
                Text(
                    stringResource(R.string.ascension_restart_shortfall, moneyV2(price - cash)),
                    color = EmpireColors.TextPrimary, fontSize = 11.sp,
                )
            }
        }
    }
}

/** Show a base-income estimate only when automatic spending cannot delay this hire. */
@Composable
internal fun ManagerFundingGuidance(
    manager: Manager,
    missing: Double,
    baseRate: Double,
    autoCanCompete: Boolean,
    estimateString: Int = R.string.manager_focused_hire_eta,
    onPauseReinvestment: () -> Unit = { GameSettings.setAutoInvestEnabled(false) },
) {
    if (missing <= 0.0) return
    if (autoCanCompete) {
        Text(
            stringResource(R.string.manager_focused_saving_competition),
            color = EmpireColors.TextSecondary, fontSize = 11.sp,
            modifier = Modifier.padding(top = 6.dp),
        )
        TextButton(
            onClick = onPauseReinvestment,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text(
                stringResource(R.string.city_district_save_for_manager, manager.name),
                color = EmpireColors.Cyan, fontWeight = FontWeight.Bold,
            )
        }
    } else if (baseRate > 0.0) {
        investmentSentenceDuration(missing / baseRate)?.let { eta ->
            Text(
                stringResource(estimateString, eta),
                color = EmpireColors.TextSecondary, fontSize = 11.sp,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

/** Static status only: changing funding estimates must not flood accessibility announcements. */
@Composable
internal fun FundingReinvestmentResume(onResume: () -> Unit) {
    Text(
        stringResource(R.string.managers_auto_paused_saving),
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = EmpireColors.TextSecondary, fontSize = 11.sp,
    )
    TextButton(
        onClick = onResume,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        Text(
            stringResource(R.string.investment_resume_reinvestment),
            color = EmpireColors.Cyan, fontWeight = FontWeight.Bold,
        )
    }
}

/** Opening the preview costs nothing; only its separately priced build action can buy. */
@Composable
private fun DistrictDetails(
    district: Business,
    runCapital: Double,
    eraCapital: Double,
    permanentRate: Double,
    state: GameState,
    activeReinvestment: ManagerReinvestmentPlan?,
    onBuild: (Int, Double) -> DistrictConstructionResult?,
    onViewManager: () -> Unit,
    meta: PlayerMeta,
    postcardShowing: Boolean,
    onShowPostcard: (EmpireSharePayload) -> Unit,
    dismiss: () -> Unit,
) {
    val context = LocalContext.current
    val haptic = rememberHapticPlayer()
    // The price belongs only to a successful action within this open panel.
    // Reopening the district to inspect it never replays the receipt.
    var completedPurchase by remember(district.id) { mutableStateOf<DistrictConstructionResult?>(null) }
    var pausedHere by remember(district.id) { mutableStateOf(false) }
    val pauseReinvestment: () -> Unit = {
        if (GameSettings.state.value.autoInvestEnabled) {
            GameSettings.setAutoInvestEnabled(false)
            pausedHere = true
        }
    }
    val price = BulkPurchase.cost(district, 1)
    val canShowBuild = district.level == 0 && price.isFinite() && price > 0.0
    val threshold = ContentUnlocks.thresholdForBusiness(district.id)
    val unlocked = ContentUnlocks.isBusinessVisible(district.id, eraCapital)
    val manager = remember(district.id) { Managers.catalog.firstOrNull { it.businessId == district.id } }
    val managed = district.id in state.hiredManagerIds
    val progress = cityExpansionProgress(threshold, runCapital, eraCapital, permanentRate)
    val detailsScroll = rememberScrollState()
    // Keep the receipt and scroll position when the postcard temporarily replaces this dialog.
    if (postcardShowing) return
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(businessName(district), color = EmpireColors.GoldBright) },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(detailsScroll),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (district.level > 0) {
                    DistrictPortraitScene(
                        district, EmpireEras.current(eraCapital).index, managed, newlyBuilt = completedPurchase != null,
                    )
                    completedPurchase?.let { receipt ->
                        Column(
                            modifier = Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(EmpireColors.Success.copy(alpha = .14f))
                                .semantics { liveRegion = LiveRegionMode.Polite }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                stringResource(R.string.city_district_receipt_paid, moneyV2(receipt.paid)),
                                color = EmpireColors.Success, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                            )
                            if (receipt.addedInGamePerSecond > 0.0) {
                                Text(
                                    stringResource(R.string.investment_base_gain, moneyV2(receipt.addedInGamePerSecond)),
                                    color = EmpireColors.TextPrimary, fontSize = 12.sp,
                                )
                            }
                            if (receipt.addedOfflinePerSecond > 0.0) {
                                Text(
                                    stringResource(
                                        R.string.city_opening_portfolio_offline_gain, moneyV2(receipt.addedOfflinePerSecond),
                                    ),
                                    color = EmpireColors.TextPrimary, fontSize = 12.sp,
                                )
                            }
                        }
                    }
                    Text(
                        stringResource(R.string.city_lot_details_level, district.level),
                        color = EmpireColors.TextSecondary, fontSize = 12.sp,
                    )
                    val districtRate = scaledPortfolioIncome(state.businessIncome(district), state.permanentIncomeMultiplier)
                    Text(
                        stringResource(R.string.city_district_opened_income, moneyV2(districtRate)),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = EmpireColors.Success, fontWeight = FontWeight.Bold,
                    )
                    if (completedPurchase != null && cityPostcardUnlocked(state.businesses)) {
                        val postcard = rememberEmpireSharePayload(
                            state, meta, personalize = true, featuredBusinessId = district.id,
                        )
                        TextButton(
                            onClick = { onShowPostcard(postcard) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Text(
                                stringResource(R.string.share_city_postcard_preview_action),
                                color = EmpireColors.Cyan, fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    if (manager != null) {
                        val multiplier = state.permanentIncomeMultiplier
                        val offlineMinute = remember(district, manager, multiplier) {
                            OfflineProgress.managerCashPerMinute(district, manager, multiplier)
                        }
                        Text(
                            if (managed) stringResource(R.string.manager_offline_base, moneyV2(offlineMinute))
                            else stringResource(R.string.manager_offline_after_hire, moneyV2(offlineMinute)),
                            color = if (managed) EmpireColors.Success else EmpireColors.TextSecondary,
                            fontSize = 12.sp,
                        )
                        if (!managed) {
                            val additionalInGame = remember(
                                manager, state.businesses, state.hiredManagerIds, multiplier, permanentRate,
                            ) { managerInGameBaseGain(state, manager, permanentRate) }
                            if (additionalInGame > 0.0) {
                                Text(
                                    stringResource(R.string.city_opened_manager_live_gain, moneyV2(additionalInGame)),
                                    color = EmpireColors.Cyan, fontSize = 12.sp,
                                )
                            }
                            val missing = (manager.cost - state.cash).coerceAtLeast(0.0)
                            Text(
                                if (missing > 0.0) {
                                    stringResource(R.string.city_opened_manager_remaining, manager.name, moneyV2(missing))
                                } else {
                                    stringResource(R.string.city_opened_manager_funded, manager.name)
                                },
                                color = if (missing > 0.0) EmpireColors.TextPrimary else EmpireColors.Success,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                            )
                            ManagerFundingGuidance(
                                manager = manager,
                                missing = missing,
                                baseRate = permanentRate,
                                autoCanCompete = activeReinvestment?.competesWith(manager.cost) == true,
                                estimateString = R.string.city_opened_manager_eta,
                                onPauseReinvestment = pauseReinvestment,
                            )
                        }
                    }
                    DistrictMilestoneOutlook(district, state)
                } else if (progress != null) {
                    CityExpansionMilestone(
                        title = stringResource(R.string.city_district_unlock_heading, moneyV2(threshold)),
                        progress = progress,
                        accent = EmpireColors.GoldBright,
                    )
                    Text(stringResource(R.string.city_district_unlock_not_a_purchase))
                    progress.previousBest?.let {
                        Text(stringResource(R.string.city_expansion_previous_best, moneyV2(it)))
                    }
                    Text(
                        stringResource(R.string.city_next_district_opening_cost, moneyV2(price)),
                        color = EmpireColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                    if (permanentRate <= 0.0) {
                        Text(stringResource(R.string.city_district_start_producing))
                    }
                } else if (unlocked) {
                    Text(
                        stringResource(R.string.city_district_now_available),
                        color = EmpireColors.Success,
                        fontWeight = FontWeight.Bold,
                    )
                    if (district.level == 0) {
                        Text(stringResource(R.string.city_district_ready_price, moneyV2(price)))
                        val shortfall = price - state.cash
                        if (shortfall > 0.0) {
                            Text(stringResource(R.string.city_district_ready_shortfall, moneyV2(shortfall)))
                        }
                    }
                    Text(stringResource(R.string.city_district_preview_no_purchase))
                }
                if (district.level == 0) {
                    DistrictGrowthPreview(district, 1)
                    DistrictOpeningForecast(
                        district = district,
                        state = state,
                        price = price,
                        showWalletShortfall = unlocked,
                        activeReinvestment = activeReinvestment,
                        onPauseReinvestment = pauseReinvestment,
                    )
                }
                // Keep the reversal available even when funds arrive or the lot opens.
                // Closing this preview never changes the player's choice.
                if (pausedHere && activeReinvestment == null) {
                    FundingReinvestmentResume {
                        pausedHere = false
                        GameSettings.setAutoInvestEnabled(true)
                    }
                }
            }
        },
        confirmButton = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                if (unlocked && canShowBuild) {
                    EmpireGoldButton(
                        text = stringResource(R.string.city_district_build_price_action, moneyV2(price)),
                        onClick = {
                            val receipt = onBuild(district.id, price)
                            if (receipt != null) {
                                completedPurchase = receipt
                                haptic(HapticFeedbackType.TextHandleMove)
                            } else {
                                Toast.makeText(context, R.string.investment_quote_changed, Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        enabled = state.cash >= price,
                        maxTextLines = 2,
                    )
                }
                if (district.level > 0 && manager != null) {
                    TextButton(
                        onClick = onViewManager,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Text(
                            if (managed) stringResource(R.string.city_district_manage_action, manager.name)
                            else stringResource(R.string.city_district_view_manager, manager.name, moneyV2(manager.cost)),
                            color = EmpireColors.Cyan, fontWeight = FontWeight.Bold,
                        )
                    }
                }
                TextButton(onClick = dismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.city_district_back_to_city))
                }
            }
        },
        containerColor = Color(0xFF14243A),
        textContentColor = EmpireColors.TextSecondary,
    )
}

/** Show a concrete next milestone without spending or enabling auto-invest. */
@Composable
private fun DistrictMilestoneOutlook(district: Business, state: GameState) {
    val target = district.nextMilestone ?: return
    if (target <= district.level) return
    var expanded by remember(district.id) { mutableStateOf(false) }
    TextButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(
            stringResource(
                if (expanded) R.string.city_milestone_close_outlook else R.string.city_milestone_open_outlook,
                target,
            ),
            color = EmpireColors.Cyan, fontWeight = FontWeight.Bold,
        )
    }
    if (!expanded) return
    val price = remember(district, target) { BulkPurchase.cost(district, target - district.level) }
    val gains = remember(
        district, target, state.businesses, state.hiredManagerIds, state.upgradeRanks,
        state.prestigePoints, state.transcendenceMultiplier,
    ) { projectedInvestmentIncome(state, district, target) }
    val factor = remember(district.level, target) {
        (GameEconomy.milestoneMultiplier(target) / GameEconomy.milestoneMultiplier(district.level)).toLong()
    }
    Column(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(EmpireColors.Void.copy(alpha = .64f))
            .padding(9.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            stringResource(R.string.city_level_transition, district.level, target),
            color = EmpireColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold,
        )
        if (factor > 1L) {
            Text(
                stringResource(R.string.investment_milestone_factor, factor),
                color = EmpireColors.GoldBright, fontSize = 12.sp,
            )
        }
        if (price.isFinite() && price > 0.0) {
            Text(
                stringResource(R.string.city_milestone_reach_price, moneyV2(price)),
                color = EmpireColors.TextPrimary, fontSize = 12.sp,
            )
        }
        if (gains.inGame > 0.0) {
            Text(
                stringResource(R.string.investment_base_gain, moneyV2(gains.inGame)),
                color = EmpireColors.Cyan, fontSize = 12.sp,
            )
        }
        DistrictGrowthPreview(district, target)
    }
}

/** The same level-one forecast appears in the map preview and on the real lot. */
@Composable
private fun DistrictOpeningForecast(
    district: Business,
    state: GameState,
    price: Double,
    showWalletShortfall: Boolean,
    modifier: Modifier = Modifier,
    showOpeningReturn: Boolean = true,
    activeReinvestment: ManagerReinvestmentPlan? = null,
    onPauseReinvestment: () -> Unit = { GameSettings.setAutoInvestEnabled(false) },
) {
    if (district.level != 0 || !price.isFinite() || price <= 0.0) return
    val manager = remember(district.id, state.hiredManagerIds) {
        Managers.catalog.firstOrNull { it.businessId == district.id && it.businessId !in state.hiredManagerIds }
    }
    val (gains, managedMinute, rates) = remember(
        district, manager, showOpeningReturn, state.businesses, state.hiredManagerIds, state.upgradeRanks,
        state.prestigePoints, state.transcendenceMultiplier,
    ) {
        val opened = portfolioWithBusinessLevel(state, district.id, 1)
        val before = baseInvestmentInGameRate(state)
        val after = baseInvestmentInGameRate(opened)
        val forecast = if (showOpeningReturn) InvestmentIncomeGain(
            before,
            EconomyMath.finite(after - before),
            EconomyMath.finite(opened.automatedBaseIncomePerSecond - state.automatedBaseIncomePerSecond),
        ) else null
        val managed = if (manager == null) 0.0 else {
            OfflineProgress.managerCashPerMinute(
                district.copy(level = 1), manager, opened.permanentIncomeMultiplier,
            )
        }
        Triple(forecast, managed, before to after)
    }
    val afterOpeningCanCompete = remember(district, manager, activeReinvestment) {
        if (manager == null || activeReinvestment == null) false
        else ManagerReinvestmentPlan.create(
            activeReinvestment.businesses.map { if (it.id == district.id) it.copy(level = 1) else it },
            activeReinvestment.hiredIds,
        ).competesWith(manager.cost)
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (gains != null && gains.inGame > 0.0) {
            Text(
                stringResource(R.string.investment_base_gain, moneyV2(gains.inGame)),
                color = EmpireColors.Cyan, fontSize = 11.sp,
            )
            investmentPaybackDuration(price / gains.inGame)?.let { time ->
                Text(
                    stringResource(R.string.city_opening_payback_only, time),
                    color = EmpireColors.TextSecondary, fontSize = 11.sp,
                )
            }
        }
        if (gains != null && gains.offline > 0.0) {
            Text(
                stringResource(
                    R.string.city_opening_portfolio_offline_gain,
                    moneyV2(OfflineProgress.cashAtRate(gains.offline, 1.0)),
                ),
                color = EmpireColors.Success, fontSize = 11.sp,
            )
        }
        // Opening can improve the existing portfolio before this specific lot
        // has a manager. Show both facts, rather than substituting one for the other.
        if (manager != null) {
            Text(
                stringResource(R.string.city_opening_manager_for_offline, moneyV2(manager.cost)),
                color = EmpireColors.TextSecondary, fontSize = 11.sp,
            )
            if (managedMinute > 0.0) {
                val total = EconomyMath.safeAdd(price, manager.cost)
                Text(
                    stringResource(R.string.city_opening_automation_plan, moneyV2(total), moneyV2(managedMinute)),
                    color = EmpireColors.TextSecondary, fontSize = 11.sp,
                )
                val buildReady = state.cash >= price
                val cashAfterOpening = (state.cash - price).coerceAtLeast(0.0)
                val missingToHire = (manager.cost - cashAfterOpening).coerceAtLeast(0.0)
                if (showWalletShortfall && (!buildReady || missingToHire > 0.0)) {
                    val stageCopy = if (buildReady) {
                        stringResource(
                            R.string.city_opening_wallet_after_build, moneyV2(cashAfterOpening),
                            moneyV2(missingToHire), manager.name,
                        )
                    } else {
                        stringResource(
                            R.string.city_opening_wallet_before_build, moneyV2(price - state.cash),
                            manager.name, moneyV2(manager.cost),
                        )
                    }
                    Text(stageCopy, color = EmpireColors.TextSecondary, fontSize = 11.sp)
                    val beforeOpeningCanCompete = !buildReady && activeReinvestment?.competesWith(price) == true
                    if (beforeOpeningCanCompete || afterOpeningCanCompete) {
                        Text(
                            stringResource(R.string.city_opening_automation_budget_pressure),
                            color = EmpireColors.TextSecondary, fontSize = 11.sp,
                        )
                        TextButton(
                            onClick = onPauseReinvestment,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Text(
                                stringResource(R.string.investment_pause_reinvestment),
                                color = EmpireColors.Cyan, fontWeight = FontWeight.Bold,
                            )
                        }
                    } else {
                        val wait = districtAutomationWait(state.cash, price, manager.cost, rates.first, rates.second)
                        wait?.let { investmentSentenceDuration(it) }?.let { time ->
                            Text(
                                stringResource(R.string.city_opening_automation_eta, time),
                                color = EmpireColors.Cyan, fontSize = 11.sp,
                            )
                        }
                    }
                } else if (showWalletShortfall) {
                    Text(
                        stringResource(R.string.city_opening_automation_funded),
                        color = EmpireColors.Success, fontSize = 11.sp,
                    )
                }
            }
        } else if (gains != null && gains.offline <= 0.0) {
            Text(
                stringResource(R.string.investment_no_offline_gain),
                color = EmpireColors.TextSecondary, fontSize = 11.sp,
            )
        }
    }
}

/** Show upcoming construction and skyline changes after the map's first four slots. */
@Composable
private fun CityExpansionCard(
    district: Business?,
    nextEra: EmpireEra?,
    runCapital: Double,
    eraCapital: Double,
    permanentRate: Double,
    onInspectDistrict: (Int) -> Unit,
    onInspectEra: (Int) -> Unit,
) {
    val districtProgress = district?.let {
        cityExpansionProgress(ContentUnlocks.thresholdForBusiness(it.id), runCapital, eraCapital, permanentRate)
    }
    val eraProgress = nextEra?.let {
        cityExpansionProgress(it.requiredLifetimeCash, runCapital, eraCapital, permanentRate)
    }
    if (districtProgress == null && eraProgress == null) return
    EmpirePanel(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp),
        shape = RoundedCornerShape(14.dp),
        accent = EmpireColors.Cyan,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (district != null && districtProgress != null) {
                CityExpansionMilestone(
                    title = stringResource(R.string.city_next_district, businessName(district)),
                    progress = districtProgress,
                    accent = EmpireColors.Cyan,
                )
                Text(
                    stringResource(R.string.city_next_district_opening_cost, moneyV2(district.nextCost)),
                    color = EmpireColors.TextSecondary, fontSize = 11.sp,
                )
                TextButton(
                    onClick = { onInspectDistrict(district.id) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(
                        stringResource(R.string.city_read_expansion_plot, businessName(district)),
                        color = EmpireColors.Cyan, fontWeight = FontWeight.Bold,
                    )
                }
            }
            if (nextEra != null && eraProgress != null) {
                CityExpansionMilestone(
                    title = stringResource(R.string.city_next_expansion_era, eraName(nextEra)),
                    progress = eraProgress,
                    accent = EmpireColors.Violet,
                    remainingText = stringResource(
                        R.string.city_next_era_remaining, moneyV2(eraProgress.remainingThisRun),
                    ),
                )
                TextButton(
                    onClick = { onInspectEra(nextEra.index) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(
                        stringResource(R.string.city_read_next_era),
                        color = EmpireColors.Violet, fontWeight = FontWeight.Bold,
                    )
                }
            }
            (districtProgress?.previousBest ?: eraProgress?.previousBest)?.let { preserved ->
                Text(
                    stringResource(R.string.city_expansion_previous_best, moneyV2(preserved)),
                    color = EmpireColors.TextSecondary, fontSize = 11.sp,
                )
            }
            if (permanentRate <= 0.0) {
                Text(
                    stringResource(R.string.city_expansion_no_income),
                    color = EmpireColors.TextSecondary, fontSize = 11.sp,
                )
            }
        }
    }
}

@Composable
private fun CityEraPreviewDialog(
    era: EmpireEra,
    runCapital: Double,
    eraCapital: Double,
    permanentRate: Double,
    onClose: () -> Unit,
) {
    val previousEra = EmpireEras.catalog.getOrNull(era.index - 1)
    var showPrevious by rememberSaveable(era.index) { mutableStateOf(false) }
    val displayedEra = if (showPrevious) previousEra ?: era else era
    val art = remember(displayedEra.index) { shareEraArt(displayedEra.index) }
    val title = eraName(era)
    val progress = cityExpansionProgress(era.requiredLifetimeCash, runCapital, eraCapital, permanentRate)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title, color = EmpireColors.GoldBright) },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 350.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (previousEra != null) {
                    Row(
                        Modifier.fillMaxWidth().selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        EraPreviewChoice(
                            label = stringResource(R.string.city_era_preview_before),
                            selected = showPrevious,
                            modifier = Modifier.weight(1f),
                            onSelect = { showPrevious = true },
                        )
                        EraPreviewChoice(
                            label = stringResource(R.string.city_era_preview_after),
                            selected = !showPrevious,
                            modifier = Modifier.weight(1f),
                            onSelect = { showPrevious = false },
                        )
                    }
                }
                val displayedName = eraName(displayedEra)
                val description = stringResource(
                    if (showPrevious) R.string.city_era_previous_skyline_preview else R.string.city_era_skyline_preview,
                    displayedName,
                )
                val skylineAccent = if (displayedEra.index < 4) EmpireColors.Gold else EmpireColors.Violet
                Box(
                    Modifier.fillMaxWidth().height(132.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFF14233E), Color(0xFF2C2450))))
                        .border(1.dp, skylineAccent.copy(alpha = .46f), RoundedCornerShape(14.dp))
                        .semantics { contentDescription = description },
                ) {
                    Image(
                        painterResource(art.near), contentDescription = null,
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(90.dp),
                        contentScale = ContentScale.Crop,
                    )
                    Image(
                        painterResource(art.landmark), contentDescription = null,
                        modifier = Modifier.align(Alignment.Center).size(116.dp),
                    )
                }
                Text(displayedName, color = EmpireColors.GoldBright, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(eraSubtitle(displayedEra), color = EmpireColors.TextPrimary, fontSize = 13.sp)
                Text(
                    stringResource(R.string.city_era_preview_goal, moneyV2(era.requiredLifetimeCash)),
                    color = EmpireColors.TextSecondary, fontSize = 12.sp,
                )
                if (progress != null) {
                    CityExpansionMilestone(
                        title = stringResource(R.string.city_next_expansion_era, title),
                        progress = progress,
                        accent = EmpireColors.Violet,
                        remainingText = stringResource(
                            R.string.city_next_era_remaining, moneyV2(progress.remainingThisRun),
                        ),
                    )
                } else {
                    Text(stringResource(R.string.city_era_already_reached), color = EmpireColors.Success)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onClose, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.city_district_back_to_city))
            }
        },
        containerColor = Color(0xFF14243A),
        textContentColor = EmpireColors.TextSecondary,
    )
}

@Composable
private fun EraPreviewChoice(
    label: String,
    selected: Boolean,
    modifier: Modifier,
    onSelect: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (selected) EmpireColors.Violet.copy(alpha = .21f) else Color.Transparent)
            .border(1.dp, if (selected) EmpireColors.Violet else EmpireColors.TextSecondary.copy(alpha = .30f), shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) EmpireColors.TextPrimary else EmpireColors.TextSecondary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}

@Composable
private fun CityExpansionMilestone(
    title: String,
    progress: CityExpansionProgress,
    accent: Color,
    remainingText: String? = null,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, color = EmpireColors.GoldBright, fontSize = 13.sp, fontWeight = FontWeight.Black)
        Text(
            remainingText ?: stringResource(R.string.city_next_district_remaining, moneyV2(progress.remainingThisRun)),
            color = EmpireColors.TextSecondary, fontSize = 11.sp,
        )
        EmpireProgressBar(
            progress = progress.fractionThisRun,
            accessibilityLabel = title,
            modifier = Modifier.fillMaxWidth(),
            color = accent, trackColor = EmpireColors.TrackEmpty, height = 5.dp,
        )
        progress.secondsAtPermanentRate?.let { seconds ->
            investmentDuration(seconds)?.let { duration ->
                Text(
                    stringResource(R.string.city_expansion_base_eta, duration),
                    color = EmpireColors.TextSecondary, fontSize = 11.sp,
                )
            }
        }
    }
}

/** Show a structural hold only when every producing manager lacks an automatic next level. */
@Composable
private fun CityManualReinvestmentGate(state: GameState, business: Business, onOpenManager: () -> Unit) {
    val target = business.level + 1
    val cost = business.nextCost
    val missing = (cost - state.cash).coerceAtLeast(0.0)
    val permanentMultiplier = state.permanentIncomeMultiplier
    val gain = remember(state.businesses, state.hiredManagerIds, permanentMultiplier, business.id) {
        projectedInvestmentIncome(state, business, target)
    }
    val accent = if (missing > 0.0) EmpireColors.Cyan else EmpireColors.GoldBright
    EmpirePanel(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(bottom = 8.dp),
        shape = RoundedCornerShape(14.dp),
        accent = accent,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                stringResource(R.string.city_manual_milestone_title),
                color = accent, fontSize = 11.sp, fontWeight = FontWeight.Black,
            )
            Text(
                stringResource(R.string.manager_milestone_pending, businessName(business), target, moneyV2(cost)),
                color = EmpireColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            )
            Text(
                stringResource(R.string.city_manual_milestone_explanation),
                color = EmpireColors.TextSecondary, fontSize = 11.sp,
            )
            if (missing > 0.0) {
                Text(
                    stringResource(R.string.manager_milestone_shortfall, moneyV2(missing)),
                    color = EmpireColors.TextSecondary, fontSize = 11.sp,
                )
            }
            if (gain.offline > 0.0) {
                Text(
                    stringResource(R.string.city_manual_milestone_offline, moneyV2(EconomyMath.finite(gain.offline * 60.0))),
                    color = EmpireColors.Success, fontSize = 11.sp,
                )
            }
            TextButton(
                onClick = onOpenManager,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.city_manual_milestone_review), color = accent, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** A separate action: this never purchases a business level. */
@Composable
private fun FirstExpansionHiringCard(
    business: Business,
    manager: Manager,
    state: GameState,
    autoReinvests: Boolean,
    autoCanCompete: Boolean,
    onHire: () -> Boolean,
    onBuyFasterQuote: (FirstManagerInvestment) -> Boolean,
    onViewManager: () -> Unit,
) {
    val context = LocalContext.current
    val haptic = rememberHapticPlayer()
    val cash = state.cash
    val permanentMultiplier = state.permanentIncomeMultiplier
    val estimate = remember(business, manager, permanentMultiplier) {
        OfflineProgress.managerCashPerMinute(business, manager, permanentMultiplier)
    }
    val missing = (manager.cost - cash).coerceAtLeast(0.0)
    val canHire = missing == 0.0
    val baseRate = remember(state.businesses, state.hiredManagerIds, permanentMultiplier) {
        baseInvestmentInGameRate(state)
    }
    val savingEta = if (!canHire && !autoCanCompete && baseRate > 0.0) {
        investmentSentenceDuration(missing / baseRate)
    } else null
    val (faster, nearMilestone) = if (!canHire && !autoReinvests) {
        val candidates = remember(state.businesses, state.hiredManagerIds, permanentMultiplier) {
            noahInvestmentOptions(state, baseRate)
        }
        val immediate = chooseNoahInvestment(candidates, cash, manager.cost, baseRate)
        val waiting = nearNoahMilestone(candidates, cash, manager.cost, baseRate, immediate)
        immediate.takeIf { waiting == null } to waiting
    } else null to null
    val accent = if (canHire) EmpireColors.GoldBright else EmpireColors.Cyan
    EmpirePanel(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
        shape = RoundedCornerShape(14.dp),
        accent = accent,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                stringResource(R.string.first_expansion_noah_goal),
                color = accent, fontSize = 11.sp, fontWeight = FontWeight.Black,
            )
            Text(
                if (canHire) stringResource(R.string.manager_ready_status)
                else stringResource(R.string.first_expansion_noah_remaining, moneyV2(missing)),
                color = EmpireColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            )
            EmpireProgressBar(
                progress = (cash / manager.cost).coerceIn(0.0, 1.0).toFloat(),
                accessibilityLabel = stringResource(R.string.city_hiring_progress_a11y, manager.name),
                modifier = Modifier.fillMaxWidth(),
                color = accent, trackColor = EmpireColors.TrackEmpty, height = 5.dp,
            )
            Text(
                stringResource(R.string.manager_offline_after_hire, moneyV2(estimate)),
                color = EmpireColors.Success, fontSize = 11.sp,
            )
            savingEta?.let { eta ->
                Text(
                    stringResource(R.string.first_expansion_noah_saving_eta, eta),
                    color = EmpireColors.TextPrimary, fontSize = 11.sp,
                )
            }
            if (canHire) {
                EmpireGoldButton(
                    text = stringResource(R.string.first_expansion_hire_noah_price, moneyV2(manager.cost)),
                    onClick = {
                        if (onHire()) {
                            haptic(HapticFeedbackType.LongPress)
                            Toast.makeText(context, R.string.first_expansion_noah_hired, Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, R.string.investment_quote_changed, Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    maxTextLines = 2,
                )
            }
            if (!canHire || !autoReinvests) {
                TextButton(
                    onClick = { GameSettings.setAutoInvestEnabled(!autoReinvests) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(
                        stringResource(
                            if (autoReinvests) R.string.first_expansion_noah_start_saving
                            else R.string.first_expansion_noah_stop_saving,
                        ),
                        color = EmpireColors.TextSecondary,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            TextButton(
                onClick = onViewManager,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(
                    stringResource(R.string.first_expansion_view_noah, moneyV2(manager.cost)),
                    color = accent, fontWeight = FontWeight.Bold,
                )
            }
            if (autoCanCompete && !canHire) {
                Text(
                    stringResource(R.string.first_expansion_noah_reinvestment),
                    color = EmpireColors.TextSecondary, fontSize = 11.sp,
                )
            } else if (!autoReinvests) {
                Text(
                    stringResource(R.string.first_expansion_noah_paused),
                    color = EmpireColors.TextSecondary, fontSize = 11.sp,
                )
            }
            nearMilestone?.let { waiting ->
                val option = waiting.option
                val budgetEta = investmentSentenceDuration(waiting.secondsToBudget)
                if (budgetEta != null) {
                    Text(
                        stringResource(
                            R.string.first_expansion_noah_wait_for_milestone,
                            moneyV2(option.cost - cash), businessName(option.business),
                            option.business.level + option.count, moneyV2(option.cost), budgetEta,
                        ),
                        color = EmpireColors.Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    )
                }
                investmentSentenceDuration(waiting.secondsToHire)?.let { eta ->
                    Text(
                        stringResource(R.string.first_expansion_noah_wait_and_buy_eta, eta),
                        color = EmpireColors.TextSecondary, fontSize = 11.sp,
                    )
                }
            }
            faster?.let { quote ->
                val option = quote.option
                investmentSentenceDuration(quote.secondsSaved)?.let { time ->
                    Text(
                        stringResource(R.string.first_expansion_noah_time_saved, time),
                        color = EmpireColors.TextSecondary, fontSize = 11.sp,
                    )
                    // Replacing a displayed offer must cancel any gesture begun on
                    // the previous one, rather than retargeting its purchase.
                    key(option.business.id, option.business.level, option.count, option.cost) {
                        // Put the priced choice above its detailed breakdown.
                        TextButton(
                            onClick = {
                                if (!onBuyFasterQuote(option)) {
                                    Toast.makeText(context, R.string.investment_quote_changed, Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Text(
                                stringResource(
                                    R.string.first_expansion_noah_optional_upgrade,
                                    businessName(option.business), option.business.level + option.count, moneyV2(option.cost),
                                ),
                                color = EmpireColors.Cyan, fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    val hireEta = firstManagerWaitAfterInvestment(option, cash, missing, baseRate)
                    val afterText = hireEta?.let { investmentSentenceDuration(it) }
                    val inGame = stringResource(R.string.investment_base_gain, moneyV2(option.baseGain))
                    val offline = if (option.offlineGain > 0.0) {
                        stringResource(R.string.investment_offline_gain, moneyV2(option.offlineGain))
                    } else {
                        stringResource(R.string.investment_no_offline_gain)
                    }
                    Text(
                        text = stringResource(R.string.first_expansion_noah_portfolio_gain, inGame, offline),
                        color = EmpireColors.Cyan, fontSize = 11.sp,
                    )
                    if (afterText != null) {
                        Text(
                            stringResource(R.string.first_expansion_noah_after_purchase_eta, afterText),
                            color = EmpireColors.TextSecondary, fontSize = 11.sp,
                        )
                    }
                }
            }
        }
    }
}

/** Show what the player earned, then lead to the real next construction quote. */
@Composable
private fun FirstManagedExpansionCard(
    shop: Business,
    workshop: Business,
    noah: Manager,
    permanentMultiplier: Double,
    eraCapital: Double,
    runCapital: Double,
    wallet: Double,
    permanentRate: Double,
    autoReinvests: Boolean,
    budgetProtected: Boolean,
    autoCanCompete: Boolean,
    onInspect: () -> Unit,
) {
    val rate = remember(shop, noah, permanentMultiplier) {
        OfflineProgress.managerCashPerMinute(shop, noah, permanentMultiplier)
    }
    val unlocked = ContentUnlocks.isBusinessVisible(workshop.id, eraCapital)
    val threshold = ContentUnlocks.thresholdForBusiness(workshop.id)
    val price = BulkPurchase.cost(workshop, 1)
    val missing = (price - EconomyMath.finite(wallet)).coerceAtLeast(0.0)
    val canBuild = unlocked && price.isFinite() && price > 0.0 && missing == 0.0
    EmpirePanel(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
        shape = RoundedCornerShape(14.dp),
        accent = EmpireColors.Success,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                canonicalBusinessRasterRes(shop.id, shop.level)?.let { sprite ->
                    Image(painterResource(sprite), contentDescription = null, modifier = Modifier.size(42.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.first_expansion_managed_title),
                        color = EmpireColors.Success, fontSize = 12.sp, fontWeight = FontWeight.Black,
                    )
                    Text(
                        stringResource(R.string.first_expansion_managed_income, moneyV2(rate)),
                        color = EmpireColors.TextPrimary, fontSize = 12.sp,
                    )
                }
            }
            if (!unlocked) {
                val progress = cityExpansionProgress(threshold, runCapital, eraCapital, permanentRate)
                if (progress != null) {
                    CityExpansionMilestone(
                        title = stringResource(R.string.city_district_unlock_heading, moneyV2(threshold)),
                        progress = progress,
                        accent = EmpireColors.Cyan,
                    )
                }
            }
            if (price.isFinite() && price > 0.0) {
                Text(
                    stringResource(
                        if (unlocked) R.string.city_district_ready_price else R.string.city_next_district_opening_cost,
                        moneyV2(price),
                    ),
                    color = EmpireColors.TextSecondary, fontSize = 11.sp,
                )
            }
            if (unlocked && price.isFinite() && price > 0.0) {
                Text(
                    if (canBuild) stringResource(R.string.city_workshop_budget_ready)
                    else stringResource(R.string.city_district_ready_shortfall, moneyV2(missing)),
                    color = if (canBuild) EmpireColors.Success else EmpireColors.TextPrimary,
                    minLines = 2,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (autoReinvests && budgetProtected) {
                    Text(
                        stringResource(R.string.city_workshop_budget_protected),
                        color = EmpireColors.TextSecondary, fontSize = 11.sp,
                    )
                }
                // Income may reach the price while the player is aiming at
                // another button below this card. Keep the two rows in place.
                val eta = if (!canBuild && !autoCanCompete && permanentRate > 0.0) {
                    investmentSentenceDuration(missing / permanentRate)
                } else null
                Text(
                    if (eta != null) stringResource(R.string.city_expansion_base_eta, eta)
                    else stringResource(R.string.city_workshop_preview_no_purchase),
                    color = EmpireColors.TextSecondary, minLines = 2, fontSize = 11.sp,
                )
            }
            TextButton(
                onClick = onInspect,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(
                    stringResource(R.string.first_expansion_inspect_next, businessName(workshop)),
                    color = EmpireColors.Cyan, fontWeight = FontWeight.Bold,
                )
            }
            if (unlocked && autoCanCompete) {
                Text(
                    stringResource(R.string.city_district_auto_spending),
                    color = EmpireColors.TextSecondary, fontSize = 11.sp,
                )
                TextButton(
                    onClick = { GameSettings.setAutoInvestEnabled(false) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(
                        stringResource(R.string.city_save_for_next_district),
                        color = EmpireColors.Cyan, fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

/** Continue the early expansion without turning a profile visit into a hire. */
@Composable
private fun IndustrialHiringGoalCard(
    district: Business,
    manager: Manager,
    state: GameState,
    permanentMultiplier: Double,
    autoReinvests: Boolean,
    autoCanCompete: Boolean,
    onHire: () -> Boolean,
    onViewManager: () -> Unit,
) {
    val workshop = district.id == 2
    val factory = district.id == 3
    val tech = district.id == 4
    val early = workshop || factory || tech
    val districtLabel = businessName(district)
    val context = LocalContext.current
    val haptic = rememberHapticPlayer()
    val offlineRate = remember(district, manager, permanentMultiplier) {
        OfflineProgress.managerCashPerMinute(district, manager, permanentMultiplier)
    }
    val missing = (manager.cost - EconomyMath.finite(state.cash)).coerceAtLeast(0.0)
    val baseRate = remember(state.businesses, state.hiredManagerIds, permanentMultiplier) {
        baseInvestmentInGameRate(state)
    }
    val eta = if (!autoCanCompete && missing > 0.0 && baseRate > 0.0) {
        investmentSentenceDuration(missing / baseRate)
    } else null
    val accent = if (missing == 0.0) EmpireColors.GoldBright else EmpireColors.Cyan
    EmpirePanel(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
        shape = RoundedCornerShape(14.dp),
        accent = accent,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                if (!early) stringResource(R.string.city_district_manager_goal, manager.name, districtLabel)
                else stringResource(
                    when {
                        tech -> R.string.city_tech_manager_goal
                        factory -> R.string.city_factory_manager_goal
                        else -> R.string.city_workshop_manager_goal
                    }, manager.name,
                ),
                color = accent, fontSize = 12.sp, fontWeight = FontWeight.Black,
            )
            Text(
                if (missing > 0.0) stringResource(R.string.manager_need_status, moneyV2(missing))
                else stringResource(R.string.manager_ready_status),
                color = EmpireColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            )
            EmpireProgressBar(
                progress = ((manager.cost - missing) / manager.cost).toFloat().coerceIn(0f, 1f),
                accessibilityLabel = stringResource(R.string.city_hiring_progress_a11y, manager.name),
                modifier = Modifier.fillMaxWidth(), color = accent, trackColor = EmpireColors.TrackEmpty, height = 5.dp,
            )
            Text(
                stringResource(R.string.manager_offline_after_hire, moneyV2(offlineRate)),
                color = EmpireColors.Success, fontSize = 11.sp,
            )
            Text(
                if (eta != null) stringResource(R.string.first_expansion_noah_saving_eta, eta)
                else stringResource(R.string.city_district_hire_explicit),
                color = EmpireColors.TextSecondary, minLines = 2, fontSize = 11.sp,
            )
            // Keep the priced button in the same slot while income makes it affordable.
            val hiredNotice = if (!early) stringResource(R.string.city_district_manager_hired, manager.name, districtLabel)
            else stringResource(
                when {
                    tech -> R.string.city_tech_hired
                    factory -> R.string.city_factory_hired
                    else -> R.string.city_workshop_hired
                },
            )
            EmpireGoldButton(
                text = stringResource(R.string.city_workshop_hire_price, manager.name, moneyV2(manager.cost)),
                enabled = missing == 0.0,
                onClick = {
                    if (onHire()) {
                        haptic(HapticFeedbackType.LongPress)
                        Toast.makeText(context, hiredNotice, Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, R.string.investment_quote_changed, Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                maxTextLines = 2,
            )
            TextButton(
                onClick = onViewManager,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(
                    stringResource(R.string.city_district_view_manager, manager.name, moneyV2(manager.cost)),
                    color = accent, fontWeight = FontWeight.Bold,
                )
            }
            if (!autoReinvests || autoCanCompete) {
                Text(
                    if (autoReinvests) stringResource(
                        when {
                            tech -> R.string.city_tech_hiring_saving_competition
                            factory -> R.string.city_factory_hiring_saving_competition
                            workshop -> R.string.city_workshop_saving_competition
                            else -> R.string.city_district_hiring_saving_competition
                        },
                    )
                    else stringResource(R.string.first_expansion_noah_paused),
                    color = EmpireColors.TextSecondary, fontSize = 11.sp,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                TextButton(
                    onClick = { GameSettings.setAutoInvestEnabled(!autoReinvests) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(
                        if (autoReinvests && !early) stringResource(R.string.city_district_save_for_manager, manager.name)
                        else stringResource(
                            when {
                                !autoReinvests -> R.string.investment_resume_reinvestment
                                tech -> R.string.city_tech_start_saving_for_nova
                                factory -> R.string.city_factory_start_saving
                                else -> R.string.city_workshop_start_saving
                            },
                        ),
                        color = accent, fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

/** Show the hired district’s payoff and the next construction in the same city slot. */
@Composable
private fun ManagedIndustrialExpansionCard(
    district: Business,
    nextLot: Business,
    manager: Manager,
    state: GameState,
    permanentRate: Double,
    autoReinvests: Boolean,
    budgetProtected: Boolean,
    autoCanCompete: Boolean,
    onInspect: () -> Unit,
) {
    val later = nextLot.id > 5
    val towardTech = nextLot.id == 4
    val towardMegacity = nextLot.id == 5
    val permanentMultiplier = state.permanentIncomeMultiplier
    val offlineRate = remember(district, manager, permanentMultiplier) {
        OfflineProgress.managerCashPerMinute(district, manager, permanentMultiplier)
    }
    val price = remember(nextLot) { BulkPurchase.cost(nextLot, 1) }
    val unlock = cityExpansionProgress(
        ContentUnlocks.thresholdForBusiness(nextLot.id), state.lifetimeCash, state.eraLifetimeCash, permanentRate,
    )
    val missing = (price - state.cash).coerceAtLeast(0.0)
    val waitingForCash = unlock == null && missing > 0.0
    val eta = if (waitingForCash && !autoCanCompete && permanentRate > 0.0) {
        investmentSentenceDuration(missing / permanentRate)
    } else null
    EmpirePanel(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
        shape = RoundedCornerShape(14.dp),
        accent = EmpireColors.Success,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                if (later) stringResource(
                    R.string.city_district_running_offline, businessName(district), moneyV2(offlineRate),
                ) else stringResource(
                    when {
                        towardMegacity -> R.string.city_tech_running_offline
                        towardTech -> R.string.city_factory_running_offline
                        else -> R.string.city_workshop_running_offline
                    },
                    moneyV2(offlineRate),
                ),
                color = EmpireColors.Success, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            )
            val title = stringResource(R.string.city_next_district, businessName(nextLot))
            if (unlock != null) CityExpansionMilestone(title, unlock, EmpireColors.Cyan)
            else Text(title, color = EmpireColors.GoldBright, fontSize = 13.sp, fontWeight = FontWeight.Black)
            Text(
                stringResource(
                    if (unlock != null) R.string.city_next_district_opening_cost else R.string.city_district_ready_price,
                    moneyV2(price),
                ),
                color = EmpireColors.TextSecondary, fontSize = 11.sp,
            )
            // The preview is free; keep its entry point next to the named price,
            // above the changing balance and savings explanation.
            TextButton(onClick = onInspect, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(
                    if (later) stringResource(R.string.first_expansion_inspect_next, businessName(nextLot))
                    else stringResource(R.string.city_after_ava_view_next),
                    color = EmpireColors.Cyan, fontWeight = FontWeight.Bold,
                )
            }
            if (unlock == null) {
                Text(
                    if (waitingForCash) stringResource(R.string.city_district_ready_shortfall, moneyV2(missing))
                    else stringResource(R.string.city_workshop_budget_ready),
                    color = if (waitingForCash) EmpireColors.TextPrimary else EmpireColors.Success,
                    minLines = 2, fontSize = 11.sp,
                )
            }
            if (unlock == null) {
                val detail = when {
                    !autoReinvests -> R.string.first_expansion_noah_paused
                    towardMegacity && budgetProtected -> R.string.city_megacity_budget_reserved
                    !autoCanCompete && !budgetProtected -> R.string.city_district_budget_not_competed
                    towardMegacity -> R.string.city_megacity_auto_spending
                    later && budgetProtected -> R.string.city_district_budget_reserved
                    later -> R.string.city_district_auto_spending
                    budgetProtected -> if (towardTech) R.string.city_tech_budget_reserved else R.string.city_factory_budget_reserved
                    else -> if (towardTech) R.string.city_tech_auto_spending else R.string.city_factory_auto_spending
                }
                Text(stringResource(detail), color = EmpireColors.TextSecondary, fontSize = 11.sp)
                Text(
                    if (eta != null) stringResource(R.string.city_factory_saving_eta, eta)
                    else stringResource(R.string.city_workshop_preview_no_purchase),
                    color = EmpireColors.TextPrimary, minLines = 2, fontSize = 11.sp,
                )
            }
            if (!autoReinvests || (unlock == null && autoCanCompete)) {
                TextButton(
                    onClick = { GameSettings.setAutoInvestEnabled(!autoReinvests) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(
                        if (autoReinvests && later) stringResource(R.string.city_save_for_next_district)
                        else stringResource(
                            when {
                                !autoReinvests -> R.string.investment_resume_reinvestment
                                towardMegacity -> R.string.city_megacity_save_action
                                towardTech -> R.string.city_tech_save_action
                                else -> R.string.city_factory_save_action
                            },
                        ),
                        color = EmpireColors.Cyan, fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun InvestmentSavingControl(autoReinvests: Boolean) {
    val haptic = rememberHapticPlayer()
    EmpirePanel(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp),
        shape = RoundedCornerShape(14.dp),
        accent = if (autoReinvests) EmpireColors.Cyan else EmpireColors.Success,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (!autoReinvests) {
                Text(
                    stringResource(R.string.managers_auto_paused_saving),
                    color = EmpireColors.TextSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            EmpireGoldButton(
                text = stringResource(
                    if (autoReinvests) R.string.investment_pause_reinvestment
                    else R.string.investment_resume_reinvestment
                ),
                onClick = {
                    GameSettings.setAutoInvestEnabled(!autoReinvests)
                    haptic(HapticFeedbackType.LongPress)
                },
                modifier = Modifier.fillMaxWidth(),
                textSize = 11,
                maxTextLines = 2,
            )
        }
    }
}

@Composable
private fun InvestmentMissionForecast(
    vm: GameViewModel,
    state: GameState,
    missionId: String,
    business: Business,
    quotedCount: Int,
    quoteAffordable: Boolean,
) {
    val meta by vm.meta.collectAsStateWithLifecycle()
    // These routes cover purchased levels and owned levels; neither has a
    // different contribution multiplier or uses price, boosts or cash growth.
    val mission = remember(missionId, state.businesses, meta.totalPurchases, meta.claimedMissionIds) {
        Progression.missions(state, meta).firstOrNull { it.id == missionId && !it.claimed }
    } ?: return
    val current = mission.progress.coerceIn(0.0, mission.target)
    val forecast = (current + quotedCount).coerceAtMost(mission.target).takeIf { quoteAffordable && quotedCount > 0 }
    val smallerCount = (mission.target - current).toInt().takeIf { it in 1 until quotedCount && business.level > 0 }
    val smallerPrice = remember(business, smallerCount) {
        smallerCount?.let { BulkPurchase.cost(business, it) }
    }
    val context = LocalContext.current
    Column(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(EmpireColors.Cyan.copy(alpha = .09f))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(missionTitle(mission), color = EmpireColors.Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Text(
            stringResource(R.string.city_investment_mission_current, current.toLong(), mission.target.toLong()),
            color = EmpireColors.TextSecondary, fontSize = 11.sp,
        )
        val detail = when {
            mission.completed -> stringResource(R.string.city_investment_mission_ready)
            forecast != null && forecast >= mission.target -> stringResource(R.string.city_investment_mission_quote_finishes)
            forecast != null -> stringResource(R.string.city_investment_mission_after_quote, forecast.toLong(), mission.target.toLong())
            else -> null
        }
        if (detail != null) Text(detail, color = EmpireColors.TextPrimary, fontSize = 11.sp)
        if (smallerCount != null && smallerPrice != null &&
            smallerPrice.isFinite() && smallerPrice > 0.0 && smallerPrice <= state.cash
        ) {
            TextButton(
                onClick = {
                    if (!vm.buyMissionCompletionQuote(missionId, business.id, business.level, smallerCount, smallerPrice)) {
                        Toast.makeText(context, R.string.investment_quote_changed, Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(
                    stringResource(
                        if (smallerCount == 1) R.string.city_investment_mission_exact_buy_one
                        else R.string.city_investment_mission_exact_buy,
                        smallerCount, moneyV2(smallerPrice),
                    ),
                    color = EmpireColors.Cyan, fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun InvestmentAlternativeCard(
    quote: InvestmentAlternative,
    primaryPaybackSeconds: Double,
    onBuy: (InvestmentAlternative) -> Unit,
) {
    val fasterPercent = ((1.0 - quote.paybackSeconds / primaryPaybackSeconds) * 100.0)
        .toInt().coerceIn(0, 99)
    val name = businessName(quote.business)
    val startLevel = quote.business.level
    val targetLevel = startLevel + quote.count
    val milestoneFactor = remember(startLevel, targetLevel) {
        (GameEconomy.milestoneMultiplier(targetLevel) / GameEconomy.milestoneMultiplier(startLevel)).toLong()
    }
    EmpirePanel(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
        shape = RoundedCornerShape(14.dp),
        accent = EmpireColors.Cyan,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                stringResource(R.string.investment_alternative_title),
                color = EmpireColors.Cyan, fontWeight = FontWeight.Black, fontSize = 11.sp,
            )
            if (milestoneFactor > 1L) {
                Text(
                    stringResource(R.string.investment_milestone_factor, milestoneFactor),
                    color = EmpireColors.GoldBright, fontWeight = FontWeight.Bold, fontSize = 11.sp,
                )
            }
            investmentPaybackDuration(quote.paybackSeconds)?.let { duration ->
                Text(
                    stringResource(R.string.investment_base_payback, duration),
                    color = EmpireColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp,
                )
            }
            Text(
                stringResource(R.string.investment_alternative_comparison, fasterPercent),
                color = EmpireColors.TextSecondary, fontSize = 11.sp,
            )
            Text(
                stringResource(R.string.investment_base_gain, moneyV2(quote.inGameGain)),
                color = EmpireColors.TextPrimary, fontSize = 11.sp,
            )
            if (quote.offlineGain > 0.0) {
                Text(
                    stringResource(R.string.investment_offline_gain, moneyV2(quote.offlineGain)),
                    color = EmpireColors.Success, fontSize = 11.sp,
                )
            }
            // The alternate quote can cross a visual tier just like the primary one.
            DistrictGrowthPreview(quote.business, targetLevel)
            TextButton(
                onClick = { onBuy(quote) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(
                    if (quote.count == 1) {
                        stringResource(R.string.investment_alternative_buy, name, moneyV2(quote.cost))
                    } else {
                        stringResource(R.string.investment_alternative_buy_pack, quote.count, name, moneyV2(quote.cost))
                    },
                    color = EmpireColors.Cyan, fontWeight = FontWeight.Bold, fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun AscendantCompactHud(
    state: GameState,
    incomeRate: Double,
    multiplier: Double,
    onOpenSettings: () -> Unit,
) {
    val settingsLabel = stringResource(R.string.hud_settings)
    Box(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(0xF20A1627), Color(0xCC0A1627))))
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.hud_capital),
                        color = EmpireColors.TextSecondary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.sp,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MetaSprite(MetaSpriteKind.CASH, 34.dp)
                        Spacer(Modifier.width(8.dp))
                        AnimatedMoneyText(
                            value = state.cash,
                            modifier = Modifier,
                        )
                    }
                }
                EmpireIconButton(
                    onClick = onOpenSettings,
                    contentDescription = settingsLabel,
                ) {
                    Text("⚙", color = EmpireColors.GoldBright, fontSize = 21.sp)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                EmpireStatChip(
                    label = "+${moneyV2(incomeRate)}/s",
                    accent = EmpireColors.Success,
                    modifier = Modifier.weight(1f),
                )
                EmpireStatChip(
                    label = "◆ ${state.gems}",
                    accent = EmpireColors.Violet,
                    modifier = Modifier.weight(1f),
                )
                EmpireStatChip(
                    label = "×${EmpireNumberFormat.decimal(multiplier, 1)}",
                    accent = EmpireColors.GoldBright,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable private fun EraChip(number: Int, name: String) {
    EmpirePanel(
        modifier = Modifier,
        shape = RoundedCornerShape(15.dp),
        accent = EmpireColors.Gold,
    ) {
        Column(Modifier.padding(horizontal = 11.dp, vertical = 7.dp)) {
            Text(stringResource(R.string.era_short, number), color = EmpireColors.Gold, fontSize = 8.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
            Text(name.uppercase(), color = EmpireColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
internal fun AscendantCityStage(
    eraIndex: Int,
    modifier: Modifier = Modifier,
    state: GameState? = null,
    clock: CityWorldClock? = null,
    heroLotCount: Int = 4,
    // Only the isolated debug QA caller sets these. Null preserves the
    // shipping city's existing clock, actors and motion accessibility policy.
    reviewWorldFrame: Int? = null,
    reviewRoleFilter: ReviewedCharacterRole? = null,
    reviewActionOverride: ReviewedCharacterAction? = null,
) {
    val context = LocalContext.current
    // Read Compose-backed policy on recomposition: Battery Saver can change while the game is open.
    val reducedMotion = MotionQuality.reducedMotion(context)
    val displayedReducedMotion = if (reviewWorldFrame == null) reducedMotion else false
    val providedClock = LocalCityClock.current
    val activeClock = clock ?: providedClock ?: rememberCityWorldClock(displayedReducedMotion, reviewWorldFrame)
    // Observe the changing frame only inside the actor layers, never in the stage root.
    val liveFrame = activeClock.worldFrame.takeIf { reviewWorldFrame == null && !displayedReducedMotion }
    val mood = rememberCityMood(state)
    val structures = remember(state?.businesses, state?.hiredManagerIds) {
        state?.businesses.orEmpty().map { business ->
            districtTier(business.level, state?.hiredManagerIds?.contains(business.id) == true)
        }
    }
    val occupiedCount = structures.count { it > 0 }
    val prosperity = (occupiedCount.toFloat() / 14f).coerceIn(0f, 1f)
    val trafficBudget = if (state == null) 5 else districtTrafficBudget(occupiedCount, structures.any { it == 3 })

    val atmosphere = eraAtmosphere(eraIndex)
    Box(
        modifier.background(
            Brush.verticalGradient(
                listOf(atmosphere.skyTop, atmosphere.skyMid, atmosphere.skyBottom)
            )
        )
    ) {
        EraVistaAAA(eraIndex, Modifier.fillMaxSize())
        EmpireSkyMotion(eraIndex, activeClock, Modifier.fillMaxSize())
        TwilightWindowLights(
            eraIndex = eraIndex,
            clock = activeClock,
            prosperity = prosperity,
            modifier = Modifier.fillMaxSize(),
        )
        AmbientLifeLayer(
            eraIndex = eraIndex,
            clock = activeClock,
            front = false,
            modifier = Modifier.fillMaxSize(),
        )
        PaintedSkylineLayer(
            eraIndex = eraIndex,
            clock = activeClock,
            modifier = Modifier.fillMaxSize(),
        )
        CityGroundLayer(eraIndex, Modifier.fillMaxSize())
        CityAvenueFinish(eraIndex, Modifier.fillMaxSize())
        BuiltDistrictLayer(eraIndex, structures, Modifier.fillMaxSize())
        ReviewedTerrainLayer(eraIndex, Modifier.fillMaxSize(), visibleLotCount = heroLotCount)
        StreetLampGlow(eraIndex, activeClock, Modifier.fillMaxSize())
        ReviewedMachineLayer(eraIndex, Modifier.fillMaxSize())
        ReviewedCharacterLayer(
            eraIndex = eraIndex,
            worldFrame = reviewWorldFrame ?: 0,
            liveFrame = liveFrame,
            reducedMotion = displayedReducedMotion,
            modifier = Modifier.fillMaxSize(),
            roleFilter = reviewRoleFilter,
            actionOverride = reviewActionOverride,
            mood = mood,
            smoothFrame = activeClock.smoothFrame.takeIf { liveFrame != null },
        )
        ReviewedWorldTraffic(
            worldFrame = reviewWorldFrame ?: 0,
            liveFrame = liveFrame,
            reducedMotion = displayedReducedMotion,
            modifier = Modifier.fillMaxSize(),
            smoothFrame = activeClock.smoothFrame.takeIf { liveFrame != null },
            eraIndex = eraIndex,
            actorBudget = trafficBudget,
        )
        AmbientLifeLayer(
            eraIndex = eraIndex,
            clock = activeClock,
            front = true,
            modifier = Modifier.fillMaxSize(),
        )
        StreetEmberDrift(
            eraIndex = eraIndex,
            clock = activeClock,
            modifier = Modifier.fillMaxSize(),
        )
        EmpireStageGrade(
            eraIndex = eraIndex,
            modifier = Modifier.fillMaxSize(),
            prosperity = prosperity,
        )
    }
}

private fun heroLotOffset(
    slot: SceneSlot,
    stageWidth: Dp,
    stageHeight: Dp,
): DpOffset {
    val lotWidth = 88.dp
    val x = (stageWidth * slot.x - lotWidth / 2)
        .coerceIn(6.dp, (stageWidth - lotWidth - 6.dp).coerceAtLeast(6.dp))
    val y = (stageHeight * slot.y - 74.dp)
        .coerceIn(74.dp, (stageHeight - 190.dp).coerceAtLeast(74.dp))
    return DpOffset(x, y)
}

// Short paybacks are common in the opening city. Distinguish a 15-second
// upgrade from a 31-second one without changing the general saving-time copy.
@Composable
private fun investmentPaybackDuration(seconds: Double): String? =
    if (seconds.isFinite() && seconds > 0.0 && seconds < 60.0) {
        stringResource(R.string.investment_payback_seconds, kotlin.math.ceil(seconds).toInt())
    } else {
        investmentDuration(seconds)
    }

/** Compact units for sentences that already say the amount is approximate. */
@Composable
internal fun investmentSentenceDuration(seconds: Double): String? = when {
    !seconds.isFinite() || seconds <= 0.0 || seconds > 7 * 86400.0 -> null
    seconds < 60.0 -> stringResource(R.string.investment_payback_seconds, kotlin.math.ceil(seconds).toInt())
    seconds <= 3600.0 -> stringResource(R.string.investment_duration_minutes, kotlin.math.ceil(seconds / 60.0).toInt())
    seconds <= 86400.0 -> stringResource(R.string.investment_duration_hours, kotlin.math.ceil(seconds / 3600.0).toInt())
    else -> {
        val days = kotlin.math.ceil(seconds / 86400.0).toInt()
        pluralStringResource(R.plurals.investment_duration_days, days, days)
    }
}

@Composable
internal fun investmentDuration(seconds: Double): String? = when {
    !seconds.isFinite() || seconds <= 0.0 || seconds > 7 * 86400.0 -> null
    seconds < 60.0 -> stringResource(R.string.lt_one_min)
    seconds <= 3600.0 -> stringResource(R.string.eta_min, kotlin.math.ceil(seconds / 60.0).toLong())
    seconds <= 86400.0 -> stringResource(R.string.eta_hr, kotlin.math.ceil(seconds / 3600.0).toLong())
    else -> stringResource(R.string.eta_days, kotlin.math.ceil(seconds / 86400.0).toLong())
}

@Composable
private fun cityPurchaseLabel(count: Int, cost: Double): String? =
    if (count > 0) pluralStringResource(R.plurals.city_buy_levels_a11y, count, count, moneyV2(cost)) else null

private fun districtPurchaseQuote(business: Business, cash: Double, mode: BuyMode): BulkQuote {
    val quote = BulkPurchase.quote(business, cash, mode)
    val count = quote.count.coerceAtMost((Int.MAX_VALUE - business.level).coerceAtLeast(0))
    return if (count == quote.count) quote else BulkQuote(count, BulkPurchase.cost(business, count))
}

@Composable
private fun CachedHeroLotLighting(
    active: Boolean,
    glow: Color,
    clock: CityWorldClock?,
    motionReduced: Boolean,
) {
    Box(Modifier.fillMaxSize().drawWithCache {
        val w = size.width
        val h = size.height
        val groundGlow = Brush.radialGradient(
            colors = listOf(glow, Color.Transparent),
            center = Offset(w * .5f, h * .62f),
            radius = (w * .56f).coerceAtLeast(.01f),
        )
        onDrawBehind {
            drawOval(
                color = Color.Black.copy(alpha = if (active) .40f else .26f),
                topLeft = Offset(w * .12f, h * .82f),
                size = Size(w * .76f, h * .15f),
            )
            val pulse = if (motionReduced || clock == null) 1f
                else .78f + .22f * (0.5f + 0.5f * sin(clock.smoothFrame.value * .035f))
            drawOval(
                brush = groundGlow,
                topLeft = Offset(w * .02f, h * .20f),
                size = Size(w * .96f, h * .76f),
                alpha = pulse,
            )
        }
    })
}

@Composable
private fun AscendantHeroLot(
    vm: GameViewModel,
    business: Business,
    state: GameState,
    mode: BuyMode,
    onInspect: () -> Unit,
    modifier: Modifier,
    openingReceipt: DistrictOpeningReceipt?,
) {
    val context = LocalContext.current
    val unlocked = business.level > 0
    // An empty tile is a map landmark, not a bulk purchase control.
    val quote = if (unlocked) districtPurchaseQuote(business, state.cash, mode)
        else BulkQuote(1, BulkPurchase.cost(business, 1))
    val affordable = quote.valid && quote.totalCost > 0.0 && state.cash >= quote.totalCost
    val inspectLabel = if (!unlocked) {
        stringResource(R.string.city_map_inspect_lot, businessName(business))
    } else null
    val builtInspectLabel = if (unlocked) {
        stringResource(R.string.city_map_inspect_built, businessName(business))
    } else null
    val buyLabel = cityPurchaseLabel(quote.count, quote.totalCost)
    val active = unlocked || affordable
    val accent = if (openingReceipt != null) EmpireColors.Success else if (affordable) EmpireColors.Gold else if (unlocked) EmpireColors.Cyan else EmpireColors.TextSecondary
    val clock = LocalCityClock.current
    val motionReduced = MotionQuality.reducedMotion(LocalContext.current)
    val haptic = rememberHapticPlayer()
    EmpirePanel(
        modifier = modifier
            .width(88.dp)
            .then(
                if (inspectLabel != null) Modifier
                    .semantics { contentDescription = inspectLabel }
                    .clickable(onClickLabel = inspectLabel, role = Role.Button, onClick = onInspect)
                else Modifier,
            ),
        shape = RoundedCornerShape(16.dp),
        accent = accent,
        strong = true,
        translucent = active,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.size(48.dp).then(
                    if (builtInspectLabel != null) Modifier
                        .semantics { contentDescription = builtInspectLabel }
                        .clickable(onClickLabel = builtInspectLabel, role = Role.Button, onClick = onInspect)
                    else Modifier,
                ),
                contentAlignment = Alignment.Center,
            ) {
                CachedHeroLotLighting(
                    active = active,
                    glow = when {
                        openingReceipt != null -> EmpireColors.Success.copy(alpha = .46f)
                        affordable -> EmpireColors.GoldBright.copy(alpha = .30f)
                        unlocked -> EmpireColors.Cyan.copy(alpha = .18f)
                        else -> EmpireColors.TextSecondary.copy(alpha = .14f)
                    },
                    clock = clock,
                    motionReduced = motionReduced,
                )
                if (unlocked) {
                    WorldBusinessVisual(business.id, business.level, 46.dp)
                } else {
                    DistrictFoundation(Modifier.size(if (affordable) 46.dp else 42.dp))
                }
                if (business.id in state.hiredManagerIds) {
                    val managerName = Managers.catalog.firstOrNull { it.businessId == business.id }?.name.orEmpty()
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(top = 0.dp, start = 0.dp)
                            .background(EmpireColors.Void.copy(alpha = .92f), RoundedCornerShape(50))
                            .border(1.dp, EmpireColors.Gold.copy(alpha = .68f), RoundedCornerShape(50))
                            .padding(start = 1.dp, end = 3.dp, top = 1.dp, bottom = 1.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ManagerPortrait(business.id, 17.dp)
                        Spacer(Modifier.width(3.dp))
                        Text(
                            managerName,
                            color = EmpireColors.GoldBright,
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                        )
                    }
                }
                if (openingReceipt != null) {
                    val openingText = stringResource(
                        R.string.city_district_opened_named,
                        businessName(business), moneyV2(openingReceipt.baseIncomePerSecond),
                    )
                    Box(
                        Modifier.align(Alignment.TopEnd).size(18.dp)
                            .background(EmpireColors.Void, CircleShape)
                            .border(1.dp, EmpireColors.Success, CircleShape)
                            .clearAndSetSemantics {
                                contentDescription = openingText
                                liveRegion = LiveRegionMode.Polite
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("✓", color = EmpireColors.Success, fontSize = 11.sp, fontWeight = FontWeight.Black)
                    }
                } else if (unlocked && !active && quote.count > 0) {
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .size(21.dp)
                            .clip(CircleShape)
                            .background(EmpireColors.Gold.copy(alpha = .16f))
                            .border(1.dp, EmpireColors.Gold.copy(alpha = .62f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("+", color = EmpireColors.GoldBright, fontSize = 15.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
            DistrictMapName(
                business = business,
                color = if (active) EmpireColors.TextPrimary else EmpireColors.TextPrimary.copy(alpha = .92f),
                fontSize = 9.sp,
            )
            Spacer(Modifier.height(4.dp))
            Row(
                Modifier.fillMaxWidth().then(
                    if (unlocked && affordable && buyLabel != null) Modifier
                        .heightIn(min = 40.dp)
                        .semantics { contentDescription = buyLabel }
                        .clickable(onClickLabel = buyLabel, role = Role.Button) {
                            if (vm.buyInvestmentQuote(business.id, business.level, quote.count, quote.totalCost)) {
                                haptic(HapticFeedbackType.LongPress)
                            } else {
                                Toast.makeText(context, R.string.investment_quote_changed, Toast.LENGTH_SHORT).show()
                            }
                        }
                    else if (unlocked) Modifier.heightIn(min = 40.dp)
                    else Modifier,
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    if (unlocked) stringResource(R.string.city_level_short, business.level)
                    else stringResource(R.string.city_map_lot_info),
                    color = if (unlocked) EmpireColors.Cyan else Color(0xFFC9D7E8),
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (!unlocked && quote.valid) {
                    Text(
                        moneyV2(quote.totalCost),
                        modifier = Modifier.weight(1f),
                        color = if (affordable) EmpireColors.GoldBright else EmpireColors.TextSecondary,
                        fontSize = 8.5.sp, fontWeight = FontWeight.Black,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                } else if (quote.count > 0) {
                    HeroBuyTag(
                        count = quote.count,
                        cost = moneyV2(quote.cost),
                        enabled = affordable,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    val nextCost = business.nextCost.coerceAtLeast(0.0)
                    if (nextCost > 0.0) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                stringResource(R.string.lot_cost_threshold),
                                color = EmpireColors.Warning,
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                            )
                            MetaSprite(MetaSpriteKind.CASH, 10.dp)
                            Text(
                                moneyV2(nextCost),
                                color = EmpireColors.Warning,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else {
                        Text(
                            stringResource(R.string.goals_locked),
                            color = EmpireColors.Warning,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
        PurchaseDeltaBurst(
            level = business.level,
            enabled = business.id !in state.hiredManagerIds,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 4.dp),
        )
    }
}

@Composable
private fun HeroBuyTag(
    count: Int,
    cost: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (enabled) EmpireGradients.Gold else EmpireGradients.GoldDisabled)
            .border(1.dp, if (enabled) Color.White.copy(alpha = .35f) else Color.White.copy(alpha = .06f), shape)
            .padding(horizontal = 4.dp, vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.hero_buy_level, count),
            color = if (enabled) Color(0xFF2A1A06) else EmpireColors.TextSecondary,
            fontSize = 7.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            MetaSprite(MetaSpriteKind.CASH, 11.dp)
            Text(
                text = cost,
                color = if (enabled) Color(0xFF1B1204) else EmpireColors.TextSecondary,
                fontSize = 8.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun HeroLotLockBadge(modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(EmpireColors.Void.copy(alpha = .92f))
            .border(1.2.dp, EmpireColors.Gold.copy(alpha = .78f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(13.dp)) {
            val lockColor = EmpireColors.GoldBright
            drawRoundRect(
                color = lockColor,
                topLeft = Offset(size.width * .14f, size.height * .42f),
                size = Size(size.width * .72f, size.height * .50f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f, 2f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.8f),
            )
            drawArc(
                color = lockColor,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(size.width * .28f, size.height * .12f),
                size = Size(size.width * .44f, size.height * .50f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.8f),
            )
        }
    }
}

@Composable
private fun DistrictMapName(business: Business, color: Color, fontSize: androidx.compose.ui.unit.TextUnit) {
    val fullName = businessName(business)
    val mapLabel = when (business.id) {
        1 -> stringResource(R.string.business_map_shop)
        4 -> stringResource(R.string.business_map_tech)
        6 -> stringResource(R.string.business_map_moon)
        7 -> stringResource(R.string.business_map_mars)
        9 -> stringResource(R.string.business_map_exchange)
        10 -> stringResource(R.string.business_map_gateway)
        11 -> stringResource(R.string.business_map_foundry)
        12 -> stringResource(R.string.business_map_engine)
        13 -> stringResource(R.string.business_map_nexus)
        else -> fullName
    }
    val screenReader = if (mapLabel != fullName) {
        Modifier.clearAndSetSemantics { contentDescription = fullName }
    } else Modifier
    Text(
        mapLabel,
        color = color,
        fontSize = fontSize,
        fontWeight = FontWeight.Black,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = 2.dp).then(screenReader),
    )
}

@Composable
private fun AscendantLockedLot(
    business: Business,
    runCapital: Double,
    onInspect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val threshold = ContentUnlocks.thresholdForBusiness(business.id)
    val earned = runCapital.takeIf(Double::isFinite)?.coerceAtLeast(0.0) ?: 0.0
    val unlockProgress = if (threshold.isFinite() && threshold > 0.0) (earned / threshold).toFloat().coerceIn(0f, 1f) else 0f
    val detailsLabel = stringResource(R.string.city_district_inspect, businessName(business))
    EmpirePanel(
        modifier = modifier.width(88.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClickLabel = detailsLabel, role = Role.Button, onClick = onInspect)
            .semantics { contentDescription = detailsLabel },
        shape = RoundedCornerShape(16.dp),
        accent = EmpireColors.Gold.copy(alpha = .72f),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(45.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.alpha(.80f)) {
                    WorldBusinessVisual(business.id, 0, 42.dp)
                }
                HeroLotLockBadge(Modifier.align(Alignment.TopEnd))
            }
            DistrictMapName(business, EmpireColors.TextPrimary, 9.5.sp)
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                MetaSprite(MetaSpriteKind.CASH, 10.dp)
                Text(
                    stringResource(R.string.lot_unlock_requirement, moneyV2(threshold)),
                    color = EmpireColors.GoldBright,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(3.dp))
            EmpireProgressBar(
                progress = unlockProgress,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                color = EmpireColors.GoldBright,
                trackColor = EmpireColors.TrackEmpty,
                height = 5.dp,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                stringResource(R.string.city_district_details),
                color = EmpireColors.Cyan,
                fontSize = 9.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AscendantWorldLot(
    vm: GameViewModel,
    business: Business,
    state: GameState,
    readout: CityIncomeReadout,
    mode: BuyMode,
    row: Int,
    featured: Boolean = false,
    activeReinvestment: ManagerReinvestmentPlan? = null,
    openingReceipt: DistrictOpeningReceipt? = null,
) {
    val context = LocalContext.current
    val opening = featured && business.level == 0
    val quote = if (opening) BulkQuote(1, business.nextCost) else districtPurchaseQuote(business, state.cash, mode)
    val affordable = quote.valid && quote.totalCost > 0.0 && state.cash >= quote.totalCost
    val buyLabel = if (opening && quote.valid) {
        stringResource(R.string.manager_open_business_price, moneyV2(quote.totalCost))
    } else cityPurchaseLabel(quote.count, quote.totalCost)
    val income = readout.businessRate(state.businessIncome(business))
    val alignRight = row % 2 != 0
    val haptic = rememberHapticPlayer()
    val buy: () -> Unit = {
        if (vm.buyInvestmentQuote(business.id, business.level, quote.count, quote.totalCost)) {
            haptic(if (quote.count >= 25) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove)
        } else {
            Toast.makeText(context, R.string.investment_quote_changed, Toast.LENGTH_SHORT).show()
        }
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        horizontalArrangement = if (alignRight) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically
    ) {
        EmpirePanel(
            modifier = Modifier
                .fillMaxWidth(.96f)
                .then(if (featured) Modifier else Modifier.clickable(
                    enabled = affordable, onClickLabel = buyLabel, role = Role.Button, onClick = buy,
                )),
            shape = RoundedCornerShape(18.dp),
            accent = when {
                openingReceipt != null -> EmpireColors.Success
                affordable -> EmpireColors.Gold
                else -> Color.White
            },
            strong = affordable || openingReceipt != null,
        ) {
            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                        if (business.level > 0) WorldBusinessVisual(business.id, business.level, 68.dp)
                        else DistrictFoundation(Modifier.size(68.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            businessName(business),
                            color = EmpireColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            if (openingReceipt != null) {
                                stringResource(R.string.city_district_opened_income, moneyV2(openingReceipt.baseIncomePerSecond))
                            } else stringResource(R.string.city_lot_level_income, business.level, moneyV2(income)),
                            modifier = if (openingReceipt != null) Modifier.semantics {
                                liveRegion = LiveRegionMode.Polite
                            } else Modifier,
                            color = if (openingReceipt != null) EmpireColors.Success else EmpireColors.Cyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        if (opening && quote.valid && !affordable) {
                            Text(
                                stringResource(R.string.investment_shortfall, moneyV2((quote.totalCost - state.cash).coerceAtLeast(0.0))),
                                color = EmpireColors.TextSecondary,
                                fontSize = 10.sp,
                            )
                        }
                    }
                    if (!featured) {
                        Spacer(Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (quote.count > 0) {
                                EmpireBuyTag(
                                    text = "+${quote.count}",
                                    enabled = affordable,
                                )
                                Text(
                                    moneyV2(quote.cost),
                                    color = EmpireColors.TextSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            } else {
                                Text("—", color = EmpireColors.TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.Black)
                                Text(
                                    stringResource(R.string.goals_locked),
                                    color = EmpireColors.TextSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
                if (opening && quote.valid) {
                    DistrictGrowthPreview(business, 1, Modifier.padding(horizontal = 12.dp).padding(bottom = 7.dp))
                }
                if (featured && buyLabel != null) {
                    Button(
                        onClick = buy,
                        enabled = affordable,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 10.dp).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmpireColors.Gold,
                            contentColor = Color(0xFF202034),
                        ),
                    ) {
                        Text(buyLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (opening && quote.valid) {
                    DistrictOpeningForecast(
                        district = business,
                        state = state,
                        price = quote.totalCost,
                        showWalletShortfall = true,
                        activeReinvestment = activeReinvestment,
                        modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 9.dp),
                    )
                }
            }
            PurchaseDeltaBurst(
                level = business.level,
                enabled = business.id !in state.hiredManagerIds,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun AscendantCorePlaza(
    eraIndex: Int,
    tapValue: Double,
    tap: () -> Double,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = rememberHapticPlayer()
    val coreLabel = stringResource(R.string.power_core_desc, moneyV2(tapValue))
    val coreIndex = eraIndex.coerceIn(0, 6)
    val coreResource = CORE_ERA_SPRITES[coreIndex]
    val coreSprite = remember(context.resources, coreResource) {
        ImageBitmap.imageResource(context.resources, coreResource)
    }
    val motionEnabled = !MotionQuality.reducedMotion(context)
    val clock = LocalCityClock.current
    val cyanFrame = remember(clock, motionEnabled) {
        derivedStateOf(structuralEqualityPolicy()) {
            if (!motionEnabled || clock == null) 3
            else ((clock.smoothFrame.value * (100f / 110f)).toInt() % 12).coerceAtMost(7)
        }
    }
    var tapSerial by remember { mutableIntStateOf(0) }
    var creditedTap by remember { mutableStateOf<Double?>(null) }
    var showReceipt by remember { mutableStateOf(false) }
    val tapReceipt = creditedTap?.let { amount ->
        if (amount > 0) stringResource(R.string.power_core_tap_receipt, moneyV2(amount))
        else stringResource(R.string.power_core_tap_no_change)
    }
    LaunchedEffect(tapSerial) {
        if (tapSerial == 0) return@LaunchedEffect
        delay(1_200)
        showReceipt = false
    }
    val cyanPulseSheet = remember(context.resources) {
        ImageBitmap.imageResource(context.resources, R.drawable.zte_fx_05_final)
    }
    Box(modifier.fillMaxWidth().height(106.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(106.dp).background(
                Brush.radialGradient(
                    listOf(EmpireColors.GoldBright.copy(alpha = .32f), EmpireColors.Cyan.copy(alpha = .10f), Color.Transparent)
                ),
                CircleShape,
            )
        )
        Canvas(Modifier.size(100.dp)) {
            val frame = cyanFrame.value
            val side = minOf(size.width, size.height).toInt()
            drawImage(
                image = cyanPulseSheet,
                srcOffset = IntOffset((frame % 4) * 128, (frame / 4) * 128),
                srcSize = IntSize(128, 128),
                dstOffset = IntOffset(((size.width - side) / 2f).toInt(), ((size.height - side) / 2f).toInt()),
                dstSize = IntSize(side, side),
            )
        }
        if (creditedTap?.let { it > 0 } == true && motionEnabled) {
            PowerCoreTapImpact(
                serial = tapSerial,
                eraIndex = coreIndex,
                modifier = Modifier.size(134.dp),
            )
        }
        Box(
            Modifier
                .size(97.dp)
                .border(
                    width = 1.4.dp,
                    brush = Brush.sweepGradient(
                        listOf(EmpireColors.GoldBright, EmpireColors.Cyan, EmpireColors.Gold.copy(alpha = .55f), EmpireColors.GoldBright)
                    ),
                    shape = CircleShape,
                )
        )
        EmpirePanel(
            modifier = Modifier
                .size(90.dp)
                .semantics {
                    contentDescription = coreLabel
                    if (showReceipt && tapReceipt != null) stateDescription = tapReceipt
                }
                .clickable(role = Role.Button) {
                    val received = tap()
                    creditedTap = received
                    showReceipt = true
                    if (received > 0) haptic(HapticFeedbackType.TextHandleMove)
                    tapSerial += 1
                },
            shape = CircleShape,
            accent = EmpireColors.GoldBright,
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(80.dp)) {
                    val side = minOf(size.width, size.height).toInt()
                    drawImage(
                        image = coreSprite,
                        srcOffset = IntOffset.Zero,
                        srcSize = IntSize(coreSprite.width, coreSprite.height),
                        dstOffset = IntOffset(((size.width - side) / 2f).toInt(), ((size.height - side) / 2f).toInt()),
                        dstSize = IntSize(side, side),
                    )
                }
            }
        }
        val received = creditedTap
        if (received != null && received > 0 && motionEnabled) {
            EmpireTapBurst(
                serial = tapSerial,
                text = "+${moneyV2(received)}",
                accent = EmpireColors.GoldBright,
                modifier = Modifier.align(Alignment.TopCenter).size(120.dp),
            )
        }
        EmpirePanel(
            modifier = Modifier.align(Alignment.BottomCenter),
            shape = RoundedCornerShape(10.dp),
            accent = EmpireColors.GoldBright,
        ) {
            Text(
                if (showReceipt && (!motionEnabled || received == 0.0)) {
                    tapReceipt ?: stringResource(R.string.power_core_label, moneyV2(tapValue))
                } else stringResource(R.string.power_core_label, moneyV2(tapValue)),
                Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                color = EmpireColors.GoldBright,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Black,
            )
        }
    }
}

@Composable
private fun PurchaseModeRailWorld(vm: GameViewModel, selected: BuyMode) {
    val haptic = rememberHapticPlayer()
    val modes = listOf(
        BuyMode.X1 to "×1",
        BuyMode.X10 to "×10",
        BuyMode.X25 to "×25",
        BuyMode.MILESTONE to stringResource(R.string.buy_mode_next),
        BuyMode.MAX to "MAX",
    )
    EmpirePanel(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        shape = RoundedCornerShape(16.dp),
        accent = EmpireColors.Cyan,
    ) {
        Column(Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.city_buy_mode_heading),
                color = EmpireColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp, top = 2.dp),
            )
            Row(
                Modifier.fillMaxWidth().selectableGroup().padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                modes.forEach { (mode, label) ->
                    val active = mode == selected
                    val shape = RoundedCornerShape(12.dp)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(shape)
                            .background(
                                if (active) {
                                    Brush.verticalGradient(listOf(Color(0xFF3B2E14), Color(0xFF211A10)))
                                } else {
                                    Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                                }
                            )
                            .border(
                                1.dp,
                                if (active) EmpireColors.Gold.copy(alpha = .58f) else Color.Transparent,
                                shape,
                            )
                            .selectable(selected = active, role = Role.RadioButton) {
                                haptic(HapticFeedbackType.TextHandleMove)
                                vm.setBuyMode(mode)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            label,
                            color = if (active) EmpireColors.GoldBright else EmpireColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }
            }
        }
    }
}
