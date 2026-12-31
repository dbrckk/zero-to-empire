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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.delay

/**
 * Surfaces the weekend live event and the active ×2 profit boost with a live countdown.
 * Both multipliers were already applied by the economy but were invisible to players.
 */
@Composable
fun EmpirePulseBar(state: GameState, modifier: Modifier = Modifier) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val boostEnd = state.boostEndsAtMillis
    var nowMillis by remember(boostEnd) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(lifecycle, boostEnd) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val now = System.currentTimeMillis()
                nowMillis = now
                val local = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault())
                val nextDay = local.toLocalDate().plusDays(1).atStartOfDay(local.zone).toInstant().toEpochMilli()
                val untilNextDay = (nextDay - now).coerceAtLeast(1L)
                val untilExpiry = (boostEnd - now).coerceAtLeast(0L)
                // No per-second wakeups when the countdown is hidden. The daily
                // event still changes at local midnight, including DST boundaries.
                val delayMillis = if (untilExpiry > 0) minOf(1_000L, untilExpiry, untilNextDay) else untilNextDay
                delay(delayMillis)
            }
        }
    }
    val day = Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault()).toLocalDate()
    val event = LiveOps.currentEvent(day)
    val boostRemaining = (boostEnd - nowMillis).coerceAtLeast(0L)
    if (event == null && boostRemaining <= 0L) return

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
                Column(Modifier.padding(horizontal = 11.dp, vertical = 8.dp)) {
                    Text("${event.icon} ${eventName.uppercase()}  ×${event.incomeMultiplier}", color = EmpireColors.GoldBright, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = .8.sp)
                    Text(eventDescription, color = EmpireColors.TextSecondary, fontSize = 10.sp)
                }
            }
        }
        if (boostRemaining > 0L) {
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
                    Text(boostRemainingLabel, color = EmpireColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

private fun formatBoostRemaining(millis: Long): String {
    val nonNegativeMillis = millis.coerceAtLeast(0L)
    val totalSeconds = nonNegativeMillis / 1_000L + if (nonNegativeMillis % 1_000L > 0L) 1L else 0L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return when {
        hours > 0L -> "${hours}h ${minutes.toString().padStart(2, '0')}m"
        minutes > 0L -> "${minutes}m ${seconds.toString().padStart(2, '0')}s"
        else -> "${seconds}s"
    }
}
