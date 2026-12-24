package com.zerotoempire.game

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import kotlinx.coroutines.delay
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
    DistrictSlot(.372f, .418f, .128f),
    DistrictSlot(.628f, .418f, .128f),
    DistrictSlot(.348f, .568f, .140f),
    DistrictSlot(.652f, .568f, .140f),
)

@Composable
internal fun LivingDistrictLayer(
    state: GameState?,
    clock: CityWorldClock?,
    mood: CityMood = CityMood.CALM,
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
    var lastLevels by remember { mutableStateOf(visible.associate { it.id to it.level }) }
    var popIds by remember { mutableStateOf(emptySet<Int>()) }
    LaunchedEffect(visible.map { it.id to it.level }, mood) {
        val next = visible.associate { it.id to it.level }
        val upgraded = next.filter { (id, level) -> level > (lastLevels[id] ?: 0) }.keys
        lastLevels = next
        if (upgraded.isNotEmpty() || mood != CityMood.CALM) {
            popIds = upgraded.ifEmpty { next.filter { it.value > 0 }.keys }
            delay(if (mood == CityMood.PRESTIGE) 1600L else 900L)
            popIds = emptySet()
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
            val managed = business.id in (state?.hiredManagerIds ?: emptySet())
            val boosted = (state?.boostMultiplier ?: 1.0) > 1.01 || (state?.eventMultiplier ?: 1.0) > 1.01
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
                popping = business.id in popIds || mood != CityMood.CALM && owned,
                level = business.level,
                managed = managed,
                boosted = boosted,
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
    popping: Boolean,
    level: Int,
    managed: Boolean,
    boosted: Boolean,
) {
    val phase = index * 1.37f
    val vigor = (level.coerceIn(0, 50) / 50f)
    val tempo = 1f + vigor * .55f + (if (managed) .18f else 0f) + (if (boosted) .22f else 0f)
    val bob = if (reduced) 0f else sin(frame * .048f * tempo + phase) * size.height * (.0042f + vigor * .0018f)
    val breathe = if (reduced) 1f else 1f + (.014f + vigor * .010f) * sin(frame * .036f * tempo + phase)
    val pop = if (!reduced && popping) 1f + .045f * (0.5f + 0.5f * sin(frame * .22f + phase)) else 1f
    val targetW = size.width * slot.sizeFraction * (1f + tier.coerceAtMost(6) * .022f) * breathe * pop
    val targetH = targetW * (image.height.toFloat() / image.width.toFloat())
    val x = size.width * slot.x - targetW / 2f
    val y = size.height * slot.y - targetH * .92f + bob
    val alpha = if (owned) .96f else .42f

    drawOval(
        color = Color(0xFF1A2430).copy(alpha = if (owned) .10f else .06f),
        topLeft = Offset(x + targetW * .06f, y + targetH * .84f),
        size = Size(targetW * .88f, targetH * .16f),
    )
    drawOval(
        color = Color(0xFF121820).copy(alpha = if (owned) .16f else .09f),
        topLeft = Offset(x + targetW * .18f, y + targetH * .88f),
        size = Size(targetW * .64f, targetH * .10f),
    )

    if (owned) {
        val glowPulse = if (reduced) .55f else .42f + .22f * (0.5f + 0.5f * sin(frame * .05f + phase))
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFC978).copy(alpha = .30f * glowPulse),
                    Color.Transparent,
                ),
                center = Offset(x + targetW * .5f, y + targetH * .62f),
                radius = targetW * .62f,
            ),
            topLeft = Offset(x - targetW * .08f, y + targetH * .18f),
            size = Size(targetW * 1.16f, targetH * .78f),
        )
        if (producing && !reduced) {
            val ring = .55f + .45f * (0.5f + 0.5f * sin(frame * .08f + phase))
            drawOval(
                color = Color(0xFFFFE1AA).copy(alpha = .16f * ring),
                topLeft = Offset(x + targetW * .12f, y + targetH * .78f),
                size = Size(targetW * .76f, targetH * .14f),
            )
        }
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
    val puffCount = when {
        lowPower -> 3
        else -> 4 + (vigor * 3f).toInt() + if (managed) 1 else 0 + if (boosted) 1 else 0
    }
    repeat(puffCount) { puff ->
        val life = ((frame * ((.014f + puff * .0024f) * tempo) + puff * .17f + phase) % 1f)
        val drift = sin(frame * .035f + puff * .8f + phase) * targetW * (.05f + life * .08f)
        val px = chimneyX + drift
        val py = chimneyY - life * targetH * .50f
        val radiusX = targetW * (.038f + life * .09f)
        val radiusY = targetH * (.028f + life * .07f)
        val fade = (1f - life) * (if (producing) .26f else .14f)
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFE7F0F6).copy(alpha = fade),
                    Color(0xFFD5E2EC).copy(alpha = fade * .35f),
                    Color.Transparent,
                ),
                center = Offset(px, py),
                radius = radiusX * 1.4f,
            ),
            topLeft = Offset(px - radiusX, py - radiusY),
            size = Size(radiusX * 2f, radiusY * 2f),
        )
    }

    if (producing && !lowPower) {
        val moteCount = 3 + (vigor * 3f).toInt() + if (boosted) 2 else 0 + if (managed) 1 else 0
        repeat(moteCount) { mote ->
            val life = ((frame * (.018f * tempo) + mote * .19f + phase) % 1f)
            val startX = x + targetW * (.42f + mote * .08f)
            val startY = y + targetH * .52f
            val endX = size.width * .18f
            val endY = size.height * .06f
            val mx = startX + (endX - startX) * life + sin(life * 6f + mote) * targetW * .06f
            val my = startY + (endY - startY) * life - sin(life * 3.14f) * targetH * .18f
            drawCircle(
                color = Color(0xFFFFD36A).copy(alpha = (1f - life) * .82f),
                radius = targetW * (.026f + (1f - life) * .012f),
                center = Offset(mx, my),
            )
            drawCircle(
                color = Color(0xFFFFF1C2).copy(alpha = (1f - life) * .55f),
                radius = targetW * .011f,
                center = Offset(mx - targetW * .007f, my - targetW * .007f),
            )
        }
    }
}
