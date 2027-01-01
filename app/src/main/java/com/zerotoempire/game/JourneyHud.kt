package com.zerotoempire.game

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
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
        TextButton(onClick = { vm.showDynasty(0) }) {
            Text(campaignText("Dynastie","Dynasty") + when {
                badge > 0 -> "  +$badge ◆"
                c.journey.fleet.ready(System.currentTimeMillis()) -> "  ✦"
                c.journey.tree.available(c.cycles) > 0 -> "  ↑"
                else -> "  ›"
            },color = EmpireColors.Gold,fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun JourneyGoal(vm: GameViewModel, s: GameState) {
    val m by vm.meta.collectAsStateWithLifecycle()
    val step = ProgressionEngine.guideStep(s,m)
    val project = s.project()
    val best = ContentUnlocks.visibleBusinesses(s).mapNotNull { InvestmentPlanner.level(it,1) }
        .maxByOrNull { InvestmentPlanner.score(s,it) }
    val maya = s.hireCost(Managers.catalog.first())
    val target = when (step) {
        1,2 -> s.businesses.first().nextCost
        3 -> maya
        4 -> BulkPurchase.quote(s.businesses.first(),s.cash,BuyMode.X10).takeIf { it.count >= 2 }?.totalCost ?: BulkPurchase.cost(s.businesses.first(),2)
        5 -> 1e6
        else -> if (step < 0) project?.cost ?: best?.price ?: 0.0 else 0.0
    }
    val balance = if (step == 5) s.lifetimeCash else s.cash
    val wait = if (target <= balance || s.incomePerSecond <= 0) "" else
        " · ≈ " + shortTime(kotlin.math.ceil((target - balance) / s.incomePerSecond).toLong())
    val label = when (step) {
        0 -> campaignText("Touche le noyau pour générer du capital","Tap the core to earn capital")
        1 -> campaignText("Ouvre ton premier commerce","Open your first business")
        2 -> campaignText("Stand · premier palier","Stand · first milestone") + " ${s.businesses.first().level}/10"
        3 -> campaignText("Recrute Maya pour gagner hors ligne","Hire Maya to earn offline")
        4 -> campaignText("Achète au moins deux niveaux en ×10","Buy at least two levels with ×10")
        5 -> campaignText("Prépare ta première ascension","Prepare your first ascension")
        else -> when {
            s.campaign.steps >= 30 -> campaignText("Explorer les colonies","Explore colonies")
            project != null -> campaignText("Merveille","Wonder") + " ${project.index + 1} · ${project.stage + 1}/5"
            best != null -> campaignText("Rendement","Best return") + " · " + businessName(s.businesses[best.id])
            else -> campaignText("Bilan","Overview")
        }
    }
    val action = {
        when (step) {
            0 -> vm.tap()
            1,2 -> vm.buyBulk(0,BuyMode.X1)
            3 -> vm.hireManager(0)
            4 -> vm.buyBulk(0,BuyMode.X10)
            5 -> vm.showDynasty(0)
            else -> when {
                s.campaign.steps >= 30 -> vm.showDynasty(3)
                project != null -> vm.showDynasty(2)
                best != null -> vm.buyBulk(best.id,BuyMode.X1)
                else -> vm.showDynasty(0)
            }
        }
        Unit
    }
    val enabled = target <= balance || step == 5 || step < 0 && (project != null || s.campaign.steps == 30)
    EmpirePanel(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),accent = EmpireColors.Cyan) {
        Column(Modifier.padding(horizontal = 12.dp,vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).heightIn(min = 48.dp),
                    verticalArrangement = Arrangement.Center) {
                    Text(if (step >= 0) "${step + 1}/6 · $label" else label,
                        fontSize = 14.sp,fontWeight = FontWeight.Bold,color = EmpireColors.TextPrimary)
                    if (target > 0 && s.campaign.steps < 30) Text(EmpireNumberFormat.money(target) + wait,
                        fontSize = 12.sp,color = EmpireColors.Cyan)
                }
                if (step >= 0) TextButton(onClick = vm::skipGuide) { Text(campaignText("Passer","Skip")) }
                TextButton(enabled = enabled,onClick = action) {
                    Text(if (step == 0 || step == 3 || step == 5 || project != null || s.campaign.steps == 30) "›"
                        else if (step == 4) "×10" else "+1",color = if (enabled) EmpireColors.Gold else EmpireColors.TextSecondary)
                }
            }
            if (target > 0 && s.campaign.steps < 30) LinearProgressIndicator(
                progress = { (balance / target).coerceIn(0.0,1.0).toFloat() },
                modifier = Modifier.fillMaxWidth(),color = EmpireColors.Cyan,trackColor = EmpireColors.SurfaceHigh)
        }
    }
}
