package com.zerotoempire.game

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle


@Composable
fun InterstitialController(
    activity: Activity,
    adsAllowed: Boolean,
    vm: GameViewModel,
    telemetry: GrowthTelemetry
) {
    val meta = vm.meta.collectAsStateWithLifecycle().value
    val gateway = remember(activity) { AdMobInterstitialGateway(activity.applicationContext) }
    val frequency = vm.videoClock

    LaunchedEffect(adsAllowed, meta.adsRemoved) {
        val enabled = BuildConfig.AUTOMATIC_VIDEO_ADS && adsAllowed && !meta.adsRemoved
        frequency.available = enabled
        gateway.setEnabled(enabled)
        if (enabled) gateway.preload()
    }

    LaunchedEffect(activity, adsAllowed, vm) {
        vm.naturalBreaks.collect { point ->
            if (!BuildConfig.AUTOMATIC_VIDEO_ADS || !adsAllowed || vm.inCommerce.value || vm.dynastyPage.value >= 0 ||
                vm.offlineReward.value != null || !frequency.eligible(point, vm.meta.value)) return@collect
            if (!gateway.isReady()) {
                gateway.preload()
                return@collect
            }
            if (!frequency.reserve()) return@collect
            gateway.show(activity, onShown = {
                frequency.shown()
                telemetry.track(GrowthEvent.InterstitialShown(point))
            }, onClosed = frequency::closed)
        }
    }
}

internal fun MajorCelebration.breakPoint() = when (accent) {
    "PRESTIGE" -> NaturalBreakPoint.PRESTIGE
    "NEW ERA", "ERA" -> NaturalBreakPoint.ERA_UNLOCK
    "MILESTONE" -> NaturalBreakPoint.MILESTONE
    else -> null
}
