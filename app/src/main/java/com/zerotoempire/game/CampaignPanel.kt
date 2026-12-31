package com.zerotoempire.game

import androidx.compose.foundation.layout.*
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
    val settings by GameSettings.state.collectAsStateWithLifecycle()
    val c = s.campaign
    val rank = DynastyProgression.status(s,m).rank.level
    val missions = c.missions(m)
    val ready = missions.filterIndexed { i, mission ->
        c.collected and (1 shl i) == 0 && mission.progress >= mission.target
    }.sumOf { it.gems }
    val today = LocalDate.now().toEpochDay()
    var open by remember { mutableStateOf(false) }
    val title = campaignText("Dynastie", "Dynasty") + "  $rank   ·   ✦ ${c.steps}/30"
    EmpireGoldButton(text = title + if (ready > 0) "   +$ready ◆" else "   ›",
        onClick = { vm.ensureChallengeWeek(); open = true },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp))
    if (!open) return
    fun money(value: Double) = EmpireNumberFormat.money(value)
    AlertDialog(onDismissRequest = { open = false }, title = { Text(title) },
        confirmButton = { TextButton(onClick = { open = false }) { Text(campaignText("Fermer","Close")) } },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(specialtyLabel(c.specialty), fontWeight = FontWeight.Bold)
                Text(campaignText("Hors ligne", "Offline") + " · ${money(s.automatedIncomePerSecond * s.offlineRate)}/s · ${s.offlineHours} h max")
                Text(when (weekFocus(LocalDate.now())) {
                    0 -> campaignText("Lun–jeu · production +10 %", "Mon–Thu · income +10%")
                    1 -> campaignText("Cette semaine · recrutement −10 %", "This week · hiring −10%")
                    else -> campaignText("Cette semaine · construction −10 %", "This week · construction −10%")
                })
                val best = ContentUnlocks.visibleBusinesses(s).filter { it.level < Int.MAX_VALUE && it.nextCost > 0 }
                    .maxByOrNull { (s.businessIncome(it.copy(level = it.level + 1)) - s.businessIncome(it)) / it.nextCost }
                if (best != null) {
                    val wait = if (best.nextCost <= s.cash) "✓" else if (s.incomePerSecond <= 0) "—"
                        else "≈ ${kotlin.math.ceil((best.nextCost - s.cash) / s.incomePerSecond).toLong()} s"
                    Text(campaignText("Meilleur rendement", "Best return") + " · ${best.emoji} ${best.name} · $wait")
                }
                ContentUnlocks.nextHiddenBusiness(s)?.let {
                    Text("→ ${it.emoji} ${it.name} · ${money(ContentUnlocks.thresholdForBusiness(it.id))}")
                }
                HorizontalDivider()
                Text(campaignText("Aujourd’hui · coffre ×2 pendant 10 min", "Today · chest with 10 min ×2"), fontWeight = FontWeight.Bold)
                val names = listOf(campaignText("Touches","Taps"), campaignText("Niveaux","Levels"), campaignText("Orbes","Orbs"))
                missions.forEachIndexed { i, goal ->
                    val claimed = c.collected and (1 shl i) != 0
                    Text("${goal.icon} ${names[i]}   ${goal.progress.coerceIn(0L,goal.target.toLong())}/${goal.target}   " +
                        if (claimed) "✓" else "+${goal.gems} ◆")
                }
                if (ready > 0) Button(onClick = vm::collectDaily) { Text(campaignText("Collecter", "Collect") + " +$ready ◆") }
                if (m.lastDailyClaimEpochDay == today && c.doubled != today) {
                    TextButton(onClick = { vm.requestCampaignVideo(RewardPlacement.DAILY_BONUS) }) {
                        Text(campaignText("▶ Vidéo · doubler les gemmes du jour", "▶ Video · double login gems"))
                    }
                }
                HorizontalDivider()
                Text(campaignText("4 défis hebdomadaires · +50 ◆ et 15 min ×2",
                    "4 weekly challenges · +50 ◆ and 15 min ×2"))
                Text(campaignText("Gérants", "Managers"), fontWeight = FontWeight.Bold)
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
                                    savingManager = b.level > 0))
                            }) {
                                Text((if (c.savingFor == b.id) "★ " else "☆ ") +
                                    if (b.level > 0) Managers.catalog[b.id].name else b.name)
                            }
                        }
                    }
                    Text(campaignText("20 · ✓ autorise les achats. ★ réserve le prix indiqué par le commerce ou le gérant.",
                        "20 · ✓ allows purchases. ★ reserves the cost of the business or manager."))
                    c.slots.forEachIndexed { index, slot ->
                        Row {
                            TextButton(enabled = rank >= 30, onClick = {
                                vm.updateCampaign(c.copy(slots = c.slots.mapIndexed { i, a ->
                                    if (i == index) c.config() else a
                                }))
                            }) { Text("30 · " + campaignText("Sauver","Save") + " ${index+1}") }
                            if (slot != null) TextButton(enabled = rank >= 30,
                                onClick = { vm.updateCampaign(c.use(slot)) }) { Text(campaignText("Charger","Load")) }
                        }
                    }
                }
                Text(campaignText("Merveilles · ère 11", "Wonders · era 11"), fontWeight = FontWeight.Bold)
                val wonders = campaignText(
                    "Banque · revenus +5%|Centre de commande · recrutement −10%|Réacteur stellaire · touches +10%|Portail dimensionnel · hors ligne +2 h|Forge cosmique · durées +10%|Cœur de l’univers · gérants +10%",
                    "Bank · income +5%|Command center · hiring −10%|Stellar reactor · taps +10%|Dimensional portal · offline +2 h|Cosmic forge · durations +10%|Heart of the universe · managed +10%"
                ).split('|')
                wonders.forEachIndexed { i, name ->
                    val done = (c.steps - 5 * i).coerceIn(0,5)
                    Text("$name\n" + "◆".repeat(done) + "◇".repeat(5 - done))
                    s.project()?.takeIf { it.index == i }?.let { p ->
                        Text("${p.business.emoji} ${p.business.level}/${p.required} · " +
                            campaignText("Production gérée", "Managed base") +
                            " ${money(s.automatedBaseIncomePerSecond)}/${money(p.production)} /s")
                        Button(enabled = p.ready(s), onClick = vm::buildWonder) {
                            Text(campaignText("Construire", "Build") + " · ${money(p.cost)}")
                        }
                        if (c.sponsored != today && c.credit < 100) TextButton(onClick = {
                            vm.requestCampaignVideo(RewardPlacement.EVENT_BONUS)
                        }) { Text(campaignText("▶ Vidéo · −10 % du coût initial", "▶ Video · −10% of base cost")) }
                    }
                }
                HorizontalDivider()
                Text("✦ ${c.cycles} · " + campaignText("Record", "Record") + " ${money(s.eraLifetimeCash)}")
                if (s.prestigePoints == Int.MAX_VALUE && c.cycles < 271) Text("→ ${money(c.nextCycle)}")
                if (c.history.isNotEmpty()) Text("↻ " + c.history.joinToString(" · ") { money(it) })
                val styles = campaignText("Classique|Aurore|Crépuscule|Nébuleuse","Classic|Dawn|Twilight|Nebula").split('|')
                TextButton(enabled = rank >= 40, onClick = {
                    vm.updateCampaign(c.copy(style = (c.style + 1) % (rank / 10 - 2)))
                }) { Text("40 / 50 / 60 · " + styles[c.style]) }
                TextButton(onClick = { vm.updateCampaign(c.copy(quality = GraphicsQuality.entries[(c.quality.ordinal + 1) % 4])) }) {
                    Text(campaignText("Graphismes", "Graphics") + " · ${c.quality}")
                }
            }
        })
}
