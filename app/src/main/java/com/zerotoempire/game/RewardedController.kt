package com.zerotoempire.game

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect

/** Bridges provider-neutral gameplay reward requests to the AdMob gateway. */
@Composable
fun RewardedController(
    activity: Activity,
    adsAllowed: Boolean,
    vm: GameViewModel,
    gateway: AdMobRewardedGateway
) {
    DisposableEffect(gateway) { onDispose { gateway.setEnabled(false) } }

    LaunchedEffect(gateway, adsAllowed) {
        // Remove Ads only removes non-rewarded advertising. Optional rewarded
        // videos remain available, matching the Store description.
        val enabled = adsAllowed
        gateway.setEnabled(enabled)
        if (enabled) gateway.preload()
    }

    LaunchedEffect(activity, gateway, vm, adsAllowed) {
        vm.rewardedRequests.collect { request ->
            if (!vm.isCurrentRewardRequest(request)) return@collect
            if (!adsAllowed || !gateway.isReady()) {
                if (adsAllowed) gateway.preload()
                vm.onRewardedUnavailable(request)
                return@collect
            }
            gateway.show(
                activity = activity,
                placement = request.placement,
                onReward = { vm.onRewardedEarned(request) },
                onClosed = { vm.onRewardedUnavailable(request) },
            )
        }
    }
}
