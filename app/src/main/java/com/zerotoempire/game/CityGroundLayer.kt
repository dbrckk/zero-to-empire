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

private val GROUND_PATH = Path()
private val ROAD_PATH = Path()
private val WALK_PATH = Path()
private val PAD_PATH = Path()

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
        GROUND_PATH.reset()
        GROUND_PATH.moveTo(0f, h * CitySceneLayout.HORIZON_Y)
        GROUND_PATH.lineTo(w, h * CitySceneLayout.HORIZON_Y)
        GROUND_PATH.lineTo(w, h)
        GROUND_PATH.lineTo(0f, h)
        GROUND_PATH.close()
        drawPath(
            path = GROUND_PATH,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF1A2834), Color(0xFF14202A), Color(0xFF0E171F)),
                startY = h * CitySceneLayout.HORIZON_Y,
                endY = h,
            ),
        )
        // Cool sidewalk grain so the flanks read as stone, not a muddy slab.
        repeat(22) { i ->
            val gx = w * (((i * 97) % 1000) / 1000f)
            val gy = h * (.34f + ((i * 53) % 100) / 100f * .58f)
            drawCircle(
                color = Color(0xFF8AA0B0).copy(alpha = .035f + (i % 3) * .010f),
                radius = 1.0f + (i % 3),
                center = Offset(gx, gy),
            )
        }

        ROAD_PATH.reset()
        ROAD_PATH.moveTo(w * CitySceneLayout.ROAD_TOP_LEFT, h * CitySceneLayout.HORIZON_Y)
        ROAD_PATH.lineTo(w * CitySceneLayout.ROAD_TOP_RIGHT, h * CitySceneLayout.HORIZON_Y)
        ROAD_PATH.lineTo(w * CitySceneLayout.ROAD_BOTTOM_RIGHT, h * .86f)
        ROAD_PATH.lineTo(w * CitySceneLayout.ROAD_BOTTOM_LEFT, h * .86f)
        ROAD_PATH.close()
        drawPath(
            path = ROAD_PATH,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF2A3642), Color(0xFF1B252E), Color(0xFF141C24)),
                startY = h * CitySceneLayout.HORIZON_Y,
                endY = h * .86f,
            ),
        )
        // Asphalt speckle keeps the avenue from reading as a flat grey trapezoid.
        repeat(36) { i ->
            val t = ((i * 37) % 100) / 100f
            val yFrac = CitySceneLayout.HORIZON_Y + .04f + t * .50f
            val edges = CitySceneLayout.roadEdges(yFrac)
            val xFrac = edges.start + (edges.endInclusive - edges.start) * (((i * 53) % 100) / 100f)
            drawCircle(
                color = Color(0xFF8A97A4).copy(alpha = .07f + (i % 3) * .015f),
                radius = 0.8f + (i % 2),
                center = Offset(w * xFrac, h * yFrac),
            )
        }

        fun sidewalkPath(sideLeft: Boolean): Path {
            WALK_PATH.reset()
            val top = CitySceneLayout.roadEdges(CitySceneLayout.HORIZON_Y)
            val bottom = CitySceneLayout.roadEdges(.86f)
            val topX = if (sideLeft) top.start else top.endInclusive
            val bottomX = if (sideLeft) bottom.start else bottom.endInclusive
            val outward = if (sideLeft) -.092f else .092f
            WALK_PATH.moveTo(w * topX, h * CitySceneLayout.HORIZON_Y)
            WALK_PATH.lineTo(w * bottomX, h * .86f)
            WALK_PATH.lineTo(w * (bottomX + outward), h * .90f)
            WALK_PATH.lineTo(w * (topX + outward * .34f), h * CitySceneLayout.HORIZON_Y)
            WALK_PATH.close()
            return WALK_PATH
        }
        listOf(true, false).forEach { left ->
            val walk = sidewalkPath(left)
            drawPath(
                walk,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF3A4A58), Color(0xFF2A3844), Color(0xFF22303A)),
                    startY = h * CitySceneLayout.HORIZON_Y,
                    endY = h * .90f,
                ),
            )
            // Raised curb: dark outer lip plus a warm inner highlight.
            drawPath(walk, Color(0xFF0C141C).copy(alpha = .70f), style = Stroke(6.4f))
            drawPath(walk, Color(0xFFE8D2A0).copy(alpha = .42f), style = Stroke(1.8f))
        }

        // Crisp center dashes and edge lanes on the dark asphalt.
        repeat(6) { i ->
            val t = (i + .45f) / 6f
            val y = CitySceneLayout.HORIZON_Y + .10f + .44f * t
            val edges = CitySceneLayout.roadEdges(y)
            val cx = (edges.start + edges.endInclusive) / 2f
            val dash = .012f + .010f * t
            drawLine(
                color = Color(0xFFFFF1CE).copy(alpha = .55f + .18f * t),
                start = Offset(w * cx, h * y),
                end = Offset(w * cx, h * (y + dash)),
                strokeWidth = 2.6f + 1.4f * t,
                cap = StrokeCap.Round,
            )
        }
        listOf(.28f, .72f).forEach { lateral ->
            var prev: Offset? = null
            repeat(8) { i ->
                val yFrac = CitySceneLayout.HORIZON_Y + .08f + i * .065f
                val edges = CitySceneLayout.roadEdges(yFrac)
                val x = edges.start + (edges.endInclusive - edges.start) * lateral
                val point = Offset(w * x, h * yFrac)
                prev?.let { start ->
                    drawLine(
                        color = Color(0xFFD7E4EE).copy(alpha = .16f),
                        start = start,
                        end = point,
                        strokeWidth = 1.4f,
                        cap = StrokeCap.Round,
                    )
                }
                prev = point
            }
        }

        // Perspective crosswalks: plaza plus a quieter mid-avenue stripe set.
        for (k in 0..4) {
            val frac = .73f + k * .026f
            val edges = CitySceneLayout.roadEdges(frac)
            drawRect(
                Color(0xFFFFF6DC).copy(alpha = .28f - k * .028f),
                Offset(w * edges.start + w * .035f, h * frac),
                Size(w * (edges.endInclusive - edges.start - .07f), h * .011f),
            )
        }
        for (k in 0..2) {
            val frac = .455f + k * .018f
            val edges = CitySceneLayout.roadEdges(frac)
            drawRect(
                Color(0xFFFFF6DC).copy(alpha = .14f - k * .022f),
                Offset(w * edges.start + w * .028f, h * frac),
                Size(w * (edges.endInclusive - edges.start - .056f), h * .007f),
            )
        }

        // Sidewalk pads keep crates, barrels, and planters grounded as a set.
        data class StreetProp(val x: Float, val y: Float, val size: Float, val warm: Boolean)
        val pads = listOf(
            Triple(.12f, .74f, .11f),
            Triple(.88f, .74f, .11f),
            Triple(.18f, .82f, .10f),
            Triple(.82f, .82f, .10f),
        )
        pads.forEach { (px, py, pw) ->
            drawOval(
                Color(0xFF1A242C).copy(alpha = .78f),
                Offset(w * (px - pw * .5f), h * (py - .018f)),
                Size(w * pw, h * .036f),
            )
            drawOval(
                Color(0xFF8AA0B0).copy(alpha = .18f),
                Offset(w * (px - pw * .5f), h * (py - .018f)),
                Size(w * pw, h * .036f),
                style = Stroke(1.4f),
            )
        }
        val props = listOf(
            StreetProp(.095f, .735f, .034f, true),
            StreetProp(.145f, .748f, .028f, false),
            StreetProp(.175f, .818f, .032f, true),
            StreetProp(.905f, .735f, .034f, false),
            StreetProp(.855f, .748f, .028f, true),
            StreetProp(.825f, .818f, .032f, true),
        )
        props.forEach { p ->
            val px = w * p.x
            val py = h * p.y
            val s = w * p.size
            drawOval(Color.Black.copy(alpha = .38f), Offset(px - s * .55f, py - s * .06f), Size(s * 1.1f, s * .38f))
            drawRoundRect(
                if (p.warm) Color(0xFF6A5440) else Color(0xFF455F74),
                Offset(px - s * .45f, py - s * .78f),
                Size(s * .9f, s * .78f),
                androidx.compose.ui.geometry.CornerRadius(s * .10f),
            )
            drawLine(
                if (p.warm) Color(0xFFFFC47A).copy(alpha = .55f) else Color(0xFF8BB4D0).copy(alpha = .40f),
                Offset(px - s * .40f, py - s * .76f),
                Offset(px + s * .40f, py - s * .76f),
                1.2f,
            )
        }

        val midEdges = CitySceneLayout.roadEdges(.69f)
        val midX = w * (midEdges.start + midEdges.endInclusive) / 2f
        drawOval(Color(0xFF10181F), Offset(midX - w * .028f, h * .687f), Size(w * .056f, h * .012f))
        drawOval(Color(0xFFFFD68A).copy(alpha = .22f), Offset(midX - w * .028f, h * .687f), Size(w * .056f, h * .012f), style = Stroke(1.2f))

        CitySceneLayout.heroLots.forEach { slot ->
            val padW = w * .18f
            val padH = h * .042f
            val cx = w * slot.x
            val cy = h * slot.y
            PAD_PATH.reset()
            PAD_PATH.moveTo(cx, cy - padH * .55f)
            PAD_PATH.lineTo(cx + padW * .5f, cy)
            PAD_PATH.lineTo(cx, cy + padH * .55f)
            PAD_PATH.lineTo(cx - padW * .5f, cy)
            PAD_PATH.close()
            drawPath(PAD_PATH, Color(0xCC1A242C))
            drawPath(PAD_PATH, accent.copy(alpha = .22f), style = Stroke(width = 1.6f))
        }

        // Power Core plaza: circular stone pad, contact shadow, and a crisp rim.
        val core = CitySceneLayout.corePlaza
        val coreCenter = Offset(w * core.x, h * core.y)
        drawOval(
            color = Color.Black.copy(alpha = .42f),
            topLeft = Offset(coreCenter.x - w * .20f, coreCenter.y + h * .018f),
            size = Size(w * .40f, h * .055f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF2A3844), Color(0xFF1A242C), Color(0xFF10181F)),
                center = coreCenter,
                radius = w * .20f,
            ),
            radius = w * .195f,
            center = coreCenter,
        )
        drawCircle(
            color = Color(0xFF0A1016).copy(alpha = .70f),
            radius = w * .195f,
            center = coreCenter,
            style = Stroke(width = 5.2f),
        )
        drawCircle(
            color = accent.copy(alpha = .55f),
            radius = w * .178f,
            center = coreCenter,
            style = Stroke(width = 2.2f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = .22f), Color.Transparent),
                center = coreCenter,
                radius = w * .16f,
            ),
            radius = w * .16f,
            center = coreCenter,
        )
        drawCircle(
            color = Color(0xFFFFE1AA).copy(alpha = .28f),
            radius = w * .118f,
            center = coreCenter,
            style = Stroke(width = 1.4f),
        )
    }
}
