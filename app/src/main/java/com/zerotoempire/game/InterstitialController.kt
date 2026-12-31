package com.zerotoempire.game

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Composable
fun InterstitialController(
    activity: Activity,
    adsAllowed: Boolean,
    vm: GameViewModel,
    telemetry: GrowthTelemetry
) {
    val meta = vm.meta.collectAsStateWithLifecycle().value
    val celebration = vm.celebration.collectAsStateWithLifecycle().value
    val hasProductiveManager = remember(vm) {
        vm.state.map { state ->
            state.businesses.any { it.level > 0 && it.id in state.hiredManagerIds }
        }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = false).value
    // Hiding the help is not proof the first empire can run on its own.
    // On ascension the roster resets, but the completed run still qualifies.
    val readyForInterstitials = meta.prestigeCount > 0 || hasProductiveManager
    val gateway = remember(activity) { AdMobInterstitialGateway(activity.applicationContext) }
    val frequency = remember(activity) { InterstitialFrequencyStore(activity.applicationContext) }

    LaunchedEffect(adsAllowed, meta.adsRemoved, readyForInterstitials) {
        val enabled = adsAllowed && !meta.adsRemoved && readyForInterstitials
        gateway.setEnabled(enabled)
        if (enabled) gateway.preload()
    }

    // A later consent response, manager hire, or ad load must never replay an old break.
    LaunchedEffect(celebration) {
        if (!adsAllowed || celebration == null || meta.adsRemoved || !readyForInterstitials) return@LaunchedEffect
        val breakPoint = when (celebration.accent) {
            "PRESTIGE" -> NaturalBreakPoint.PRESTIGE
            "NEW ERA", "ERA" -> NaturalBreakPoint.ERA_UNLOCK
            else -> return@LaunchedEffect
        }
        val now = System.currentTimeMillis()
        val today = LocalDate.now().toEpochDay()
        if (!InterstitialPolicy.canShow(
                state = frequency.snapshot(),
                nowMillis = now,
                currentEpochDay = today,
                breakPoint = breakPoint,
                onboardingCompleted = readyForInterstitials,
                adsRemoved = meta.adsRemoved
            )) return@LaunchedEffect
        if (!gateway.isReady()) {
            gateway.preload()
            return@LaunchedEffect
        }
        gateway.show(
            activity = activity,
            onShown = {
                frequency.recordShow(System.currentTimeMillis())
                telemetry.track(GrowthEvent.InterstitialShown(breakPoint))
            }
        )
    }
}
