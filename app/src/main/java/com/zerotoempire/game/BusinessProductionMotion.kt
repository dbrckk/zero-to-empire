package com.zerotoempire.game

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

private data class ProductionFx(
    val effect: CanonicalFx,
    val x: Float,
    val y: Float,
    val sizeFraction: Float,
    val periodFrames: Int,
    val phase: Int,
    val alpha: Float,
)

private fun productionFxFor(businessId: Int, tier: Int): List<ProductionFx> = when (businessId) {
    0 -> if (tier >= 2) listOf(ProductionFx(CanonicalFx.STEAM_VENT, .60f, .10f, .30f, 30, 0, .50f)) else emptyList()
    1 -> if (tier >= 2) listOf(ProductionFx(CanonicalFx.INCOME_PICKUP_SPARKLE, .70f, .24f, .24f, 36, 8, .50f)) else emptyList()
    4 -> if (tier >= 1) listOf(ProductionFx(CanonicalFx.CYAN_ENERGY_PULSE, .50f, .28f, .30f, 32, 4, .38f)) else emptyList()
    5 -> if (tier >= 2) listOf(ProductionFx(CanonicalFx.CYAN_ENERGY_PULSE, .32f, .20f, .24f, 36, 12, .34f)) else emptyList()
    6 -> if (tier >= 1) listOf(ProductionFx(CanonicalFx.ORBITAL_ION_TRAIL, .24f, .14f, .26f, 36, 6, .40f)) else emptyList()
    13 -> if (tier >= 2) listOf(ProductionFx(CanonicalFx.SINGULARITY_LENS_PULSE, .50f, .24f, .32f, 40, 2, .40f)) else emptyList()
    else -> emptyList()
}

/**
 * Boucle lente d'animation sur les businesses qui n'ont ni IndustrialBusinessFx
 * (2/3) ni BusinessTierVfxAfterPrimary (7..12). Lit worldFrame dans le lambda
 * de dessin : 10 i/s, aucune recomposition. Reduced motion ou absence d'horloge
 * (écrans hors scène) → frame représentative statique.
 */
@Composable
internal fun BusinessProductionMotion(businessId: Int, tier: Int, modifier: Modifier = Modifier) {
    val effects = remember(businessId, tier) { productionFxFor(businessId, tier) }
    if (effects.isEmpty()) return
    val context = LocalContext.current
    val clock = LocalCityClock.current
    Canvas(modifier) {
        val frame = clock?.worldFrame?.value ?: 0
        effects.forEach { fx ->
            val progress = ((frame + fx.phase) % fx.periodFrames) / fx.periodFrames.toFloat()
            val sheet = SpriteSheets.bitmap(context, canonicalFxRasterRes(fx.effect))
            val cellW = sheet.width / 4
            val cellH = sheet.height / 2
            val index = canonicalFxFrameIndex(progress)
            val side = (size.minDimension * fx.sizeFraction).toInt().coerceAtLeast(1)
            drawImage(
                image = sheet,
                srcOffset = IntOffset((index % 4) * cellW, (index / 4) * cellH),
                srcSize = IntSize(cellW, cellH),
                dstOffset = IntOffset(
                    (size.width * fx.x - side / 2f).toInt(),
                    (size.height * fx.y - side / 2f).toInt(),
                ),
                dstSize = IntSize(side, side),
                alpha = fx.alpha * (1f - progress * .55f),
            )
        }
    }
}
