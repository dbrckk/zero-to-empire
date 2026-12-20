package com.zerotoempire.game

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.sin

internal fun eraSceneAccent(eraIndex: Int): Color = when (eraIndex) {
    in 0..1 -> EmpireColors.Gold
    in 2..5 -> EmpireColors.Cyan
    in 6..8 -> EmpireColors.Violet
    else -> EmpireColors.GoldBright
}

/**
 * Sol, skyline lointaine, route, pads de lots et conduits d'énergie.
 * Toutes les coordonnées viennent de CitySceneLayout ; la pulsation des
 * conduits lit smoothFrame dans le lambda de dessin (redraw sans recomposition).
 */
@Composable
internal fun CityGroundLayer(
    eraIndex: Int,
    worldFrame: State<Int>,
    modifier: Modifier = Modifier,
) {
    val accent = eraSceneAccent(eraIndex)
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        repeat(9) { i ->
            val bw = w * (.055f + (i % 3) * .014f)
            val bh = h * (.06f + (i % 4) * .022f + if (eraIndex >= 4) .05f else 0f)
            val x = w * (.02f + i * .112f)
            val top = h * CitySceneLayout.HORIZON_Y - bh
            drawRect(Color(0xB50B1218), Offset(x, top), Size(bw, bh))
            drawRect(accent.copy(alpha = .14f), Offset(x + bw * .2f, top + bh * .28f), Size(bw * .18f, 3f))
        }
        val ground = Path().apply {
            moveTo(0f, h * CitySceneLayout.HORIZON_Y)
            lineTo(w, h * CitySceneLayout.HORIZON_Y - h * .03f)
            lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(ground, Color(0xE5121A20))
        val road = Path().apply {
            moveTo(w * CitySceneLayout.ROAD_TOP_LEFT, h * CitySceneLayout.HORIZON_Y)
            lineTo(w * CitySceneLayout.ROAD_TOP_RIGHT, h * CitySceneLayout.HORIZON_Y - h * .01f)
            lineTo(w * CitySceneLayout.ROAD_BOTTOM_RIGHT, h)
            lineTo(w * CitySceneLayout.ROAD_BOTTOM_LEFT, h); close()
        }
        drawPath(road, Color(0xFF1A2227))
        drawPath(road, accent.copy(alpha = .12f), style = Stroke(width = 2f))
        val pulse = (worldFrame.value % 180) / 180f
        repeat(7) { i ->
            val t = ((i / 6f) + pulse) % 1f
            val y = CitySceneLayout.HORIZON_Y + (1f - CitySceneLayout.HORIZON_Y) * t
            val edges = CitySceneLayout.roadEdges(y)
            val cx = (edges.start + edges.endInclusive) / 2f
            drawLine(
                color = accent.copy(alpha = .30f),
                start = Offset(w * cx, h * y),
                end = Offset(w * (cx - .028f), h * y + h * .032f),
                strokeWidth = 3f,
                cap = StrokeCap.Round,
            )
        }
        CitySceneLayout.heroLots.forEach { slot ->
            val padW = w * .27f
            val padH = h * .052f
            val cx = w * slot.x
            val cy = h * (slot.y - .015f)
            val pad = Path().apply {
                moveTo(cx, cy - padH * .55f)
                lineTo(cx + padW * .5f, cy)
                lineTo(cx, cy + padH * .55f)
                lineTo(cx - padW * .5f, cy); close()
            }
            drawPath(pad, Color(0xE6232D31))
            drawPath(pad, accent.copy(alpha = .18f), style = Stroke(width = 2f))
        }
        val core = CitySceneLayout.corePlaza
        CitySceneLayout.heroLots.forEachIndexed { i, slot ->
            val glow = (.10f + .10f * sin(pulse * 6.2831853f + i)).coerceAtLeast(.05f)
            drawLine(
                color = accent.copy(alpha = glow),
                start = Offset(w * slot.x, h * (slot.y - .015f)),
                end = Offset(w * core.x, h * (core.y - .03f)),
                strokeWidth = 2.5f,
            )
        }
    }
}
