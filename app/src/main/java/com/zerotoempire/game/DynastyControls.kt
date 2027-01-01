package com.zerotoempire.game

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
internal fun ProgressionSummary(vm: GameViewModel,s: GameState) {
    val c = s.campaign
    val j = c.journey
    val tree = j.tree
    val points = tree.available(c.cycles)
    HorizontalDivider()
    Text(campaignText("Transcendance","Transcendence") + " · $points ✦",color = EmpireColors.GoldBright,fontWeight = FontWeight.Bold)
    Text(campaignText("Un point par cycle, jusqu’à neuf. Les cycles suivants décernent des étoiles.",
        "One point per cycle up to nine. Further cycles award stars."))
    if (c.cycles > 9) Text("★ ×${c.cycles - 9}")
    val labels = campaignText("Expansion · revenus +3 %|Influence · toucher +5 %|Héritage · hors ligne +2 pts",
        "Expansion · income +3%|Influence · taps +5%|Legacy · offline +2 pts").split('|')
    var choice by remember { mutableIntStateOf(-1) }
    labels.forEachIndexed { index, label ->
        TextButton(onClick = { choice = index }, enabled = points > 0 && tree.ranks[index] < 3) {
            Text("$label    ${tree.ranks[index]}/3",color = EmpireColors.TextPrimary)
        }
    }
    if (choice >= 0) AlertDialog(onDismissRequest = { choice = -1 },
        title = { Text(labels[choice]) },text = { Text(campaignText("Dépenser définitivement 1 point ?","Spend 1 point permanently?")) },
        confirmButton = { TextButton(onClick = { vm.investPoint(choice); choice = -1 }) { Text("+1 ✦") } },
        dismissButton = { TextButton(onClick = { choice = -1 }) { Text(campaignText("Annuler","Cancel")) } })
    HorizontalDivider()
    Text(campaignText("Maîtrises","Masteries") + " · ${j.mastery.ranks.sum()}/70",color = EmpireColors.Cyan,fontWeight = FontWeight.Bold)
    Text(campaignText("+2 % par palier · niveaux 25, 50, 100, 250 et 500","+2% per tier · levels 25, 50, 100, 250 and 500"))
    s.businesses.forEach { b ->
        val rank = j.mastery.rank(b)
        Text(b.emoji + " " + businessName(b) + "   " + "◆".repeat(rank) + "◇".repeat(5 - rank) + "   +${2*rank}%")
    }
    if (j.receipts.isNotEmpty()) {
        HorizontalDivider()
        Text(campaignText("Dernières récompenses","Recent rewards"),color = EmpireColors.Gold)
        j.receipts.forEach { Text(it) }
    }
}

@Composable
internal fun AutomationPreview(s: GameState,rank: Int,enabled: Boolean) {
    val date = LocalDate.now()
    val decision = if (enabled) InvestmentPlanner.automaticDecision(s, rank, System.currentTimeMillis(), date) else null
    val reserved = decision?.protectedCapital ?: InvestmentPlanner.protectedCapital(s, rank, date)
    val status = when {
        decision == null -> campaignText("Investissements désactivés", "Investments disabled")
        decision.batch.orders.isNotEmpty() -> campaignText("Prochaine dépense", "Next expense") +
            " · " + EmpireNumberFormat.money(decision.batch.spent)
        else -> when (decision.wait) {
            AutoInvestmentWait.RETURN_REVIEW -> campaignText("Bilan hors ligne en cours", "Offline review pending")
            AutoInvestmentWait.FIRST_MANAGER -> campaignText("En attente du premier gérant", "Waiting for first manager")
            AutoInvestmentWait.EXCLUDED -> campaignText("Tous les gérants sont exclus", "All managers are excluded")
            AutoInvestmentWait.MANUAL_MILESTONE -> campaignText("Paliers à franchir manuellement", "Milestones require a manual purchase")
            AutoInvestmentWait.SAVINGS -> campaignText("Capital réservé pour un objectif", "Protecting savings for a goal")
            AutoInvestmentWait.NO_UPGRADES -> campaignText("Niveaux maximum atteints", "Maximum levels reached")
            else -> campaignText("Budget sous le seuil d’investissement", "Budget below investment threshold")
        }
    }
    Text(status, color = EmpireColors.Cyan)
    decision?.batch?.orders?.forEach { o ->
        val name = if (o.manager) Managers.catalog[o.id].name else businessName(s.businesses[o.id])
        Text("$name · ${EmpireNumberFormat.money(o.price)}")
    }
    if (reserved > 0) Text(campaignText("Capital protégé", "Protected capital") + " · " + EmpireNumberFormat.money(reserved))
}

@Composable
internal fun AutomationSlots(vm: GameViewModel,s: GameState,rank: Int) {
    val c = s.campaign
    Text(campaignText("Épargner pour un palier","Save for a milestone"),color = EmpireColors.Gold)
    s.businesses.filter { it.level > 0 && it.nextMilestone != null }.forEach { b ->
        val active = c.savingFor == b.id && c.journey.saveLevel > b.level
        TextButton(onClick = {
            vm.updateCampaign(c.copy(savingFor = if (active) -1 else b.id,savingManager = false,
                journey = c.journey.copy(saveWonder = false,saveLevel = if (active) 0 else b.nextMilestone ?: 0)))
        }) {
            Text((if (active) "★ " else "☆ ") + businessName(b) + " → ${b.nextMilestone}")
        }
    }
    var selected by remember { mutableIntStateOf(-1) }
    var name by remember { mutableStateOf("") }
    c.slots.forEachIndexed { index, slot ->
        Row {
            TextButton(enabled = rank >= 30,onClick = {
                name = c.journey.slotNames[index]
                selected = index
            }) { Text("30 · " + c.journey.slotNames[index].ifBlank { campaignText("Sauver","Save") + " ${index+1}" }) }
            if (slot != null) TextButton(enabled = rank >= 30,onClick = { vm.updateCampaign(c.use(slot)) }) {
                Text(campaignText("Charger","Load"))
            }
        }
    }
    if (selected >= 0) AlertDialog(onDismissRequest = { selected = -1 },
        title = { Text(if (c.slots[selected] == null) campaignText("Enregistrer","Save setup") else
            campaignText("Remplacer la configuration ?","Overwrite setup?")) },
        text = { OutlinedTextField(name,{ name = it.take(22) },singleLine = true,
            label = { Text(campaignText("Nom","Name")) }) },
        confirmButton = { TextButton(onClick = {
            vm.updateCampaign(c.copy(slots = c.slots.mapIndexed { i, a -> if (i == selected) c.config() else a },
                journey = c.journey.copy(slotNames = c.journey.slotNames.mapIndexed { i, a ->
                    if (i == selected) name.trim() else a
                })))
            selected = -1
        }) { Text(campaignText("Confirmer","Confirm")) } },
        dismissButton = { TextButton(onClick = { selected = -1 }) { Text(campaignText("Annuler","Cancel")) } })
}
