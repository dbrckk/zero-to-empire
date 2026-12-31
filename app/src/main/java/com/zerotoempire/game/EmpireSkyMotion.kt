package com.zerotoempire.game

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import kotlin.math.sin

private data class SkyGlow(val brush: Brush, val topLeft: Offset, val extent: Size)

private fun DrawScope.drawSkyGlow(glow: SkyGlow, x: Float) {
    // Translating the drawing context moves both the oval and its cached shader.
    translate(left = x) {
        drawOval(glow.brush, topLeft = glow.topLeft, size = glow.extent)
    }
}

/**
 * Couche d'ambiance placée devant le ciel dessiné par EraVistaAAA et derrière
 * les bâtiments : brume lente, aurores pour les ères spatiales et étoile filante
 * brève. L’horloge est lue uniquement lors du dessin.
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
    Box(modifier.drawWithCache {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@drawWithCache onDrawBehind {}
        val horizon = h * CitySceneLayout.HORIZON_Y
        val fogColors = listOf(Color.White.copy(alpha = .035f), accent.copy(alpha = .025f), Color.Transparent)
        val fog = List(if (lowPower) 2 else 3) { i ->
            val y = horizon * (.82f + i * .05f)
            val radius = w * (.42f + i * .08f)
            SkyGlow(
                Brush.radialGradient(fogColors, center = Offset(0f, y), radius = radius),
                Offset(-radius, y - h * .055f), Size(radius * 2f, h * .11f),
            )
        }
        val aurora = if (eraIndex >= 6 && !lowPower) listOf(
            SkyGlow(
                Brush.radialGradient(
                    listOf(accent.copy(alpha = .12f), Color.Transparent),
                    center = Offset(w * .30f, h * .18f), radius = w * .42f,
                ),
                Offset(w * .08f, h * .09f), Size(w * .45f, h * .18f),
            ),
            SkyGlow(
                Brush.radialGradient(
                    listOf(accent.copy(alpha = .08f), Color.Transparent),
                    center = Offset(w * .72f, h * .24f), radius = w * .34f,
                ),
                Offset(w * .52f, h * .16f), Size(w * .40f, h * .16f),
            ),
        ) else emptyList()

        onDrawBehind {
            val frame = if (reduced || clock == null) 0f else clock.smoothFrame.value
            fog.forEachIndexed { i, glow ->
                val speed = .018f + i * .007f
                drawSkyGlow(glow, ((frame * speed + i * .31f) % 1f) * w)
            }
            if (aurora.isNotEmpty()) {
                val drift = sin(frame * .012f) * w * .06f
                drawSkyGlow(aurora[0], drift)
                drawSkyGlow(aurora[1], -drift)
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
    })
}
