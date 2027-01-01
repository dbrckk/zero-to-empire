package com.zerotoempire.game

import android.content.Context
import java.time.LocalDate

enum class NaturalBreakPoint { PRESTIGE, ERA_UNLOCK, MILESTONE }

data class InterstitialPolicyState(
    val sessionStartedAtMillis: Long,
    val firstSession: Boolean = true,
    val sessionShows: Int = 0,
    val lastShownAtMillis: Long = 0L,
    val dayEpoch: Long = LocalDate.now().toEpochDay(),
    val dayShows: Int = 0
)

object InterstitialPolicy {
    const val MIN_SESSION_AGE_MS = 60_000L
    const val MIN_GAP_MS = 60_000L
    const val MAX_PER_SESSION = 1440
    const val MAX_PER_DAY = 1440

    fun canShow(
        state: InterstitialPolicyState,
        nowMillis: Long,
        currentEpochDay: Long,
        breakPoint: NaturalBreakPoint,
        onboardingCompleted: Boolean,
        adsRemoved: Boolean
    ): Boolean {
        if (adsRemoved || !onboardingCompleted) return false
        if (breakPoint !in setOf(NaturalBreakPoint.PRESTIGE, NaturalBreakPoint.ERA_UNLOCK, NaturalBreakPoint.MILESTONE)) return false
        val interval = if (state.firstSession) MIN_SESSION_AGE_MS else 120_000L
        if (nowMillis - state.sessionStartedAtMillis < interval) return false
        if (state.sessionShows >= MAX_PER_SESSION) return false
        val showsToday = if (state.dayEpoch == currentEpochDay) state.dayShows else 0
        if (showsToday >= MAX_PER_DAY) return false
        if (state.lastShownAtMillis > 0 && nowMillis - state.lastShownAtMillis < interval) return false
        return true
    }

    fun recordShow(
        state: InterstitialPolicyState,
        nowMillis: Long,
        currentEpochDay: Long
    ): InterstitialPolicyState {
        val sameDay = state.dayEpoch == currentEpochDay
        return state.copy(
            sessionShows = state.sessionShows + 1,
            lastShownAtMillis = nowMillis,
            dayEpoch = currentEpochDay,
            dayShows = if (sameDay) state.dayShows + 1 else 1
        )
    }
}

/** Time is measured in foreground gameplay milliseconds, never wall-clock video time. */
class InterstitialFrequencyStore(context: Context) {
    private val prefs = context.getSharedPreferences("zero_empire_ad_frequency", Context.MODE_PRIVATE)
    private var active = 0L
    private var policy = start(LocalDate.now().toEpochDay())
    var available = false
    var showing = false
        private set
    private var reserved = false
    val busy: Boolean get() = reserved || showing

    /** Both ad formats reserve the same fullscreen presentation slot. */
    fun reserve(): Boolean {
        if (busy) return false
        reserved = true
        return true
    }

    private fun start(day: Long): InterstitialPolicyState {
        val first = prefs.getLong("sessionDay", -1) != day
        prefs.edit().putLong("sessionDay", day).apply()
        active = 0L
        return InterstitialPolicyState(0, firstSession = first, dayEpoch = day)
    }

    fun resume(absence: Long) {
        val day = LocalDate.now().toEpochDay()
        if (day != policy.dayEpoch || absence >= 1800000L) policy = start(day)
    }

    fun tick(ms: Long) {
        if (busy) return
        resume(0)
        active += ms.coerceIn(0L,1000L)
    }

    fun eligible(point: NaturalBreakPoint, meta: PlayerMeta) = !busy &&
        InterstitialPolicy.canShow(policy, active, LocalDate.now().toEpochDay(), point,
            meta.onboardingCompleted, meta.adsRemoved)

    fun shown() {
        showing = true
        policy = InterstitialPolicy.recordShow(policy, active, LocalDate.now().toEpochDay())
        active = 0L
        policy = policy.copy(lastShownAtMillis = 0L)
    }

    fun closed() {
        reserved = false
        showing = false
    }
}
