package com.zerotoempire.game

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.sin

private const val AmbientCols = 4
private const val AmbientRows = 2
private const val AmbientFrames = AmbientCols * AmbientRows
private const val AmbientLoopTicks = 14f // 1,4 s à 10 ticks/s

/**
 * Couche d'ambiance vivante : bateau volant derrière la ville, puis vapeur,
 * drones et panneau holographique devant le trafic. La clock reste lue dans
 * le lambda Canvas et respecte reducedMotion / lowPowerMode.
 */
@Composable
internal fun AmbientLifeLayer(
    eraIndex: Int,
    clock: CityWorldClock?,
    front: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val reduced = MotionQuality.reducedMotion(context)
    val lowPower = MotionQuality.lowPowerMode(context)
    val airship = remember { SpriteSheets.bitmap(context, R.drawable.zte_ambient_airship_final) }
    val drone = remember { SpriteSheets.bitmap(context, R.drawable.zte_ambient_drone_final) }
    val steam = remember { SpriteSheets.bitmap(context, R.drawable.zte_ambient_steam_final) }
    val holo = remember { SpriteSheets.bitmap(context, R.drawable.zte_ambient_holo_final) }

    Canvas(modifier) {
        val baseFrame = if (reduced || clock == null) 0f else clock.smoothFrame.value
        val frame = if (lowPower) baseFrame * .5f else baseFrame
        if (!front) {
            if (eraIndex <= 5) {
                val cycle = (frame * 2.4f / 10_080f + .12f) % 1f
                drawAmbientFrame(
                    sheet = airship,
                    clockFrame = frame,
                    phaseTicks = 0f,
                    nx = .08f + cycle * .84f,
                    ny = .18f + sin(frame * .012f) * .012f,
                    sizeFraction = .30f,
                    alpha = .58f,
                )
            }
        } else {
            if (eraIndex in 2..5) {
                drawAmbientFrame(steam, frame, 0f, .27f, .54f, .20f, .36f)
                if (!lowPower) drawAmbientFrame(steam, frame, 31f, .73f, .46f, .17f, .30f)
            }
            if (eraIndex >= 3) {
                drawAmbientFrame(holo, frame, 0f, .50f, .32f, .19f, .52f)
            }
            if (eraIndex >= 4) {
                drawAmbientFrame(drone, frame, 0f, .18f + .05f * sin(frame * .018f), .24f, .12f, .62f)
                if (!lowPower) {
                    drawAmbientFrame(drone, frame, 47f, .82f - .05f * sin(frame * .020f), .22f, .10f, .52f)
                }
            }
        }
    }
}

private fun DrawScope.drawAmbientFrame(
    sheet: ImageBitmap,
    clockFrame: Float,
    phaseTicks: Float,
    nx: Float,
    ny: Float,
    sizeFraction: Float,
    alpha: Float,
) {
    val frameIndex = ((((clockFrame + phaseTicks) / AmbientLoopTicks) * AmbientFrames).toInt()
        .mod(AmbientFrames))
    val cellW = sheet.width / AmbientCols
    val cellH = sheet.height / AmbientRows
    val side = (size.minDimension * sizeFraction).toInt().coerceAtLeast(1)
    val dst = IntOffset(
        x = (size.width * nx - side * .5f).toInt(),
        y = (size.height * ny - side * .5f).toInt(),
    )
    drawImage(
        image = sheet,
        srcOffset = IntOffset(
            x = (frameIndex % AmbientCols) * cellW,
            y = (frameIndex / AmbientCols) * cellH,
        ),
        srcSize = IntSize(cellW, cellH),
        dstOffset = dst,
        dstSize = IntSize(side, side),
        alpha = alpha.coerceIn(0f, 1f),
        filterQuality = FilterQuality.High,
    )
}
