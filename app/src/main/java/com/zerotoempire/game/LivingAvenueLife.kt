package com.zerotoempire.game

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import kotlin.math.sin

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

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    atmosphere.warmLight.copy(alpha = .10f),
                    atmosphere.accent.copy(alpha = .04f),
                    Color.Transparent,
                ),
                startY = horizon - h * .04f,
                endY = horizon + h * .10f,
            ),
            topLeft = Offset(0f, horizon - h * .04f),
            size = Size(w, h * .14f),
        )

        val planters = listOf(
            Triple(.11f, .63f, true),
            Triple(.89f, .63f, false),
            Triple(.16f, .79f, false),
            Triple(.84f, .79f, true),
        )
        planters.forEachIndexed { i, (xFrac, yFrac, warm) ->
            val sway = if (reduced) 0f else sin(frame * .031f + i * 1.2f) * w * .008f
            val x = w * xFrac + sway
            val y = h * yFrac
            val s = w * .042f
            drawOval(
                Color(0xFF1A2430).copy(alpha = .10f),
                Offset(x - s * .55f, y - s * .08f),
                Size(s * 1.1f, s * .32f),
            )
            drawRoundRect(
                color = Color(0xFF3E4E3A),
                topLeft = Offset(x - s * .38f, y - s * .42f),
                size = Size(s * .76f, s * .42f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(s * .08f),
            )
            val leaf = if (warm) Color(0xFF6F8F4E) else Color(0xFF4F7A62)
            drawOval(leaf.copy(alpha = .92f), Offset(x - s * .42f, y - s * 1.05f), Size(s * .84f, s * .70f))
            drawOval(
                atmosphere.warmLight.copy(alpha = .18f),
                Offset(x - s * .18f, y - s * .92f),
                Size(s * .28f, s * .22f),
            )
        }

        if (!lowPower) {
            // Hanging sidewalk banners. A thick horizontal stroke read as a loose yellow pill.
            val banners = listOf(.255f to .40f, .745f to .40f)
            banners.forEachIndexed { i, (xFrac, yFrac) ->
                val flap = if (reduced) 0f else sin(frame * .045f + i) * w * .006f
                val x = w * xFrac
                val y = h * yFrac
                val clothW = w * .028f
                val clothH = h * .046f
                drawLine(
                    color = Color(0xFF1A2430),
                    start = Offset(x, y),
                    end = Offset(x, y + clothH + h * .012f),
                    strokeWidth = 2.2f,
                    cap = StrokeCap.Round,
                )
                drawRoundRect(
                    color = atmosphere.accent.copy(alpha = .78f),
                    topLeft = Offset(x - clothW * .15f + flap, y + h * .008f),
                    size = Size(clothW, clothH),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(clothW * .18f, clothW * .18f),
                )
                drawRoundRect(
                    color = Color(0xFFFFE1AA).copy(alpha = .34f),
                    topLeft = Offset(x + clothW * .18f + flap, y + h * .014f),
                    size = Size(clothW * .28f, clothH * .62f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(clothW * .10f, clothW * .10f),
                )
            }
        }

        // Small corner lamps keep the lower sidewalks inhabited without crowding the Power Core.
        listOf(.07f to .86f, .93f to .86f).forEachIndexed { i, (xFrac, yFrac) ->
            val pulse = if (reduced) .55f else .42f + .18f * (0.5f + 0.5f * sin(frame * .05f + i))
            val x = w * xFrac
            val y = h * yFrac
            drawOval(
                Color(0xFF1A2430).copy(alpha = .16f),
                Offset(x - w * .018f, y),
                Size(w * .036f, h * .010f),
            )
            drawCircle(
                atmosphere.warmLight.copy(alpha = .22f * pulse),
                radius = w * .016f,
                center = Offset(x, y - h * .012f),
            )
            drawCircle(
                Color(0xFFFFF1CE).copy(alpha = .55f * pulse),
                radius = w * .005f,
                center = Offset(x, y - h * .012f),
            )
        }

        if (!reduced) {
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
