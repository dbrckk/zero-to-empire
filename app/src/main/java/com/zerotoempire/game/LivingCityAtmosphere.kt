package com.zerotoempire.game

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlin.math.sin

/** Petites lumières chaudes/froides sur la skyline ; statiques en mouvement réduit. */
@Composable
internal fun TwilightWindowLights(
    eraIndex: Int,
    clock: CityWorldClock?,
    prosperity: Float = 0f,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val reduced = MotionQuality.reducedMotion(context)
    val lowPower = MotionQuality.lowPowerMode(context)
    val atmosphere = eraAtmosphere(eraIndex)
    val accent = atmosphere.accent
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val frame = if (reduced || clock == null) 0f else clock.smoothFrame.value
        val horizon = h * CitySceneLayout.HORIZON_Y
        val prosperityValue = prosperity.coerceIn(0f, 1f)
        val lit = .72f + .28f * prosperityValue
        val count = if (lowPower) 6 else (atmosphere.lightDensity + 8).coerceAtMost(24)
        repeat(count) { i ->
            val seed = i * 37 + 11
            val x = w * (((seed * 73) % 1000) / 1000f)
            val y = horizon * (.42f + ((seed * 19) % 100) / 100f * .42f)
            val twinkle = if (reduced) {
                .24f * lit
            } else {
                (.16f + .22f * (0.5f + 0.5f * sin(frame * (.018f + (i % 5) * .004f) + i * 1.7f))) * lit
            }
            val dotColor = if (i % 4 == 0) accent else atmosphere.warmLight
            drawCircle(
                color = dotColor.copy(alpha = twinkle),
                radius = (1.8f + (i % 3) * .55f).dp.toPx(),
                center = Offset(x, y),
            )
        }
    }
}

/** Poussières/braises lentes dans la rue ; jamais de mouvement en mode réduit. */
@Composable
internal fun StreetEmberDrift(
    eraIndex: Int,
    clock: CityWorldClock?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val reduced = MotionQuality.reducedMotion(context)
    val lowPower = MotionQuality.lowPowerMode(context)
    val atmosphere = eraAtmosphere(eraIndex)
    val accent = atmosphere.accent
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val frame = if (reduced || clock == null) 0f else clock.smoothFrame.value
        val count = if (lowPower) 4 else 10
        repeat(count) { i ->
            val seed = i * 53 + 7
            val phase = if (reduced) {
                ((i * .13f) % 1f)
            } else {
                ((frame * (.012f + (i % 3) * .004f) + i * .19f) % 1f)
            }
            val x = w * (((seed * 41) % 1000) / 1000f) + sin(frame * .008f + i) * w * .012f
            val y = h * (.58f + .27f * phase)
            val alpha = if (reduced) .10f else (.18f * (1f - phase))
            drawCircle(
                color = (if (i % 3 == 0) accent else atmosphere.warmLight).copy(alpha = alpha),
                radius = (1.2f + (i % 2) * .5f).dp.toPx(),
                center = Offset(x, y),
            )
        }
    }
}
