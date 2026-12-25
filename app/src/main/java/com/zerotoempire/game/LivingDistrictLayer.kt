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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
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

private val DISTRICT_INCOME_PAINT = android.graphics.Paint().apply {
    isFakeBoldText = true
    textAlign = android.graphics.Paint.Align.CENTER
}

private val DISTRICT_APRON = Color(0xFF243140)
private val DISTRICT_DOOR = Color(0xFFFFC978)
private val DISTRICT_SHADOW = Color(0xFF1A2430)
private val DISTRICT_SHADOW_DEEP = Color(0xFF121820)
private val DISTRICT_WINDOW = Color(0xFFFFE1AA)
private val DISTRICT_SMOKE_SOFT = Color(0xFFD5E2EC)
private val DISTRICT_SMOKE = Color(0xFFE7F0F6)
private val DISTRICT_SMOKE_CORE = Color(0xFFF4F8FB)
private val DISTRICT_GLINT = Color(0xFFFFE08A)
private val DISTRICT_GLINT_CORE = Color(0xFFFFF6D2)
private val DISTRICT_COIN = Color(0xFFFFD36A)
private val DISTRICT_COIN_CORE = Color(0xFFFFF1C2)
private val DISTRICT_BEACON = Color(0xFFFF6A4A)
private val DISTRICT_BEACON_CORE = Color(0xFFFFE1C8)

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
    val rasterIds = visible.map { business ->
        canonicalBusinessRasterRes(business.id, business.level.coerceAtLeast(0))
    }
    val bitmaps = remember(rasterIds) {
        rasterIds.map { res -> res?.let { SpriteSheets.bitmap(context, it) } }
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
    if (visible.isEmpty()) return

    Canvas(modifier) {
        val frame = when {
            reduced || clock == null -> 0f
            else -> clock.smoothFrame.value
        }
        visible.forEachIndexed { index, business ->
            val bitmap = bitmaps.getOrNull(index)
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
                businessId = business.id,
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
    businessId: Int,
) {
    val phase = index * 1.37f
    val vigor = (level.coerceIn(0, 50) / 50f)
    val tempo = 1f + vigor * .55f + (if (managed) .18f else 0f) + (if (boosted) .22f else 0f)
    val bob = if (reduced) 0f else sin(frame * .048f * tempo + phase) * size.height * (.0042f + vigor * .0018f)
    val breathe = if (reduced) 1f else 1f + (.014f + vigor * .010f) * sin(frame * .036f * tempo + phase)
    val pop = if (!reduced && popping) 1f + .045f * (0.5f + 0.5f * sin(frame * .22f + phase)) else 1f
    val targetW = size.width * slot.sizeFraction * (1f + tier.coerceAtMost(6) * .022f) * breathe * pop
    val targetH = targetW * (image.height.toFloat() / image.width.toFloat())
    val half = targetW / 2f
    val x = (size.width * slot.x - half).coerceIn(2f, (size.width - targetW - 2f).coerceAtLeast(2f))
    val y = size.height * slot.y - targetH * .92f + bob
    val alpha = if (owned) .96f else .42f

    drawRoundRect(
        color = DISTRICT_APRON.copy(alpha = if (owned) .42f else .22f),
        topLeft = Offset(x + targetW * .08f, y + targetH * .78f),
        size = Size(targetW * .84f, targetH * .18f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(targetW * .08f, targetH * .04f),
    )
    if (owned) {
        drawOval(
            color = DISTRICT_DOOR.copy(alpha = .16f),
            topLeft = Offset(x + targetW * .28f, y + targetH * .70f),
            size = Size(targetW * .44f, targetH * .16f),
        )
    }
    drawOval(
        color = DISTRICT_SHADOW.copy(alpha = if (owned) .10f else .06f),
        topLeft = Offset(x + targetW * .06f, y + targetH * .84f),
        size = Size(targetW * .88f, targetH * .16f),
    )
    drawOval(
        color = DISTRICT_SHADOW_DEEP.copy(alpha = if (owned) .16f else .09f),
        topLeft = Offset(x + targetW * .18f, y + targetH * .88f),
        size = Size(targetW * .64f, targetH * .10f),
    )

    if (owned) {
        val glowPulse = if (reduced) .55f else .42f + .22f * (0.5f + 0.5f * sin(frame * .05f + phase))
        drawOval(
            color = DISTRICT_DOOR.copy(alpha = .10f * glowPulse),
            topLeft = Offset(x - targetW * .08f, y + targetH * .18f),
            size = Size(targetW * 1.16f, targetH * .78f),
        )
        drawOval(
            color = DISTRICT_WINDOW.copy(alpha = .16f * glowPulse),
            topLeft = Offset(x + targetW * .12f, y + targetH * .32f),
            size = Size(targetW * .76f, targetH * .48f),
        )
        if (producing && !reduced) {
            val ring = .55f + .45f * (0.5f + 0.5f * sin(frame * .08f + phase))
            drawOval(
                color = DISTRICT_WINDOW.copy(alpha = .16f * ring),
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

    if (owned && tier >= 1) {
        val signPulse = if (reduced) .62f else .48f + .28f * (0.5f + 0.5f * sin(frame * .045f + phase))
        val signAlpha = (.18f + tier.coerceAtMost(6) * .05f) * signPulse
        drawRoundRect(
            color = DISTRICT_DOOR.copy(alpha = signAlpha),
            topLeft = Offset(x + targetW * .22f, y + targetH * .58f),
            size = Size(targetW * .56f, targetH * .055f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(targetW * .03f, targetH * .02f),
        )
    }
    if (owned && tier >= 2) {
        val beacon = if (reduced) .55f else .28f + .72f * (0.5f + 0.5f * sin(frame * .09f + phase))
        val bx = x + targetW * .50f
        val by = y + targetH * .08f
        drawCircle(
            color = DISTRICT_BEACON.copy(alpha = .22f * beacon),
            radius = targetW * .07f,
            center = Offset(bx, by),
        )
        drawCircle(
            color = DISTRICT_BEACON_CORE.copy(alpha = .85f * beacon),
            radius = targetW * .022f,
            center = Offset(bx, by),
        )
    }

    if (!owned || reduced) return

    val industrial = businessId == 2 || businessId == 3
    val chimneyX = x + targetW * (.62f + (index % 2) * .08f)
    val chimneyY = y + targetH * .18f
    val puffCount = when {
        lowPower -> if (industrial) 4 else 3
        else -> 4 + (vigor * 3f).toInt() + (if (managed) 1 else 0) + (if (boosted) 1 else 0) + (if (industrial) 3 else 0)
    }
    repeat(puffCount) { puff ->
        val life = ((frame * ((.012f + puff * .0021f) * tempo) + puff * .15f + phase) % 1f)
        val curl = sin(life * 6.4f + puff * .9f + phase) * targetW * (.06f + life * .11f)
        val drift = sin(frame * .031f + puff * .8f + phase) * targetW * (.04f + life * .07f)
        val px = chimneyX + drift + curl
        val py = chimneyY - life * targetH * (if (industrial) .62f else .50f)
        val radiusX = targetW * ((if (industrial) .046f else .036f) + life * .10f)
        val radiusY = targetH * ((if (industrial) .034f else .026f) + life * .08f)
        val fade = (1f - life) * (if (producing) .28f else .14f) * (if (industrial) 1.18f else 1f)
        drawOval(
            color = DISTRICT_SMOKE_SOFT.copy(alpha = fade * .32f),
            topLeft = Offset(px - radiusX * 1.45f, py - radiusY * 1.15f),
            size = Size(radiusX * 2.9f, radiusY * 2.3f),
        )
        drawOval(
            color = DISTRICT_SMOKE.copy(alpha = fade),
            topLeft = Offset(px - radiusX, py - radiusY),
            size = Size(radiusX * 2f, radiusY * 2f),
        )
        drawOval(
            color = DISTRICT_SMOKE_CORE.copy(alpha = fade * .55f),
            topLeft = Offset(px - radiusX * .55f + curl * .2f, py - radiusY * 1.35f),
            size = Size(radiusX * 1.1f, radiusY * 1.5f),
        )
    }
    if (producing && !lowPower) {
        val glintLife = ((frame * (.020f * tempo) + phase) % 1f)
        if (glintLife < .28f) {
            val flash = 1f - glintLife / .28f
            drawCircle(
                color = DISTRICT_GLINT.copy(alpha = .55f * flash),
                radius = targetW * (.05f + .03f * flash),
                center = Offset(x + targetW * .50f, y + targetH * .38f),
            )
            drawCircle(
                color = DISTRICT_GLINT_CORE.copy(alpha = .72f * flash),
                radius = targetW * .018f,
                center = Offset(x + targetW * .50f, y + targetH * .38f),
            )
        }
    }

    if (producing && !lowPower) {
        val moteCount = 3 + (vigor * 3f).toInt() + (if (boosted) 2 else 0) + (if (managed) 1 else 0)
        repeat(moteCount) { mote ->
            val life = ((frame * (.018f * tempo) + mote * .19f + phase) % 1f)
            val startX = x + targetW * (.42f + mote * .08f)
            val startY = y + targetH * .52f
            val endX = size.width * .18f
            val endY = size.height * .06f
            val mx = startX + (endX - startX) * life + sin(life * 6f + mote) * targetW * .06f
            val my = startY + (endY - startY) * life - sin(life * 3.14f) * targetH * .18f
            drawCircle(
                color = DISTRICT_COIN.copy(alpha = (1f - life) * .82f),
                radius = targetW * (.026f + (1f - life) * .012f),
                center = Offset(mx, my),
            )
            drawCircle(
                color = DISTRICT_COIN_CORE.copy(alpha = (1f - life) * .55f),
                radius = targetW * .011f,
                center = Offset(mx - targetW * .007f, my - targetW * .007f),
            )
            val trail = (life - .08f).coerceAtLeast(0f)
            val tx = startX + (endX - startX) * trail + sin(trail * 6f + mote) * targetW * .06f
            val ty = startY + (endY - startY) * trail - sin(trail * 3.14f) * targetH * .18f
            drawCircle(
                color = DISTRICT_GLINT.copy(alpha = (1f - life) * .38f),
                radius = targetW * .010f,
                center = Offset(tx, ty),
            )
            drawCircle(
                color = DISTRICT_COIN_CORE.copy(alpha = (1f - life) * .22f),
                radius = targetW * .006f,
                center = Offset(tx - targetW * .012f, ty + targetH * .010f),
            )
        }
        if (!lowPower) {
            val popLife = ((frame * .012f * tempo + phase) % 1f)
            if (popLife < .72f) {
                val rise = popLife / .72f
                DISTRICT_INCOME_PAINT.color = android.graphics.Color.argb(((1f - rise) * 220).toInt(), 255, 214, 106)
                DISTRICT_INCOME_PAINT.textSize = targetW * .16f
                drawContext.canvas.nativeCanvas.drawText(
                    "+$",
                    x + targetW * .50f,
                    y + targetH * (.42f - rise * .22f),
                    DISTRICT_INCOME_PAINT,
                )
            }
        }
    }

    if (owned && !reduced) {
        val glimmer = .28f + .36f * (0.5f + 0.5f * sin(frame * .07f + phase))
        repeat(3) { window ->
            drawCircle(
                color = DISTRICT_WINDOW.copy(alpha = .22f * glimmer),
                radius = targetW * .028f,
                center = Offset(
                    x + targetW * (.34f + window * .16f),
                    y + targetH * (.46f + (window % 2) * .08f),
                ),
            )
        }
    }
}
