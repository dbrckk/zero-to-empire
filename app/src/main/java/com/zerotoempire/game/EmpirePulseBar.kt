package com.zerotoempire.game

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * Surfaces the weekend live event and the active ×2 profit boost with a live countdown.
 * Both multipliers were already applied by the economy but were invisible to players.
 */
@Composable
fun EmpirePulseBar(state: GameState, modifier: Modifier = Modifier) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.boostEndsAtMillis) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1_000L)
        }
    }
    val event = LiveOps.currentEvent()
    val boostRemaining = (state.boostEndsAtMillis - nowMillis).coerceAtLeast(0L)
    if (event == null && boostRemaining <= 0L) return

    Row(
        modifier.fillMaxWidth().padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (event != null) {
            Surface(
                color = EmpireColors.Gold.copy(alpha = .12f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).border(1.dp, EmpireColors.Gold.copy(alpha = .30f), RoundedCornerShape(14.dp))
                    .semantics { stateDescription = "${event.name} live event, income multiplied by ${event.incomeMultiplier}" }
            ) {
                Column(Modifier.padding(horizontal = 11.dp, vertical = 8.dp)) {
                    Text("${event.icon} ${event.name.uppercase()}  ×${event.incomeMultiplier}", color = EmpireColors.GoldBright, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = .8.sp)
                    Text(event.description, color = EmpireColors.TextSecondary, fontSize = 10.sp)
                }
            }
        }
        if (boostRemaining > 0L) {
            Surface(
                color = EmpireColors.Cyan.copy(alpha = .12f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.border(1.dp, EmpireColors.Cyan.copy(alpha = .30f), RoundedCornerShape(14.dp))
                    .semantics { stateDescription = "Profit boost active for ${formatBoostRemaining(boostRemaining)}" }
            ) {
                Column(Modifier.padding(horizontal = 11.dp, vertical = 8.dp)) {
                    Text(stringResource(R.string.pulse_boost), color = EmpireColors.Cyan, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = .8.sp)
                    Text(formatBoostRemaining(boostRemaining), color = EmpireColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

private fun formatBoostRemaining(millis: Long): String {
    val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return when {
        hours > 0L -> "${hours}h ${minutes.toString().padStart(2, '0')}m"
        minutes > 0L -> "${minutes}m ${seconds.toString().padStart(2, '0')}s"
        else -> "${seconds}s"
    }
}
