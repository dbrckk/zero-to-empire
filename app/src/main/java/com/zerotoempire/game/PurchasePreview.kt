package com.zerotoempire.game

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.ceil

@Composable
internal fun modeTitle(mode: BuyMode) = when (mode) {
    BuyMode.MILESTONE -> stringResource(R.string.buy_mode_next)
    BuyMode.MAX -> "MAX"
    else -> "×${mode.fixedCount}"
}

internal fun BulkQuote.displayPrice(business: Business): Double =
    if (totalCost > 0) totalCost else business.nextCost

@Composable
internal fun fundingLabel(state: GameState, cost: Double): String {
    val shortfall = cost - state.cash
    if (shortfall <= 0) return ""
    val rate = state.incomePerSecond
    val wait = if (rate > 0) ceil(shortfall / rate).toLong() else Long.MAX_VALUE
    return if (wait in 1..604800L) "≈ " + shortTime(wait)
    else campaignText("Manque ", "Need ") + EmpireNumberFormat.money(shortfall)
}

@Composable
private fun MilestonePreview(business: Business) {
    val next = business.nextMilestone ?: return
    val start = GameEconomy.milestoneLevelsUpTo(business.level).lastOrNull() ?: 0
    val levels = next - business.level
    val price = EmpireNumberFormat.money(BulkPurchase.cost(business, levels))
    val art = canonicalBusinessRasterRes(business.id, next)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (art != null) Image(painterResource(art), null, Modifier.size(72.dp))
        Column(Modifier.weight(1f),verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(campaignText("Prochain palier", "Next milestone") + " · LV $next", color = EmpireColors.GoldBright)
            LinearProgressIndicator(
                progress = { (business.level - start).toFloat() / (next - start) },
                modifier = Modifier.fillMaxWidth(), color = EmpireColors.Gold, trackColor = EmpireColors.SurfaceHigh
            )
            Text("+$levels · $price", fontSize = 14.sp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PurchaseModeSheet(
    state: GameState,
    business: Business,
    selected: BuyMode,
    onSelect: (BuyMode) -> Unit,
    dismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = dismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = EmpireColors.DeepSpace, contentColor = EmpireColors.TextPrimary) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(businessName(business) + " · LV ${business.level}", fontSize = 24.sp, fontFamily = EmpireTitleFont)
            MilestonePreview(business)
            Text(campaignText("Choisis la quantité. Confirme l’achat dans la ville.",
                "Choose a quantity. Confirm the purchase in the city."), color = EmpireColors.TextSecondary, fontSize = 14.sp)
            Column(Modifier.selectableGroup(),verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BuyMode.entries.forEach { mode ->
                    val quote = BulkPurchase.quote(business,state.cash,mode)
                    val cost = quote.displayPrice(business)
                    val active = mode == selected
                    val canBuy = quote.valid && cost <= state.cash
                    val detail = if (canBuy) {
                        // Include milestone boosts and permanent bonuses through the same settlement as a purchase.
                        val after = RewardSettlement.purchase(state, Order(business.id,quote.count,cost),System.currentTimeMillis())
                        val gain = (after.incomePerSecond - state.incomePerSecond).coerceAtLeast(0.0)
                        "+${quote.count} · +${EmpireNumberFormat.money(gain)}/s"
                    } else fundingLabel(state,cost)
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(if (active) EmpireColors.SurfaceHigh else EmpireColors.Surface)
                        .selectable(active, role = Role.RadioButton, onClick = { onSelect(mode) })
                        .heightIn(min = 60.dp).padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(modeTitle(mode), Modifier.weight(1f), fontWeight = FontWeight.Bold,
                            color = if (active) EmpireColors.GoldBright else Color.White)
                        Column(Modifier.weight(1.7f), horizontalAlignment = Alignment.End) {
                            Text(EmpireNumberFormat.money(cost),fontWeight = FontWeight.Bold)
                            Text(detail, fontSize = 13.sp, color = if (canBuy) EmpireColors.Cyan else EmpireColors.TextSecondary)
                        }
                        RadioButton(selected = active, onClick = null, modifier = Modifier.padding(start = 12.dp))
                    }
                }
            }
            TextButton(onClick = dismiss, modifier = Modifier.fillMaxWidth()) {
                Text(campaignText("Fermer", "Close"))
            }
        }
    }
}
