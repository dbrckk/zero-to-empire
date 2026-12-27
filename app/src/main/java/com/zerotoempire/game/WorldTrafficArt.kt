package com.zerotoempire.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.min

/** Approved fleet silhouettes for the industrial, metropolitan and orbital streets. */
private val industryFleet = intArrayOf(
    R.drawable.zte_vehicle_07_final, R.drawable.zte_vehicle_11_final, R.drawable.zte_vehicle_12_final
)
private val metroFleet = intArrayOf(
    R.drawable.zte_vehicle_09_final, R.drawable.zte_vehicle_13_final, R.drawable.zte_vehicle_16_final
)
private val orbitalFleet = intArrayOf(
    R.drawable.zte_vehicle_14_final, R.drawable.zte_vehicle_15_final, R.drawable.zte_vehicle_17_final,
    R.drawable.zte_vehicle_10_final
)

private val worldPropSprites = intArrayOf(
    R.drawable.zte_prop_02_b_final, R.drawable.zte_prop_04_a_final,
    R.drawable.zte_prop_05_a_final, R.drawable.zte_prop_05_b_final,
    R.drawable.zte_prop_06_a_final, R.drawable.zte_prop_06_b_final,
    R.drawable.zte_prop_07_a_final, R.drawable.zte_prop_07_b_final,
    R.drawable.zte_prop_08_a_final, R.drawable.zte_prop_08_b_final,
    R.drawable.zte_prop_09_a_final, R.drawable.zte_prop_09_b_final,
    R.drawable.zte_prop_10_a_final, R.drawable.zte_prop_10_b_final,
    R.drawable.zte_prop_11_a_final, R.drawable.zte_prop_11_b_final,
    R.drawable.zte_prop_12_a_final, R.drawable.zte_prop_12_b_final,
    R.drawable.zte_prop_13_a_final, R.drawable.zte_prop_13_b_final,
    R.drawable.zte_prop_00_a_final, R.drawable.zte_prop_00_b_final,
    R.drawable.zte_prop_01_a_final, R.drawable.zte_prop_01_b_final,
    R.drawable.zte_prop_02_a_final, R.drawable.zte_prop_03_a_final,
    R.drawable.zte_prop_03_b_final, R.drawable.zte_prop_04_b_final,
)

private data class TrafficPlacement(
    val x: Float,
    val y: Float,
    val width: Float,
    val travelX: Float,
    val travelY: Float,
    val phaseFrames: Int,
)

private data class VehicleActor(val spriteIndex: Int, val placement: TrafficPlacement)
private data class PropActor(val spriteIndex: Int, val x: Float, val y: Float, val width: Float)
private data class EraTraffic(
    val vehicles: List<VehicleActor>,
    val props: List<PropActor>,
    val spriteIds: IntArray,
    val animatedSheet: Boolean = false,
)

private fun vehicleActors(specs: List<Pair<Int, Float>>): List<VehicleActor> =
    specs.mapIndexed { i, (sprite, lateral) ->
        val slot = CitySceneLayout.roadSlot(i, specs.size, lateral)
        VehicleActor(
            spriteIndex = sprite,
            placement = TrafficPlacement(
                x = slot.x,
                y = slot.y,
                width = .075f + slot.scale * .045f,
                travelX = if (lateral < .5f) .045f else -.045f,
                travelY = .020f,
                phaseFrames = (i * 47 + 11) % 180,
            ),
        )
    }

private fun propsFor(indices: List<Int>): List<PropActor> {
    val spots = listOf(
        Triple(.42f, .335f, .060f),
        Triple(.58f, .335f, .060f),
        Triple(.30f, .468f, .060f),
        Triple(.70f, .468f, .060f),
        Triple(.09f, .87f, .066f),
        Triple(.91f, .87f, .066f),
    )
    return indices.zip(spots).map { (sprite, spot) ->
        PropActor(sprite, spot.first, spot.second, spot.third)
    }
}

private val earlyTraffic = EraTraffic(
    // Scooter → van → taxi → truck → bus. Sprite indices are into the Wave 2 sheet roster.
    vehicles = vehicleActors(listOf(3 to .34f, 0 to .66f, 1 to .28f, 2 to .72f, 4 to .24f)),
    props = propsFor(listOf(20, 23, 21, 0, 22, 24)),
    spriteIds = wave2VehicleSheets,
    animatedSheet = true,
)

private val industrialTraffic = EraTraffic(
    vehicles = vehicleActors(listOf(0 to .28f, 1 to .72f, 2 to .34f, 0 to .66f, 2 to .26f)),
    props = propsFor(listOf(25, 26, 5, 27, 1, 9)),
    spriteIds = industryFleet,
)

private val metroTraffic = EraTraffic(
    vehicles = vehicleActors(listOf(2 to .34f, 0 to .66f, 1 to .26f, 2 to .74f, 0 to .42f)),
    props = propsFor(listOf(25, 26, 5, 27, 1, 9)),
    spriteIds = metroFleet,
)

private val orbitalTraffic = EraTraffic(
    vehicles = vehicleActors(listOf(0 to .28f, 1 to .72f, 2 to .34f, 3 to .66f, 0 to .26f)),
    props = propsFor(listOf(6, 7, 10, 11, 14, 15)),
    spriteIds = orbitalFleet,
)

private fun eraTraffic(eraIndex: Int): EraTraffic = when (districtArchitecture(eraIndex)) {
    DistrictArchitecture.STREET -> earlyTraffic
    DistrictArchitecture.INDUSTRIAL -> industrialTraffic
    DistrictArchitecture.TOWER -> metroTraffic
    DistrictArchitecture.ORBITAL -> orbitalTraffic
}

@Composable
internal fun ReviewedWorldTraffic(
    worldFrame: Int,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    smoothFrame: State<Float>? = null,
    eraIndex: Int = 0,
    actorBudget: Int = 5,
    liveFrame: State<Int>? = null,
) {
    val context = LocalContext.current
    val lowPower = MotionQuality.lowPowerMode(context)
    val traffic = remember(eraIndex) { eraTraffic(eraIndex) }
    val visibleCount = actorBudget.coerceIn(0, traffic.vehicles.size)
        .coerceAtMost(if (lowPower || reducedMotion) 2 else traffic.vehicles.size)
    val actors = remember(traffic, visibleCount) { traffic.vehicles.take(visibleCount) }
    val vehicles = remember(context.resources, traffic, actors) {
        actors.map { it.spriteIndex }.distinct().associateWith { index ->
            ImageBitmap.imageResource(context.resources, traffic.spriteIds[index])
        }
    }
    val props = remember(context.resources, traffic) {
        traffic.props.map { ImageBitmap.imageResource(context.resources, worldPropSprites[it.spriteIndex]) }
    }

    Box(modifier) {
        if (actors.isNotEmpty()) Canvas(Modifier.fillMaxSize()) {
            val frame = if (reducedMotion) worldFrame else liveFrame?.value ?: worldFrame
            val smooth = if (reducedMotion) frame.toFloat() else smoothFrame?.value ?: frame.toFloat()
            val subFrame = (smooth - frame).coerceIn(0f, 1f)
            actors.forEachIndexed { i, actor ->
                val placement = actor.placement
                val sample = trafficSample(placement, frame, subFrame, reducedMotion)
                val image = vehicles.getValue(actor.spriteIndex)
                val facingLeft = placement.travelX < 0f
                if (traffic.animatedSheet) {
                    val frameRate = if (lowPower) .35f else .7f
                    val frame = if (reducedMotion) 1 else ((smooth * frameRate).toInt() + i * 3).mod(WAVE2_SHEET_FRAMES)
                    drawVehicleSheet(image, frame, sample.x, sample.y,
                        placement.width * if (actor.spriteIndex == 4) 1.34f else 1.08f,
                        pivot = .70f, shadow = true, alpha = sample.alpha * .94f, facingLeft = facingLeft)
                } else {
                    drawSprite(image, sample.x, sample.y, placement.width * 1.11f,
                        pivot = .76f, shadow = true, alpha = sample.alpha * .93f, facingLeft = facingLeft)
                }
            }
        }
        // Static props live in a separate Canvas so 60fps vehicle frames never redraw them.
        Canvas(Modifier.fillMaxSize()) {
            traffic.props.forEachIndexed { i, prop ->
                drawSprite(
                    image = props[i],
                    xFraction = prop.x,
                    yFraction = prop.y,
                    widthFraction = prop.width,
                    pivot = .78f,
                    shadow = false,
                    alpha = .82f,
                    facingLeft = false,
                )
            }
        }
    }
}

internal data class AmbientTrafficMotion(
    val deltaX: Float,
    val deltaY: Float,
    val alpha: Float,
)

internal fun ambientTrafficMotion(
    worldFrame: Int,
    phaseFrames: Int,
    travelX: Float,
    travelY: Float,
    reducedMotion: Boolean,
): AmbientTrafficMotion {
    if (reducedMotion || (travelX == 0f && travelY == 0f)) {
        return AmbientTrafficMotion(0f, 0f, .92f)
    }

    val cycleFrames = 180
    val normalizedFrame = Math.floorMod(worldFrame + phaseFrames, cycleFrames)
    val cycle = normalizedFrame.toFloat() / cycleFrames
    val centered = cycle - .5f
    val edgeFade = (min(cycle, 1f - cycle) * 10f).coerceIn(.25f, 1f)

    return AmbientTrafficMotion(
        deltaX = travelX * centered,
        deltaY = travelY * centered,
        alpha = .48f + edgeFade * .50f,
    )
}

internal fun smoothAmbientTrafficMotion(
    worldFrame: Int,
    subFrame: Float,
    phaseFrames: Int,
    travelX: Float,
    travelY: Float,
    reducedMotion: Boolean,
): AmbientTrafficMotion {
    if (reducedMotion) return ambientTrafficMotion(0, phaseFrames, travelX, travelY, true)
    val a = ambientTrafficMotion(worldFrame, phaseFrames, travelX, travelY, false)
    val b = ambientTrafficMotion(worldFrame + 1, phaseFrames, travelX, travelY, false)
    return AmbientTrafficMotion(
        deltaX = a.deltaX + (b.deltaX - a.deltaX) * subFrame,
        deltaY = a.deltaY + (b.deltaY - a.deltaY) * subFrame,
        alpha = a.alpha + (b.alpha - a.alpha) * subFrame,
    )
}

private data class TrafficSample(
    val x: Float,
    val y: Float,
    val alpha: Float,
)

private fun trafficSample(
    placement: TrafficPlacement,
    worldFrame: Int,
    subFrame: Float,
    reducedMotion: Boolean,
): TrafficSample {
    val motion = smoothAmbientTrafficMotion(
        worldFrame = worldFrame,
        subFrame = subFrame,
        phaseFrames = placement.phaseFrames,
        travelX = placement.travelX,
        travelY = placement.travelY,
        reducedMotion = reducedMotion,
    )
    return TrafficSample(
        x = placement.x + motion.deltaX,
        y = placement.y + motion.deltaY,
        alpha = motion.alpha,
    )
}

private fun DrawScope.drawVehicleSheet(
    image: ImageBitmap,
    frame: Int,
    xFraction: Float,
    yFraction: Float,
    widthFraction: Float,
    pivot: Float,
    shadow: Boolean,
    alpha: Float,
    facingLeft: Boolean,
) {
    val cellW = image.width / WAVE2_SHEET_COLUMNS
    val cellH = image.height / WAVE2_SHEET_ROWS
    if (cellW <= 0 || cellH <= 0) return
    val targetWidth = (size.width * widthFraction).toInt().coerceAtLeast(1)
    val targetHeight = targetWidth
    val x = (size.width * xFraction - targetWidth / 2f).toInt()
    val y = (size.height * yFraction - targetHeight * pivot).toInt()
    if (shadow) {
        drawOval(
            Color.Black.copy(alpha = .30f * alpha),
            Offset(x + targetWidth * .12f, y + targetHeight * .68f),
            Size(targetWidth * .76f, targetHeight * .16f),
        )
    }
    val direction = if (facingLeft) -1f else 1f
    // Warm headlight pool painted on the asphalt ahead of the vehicle.
    drawOval(
        Color(0xFFFFD68A).copy(alpha = .16f * alpha),
        Offset(x + targetWidth * .5f + direction * targetWidth * .36f, y + targetHeight * .70f),
        Size(targetWidth * .56f, targetHeight * .14f),
    )
    val safeFrame = frame.mod(WAVE2_SHEET_FRAMES)
    val srcOffset = IntOffset((safeFrame % WAVE2_SHEET_COLUMNS) * cellW, (safeFrame / WAVE2_SHEET_COLUMNS) * cellH)
    if (facingLeft) {
        val center = Offset(x + targetWidth / 2f, y + targetHeight / 2f)
        scale(scaleX = -1f, scaleY = 1f, pivot = center) {
            drawImage(
                image = image,
                srcOffset = srcOffset,
                srcSize = IntSize(cellW, cellH),
                dstOffset = IntOffset(x, y),
                dstSize = IntSize(targetWidth, targetHeight),
                alpha = alpha,
                filterQuality = FilterQuality.Medium,
            )
        }
    } else {
        drawImage(
            image = image,
            srcOffset = srcOffset,
            srcSize = IntSize(cellW, cellH),
            dstOffset = IntOffset(x, y),
            dstSize = IntSize(targetWidth, targetHeight),
            alpha = alpha,
            filterQuality = FilterQuality.Medium,
        )
    }
}

private fun DrawScope.drawSprite(
    image: ImageBitmap,
    xFraction: Float,
    yFraction: Float,
    widthFraction: Float,
    pivot: Float,
    shadow: Boolean,
    alpha: Float,
    facingLeft: Boolean,
) {
    val targetWidth=(size.width*widthFraction).toInt().coerceAtLeast(1)
    val targetHeight=(targetWidth*(image.height.toFloat()/image.width.toFloat())).toInt().coerceAtLeast(1)
    val x=(size.width*xFraction-targetWidth/2f).toInt()
    val y=(size.height*yFraction-targetHeight*pivot).toInt()
    if(shadow) {
        drawOval(
            Color.Black.copy(alpha=.28f * alpha),
            Offset(x+targetWidth*.12f,y+targetHeight*.73f),
            Size(targetWidth*.76f,targetHeight*.14f),
        )
    }
    if (facingLeft) {
        val center = Offset(x + targetWidth / 2f, y + targetHeight / 2f)
        scale(scaleX = -1f, scaleY = 1f, pivot = center) {
            drawImage(
                image=image,
                srcOffset=IntOffset.Zero,
                srcSize=IntSize(image.width,image.height),
                dstOffset=IntOffset(x,y),
                dstSize=IntSize(targetWidth,targetHeight),
                alpha=alpha,
            )
        }
    } else {
        drawImage(
            image=image,
            srcOffset=IntOffset.Zero,
            srcSize=IntSize(image.width,image.height),
            dstOffset=IntOffset(x,y),
            dstSize=IntSize(targetWidth,targetHeight),
            alpha=alpha,
        )
    }
}
