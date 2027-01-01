package com.zerotoempire.game

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.abs

private data class CityVisualState(val era: EmpireEra, val visible: List<Business>)

private class EmpireSelectionState(selectedId: MutableIntState) {
    var selected by selectedId
    var choosingMode by mutableStateOf(false)
    var expanded by mutableStateOf(false)
    var ascension by mutableStateOf(false)
    var settings by mutableStateOf(false)

    fun move(delta: Int, count: Int) {
        selected = Math.floorMod(selected + delta, count)
    }
}

@Composable
internal fun CityHorizon(era: Int, reduced: Boolean) {
    Crossfade(era, animationSpec = tween(if (reduced) 0 else 1500), label = "city horizon") { index ->
        Image(painterResource(CityArt.horizons[index]), null,
            Modifier.fillMaxWidth().fillMaxHeight(.46f), contentScale = ContentScale.Crop)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AscendantCityEmpireWorld(vm: GameViewModel, buyMode: BuyMode, selectedId: MutableIntState) {
    val state by vm.state.collectAsStateWithLifecycle()
    val panel by vm.dynastyPage.collectAsStateWithLifecycle()
    val away by vm.offlineReward.collectAsStateWithLifecycle()
    val commerce by vm.inCommerce.collectAsStateWithLifecycle()
    val era = EmpireEras.current(state.eraLifetimeCash)
    val visible = ContentUnlocks.visibleBusinesses(state)
    val city = remember(visible, era) {
        CityVisualState(era, visible)
    }
    val selection = remember(selectedId) { EmpireSelectionState(selectedId) }
    val business = city.visible.getOrNull(selection.selected) ?: city.visible.first()
    LaunchedEffect(city.visible.size) { selection.selected = business.id }
    val quality = state.campaign.quality
    val delay = when (quality) {
        GraphicsQuality.LOW -> 50L
        GraphicsQuality.STANDARD -> 32L
        GraphicsQuality.HIGH -> 16L
        GraphicsQuality.AUTO -> if (Runtime.getRuntime().availableProcessors() <= 4) 33L else 16L
    }
    val obscured = panel >= 0 || away != null || selection.expanded || selection.settings || selection.choosingMode || commerce
    val clock = rememberCityWorldClock(MotionQuality.reducedMotion(LocalContext.current) || obscured,
        frameDelay = delay, adaptive = quality == GraphicsQuality.AUTO)
    CompositionLocalProvider(LocalCityClock provides clock) {
        Column(Modifier.fillMaxSize()) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val viewport = maxHeight
                var goalHeight by remember { mutableIntStateOf(0) }
                val occupied = with(androidx.compose.ui.platform.LocalDensity.current) { goalHeight.toDp() }
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    Box(Modifier.onSizeChanged { goalHeight = it.height }) { JourneyGoal(vm, state) }
                    DistrictScene(vm, state, city, selection, business, clock,
                        Modifier.fillMaxWidth().height(CitySceneLayout.stageHeight(viewport - occupied)))
                }
            }
            Column(Modifier.heightIn(max = 164.dp)
                .verticalScroll(rememberScrollState())) {
                DistrictPurchase(vm, business, state, city.visible.size, buyMode, selection)
            }
        }
    }
    val celebration by vm.celebration.collectAsStateWithLifecycle()
    LaunchedEffect(celebration, away) {
        if (celebration != null || away != null) {
            selection.expanded = false
            selection.choosingMode = false
        }
    }
    if (selection.choosingMode) {
        PurchaseModeSheet(state, business, buyMode, onSelect = {
            vm.setBuyMode(it)
            selection.choosingMode = false
        }, dismiss = { selection.choosingMode = false })
    }
    if (selection.settings) SettingsDialog(vm, state) { selection.settings = false }
    if (selection.expanded) {
        ModalBottomSheet(onDismissRequest = { selection.expanded = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = EmpireColors.DeepSpace, contentColor = EmpireColors.TextPrimary) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp),verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { selection.ascension = false }) {
                    Text(campaignText("Commerces","Businesses"), color = EmpireColors.Cyan)
                }
                TextButton(onClick = { selection.ascension = true }) {
                    Text(stringResource(R.string.ascension_label),color = EmpireColors.Gold)
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { selection.expanded = false }) { Text("×",fontSize = 24.sp) }
            }
            if (selection.ascension) {
                LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                    item { AscensionAdvisor(state) }
                    item { PremiumAscensionCard(vm, state) }
                }
            } else {
                PurchaseModeRailWorld(vm, buyMode)
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    item { EmpirePulseBar(state) }
                    items(city.visible, key = { it.id }) { b ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            val locate = campaignText("Localiser","Locate") + " " + businessName(b)
                            Box(Modifier.weight(1f)) { AscendantWorldLot(vm, b, state, buyMode, b.id) }
                            IconButton(onClick = {
                                selection.selected = b.id
                                selection.expanded = false
                            },modifier = Modifier.semantics { contentDescription = locate }) { Text("◎",fontSize = 22.sp) }
                        }
                    }
                    ContentUnlocks.nextHiddenBusiness(state)?.let { next ->
                        item {
                            Text(businessName(next) + " · " + EmpireNumberFormat.money(ContentUnlocks.thresholdForBusiness(next.id)),
                                Modifier.padding(16.dp),color = EmpireColors.TextSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DistrictScene(vm: GameViewModel, state: GameState, city: CityVisualState,
    selection: EmpireSelectionState, business: Business, clock: CityWorldClock, modifier: Modifier) {
    val district = city.visible.drop((business.id / 4) * 4).take(4)
    val count = city.visible.size
    BoxWithConstraints(modifier.clipToBounds().pointerInput(count) {
        var distance = 0f
        detectHorizontalDragGestures(onDragStart = { distance = 0f }, onDragEnd = {
            if (abs(distance) > 48.dp.toPx()) selection.move(if (distance < 0) 1 else -1, count)
        }) { _, delta -> distance += delta }
    }) {
        AscendantCityStage(city.era.index, Modifier.fillMaxSize(), state, clock, district.size)
        if (!clock.reducedMotion && state.campaign.quality != GraphicsQuality.LOW) {
            val serial by vm.manualPurchaseCue.collectAsStateWithLifecycle()
            DistrictDelivery(city.era.index, serial, Modifier.fillMaxSize())
        }
        val width = maxWidth
        val height = maxHeight
        val side = minOf(width * .32f, height * .32f)
        district.forEachIndexed { index, b ->
            val selected = business.id == b.id
            val (x, y) = CitySceneLayout.heroLots[index]
            val label = businessName(b)
            key(b.id) {
                Box(Modifier.offset(width * x - side / 2, height * y - side / 2).size(side)
                    .background(Brush.radialGradient(listOf(
                        if (selected) EmpireColors.Gold.copy(.42f) else Color.Black.copy(.35f), Color.Transparent)))
                    .selectable(selected, role = Role.Button, onClick = { selection.selected = b.id })
                    .semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
                    Crossfade(b.level > 0, animationSpec = tween(if (clock.reducedMotion) 0 else 480),
                        label = "construction") { opened ->
                        if (opened) WorldBusinessVisual(b.id, b.level, side * .88f)
                        else Box(Modifier.size(side), contentAlignment = Alignment.Center) {
                            StreetDetail(city.era.index, true, Modifier.size(side * .8f))
                            canonicalBusinessRasterRes(b.id, 1)?.let { image ->
                                Image(painterResource(image), null,
                                    Modifier.align(Alignment.TopEnd).size(side * .47f)
                                        .background(EmpireColors.Void.copy(.82f), CircleShape).padding(2.dp))
                            }
                        }
                    }
                    if (selected && b.level > 0 && side >= 82.dp) {
                        StreetDetail(city.era.index, false, Modifier.align(Alignment.BottomStart).size(side * .34f))
                    }
                    if (b.id == 0 && b.level > 0 && state.campaign.quality != GraphicsQuality.LOW) {
                        CoffeeSteam(clock)
                    }
                    androidx.compose.animation.AnimatedVisibility(
                        visible = b.id in state.hiredManagerIds, modifier = Modifier.align(Alignment.TopEnd),
                        enter = androidx.compose.animation.fadeIn(tween(if (clock.reducedMotion) 0 else 450)),
                        exit = androidx.compose.animation.ExitTransition.None
                    ) { ManagerPortrait(b.id, 26.dp) }
                    Text(if (b.level == 0) "+" else "LV ${b.level}",Modifier.align(Alignment.BottomCenter)
                        .background(if (selected) EmpireColors.Gold else EmpireColors.Void, RoundedCornerShape(8.dp))
                        .padding(horizontal = 7.dp, vertical = 1.dp),
                        fontSize = 12.sp,fontWeight = FontWeight.Bold,
                        color = if (selected) EmpireColors.Void else Color.White)
                    PurchaseDeltaBurst(b.level, Modifier.align(Alignment.TopCenter), b.id !in state.hiredManagerIds)
                }
            }
        }
        Row(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(EmpireColors.Void,Color.Transparent)))
            .padding(horizontal = 10.dp),verticalAlignment = Alignment.CenterVertically) {
            Text(eraName(city.era).uppercase(),Modifier.weight(1f),fontFamily = EmpireTitleFont,
                fontSize = 17.sp,color = Color.White)
            Text("◆ ${state.gems}",color = EmpireColors.GoldBright,fontSize = 13.sp,fontWeight = FontWeight.Bold)
            EmpireIconButton(onClick = { selection.settings = true }, contentDescription = stringResource(R.string.hud_settings)) {
                Text("⚙",fontSize = 21.sp,color = Color.White)
            }
        }
        val coreSide = minOf(width * .32f, height * .37f).coerceAtLeast(64.dp)
        var serial by remember { mutableIntStateOf(0) }
        val coreLabel = stringResource(R.string.power_core_desc, EmpireNumberFormat.money(state.tapValue))
        val stage = (city.era.index / 2).coerceAtMost(4)
        val haptic = rememberHapticPlayer()
        Box(Modifier.align(Alignment.BottomCenter).size(coreSide).clip(CircleShape)
            .background(Brush.radialGradient(listOf(EmpireColors.Cyan.copy(.55f),Color.Transparent)))
            .semantics { contentDescription = coreLabel }
            .clickable(role = Role.Button) {
                serial++
                haptic(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                vm.tap()
            },contentAlignment = Alignment.Center) {
            Image(painterResource(CityArt.emblems[stage]),null, Modifier.fillMaxSize().padding(bottom = 14.dp))
            Text("+${EmpireNumberFormat.compact(state.tapValue)}",Modifier.align(Alignment.BottomCenter)
                .background(EmpireColors.Void, CircleShape).padding(horizontal = 6.dp),
                color = EmpireColors.GoldBright,fontSize = 12.sp)
        }
        if (!clock.reducedMotion) {
            PowerCoreTapImpact(serial, city.era.index,Modifier.align(Alignment.BottomCenter).size(coreSide))
            EmpireTapBurst(serial, "+${EmpireNumberFormat.money(state.tapValue)}",EmpireColors.GoldBright,
                Modifier.align(Alignment.BottomCenter).size(coreSide))
        }
        val orb by vm.goldenOrb.collectAsStateWithLifecycle()
        val reward by vm.goldenOrbReward.collectAsStateWithLifecycle()
        GoldenOrbOverlay(orb, reward, vm::claimGoldenOrb,Modifier.fillMaxSize())
    }
}

@Composable
private fun CoffeeSteam(clock: CityWorldClock) {
    if (clock.reducedMotion) return
    Canvas(Modifier.fillMaxSize()) {
        repeat(4) { i ->
            val t = (clock.smoothFrame.value * .06f + i / 4f) % 1f
            val x = .62f + kotlin.math.sin(t * 5 + i) * .045f
            drawCircle(Color.White.copy(alpha = (1 - t) * .52f), size.minDimension * (.017f + .035f * t),
                androidx.compose.ui.geometry.Offset(size.width * x, size.height * (.36f - t * .29f)))
        }
    }
}

@Composable
private fun DistrictPurchase(vm: GameViewModel, b: Business, state: GameState, count: Int,
    mode: BuyMode, selection: EmpireSelectionState) {
    val quote = BulkPurchase.quote(b,state.cash,mode)
    val canBuy = quote.valid && quote.cost <= state.cash
    val price = quote.displayPrice(b)
    val income = state.businessIncome(b) * state.permanentIncomeMultiplier * state.boostMultiplier * state.eventMultiplier
    val title = businessName(b)
    val previousLabel = campaignText("Commerce précédent","Previous business")
    val nextLabel = campaignText("Commerce suivant","Next business")
    val quantity = if (mode == BuyMode.MILESTONE) BulkPurchase.levelsToNextMilestone(b) else quote.count.coerceAtLeast(1)
    Column(Modifier.fillMaxWidth().background(EmpireColors.Surface).padding(horizontal = 8.dp, vertical = 3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(modifier = Modifier.semantics { contentDescription = previousLabel }, onClick = { selection.move(-1,count) },enabled = count > 1) { Text("‹", fontSize = 24.sp) }
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 18.sp,fontFamily = EmpireTitleFont,color = Color.White)
                Text("LV ${b.level}  ·  ${EmpireNumberFormat.money(income)}/s",fontSize = 12.sp,color = EmpireColors.Cyan)
                b.nextMilestone?.let { next ->
                    LinearProgressIndicator(progress = { b.level.toFloat() / next },
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                        color = EmpireColors.Gold, trackColor = EmpireColors.TrackEmpty)
                }
            }
            IconButton(modifier = Modifier.semantics { contentDescription = nextLabel }, onClick = { selection.move(1,count) },enabled = count > 1) { Text("›",fontSize = 24.sp) }
            TextButton(onClick = {
                selection.ascension = false
                selection.expanded = true
            }) {
                Text(campaignText("Tous","All") + " ↑",color = EmpireColors.GoldBright)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val quantityLabel = campaignText("Quantité d’achat", "Purchase quantity")
            TextButton(onClick = { selection.choosingMode = true },
                modifier = Modifier.semantics { contentDescription = quantityLabel },
                contentPadding = PaddingValues(4.dp)) {
                Text(modeTitle(mode) + " ▾",color = EmpireColors.Cyan)
            }
            val action = if (b.level == 0) campaignText("Ouvrir","Open") else campaignText("Acheter","Buy")
            val priceLabel = EmpireNumberFormat.money(price)
            val buyLabel = if (canBuy) "$action +$quantity · $priceLabel" else
                "$priceLabel · ${fundingLabel(state,price)}"
            EmpireGoldButton(buyLabel,
                { vm.buyBulk(b.id,mode) }, Modifier.weight(1f), enabled = canBuy,contentPadding = PaddingValues(4.dp))
            val ascend = stringResource(R.string.ascension_label)
            IconButton(onClick = {
                selection.ascension = true
                selection.expanded = true
            },modifier = Modifier.semantics { contentDescription = ascend }) {
                if (LateGame.recommendedPrestige(state)) CityEmblem(4, 42.dp)
                else Text("⇧",fontSize = 24.sp,color = EmpireColors.TextSecondary)
            }
        }
    }
}

@Composable
private fun AscendantWorldLot(vm: GameViewModel, business: Business, state: GameState, mode: BuyMode, row: Int) {
    val quote = BulkPurchase.quote(business,state.cash,mode)
    val affordable = quote.count > 0 && state.cash >= quote.cost
    val income = state.businessIncome(business) * state.permanentIncomeMultiplier * state.boostMultiplier * state.eventMultiplier
    val alignRight = row % 2 != 0
    val haptic = rememberHapticPlayer()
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
            accent = if (affordable) EmpireColors.Gold else Color.White,
            strong = affordable,
        ) {
            Row(Modifier.padding(horizontal = 10.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                    WorldBusinessVisual(business.id, business.level, 54.dp)
                    val mastery = state.campaign.journey.mastery.rank(business)
                    if (mastery > 0) Text("★$mastery",Modifier.align(Alignment.TopStart)
                        .background(EmpireColors.Void.copy(.85f)),color = EmpireColors.GoldBright,fontSize = 12.sp)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        businessName(business),
                        color = EmpireColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    business.nextMilestone?.let { next ->
                        LinearProgressIndicator(progress = { business.level.toFloat() / next },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            color = EmpireColors.Gold, trackColor = EmpireColors.TrackEmpty)
                        Text("${business.level} / $next", fontSize = 12.sp, color = EmpireColors.GoldBright)
                    }
                    Text(
                        "LV ${business.level} • ${EmpireNumberFormat.money(income)}/s",
                        color = EmpireColors.Cyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (affordable) {
                        EmpireBuyTag(text = "+${quote.count}", enabled = affordable)
                        Text(
                            EmpireNumberFormat.money(quote.cost),
                            color = EmpireColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    } else {
                        Text(EmpireNumberFormat.money(quote.displayPrice(business)), color = EmpireColors.TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.Black)
                        Text(
                            fundingLabel(state, quote.displayPrice(business)),
                            color = EmpireColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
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
        Row(
            Modifier.fillMaxWidth().padding(4.dp),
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
                        .clickable(role = Role.RadioButton) {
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
