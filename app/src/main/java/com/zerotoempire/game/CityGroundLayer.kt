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
import androidx.compose.ui.graphics.drawscope.Stroke

internal fun eraSceneAccent(eraIndex: Int): Color = eraAtmosphere(eraIndex).accent

/**
 * Sol, skyline lointaine, route, pads de lots et place du Power Core.
 * Toutes les coordonnées viennent de CitySceneLayout ; ce calque est statique
 * (le mouvement appartient aux acteurs, véhicules et FX).
 */
@Composable
internal fun CityGroundLayer(
    eraIndex: Int,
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
            drawRect(Color(0xC20E1720), Offset(x, top), Size(bw, bh))
            drawRect(accent.copy(alpha = .22f), Offset(x + bw * .2f, top + bh * .28f), Size(bw * .18f, 3f))
        }
        val ground = Path().apply {
            moveTo(0f, h * CitySceneLayout.HORIZON_Y)
            lineTo(w, h * CitySceneLayout.HORIZON_Y - h * .03f)
            lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(ground, Color(0xE51A2530))
        if (eraIndex <= 1) {
            val hy = h * CitySceneLayout.HORIZON_Y
            val factories = listOf(
                .04f to .095f, .16f to .082f, .275f to .105f,
                .675f to .092f, .79f to .110f, .90f to .085f,
            )
            factories.forEachIndexed { idx, (xf, bhF) ->
                val fw = w * .095f
                val fx = w * xf
                val fy = hy - h * bhF
                drawRect(Color(0xFF1C2630), Offset(fx, fy), Size(fw, h * bhF))
                repeat(3) { j ->
                    val rx = fx + fw * (.04f + j * .31f)
                    val saw = Path().apply {
                        moveTo(rx, fy)
                        lineTo(rx + fw * .17f, fy - h * .024f)
                        lineTo(rx + fw * .34f, fy)
                        close()
                    }
                    drawPath(saw, Color(0xFF1C2630))
                }
                repeat(3) { j ->
                    drawRect(
                        if ((idx + j) % 3 == 0) Color(0xFFFFD68A).copy(alpha = .52f) else Color(0xFFFF9B55).copy(alpha = .34f),
                        Offset(fx + fw * (.15f + j * .26f), fy + h * bhF * .40f),
                        Size(fw * .14f, h * .022f),
                    )
                }
            }
            listOf(.388f to .155f, .612f to .170f).forEachIndexed { idx, (xf, stackF) ->
                val x = w * xf
                val stackH = h * stackF
                drawRect(Color(0xFF232E39), Offset(x, hy - stackH), Size(w * .022f, stackH))
                drawLine(Color(0xFFFFD68A).copy(alpha = .38f), Offset(x, hy - stackH), Offset(x + w * .022f, hy - stackH), 1.2f)
                drawRect(
                    Color(0xFFFF9B55).copy(alpha = .62f),
                    Offset(x - w * .003f, hy - stackH + h * .026f),
                    Size(w * .028f, h * .014f),
                )
                repeat(3) { j ->
                    drawCircle(
                        Color(0xFFD9E2EA).copy(alpha = .11f - j * .028f),
                        h * (.020f + j * .012f),
                        Offset(x + w * .011f + j * w * .017f, hy - stackH - h * (.018f + j * .040f)),
                    )
                }
            }
        }
        val road = Path().apply {
            moveTo(w * CitySceneLayout.ROAD_TOP_LEFT, h * CitySceneLayout.HORIZON_Y)
            lineTo(w * CitySceneLayout.ROAD_TOP_RIGHT, h * CitySceneLayout.HORIZON_Y - h * .01f)
            lineTo(w * CitySceneLayout.ROAD_BOTTOM_RIGHT, h * .86f)
            lineTo(w * CitySceneLayout.ROAD_BOTTOM_LEFT, h * .86f); close()
        }
        drawPath(
            path = road,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF3B4E59), Color(0xFF2B3B44)),
                startY = h * CitySceneLayout.HORIZON_Y,
                endY = h * .86f,
            ),
        )
        drawPath(road, accent.copy(alpha = .36f), style = Stroke(width = 2.5f))
        drawPath(
            path = road,
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, Color(0xFFFFD68A).copy(alpha = .30f)),
                startY = h * .50f,
                endY = h * .86f,
            ),
        )
        drawLine(
            color = accent.copy(alpha = .20f),
            start = Offset(w * CitySceneLayout.ROAD_TOP_LEFT, h * CitySceneLayout.HORIZON_Y),
            end = Offset(w * CitySceneLayout.ROAD_BOTTOM_LEFT, h * .86f),
            strokeWidth = 2f,
        )
        drawLine(
            color = accent.copy(alpha = .20f),
            start = Offset(w * CitySceneLayout.ROAD_TOP_RIGHT, h * CitySceneLayout.HORIZON_Y),
            end = Offset(w * CitySceneLayout.ROAD_BOTTOM_RIGHT, h * .86f),
            strokeWidth = 2f,
        )
        repeat(5) { i ->
            val t = (i + .5f) / 5f
            val y = CitySceneLayout.HORIZON_Y + .12f + .42f * t
            val edges = CitySceneLayout.roadEdges(y)
            val cx = (edges.start + edges.endInclusive) / 2f
            drawLine(
                color = Color(0xFFFFE2A6).copy(alpha = .88f),
                start = Offset(w * cx, h * y),
                end = Offset(w * (cx - .018f), h * y + h * .024f),
                strokeWidth = 6.5f,
                cap = StrokeCap.Round,
            )
        }
        CitySceneLayout.heroLots.forEach { slot ->
            val padW = w * .30f
            val padH = h * .060f
            val cx = w * slot.x
            val cy = h * slot.y
            val pad = Path().apply {
                moveTo(cx, cy - padH * .55f)
                lineTo(cx + padW * .5f, cy)
                lineTo(cx, cy + padH * .55f)
                lineTo(cx - padW * .5f, cy); close()
            }
            drawPath(pad, Color(0xE628353D))
            drawPath(pad, accent.copy(alpha = .30f), style = Stroke(width = 2f))
        }
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFC46B).copy(alpha = .15f), Color.Transparent),
                center = Offset(w * .5f, h * .74f),
                radius = w * .62f,
            ),
            topLeft = Offset(0f, h * .52f),
            size = Size(w, h * .36f),
        )
        // Power Core plaza: dark halo to make the reactor the focal landmark.
        val core = CitySceneLayout.corePlaza
        val coreCenter = Offset(w * core.x, h * core.y)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.Black.copy(alpha = .58f), Color.Black.copy(alpha = .20f), Color.Transparent),
                center = coreCenter,
                radius = w * .40f,
            ),
            radius = w * .40f,
            center = coreCenter,
        )
        drawOval(
            color = accent.copy(alpha = .16f),
            topLeft = Offset(w * core.x - w * .17f, h * core.y + h * .028f),
            size = Size(w * .34f, h * .045f),
        )
        drawOval(
            color = accent.copy(alpha = .34f),
            topLeft = Offset(w * core.x - w * .17f, h * core.y + h * .028f),
            size = Size(w * .34f, h * .045f),
            style = Stroke(width = 2f),
        )
    }
}
