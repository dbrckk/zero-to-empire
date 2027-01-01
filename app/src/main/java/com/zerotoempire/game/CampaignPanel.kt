package com.zerotoempire.game

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics

@Composable
internal fun campaignText(fr: String, en: String) =
    if (LocalConfiguration.current.locales[0].language == "fr") fr else en

@Composable
internal fun specialtyLabel(path: Specialty) = when (path) {
    Specialty.ENTREPRENEUR -> campaignText("Entrepreneur · +0,25 s par touche", "Entrepreneur · +0.25s per tap")
    Specialty.INDUSTRIALIST -> campaignText("Industriel · gérants +15 %", "Industrialist · managed +15%")
    Specialty.INVESTOR -> campaignText("Investisseur · hors ligne 90 %", "Investor · offline 90%")
    Specialty.NONE -> campaignText("Choix à la première ascension", "Choose on first ascension")
}

@Composable
internal fun CampaignPanel(vm: GameViewModel, s: GameState) {
    val m by vm.meta.collectAsStateWithLifecycle()
    val rewardInProgress by vm.rewardedInProgress.collectAsStateWithLifecycle()
    val settings by GameSettings.state.collectAsStateWithLifecycle()
    val c = s.campaign
    val rank = DynastyProgression.status(s,m).rank.level
    val missions = c.missions(m)
    val ready = missions.filterIndexed { i, mission ->
        c.collected and (1 shl i) == 0 && mission.progress >= mission.target
    }.sumOf { it.gems }
    val today = LocalDate.now().toEpochDay()
    val page by vm.dynastyPage.collectAsStateWithLifecycle()
    val title = campaignText("Dynastie", "Dynasty") + "  $rank   ·   ✦ ${c.steps}/30"
    fun money(value: Double) = EmpireNumberFormat.money(value)
    var showSummary by rememberSaveable { mutableStateOf(false) }
    val summaryVisible = showSummary && c.isComplete
    val close = {
        if (summaryVisible) showSummary = false else vm.showDynasty(-1)
    }
    Dialog(onDismissRequest = close,properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(),color = EmpireColors.Void,contentColor = EmpireColors.TextPrimary) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp)) {
                if (summaryVisible) {
                    EmpireSummary(s, m, close)
                    return@Column
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DynastyCrest(rank, 38.dp)
                    Text(title,Modifier.weight(1f).padding(start = 8.dp),fontFamily = EmpireTitleFont,fontSize = 19.sp,fontWeight = FontWeight.Black,color = EmpireColors.GoldBright)
                    TextButton(onClick = close, modifier = Modifier.heightIn(min = 48.dp)) { Text(campaignText("Fermer","Close")) }
                }
                val tabs = campaignText("Bilan|Automatisation|Merveilles|Expéditions","Overview|Automation|Wonders|Expeditions").split('|')
                Column {
                    tabs.chunked(2).forEachIndexed { row, labels ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            labels.forEachIndexed { col, label ->
                                val index = row * 2 + col
                                TextButton(modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    .background(if (index == page) EmpireColors.SurfaceHigh else EmpireColors.DeepSpace)
                                    .semantics { selected = index == page },
                                    onClick = { vm.showDynasty(index) }) {
                                    Text(label,color = if (index == page) EmpireColors.GoldBright else EmpireColors.TextSecondary)
                                }
                            }
                        }
                    }
                }
                key(page) {
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (page) {
                0 -> {
                if (c.isComplete) EmpireSummaryAction { showSummary = true }
                Text(specialtyLabel(c.specialty), fontWeight = FontWeight.Bold)
                Text(campaignText("Hors ligne", "Offline") + " · ${money(s.automatedIncomePerSecond * s.offlineRate)}/s · ${s.offlineHours} h max")
                Text(when (weekFocus(LocalDate.now())) {
                    0 -> campaignText("Lun–jeu · production +10 %", "Mon–Thu · income +10%")
                    1 -> campaignText("Cette semaine · recrutement −10 %", "This week · hiring −10%")
                    else -> campaignText("Cette semaine · construction −10 %", "This week · construction −10%")
                })
                if (masteryWeek(LocalDate.now())) {
                    Text(campaignText("Maîtrises · +2 gemmes par nouveau palier",
                        "Masteries · +2 gems for each new tier"), color = EmpireColors.Cyan)
                }
                val best = ContentUnlocks.visibleBusinesses(s).filter { it.level < Int.MAX_VALUE && it.nextCost > 0 }
                    .maxByOrNull { (s.businessIncome(it.copy(level = it.level + 1)) - s.businessIncome(it)) / it.nextCost }
                if (best != null) {
                    val wait = if (best.nextCost <= s.cash) "✓" else if (s.incomePerSecond <= 0) "—"
                        else "≈ ${kotlin.math.ceil((best.nextCost - s.cash) / s.incomePerSecond).toLong()} s"
                    Text(campaignText("Meilleur rendement", "Best return") + " · ${best.emoji} ${businessName(best)} · $wait")
                }
                ContentUnlocks.nextHiddenBusiness(s)?.let {
                    Text("→ ${it.emoji} ${businessName(it)} · ${money(ContentUnlocks.thresholdForBusiness(it.id))}")
                }
                HorizontalDivider()
                Text(campaignText("Aujourd’hui · coffre ×2 pendant 10 min", "Today · chest with 10 min ×2"), fontWeight = FontWeight.Bold)
                val names = missions.map { campaignText(ObjectiveEngine.fr[it.kind],ObjectiveEngine.en[it.kind]) }
                missions.forEachIndexed { i, goal ->
                    val claimed = c.collected and (1 shl i) != 0
                    Text("${goal.icon} ${names[i]}   ${goal.progress.coerceIn(0L,goal.target.toLong())}/${goal.target}   " +
                        if (claimed) "✓" else "+${goal.gems} ◆")
                }
                if (ready > 0) Button(onClick = vm::collectDaily) { Text(campaignText("Collecter", "Collect") + " +$ready ◆") }
                if (m.lastDailyClaimEpochDay == today && c.doubled < today) {
                    TextButton(enabled = rewardInProgress == null, onClick = { vm.requestCampaignVideo(RewardPlacement.DAILY_BONUS) }) {
                        Text(campaignText("▶ Vidéo · doubler les gemmes du jour", "▶ Video · double login gems") + " +${LoginCalendar.rewardFor(m.streakDays).gems} ◆")
                    }
                }
                HorizontalDivider()
                Text(campaignText("4 défis hebdomadaires · +50 ◆ et 15 min ×2",
                    "4 weekly challenges · +50 ◆ and 15 min ×2"))
                TextButton(onClick = vm::collectEverything) {
                    Text(campaignText("Tout récupérer","Claim all available rewards"))
                }
                ProgressionSummary(vm,s)
                }
                1 -> {
                Text(campaignText("Gérants", "Managers"), fontWeight = FontWeight.Bold)
                AutomationPreview(s,rank,settings.autoInvestEnabled)
                TextButton(onClick = { GameSettings.setAutoInvestEnabled(!settings.autoInvestEnabled) }) {
                    Text(campaignText("Investissement auto", "Auto-invest") + if (settings.autoInvestEnabled) " ✓" else " ○")
                }
                TextButton(enabled = rank >= 3, onClick = { vm.updateCampaign(c.copy(chests = !c.chests)) }) {
                    Text("03 · " + campaignText("Franchir les paliers", "Cross milestones") + if (c.chests) " ✓" else " ○")
                }
                TextButton(enabled = rank >= 5, onClick = {
                    vm.updateCampaign(c.copy(strategy = Strategy.entries[(c.strategy.ordinal + 1) % 4]))
                }) {
                    Text("05 · " + when (c.strategy) {
                        Strategy.BALANCED -> campaignText("Équilibre","Balanced")
                        Strategy.RETURN -> campaignText("Rendement","Return")
                        Strategy.EXPANSION -> campaignText("Ouvrir de nouveaux commerces","Open new businesses")
                        Strategy.MILESTONES -> campaignText("Paliers proches","Nearest milestones")
                    })
                }
                TextButton(enabled = rank >= 10, onClick = { vm.updateCampaign(c.copy(reserve = (c.reserve + 25) % 100)) }) {
                    Text("10 · " + campaignText("Réserve", "Reserve") + " ${c.reserve}%")
                }
                TextButton(enabled = rank >= 15, onClick = { vm.updateCampaign(c.copy(hire = !c.hire)) }) {
                    Text("15 · " + campaignText("Recruter automatiquement", "Auto-hire") + if (c.hire) " ✓" else " ○")
                }
                HorizontalDivider()
                var expanded by remember { mutableStateOf(false) }
                TextButton(onClick = { expanded = !expanded }) {
                    Text(campaignText("Épargne et filtres","Savings and filters") + if (expanded) " −" else " +")
                }
                if (expanded) {
                    s.businesses.forEach { b ->
                        val bit = 1 shl b.id
                        Row {
                            TextButton(enabled = rank >= 20, onClick = {
                                vm.updateCampaign(c.copy(excluded = c.excluded xor bit))
                            }) { Text((if (c.excluded and bit == 0) "✓ " else "○ ") + b.emoji) }
                            if (b.id !in s.hiredManagerIds) TextButton(onClick = {
                                vm.updateCampaign(c.copy(savingFor = if (c.savingFor == b.id) -1 else b.id,
                                    savingManager = b.level > 0,journey = c.journey.copy(saveLevel = 0,saveWonder = false)))
                            }) {
                                Text((if (c.savingFor == b.id) "★ " else "☆ ") +
                                    if (b.level > 0) Managers.catalog[b.id].name else businessName(b))
                            }
                        }
                    }
                    Text(campaignText("20 · ✓ autorise les achats. ★ réserve le prix indiqué par le commerce ou le gérant.",
                        "20 · ✓ allows purchases. ★ reserves the cost of the business or manager."))
                    AutomationSlots(vm,s,rank)
                }
                }
                2 -> {
                Text(campaignText("Merveilles · ère 11", "Wonders · era 11"), fontWeight = FontWeight.Bold)
                val wonders = campaignText(
                    "Banque · revenus +5%|Centre de commande · recrutement −10%|Réacteur stellaire · touches +10%|Portail dimensionnel · hors ligne +2 h|Forge cosmique · durées +10%|Cœur de l’univers · gérants +10%",
                    "Bank · income +5%|Command center · hiring −10%|Stellar reactor · taps +10%|Dimensional portal · offline +2 h|Cosmic forge · durations +10%|Heart of the universe · managed +10%"
                ).split('|')
                Panorama(c,wonders)
                wonders.forEachIndexed { i, name ->
                    val done = (c.steps - 5 * i).coerceIn(0,5)
                    Text("$name\n" + "◆".repeat(done) + "◇".repeat(5 - done))
                    s.project()?.takeIf { it.index == i }?.let { p ->
                        val phases = campaignText(
                            "Fondations|Ossature|Modules|Éclairage|Inauguration",
                            "Foundations|Framework|Modules|Lighting|Opening",
                        ).split('|')
                        val capital = (p.cost - s.cash).coerceAtLeast(0.0)
                        val levels = (p.required - p.business.level).coerceAtLeast(0)
                        val production = (p.production - s.automatedBaseIncomePerSecond).coerceAtLeast(0.0)
                        Text(campaignText("Prochaine étape", "Next stage") +
                            " · ${p.stage + 1}/5 · ${phases[p.stage]}",
                            modifier = Modifier.semantics { heading() }, color = EmpireColors.GoldBright)
                        if (p.ready(s)) {
                            Text(campaignText("Chantier prêt", "Ready to build"), color = EmpireColors.Success)
                        } else {
                            if (capital > 0) Text(campaignText("Capital manquant", "Capital needed") + " · ${money(capital)}")
                            if (levels > 0) Text(businessName(p.business) + " · +" + levels +
                                campaignText(" niv.", " lv."))
                            if (production > 0) Text(campaignText("Production gérée manquante", "More managed income needed") +
                                " · +${money(production)}/s")
                        }
                        TextButton(onClick = { vm.updateCampaign(c.copy(savingFor = -1,
                            journey = c.journey.copy(saveWonder = !c.journey.saveWonder,saveLevel = 0))) }) {
                            Text((if (c.journey.saveWonder) "★ " else "☆ ") + campaignText("Réserver le coût du chantier","Reserve construction cost"))
                        }
                        Text("${p.business.emoji} ${p.business.level}/${p.required} · " +
                            campaignText("Production gérée", "Managed base") +
                            " ${money(s.automatedBaseIncomePerSecond)}/${money(p.production)} /s")
                        Button(enabled = p.ready(s), onClick = vm::buildWonder) {
                            Text(campaignText("Construire", "Build") + " · ${money(p.cost)}")
                        }
                        if (c.sponsored < today && c.credit < 100) TextButton(enabled = rewardInProgress == null, onClick = {
                            vm.requestCampaignVideo(RewardPlacement.EVENT_BONUS)
                        }) { Text(campaignText("▶ Vidéo · −10 % du coût initial", "▶ Video · −10% of base cost")) }
                    }
                }
                HorizontalDivider()
                }
                3 -> FleetPanel(vm, s) { showSummary = true }
                }
                if (page == 0) {
                Text("✦ ${c.cycles} · " + campaignText("Record", "Record") + " ${money(s.eraLifetimeCash)}")
                if (s.prestigePoints == Int.MAX_VALUE) Text("→ ${money(c.nextCycle)}")
                if (c.history.isNotEmpty()) Text("↻ " + c.history.joinToString(" · ") { money(it) })
                val styles = campaignText("Classique|Aurore|Crépuscule|Nébuleuse","Classic|Dawn|Twilight|Nebula").split('|')
                TextButton(enabled = rank >= 40, onClick = {
                    vm.updateCampaign(c.copy(style = (c.style + 1) % (rank / 10 - 2)))
                }) { Text("40 / 50 / 60 · " + styles[c.style]) }
                TextButton(onClick = { vm.updateCampaign(c.copy(quality = GraphicsQuality.entries[(c.quality.ordinal + 1) % 4])) }) {
                    Text(campaignText("Graphismes", "Graphics") + " · ${c.quality}")
                }
                }
                    }
                }
            }
        }
    }
}
