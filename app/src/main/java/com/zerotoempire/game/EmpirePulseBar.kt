package com.zerotoempire.game

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextOverflow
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
fun EmpirePulseBar(state: GameState, modifier: Modifier = Modifier, showBoost: Boolean = true) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.boostEndsAtMillis) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1_000L)
        }
    }
    val event = LiveOps.currentEvent()
    val boostRemaining = (state.boostEndsAtMillis - nowMillis).coerceAtLeast(0L)
    val showBoostCard = showBoost && boostRemaining > 0L
    if (event == null && !showBoostCard) return

    Row(
        modifier.fillMaxWidth().padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (event != null) {
            val eventName = liveEventName(event)
            val eventDescription = liveEventDescription(event)
            EmpirePanel(
                modifier = Modifier
                    .weight(1f)
                    .semantics { stateDescription = "$eventName, ×${event.incomeMultiplier}" },
                shape = RoundedCornerShape(14.dp),
                accent = EmpireColors.Gold,
            ) {
                Row(
                    Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${event.icon} ${eventName.uppercase()}  ×${event.incomeMultiplier}",
                        color = EmpireColors.GoldBright,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = .8.sp,
                        maxLines = 1,
                    )
                    Text(
                        eventDescription,
                        color = EmpireColors.TextSecondary,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 8.dp).weight(1f),
                    )
                }
            }
        }
        if (showBoostCard) {
            val boostLabel = stringResource(R.string.pulse_boost)
            val boostRemainingLabel = formatBoostRemaining(boostRemaining)
            EmpirePanel(
                modifier = Modifier.semantics {
                    stateDescription = "$boostLabel $boostRemainingLabel"
                },
                shape = RoundedCornerShape(14.dp),
                accent = EmpireColors.Cyan,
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
