package com.zerotoempire.game

import android.app.Activity
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember

/** Bridges provider-neutral gameplay reward requests to the AdMob gateway. */
@Composable
fun RewardedController(
    activity: Activity,
    adsAllowed: Boolean,
    vm: GameViewModel
) {
    val unavailable = campaignText("Vidéo indisponible pour le moment", "Video currently unavailable")
    val gateway = remember(activity) { AdMobRewardedGateway(activity.applicationContext) }

    LaunchedEffect(adsAllowed) {
        // Remove Ads only removes non-rewarded advertising. Optional rewarded
        // videos remain available, matching the Store description.
        val enabled = adsAllowed
        gateway.setEnabled(enabled)
        if (enabled) gateway.preload()
    }

    LaunchedEffect(activity, gateway, vm, adsAllowed) {
        vm.rewardedRequests.collect { placement ->
            if (!adsAllowed || !gateway.isReady()) {
                if (adsAllowed) gateway.preload()
                Toast.makeText(activity, unavailable, Toast.LENGTH_SHORT).show()
                vm.onRewardedUnavailable(placement)
                return@collect
            }
            gateway.onShown = vm.videoClock::shown
            gateway.show(
                activity = activity,
                placement = placement,
                onReward = {
                    when (placement) {
                        RewardPlacement.DOUBLE_OFFLINE_EARNINGS -> vm.rewardDoubleOffline()
                        RewardPlacement.PROFIT_BOOST -> vm.rewardProfitBoost()
                        RewardPlacement.DAILY_BONUS,
                        RewardPlacement.EXPEDITION,
                        RewardPlacement.EVENT_BONUS -> vm.creditCampaignVideo(placement)
                    }
                },
                onClosed = {
                    vm.videoClock.closed()
                    // If no reward was earned, release any placement-specific request
                    // guard so the player can retry. Successful double-offline credit
                    // clears its reward before this callback, making this a harmless no-op.
                    vm.onRewardedUnavailable(placement)
                }
            )
        }
    }
}
