package com.zerotoempire.game

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Composable
fun SfxRuntime(vm: GameViewModel) {
    val managerCountFlow = remember(vm) {
        vm.state.map { it.hiredManagerIds.size }.distinctUntilChanged()
    }
    val managerCount = managerCountFlow.collectAsStateWithLifecycle(
        initialValue = vm.state.value.hiredManagerIds.size
    ).value
    val meta = vm.meta.collectAsStateWithLifecycle().value
    val ready = vm.ready.collectAsStateWithLifecycle().value
    val observed = ProgressSfxFrame(
        taps = meta.totalTaps,
        manualPurchases = vm.manualPurchaseCue.collectAsStateWithLifecycle().value,
        managers = managerCount,
        claims = meta.claimedMissionIds.size + meta.claimedAchievementIds.size + meta.claimedChallengeIds.size,
        ascensions = meta.prestigeCount,
        celebration = vm.celebration.collectAsStateWithLifecycle().value,
    )
    val tracker = remember(vm) { ProgressSfxTracker() }

    LaunchedEffect(ready, observed) {
        if (!vm.ready.value) {
            tracker.previous = null
            return@LaunchedEffect
        }
        // Read a single authoritative snapshot. Independently collected flows may
        // notify Compose on different frames for one ViewModel action.
        val currentMeta = vm.meta.value
        val frame = ProgressSfxFrame(
            taps = currentMeta.totalTaps,
            manualPurchases = vm.manualPurchaseCue.value,
            managers = vm.state.value.hiredManagerIds.size,
            claims = currentMeta.claimedMissionIds.size + currentMeta.claimedAchievementIds.size + currentMeta.claimedChallengeIds.size,
            ascensions = currentMeta.prestigeCount,
            celebration = vm.celebration.value,
        )
        val previous = tracker.previous
        tracker.previous = frame
        // Loaded saves establish the baseline, rather than replaying old purchases or hires.
        if (previous == null) return@LaunchedEffect

        val newCelebration = frame.celebration?.takeIf { it != previous.celebration }
        val cue = when {
            newCelebration?.accent == "NEW ERA" || newCelebration?.accent == "ERA" || newCelebration?.accent == "PRESTIGE" ||
                frame.ascensions > previous.ascensions -> PremiumSfxCue.PRESTIGE
            newCelebration?.accent == "MILESTONE" -> PremiumSfxCue.MILESTONE
            newCelebration?.copyId == "first_manager" ||
                frame.managers > previous.managers -> PremiumSfxCue.HIRE
            newCelebration != null || frame.claims > previous.claims -> PremiumSfxCue.REWARD
            frame.manualPurchases > previous.manualPurchases -> PremiumSfxCue.PURCHASE
            frame.taps > previous.taps -> PremiumSfxCue.TAP
            else -> null
        }
        // One cue per observed progression change: a milestone purchase or a first hire
        // should not stack the generic cue beneath its celebration.
        if (cue == null) return@LaunchedEffect
        when (cue) {
            PremiumSfxCue.PRESTIGE, PremiumSfxCue.MILESTONE -> GameSfxBus.play(cue, 1f)
            PremiumSfxCue.HIRE -> GameSfxBus.play(cue, .95f)
            PremiumSfxCue.REWARD -> GameSfxBus.play(cue, .90f)
            PremiumSfxCue.PURCHASE -> GameSfxBus.play(cue, .82f)
            PremiumSfxCue.TAP -> GameSfxBus.play(cue, .72f)
            else -> Unit
        }
    }
}

private data class ProgressSfxFrame(
    val taps: Long,
    val manualPurchases: Long,
    val managers: Int,
    val claims: Int,
    val ascensions: Int,
    val celebration: MajorCelebration?,
)

private class ProgressSfxTracker(var previous: ProgressSfxFrame? = null)
