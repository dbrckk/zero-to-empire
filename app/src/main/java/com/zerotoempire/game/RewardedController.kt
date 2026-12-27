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
        vm.rewardedRequests.collect { placement ->
            if (!adsAllowed) {
                vm.onRewardedUnavailable(placement)
                return@collect
            }
            if (!gateway.isReady()) {
                gateway.preload()
                vm.onRewardedUnavailable(placement)
                return@collect
            }
            gateway.show(
                activity = activity,
                placement = placement,
                onReward = {
                    when (placement) {
                        RewardPlacement.DOUBLE_OFFLINE_EARNINGS -> vm.rewardDoubleOffline()
                        RewardPlacement.PROFIT_BOOST -> vm.rewardProfitBoost()
                        RewardPlacement.DAILY_BONUS,
                        RewardPlacement.EVENT_BONUS -> Unit
                    }
                },
                onClosed = {
                    // If no reward was earned, release any placement-specific request
                    // guard so the player can retry. Successful double-offline credit
                    // clears its reward before this callback, making this a harmless no-op.
                    vm.onRewardedUnavailable(placement)
                }
            )
        }
    }
}
