package com.zerotoempire.game

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp

private data class DistrictInk(
    val wall: Path,
    val roof: Path,
    val windows: List<Offset>,
    val center: Offset,
    val unit: Float,
    val tier: Int,
)

/**
 * The avenue gains real silhouettes with each owned district. These small storefronts
 * sit outside the lanes and never intercept a tap. Geometry is cached by size and tier,
 * not by traffic frames, balance, or the simulation tick.
 */
@Composable
internal fun BuiltDistrictLayer(eraIndex: Int, tiers: List<Int>, modifier: Modifier = Modifier) {
    if (tiers.none { it > 0 }) return
    val style = districtArchitecture(eraIndex)
    val atmosphere = eraAtmosphere(eraIndex)
    Spacer(modifier.drawWithCache {
        val w = size.width
        val h = size.height
        // Pair occupied districts from the far end of the avenue into the foreground.
        // Leave the bottom quarter free for the reactor and the action controls.
        val inks = tiers.take(14).mapIndexedNotNull { index, tier ->
            if (tier <= 0) return@mapIndexedNotNull null
            val east = index % 2 == 1
            val y = .37f + (index / 2) * .057f
            val edges = CitySceneLayout.roadEdges(y)
            val x = if (east) edges.endInclusive + .042f else edges.start - .042f
            val center = Offset(w * x, h * y)
            val unit = minOf(w * .031f, h * .026f) * (.78f + index / 14f * .36f)
            districtInk(style, center, unit, tier)
        }
        val front = lerp(Color(0xFF425667), atmosphere.accent, .20f)
        val top = lerp(Color(0xFF1F303F), atmosphere.accent, .30f)
        val glaze = Brush.verticalGradient(
            listOf(front, Color(0xFF101A26)), startY = h * .30f, endY = h * .78f
        )
        onDrawBehind {
            inks.forEach { district ->
                val (wall, roof, windows, center, u, tier) = district
                if (tier >= 2) {
                    // Recessed plinth and light spill anchor the taller facade to the sidewalk.
                    drawOval(
                        atmosphere.warmLight.copy(alpha = if (tier == 3) .26f else .15f),
                        Offset(center.x - 1.5f * u, center.y - .22f * u), Size(3f * u, .70f * u)
                    )
                }
                drawOval(Color(0x9909121A), Offset(center.x - 1.25f * u, center.y), Size(2.5f * u, .36f * u))
                drawPath(wall, glaze)
                drawPath(roof, top)
                val emission = if (tier == 3) atmosphere.accent else atmosphere.warmLight
                drawPath(roof, emission.copy(alpha = if (tier == 3) .84f else .38f), style = Stroke(width = .09f * u))
                windows.forEach { point ->
                    drawRect(emission.copy(alpha = if (tier == 3) .88f else .62f), point, Size(.23f * u, .14f * u))
                }
            }
        }
    })
}

private fun districtInk(style: DistrictArchitecture, center: Offset, u: Float, tier: Int): DistrictInk {
    val height = .84f + tier * .29f
    fun offset(x: Float, y: Float) = Offset(center.x + x * u, center.y + y * u)
    fun outline(vararg pairs: Pair<Float, Float>) = Path().apply {
        pairs.forEachIndexed { index, (x, y) ->
            val point = offset(x, y)
            if (index == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
        }
        close()
    }
    val roofY = -height
    val roof = when (style) {
        DistrictArchitecture.STREET -> outline(-1.15f to roofY, 0f to (roofY - .51f), 1.14f to roofY, .86f to (roofY + .18f), -.85f to (roofY + .18f))
        DistrictArchitecture.INDUSTRIAL -> outline(-1.12f to roofY, -.68f to (roofY - .45f), -.42f to roofY, .15f to (roofY - .49f), .38f to roofY, .64f to (roofY - .61f), .87f to (roofY - .61f), 1.07f to roofY)
        DistrictArchitecture.TOWER -> outline(-1.05f to roofY, -.71f to (roofY - .25f), -.32f to (roofY - .25f), -.25f to (roofY - .72f), .18f to (roofY - .72f), .36f to (roofY - .26f), .76f to (roofY - .26f), 1.05f to roofY)
        DistrictArchitecture.ORBITAL -> outline(-1.17f to (roofY + .08f), -.60f to (roofY - .36f), -.23f to (roofY - .29f), 0f to (roofY - .72f), .23f to (roofY - .29f), .60f to (roofY - .36f), 1.17f to (roofY + .08f), .67f to (roofY + .23f), -.67f to (roofY + .23f))
    }
    val wall = outline(-1f to 0f, -.86f to roofY, .84f to roofY, 1.02f to 0f, .43f to .10f, -.41f to .10f)
    val windows = buildList {
        val rows = if (tier == 1) 1 else 2
        for (row in 0 until rows) for (column in 0..2) {
            add(offset(-.64f + column * .49f, roofY + .35f + .39f * row))
        }
    }
    return DistrictInk(wall, roof, windows, center, u, tier)
}
