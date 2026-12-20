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
    const val ROAD_TOP_LEFT = .38f
    const val ROAD_TOP_RIGHT = .57f
    const val ROAD_BOTTOM_LEFT = .17f
    const val ROAD_BOTTOM_RIGHT = .88f

    /** Ancre des 4 cartes de lots héros (gauche/droite alterné, du haut vers le bas). */
    val heroLots = listOf(
        SceneSlot(.23f, .43f),
        SceneSlot(.77f, .53f),
        SceneSlot(.24f, .67f),
        SceneSlot(.76f, .78f),
    )

    val corePlaza = SceneSlot(.50f, .93f)

    /** Edges x (gauche..droite) de la route trapézoïdale à une hauteur donnée. */
    fun roadEdges(yFraction: Float): ClosedFloatingPointRange<Float> {
        val t = ((yFraction - HORIZON_Y) / (1f - HORIZON_Y)).coerceIn(0f, 1f)
        val left = ROAD_TOP_LEFT + (ROAD_BOTTOM_LEFT - ROAD_TOP_LEFT) * t
        val right = ROAD_TOP_RIGHT + (ROAD_BOTTOM_RIGHT - ROAD_TOP_RIGHT) * t
        return left..right
    }

    /** Parcelles sur les deux flancs de la route, du haut vers le bas. */
    fun terrainSlots(count: Int): List<SceneSlot> = List(count) { i ->
        val row = i / 2
        val left = i % 2 == 0
        SceneSlot(
            x = if (left) .15f + (row % 2) * .04f else .85f - (row % 2) * .04f,
            y = .44f + row * .115f,
            scale = .86f + row * .05f,
        )
    }

    /** Slots de circulation le long de la route, utilisés par le trafic. */
    fun roadSlot(index: Int, count: Int, lateral: Float): SceneSlot {
        val t = if (count <= 1) .5f else index / (count - 1f)
        val y = .36f + .58f * t
        val edges = roadEdges(y)
        return SceneSlot(
            x = edges.start + (edges.endInclusive - edges.start) * lateral.coerceIn(.08f, .92f),
            y = y,
            scale = .82f + .26f * t,
        )
    }

    /** Hauteur de scène : 620 dp max sur téléphone (préserve le Power Core visible), 540 dp min. */
    fun stageHeightDp(screenWidthDp: Int): Dp =
        (screenWidthDp * 1.72f).coerceIn(540f, 620f).dp
}
