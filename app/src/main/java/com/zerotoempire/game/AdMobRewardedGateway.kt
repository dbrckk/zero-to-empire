package com.zerotoempire.game

import android.app.Activity
import android.content.Context
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class AdMobRewardedGateway(private val context: Context) : RewardedAdGateway {
    private val _available = MutableStateFlow(false)
    val available = _available.asStateFlow()

    @Volatile private var rewardedAd: RewardedAd? = null
    @Volatile private var loading = false
    @Volatile private var mobileAdsReady = false
    @Volatile private var initializing = false
    @Volatile private var enabled = false
    private var showing = false
    @Volatile private var requestGeneration = 0L

    @Synchronized
    override fun setEnabled(enabled: Boolean) {
        if (this.enabled == enabled) return
        this.enabled = enabled
        if (!enabled) {
            requestGeneration += 1L
            rewardedAd = null
            _available.value = false
            loading = false
        }
    }

    /**
     * Preload is intentionally the first point that may initialize the ads SDK.
     * CommerceRoot only enables this gateway after the privacy gate allows ad requests.
     */
    @Synchronized
    override fun preload() {
        if (!enabled || loading || rewardedAd != null || BuildConfig.REWARDED_AD_UNIT_ID.isBlank()) return
        if (!mobileAdsReady) {
            if (initializing) return
            initializing = true
            MobileAds.initialize(context) {
                synchronized(this) {
                    initializing = false
                    mobileAdsReady = true
                }
                // Initialization is SDK-wide. Preload only under the current consent,
                // even if consent changed twice while initialization was pending.
                preload()
            }
            return
        }

        loading = true
        val generation = requestGeneration
        RewardedAd.load(
            context,
            BuildConfig.REWARDED_AD_UNIT_ID,
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    synchronized(this@AdMobRewardedGateway) {
                        if (!enabled || generation != requestGeneration) return
                        loading = false
                        rewardedAd = ad
                        _available.value = !showing
                    }
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    synchronized(this@AdMobRewardedGateway) {
                        if (generation != requestGeneration) return
                        loading = false
                        rewardedAd = null
                        _available.value = false
                    }
                }
            }
        )
    }

    @Synchronized
    override fun isReady(): Boolean = enabled && !showing && rewardedAd != null

    @Synchronized
    override fun show(
        activity: Activity,
        placement: RewardPlacement,
        onReward: () -> Unit,
        onClosed: () -> Unit
    ) {
        if (!enabled || showing || !activity.canHostFullScreenAd()) {
            onClosed()
            return
        }
        val ad = rewardedAd ?: run {
            preload()
            onClosed()
            return
        }
        rewardedAd = null
        showing = true
        _available.value = false
        var rewarded = false
        var closed = false
        fun closeOnce() {
            if (closed) return
            closed = true
            synchronized(this) {
                showing = false
                _available.value = enabled && rewardedAd != null
            }
            onClosed()
            preload()
        }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() = closeOnce()

            override fun onAdFailedToShowFullScreenContent(adError: com.google.android.gms.ads.AdError) = closeOnce()
        }
        runCatching {
            ad.show(activity) {
                if (!rewarded && !closed) {
                    rewarded = true
                    onReward()
                }
            }
        }.onFailure { closeOnce() }
    }
}
