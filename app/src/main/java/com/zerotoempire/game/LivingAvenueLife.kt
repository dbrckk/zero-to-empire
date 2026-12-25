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
import kotlin.math.sin

private val AVENUE_SHADOW = Color(0xFF1A2430)
private val AVENUE_PLANTER = Color(0xFF3E4E3A)
private val AVENUE_LEAF_WARM = Color(0xFF6F8F4E)
private val AVENUE_LEAF_COOL = Color(0xFF4F7A62)
private val AVENUE_POLE = Color(0xFF1A2430)
private val AVENUE_HIGHLIGHT = Color(0xFFFFF1CE)
private val AVENUE_STEAM = Color(0xFFD7E4EE)
private val AVENUE_PENNANT = Path()

/**
 * Sidewalk life that sits on the authored avenue: swaying planters and banners,
 * wet lamp reflections, and a warm horizon wash. Drawn under actors so the
 * street feels inhabited without covering purchase cards.
 */
@Composable
internal fun LivingAvenueLife(
    eraIndex: Int,
    clock: CityWorldClock?,
    modifier: Modifier = Modifier,
    boosted: Boolean = false,
) {
    val context = LocalContext.current
    val reduced = MotionQuality.reducedMotion(context)
    val lowPower = MotionQuality.lowPowerMode(context)
    val atmosphere = eraAtmosphere(eraIndex)
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val frame = if (reduced || clock == null) 0f else clock.smoothFrame.value
        val horizon = h * CitySceneLayout.HORIZON_Y

        val boostWash = if (boosted) {
            if (reduced) .10f else .07f + .06f * (0.5f + 0.5f * sin(frame * .05f))
        } else {
            0f
        }
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    atmosphere.warmLight.copy(alpha = .10f + boostWash),
                    atmosphere.accent.copy(alpha = .04f + boostWash * .4f),
                    Color.Transparent,
                ),
                startY = horizon - h * .04f,
                endY = horizon + h * .10f,
            ),
            topLeft = Offset(0f, horizon - h * .04f),
            size = Size(w, h * .14f),
        )
        if (boosted) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0xFFFFE08A).copy(alpha = .08f + boostWash),
                        Color.Transparent,
                    ),
                    startY = h * .46f,
                    endY = h * .88f,
                ),
                topLeft = Offset(0f, h * .46f),
                size = Size(w, h * .42f),
            )
        }

        val planters = listOf(
            Triple(.12f, .735f, true),
            Triple(.88f, .735f, false),
            Triple(.18f, .818f, false),
            Triple(.82f, .818f, true),
        )
        planters.forEachIndexed { i, (xFrac, yFrac, warm) ->
            val sway = if (reduced) 0f else sin(frame * .031f + i * 1.2f) * w * .008f
            val x = w * xFrac + sway
            val y = h * yFrac
            val s = w * .042f
            drawOval(
                AVENUE_SHADOW.copy(alpha = .10f),
                Offset(x - s * .55f, y - s * .08f),
                Size(s * 1.1f, s * .32f),
            )
            drawRoundRect(
                color = AVENUE_PLANTER,
                topLeft = Offset(x - s * .38f, y - s * .42f),
                size = Size(s * .76f, s * .42f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(s * .08f),
            )
            val leaf = if (warm) AVENUE_LEAF_WARM else AVENUE_LEAF_COOL
            drawOval(leaf.copy(alpha = .92f), Offset(x - s * .42f, y - s * 1.05f), Size(s * .84f, s * .70f))
            drawOval(
                atmosphere.warmLight.copy(alpha = .18f),
                Offset(x - s * .18f, y - s * .92f),
                Size(s * .28f, s * .22f),
            )
        }

        if (!lowPower) {
            // Miniature street pennants: thin pole, tapered tail, stripe highlight, wind sway.
            val banners = listOf(.255f to .40f, .745f to .40f)
            banners.forEachIndexed { i, (xFrac, yFrac) ->
                val sway = if (reduced) 0f else sin(frame * .045f + i) * w * .008f
                val x = w * xFrac
                val y = h * yFrac
                val poleH = h * .058f
                val tail = w * .034f
                drawLine(
                    color = AVENUE_POLE,
                    start = Offset(x, y),
                    end = Offset(x, y + poleH),
                    strokeWidth = 2.0f,
                    cap = StrokeCap.Round,
                )
                AVENUE_PENNANT.reset()
                AVENUE_PENNANT.moveTo(x + 1.2f, y + h * .006f)
                AVENUE_PENNANT.lineTo(x + tail + sway, y + h * .016f)
                AVENUE_PENNANT.lineTo(x + tail * .42f + sway * .6f, y + h * .024f)
                AVENUE_PENNANT.lineTo(x + tail + sway, y + h * .032f)
                AVENUE_PENNANT.lineTo(x + 1.2f, y + h * .040f)
                AVENUE_PENNANT.close()
                drawPath(AVENUE_PENNANT, atmosphere.accent.copy(alpha = .86f))
                drawLine(
                    color = AVENUE_HIGHLIGHT.copy(alpha = .55f),
                    start = Offset(x + w * .006f, y + h * .014f),
                    end = Offset(x + tail * .72f + sway, y + h * .020f),
                    strokeWidth = 1.4f,
                    cap = StrokeCap.Round,
                )
            }
        }

        // Small corner lamps keep the lower sidewalks inhabited without crowding the Power Core.
        listOf(.07f to .86f, .93f to .86f).forEachIndexed { i, (xFrac, yFrac) ->
            val pulse = (if (reduced) .55f else .42f + .18f * (0.5f + 0.5f * sin(frame * .05f + i))) + if (boosted) .16f else 0f
            val x = w * xFrac
            val y = h * yFrac
            drawOval(
                AVENUE_SHADOW.copy(alpha = .16f),
                Offset(x - w * .018f, y),
                Size(w * .036f, h * .010f),
            )
            drawCircle(
                atmosphere.warmLight.copy(alpha = .22f * pulse),
                radius = w * .016f,
                center = Offset(x, y - h * .012f),
            )
            drawCircle(
                AVENUE_HIGHLIGHT.copy(alpha = .55f * pulse),
                radius = w * .005f,
                center = Offset(x, y - h * .012f),
            )
        }

        if (eraIndex >= 2) {
            val driftCount = if (lowPower) 3 else 7
            repeat(driftCount) { i ->
                val travel = if (reduced) (i * .17f) % 1f else ((frame * (.006f + i * .0011f) + i * .19f) % 1.15f)
                val mx = travel * w - w * .08f
                val my = h * (.16f + (i % 4) * .035f) + if (reduced) 0f else sin(frame * .03f + i) * h * .008f
                drawCircle(
                    color = atmosphere.warmLight.copy(alpha = if (eraIndex >= 5) .16f else .11f),
                    radius = w * (.004f + (i % 3) * .0015f),
                    center = Offset(mx, my),
                )
            }
        }

        if (!reduced) {
            val grateXs = listOf(.34f, .66f)
            grateXs.forEachIndexed { grate, xFrac ->
                val gx = w * xFrac
                val gy = h * .70f
                repeat(if (lowPower) 2 else 4) { wisp ->
                    val life = ((frame * (.010f + wisp * .002f) + grate * .27f + wisp * .21f) % 1f)
                    val rise = life * h * .055f
                    val drift = sin(frame * .024f + wisp + grate) * w * .012f
                    drawOval(
                        color = AVENUE_STEAM.copy(alpha = (1f - life) * .16f),
                        topLeft = Offset(gx + drift - w * .012f, gy - rise),
                        size = Size(w * (.018f + life * .016f), h * (.012f + life * .018f)),
                    )
                }
            }
            repeat(if (lowPower) 3 else 6) { i ->
                val edges = CitySceneLayout.roadEdges(.50f + i * .05f)
                val cx = w * (edges.start + edges.endInclusive) / 2f
                val shimmer = .07f + .05f * (0.5f + 0.5f * sin(frame * .04f + i))
                drawOval(
                    color = atmosphere.warmLight.copy(alpha = shimmer),
                    topLeft = Offset(cx - w * .08f, h * (.505f + i * .05f)),
                    size = Size(w * .16f, h * .028f),
                )
            }
        }
    }
}
