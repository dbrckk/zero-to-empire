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
    val canceled = campaignText("Vidéo fermée. Aucune récompense ajoutée.", "Video closed. No reward added.")
    val gateway = remember(activity) { AdMobRewardedGateway(activity.applicationContext) }

    LaunchedEffect(adsAllowed) {
        // Remove Ads only removes non-rewarded advertising. Optional rewarded
        // videos remain available, matching the Store description.
        val enabled = adsAllowed
        gateway.setEnabled(enabled)
        if (enabled) gateway.preload()
    }

    LaunchedEffect(activity, gateway, vm, adsAllowed) {
        vm.rewardedInProgress.collect { playback ->
            if (playback == null || !vm.beginRewardPresentation(playback)) return@collect
            val placement = playback.placement
            if (!adsAllowed || !gateway.isReady()) {
                if (adsAllowed) gateway.preload()
                Toast.makeText(activity, unavailable, Toast.LENGTH_SHORT).show()
                vm.closeReward(playback)
                return@collect
            }
            var shown = false
            var rewarded = false
            gateway.onShown = {
                shown = true
                vm.videoClock.shown()
            }
            gateway.show(
                activity = activity,
                placement = placement,
                onReward = {
                    rewarded = true
                    when (placement) {
                        RewardPlacement.DOUBLE_OFFLINE_EARNINGS -> vm.rewardDoubleOffline()
                        RewardPlacement.PROFIT_BOOST -> vm.rewardProfitBoost()
                        RewardPlacement.DAILY_BONUS,
                        RewardPlacement.EXPEDITION,
                        RewardPlacement.EVENT_BONUS -> vm.creditCampaignVideo(placement)
                    }
                },
                onClosed = {
                    vm.closeReward(playback)
                    if (!rewarded) {
                        Toast.makeText(activity, if (shown) canceled else unavailable, Toast.LENGTH_SHORT).show()
                    }
                }
            )
        }
    }
}
