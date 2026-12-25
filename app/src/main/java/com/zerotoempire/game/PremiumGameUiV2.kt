package com.zerotoempire.game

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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private enum class PremiumTab(@param:StringRes val labelRes: Int) {
    EMPIRE(R.string.tab_empire),
    MANAGERS(R.string.tab_managers),
    UPGRADES(R.string.tab_upgrades),
    GOALS(R.string.tab_goals),
}

@Composable
fun PremiumZeroToEmpireApp(vm: GameViewModel, onOpenStore: () -> Unit = {}) {
    val buyMode by vm.buyMode.collectAsStateWithLifecycle()
    var tab by remember { mutableStateOf(PremiumTab.EMPIRE) }
    val eraFlow = remember(vm) {
        vm.state.map { EmpireEras.current(it.eraLifetimeCash).index }.distinctUntilChanged()
    }
    val eraIndex by eraFlow.collectAsStateWithLifecycle(
        initialValue = remember(vm) { EmpireEras.current(vm.state.value.eraLifetimeCash).index }
    )
    val dailyFlow = remember(vm) {
        vm.meta.map { it.lastDailyClaimEpochDay != java.time.LocalDate.now().toEpochDay() }.distinctUntilChanged()
    }
    val dailyReady by dailyFlow.collectAsStateWithLifecycle(
        initialValue = remember(vm) { vm.canClaimDaily() }
    )
    MaterialTheme(colorScheme = EmpireColorScheme) {
        Scaffold(
            containerColor = EmpireColors.Void,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = { PremiumNav(tab, dailyReady) { tab = it } },
        ) { padding ->
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                    .padding(top = 6.dp, bottom = 72.dp)
            ) {
                EmpireAmbientBackdrop(eraIndex, Modifier.fillMaxSize())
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
                        PremiumTab.EMPIRE -> AscendantCityEmpireWorld(vm, buyMode)
                        PremiumTab.MANAGERS -> PremiumManagersTab(vm)
                        PremiumTab.UPGRADES -> PremiumUpgradeTreeScreen(vm, onOpenStore = onOpenStore)
                        PremiumTab.GOALS -> PremiumGoalsCenter(vm)
                    }
                }
            }
        }
    }
}

@Composable internal fun PremiumAscensionCard(vm:GameViewModel,state:GameState){
    val targetPoints=Progression.prestigeReward(state.lifetimeCash)
    val gain=(targetPoints-state.prestigePoints).coerceAtLeast(0)
    var confirmAscension by remember { mutableStateOf(false) }
    EmpirePanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        accent = EmpireColors.Gold,
        strong = gain > 0,
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(stringResource(R.string.ascension_label), color = EmpireColors.Gold, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
            Text(stringResource(R.string.ascension_tagline),color=EmpireColors.TextPrimary,fontSize=21.sp,fontWeight=FontWeight.Black)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.ascension_gain_label), color = EmpireColors.Cyan, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 1.1.sp)
            Text(
                stringResource(R.string.ascension_power_line, String.format(java.util.Locale.US, "%.2f", state.prestigeMultiplier), gain),
                color = EmpireColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(12.dp))
            EmpireGoldButton(
                text = if (gain > 0) stringResource(R.string.ascension_confirm_cta, gain) else stringResource(R.string.ascension_build_more),
                onClick = { confirmAscension = true },
                enabled = gain > 0,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    if(confirmAscension&&gain>0){
        val haptic = rememberHapticPlayer()
        AlertDialog(
            onDismissRequest={confirmAscension=false},
            containerColor = EmpireColors.Void,
            shape = RoundedCornerShape(24.dp),
            title={
                Column {
                    Text(stringResource(R.string.ascension_confirm_title), color = EmpireColors.Gold, fontWeight=FontWeight.Black, letterSpacing = 1.2.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.ascension_confirm_cta, gain), color = EmpireColors.GoldBright, fontSize = 18.sp, fontWeight = FontWeight.Black)
                }
            },
            text={Text(stringResource(R.string.ascension_confirm_body, gain), color = EmpireColors.TextPrimary, fontSize = 13.sp)},
            confirmButton={
                EmpireGoldButton(
                    text = stringResource(R.string.ascension_confirm_cta, gain),
                    onClick = {
                        haptic(HapticFeedbackType.LongPress)
                        confirmAscension = false
                        vm.prestige()
                    },
                    textSize = 12,
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            },
            dismissButton={TextButton(onClick={confirmAscension=false},modifier=Modifier.height(48.dp)){Text(stringResource(R.string.cancel), color = EmpireColors.TextSecondary, fontWeight=FontWeight.Black)}}
        )
    }
}

@Composable
private fun PremiumManagersTab(vm: GameViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val settings by GameSettings.state.collectAsStateWithLifecycle()
    val haptic = rememberHapticPlayer()
    val visible = remember(state.hiredManagerIds, state.eraLifetimeCash, state.cash) {
        // Keep active hires in view above the remaining roster; the shared unlock
        // helper keeps its tested ordering for other callers.
        ContentUnlocks.visibleManagers(state)
            .sortedBy { manager -> if (manager.businessId in state.hiredManagerIds) 0 else 1 }
    }
    val nextUnlock = ContentUnlocks.nextHiddenBusiness(state)
    val upcoming = remember(state.eraLifetimeCash) {
        Managers.catalog
            .filter { !ContentUnlocks.isBusinessVisible(it.businessId, state.eraLifetimeCash) }
            .take(1)
    }
    PremiumListShell(
        title = stringResource(R.string.managers_title),
        subtitle = stringResource(R.string.managers_subtitle),
    ) {
        item {
            EmpirePanel(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                accent = if (settings.autoInvestEnabled) EmpireColors.Cyan else EmpireColors.Gold,
            ) {
                Column(Modifier.fillMaxWidth().padding(10.dp)) {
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
                            leadingCash = true,
                        )
                        ManagerStat(
                            label = stringResource(R.string.managers_hired_label),
                            value = "${state.hiredManagerIds.size}/${Managers.catalog.size}",
                            valueColor = EmpireColors.TextPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        val hasHired = state.hiredManagerIds.isNotEmpty()
                        ManagerStat(
                            label = stringResource(R.string.managers_auto_label),
                            value = when {
                                !hasHired -> stringResource(R.string.managers_auto_standby)
                                settings.autoInvestEnabled -> stringResource(R.string.managers_auto_on_value)
                                else -> stringResource(R.string.managers_auto_off_value)
                            },
                            valueColor = when {
                                !hasHired -> EmpireColors.Gold.copy(alpha = .88f)
                                settings.autoInvestEnabled -> EmpireColors.Cyan
                                else -> EmpireColors.TextSecondary
                            },
                            modifier = Modifier.weight(1f),
                            activeDot = hasHired && settings.autoInvestEnabled,
                        )
                    }
                }
            }
        }
        items(visible, key = { it.businessId }) { manager ->
            val hired = manager.businessId in state.hiredManagerIds
            var previousHired by remember { mutableStateOf(hired) }
            var hirePulse by remember { mutableStateOf(false) }
            val hireMotionReduced = MotionQuality.reducedMotion(LocalContext.current)
            LaunchedEffect(hired) {
                if (hired && !previousHired) {
                    hirePulse = true
                    delay(if (hireMotionReduced) 80L else 640L)
                    hirePulse = false
                }
                previousHired = hired
            }
            val business = state.businesses.firstOrNull { it.id == manager.businessId }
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
                autoOff -> stringResource(R.string.manager_auto_off)
                hired && autoPaused -> stringResource(R.string.manager_auto_paused, business?.nextMilestone ?: 0)
                hired -> stringResource(R.string.manager_auto_active)
                canHire -> stringResource(R.string.manager_ready_status)
                else -> stringResource(R.string.manager_need_status, moneyV2(shortfall))
            }
            val statusColor = when {
                autoOff -> EmpireColors.TextSecondary
                hired && autoPaused -> EmpireColors.GoldBright
                hired -> EmpireColors.Cyan
                canHire -> EmpireColors.GoldBright
                else -> EmpireColors.Warning
            }
            EmpirePanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val pulse = if (hirePulse && !hireMotionReduced) 1.025f else 1f
                        scaleX = pulse
                        scaleY = pulse
                    },
                shape = RoundedCornerShape(22.dp),
                accent = if (hirePulse) EmpireColors.GoldBright else accent,
                strong = canHire || hirePulse,
            ) {
                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(50.dp), contentAlignment = Alignment.BottomEnd) {
                        ManagerPortrait(
                            manager.businessId,
                            50.dp,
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
                        Spacer(Modifier.height(3.dp))
                        Text(
                            stringResource(R.string.manager_production, manager.incomeMultiplier),
                            color = if (hired) EmpireColors.Cyan else EmpireColors.Gold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(7.dp)
                                    .background(
                                        when {
                                            hired && autoPaused -> EmpireColors.GoldBright
                                            hired -> EmpireColors.Success
                                            canHire -> EmpireColors.Gold
                                            else -> EmpireColors.LockedInk
                                        },
                                        CircleShape,
                                    ),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                status,
                                color = statusColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = .6.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = if (hired && autoPaused) {
                                    Modifier
                                        .background(EmpireColors.Gold.copy(alpha = .16f), RoundedCornerShape(6.dp))
                                        .border(1.dp, EmpireColors.Gold.copy(alpha = .55f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                } else {
                                    Modifier
                                },
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    if (hired || canHire) {
                        EmpireGoldButton(
                            text = if (hired) stringResource(R.string.hired) else stringResource(R.string.hire) + " • " + moneyV2(manager.cost),
                            onClick = {
                                haptic(HapticFeedbackType.LongPress)
                                vm.hireManager(manager.businessId)
                            },
                            enabled = canHire,
                            textSize = 8,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                            modifier = Modifier.widthIn(min = 112.dp, max = 136.dp),
                        )
                    } else {
                        EmpireGoldButton(
                            text = stringResource(R.string.manager_hire_locked, moneyV2(manager.cost)),
                            onClick = { vm.hireManager(manager.businessId) },
                            enabled = false,
                            textSize = 8,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                            modifier = Modifier.widthIn(min = 112.dp, max = 136.dp),
                            leading = {
                                UpgradeLockGlyph(
                                    Modifier.size(11.dp),
                                    color = EmpireColors.TextPrimary.copy(alpha = .92f),
                                )
                            },
                        )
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
                    Column(Modifier.fillMaxWidth().padding(10.dp)) {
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
                        Spacer(Modifier.height(6.dp))
                        val unlockProgress = ContentUnlocks.progressToNextUnlock(state)
                        EmpireProgressBar(
                            progress = unlockProgress,
                            color = EmpireColors.GoldBright,
                            height = 4.dp,
                        )
                        Spacer(Modifier.height(4.dp))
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
                            Spacer(Modifier.height(6.dp))
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ManagerPortrait(manager.businessId, 24.dp)
                                Spacer(Modifier.width(7.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        stringResource(R.string.managers_upcoming_crew),
                                        color = EmpireColors.Cyan,
                                        fontSize = 9.sp,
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
    leadingCash: Boolean = false,
    activeDot: Boolean = false,
) {
    Column(modifier) {
        Text(
            label,
            color = EmpireColors.TextSecondary,
            fontSize = 9.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = .7.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (leadingCash) {
                MetaSprite(MetaSpriteKind.CASH, 14.dp)
                Spacer(Modifier.width(4.dp))
            }
            if (activeDot) {
                Box(
                    Modifier
                        .size(8.dp)
                        .background(Color(0xFF3DDC97), CircleShape),
                )
                Spacer(Modifier.width(4.dp))
            }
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
}

@Composable
private fun PremiumListShell(
    title: String,
    subtitle: String,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 10.dp, 16.dp, 220.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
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
                    Text(title, color = EmpireColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(subtitle, color = EmpireColors.TextSecondary, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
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
                val shape = RoundedCornerShape(15.dp)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .background(
                            brush = if (active) {
                                Brush.verticalGradient(listOf(Color(0xFF4A3818), Color(0xFF241C10), Color(0xFF16140E)))
                            } else {
                                Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                            },
                            shape = shape,
                        )
                        .border(
                            1.dp,
                            if (active) EmpireColors.GoldBright.copy(alpha = .62f) else Color.Transparent,
                            shape,
                        )
                        .clickable(role = Role.Tab) {
                            if (!active) {
                                haptic(HapticFeedbackType.TextHandleMove)
                                GameSfxBus.play(PremiumSfxCue.UI, .65f)
                            }
                            onSelect(tab)
                        }
                        .semantics { this.selected = active },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        EmpireTabIcon(index, active)
                        Text(
                            stringResource(tab.labelRes),
                            color = if (active) EmpireColors.GoldBright else Color(0xFFC5D4E4),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                    if (tab == PremiumTab.GOALS && dailyReady) {
                        Box(
                            Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 7.dp)
                                .offset(x = 12.dp)
                                .size(9.dp)
                                .background(EmpireColors.GoldBright, CircleShape)
                                .border(1.5.dp, Color(0xFF1A1408), CircleShape)
                        )
                    }
                }
            }
        }
    }
}

private fun moneyV2(value: Double): String = EmpireNumberFormat.money(value)
