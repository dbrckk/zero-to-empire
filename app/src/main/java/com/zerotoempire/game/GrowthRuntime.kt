package com.zerotoempire.game

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Runtime shell. Visual atmosphere must stay behind gameplay so it can never
 * obscure or intercept phone UI. Persistent controls live inside the Scaffold. */
@Composable
fun GrowthRuntimeRoot(vm: GameViewModel = viewModel()) {
    val context = LocalContext.current
    val activity = remember(context) { context.findGrowthActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val rewardedGateway = remember(context) { AdMobRewardedGateway(context.applicationContext) }
    val rewardedReady = rewardedGateway.available.collectAsStateWithLifecycle().value
    val telemetry = remember(context) { LocalGrowthTelemetry(context.applicationContext) }
    // Cash changes every economy tick; this shell only renders era/flow milestones.
    // The game screens keep their own live subscriptions for balances and purchases.
    val milestones = remember(vm) { vm.state.projectGrowth { it.growthMilestones() } }.collect()
    val progress = remember(vm) {
        vm.meta.projectGrowth { GrowthProgress(it.onboardingCompleted, it.prestigeCount > 0) }
    }.collect()
    val onboardingCompleted = progress.onboardingCompleted
    val hasAscended = progress.hasAscended
    val celebration = vm.celebration.collectAsStateWithLifecycle().value
    val adsAllowed = PrivacyConsentManager.adsAllowed.collectAsStateWithLifecycle().value
    val offlineReward = vm.offlineReceipt.collectAsStateWithLifecycle().value?.reward
    val eraIndex = milestones.eraIndex

    DisposableEffect(lifecycleOwner, vm) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> vm.onAppForegrounded()
                Lifecycle.Event.ON_STOP -> vm.onAppBackgrounded()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) vm.onAppForegrounded()
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) { telemetry.track(GrowthEvent.SessionStarted) }
    LaunchedEffect(eraIndex) { GameMusicBus.setEmpireLevel(eraIndex) }
    LaunchedEffect(onboardingCompleted) {
        if (onboardingCompleted) telemetry.track(GrowthEvent.OnboardingCompleted)
    }
    LaunchedEffect(milestones.ownsBusiness) {
        if (milestones.ownsBusiness) telemetry.track(GrowthEvent.FirstAssetPurchased)
    }
    LaunchedEffect(milestones.hasManager) {
        if (milestones.hasManager) telemetry.track(GrowthEvent.FirstManagerHired)
    }
    LaunchedEffect(hasAscended) {
        if (hasAscended) telemetry.track(GrowthEvent.FirstPrestige)
    }
    LaunchedEffect(celebration?.accent) {
        if (celebration?.accent == "REWARDED") telemetry.track(GrowthEvent.FirstRewardedCompleted)
    }
    LaunchedEffect(milestones.prestigePoints) {
        if (milestones.prestigePoints > 0) telemetry.track(GrowthEvent.AscensionCompleted(milestones.prestigePoints, 0L))
    }
    LaunchedEffect(offlineReward) {
        offlineReward?.let { reward -> telemetry.track(GrowthEvent.OfflineRewardShown(reward.cash, reward.paidSeconds)) }
    }
    LaunchedEffect(offlineReward, adsAllowed, rewardedGateway) {
        if (adsAllowed && offlineReward?.eligible == true) rewardedGateway.preload()
    }

    SfxRuntime(vm)

    Box(Modifier.fillMaxSize()) {
        // Draw ambience first. CommerceRoot contains every interactive surface.
        EndgameAtmosphere(eraIndex = eraIndex, modifier = Modifier.fillMaxSize())
        CommerceRoot(
            vm,
            rewardedReady = adsAllowed && rewardedReady,
            onRetryRewarded = { if (adsAllowed) rewardedGateway.preload() },
        )
        // Purely visual, input-transparent punctuation for major progression changes.
        CinematicRuntimeTransitionOverlay(eraIndex = eraIndex, modifier = Modifier.fillMaxSize())
    }

    if (activity != null) {
        RewardedController(
            activity = activity,
            adsAllowed = adsAllowed,
            vm = vm,
            gateway = rewardedGateway
        )
        InterstitialController(
            activity = activity,
            adsAllowed = adsAllowed,
            vm = vm,
            telemetry = telemetry
        )
    }
}

// Read the initial snapshot once when wiring the projection, not on composition
// updates. StateFlow replays the latest state whenever lifecycle collection resumes.
private class GrowthProjection<T>(private val initial: T, private val updates: Flow<T>) {
    @Composable
    fun collect(): T = updates.collectAsStateWithLifecycle(initialValue = initial).value
}

private fun <S, T> StateFlow<S>.projectGrowth(transform: (S) -> T): GrowthProjection<T> =
    GrowthProjection(transform(value), map(transform).distinctUntilChanged())

private data class GrowthProgress(val onboardingCompleted: Boolean, val hasAscended: Boolean)

private data class GrowthMilestones(
    val eraIndex: Int,
    val ownsBusiness: Boolean,
    val hasManager: Boolean,
    val prestigePoints: Int,
)

private fun GameState.growthMilestones() = GrowthMilestones(
    eraIndex = empireLevel,
    ownsBusiness = businesses.any { it.level > 0 },
    hasManager = hiredManagerIds.isNotEmpty(),
    prestigePoints = prestigePoints,
)

private tailrec fun Context.findGrowthActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findGrowthActivity()
    else -> null
}
