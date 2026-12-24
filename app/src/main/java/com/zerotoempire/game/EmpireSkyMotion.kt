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
 * Couche d'ambiance placée devant le ciel dessiné par EraVistaAAA et derrière
 * les bâtiments : brume lente, aurores pour les ères spatiales et étoile filante
 * brève. Toutes les lectures de clock restent dans le lambda Canvas.
 */
@Composable
internal fun EmpireSkyMotion(
    eraIndex: Int,
    clock: CityWorldClock?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val reduced = MotionQuality.reducedMotion(context)
    val lowPower = MotionQuality.lowPowerMode(context)
    val accent = eraSceneAccent(eraIndex)
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val frame = if (reduced || clock == null) 0f else clock.smoothFrame.value
        val horizon = h * CitySceneLayout.HORIZON_Y

        repeat(if (lowPower) 2 else 4) { i ->
            val speed = .012f + i * .005f
            val x = ((frame * speed + i * .27f) % 1.15f) * w - w * .08f
            val y = horizon * (.28f + i * .12f)
            val radius = w * (.18f + i * .05f)
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = .10f),
                        accent.copy(alpha = .05f),
                        Color.Transparent,
                    ),
                    center = Offset(x, y),
                    radius = radius,
                ),
                topLeft = Offset(x - radius, y - h * .045f),
                size = Size(radius * 2f, h * .09f),
            )
        }

        if (!reduced && !lowPower) {
            repeat(3) { i ->
                val cycle = ((frame * (.011f + i * .003f) + i * .37f) % 1.2f)
                val bx = cycle * w - w * .08f
                val by = h * (.10f + i * .035f) + sin(frame * .08f + i) * h * .012f
                val flap = sin(frame * .42f + i * 1.7f)
                val wing = w * .018f
                drawLine(
                    color = Color(0xFFE8F1FA).copy(alpha = .55f),
                    start = Offset(bx - wing, by + flap * h * .008f),
                    end = Offset(bx, by),
                    strokeWidth = 2.1f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = Color(0xFFE8F1FA).copy(alpha = .55f),
                    start = Offset(bx, by),
                    end = Offset(bx + wing, by + flap * h * .008f),
                    strokeWidth = 2.1f,
                    cap = StrokeCap.Round,
                )
            }
        }

        if (eraIndex >= 6 && !lowPower) {
            val drift = sin(frame * .012f) * w * .06f
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = .12f), Color.Transparent),
                    center = Offset(w * .30f + drift, h * .18f),
                    radius = w * .42f,
                ),
                topLeft = Offset(w * .08f + drift, h * .09f),
                size = Size(w * .45f, h * .18f),
            )
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = .08f), Color.Transparent),
                    center = Offset(w * .72f - drift, h * .24f),
                    radius = w * .34f,
                ),
                topLeft = Offset(w * .52f - drift, h * .16f),
                size = Size(w * .40f, h * .16f),
            )
        }

        if (!reduced && !lowPower) {
            val local = frame % 300f
            if (local < 18f) {
                val p = local / 18f
                val start = Offset(w * (.12f + p * .58f), h * (.08f + p * .16f))
                val end = Offset(start.x + w * .10f, start.y + h * .025f)
                val alpha = (1f - p).coerceIn(0f, 1f)
                drawLine(
                    color = Color.White.copy(alpha = .42f * alpha),
                    start = start,
                    end = end,
                    strokeWidth = 2.5f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = accent.copy(alpha = .22f * alpha),
                    start = Offset(start.x - w * .06f, start.y - h * .015f),
                    end = start,
                    strokeWidth = 1.3f,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}
