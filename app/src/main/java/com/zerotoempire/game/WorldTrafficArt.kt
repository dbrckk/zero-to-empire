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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.min
import kotlin.math.sin

private val HEADLIGHT_CONE = Path()
private val HEADLIGHT_WARM = Color(0xFFFFD68A)
private val HEADLIGHT_CORE = Color(0xFFFFF1CE)

/** Semantically reviewed FLUX assets used as physical scenery in the active city stage. */
private val worldTrafficSprites = intArrayOf(
    R.drawable.zte_vehicle_00_final, R.drawable.zte_vehicle_01_final,
    R.drawable.zte_vehicle_02_final, R.drawable.zte_vehicle_03_final,
    R.drawable.zte_vehicle_04_final, R.drawable.zte_vehicle_05_final,
    R.drawable.zte_vehicle_06_final, R.drawable.zte_vehicle_07_final,
    R.drawable.zte_vehicle_08_final, R.drawable.zte_vehicle_09_final,
    R.drawable.zte_vehicle_10_final,
    R.drawable.zte_vehicle_11_final, R.drawable.zte_vehicle_12_final,
    R.drawable.zte_vehicle_13_final, R.drawable.zte_vehicle_14_final,
    R.drawable.zte_vehicle_15_final, R.drawable.zte_vehicle_16_final,
    R.drawable.zte_vehicle_17_final,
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
    val cycleFrames: Int,
)

private data class VehicleActor(val spriteIndex: Int, val placement: TrafficPlacement)
private data class PropActor(val spriteIndex: Int, val x: Float, val y: Float, val width: Float)
private data class EraTraffic(val vehicles: List<VehicleActor>, val props: List<PropActor>)

private fun vehicleActors(specs: List<Pair<Int, Float>>): List<VehicleActor> =
    specs.mapIndexed { i, (sprite, lateral) ->
        val slot = CitySceneLayout.roadSlot(i, specs.size, lateral)
        VehicleActor(
            spriteIndex = sprite,
            placement = TrafficPlacement(
                x = slot.x,
                y = slot.y,
                width = .062f + slot.scale * .028f,
                travelX = (if (lateral < .5f) .014f else -.014f) * (0.82f + (i % 4) * .11f),
                travelY = .009f + (i % 3) * .0024f,
                phaseFrames = (i * 53 + 17) % (168 + (i % 5) * 14),
                cycleFrames = 156 + (i % 5) * 18,
            ),
        )
    }

private fun propsFor(indices: List<Int>): List<PropActor> {
    val spots = listOf(
        Triple(.27f, .355f, .048f),
        Triple(.73f, .355f, .048f),
        Triple(.22f, .500f, .050f),
        Triple(.78f, .500f, .046f),
        Triple(.10f, .84f, .054f),
        Triple(.90f, .84f, .054f),
    )
    return indices.zip(spots).map { (sprite, spot) ->
        PropActor(sprite, spot.first, spot.second, spot.third)
    }
}

private val earlyTraffic = EraTraffic(
    vehicles = vehicleActors(listOf(2 to .28f, 3 to .72f, 6 to .34f, 8 to .66f, 0 to .24f)),
    props = propsFor(listOf(20, 23, 21, 0, 22, 24)),
)

private val midTraffic = EraTraffic(
    vehicles = vehicleActors(listOf(7 to .28f, 9 to .72f, 10 to .34f, 11 to .66f, 13 to .26f, 16 to .74f)),
    props = propsFor(listOf(25, 26, 5, 27, 1, 9)),
)

private val lateTraffic = EraTraffic(
    vehicles = vehicleActors(listOf(12 to .28f, 14 to .72f, 15 to .34f, 17 to .66f, 16 to .26f)),
    props = propsFor(listOf(6, 7, 10, 11, 14, 15)),
)

private fun eraTraffic(eraIndex: Int): EraTraffic = when {
    eraIndex <= 2 -> earlyTraffic
    eraIndex <= 5 -> midTraffic
    else -> lateTraffic
}

@Composable
internal fun ReviewedWorldTraffic(
    worldFrame: Int,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    smoothFrame: State<Float>? = null,
    eraIndex: Int = 0,
    activeDistricts: Int = 4,
) {
    val context = LocalContext.current
    val lowPower = MotionQuality.lowPowerMode(context)
    val traffic = remember(eraIndex) { eraTraffic(eraIndex) }
    val vehicles = remember {
        wave2VehicleSheets.map { SpriteSheets.bitmap(context, it) }
    }
    val props = remember(traffic) {
        traffic.props.map { SpriteSheets.bitmap(context, worldPropSprites[it.spriteIndex]) }
    }

    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val smooth = smoothFrame?.value ?: worldFrame.toFloat()
            val subFrame = (smooth - worldFrame).coerceIn(0f, 1f)
            val vehicleBudget = (2 + activeDistricts.coerceAtLeast(0)).coerceIn(2, traffic.vehicles.size)
            traffic.vehicles.take(vehicleBudget).forEachIndexed { i, actor ->
                val placement = actor.placement
                val sample = trafficSample(
                    placement = placement,
                    worldFrame = worldFrame,
                    subFrame = subFrame,
                    reducedMotion = reducedMotion,
                )
                // Sheets run at ~7.5 fps; each actor gets a phase offset so the avenue never marches in sync.
                val frameRate = if (lowPower) .35f else .7f
                val frame = if (reducedMotion) 1 else ((smooth * frameRate).toInt() + i * 3).mod(WAVE2_SHEET_FRAMES)
                val sheetIndex = i % vehicles.size
                val bob = if (reducedMotion) 0f else sin(smooth * .18f + i) * .0032f
                val depth = ((sample.y - .36f) / .40f).coerceIn(0f, 1f)
                val perspective = .50f + .22f * depth
                val kindScale = when (sheetIndex) {
                    3 -> .68f
                    4 -> .88f
                    else -> 1f
                }
                val widthFraction = (.050f + .026f * depth) * (perspective / .61f) * kindScale
                val edges = CitySceneLayout.roadEdges(sample.y)
                val lanePad = widthFraction * .52f + .012f
                val laneX = sample.x.coerceIn(edges.start + lanePad, edges.endInclusive - lanePad)
                drawVehicleSheet(
                    image = vehicles[sheetIndex],
                    frame = frame,
                    xFraction = laneX,
                    yFraction = sample.y + bob,
                    widthFraction = widthFraction,
                    pivot = .78f,
                    shadow = true,
                    alpha = sample.alpha * .94f,
                    facingLeft = placement.travelX < 0f,
                    reducedMotion = reducedMotion,
                )
                if (!reducedMotion && sample.alpha > .35f) {
                    val widthPx = size.width * widthFraction
                    val cx = size.width * laneX
                    val cy = size.height * (sample.y + bob) - widthPx * .18f
                    val rear = if (placement.travelX < 0f) widthPx * .28f else -widthPx * .28f
                    val glow = .55f + .45f * (0.5f + 0.5f * sin(smooth * .22f + i))
                    drawCircle(
                        color = Color(0xFFFF3B3B).copy(alpha = .78f * sample.alpha * glow),
                        radius = widthPx * .045f,
                        center = Offset(cx + rear, cy + widthPx * .10f),
                    )
                    drawCircle(
                        color = Color(0xFFFF8A6A).copy(alpha = .42f * sample.alpha),
                        radius = widthPx * .028f,
                        center = Offset(cx + rear * .72f, cy + widthPx * .08f),
                    )
                }
            }
        }
        Canvas(Modifier.fillMaxSize()) {
            val smooth = if (reducedMotion) 0f else (smoothFrame?.value ?: worldFrame.toFloat())
            traffic.props.forEachIndexed { i, prop ->
                val sway = if (reducedMotion) 0f else sin(smooth * .035f + i * 1.1f) * .006f
                val bob = if (reducedMotion) 0f else sin(smooth * .05f + i) * .003f
                val half = prop.width * .5f
                drawSprite(
                    image = props[i],
                    xFraction = (prop.x + sway).coerceIn(half + .02f, 1f - half - .02f),
                    yFraction = prop.y + bob,
                    widthFraction = prop.width,
                    pivot = .86f,
                    shadow = true,
                    alpha = .92f,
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
    cycleFrames: Int = 180,
): AmbientTrafficMotion {
    if (reducedMotion || (travelX == 0f && travelY == 0f)) {
        return AmbientTrafficMotion(0f, 0f, .92f)
    }

    val cycleFrames = cycleFrames.coerceAtLeast(90)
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
    cycleFrames: Int = 180,
): AmbientTrafficMotion {
    if (reducedMotion) return ambientTrafficMotion(0, phaseFrames, travelX, travelY, true, cycleFrames)
    val a = ambientTrafficMotion(worldFrame, phaseFrames, travelX, travelY, false, cycleFrames)
    val b = ambientTrafficMotion(worldFrame + 1, phaseFrames, travelX, travelY, false, cycleFrames)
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
        cycleFrames = placement.cycleFrames,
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
    reducedMotion: Boolean,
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
            Color(0xFF1A2430).copy(alpha = .16f * alpha),
            Offset(x + targetWidth * .06f, y + targetHeight * .66f),
            Size(targetWidth * .88f, targetHeight * .20f),
        )
        drawOval(
            Color(0xFF121820).copy(alpha = .24f * alpha),
            Offset(x + targetWidth * .16f, y + targetHeight * .70f),
            Size(targetWidth * .68f, targetHeight * .12f),
        )
        drawOval(
            Color(0xFFFFE1AA).copy(alpha = .08f * alpha),
            Offset(x + targetWidth * .18f, y + targetHeight * .78f),
            Size(targetWidth * .64f, targetHeight * .10f),
        )
    }
    val direction = if (facingLeft) -1f else 1f
    // Soft warm headlight pool on the asphalt, kept as a low oval rather than a stick.
    drawOval(
        HEADLIGHT_WARM.copy(alpha = .16f * alpha),
        Offset(x + targetWidth * .22f + direction * targetWidth * .18f, y + targetHeight * .74f),
        Size(targetWidth * .56f, targetHeight * .12f),
    )
    if (!reducedMotion && alpha > .35f) {
        val noseX = x + targetWidth * (.50f + direction * .34f)
        val noseY = y + targetHeight * .70f
        val reach = targetWidth * .78f
        HEADLIGHT_CONE.reset()
        HEADLIGHT_CONE.moveTo(noseX, noseY - targetHeight * .03f)
        HEADLIGHT_CONE.lineTo(noseX + direction * reach, noseY + targetHeight * .08f)
        HEADLIGHT_CONE.lineTo(noseX + direction * reach * .42f, noseY + targetHeight * .16f)
        HEADLIGHT_CONE.close()
        drawPath(HEADLIGHT_CONE, HEADLIGHT_WARM.copy(alpha = .20f * alpha))
        drawOval(
            HEADLIGHT_CORE.copy(alpha = .14f * alpha),
            Offset(
                noseX + direction * reach * .28f - targetWidth * .16f,
                noseY + targetHeight * .04f,
            ),
            Size(targetWidth * .42f, targetHeight * .10f),
        )
    }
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
            Color(0xFF1A2430).copy(alpha=.16f * alpha),
            Offset(x+targetWidth*.08f,y+targetHeight*.70f),
            Size(targetWidth*.84f,targetHeight*.18f),
        )
        drawOval(
            Color(0xFF121820).copy(alpha=.22f * alpha),
            Offset(x+targetWidth*.16f,y+targetHeight*.74f),
            Size(targetWidth*.68f,targetHeight*.12f),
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
