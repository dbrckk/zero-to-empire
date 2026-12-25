package com.zerotoempire.game

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
        val rayPulse = if (reduced) .16f else .10f + .08f * (0.5f + 0.5f * sin(frame * .013f))
        val rayOrigin = Offset(w * .50f, horizon * .98f)
        repeat(if (lowPower) 3 else 5) { i ->
            val spread = (i - 2) * w * .13f
            drawLine(
                color = Color(0xFFFFE1AA).copy(alpha = rayPulse * (.28f - i * .03f).coerceAtLeast(.08f)),
                start = rayOrigin,
                end = Offset(rayOrigin.x + spread, horizon * (.22f + (i % 2) * .06f)),
                strokeWidth = 7f - i * .4f,
                cap = StrokeCap.Round,
            )
        }

        repeat(if (lowPower) 2 else 4) { i ->
            val speed = .010f + i * .004f
            val x = ((frame * speed + i * .27f) % 1.18f) * w - w * .10f
            val y = horizon * (.26f + i * .11f)
            val puff = w * (.055f + i * .012f)
            // Soft multi-lobe cloud silhouette instead of a single oval blob.
            listOf(
                Offset(x, y) to puff,
                Offset(x - puff * .72f, y + puff * .12f) to puff * .72f,
                Offset(x + puff * .78f, y + puff * .08f) to puff * .68f,
                Offset(x + puff * .18f, y - puff * .28f) to puff * .58f,
            ).forEach { (center, radius) ->
                drawOval(
                    color = Color.White.copy(alpha = .08f),
                    topLeft = Offset(center.x - radius * 1.35f, center.y - radius * .72f),
                    size = Size(radius * 2.7f, radius * 1.44f),
                )
                drawOval(
                    color = Color.White.copy(alpha = .10f),
                    topLeft = Offset(center.x - radius, center.y - radius * .52f),
                    size = Size(radius * 2f, radius * 1.04f),
                )
            }
        }

        if (!reduced && !lowPower) {
            repeat(4) { i ->
                val cycle = ((frame * (.010f + i * .0025f) + i * .31f) % 1.25f)
                val bx = cycle * w - w * .10f
                val by = h * (.09f + i * .028f) + sin(frame * .07f + i) * h * .014f
                val flap = sin(frame * .55f + i * 1.4f)
                val wing = w * .016f
                val body = Color(0xFFE8F1FA).copy(alpha = .62f)
                drawOval(
                    color = body,
                    topLeft = Offset(bx - w * .006f, by - h * .004f),
                    size = Size(w * .012f, h * .008f),
                )
                drawLine(
                    color = body,
                    start = Offset(bx - wing, by + flap * h * .010f),
                    end = Offset(bx, by),
                    strokeWidth = 2.0f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = body,
                    start = Offset(bx, by),
                    end = Offset(bx + wing, by - flap * h * .010f),
                    strokeWidth = 2.0f,
                    cap = StrokeCap.Round,
                )
            }
        }

        if (eraIndex >= 6 && !lowPower) {
            val drift = sin(frame * .012f) * w * .06f
            drawOval(
                color = accent.copy(alpha = .08f),
                topLeft = Offset(w * .08f + drift, h * .09f),
                size = Size(w * .45f, h * .18f),
            )
            drawOval(
                color = accent.copy(alpha = .06f),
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
