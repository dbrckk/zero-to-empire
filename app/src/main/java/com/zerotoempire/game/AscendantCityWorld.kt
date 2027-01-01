package com.zerotoempire.game

import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.sin

@Composable
internal fun AscendantCityStage(
    eraIndex: Int,
    modifier: Modifier = Modifier,
    state: GameState? = null,
    clock: CityWorldClock? = null,
    heroLotCount: Int = 4,
    // Only the isolated debug QA caller sets these. Null preserves the
    // shipping city's existing clock, actors and motion accessibility policy.
    reviewWorldFrame: Int? = null,
    reviewRoleFilter: ReviewedCharacterRole? = null,
    reviewActionOverride: ReviewedCharacterAction? = null,
) {
    val context = LocalContext.current
    // Read Compose-backed policy on recomposition: Battery Saver can change while the game is open.
    val reducedMotion = MotionQuality.reducedMotion(context)
    val displayedReducedMotion = reviewWorldFrame == null && (reducedMotion || clock?.reducedMotion == true)
    val providedClock = LocalCityClock.current
    val activeClock = clock ?: providedClock ?: rememberCityWorldClock(displayedReducedMotion, reviewWorldFrame)
    val mood = rememberCityMood(state)
    val prosperity = state?.let { current ->
        (current.businesses.count { it.level > 0 }.toFloat() / 14f).coerceIn(0f, 1f)
    } ?: 0f

    val atmosphere = eraAtmosphere(eraIndex)
    Box(
        modifier.background(
            Brush.verticalGradient(
                listOf(atmosphere.skyTop, atmosphere.skyMid, atmosphere.skyBottom)
            )
        )
    ) {
        CityHorizon(eraIndex, displayedReducedMotion)
        EmpireSkyMotion(eraIndex, activeClock, Modifier.fillMaxSize())
        if (state != null && reviewWorldFrame == null) {
            val hour = java.time.LocalTime.now().hour
            Canvas(Modifier.fillMaxSize()) {
                val night = hour < 6 || hour >= 20
                if (night) drawRect(Color(0x44081133))
                else if (hour < 8 || hour >= 18) drawRect(Color(0x22FF9148))
                when (state.campaign.style) {
                    1 -> drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0x66FFAC46))))
                    2 -> drawRect(Brush.verticalGradient(listOf(Color(0x770A124A), Color(0x55F57589))))
                    3 -> drawRect(Brush.linearGradient(listOf(Color(0x66752EFF), Color.Transparent, Color(0x6648E5E9))))
                }
            }
        }
        TwilightWindowLights(
            eraIndex = eraIndex,
            clock = activeClock,
            prosperity = prosperity,
            modifier = Modifier.fillMaxSize(),
        )
        if (state?.campaign?.quality != GraphicsQuality.LOW) AmbientLifeLayer(
            eraIndex = eraIndex,
            clock = activeClock,
            front = false,
            modifier = Modifier.fillMaxSize(),
        )
        CityGroundLayer(eraIndex, Modifier.fillMaxSize())
        if (state != null && reviewWorldFrame == null) {
            CityPulse(eraIndex,prosperity,activeClock)
            val campaign = state.campaign
            if (campaign.steps > 0) {
                MonumentStrip(campaign.steps, campaign.journey.fleet.stages,
                    Modifier.fillMaxWidth().padding(top = 40.dp).fillMaxHeight(.20f), activeClock)
            }
        }
        if (reviewWorldFrame != null) ReviewedTerrainLayer(eraIndex, Modifier.fillMaxSize(), visibleLotCount = heroLotCount)
        StreetLampGlow(eraIndex, activeClock, Modifier.fillMaxSize())
        if (reviewWorldFrame != null) ReviewedMachineLayer(eraIndex, Modifier.fillMaxSize())
        ReviewedCharacterLayer(
            eraIndex = eraIndex,
            worldFrame = reviewWorldFrame ?: 0,
            steppedFrame = activeClock.worldFrame.takeIf { reviewWorldFrame == null },
            reducedMotion = displayedReducedMotion,
            modifier = Modifier.fillMaxSize(),
            roleFilter = reviewRoleFilter,
            actionOverride = reviewActionOverride,
            mood = mood,
            smoothFrame = activeClock.smoothFrame,
        )
        ReviewedWorldTraffic(
            worldFrame = reviewWorldFrame ?: 0,
            steppedFrame = activeClock.worldFrame.takeIf { reviewWorldFrame == null },
            reducedMotion = displayedReducedMotion,
            modifier = Modifier.fillMaxSize(),
            smoothFrame = activeClock.smoothFrame,
            eraIndex = eraIndex,
        )
        if (state?.campaign?.quality != GraphicsQuality.LOW) AmbientLifeLayer(
            eraIndex = eraIndex,
            clock = activeClock,
            front = true,
            modifier = Modifier.fillMaxSize(),
        )
        if (state?.campaign?.quality != GraphicsQuality.LOW) StreetEmberDrift(
            eraIndex = eraIndex,
            clock = activeClock,
            modifier = Modifier.fillMaxSize(),
        )
        EmpireStageGrade(
            eraIndex = eraIndex,
            modifier = Modifier.fillMaxSize(),
            prosperity = prosperity,
        )
    }
}
