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
            val banners = listOf(.27f to .39f, .73f to .39f)
            banners.forEachIndexed { i, (xFrac, yFrac) ->
                val flap = if (reduced) 0f else sin(frame * .045f + i) * w * .012f
                val x = w * xFrac
                val y = h * yFrac
                drawLine(
                    color = Color(0xFF1A2430),
                    start = Offset(x, y),
                    end = Offset(x, y + h * .055f),
                    strokeWidth = 2.2f,
                    cap = StrokeCap.Round,
                )
                val cloth = Path().apply {
                    moveTo(x, y + h * .006f)
                    lineTo(x + w * .046f + flap, y + h * .018f)
                    lineTo(x + w * .042f + flap * .6f, y + h * .044f)
                    lineTo(x, y + h * .034f)
                    close()
                }
                drawPath(cloth, atmosphere.accent.copy(alpha = .55f))
                drawPath(cloth, Color(0xFFFFE1AA).copy(alpha = .28f))
            }
        }

        if (!reduced) {
            repeat(if (lowPower) 3 else 6) { i ->
                val edges = CitySceneLayout.roadEdges(.50f + i * .05f)
                val cx = w * (edges.start + edges.endInclusive) / 2f
                val shimmer = .07f + .05f * (0.5f + 0.5f * sin(frame * .04f + i))
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(atmosphere.warmLight.copy(alpha = shimmer), Color.Transparent),
                        center = Offset(cx, h * (.52f + i * .05f)),
                        radius = w * .08f,
                    ),
                    topLeft = Offset(cx - w * .08f, h * (.505f + i * .05f)),
                    size = Size(w * .16f, h * .028f),
                )
            }
        }
    }
}
