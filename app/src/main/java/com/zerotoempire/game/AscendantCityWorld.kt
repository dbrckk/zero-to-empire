package com.zerotoempire.game

import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.delay
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.lazy.rememberLazyListState
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.sin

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
internal fun AscendantCityEmpireWorld(vm: GameViewModel, buyMode: BuyMode) {
    val state by vm.state.collectAsStateWithLifecycle()
    val visible = remember(state.businesses, state.eraLifetimeCash) { ContentUnlocks.visibleBusinesses(state) }
    var previousDistricts by remember { mutableIntStateOf(visible.size) }
    var districtUnlockPulse by remember { mutableStateOf(false) }
    val nextLocked = remember(visible, state.businesses, state.eraLifetimeCash) {
        if (visible.size < 4) ContentUnlocks.nextHiddenBusiness(state) else null
    }
    val era = EmpireEras.current(state.eraLifetimeCash)
    var showSettings by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val ascensionReady = LateGame.recommendedPrestige(state.prestigePoints, state.lifetimeCash)
    val context = LocalContext.current
    val districtMotionReduced = MotionQuality.reducedMotion(context)
    LaunchedEffect(visible.size) {
        if (visible.size > previousDistricts) {
            districtUnlockPulse = true
            delay(if (districtMotionReduced) 80L else 720L)
            districtUnlockPulse = false
        }
        previousDistricts = visible.size
    }
    val cityClock = rememberCityWorldClock(MotionQuality.reducedMotion(context))
    CompositionLocalProvider(LocalCityClock provides cityClock) {
    val orbReward by vm.goldenOrbReward.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize()) {
    LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { AscendantCompactHud(state, onOpenSettings = { showSettings = true }) }
        if (ascensionReady) {
            // The only production path to ascension used to live in an unused
            // private tab. Surface it at the top and scroll to the real card.
            item {
                EmpirePanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .clickable(role = Role.Button) {
                            val target = (listState.layoutInfo.totalItemsCount - 2).coerceAtLeast(0)
                            scope.launch { listState.animateScrollToItem(target) }
                        },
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
        item {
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
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    EraChip(era.index + 1, eraName(era))
                    EmpireStatChip(
                        label = stringResource(R.string.districts_count, visible.size, state.businesses.size),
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
                    val position = heroLotOffset(index, maxWidth, maxHeight)
                    AscendantHeroLot(
                        vm = vm,
                        business = business,
                        state = state,
                        mode = buyMode,
                        modifier = Modifier.offset(x = position.x, y = position.y),
                    )
                }
                if (nextLocked != null) {
                    val lockedIndex = visible.take(4).size.coerceIn(0, 3)
                    val position = heroLotOffset(lockedIndex, maxWidth, maxHeight)
                    AscendantLockedLot(
                        business = nextLocked,
                        eraLifetimeCash = state.eraLifetimeCash,
                        modifier = Modifier.offset(x = position.x, y = position.y),
                    )
                }
                AscendantCorePlaza(
                    state = state,
                    tap = vm::tap,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = if (maxHeight < 470.dp) 32.dp else 44.dp),
                )
                val orb by vm.goldenOrb.collectAsStateWithLifecycle()
                GoldenOrbOverlay(
                    orb = orb,
                    onClaim = vm::claimGoldenOrb,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        // Make the economy playable without hunting through a long district list.
        // Quotes and purchases use the same ViewModel path as every business lot.
        item {
            val nextInvestment = visible.mapNotNull { business ->
                val quote = vm.bulkQuote(business.id, buyMode)
                if (quote.count > 0 && quote.cost.isFinite() && quote.cost > 0.0) business to quote else null
            }.minByOrNull { (_, quote) -> quote.cost }
            nextInvestment?.let { (business, quote) ->
                val canBuy = state.cash >= quote.cost
                val waitLabel = if (!canBuy && state.incomePerSecond > 0.0 && state.incomePerSecond.isFinite()) {
                    val remaining = (quote.cost - state.cash).coerceAtLeast(0.0)
                    val seconds = remaining / state.incomePerSecond
                    when {
                        !seconds.isFinite() -> stringResource(R.string.keep_earning)
                        seconds < 60.0 -> stringResource(R.string.lt_one_min)
                        seconds < 3600.0 -> stringResource(R.string.eta_min, kotlin.math.ceil(seconds / 60.0).toLong())
                        seconds < 86400.0 -> stringResource(R.string.eta_hr, kotlin.math.ceil(seconds / 3600.0).toLong())
                        else -> stringResource(R.string.eta_days, kotlin.math.ceil(seconds / 86400.0).toLong())
                    }
                } else {
                    null
                }
                EmpirePanel(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp)
                        .clickable(enabled = canBuy, role = Role.Button) { vm.buyBulk(business.id, buyMode) },
                    shape = RoundedCornerShape(18.dp),
                    accent = if (canBuy) EmpireColors.Gold else EmpireColors.Cyan,
                    strong = canBuy,
                    shimmer = canBuy,
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                stringResource(R.string.next_investment),
                                color = EmpireColors.Gold,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.4.sp,
                            )
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    businessName(business),
                                    color = EmpireColors.TextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    stringResource(R.string.lot_level_range, business.level, business.level + quote.count),
                                    color = EmpireColors.Cyan,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }
                            waitLabel?.let {
                                Text(it, color = EmpireColors.Cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            if (GameEconomy.isOneBuyFromMilestone(business.level)) {
                                val nextMilestone = GameEconomy.nextMilestoneLevel(business.level) ?: (business.level + 1)
                                Text(
                                    stringResource(
                                        R.string.lot_milestone_next,
                                        GameEconomy.milestoneMultiplier(nextMilestone).toInt().coerceAtLeast(2),
                                        nextMilestone,
                                    ),
                                    color = EmpireColors.Cyan,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            moneyV2(quote.cost),
                            color = EmpireColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                        )
                        Spacer(Modifier.width(8.dp))
                        if (canBuy) {
                            EmpireBuyTag(text = stringResource(R.string.buy_plus, quote.count), enabled = true)
                        } else {
                            Text(
                                stringResource(R.string.save_for_plus, quote.count),
                                color = EmpireColors.TextSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
        // Keep the live-event bar below the fold after the era-2 reveal swipe,
        // so the Next Investment card is not followed by a sliced banner.
        item { Spacer(Modifier.height(28.dp)) }
        item { EmpirePulseBar(state, showBoost = false) }
        item { PurchaseModeRailWorld(vm, buyMode) }
        item {
            EmpireSectionHeader(
                title = stringResource(R.string.district_network),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        visible.drop(4).forEach { business -> item(key = business.id) { AscendantWorldLot(vm, business, state, buyMode, business.id) } }
        item { AscensionAdvisor(state, Modifier.padding(horizontal = 14.dp)) }
        item { Box(Modifier.padding(horizontal = 14.dp)) { PremiumAscensionCard(vm, state) } }
        item { Spacer(Modifier.height(268.dp)) }
    }
    GoldenOrbRewardBanner(
        reward = orbReward,
        modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(top = if (listState.firstVisibleItemIndex == 0) 210.dp else 12.dp),
    )
    if (districtUnlockPulse) {
        Box(
            Modifier
                .fillMaxSize()
                .background(EmpireColors.GoldBright.copy(alpha = if (districtMotionReduced) .05f else .11f)),
        )
    }
    }
    }
    if (showSettings) SettingsDialog(vm = vm, state = state, onDismiss = { showSettings = false })
}

@Composable
private fun AscendantCompactHud(state: GameState, onOpenSettings: () -> Unit) {
    val settingsLabel = stringResource(R.string.hud_settings)
    val multiplier = state.permanentIncomeMultiplier * state.boostMultiplier * state.eventMultiplier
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
                IncomeRateChip(
                    incomePerSecond = state.incomePerSecond,
                    modifier = Modifier.weight(1f),
                )
                EmpireStatChip(
                    label = "◆ ${state.gems}",
                    accent = EmpireColors.Violet,
                    modifier = Modifier.weight(1f),
                )
                EmpireStatChip(
                    label = "×${String.format(java.util.Locale.US, "%.1f", multiplier)}",
                    accent = EmpireColors.GoldBright,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun MilestoneHint(level: Int, compact: Boolean = false) {
    val next = GameEconomy.nextMilestoneLevel(level) ?: return
    val previous = GameEconomy.milestoneLevelsUpTo(level).lastOrNull() ?: 0
    val span = (next - previous).coerceAtLeast(1)
    val progress = ((level - previous).toFloat() / span).coerceIn(0f, 1f)
    val multiplier = GameEconomy.milestoneMultiplier(next)
    val nearSpike = progress >= .80f
    val oneAway = GameEconomy.isOneBuyFromMilestone(level)
    val context = LocalContext.current
    val reduced = MotionQuality.reducedMotion(context)
    val clock = LocalCityClock.current
    val shimmer = if (oneAway && !reduced && clock != null) {
        .62f + .38f * (0.5f + 0.5f * sin(clock.smoothFrame.value * .11f))
    } else {
        1f
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 2.dp)) {
        Text(
            stringResource(
                R.string.lot_milestone_next,
                multiplier.toInt().coerceAtLeast(2),
                next,
            ),
            color = (if (oneAway || nearSpike) EmpireColors.Cyan else EmpireColors.GoldBright).copy(alpha = shimmer),
            fontSize = if (compact) 8.sp else 8.5.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        EmpireProgressBar(
            progress = progress.coerceAtLeast(if (progress <= 0f) .04f else progress),
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (nearSpike) {
                        Modifier.border(1.dp, EmpireColors.Cyan.copy(alpha = .55f), RoundedCornerShape(50))
                    } else {
                        Modifier
                    },
                ),
            color = if (nearSpike) EmpireColors.Cyan else EmpireColors.GoldBright,
            trackColor = EmpireColors.TrackEmpty,
            height = if (compact) 2.5.dp else 3.dp,
        )
    }
}

@Composable
private fun IncomeRateChip(incomePerSecond: Double, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val reduced = MotionQuality.reducedMotion(context)
    var lastIncome by remember { mutableDoubleStateOf(incomePerSecond) }
    var pulse by remember { mutableStateOf(false) }
    LaunchedEffect(incomePerSecond) {
        if (incomePerSecond > lastIncome + 0.0001) pulse = true
        lastIncome = incomePerSecond
        if (pulse) {
            delay(if (reduced) 80L else 420L)
            pulse = false
        }
    }
    val scale = if (pulse && !reduced) 1.06f else 1f
    EmpireStatChip(
        label = "+${moneyV2(incomePerSecond)}/s",
        accent = if (pulse) EmpireColors.GoldBright else EmpireColors.Success,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
    )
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
    val displayedFrame = reviewWorldFrame ?: activeClock.worldFrame.value
    val mood = rememberCityMood(state)
    val prosperity = state?.let { current ->
        (current.businesses.count { it.level > 0 }.toFloat() / 14f).coerceIn(0f, 1f)
    } ?: 0f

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
        val boosted = (state?.boostMultiplier ?: 1.0) > 1.01 || (state?.eventMultiplier ?: 1.0) > 1.01
        PaintedSkylineLayer(
            eraIndex = eraIndex,
            clock = activeClock,
            modifier = Modifier.fillMaxSize(),
            boosted = boosted,
        )
        Canvas(Modifier.fillMaxSize()) {
            val horizon = size.height * CitySceneLayout.HORIZON_Y
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        atmosphere.skyBottom.copy(alpha = .28f),
                        Color.Transparent,
                    ),
                    startY = horizon - size.height * .04f,
                    endY = horizon + size.height * .16f,
                ),
                topLeft = Offset(0f, horizon - size.height * .04f),
                size = Size(size.width, size.height * .20f),
            )
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color(0x66101824)),
                    startY = size.height * .72f,
                    endY = size.height,
                ),
                topLeft = Offset(0f, size.height * .72f),
                size = Size(size.width, size.height * .28f),
            )
        }
        CityGroundLayer(eraIndex, Modifier.fillMaxSize())
        LivingAvenueLife(
            eraIndex = eraIndex,
            clock = activeClock,
            modifier = Modifier.fillMaxSize(),
            boosted = boosted,
        )
        ReviewedTerrainLayer(eraIndex, Modifier.fillMaxSize(), visibleLotCount = heroLotCount)
        LivingDistrictLayer(
            state = state,
            clock = activeClock,
            mood = mood,
            modifier = Modifier.fillMaxSize(),
        )
        StreetLampGlow(eraIndex, activeClock, Modifier.fillMaxSize(), boosted = boosted)
        ReviewedMachineLayer(eraIndex, Modifier.fillMaxSize())
        ReviewedCharacterLayer(
            eraIndex = eraIndex,
            worldFrame = displayedFrame,
            reducedMotion = displayedReducedMotion,
            modifier = Modifier.fillMaxSize(),
            roleFilter = reviewRoleFilter,
            actionOverride = reviewActionOverride,
            mood = mood,
            smoothFrame = activeClock.smoothFrame,
        )
        ReviewedWorldTraffic(
            worldFrame = displayedFrame,
            reducedMotion = displayedReducedMotion,
            modifier = Modifier.fillMaxSize(),
            smoothFrame = activeClock.smoothFrame,
            eraIndex = eraIndex,
            activeDistricts = state?.let { ContentUnlocks.visibleBusinesses(it).size } ?: heroLotCount,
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

private val HERO_LOT_WIDTH = 90.dp

private fun heroLotOffset(
    index: Int,
    stageWidth: Dp,
    stageHeight: Dp,
): DpOffset {
    val slot = CitySceneLayout.heroLots[index.coerceIn(0, CitySceneLayout.heroLots.lastIndex)]
    val x = (stageWidth * slot.x - HERO_LOT_WIDTH / 2)
        .coerceIn(4.dp, (stageWidth - HERO_LOT_WIDTH - 4.dp).coerceAtLeast(4.dp))
    val topInset = if (stageHeight < 470.dp) 72.dp else 84.dp
    val coreReserve = if (stageHeight < 470.dp) 160.dp else 176.dp
    val rowGap = 10.dp
    val usable = (stageHeight - topInset - coreReserve).coerceAtLeast(208.dp)
    val rowStep = ((usable - rowGap) / 2f).coerceAtLeast(108.dp)
    val row = if (index < 2) 0 else 1
    val y = (topInset + rowStep * row + rowGap * row)
        .coerceAtMost((stageHeight - coreReserve - 104.dp).coerceAtLeast(topInset))
    return DpOffset(x, y)
}

@Composable
private fun AscendantHeroLot(
    vm: GameViewModel,
    business: Business,
    state: GameState,
    mode: BuyMode,
    modifier: Modifier,
) {
    val quote = vm.bulkQuote(business.id, mode)
    val affordable = quote.count > 0 && state.cash >= quote.cost
    val unlocked = business.level > 0
    val active = unlocked || affordable
    val costQuote = if (quote.count > 0) quote else vm.bulkQuote(business.id, BuyMode.X1)
    val accent = if (affordable) EmpireColors.Gold else if (unlocked) EmpireColors.Cyan else EmpireColors.TextSecondary
    val clock = LocalCityClock.current
    val motionReduced = MotionQuality.reducedMotion(LocalContext.current)
    val haptic = rememberHapticPlayer()
    val lotInteraction = remember { MutableInteractionSource() }
    val lotPressed by lotInteraction.collectIsPressedAsState()
    val invitePulse = if (!motionReduced && affordable && clock != null) {
        1f + .016f * (0.5f + 0.5f * sin(clock.smoothFrame.value * .07f))
    } else {
        1f
    }
    val pressScale = if (lotPressed && affordable && !motionReduced) .96f else 1f
    var previousLevel by remember { mutableIntStateOf(business.level) }
    var milestoneFlash by remember { mutableStateOf(false) }
    var purchaseBounce by remember { mutableStateOf(false) }
    LaunchedEffect(business.level) {
        if (business.level > previousLevel) {
            if (!motionReduced) {
                purchaseBounce = true
            }
            val crossed = GameEconomy.milestoneLevelsUpTo(business.level).any { it in (previousLevel + 1)..business.level }
            if (crossed) {
                milestoneFlash = true
                delay(720)
                milestoneFlash = false
            } else if (purchaseBounce) {
                delay(180)
            }
            purchaseBounce = false
        }
        previousLevel = business.level
    }
    val bounceScale by animateFloatAsState(
        targetValue = if (purchaseBounce) 1.035f else 1f,
        label = "heroPurchaseBounce",
    )
    val oneAway = GameEconomy.isOneBuyFromMilestone(business.level)
    val milestonePulse = if (oneAway && !motionReduced && clock != null) {
        .55f + .45f * (0.5f + 0.5f * sin(clock.smoothFrame.value * .10f))
    } else {
        1f
    }
    EmpirePanel(
        modifier = modifier
            .width(HERO_LOT_WIDTH)
            .graphicsLayer {
                scaleX = invitePulse * pressScale * bounceScale
                scaleY = invitePulse * pressScale * bounceScale
            }
            .clickable(
                enabled = affordable,
                interactionSource = lotInteraction,
                indication = null,
                role = Role.Button,
            ) {
                haptic(HapticFeedbackType.LongPress)
                vm.buyBulk(business.id, mode)
            },
        shape = RoundedCornerShape(16.dp),
        accent = if (milestoneFlash || oneAway) EmpireColors.GoldBright else accent,
        strong = true,
        translucent = active,
        shimmer = oneAway && affordable,
    ) {
        if (milestoneFlash || oneAway) {
            Box(
                Modifier
                    .matchParentSize()
                    .border(
                        if (oneAway) 1.6.dp else 2.dp,
                        EmpireColors.GoldBright.copy(alpha = if (oneAway) .55f + .40f * milestonePulse else .92f),
                        RoundedCornerShape(16.dp),
                    ),
            )
        }
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val baseY = size.height * .82f
                    drawOval(
                        color = Color.Black.copy(alpha = if (active) .40f else .26f),
                        topLeft = Offset(size.width * .12f, baseY),
                        size = Size(size.width * .76f, size.height * .15f),
                    )
                    val pulse = if (motionReduced || clock == null) {
                        1f
                    } else {
                        .78f + .22f * (0.5f + 0.5f * sin(clock.smoothFrame.value * .035f))
                    }
                    val glow = when {
                        affordable -> EmpireColors.GoldBright.copy(alpha = .30f)
                        unlocked -> EmpireColors.Cyan.copy(alpha = .18f)
                        else -> EmpireColors.TextSecondary.copy(alpha = .14f)
                    }.let { it.copy(alpha = it.alpha * pulse) }
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(glow, Color.Transparent),
                            center = Offset(size.width * .5f, size.height * .62f),
                            radius = size.width * .56f,
                        ),
                        topLeft = Offset(size.width * .02f, size.height * .20f),
                        size = Size(size.width * .96f, size.height * .76f),
                    )
                }
                Box(Modifier.alpha(if (active) 1f else .92f)) {
                    WorldBusinessVisual(business.id, business.level, if (active) 34.dp else 30.dp)
                }
                if (business.id in state.hiredManagerIds) {
                    val managerName = Managers.catalog.firstOrNull { it.businessId == business.id }?.name.orEmpty()
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .background(EmpireColors.Void.copy(alpha = .92f), RoundedCornerShape(50))
                            .border(1.dp, EmpireColors.Gold.copy(alpha = .68f), RoundedCornerShape(50))
                            .padding(start = 2.dp, end = 3.dp, top = 0.dp, bottom = 0.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ManagerPortrait(business.id, 10.dp)
                        Spacer(Modifier.width(2.dp))
                        Text(
                            managerName,
                            color = EmpireColors.GoldBright,
                            fontSize = 6.5.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.width(2.dp))
                        Text(
                            stringResource(R.string.lot_auto_badge),
                            color = EmpireColors.Cyan,
                            fontSize = 6.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                        )
                    }
                }
                if (!active && quote.count > 0) {
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(EmpireColors.Gold.copy(alpha = .16f))
                            .border(1.dp, EmpireColors.Gold.copy(alpha = .62f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("+", color = EmpireColors.GoldBright, fontSize = 12.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
            Text(
                businessName(business),
                color = if (active) EmpireColors.TextPrimary else EmpireColors.TextPrimary.copy(alpha = .92f),
                fontSize = 9.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
            Spacer(Modifier.height(1.dp))
            MilestoneHint(level = business.level, compact = true)
            Spacer(Modifier.height(1.dp))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    stringResource(R.string.lot_level, business.level),
                    color = if (unlocked) EmpireColors.Cyan else Color(0xFFE4EEF8),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .background(
                            if (unlocked) EmpireColors.Cyan.copy(alpha = .16f) else Color.White.copy(alpha = .08f),
                            RoundedCornerShape(6.dp),
                        )
                        .padding(horizontal = 3.dp, vertical = 1.dp),
                )
                if (affordable && quote.count > 0) {
                    HeroBuyTag(
                        count = quote.count,
                        cost = moneyV2(quote.cost),
                        enabled = true,
                        shimmer = !motionReduced && clock != null,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            if (!(affordable && quote.count > 0)) {
                val needCost = when {
                    quote.count > 0 -> quote.cost
                    costQuote.count > 0 -> costQuote.cost
                    else -> business.nextCost
                }.coerceAtLeast(0.0)
                Text(
                    if (needCost > 0.0) {
                        stringResource(R.string.lot_need_cash, moneyV2(needCost))
                    } else {
                        stringResource(R.string.lot_maxed)
                    },
                    color = if (needCost > 0.0) EmpireColors.Warning else EmpireColors.Cyan,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().padding(top = 1.dp),
                )
            }
        }
        PurchaseDeltaBurst(
            level = business.level,
            enabled = true,
            milestoneOnly = false,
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
    shimmer: Boolean = false,
) {
    val shape = RoundedCornerShape(10.dp)
    val clock = LocalCityClock.current
    val shine = if (shimmer && clock != null) {
        .28f + .18f * (0.5f + 0.5f * sin(clock.smoothFrame.value * .06f))
    } else {
        .35f
    }
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (enabled) EmpireGradients.Gold else EmpireGradients.GoldDisabled)
            .border(1.dp, if (enabled) Color.White.copy(alpha = shine) else Color.White.copy(alpha = .06f), shape)
            .padding(horizontal = 4.dp, vertical = 2.dp),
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
private fun AscendantLockedLot(
    business: Business,
    eraLifetimeCash: Double,
    modifier: Modifier = Modifier,
) {
    val threshold = ContentUnlocks.thresholdForBusiness(business.id)
    val unlockProgress = if (threshold.isFinite() && threshold > 0.0) (eraLifetimeCash / threshold).toFloat().coerceIn(0f, 1f) else 0f
    EmpirePanel(
        modifier = modifier.width(HERO_LOT_WIDTH),
        shape = RoundedCornerShape(16.dp),
        accent = EmpireColors.Gold.copy(alpha = .72f),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 3.dp, vertical = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.alpha(.80f)) {
                    WorldBusinessVisual(business.id, 0, 34.dp)
                }
                HeroLotLockBadge(Modifier.align(Alignment.TopEnd).size(18.dp))
            }
            Text(
                businessName(business),
                color = EmpireColors.TextPrimary,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                MetaSprite(MetaSpriteKind.CASH, 12.dp)
                Text(
                    moneyV2(threshold),
                    color = EmpireColors.GoldBright,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(3.dp))
            EmpireProgressBar(
                progress = unlockProgress.coerceAtLeast(if (unlockProgress <= 0f) .04f else unlockProgress),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 5.dp),
                color = EmpireColors.GoldBright,
                trackColor = EmpireColors.TrackEmpty,
                height = 6.dp,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                stringResource(R.string.lot_unlock_lifetime),
                color = EmpireColors.GoldBright,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = .4.sp,
            )
            Text(
                stringResource(R.string.lot_unlock_progress, moneyV2(eraLifetimeCash), moneyV2(threshold)),
                color = Color(0xFFF4F8FC),
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AscendantWorldLot(vm: GameViewModel, business: Business, state: GameState, mode: BuyMode, row: Int) {
    val quote = vm.bulkQuote(business.id, mode)
    val affordable = quote.count > 0 && state.cash >= quote.cost
    val income = state.businessIncome(business) * state.permanentIncomeMultiplier * state.boostMultiplier * state.eventMultiplier
    val alignRight = row % 2 != 0
    val haptic = rememberHapticPlayer()
    val unlocked = business.level > 0
    val oneAway = GameEconomy.isOneBuyFromMilestone(business.level)
    val motionReduced = MotionQuality.reducedMotion(LocalContext.current)
    val clock = LocalCityClock.current
    val milestonePulse = if (oneAway && !motionReduced && clock != null) {
        .55f + .45f * (0.5f + 0.5f * sin(clock.smoothFrame.value * .10f))
    } else {
        1f
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        horizontalArrangement = if (alignRight) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically
    ) {
        EmpirePanel(
            modifier = Modifier
                .fillMaxWidth(.96f)
                .clickable(enabled = affordable, role = Role.Button) {
                    haptic(if (quote.count >= 25) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove)
                    vm.buyBulk(business.id, mode)
                },
            shape = RoundedCornerShape(18.dp),
            accent = if (oneAway || affordable) EmpireColors.Gold else Color.White,
            strong = affordable || oneAway,
            shimmer = oneAway && affordable,
        ) {
            if (oneAway) {
                Box(
                    Modifier
                        .matchParentSize()
                        .border(
                            1.6.dp,
                            EmpireColors.GoldBright.copy(alpha = .50f + .42f * milestonePulse),
                            RoundedCornerShape(18.dp),
                        ),
                )
            }
            Row(Modifier.padding(horizontal = 10.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier
                            .size(68.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(EmpireColors.Void.copy(alpha = .28f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.alpha(if (unlocked || affordable) 1f else .72f)) {
                            WorldBusinessVisual(business.id, business.level, 64.dp)
                        }
                    }
                    if (!unlocked && !affordable) {
                        HeroLotLockBadge(Modifier.align(Alignment.TopEnd).size(18.dp))
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        businessName(business),
                        color = EmpireColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        stringResource(R.string.lot_level_income, business.level, moneyV2(income)),
                        color = EmpireColors.Cyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    MilestoneHint(level = business.level)
                }
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (quote.count > 0) {
                        EmpireBuyTag(text = "+${quote.count}", enabled = affordable)
                        Text(
                            moneyV2(quote.cost),
                            color = EmpireColors.TextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    } else {
                        Text(
                            stringResource(if (business.nextCost > 0.0) R.string.goals_locked else R.string.lot_maxed),
                            color = EmpireColors.TextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                        )
                    }
                }
            }
            PurchaseDeltaBurst(
                level = business.level,
                enabled = true,
                milestoneOnly = business.id in state.hiredManagerIds,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun AscendantCorePlaza(state: GameState, tap: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val haptic = rememberHapticPlayer()
    val coreLabel = stringResource(R.string.power_core_desc, moneyV2(state.tapValue))
    val coreIndex = EmpireEras.current(state.eraLifetimeCash).index.coerceIn(0, 6)
    val coreResource = CORE_ERA_SPRITES[coreIndex]
    val coreSprite = remember(coreResource) {
        SpriteSheets.bitmap(context, coreResource)
    }
    val motionEnabled = !MotionQuality.reducedMotion(context)
    val cityClock = LocalCityClock.current
    var cyanFrame by remember { mutableIntStateOf(0) }
    var tapSerial by remember { mutableIntStateOf(0) }
    var combo by remember { mutableIntStateOf(0) }
    var lastTapAt by remember { mutableStateOf(0L) }
    val cyanPulseSheet = remember {
        SpriteSheets.bitmap(context, R.drawable.zte_fx_05_final)
    }
    LaunchedEffect(motionEnabled) {
        if (!motionEnabled) {
            cyanFrame = 3
        } else {
            while (true) {
                for (frame in 0 until 8) {
                    cyanFrame = frame
                    delay(110)
                }
                delay(440)
            }
        }
    }
    Column(
        modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(100.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(92.dp).background(
                    Brush.radialGradient(
                        listOf(EmpireColors.GoldBright.copy(alpha = .32f), EmpireColors.Cyan.copy(alpha = .10f), Color.Transparent)
                    ),
                    CircleShape,
                )
            )
            Canvas(Modifier.size(100.dp)) {
                val live = if (motionEnabled) (cityClock?.smoothFrame?.value ?: 0f) else 0f
                val breath = .55f + .45f * (0.5f + 0.5f * sin(live * .08f))
                drawCircle(
                    color = EmpireColors.Cyan.copy(alpha = .16f * breath),
                    radius = size.minDimension * (.46f + .03f * breath),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = size.minDimension * .018f),
                )
                drawCircle(
                    color = EmpireColors.GoldBright.copy(alpha = .22f * breath),
                    radius = size.minDimension * (.38f + .02f * breath),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = size.minDimension * .012f),
                )
                if (state.boostMultiplier > 1.01 || state.eventMultiplier > 1.01) {
                    val ripple = if (motionEnabled) (live * .045f) % 1f else .35f
                    drawCircle(
                        color = EmpireColors.GoldBright.copy(alpha = .42f * (1f - ripple) * breath),
                        radius = size.minDimension * (.28f + ripple * .22f),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = size.minDimension * .018f),
                    )
                    drawCircle(
                        color = Color(0xFFFFE08A).copy(alpha = .24f * breath),
                        radius = size.minDimension * .44f,
                    )
                    drawCircle(
                        color = EmpireColors.Gold.copy(alpha = .16f * breath),
                        radius = size.minDimension * (.50f + .02f * breath),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = size.minDimension * .010f),
                    )
                }
                if (motionEnabled && combo >= 2) {
                    val heat = ((combo - 1).coerceAtMost(7) / 7f)
                    drawCircle(
                        color = EmpireColors.GoldBright.copy(alpha = .18f + .16f * heat),
                        radius = size.minDimension * (.34f + .08f * heat),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = size.minDimension * (.012f + .008f * heat)),
                    )
                }
            }
            Canvas(Modifier.size(86.dp)) {
                val frame = cyanFrame.coerceIn(0, 7)
                val side = minOf(size.width, size.height).toInt()
                drawImage(
                    image = cyanPulseSheet,
                    srcOffset = IntOffset((frame % 4) * 128, (frame / 4) * 128),
                    srcSize = IntSize(128, 128),
                    dstOffset = IntOffset(((size.width - side) / 2f).toInt(), ((size.height - side) / 2f).toInt()),
                    dstSize = IntSize(side, side),
                )
            }
            PowerCoreTapImpact(
                serial = tapSerial,
                eraIndex = coreIndex,
                modifier = Modifier.size(108.dp),
            )
            Box(
                Modifier
                    .size(82.dp)
                    .border(
                        width = 1.4.dp,
                        brush = Brush.sweepGradient(
                            listOf(EmpireColors.GoldBright, EmpireColors.Cyan, EmpireColors.Gold.copy(alpha = .55f), EmpireColors.GoldBright)
                        ),
                        shape = CircleShape,
                    )
            )
            val coreInteraction = remember { MutableInteractionSource() }
            val corePressed by coreInteraction.collectIsPressedAsState()
            val corePressScale by animateFloatAsState(
                if (corePressed && motionEnabled) .94f else 1f,
                label = "powerCorePress",
            )
            EmpirePanel(
                modifier = Modifier
                    .size(76.dp)
                    .graphicsLayer {
                        scaleX = corePressScale
                        scaleY = corePressScale
                    }
                    .semantics { contentDescription = coreLabel }
                    .clickable(
                        interactionSource = coreInteraction,
                        indication = null,
                        role = Role.Button,
                    ) {
                        val now = System.currentTimeMillis()
                        combo = if (now - lastTapAt < 700L) (combo + 1).coerceAtMost(8) else 1
                        lastTapAt = now
                        haptic(if (combo >= 4) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove)
                        tapSerial += 1
                        tap()
                    },
                shape = CircleShape,
                accent = EmpireColors.GoldBright,
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(62.dp).offset(y = (-2).dp)) {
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
            EmpireTapBurst(
                serial = tapSerial,
                text = "+${moneyV2(state.tapValue)}",
                accent = EmpireColors.GoldBright,
                modifier = Modifier.align(Alignment.TopCenter).size(108.dp),
            )
        }
        Spacer(Modifier.height(4.dp))
        EmpirePanel(
            shape = RoundedCornerShape(10.dp),
            accent = EmpireColors.GoldBright,
        ) {
            Text(
                stringResource(R.string.power_core_label, moneyV2(state.tapValue)),
                Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                color = EmpireColors.GoldBright,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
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
        BuyMode.MAX to stringResource(R.string.buy_mode_max),
    )
    EmpirePanel(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        shape = RoundedCornerShape(16.dp),
        accent = EmpireColors.Cyan,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            modes.forEach { (mode, label) ->
                val active = mode == selected
                val shape = RoundedCornerShape(12.dp)
                val chipInteraction = remember { MutableInteractionSource() }
                val chipPressed by chipInteraction.collectIsPressedAsState()
                val chipScale by animateFloatAsState(if (chipPressed) .94f else 1f, label = "buyModePress")
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .graphicsLayer {
                            scaleX = chipScale
                            scaleY = chipScale
                        }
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
                        .clickable(
                            interactionSource = chipInteraction,
                            indication = null,
                            role = Role.RadioButton,
                        ) {
                            haptic(HapticFeedbackType.TextHandleMove)
                            vm.setBuyMode(mode)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        color = if (active) EmpireColors.GoldBright else Color(0xFFE4EEF8),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
            }
        }
    }
}
