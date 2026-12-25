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
    const val ROAD_TOP_LEFT = .34f
    const val ROAD_TOP_RIGHT = .66f
    const val ROAD_BOTTOM_LEFT = .20f
    const val ROAD_BOTTOM_RIGHT = .80f

    /** Grille 2×2 de lots héros compacts sur les flancs, avenue centrale dégagée. */
    val heroLots = listOf(
        SceneSlot(.095f, .36f),
        SceneSlot(.905f, .36f),
        SceneSlot(.095f, .62f),
        SceneSlot(.905f, .62f),
    )

    val corePlaza = SceneSlot(.50f, .93f)

    /** Edges x (gauche..droite) de la route trapézoïdale à une hauteur donnée. */
    fun roadEdges(yFraction: Float): ClosedFloatingPointRange<Float> {
        val t = ((yFraction - HORIZON_Y) / (1f - HORIZON_Y)).coerceIn(0f, 1f)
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

    /** Hauteur de scène plafonnée pour garder le Power Core, Next Investment et District Network au-dessus du dock. */
    fun stageHeightDp(screenWidthDp: Int, screenHeightDp: Int): Dp =
        minOf(screenWidthDp * 1.52f, screenHeightDp - 356f).coerceIn(430f, 524f).dp
}
