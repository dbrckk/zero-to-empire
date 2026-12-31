package com.zerotoempire.game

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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

/**
 * Static ground details. Keep navigation and actors in front of this layer;
 * all geometry follows the same road projection as the City and traffic.
 */
@Composable
internal fun CityAvenueFinish(eraIndex: Int, modifier: Modifier = Modifier) {
    val accent = eraSceneAccent(eraIndex)
    val family = when (eraIndex) {
        0, 1 -> 0 // Street paving
        2, 3 -> 1 // Industrial rail tracks
        4, 5, 6 -> 2 // Orbital edge lights
        else -> 3 // Late-era energy pathways
    }
    Box(modifier.drawWithCache {
        val w = size.width
        val h = size.height
        fun roadPoint(y: Float, track: Float): Offset {
            val edges = CitySceneLayout.roadEdges(y)
            return Offset(w * (edges.start + (edges.endInclusive - edges.start) * track), h * y)
        }
        val picks = floatArrayOf(.42f, .47f, .53f, .60f, .68f, .77f)
        val bright = lerp(accent, Color(0xFFFFE6B0), .22f)
        val laneTracks = floatArrayOf(.14f, .86f)
        val paving = Path().apply {
            picks.forEach { y ->
                val left = roadPoint(y, .07f)
                val right = roadPoint(y, .93f)
                moveTo(left.x, left.y)
                lineTo(right.x, right.y)
            }
        }
        val rails = laneTracks.map { track -> roadPoint(.35f, track) to roadPoint(.83f, track) }
        val lights = picks.flatMap { y -> laneTracks.map { track -> roadPoint(y, track) to (w * (.0025f + y * .005f)) } }
        val glow = Brush.verticalGradient(
            colors = listOf(Color.Transparent, accent.copy(alpha = .15f), Color.Transparent),
            startY = h * .33f, endY = h * .85f,
        )
        onDrawBehind {
            if (family >= 2) {
                drawRect(glow, Offset(w * .30f, h * .33f), Size(w * .40f, h * .52f))
            }
            when (family) {
                0 -> drawPath(paving, Color(0xFF172936).copy(alpha = .38f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()))
                1 -> rails.forEach { (start, end) ->
                    drawLine(Color(0xFF122333).copy(alpha = .54f), start, end, 3.dp.toPx(), cap = StrokeCap.Round)
                    drawLine(bright.copy(alpha = .30f), start, end, 1.dp.toPx(), cap = StrokeCap.Round)
                }
                2 -> lights.forEach { (point, radius) ->
                    drawCircle(accent.copy(alpha = .18f), radius * 2f, point)
                    drawCircle(bright.copy(alpha = .76f), radius, point)
                }
                else -> {
                    rails.forEach { (start, end) ->
                        drawLine(accent.copy(alpha = .22f), start, end, 4.dp.toPx(), cap = StrokeCap.Round)
                        drawLine(bright.copy(alpha = .63f), start, end, 1.dp.toPx(), cap = StrokeCap.Round)
                    }
                    lights.forEach { (point, radius) -> drawCircle(bright.copy(alpha = .80f), radius, point) }
                }
            }
        }
    })
}
