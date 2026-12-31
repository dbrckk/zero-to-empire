package com.zerotoempire.game

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import kotlinx.coroutines.delay

/** A single foreground clock shared by the dock, daily drop and weekly goals. */
@Composable
internal fun rememberCampaignDate(): State<LocalDate> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return produceState(LocalDate.now(), lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val now = ZonedDateTime.now()
                value = now.toLocalDate()
                val midnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
                // Follow local midnight and DST, while noticing foreground time/zone edits.
                val wait = Duration.between(now.toInstant(), midnight.toInstant()).toMillis()
                delay(wait.coerceIn(100L, 60_000L))
            }
        }
    }
}

internal fun PlayerMeta.canClaimDailyOn(day: Long): Boolean = lastDailyClaimEpochDay < day

internal fun PlayerMeta.activeStreakOn(day: Long): Int =
    if (lastDailyClaimEpochDay >= day - 1) streakDays.coerceAtLeast(0) else 0

internal fun PlayerMeta.nextDailyStreakOn(day: Long): Int =
    activeStreakOn(day).coerceIn(0, Int.MAX_VALUE - 1) + 1
