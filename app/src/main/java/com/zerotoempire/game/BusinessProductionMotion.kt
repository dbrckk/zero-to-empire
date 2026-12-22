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
    0 -> if (tier >= 1) listOf(ProductionFx(CanonicalFx.INCOME_PICKUP_SPARKLE, .72f, .26f, .22f, 38, 0, .42f)) else emptyList()
    1 -> if (tier >= 1) listOf(ProductionFx(CanonicalFx.INCOME_PICKUP_SPARKLE, .70f, .24f, .24f, 36, 8, .46f)) else emptyList()
    2 -> emptyList() // IndustrialBusinessFx gère le fourneau
    3 -> emptyList() // IndustrialBusinessFx gère fumée + plasma
    4 -> if (tier >= 1) listOf(ProductionFx(CanonicalFx.CYAN_ENERGY_PULSE, .50f, .28f, .30f, 32, 4, .38f)) else emptyList()
    5 -> if (tier >= 2) listOf(ProductionFx(CanonicalFx.CYAN_ENERGY_PULSE, .32f, .20f, .24f, 36, 12, .34f)) else emptyList()
    6 -> if (tier >= 1) listOf(ProductionFx(CanonicalFx.ORBITAL_ION_TRAIL, .24f, .14f, .26f, 36, 6, .40f)) else emptyList()
    7 -> if (tier >= 1) listOf(ProductionFx(CanonicalFx.STEAM_VENT, .32f, .18f, .30f, 42, 2, .34f)) else emptyList()
    8 -> if (tier >= 2) listOf(ProductionFx(CanonicalFx.STELLAR_FLARE, .52f, .22f, .34f, 44, 6, .30f)) else emptyList()
    9 -> if (tier >= 2) listOf(ProductionFx(CanonicalFx.HOLOGRAM_SCAN_SWEEP, .50f, .30f, .30f, 38, 4, .30f)) else emptyList()
    10 -> if (tier >= 2) listOf(ProductionFx(CanonicalFx.CYAN_ENERGY_PULSE, .50f, .42f, .32f, 40, 8, .28f)) else emptyList()
    11 -> if (tier >= 1) listOf(ProductionFx(CanonicalFx.LARGE_PLASMA_FLAME, .50f, .28f, .28f, 34, 0, .26f)) else emptyList()
    12 -> if (tier >= 2) listOf(ProductionFx(CanonicalFx.WARM_ENERGY_PULSE, .50f, .38f, .34f, 36, 10, .28f)) else emptyList()
    13 -> when {
        tier >= 4 -> emptyList() // SingularityLensPulse est déjà joué au-dessus du sprite
        tier >= 2 -> listOf(ProductionFx(CanonicalFx.WARM_ENERGY_PULSE, .50f, .36f, .30f, 38, 4, .30f))
        else -> emptyList()
    }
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
