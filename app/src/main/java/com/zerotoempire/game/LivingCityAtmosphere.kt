package com.zerotoempire.game

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlin.math.sin

private val LAMP_POST = Color(0xFF0A131B)
private val LAMP_CORE = Color(0xFFFFF1CE)
private val LAMP_DUST = Color(0xFFFFE1AA)
private val LAMP_CONE = Path()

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
            val distant = i % 3 == 0
            val twinkle = if (reduced) {
                .28f * lit
            } else if (distant) {
                (.10f + .16f * (0.5f + 0.5f * sin(frame * (.009f + (i % 4) * .002f) + i * 2.3f))) * lit
            } else {
                (.18f + .30f * (0.5f + 0.5f * sin(frame * (.022f + (i % 5) * .005f) + i * 1.7f))) * lit
            }
            val dotColor = if (i % 4 == 0) accent else atmosphere.warmLight
            drawCircle(
                color = dotColor.copy(alpha = twinkle * .35f),
                radius = (3.4f + (i % 3) * .7f).dp.toPx(),
                center = Offset(x, y),
            )
            drawCircle(
                color = dotColor.copy(alpha = twinkle),
                radius = (1.7f + (i % 3) * .45f).dp.toPx(),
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
        val count = if (lowPower) 6 else 18
        repeat(count) { i ->
            val seed = i * 53 + 7
            val phase = if (reduced) {
                ((i * .13f) % 1f)
            } else {
                ((frame * (.012f + (i % 3) * .004f) + i * .19f) % 1f)
            }
            val x = w * (((seed * 41) % 1000) / 1000f) + sin(frame * .008f + i) * w * .018f
            val y = h * (.50f + .34f * phase)
            val alpha = if (reduced) .10f else (.26f * (1f - phase))
            drawCircle(
                color = (if (i % 3 == 0) accent else atmosphere.warmLight).copy(alpha = alpha),
                radius = (1.4f + (i % 3) * .55f).dp.toPx(),
                center = Offset(x, y),
            )
        }
    }
}


/**
 * Warm street lamps along the road edges, their pools on the pavement and faint
 * wet reflections. Drawn above the terrain and below characters/traffic so the
 * scene reads as an inhabited evening city without obscuring actors or text.
 */
@Composable
internal fun StreetLampGlow(
    eraIndex: Int,
    clock: CityWorldClock?,
    modifier: Modifier = Modifier,
    boosted: Boolean = false,
) {
    val context = LocalContext.current
    val reduced = MotionQuality.reducedMotion(context)
    val lowPower = MotionQuality.lowPowerMode(context)
    val atmosphere = eraAtmosphere(eraIndex)
    val lamp = atmosphere.warmLight
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val frame = if (reduced || clock == null) 0f else clock.smoothFrame.value
        val levels = if (lowPower) listOf(.54f, .76f) else listOf(.42f, .54f, .66f, .78f, .85f)
        levels.forEachIndexed { row, fraction ->
            val y = h * fraction
            val edges = CitySceneLayout.roadEdges(fraction)
            val xs = listOf(edges.start + .070f to 1f, edges.endInclusive - .070f to -1f)
            xs.forEachIndexed { side, (xFrac, inwardSign) ->
                val x = w * xFrac
                val pulse = (if (reduced) 1f else .78f + .22f * sin(frame * .031f + row * .9f + side * 1.3f)) + if (boosted) .18f else 0f
                val topY = y - h * .082f
                val armX = x + w * .016f * inwardSign
                drawLine(
                    color = LAMP_POST.copy(alpha = .88f),
                    start = Offset(x, y),
                    end = Offset(x, topY),
                    strokeWidth = 2.8f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = LAMP_POST.copy(alpha = .88f),
                    start = Offset(x, topY),
                    end = Offset(armX, topY - h * .012f),
                    strokeWidth = 2f,
                    cap = StrokeCap.Round,
                )
                val lampCenter = Offset(armX, topY - h * .012f)
                val pool = Offset(armX, y + h * .008f)
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(lamp.copy(alpha = .40f * pulse), Color.Transparent),
                        center = pool,
                        radius = w * .078f,
                    ),
                    topLeft = Offset(pool.x - w * .078f, pool.y - h * .017f),
                    size = Size(w * .156f, h * .034f),
                )
                LAMP_CONE.reset()
                LAMP_CONE.moveTo(lampCenter.x, lampCenter.y)
                LAMP_CONE.lineTo(armX - w * .034f, y + h * .016f)
                LAMP_CONE.lineTo(armX + w * .034f, y + h * .016f)
                LAMP_CONE.close()
                drawPath(
                    path = LAMP_CONE,
                    brush = Brush.verticalGradient(
                        colors = listOf(lamp.copy(alpha = .25f * pulse), Color.Transparent),
                        startY = lampCenter.y,
                        endY = y + h * .016f,
                    ),
                )
                drawCircle(
                    color = lamp.copy(alpha = .18f * pulse),
                    radius = w * .028f,
                    center = lampCenter,
                )
                drawCircle(
                    color = lamp.copy(alpha = .36f * pulse),
                    radius = w * .012f,
                    center = lampCenter,
                )
                drawCircle(
                    color = LAMP_CORE.copy(alpha = .96f),
                    radius = w * .0042f,
                    center = lampCenter,
                )
                if (!reduced && !lowPower) {
                    repeat(4) { mote ->
                        val life = ((frame * (.011f + mote * .002f) + row * .17f + side * .31f + mote * .23f) % 1f)
                        val drift = sin(frame * .027f + mote * 1.4f + row) * w * .018f
                        val mx = lampCenter.x + drift + (mote - 1.5f) * w * .008f
                        val my = lampCenter.y + h * .012f + life * h * .046f
                        val fade = (1f - life) * (.18f + .10f * pulse)
                        drawCircle(
                            color = LAMP_DUST.copy(alpha = fade),
                            radius = w * (.0034f + (mote % 2) * .0012f),
                            center = Offset(mx, my),
                        )
                    }
                }
            }
        }
        // Wet reflections down the middle of the avenue.
        val center = (CitySceneLayout.roadEdges(.52f).start + CitySceneLayout.roadEdges(.52f).endInclusive) / 2f
        repeat(4) { i ->
            val sway = if (reduced) 0f else sin(frame * .018f + i) * w * .004f
            drawLine(
                color = lamp.copy(alpha = .06f - i * .01f),
                start = Offset(w * center + sway + (i - 1.5f) * w * .018f, h * .36f),
                end = Offset(w * center + sway + (i - 1.5f) * w * .028f, h * (.50f + i * .035f)),
                strokeWidth = 3f,
                cap = StrokeCap.Round,
            )
        }
    }
}
