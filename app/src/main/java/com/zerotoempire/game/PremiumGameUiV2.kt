package com.zerotoempire.game

import androidx.activity.compose.BackHandler

import android.widget.Toast
import androidx.compose.ui.res.stringResource
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.ceil
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first

internal enum class PremiumTab(@param:StringRes val labelRes: Int) {
    EMPIRE(R.string.tab_empire),
    MANAGERS(R.string.tab_managers),
    UPGRADES(R.string.tab_upgrades),
    GOALS(R.string.tab_goals),
}

@Composable
internal fun PremiumZeroToEmpireApp(
    vm: GameViewModel,
    tab: PremiumTab,
    onTabSelected: (PremiumTab) -> Unit,
    dockContent: @Composable () -> Unit = {},
    cityCovered: Boolean = false,
    requestedUpgradeId: String? = null,
    onUpgradeRequestHandled: () -> Unit = {},
    offlineMissionFocusId: String? = null,
    requestedDistrictId: Int? = null,
    onDistrictRequestHandled: () -> Unit = {},
    offlineManagerFocusId: Int? = null,
) {
    // Keep the durable goal separate from this particular back-stack entry.
    val gemTargetFlow = remember(vm) { vm.meta.map { it.trackedUpgradeId }.distinctUntilChanged() }
    val gemTargetId by gemTargetFlow.collectAsStateWithLifecycle(initialValue = null)
    var goalOpenedFromLab by rememberSaveable { mutableStateOf(false) }
    var returnUpgradeId by rememberSaveable { mutableStateOf<String?>(null) }
    val gemTarget = Upgrades.catalog.firstOrNull { it.id == gemTargetId }
    LaunchedEffect(offlineMissionFocusId) {
        if (offlineMissionFocusId != null) {
            goalOpenedFromLab = false
            returnUpgradeId = null
        }
    }
    val returnToGemUpgrade: () -> Unit = {
        val upgrade = gemTarget
        if (upgrade != null) {
            returnUpgradeId = upgrade.id
            goalOpenedFromLab = false
            onTabSelected(PremiumTab.UPGRADES)
        }
    }
    var missionCityRoute by rememberSaveable { mutableStateOf<MissionRoute?>(null) }
    var investmentMissionId by rememberSaveable { mutableStateOf<String?>(null) }
    var resumedInvestmentMissionId by rememberSaveable { mutableStateOf<String?>(null) }
    var requestedManagerId by rememberSaveable { mutableStateOf<Int?>(null) }
    var cityReturnIndex by rememberSaveable { mutableStateOf(0) }
    var cityReturnOffset by rememberSaveable { mutableStateOf(0) }
    var managerOpenedFromPreview by rememberSaveable { mutableStateOf(false) }
    var cityReturnLotId by rememberSaveable { mutableStateOf<Int?>(null) }
    // The Empire tab can leave composition while inspecting the manager profile.
    var cityHiringGoalHandoff by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(tab) {
        if (tab != PremiumTab.MANAGERS) {
            requestedManagerId = null
            managerOpenedFromPreview = false
        }
    }
    val buyMode by vm.buyMode.collectAsStateWithLifecycle()
    val eraFlow = remember(vm) {
        vm.state.map { EmpireEras.current(it.eraLifetimeCash).index }.distinctUntilChanged()
    }
    val eraIndex by eraFlow.collectAsStateWithLifecycle(
        initialValue = remember(vm) { EmpireEras.current(vm.state.value.eraLifetimeCash).index }
    )
    val campaignDate by rememberCampaignDate()
    val campaignDay = campaignDate.toEpochDay()
    val dailyReadyFlow = remember(vm, campaignDay) {
        combine(vm.meta, vm.state.map { it.gems }.distinctUntilChanged()) { meta, gems ->
            dailyRewardOffer(meta, gems, campaignDay)?.claimable == true
        }.distinctUntilChanged()
    }
    val dailyReady by dailyReadyFlow.collectAsStateWithLifecycle(initialValue = false)
    val returnToCity: () -> Unit = {
        cityReturnLotId = requestedManagerId.takeIf { tab == PremiumTab.MANAGERS && managerOpenedFromPreview }
        if (tab != PremiumTab.MANAGERS || requestedManagerId == null) {
            cityReturnIndex = 0
            cityReturnOffset = 0
        }
        missionCityRoute = null
        investmentMissionId = null
        onTabSelected(PremiumTab.EMPIRE)
    }
    val returnToInvestmentMission: () -> Unit = {
        resumedInvestmentMissionId = investmentMissionId
        investmentMissionId = null
        missionCityRoute = null
        onTabSelected(PremiumTab.GOALS)
    }
    // The usual city Back behavior is unchanged unless a purchase mission
    // explicitly sent the player to the advisor.
    BackHandler(enabled = tab != PremiumTab.EMPIRE || (investmentMissionId != null && !cityCovered)) {
        if (tab == PremiumTab.EMPIRE && investmentMissionId != null) {
            returnToInvestmentMission()
        } else if (tab == PremiumTab.GOALS && offlineMissionFocusId == null && goalOpenedFromLab && gemTarget != null) {
            returnToGemUpgrade()
        } else returnToCity()
    }
    MaterialTheme(colorScheme = EmpireColorScheme) {
        Scaffold(
            containerColor = EmpireColors.Void,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                // Measure the real dock and navigation as part of the layout.
                // Large-font guide buttons can no longer cover the scroll viewport.
                Column {
                    dockContent()
                    PremiumNav(tab, dailyReady) { target ->
                        goalOpenedFromLab = false
                        missionCityRoute = null
                        investmentMissionId = null
                        resumedInvestmentMissionId = null
                        requestedManagerId = null
                        cityReturnIndex = 0
                        cityReturnOffset = 0
                        cityReturnLotId = null
                        onTabSelected(target)
                    }
                }
            },
        ) { padding ->
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .statusBarsPadding()
                    .padding(bottom = 6.dp)
            ) {
                EmpireAmbientBackdrop(eraIndex, Modifier.fillMaxSize(), covered = cityCovered)
                val context = LocalContext.current
                val fadeMs = MotionQuality.animationDuration(context, 180)
                val slideMs = MotionQuality.animationDuration(context, 240)
                AnimatedContent(
                    targetState = tab,
                    transitionSpec = {
                        val forward = targetState.ordinal > initialState.ordinal
                        val dir = if (forward) 1 else -1
                        (fadeIn(tween(fadeMs)) + slideInHorizontally(tween(slideMs)) { dir * it / 8 })
                            .togetherWith(
                                fadeOut(tween(fadeMs)) + slideOutHorizontally(tween(slideMs)) { -dir * it / 10 }
                            )
                            .using(SizeTransform(clip = false))
                    },
                    label = "premium-tab",
                ) { target ->
                    when (target) {
                        PremiumTab.EMPIRE -> AscendantCityEmpireWorld(
                            vm, buyMode, cityReturnIndex, cityReturnOffset,
                            missionRoute = missionCityRoute,
                            cityCovered = cityCovered || tab != PremiumTab.EMPIRE,
                            onMissionRouteHandled = { missionCityRoute = null },
                            onReturnToInvestmentMission = returnToInvestmentMission.takeIf { investmentMissionId != null },
                            investmentMissionId = investmentMissionId,
                            returnInspectedLotId = requestedDistrictId ?: cityReturnLotId,
                            revealHiringGoalId = cityHiringGoalHandoff,
                            onHiringGoalHandoff = { cityHiringGoalHandoff = it },
                            onInspectedLotRestored = {
                                if (requestedDistrictId != null) onDistrictRequestHandled()
                                cityReturnLotId = null
                            },
                        ) { businessId, index, offset, fromPreview ->
                            cityReturnIndex = index
                            cityReturnOffset = offset
                            requestedManagerId = businessId
                            managerOpenedFromPreview = fromPreview
                            onTabSelected(PremiumTab.MANAGERS)
                        }
                        PremiumTab.MANAGERS -> PremiumManagersTab(
                            vm, offlineManagerFocusId ?: requestedManagerId, returnToCity,
                            fromOfflineReceipt = offlineManagerFocusId != null,
                        )
                        PremiumTab.UPGRADES -> PremiumUpgradeTreeScreen(
                            vm,
                            requestedUpgradeId = requestedUpgradeId ?: returnUpgradeId,
                            onUpgradeRequestHandled = {
                                returnUpgradeId = null
                                onUpgradeRequestHandled()
                            },
                            onEarnGems = { upgradeId ->
                                if (vm.trackUpgrade(upgradeId)) {
                                    goalOpenedFromLab = true
                                    onTabSelected(PremiumTab.GOALS)
                                }
                            },
                        )
                        PremiumTab.GOALS -> PremiumGoalsCenter(
                            vm, campaignDate,
                            gemTarget = gemTarget,
                            offlineMissionFocusId = offlineMissionFocusId,
                            resumedInvestmentMissionId = resumedInvestmentMissionId,
                            onReturnToUpgrade = returnToGemUpgrade,
                            onStopTrackingUpgrade = {
                                gemTargetId?.let(vm::stopTrackingUpgrade)
                                goalOpenedFromLab = false
                            },
                            onOpenMission = { route, missionId ->
                                goalOpenedFromLab = false
                                requestedManagerId = null
                                cityReturnIndex = 0
                                cityReturnOffset = 0
                                resumedInvestmentMissionId = null
                                investmentMissionId = missionId.takeIf { route == MissionRoute.DISTRICTS }
                                missionCityRoute = route.takeUnless { it == MissionRoute.MANAGERS }
                                onTabSelected(if (route == MissionRoute.MANAGERS) PremiumTab.MANAGERS else PremiumTab.EMPIRE)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun PremiumAscensionCard(vm: GameViewModel, state: GameState, onAscended: () -> Unit) {
    val points = Progression.prestigeReward(state.lifetimeCash)
    val gain = (points - state.prestigePoints).coerceAtLeast(0)
    var confirmAscension by remember { mutableStateOf(false) }
    var collectedBeforeReset by remember { mutableStateOf(0) }
    val nextRun = if (confirmAscension && gain > 0) Progression.prestigeReset(state) else null
    val nextTarget = remember(state.prestigePoints) { Progression.nextLegacyCashTarget(state.prestigePoints) }
    val beforePower = legacyPower(state)
    val afterPower = remember(points, state.prestigeUpgradeRank) {
        legacyPower(state.copy(prestigePoints = points))
    }
    EmpirePanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        accent = EmpireColors.Gold,
        strong = gain > 0,
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(stringResource(R.string.ascension_label), color = EmpireColors.Gold, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
            Text(stringResource(R.string.ascension_tagline), color = EmpireColors.TextPrimary, fontSize = 21.sp, fontWeight = FontWeight.Black)
            Text(
                if (gain > 0) stringResource(R.string.ascension_legacy_delta, beforePower, afterPower)
                else stringResource(R.string.ascension_legacy_current, beforePower),
                color = EmpireColors.Cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            )
            if (gain == 0 && nextTarget != null) {
                Text(
                    stringResource(R.string.ascension_target_progress, moneyV2(state.lifetimeCash), moneyV2(nextTarget)),
                    color = EmpireColors.TextSecondary,
                    fontSize = 11.sp,
                )
                EmpireProgressBar(
                    progress = (state.lifetimeCash / nextTarget).coerceIn(0.0, 1.0).toFloat(),
                    modifier = Modifier.fillMaxWidth(),
                    color = EmpireColors.Cyan,
                    trackColor = EmpireColors.TrackEmpty,
                    height = 4.dp,
                )
            }
            Spacer(Modifier.height(6.dp))
            EmpireGoldButton(
                text = when {
                    gain > 0 -> stringResource(R.string.ascension_review_cta, gain)
                    nextTarget == null -> stringResource(R.string.ascension_legacy_cap)
                    else -> stringResource(R.string.ascension_build_more)
                },
                onClick = {
                    collectedBeforeReset = 0
                    confirmAscension = true
                },
                enabled = gain > 0,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    if (confirmAscension && nextRun != null) {
        val opening = remember(nextRun) { ascensionStandQuote(nextRun) }
        val meta by vm.meta.collectAsStateWithLifecycle()
        val day by rememberCampaignDate()
        val atRisk = ascensionRewardsAtRisk(state, meta, nextRun, day)
        val lossQuote = atRisk.ascensionRewardLoss()
        val collectible = atRisk.fittingWallet(state.gems)
        var acceptLoss by remember(lossQuote) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { confirmAscension = false },
            title = { Text(stringResource(R.string.ascension_confirm_title), fontWeight = FontWeight.Black) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text(
                        stringResource(R.string.ascension_legacy_delta, legacyPower(state), legacyPower(nextRun)),
                        color = EmpireColors.Cyan, fontWeight = FontWeight.Black,
                    )
                    Text(stringResource(R.string.ascension_legacy_note))
                    Text(stringResource(R.string.ascension_reset_label), fontWeight = FontWeight.Black)
                    Text(
                        stringResource(
                            R.string.ascension_reset_summary,
                            moneyV2(state.cash), moneyV2(nextRun.cash),
                            state.businesses.count { it.level > 0 }, state.hiredManagerIds.size,
                        )
                    )
                    Text(stringResource(R.string.ascension_keep_label), fontWeight = FontWeight.Black)
                    Text(stringResource(R.string.ascension_keep_summary))
                    if (atRisk.count > 0) {
                        HorizontalDivider(color = EmpireColors.TextSecondary.copy(alpha = .24f))
                        Text(
                            stringResource(R.string.ascension_rewards_at_risk),
                            color = EmpireColors.GoldBright, fontWeight = FontWeight.Bold,
                        )
                        if (collectible.count < atRisk.count) {
                            Text(
                                if (collectible.count == 0) stringResource(R.string.ascension_rewards_wallet_limit)
                                else stringResource(
                                    R.string.ascension_rewards_partial,
                                    atRisk.gemTotal - collectible.gemTotal,
                                )
                            )
                        }
                        if (collectible.count > 0) {
                            key(collectible.ascensionRewardLoss()) {
                                EmpireGoldButton(
                                    text = stringResource(R.string.ascension_collect_rewards, collectible.gemTotal),
                                    onClick = {
                                        val credited = vm.collectRewardsAtRiskBeforeAscension(collectible)
                                        if (credited > 0) collectedBeforeReset += credited
                                    },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    maxTextLines = 2,
                                    textSize = 11,
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .toggleable(value = acceptLoss, role = Role.Checkbox, onValueChange = { acceptLoss = it }),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = acceptLoss, onCheckedChange = null)
                            Text(
                                stringResource(R.string.ascension_accept_reward_loss, atRisk.gemTotal),
                                modifier = Modifier.weight(1f),
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    opening?.let { quote ->
                        HorizontalDivider(color = EmpireColors.TextSecondary.copy(alpha = .24f))
                        Text(
                            stringResource(R.string.ascension_restart_title),
                            color = EmpireColors.Cyan, fontWeight = FontWeight.Bold,
                        )
                        Text(
                            if (nextRun.cash >= quote.cost) {
                                stringResource(R.string.ascension_restart_funded_preview, moneyV2(quote.cost))
                            } else {
                                stringResource(
                                    R.string.ascension_restart_shortfall,
                                    moneyV2(quote.cost - nextRun.cash),
                                )
                            }
                        )
                        Text(stringResource(R.string.ascension_restart_base_income, moneyV2(quote.inGameBase)))
                        Text(stringResource(R.string.ascension_restart_offline_note))
                    }
                    if (collectedBeforeReset > 0) {
                        Text(
                            stringResource(R.string.ascension_rewards_collected, collectedBeforeReset),
                            color = EmpireColors.Success, fontWeight = FontWeight.Bold,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (vm.prestige(lossQuote.takeIf { acceptLoss })) {
                            confirmAscension = false
                            onAscended()
                        } else {
                            // A reward may have unlocked after the last visible frame.
                            // Keep the summary open; require consent to the new quote.
                            acceptLoss = false
                        }
                    },
                    enabled = lossQuote == null || acceptLoss,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.ascension_confirm_cta, gain), fontWeight = FontWeight.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmAscension = false }, modifier = Modifier.height(48.dp)) {
                    Text(stringResource(R.string.cancel), fontWeight = FontWeight.Black)
                }
            },
        )
    }
}

/** The next level is intentionally excluded from automatic spending at a milestone. */
@Composable
private fun ManagerMilestoneAction(
    vm: GameViewModel,
    state: GameState,
    business: Business,
    manager: Manager,
    beforePerMinute: Double,
) {
    val cost = BulkPurchase.cost(business, 1)
    if (!cost.isFinite() || cost <= 0.0) return
    val level = business.level + 1
    val currentTranscendence = state.transcendenceMultiplier
    val afterPerMinute = remember(
        business, manager, state.businesses, state.upgradeRanks, state.prestigePoints, currentTranscendence,
    ) {
        val upgraded = business.copy(level = level)
        val projected = state.copy(businesses = state.businesses.map { if (it.id == business.id) upgraded else it })
        OfflineProgress.managerCashPerMinute(upgraded, manager, projected.permanentIncomeMultiplier)
    }
    val canBuy = state.cash >= cost
    val context = LocalContext.current
    Spacer(Modifier.height(8.dp))
    Text(
        stringResource(
            R.string.manager_milestone_offline_projection,
            moneyV2(beforePerMinute),
            moneyV2(afterPerMinute),
        ),
        color = EmpireColors.Cyan,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
    )
    Text(
        if (canBuy) stringResource(R.string.manager_milestone_manual_note)
        else stringResource(R.string.manager_milestone_shortfall, moneyV2(cost - state.cash)),
        color = EmpireColors.TextSecondary,
        fontSize = 11.sp,
    )
    EmpireGoldButton(
        text = stringResource(R.string.manager_buy_milestone, level, moneyV2(cost)),
        enabled = canBuy,
        onClick = {
            if (!GameSettings.state.value.autoInvestEnabled ||
                !vm.buyInvestmentQuote(business.id, business.level, 1, cost)) {
                Toast.makeText(context, R.string.investment_quote_changed, Toast.LENGTH_SHORT).show()
            }
        },
        maxTextLines = 2,
        modifier = Modifier.fillMaxWidth().padding(top = 5.dp).heightIn(min = 48.dp),
    )
}

@Composable
private fun PremiumManagersTab(
    vm: GameViewModel,
    requestedManagerId: Int?,
    onBackToDistrict: () -> Unit,
    fromOfflineReceipt: Boolean = false,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val settings by GameSettings.state.collectAsStateWithLifecycle()
    val visibilityBracket = ContentUnlocks.businessVisibilityBracket(state.eraLifetimeCash)
    val hiringBracket = ContentUnlocks.managerAffordabilityBracket(state.cash)
    val visible = remember(state.hiredManagerIds, visibilityBracket, hiringBracket, requestedManagerId) {
        // Keep active hires in view above the remaining roster; the shared unlock
        // helper keeps its tested ordering for other callers.
        ContentUnlocks.visibleManagers(state)
            .sortedBy { manager ->
                when {
                    manager.businessId == requestedManagerId -> -1
                    manager.businessId in state.hiredManagerIds -> 0
                    else -> 1
                }
            }
    }
    // A balance-only update must not recalculate portfolio depth per manager.
    val permanent = remember(
        state.businesses, state.prestigePoints, state.upgradeRanks, state.transcendenceMultiplier,
    ) { state.permanentIncomeMultiplier }
    val reinvestmentPlan = remember(state.businesses, state.hiredManagerIds) {
        ManagerReinvestmentPlan.create(state.businesses, state.hiredManagerIds)
    }
    val oneMinuteOffline = remember(state.businesses, state.hiredManagerIds, permanent) {
        OfflineProgress.cashAtRate(state.automatedBaseIncomePerSecond, 60.0)
    }
    val hiringBaseRate = remember(state.businesses, state.hiredManagerIds, permanent) {
        baseInvestmentInGameRate(state)
    }
    val nextUnlock = remember(state.businesses, visibilityBracket) {
        ContentUnlocks.nextHiddenBusiness(state)
    }
    val upcoming = remember(visibilityBracket) {
        listOfNotNull(Managers.catalog.firstOrNull {
            !ContentUnlocks.isBusinessVisible(it.businessId, visibilityBracket)
        })
    }
    val rosterState = rememberLazyListState()
    // The requested manager is sorted first, but the network summary can fill
    // a small screen. Land on the card itself, not just the roster tab.
    val requestedIndex = visible.indexOfFirst { it.businessId == requestedManagerId }
    LaunchedEffect(rosterState, requestedManagerId, requestedIndex) {
        if (requestedManagerId == null || requestedIndex < 0) return@LaunchedEffect
        val target = requestedIndex + 2 // Roster title and network summary.
        snapshotFlow { rosterState.layoutInfo.totalItemsCount }.first { it > target }
        rosterState.scrollToItem(target)
    }
    val rosterScope = rememberCoroutineScope()
    val reducedMotion = MotionQuality.reducedMotion(LocalContext.current)
    PremiumListShell(
        title = stringResource(R.string.managers_title),
        subtitle = stringResource(R.string.managers_subtitle),
        listState = rosterState,
    ) {
        item {
            EmpirePanel(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                accent = if (settings.autoInvestEnabled) EmpireColors.Cyan else EmpireColors.Gold,
            ) {
                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                    Text(
                        stringResource(R.string.managers_network_kicker),
                        color = EmpireColors.Cyan,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.3.sp,
                    )
                    Spacer(Modifier.height(7.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ManagerStat(
                            label = stringResource(R.string.managers_cash_label),
                            value = moneyV2(state.cash),
                            valueColor = EmpireColors.GoldBright,
                            modifier = Modifier.weight(1f),
                        )
                        ManagerStat(
                            label = stringResource(R.string.managers_hired_label),
                            value = "${state.hiredManagerIds.size}/${Managers.catalog.size}",
                            valueColor = EmpireColors.TextPrimary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    val hasHired = state.hiredManagerIds.isNotEmpty()
                    Spacer(Modifier.height(6.dp))
                    Row(
                        Modifier.fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .toggleable(
                                value = settings.autoInvestEnabled,
                                role = Role.Switch,
                                onValueChange = { GameSettings.setAutoInvestEnabled(it) },
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                stringResource(R.string.managers_auto_control),
                                color = EmpireColors.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                            )
                            Text(
                                stringResource(when {
                                    !settings.autoInvestEnabled -> R.string.managers_auto_paused_saving
                                    !hasHired -> R.string.managers_auto_waiting_hire
                                    else -> R.string.managers_auto_reinvests_surplus
                                }),
                                color = EmpireColors.TextSecondary,
                                fontSize = 11.sp,
                            )
                        }
                        Switch(checked = settings.autoInvestEnabled, onCheckedChange = null)
                    }
                    if (hasHired && settings.autoInvestEnabled) {
                        ManagerReinvestmentReadout(reinvestmentPlan, state.cash, visibilityBracket)
                        reinvestmentPlan.nextManualMilestone?.let { target ->
                            val business = reinvestmentPlan.businesses[target.index]
                            val rosterIndex = visible.indexOfFirst { it.businessId == business.id }
                            if (rosterIndex >= 0) {
                                Text(
                                    stringResource(
                                        R.string.manager_milestone_pending,
                                        businessName(business), business.level + 1, moneyV2(target.nextCost),
                                    ),
                                    color = EmpireColors.TextSecondary, fontSize = 11.sp,
                                    modifier = Modifier.padding(top = 5.dp),
                                )
                                TextButton(
                                    onClick = {
                                        rosterScope.launch {
                                            // The shared header and the network panel precede all manager cards.
                                            val index = rosterIndex + 2
                                            if (reducedMotion) rosterState.scrollToItem(index)
                                            else rosterState.animateScrollToItem(index)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                ) {
                                    Text(stringResource(R.string.manager_milestone_open_card),
                                        color = EmpireColors.Cyan, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    if (oneMinuteOffline > 0.0) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            stringResource(R.string.managers_offline_total_base, moneyV2(oneMinuteOffline)),
                            color = EmpireColors.Cyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
        items(visible, key = { it.businessId }) { manager ->
            val openedFromDistrict = manager.businessId == requestedManagerId
            var pausedFromProfile by remember(manager.businessId, openedFromDistrict) { mutableStateOf(false) }
            if (openedFromDistrict) {
                TextButton(
                    onClick = onBackToDistrict,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(
                        stringResource(if (fromOfflineReceipt) R.string.offline_manager_back_to_city else R.string.manager_back_to_district),
                        color = EmpireColors.Cyan,
                    )
                }
            }
            val hired = manager.businessId in state.hiredManagerIds
            val business = state.businesses.firstOrNull { it.id == manager.businessId }
            val estimate = remember(business, manager.incomeMultiplier, permanent) {
                OfflineProgress.managerCashPerMinute(business, manager, permanent)
            }
            val businessOpen = business != null && business.level > 0
            val dormant = business?.takeIf { hired && it.level == 0 }
            val openingCost = dormant?.nextCost
            val canOpen = openingCost != null && openingCost.isFinite() && openingCost > 0.0 && state.cash >= openingCost
            val context = LocalContext.current
            val autoOff = hired && !settings.autoInvestEnabled
            val autoPaused = hired && business != null &&
                business.level < Int.MAX_VALUE && business.level + 1 == business.nextMilestone
            val canHire = !hired && state.cash >= manager.cost
            val shortfall = (manager.cost - state.cash).coerceAtLeast(0.0)
            val accent = when {
                hired -> EmpireColors.Cyan
                canHire -> EmpireColors.Gold
                else -> EmpireColors.LockedInk
            }
            val status = when {
                hired && !businessOpen -> stringResource(R.string.manager_waiting_for_business)
                autoOff -> stringResource(R.string.manager_auto_off)
                hired && autoPaused -> stringResource(R.string.manager_auto_paused, business?.nextMilestone ?: 0)
                hired -> stringResource(R.string.manager_auto_active)
                canHire -> stringResource(R.string.manager_ready_status)
                else -> stringResource(R.string.manager_need_status, moneyV2(shortfall))
            }
            val statusColor = when {
                hired && !businessOpen -> EmpireColors.GoldBright
                autoOff -> EmpireColors.TextSecondary
                hired && autoPaused -> EmpireColors.GoldBright
                hired -> EmpireColors.Cyan
                canHire -> EmpireColors.GoldBright
                else -> EmpireColors.Warning
            }
            EmpirePanel(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                accent = accent,
                strong = canHire || canOpen,
            ) {
                BoxWithConstraints(Modifier.fillMaxWidth().padding(12.dp)) {
                    val stackAction = maxWidth < 310.dp || LocalDensity.current.fontScale >= 1.15f
                    val action: @Composable (Modifier) -> Unit = { buttonModifier ->
                        EmpireGoldButton(
                            text = when {
                                openingCost != null -> stringResource(R.string.manager_open_business_price, moneyV2(openingCost))
                                hired -> stringResource(R.string.hired)
                                canHire -> stringResource(R.string.hire) + " • " + moneyV2(manager.cost)
                                else -> stringResource(R.string.manager_hire_locked, moneyV2(manager.cost))
                            },
                            enabled = canHire || canOpen,
                            onClick = {
                                if (dormant != null && openingCost != null) {
                                    if (!vm.buyInvestmentQuote(dormant.id, dormant.level, 1, openingCost)) {
                                        Toast.makeText(context, R.string.investment_quote_changed, Toast.LENGTH_SHORT).show()
                                    }
                                } else {
                                    vm.hireManager(manager.businessId)
                                }
                            },
                            textSize = if (stackAction) 11 else 9,
                            maxTextLines = if (openingCost != null) 2 else 1,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = buttonModifier.heightIn(min = 48.dp),
                        )
                    }
                    val productionStatus: @Composable () -> Unit = {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            stringResource(R.string.manager_production, manager.incomeMultiplier),
                            color = if (hired) EmpireColors.Cyan else EmpireColors.Gold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            status,
                            color = statusColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = .6.sp,
                            maxLines = if (stackAction) 3 else 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Column(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            val portraitSize = if (stackAction) 46.dp else 58.dp
                            Box(Modifier.size(portraitSize), contentAlignment = Alignment.BottomEnd) {
                                ManagerPortrait(
                                    manager.businessId,
                                    portraitSize,
                                    Modifier.graphicsLayer(alpha = if (hired || canHire) 1f else .56f),
                                )
                                if (!hired && !canHire) {
                                    Box(
                                        Modifier
                                            .size(20.dp)
                                            .background(EmpireColors.SurfaceHigh, CircleShape)
                                            .border(1.dp, EmpireColors.LockedInk, CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        UpgradeLockGlyph(Modifier.size(10.dp), color = EmpireColors.TextPrimary)
                                    }
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    manager.name,
                                    color = EmpireColors.TextPrimary,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    managerTitle(manager),
                                    color = EmpireColors.TextSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (business != null) {
                                    Text(
                                        stringResource(R.string.manager_district_assignment, businessName(business)),
                                        color = if (manager.businessId == requestedManagerId) EmpireColors.Cyan else EmpireColors.TextSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (!stackAction) productionStatus()
                            }
                            if (!stackAction) {
                                Spacer(Modifier.width(8.dp))
                                action(Modifier.width(122.dp))
                            }
                        }
                        // Show actual yield/cost before the full-width action when text is enlarged.
                        Spacer(Modifier.height(7.dp))
                        Text(
                            when {
                                businessOpen -> stringResource(
                                    if (hired) R.string.manager_offline_base else R.string.manager_offline_after_hire,
                                    moneyV2(estimate),
                                )
                                !hired && business != null -> {
                                    val opening = business.nextCost
                                    stringResource(
                                        R.string.manager_hire_and_open_cost,
                                        moneyV2(opening), moneyV2(EconomyMath.safeAdd(manager.cost, opening)),
                                    )
                                }
                                openingCost != null && !canOpen -> stringResource(
                                    R.string.manager_open_business_shortfall, moneyV2(openingCost - state.cash),
                                )
                                else -> stringResource(R.string.manager_offline_needs_business)
                            },
                            color = if (hired && estimate > 0.0) EmpireColors.Cyan else EmpireColors.TextSecondary,
                            fontSize = 11.sp,
                        )
                        if (stackAction) {
                            Spacer(Modifier.height(8.dp))
                            action(Modifier.fillMaxWidth())
                            productionStatus()
                        }
                        if (settings.autoInvestEnabled && autoPaused && business != null && businessOpen) {
                            ManagerMilestoneAction(vm, state, business, manager, estimate)
                        }
                        if (openedFromDistrict && !hired && businessOpen && shortfall > 0.0) {
                            ManagerFundingGuidance(
                                manager = manager,
                                missing = shortfall,
                                baseRate = hiringBaseRate,
                                autoCanCompete = settings.autoInvestEnabled && reinvestmentPlan.competesWith(manager.cost),
                                onPauseReinvestment = {
                                    if (GameSettings.state.value.autoInvestEnabled) {
                                        GameSettings.setAutoInvestEnabled(false)
                                        pausedFromProfile = true
                                    }
                                },
                            )
                        }
                        if (openedFromDistrict && pausedFromProfile && !settings.autoInvestEnabled) {
                            FundingReinvestmentResume {
                                pausedFromProfile = false
                                GameSettings.setAutoInvestEnabled(true)
                            }
                        }
                        if (openedFromDistrict && !hired && businessOpen) {
                            val inGameGain = remember(manager, state.businesses, state.hiredManagerIds, hiringBaseRate) {
                                managerInGameBaseGain(state, manager, hiringBaseRate)
                            }
                            if (inGameGain > 0.0) {
                                Text(
                                    stringResource(R.string.city_opened_manager_live_gain, moneyV2(inGameGain)),
                                    color = EmpireColors.Cyan, fontSize = 11.sp,
                                    modifier = Modifier.padding(top = 3.dp),
                                )
                            }
                        }
                        if (!hired && businessOpen && estimate > 0.0) {
                            val minutesToRecover = manager.cost / estimate
                            if (minutesToRecover.isFinite() && minutesToRecover > 0.0) {
                                val duration = when {
                                    minutesToRecover < 60.0 -> stringResource(R.string.manager_payback_minutes, ceil(minutesToRecover).toInt())
                                    minutesToRecover < 1_440.0 -> stringResource(R.string.manager_payback_hours, ceil(minutesToRecover / 60.0).toInt())
                                    minutesToRecover <= 1_440.0 * 999 -> stringResource(R.string.manager_payback_days, ceil(minutesToRecover / 1_440.0).toInt())
                                    else -> stringResource(R.string.manager_payback_long)
                                }
                                Text(
                                    stringResource(R.string.manager_payback_paid_time, duration),
                                    color = EmpireColors.TextSecondary,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(top = 3.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        if (nextUnlock != null) {
            item {
                val threshold = ContentUnlocks.thresholdForBusiness(nextUnlock.id)
                EmpirePanel(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    accent = EmpireColors.Gold,
                ) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    stringResource(R.string.managers_next_unlock),
                                    color = EmpireColors.Gold,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 1.2.sp,
                                )
                                Text(
                                    businessName(nextUnlock),
                                    color = EmpireColors.TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    stringResource(R.string.managers_next_unlock_hint, moneyV2(threshold)),
                                    color = EmpireColors.TextSecondary,
                                    fontSize = 10.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                UpgradeLockGlyph(
                                    Modifier.size(11.dp),
                                    color = Color(0xFFC7D5E8),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    stringResource(R.string.goals_locked),
                                    color = Color(0xFFC7D5E8),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = .8.sp,
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        val unlockProgress = ContentUnlocks.progressToBusinessUnlock(nextUnlock.id, state.eraLifetimeCash)
                        EmpireProgressBar(
                            progress = unlockProgress,
                            color = EmpireColors.GoldBright,
                            height = 4.dp,
                        )
                        Spacer(Modifier.height(5.dp))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${moneyV2(state.eraLifetimeCash)} / ${moneyV2(threshold)}",
                                color = EmpireColors.GoldBright,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                "${(unlockProgress * 100).toInt().coerceIn(0, 100)}%",
                                color = EmpireColors.Cyan,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                        upcoming.firstOrNull()?.let { manager ->
                            Spacer(Modifier.height(8.dp))
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ManagerPortrait(manager.businessId, 26.dp)
                                Spacer(Modifier.width(7.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        stringResource(R.string.managers_upcoming_crew),
                                        color = EmpireColors.Cyan,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 1.1.sp,
                                    )
                                    Text(
                                        "${manager.name} · ${managerTitle(manager)}",
                                        color = EmpireColors.TextPrimary,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            EmpirePanel(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                accent = if (settings.autoInvestEnabled) EmpireColors.Cyan else EmpireColors.Gold,
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        stringResource(R.string.managers_briefing_kicker),
                        color = EmpireColors.Cyan,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.4.sp,
                    )
                    Text(
                        stringResource(R.string.managers_briefing_title),
                        color = EmpireColors.TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Black,
                    )
                    if (settings.autoInvestEnabled) {
                        listOf(
                            R.string.managers_briefing_rule_1,
                            R.string.managers_briefing_rule_2,
                            R.string.managers_briefing_rule_3,
                        ).forEach { rule ->
                            Text(
                                stringResource(rule),
                                color = EmpireColors.TextPrimary.copy(alpha = .96f),
                                fontSize = 11.5.sp,
                                lineHeight = 15.sp,
                            )
                        }
                    } else {
                        Text(
                            stringResource(R.string.managers_briefing_off),
                            color = EmpireColors.TextSecondary,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ManagerStat(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Text(
            label,
            color = EmpireColors.TextSecondary,
            fontSize = 8.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = .7.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            value,
            color = valueColor,
            fontSize = 16.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PremiumListShell(
    title: String,
    subtitle: String,
    listState: LazyListState = rememberLazyListState(),
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(16.dp, 14.dp, 16.dp, 148.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .width(3.dp)
                        .height(36.dp)
                        .background(EmpireGradients.Gold, RoundedCornerShape(2.dp))
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(title, color = EmpireColors.TextPrimary, fontSize = 25.sp, fontWeight = FontWeight.Black)
                    Text(subtitle, color = EmpireColors.TextSecondary, fontSize = 11.sp)
                }
            }
        }
        content()
    }
}
@Composable
private fun PremiumNav(selected: PremiumTab, dailyReady: Boolean, onSelect: (PremiumTab) -> Unit) {
    val haptic = rememberHapticPlayer()
    Box(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(0xF20D1C30), Color(0xFF070F1B))))
            .border(1.dp, Color.White.copy(alpha = .07f))
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            PremiumTab.entries.forEachIndexed { index, tab ->
                val active = selected == tab
                val dailyState = if (tab == PremiumTab.GOALS && dailyReady) {
                    stringResource(R.string.goals_daily_available_accessibility)
                } else null
                val shape = RoundedCornerShape(15.dp)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .background(
                            brush = if (active) {
                                Brush.verticalGradient(listOf(Color(0xFF2B2415), Color(0xFF181C24)))
                            } else {
                                Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                            },
                            shape = shape,
                        )
                        .border(
                            1.dp,
                            if (active) EmpireColors.Gold.copy(alpha = .34f) else Color.Transparent,
                            shape,
                        )
                        .clickable(role = Role.Tab) {
                            if (!active) {
                                haptic(HapticFeedbackType.TextHandleMove)
                                GameSfxBus.play(PremiumSfxCue.UI, .65f)
                            }
                            onSelect(tab)
                        }
                        .semantics {
                            this.selected = active
                            if (dailyState != null) stateDescription = dailyState
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        EmpireTabIcon(index, active)
                        Text(
                            stringResource(tab.labelRes),
                            color = if (active) EmpireColors.GoldBright else EmpireColors.TextSecondary.copy(alpha = .88f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                    if (tab == PremiumTab.GOALS && dailyReady) {
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 8.dp, end = 8.dp)
                                .size(9.dp)
                                .background(EmpireColors.GoldBright, CircleShape)
                                .border(1.5.dp, EmpireColors.Void, CircleShape)
                        )
                    }
                }
            }
        }
    }
}

private fun moneyV2(value: Double): String = EmpireNumberFormat.compact(value)

@Composable
private fun ManagerReinvestmentReadout(plan: ManagerReinvestmentPlan, cash: Double, visibilityBracket: Double) {
    Column(Modifier.fillMaxWidth().padding(top = 5.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        plan.reservedFor?.let { district ->
            val saved = minOf(cash, plan.reserve)
            val named = ContentUnlocks.isBusinessVisible(district.id, visibilityBracket)
            Text(
                if (named) stringResource(R.string.manager_reserve_named, businessName(district), moneyV2(saved), moneyV2(plan.reserve))
                else stringResource(R.string.manager_reserve_hidden, moneyV2(saved), moneyV2(plan.reserve)),
                color = EmpireColors.TextSecondary, fontSize = 11.sp,
            )
        }
        val missing = plan.missingForFirstUpgrade(cash)
        val note = when {
            plan.candidates.isEmpty() && plan.nextManualMilestone != null -> stringResource(R.string.manager_reinvestment_waiting_milestone)
            plan.candidates.isEmpty() && plan.waitingOpenings > 0 -> stringResource(R.string.manager_reinvestment_waiting_opening)
            missing != null -> stringResource(R.string.manager_reinvestment_shortfall, moneyV2(missing))
            else -> null
        }
        if (note != null) Text(note, color = EmpireColors.Cyan, fontSize = 11.sp)
    }
}
