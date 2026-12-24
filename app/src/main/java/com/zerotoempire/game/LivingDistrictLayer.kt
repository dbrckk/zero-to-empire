package com.zerotoempire.game

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.sin

/**
 * Living sidewalk businesses: authored isometric buildings sit in the avenue
 * itself, breathe with production, vent chimney smoke and shed income motes.
 * Cards remain the purchase UI; this layer is the city the player watches.
 */
private data class DistrictSlot(
    val x: Float,
    val y: Float,
    val sizeFraction: Float,
)

private val DISTRICT_SLOTS = listOf(
    DistrictSlot(.325f, .418f, .168f),
    DistrictSlot(.675f, .418f, .168f),
    DistrictSlot(.312f, .575f, .188f),
    DistrictSlot(.688f, .575f, .188f),
)

@Composable
internal fun LivingDistrictLayer(
    state: GameState?,
    clock: CityWorldClock?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val reduced = MotionQuality.reducedMotion(context)
    val lowPower = MotionQuality.lowPowerMode(context)
    val businesses = state?.businesses.orEmpty()
    val visible = remember(businesses, state?.eraLifetimeCash) {
        if (state == null) emptyList()
        else ContentUnlocks.visibleBusinesses(state).take(DISTRICT_SLOTS.size)
    }
    val rasters = remember(visible.map { it.id to it.level }) {
        visible.map { business ->
            val res = canonicalBusinessRasterRes(business.id, business.level.coerceAtLeast(0))
            business to res?.let { ImageBitmap.imageResource(context.resources, it) }
        }
    }
    if (rasters.isEmpty()) return

    Canvas(modifier) {
        val frame = when {
            reduced || clock == null -> 0f
            else -> clock.smoothFrame.value
        }
        rasters.forEachIndexed { index, (business, bitmap) ->
            if (bitmap == null) return@forEachIndexed
            val slot = DISTRICT_SLOTS[index]
            val owned = business.level > 0
            val producing = owned && (state?.businessIncome(business) ?: 0.0) > 0.0
            drawDistrictBuilding(
                image = bitmap,
                slot = slot,
                frame = frame,
                index = index,
                owned = owned,
                producing = producing,
                reduced = reduced,
                lowPower = lowPower,
                tier = WorldSpriteRegistry.tierForLevel(business.level),
            )
        }
    }
}

private fun DrawScope.drawDistrictBuilding(
    image: ImageBitmap,
    slot: DistrictSlot,
    frame: Float,
    index: Int,
    owned: Boolean,
    producing: Boolean,
    reduced: Boolean,
    lowPower: Boolean,
    tier: Int,
) {
    val phase = index * 1.37f
    val bob = if (reduced) 0f else sin(frame * .048f + phase) * size.height * .0048f
    val breathe = if (reduced) 1f else 1f + .018f * sin(frame * .036f + phase)
    val targetW = size.width * slot.sizeFraction * (1f + tier.coerceAtMost(6) * .018f) * breathe
    val targetH = targetW * (image.height.toFloat() / image.width.toFloat())
    val x = size.width * slot.x - targetW / 2f
    val y = size.height * slot.y - targetH * .92f + bob
    val alpha = if (owned) .96f else .42f

    drawOval(
        color = Color.Black.copy(alpha = if (owned) .34f else .18f),
        topLeft = Offset(x + targetW * .16f, y + targetH * .86f),
        size = Size(targetW * .68f, targetH * .12f),
    )

    if (owned) {
        val glowPulse = if (reduced) .55f else .42f + .22f * (0.5f + 0.5f * sin(frame * .05f + phase))
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFC978).copy(alpha = .28f * glowPulse),
                    Color.Transparent,
                ),
                center = Offset(x + targetW * .5f, y + targetH * .62f),
                radius = targetW * .62f,
            ),
            topLeft = Offset(x - targetW * .08f, y + targetH * .18f),
            size = Size(targetW * 1.16f, targetH * .78f),
        )
    }

    drawImage(
        image = image,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(image.width, image.height),
        dstOffset = IntOffset(x.toInt(), y.toInt()),
        dstSize = IntSize(targetW.toInt().coerceAtLeast(1), targetH.toInt().coerceAtLeast(1)),
        alpha = alpha,
        filterQuality = FilterQuality.High,
    )

    if (!owned || reduced) return

    val chimneyX = x + targetW * (.62f + (index % 2) * .08f)
    val chimneyY = y + targetH * .18f
    val puffCount = if (lowPower) 2 else 4
    repeat(puffCount) { puff ->
        val life = ((frame * (.018f + puff * .003f) + puff * .27f + phase) % 1f)
        val px = chimneyX + sin(frame * .04f + puff + phase) * targetW * .06f
        val py = chimneyY - life * targetH * .42f
        val radius = targetW * (.045f + life * .07f)
        drawCircle(
            color = Color(0xFFD9E4EE).copy(alpha = (1f - life) * (if (producing) .34f else .18f)),
            radius = radius,
            center = Offset(px, py),
        )
    }

    if (producing && !lowPower) {
        repeat(3) { mote ->
            val life = ((frame * .022f + mote * .31f + phase) % 1f)
            val mx = x + targetW * (.38f + mote * .12f) + sin(frame * .05f + mote) * targetW * .04f
            val my = y + targetH * .55f - life * targetH * .48f
            drawCircle(
                color = Color(0xFFFFD36A).copy(alpha = (1f - life) * .78f),
                radius = targetW * (.028f + (1f - life) * .012f),
                center = Offset(mx, my),
            )
            drawCircle(
                color = Color(0xFFFFF1C2).copy(alpha = (1f - life) * .55f),
                radius = targetW * .012f,
                center = Offset(mx - targetW * .008f, my - targetW * .008f),
            )
        }
    }
}
