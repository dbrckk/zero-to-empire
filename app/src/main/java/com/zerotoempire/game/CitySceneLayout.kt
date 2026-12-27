package com.zerotoempire.game

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Point d'ancrage normalisé (fractions 0..1 de la scène) : x = centre, y = base/pivot. */
internal data class SceneSlot(
    val x: Float,
    val y: Float,
    val scale: Float = 1f,
)

/**
 * Source de vérité unique pour la scène Empire : fond, route, pads des lots,
 * terrain, machines, personnages et trafic lisent tous ces fractions.
 */
internal object CitySceneLayout {
    const val HORIZON_Y = .30f
    const val ROAD_END_Y = .86f
    const val ROAD_TOP_LEFT = .38f
    const val ROAD_TOP_RIGHT = .57f
    const val ROAD_BOTTOM_LEFT = .24f
    const val ROAD_BOTTOM_RIGHT = .78f

    /** Grille 2×2 de lots héros compacts autour d'une route centrale dégagée. */
    val heroLots = listOf(
        SceneSlot(.13f, .36f),
        SceneSlot(.87f, .36f),
        SceneSlot(.13f, .62f),
        SceneSlot(.87f, .62f),
    )

    val corePlaza = SceneSlot(.50f, .93f)

    /** Edges x (gauche..droite) de la route trapézoïdale à une hauteur donnée. */
    fun roadEdges(yFraction: Float): ClosedFloatingPointRange<Float> {
        val t = ((yFraction - HORIZON_Y) / (ROAD_END_Y - HORIZON_Y)).coerceIn(0f, 1f)
        val left = ROAD_TOP_LEFT + (ROAD_BOTTOM_LEFT - ROAD_TOP_LEFT) * t
        val right = ROAD_TOP_RIGHT + (ROAD_BOTTOM_RIGHT - ROAD_TOP_RIGHT) * t
        return left..right
    }

    /** Les tuiles de terrain servent de fondation aux pads des lots héros. */
    fun terrainSlots(count: Int): List<SceneSlot> = List(count) { i ->
        heroLots[i.coerceIn(0, heroLots.lastIndex)]
    }

    /** Slots de circulation le long de la route, au-dessus de la place du Power Core. */
    fun roadSlot(index: Int, count: Int, lateral: Float): SceneSlot {
        val t = if (count <= 1) .5f else index / (count - 1f)
        val y = .37f + .38f * t
        val edges = roadEdges(y)
        return SceneSlot(
            x = edges.start + (edges.endInclusive - edges.start) * lateral.coerceIn(.10f, .90f),
            y = y,
            scale = .84f + .22f * t,
        )
    }

    /** Hauteur bornée pour préserver la place du Power Core sous la ville. */
    fun stageHeightDp(screenWidthDp: Int, screenHeightDp: Int): Dp =
        minOf(screenWidthDp * 1.56f, screenHeightDp - 340f).coerceIn(400f, 560f).dp
}
