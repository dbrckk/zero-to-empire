package com.zerotoempire.game

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun EmpireSummaryAction(open: () -> Unit) {
    EmpireGoldButton(
        campaignText("Voir le bilan de l’empire", "View empire summary"),
        open,
        Modifier.fillMaxWidth(),
    )
}

@Composable
internal fun EmpireSummary(state: GameState, meta: PlayerMeta, close: () -> Unit) {
    val fleet = state.campaign.journey.fleet
    val colonies = listOf("Asterra", "Ferrum", "Nébulis")
    val bonuses = listOf(
        campaignText("Revenus +5 %", "Income +5%"),
        campaignText("Recrutement −5 %", "Hiring −5%"),
        campaignText("Hors ligne +1 h", "Offline +1 h"),
    )
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(Modifier.fillMaxWidth().height(204.dp).clip(RoundedCornerShape(22.dp))) {
                Image(painterResource(CityArt.horizons.last()), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, EmpireColors.Void))))
                Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                    Text(campaignText("Bilan de l’empire", "Empire summary"), Modifier.semantics { heading() },
                        color = EmpireColors.GoldBright, fontFamily = EmpireTitleFont, fontSize = 25.sp)
                    Text(campaignText("De ton premier stand à trois colonies", "From your first stand to three colonies"),
                        color = EmpireColors.TextPrimary)
                }
            }
            Text(campaignText(
                "Les six merveilles sont achevées. Asterra, Ferrum et Nébulis ont rejoint ton empire.",
                "All six wonders are complete. Asterra, Ferrum and Nébulis have joined your empire.",
            ))
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (maxWidth < 345.dp || LocalDensity.current.fontScale > 1.3f) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        colonies.forEachIndexed { index, name ->
                            ColonySummary(index, name, bonuses[index], Modifier.fillMaxWidth())
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        colonies.forEachIndexed { index, name ->
                            ColonySummary(index, name, bonuses[index], Modifier.weight(1f))
                        }
                    }
                }
            }
            EmpirePanel(modifier = Modifier.fillMaxWidth(), accent = EmpireColors.Gold) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    SummaryLine(campaignText("Record de capital", "Capital record"), EmpireNumberFormat.money(state.eraLifetimeCash))
                    SummaryLine(campaignText("Ascensions", "Ascensions"), meta.prestigeCount.toString())
                    SummaryLine(campaignText("Reliques", "Relics"), "${fleet.collection.relics.size}/36")
                    SummaryLine(campaignText("Cycles de transcendance", "Transcendence cycles"), state.campaign.cycles.toString())
                }
            }
            Text(campaignText(
                "Poursuis la collection du musée ou développe ton héritage par la transcendance.",
                "Keep collecting museum relics or grow your legacy through transcendence.",
            ), color = EmpireColors.TextSecondary)
        }
        TextButton(close, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(campaignText("Revenir à la dynastie", "Return to dynasty"), color = EmpireColors.GoldBright)
        }
    }
}

@Composable
private fun ColonySummary(index: Int, name: String, bonus: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(EmpireColors.Surface)) {
        Image(painterResource(CityArt.planets[index]), null,
            Modifier.fillMaxWidth().height(78.dp), contentScale = ContentScale.Crop)
        Text(name, Modifier.padding(start = 8.dp, top = 7.dp), fontWeight = FontWeight.Bold)
        Text(bonus, Modifier.padding(horizontal = 8.dp).padding(bottom = 8.dp),
            color = EmpireColors.Cyan, fontSize = 12.sp)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SummaryLine(label: String, value: String) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        Text(label, color = EmpireColors.TextSecondary)
        Text(value, color = EmpireColors.GoldBright, fontWeight = FontWeight.Bold)
    }
}
