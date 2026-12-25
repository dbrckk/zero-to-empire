package com.zerotoempire.game

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun SfxRuntime(vm: GameViewModel) {
    val state = vm.state.collectAsStateWithLifecycle().value
    val meta = vm.meta.collectAsStateWithLifecycle().value
    val celebration = vm.celebration.collectAsStateWithLifecycle().value

    val tracker = remember { SfxTracker() }

    LaunchedEffect(meta.totalTaps) {
        if (tracker.initialized && meta.totalTaps > tracker.taps) {
            val burst = (meta.totalTaps - tracker.taps).coerceAtMost(4L).toInt()
            tracker.combo = if (burst > 1) (tracker.combo + burst).coerceAtMost(6) else (tracker.combo + 1).coerceAtMost(6)
            val volume = (.68f + tracker.combo * .035f).coerceAtMost(.92f)
            GameSfxBus.play(PremiumSfxCue.TAP, volume, tracker.combo)
        } else if (tracker.initialized) {
            tracker.combo = 0
        }
        tracker.taps = meta.totalTaps
    }
    val manualPurchaseCue = vm.manualPurchaseCue.collectAsStateWithLifecycle().value
    LaunchedEffect(manualPurchaseCue) {
        if (tracker.initialized && manualPurchaseCue > tracker.purchaseCue) GameSfxBus.play(PremiumSfxCue.PURCHASE, .82f)
        tracker.purchaseCue = manualPurchaseCue
    }
    LaunchedEffect(state.hiredManagerIds.size) {
        if (tracker.initialized && state.hiredManagerIds.size > tracker.managers) GameSfxBus.play(PremiumSfxCue.HIRE, .95f)
        tracker.managers = state.hiredManagerIds.size
    }
    val visibleDistricts = ContentUnlocks.visibleBusinesses(state).size
    LaunchedEffect(visibleDistricts) {
        if (tracker.initialized && visibleDistricts > tracker.districts) GameSfxBus.play(PremiumSfxCue.MILESTONE, .92f)
        tracker.districts = visibleDistricts
    }
    LaunchedEffect(meta.streakDays, meta.claimedMissionIds.size, meta.claimedAchievementIds.size, meta.claimedChallengeIds.size) {
        val rewardScore = meta.claimedMissionIds.size + meta.claimedAchievementIds.size + meta.claimedChallengeIds.size
        if (tracker.initialized && rewardScore > tracker.rewardScore) GameSfxBus.play(PremiumSfxCue.REWARD, .90f)
        tracker.rewardScore = rewardScore
    }
    LaunchedEffect(meta.prestigeCount) {
        if (tracker.initialized && meta.prestigeCount > tracker.prestiges) GameSfxBus.play(PremiumSfxCue.PRESTIGE, 1f)
        tracker.prestiges = meta.prestigeCount
    }
    LaunchedEffect(celebration?.title, celebration?.accent) {
        if (celebration != null && celebration.title != tracker.celebrationTitle) {
            when (celebration.accent) {
                "MILESTONE" -> GameSfxBus.play(PremiumSfxCue.MILESTONE, 1f)
                "NEW ERA", "ERA", "PRESTIGE" -> GameSfxBus.play(PremiumSfxCue.PRESTIGE, 1f)
                else -> GameSfxBus.play(PremiumSfxCue.REWARD, .88f)
            }
            tracker.celebrationTitle = celebration.title
        }
    }

    LaunchedEffect(Unit) { tracker.initialized = true }
}

private class SfxTracker {
    var initialized = false
    var taps = 0L
    var purchaseCue = 0L
    var managers = 0
    var districts = 0
    var rewardScore = 0
    var prestiges = 0
    var celebrationTitle: String? = null
    var combo = 0
}
