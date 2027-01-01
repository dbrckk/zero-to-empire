package com.zerotoempire.game

import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay

/** Identity/gameplay presentation root. Persistent HUD controls live inside the scroll layout. */
@Composable
fun EmpireRoot(vm: GameViewModel = viewModel(), onOpenStore: () -> Unit = {}, commerceActions: @Composable () -> Unit = {}) {
    val state by vm.state.collectAsStateWithLifecycle()
    val meta by vm.meta.collectAsStateWithLifecycle()
    val celebration by vm.celebration.collectAsStateWithLifecycle()
    val offlineReward by vm.offlineReward.collectAsStateWithLifecycle()
    if (vm.startup.collectAsStateWithLifecycle().value != StartupState.READY) return
    val commerce by vm.inCommerce.collectAsStateWithLifecycle()
    val page by vm.dynastyPage.collectAsStateWithLifecycle()

    Box(Modifier.fillMaxSize()) {
        PremiumZeroToEmpireApp(vm, onOpenStore = onOpenStore, commerceActions = commerceActions)
        if (!meta.onboardingCompleted) {
            OnboardingOverlay(
                onTapSound = { GameSfxBus.play(PremiumSfxCue.UI, .85f) },
                onComplete = { GameSfxBus.play(PremiumSfxCue.REWARD); vm.completeOnboarding() }
            )
        }
        // A single celebration surface owns major milestone/era feedback. The
        // visual-only CinematicRuntimeTransitionOverlay in GrowthRuntime adds a
        // short, non-blocking punctuation and never duplicates this dialog.
        if (!commerce && offlineReward == null && page < 0) celebration?.let { item ->
            CelebrationOverlay(
                item = item,
                manual = item.breakPoint()?.let { meta.onboardingCompleted && vm.videoClock.available && vm.videoClock.eligible(it, meta) } == true,
                onDismiss = vm::dismissCelebration
            )
        }
        if (!commerce && page < 0 && meta.onboardingCompleted && offlineReward != null) {
            state.campaign.journey.report?.let { OfflineReturnDialog(vm,state,it,meta) }
        }
    }
}

@Composable
private fun OfflineReturnDialog(vm: GameViewModel, s: GameState, report: ReturnPlan, meta: PlayerMeta) {
    val rewardInProgress by vm.rewardedInProgress.collectAsStateWithLifecycle()
    var show by remember(report.id) { mutableStateOf(false) }
    var percent by remember(report.id) { mutableIntStateOf(75) }
    var skipped by remember(report.id) { mutableStateOf(emptySet<Int>()) }
    val rank = DynastyProgression.status(s,meta).rank.level
    val date = java.time.LocalDate.now()
    val previewCash = remember(report,show,percent,skipped,rank,date) { s.cash }
    val batch = remember(report,show,percent,skipped,rank,date) {
        InvestmentPlanner.plan(s,rank,percent,skipped,System.currentTimeMillis(),date)
    }
    fun money(n: Double) = EmpireNumberFormat.money(n)
    AlertDialog(
        onDismissRequest = vm::dismissOfflineReward, containerColor = EmpireColors.DeepSpace,
        title = { Text(stringResource(R.string.offline_title), color = EmpireColors.GoldBright) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(campaignText("Gains déjà crédités", "Income already credited"))
                Text("+${money(report.reward.cash)}", color = EmpireColors.GoldBright,
                    fontWeight = FontWeight.Black,fontSize = 25.sp)
                Text(stringResource(R.string.offline_collected_line,formatOfflineDuration(report.reward.paidSeconds),
                    formatOfflineDuration(report.reward.elapsedSeconds)))
                Text("${(s.offlineRate*100).toInt()}% · ${s.offlineHours} h max")
                if (report.missed > 0) Text(campaignText("Estimation au-delà du plafond","Estimated beyond cap") + " · ${money(report.missed)}")
                if (report.extra > 0) Text(campaignText("Dont bonus","Including bonuses") + " · ${money(report.extra)}")
                if (!show) report.byBusiness.forEachIndexed { id, cash ->
                    if (cash > 0) Row(verticalAlignment = Alignment.CenterVertically) {
                        ManagerPortrait(id, 32.dp)
                        Text(businessName(s.businesses[id]), Modifier.weight(1f).padding(horizontal = 8.dp))
                        Text("+${money(cash)}", color = EmpireColors.Cyan)
                    }
                }
                if (report.match > 0) TextButton(
                    onClick = vm::requestDoubleOfflineAd, enabled = rewardInProgress == null,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    if (rewardInProgress?.placement == RewardPlacement.DOUBLE_OFFLINE_EARNINGS) {
                        Text(stringResource(R.string.processing))
                    } else {
                        Text(stringResource(R.string.offline_double) + "  +${money(report.match)}", color = EmpireColors.Cyan)
                    }
                }
                HorizontalDivider()
                TextButton(onClick = { show = !show }) {
                    Text(if (show) campaignText("Voir le détail des gains","Income breakdown")
                        else campaignText("Investir intelligemment","Smart investment"))
                }
                if (show) {
                    Row {
                        listOf(25,50,75,100).forEach { n ->
                            TextButton(onClick = { percent = n }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(0.dp)) {
                                Text("$n%",color = if (percent == n) EmpireColors.GoldBright else EmpireColors.TextSecondary)
                            }
                        }
                    }
                    batch.orders.forEach { o ->
                        TextButton(onClick = { skipped = skipped + o.key },modifier = Modifier.fillMaxWidth()) {
                            val label = if (o.manager) Managers.catalog[o.id].name else businessName(s.businesses[o.id]) + " +${o.levels}"
                            Text("−  $label · ${money(o.price)}")
                        }
                    }
                    if (skipped.isNotEmpty()) TextButton(onClick = { skipped = emptySet() }) {
                        Text(campaignText("Rétablir les suggestions","Restore suggestions"))
                    }
                    if (batch.orders.isEmpty()) Text(campaignText("Aucun achat dans ce budget après réserves.","No purchase within budget after reserves."))
                    else {
                        Text(campaignText("Production de base après achat","Base production after purchase") + " · " +
                            money(batch.state.businesses.sumOf(batch.state::businessIncome) * batch.state.permanentIncomeMultiplier) + "/s")
                        Text(campaignText("Capital après confirmation", "Balance after confirmation") + " · " + money(previewCash - batch.spent))
                        EmpireGoldButton(campaignText("Confirmer la dépense", "Confirm investment") + " · " + money(batch.spent),
                            { vm.applyReturn(report.id,percent,skipped,batch.orders,previewCash) })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = vm::dismissOfflineReward) { Text(stringResource(R.string.offline_collect)) } }
    )
}

private fun formatOfflineDuration(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val hours = safe / 3600L
    val minutes = (safe % 3600L) / 60L
    return when {
        hours > 0L -> "${hours}h ${minutes.toString().padStart(2, '0')}m"
        minutes > 0L -> "${minutes}m"
        else -> "${safe}s"
    }
}

@Composable
private fun OnboardingOverlay(onTapSound: () -> Unit, onComplete: () -> Unit) {
    Box(Modifier.fillMaxSize().background(EmpireColors.Void), contentAlignment = Alignment.Center) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Text(stringResource(R.string.onboarding_brand),color = EmpireColors.Gold,fontFamily = EmpireTitleFont,fontWeight = FontWeight.SemiBold,fontSize = 32.sp)
            Box(Modifier.fillMaxWidth().height(192.dp).clip(RoundedCornerShape(24.dp))) {
                Image(painterResource(CityArt.horizons.first()), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(
                    androidx.compose.ui.graphics.Color.Transparent, EmpireColors.Void))))
                WorldBusinessVisual(0, 1, 142.dp, Modifier.align(Alignment.BottomCenter))
                ManagerPortrait(0, 64.dp, Modifier.align(Alignment.BottomEnd).padding(10.dp))
            }
            Text(stringResource(R.string.onboarding_zero_title),fontSize = 28.sp,color = EmpireColors.TextPrimary)
            Text(campaignText("Touche le noyau, lance ton premier commerce et recrute Maya pour gagner même en ton absence.",
                "Tap the core, open your first business and hire Maya to earn while away."),
                color = EmpireColors.TextSecondary,textAlign = TextAlign.Center)
            EmpireGoldButton(campaignText("BÂTIR MON EMPIRE","BUILD MY EMPIRE"), { onTapSound(); onComplete() })
        }
    }
}

@Composable
private fun CelebrationOverlay(item: MajorCelebration, manual: Boolean, onDismiss: (Boolean) -> Unit) {
    var visible by remember(item) { mutableStateOf(true) }
    LaunchedEffect(item, manual) { if (manual) return@LaunchedEffect; delay(1500); visible = false; delay(220); onDismiss(false) }
    if (!visible) return
    val title = celebrationTitle(item)
    val subtitle = celebrationSubtitle(item)
    Box(Modifier.fillMaxSize().background(EmpireColors.Void.copy(alpha = .72f)).clickable { if (!manual) onDismiss(false) }, contentAlignment = Alignment.Center) {
        EmpirePanel(
            shape = RoundedCornerShape(28.dp),
            accent = EmpireColors.Gold,
            strong = true,
            modifier = Modifier
                .padding(24.dp)
                .semantics {
                    liveRegion = LiveRegionMode.Assertive
                    contentDescription = "${item.accent}. $title. $subtitle"
                },
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                when {
                    item.eraIndex != null -> Image(painterResource(CityArt.horizons[item.eraIndex.coerceIn(0,10)]),
                        null, Modifier.fillMaxWidth().height(114.dp).clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.Crop)
                    item.businessId != null -> WorldBusinessVisual(item.businessId, item.businessLevel ?: 1, 94.dp)
                    item.accent == "PRESTIGE" -> CityEmblem(4, 110.dp)
                    item.accent == "MILESTONE" -> CityEmblem(15, 86.dp)
                    item.accent == "DAILY" -> CityEmblem(14, 86.dp)
                    else -> Wave2CelebrationSprite(copyId = item.copyId.orEmpty(), size = 86.dp)
                }
                Spacer(Modifier.height(10.dp))
                Text(item.accent, color = EmpireColors.Gold, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Text(title, color = EmpireColors.TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text(subtitle, color = EmpireColors.TextSecondary, fontSize = 13.sp, textAlign = TextAlign.Center)
                EmpireGoldButton(campaignText("Continuer", "Continue"), { onDismiss(manual) })
            }
        }
    }
}
