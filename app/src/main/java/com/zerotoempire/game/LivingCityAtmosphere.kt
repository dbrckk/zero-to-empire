package com.zerotoempire.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlin.math.sin

private data class CityWindowLight(
    val position: Offset,
    val radius: Float,
    val color: Color,
    val speed: Float,
    val phaseOffset: Float,
)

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
    Box(modifier.drawWithCache {
        val w = size.width
        val horizon = size.height * CitySceneLayout.HORIZON_Y
        val lit = .72f + .28f * prosperity.coerceIn(0f, 1f)
        val count = if (lowPower) 6 else (atmosphere.lightDensity + 8).coerceAtMost(24)
        val lights = List(count) { i ->
            val seed = i * 37 + 11
            CityWindowLight(
                position = Offset(
                    w * (((seed * 73) % 1000) / 1000f),
                    horizon * (.42f + ((seed * 19) % 100) / 100f * .42f),
                ),
                radius = (1.8f + (i % 3) * .55f).dp.toPx(),
                color = if (i % 4 == 0) accent else atmosphere.warmLight,
                speed = .018f + (i % 5) * .004f,
                phaseOffset = i * 1.7f,
            )
        }
        onDrawBehind {
            val frame = if (reduced || clock == null) 0f else clock.smoothFrame.value
            lights.forEach { light ->
                val twinkle = if (reduced) .24f * lit
                    else (.16f + .22f * (0.5f + 0.5f * sin(frame * light.speed + light.phaseOffset))) * lit
                drawCircle(light.color.copy(alpha = twinkle), radius = light.radius, center = light.position)
            }
        }
    })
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


private data class CityLampPaint(
    val foot: Offset,
    val shaftTop: Offset,
    val bulb: Offset,
    val poolTopLeft: Offset,
    val poolBrush: Brush,
    val cone: Path,
    val coneBrush: Brush,
    val phaseOffset: Float,
)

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
) {
    val context = LocalContext.current
    val reduced = MotionQuality.reducedMotion(context)
    val lowPower = MotionQuality.lowPowerMode(context)
    val atmosphere = eraAtmosphere(eraIndex)
    val lamp = atmosphere.warmLight
    CachedStreetLampCanvas(modifier, clock, reduced, lowPower, lamp)
}

@Composable
private fun CachedStreetLampCanvas(
    modifier: Modifier,
    clock: CityWorldClock?,
    reduced: Boolean,
    lowPower: Boolean,
    lamp: Color,
) {
    Box(modifier.drawWithCache {
        val w = size.width
        val h = size.height
        val levels = if (lowPower) listOf(.54f, .76f) else listOf(.42f, .54f, .66f, .78f, .85f)
        val paints = buildList {
            levels.forEachIndexed { row, fraction ->
                val y = h * fraction
                val edges = CitySceneLayout.roadEdges(fraction)
                listOf(edges.start + .070f to 1f, edges.endInclusive - .070f to -1f)
                    .forEachIndexed { side, (xFrac, inwardSign) ->
                        val x = w * xFrac
                        val topY = y - h * .082f
                        val armX = x + w * .016f * inwardSign
                        val bulb = Offset(armX, topY - h * .012f)
                        val pool = Offset(armX, y + h * .008f)
                        val flareEnd = y + h * .016f
                        add(CityLampPaint(
                            foot = Offset(x, y),
                            shaftTop = Offset(x, topY),
                            bulb = bulb,
                            poolTopLeft = Offset(pool.x - w * .078f, pool.y - h * .017f),
                            poolBrush = Brush.radialGradient(
                                colors = listOf(lamp.copy(alpha = .40f), Color.Transparent),
                                center = pool, radius = (w * .078f).coerceAtLeast(.01f),
                            ),
                            cone = Path().apply {
                                moveTo(bulb.x, bulb.y)
                                lineTo(armX - w * .034f, flareEnd)
                                lineTo(armX + w * .034f, flareEnd)
                                close()
                            },
                            coneBrush = Brush.verticalGradient(
                                colors = listOf(lamp.copy(alpha = .25f), Color.Transparent),
                                startY = bulb.y, endY = flareEnd,
                            ),
                            phaseOffset = row * .9f + side * 1.3f,
                        ))
                    }
            }
        }
        val poleColor = Color(0xFF0A131B).copy(alpha = .88f)
        val bulbColor = Color(0xFFFFF1CE).copy(alpha = .96f)
        val poolSize = Size(w * .156f, h * .034f)
        val road = CitySceneLayout.roadEdges(.52f)
        val center = (road.start + road.endInclusive) / 2f
        onDrawBehind {
            // Frame state only invalidates drawing. Static geometry and shaders stay cached.
            val frame = if (reduced || clock == null) 0f else clock.smoothFrame.value
            paints.forEach { paint ->
                val pulse = if (reduced) 1f else .86f + .14f * sin(frame * .024f + paint.phaseOffset)
                drawLine(poleColor, paint.foot, paint.shaftTop, strokeWidth = 2.8f, cap = StrokeCap.Round)
                drawLine(poleColor, paint.shaftTop, paint.bulb, strokeWidth = 2f, cap = StrokeCap.Round)
                drawOval(paint.poolBrush, topLeft = paint.poolTopLeft, size = poolSize, alpha = pulse)
                drawPath(paint.cone, paint.coneBrush, alpha = pulse)
                drawCircle(lamp.copy(alpha = .30f * pulse), radius = w * .012f, center = paint.bulb)
                drawCircle(bulbColor, radius = w * .0042f, center = paint.bulb)
            }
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
    })
}
