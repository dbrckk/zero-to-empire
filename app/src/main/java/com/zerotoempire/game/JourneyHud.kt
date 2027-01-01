package com.zerotoempire.game

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

internal fun shortTime(seconds: Long): String {
    val n = seconds.coerceAtLeast(0)
    return when {
        n >= 86400 -> "${n / 3600} h"
        n >= 3600 -> "${n / 3600} h ${n % 3600 / 60} min"
        n >= 60 -> "${n / 60} min ${n % 60} s"
        else -> "$n s"
    }
}

@Composable
internal fun JourneyBar(vm: GameViewModel) {
    val s by vm.state.collectAsStateWithLifecycle()
    val m by vm.meta.collectAsStateWithLifecycle()
    val c = s.campaign
    val badge = c.missions(m).filterIndexed { i, mission ->
        c.collected and (1 shl i) == 0 && mission.progress >= mission.target
    }.sumOf { it.gems }
    val boost = (s.boostEndsAtMillis - System.currentTimeMillis()) / 1000
    Row(Modifier.fillMaxWidth().background(EmpireColors.DeepSpace).statusBarsPadding().padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("CAPITAL",color = EmpireColors.TextSecondary,fontSize = 12.sp)
            Text(EmpireNumberFormat.money(s.cash),color = EmpireColors.GoldBright,fontWeight = FontWeight.Black,fontSize = 19.sp,style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"))
            Text("+" + EmpireNumberFormat.compact(s.incomePerSecond) + "/s",color = EmpireColors.Cyan,fontSize = 12.sp)
        }
        Column(horizontalAlignment = Alignment.End) {
            if (boost > 0) Text("×2 " + shortTime(boost),color = EmpireColors.Success,fontSize = 11.sp)
            if (s.eventMultiplier > 1) Text("⚡ ×${s.eventMultiplier}",color = EmpireColors.GoldBright,fontSize = 11.sp)
        }
        TextButton(onClick = { vm.showDynasty(0) }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(campaignText("Dynastie","Dynasty") + when {
                badge > 0 -> "  +$badge ◆"
                c.journey.fleet.ready(System.currentTimeMillis()) -> "  ✦"
                c.journey.tree.available(c.cycles) > 0 -> "  ↑"
                else -> "  ›"
            },color = EmpireColors.Gold,fontWeight = FontWeight.Bold)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun JourneyGoal(vm: GameViewModel, s: GameState, openAscension: () -> Unit) {
    val m by vm.meta.collectAsStateWithLifecycle()
    val step = ProgressionEngine.guideStep(s, m)
    val stand = s.businesses.first()
    val shop = s.businesses[1]
    val shopUnlock = ContentUnlocks.thresholdForBusiness(shop.id)
    val addShop = step == 2 && stand.level >= 5
    val shopLocked = addShop && !ContentUnlocks.isBusinessVisible(shop.id, s.eraLifetimeCash)
    val project = s.project()
    val firstAscensionReady = m.prestigeCount == 0 && Progression.prestigeReward(s.lifetimeCash) > 0
    val ascend = step == 5 || firstAscensionReady && step < 0
    val colonies = step < 0 && s.campaign.steps >= 30 && !ascend
    val wonder = step < 0 && project != null && !ascend && !colonies
    val visible = ContentUnlocks.visibleBusinesses(s)
    val suggested = when {
        step == 4 -> visible.mapNotNull { business ->
            val quote = BulkPurchase.quote(business, s.cash, BuyMode.X10)
            InvestmentPlanner.level(business, quote.count)?.takeIf { it.levels >= 2 }
        }.maxByOrNull { InvestmentPlanner.score(s, it) } ?: InvestmentPlanner.level(stand, 2)
        step < 0 && !ascend && !wonder && !colonies -> visible.mapNotNull { InvestmentPlanner.level(it, 1) }
            .maxByOrNull { InvestmentPlanner.score(s, it) }
        else -> null
    }
    val target = when {
        ascend -> 1_000_000.0
        shopLocked -> shopUnlock
        addShop -> shop.nextCost
        step in 1..2 -> stand.nextCost
        step == 3 -> s.hireCost(Managers.catalog.first())
        wonder -> project?.cost ?: 0.0
        else -> suggested?.price ?: 0.0
    }
    val balance = when {
        ascend -> s.lifetimeCash
        shopLocked -> s.eraLifetimeCash
        else -> s.cash
    }
    val label = when {
        ascend -> if (firstAscensionReady) campaignText("Première ascension disponible", "First ascension ready")
            else campaignText("Prépare ta première ascension", "Prepare your first ascension")
        step == 0 -> campaignText("Produis du capital avec le noyau", "Generate capital with the core")
        step == 1 -> campaignText("Ouvre ton premier commerce", "Open your first business")
        shopLocked -> campaignText("Débloque la boutique", "Unlock the shop")
        addShop -> campaignText("Ouvre la boutique", "Open the shop")
        step == 2 -> campaignText("Développe le stand", "Grow the street stand") + " · ${stand.level}/5"
        step == 3 -> campaignText("Recrute Maya pour gagner hors ligne", "Hire Maya to earn offline")
        step == 4 -> campaignText("Essaie un achat groupé", "Try a bulk purchase")
        colonies -> campaignText("Explore les colonies", "Explore the colonies")
        wonder -> campaignText("Voir le chantier actif", "View the active project")
        suggested != null -> businessName(s.businesses[suggested.id])
        else -> campaignText("Bilan", "Overview")
    }

    val action = when {
        ascend -> campaignText("Voir l’ascension", "View ascension")
        step == 0 -> campaignText("Activer le noyau", "Tap the core")
        step == 1 || addShop -> campaignText("Ouvrir", "Open")
        step == 3 -> campaignText("Recruter Maya", "Hire Maya")
        colonies -> campaignText("Carte", "Map")
        wonder -> campaignText("Voir le chantier", "View project")
        suggested != null -> campaignText("Acheter", "Buy") + " +${suggested.levels}"
        step == 2 -> campaignText("Améliorer le stand", "Upgrade stand") + " +1"
        else -> campaignText("Voir le bilan", "View overview")
    }
    val enabled = ascend || colonies || wonder || !shopLocked && target <= balance
    EmpirePanel(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp), accent = EmpireColors.Cyan) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            Text(if (step >= 0) "${step + 1}/6 · $label" else label,
                modifier = Modifier.semantics { heading() }, fontSize = 14.sp,
                fontWeight = FontWeight.Bold, color = EmpireColors.TextPrimary)
            if (target > 0) {
                val text = if (ascend || shopLocked) {
                    "${EmpireNumberFormat.money(balance)} / ${EmpireNumberFormat.money(target)}"
                } else {
                    val wait = fundingLabel(s, target)
                    EmpireNumberFormat.money(target) + if (wait.isBlank()) "" else " · $wait"
                }
                Text(text, fontSize = 12.sp, color = EmpireColors.Cyan)
                LinearProgressIndicator(
                    progress = { (balance / target).coerceIn(0.0, 1.0).toFloat() },
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    color = EmpireColors.Cyan, trackColor = EmpireColors.SurfaceHigh,
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(enabled = enabled, modifier = Modifier.heightIn(min = 48.dp), onClick = {
                    when {
                        ascend -> openAscension()
                        step == 0 -> vm.tap()
                        addShop -> vm.buyBulk(shop.id, BuyMode.X1)
                        step in 1..2 -> vm.buyBulk(stand.id, BuyMode.X1)
                        step == 3 -> vm.hireManager(0)
                        colonies -> vm.showDynasty(3)
                        wonder -> vm.showDynasty(2)
                        suggested != null -> {
                            val b = s.businesses[suggested.id]
                            vm.buyBulk(b.id, if (step == 4) BuyMode.X10 else BuyMode.X1,
                                b.level, BulkQuote(suggested.levels, suggested.price))
                        }
                        else -> vm.showDynasty(0)
                    }
                }) { Text(action, color = if (enabled) EmpireColors.Gold else EmpireColors.TextSecondary) }
                if (step >= 0) TextButton(onClick = vm::skipGuide, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(campaignText("Passer", "Skip"))
                }
            }
        }
    }
}
