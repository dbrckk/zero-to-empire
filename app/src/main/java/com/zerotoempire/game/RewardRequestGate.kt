package com.zerotoempire.game

/** A video callback belongs to one attempt, not to whichever request is pending later. */
internal class RewardedRequest(val placement: RewardPlacement)

internal class RewardRequestGate {
    private var pending: RewardedRequest? = null

    fun request(placement: RewardPlacement): RewardedRequest? {
        if (pending != null) return null
        return RewardedRequest(placement).also { pending = it }
    }

    fun isCurrent(request: RewardedRequest): Boolean = pending === request

    fun consume(request: RewardedRequest): Boolean {
        if (!isCurrent(request)) return false
        pending = null
        return true
    }

    fun cancel(placement: RewardPlacement? = null) {
        if (placement == null || pending?.placement == placement) pending = null
    }
}
