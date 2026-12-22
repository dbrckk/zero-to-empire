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

        repeat(if (lowPower) 2 else 3) { i ->
            val speed = .018f + i * .007f
            val x = ((frame * speed + i * .31f) % 1f) * w
            val y = horizon * (.82f + i * .05f)
            val radius = w * (.42f + i * .08f)
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = .035f),
                        accent.copy(alpha = .025f),
                        Color.Transparent,
                    ),
                    center = Offset(x, y),
                    radius = radius,
                ),
                topLeft = Offset(x - radius, y - h * .055f),
                size = Size(radius * 2f, h * .11f),
            )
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
