package com.zerotoempire.game

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt

internal fun eraSceneAccent(eraIndex: Int): Color = eraAtmosphere(eraIndex).accent

private val roads = intArrayOf(R.drawable.district_road_0, R.drawable.district_road_1,
    R.drawable.district_road_2, R.drawable.district_road_3)
private val vehicles = intArrayOf(R.drawable.district_van_0, R.drawable.district_van_1, R.drawable.district_van_2)
private val sites = intArrayOf(R.drawable.district_site_0, R.drawable.district_site_1, R.drawable.district_site_2)
private val people = intArrayOf(R.drawable.district_people_0, R.drawable.district_people_1, R.drawable.district_people_2)

private fun streetEpoch(era: Int) = when (era) {
    0, 1 -> 0
    2 -> 1
    else -> 2
}

@Composable
internal fun CityGroundLayer(eraIndex: Int, modifier: Modifier = Modifier) {
    val reduced = LocalCityClock.current?.reducedMotion == true
    val road = if (eraIndex >= 7) 3 else streetEpoch(eraIndex)
    Box(modifier, contentAlignment = Alignment.BottomCenter) {
        Crossfade(road, Modifier.fillMaxWidth().fillMaxHeight(.73f)
            .drawWithCache {
                val dusk = Brush.verticalGradient(listOf(Color(0xBD071322),Color.Transparent,Color(0x65071120)))
                onDrawWithContent {
                    drawContent()
                    drawRect(dusk)
                }
            }, tween(if (reduced) 0 else 950), label = "avenue") {
            Image(painterResource(roads[it]), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        }
    }
}

@Composable
internal fun StreetDetail(era: Int, vacant: Boolean, modifier: Modifier) {
    val sprites = if (vacant) sites else people
    Image(painterResource(sprites[streetEpoch(era)]), null, modifier)
}

/** A purchase sends a delivery down the boulevard. Offscreen tabs never replay old purchases. */
@Composable
internal fun DistrictDelivery(era: Int, serial: Long, modifier: Modifier) {
    val initial = remember { serial }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(serial) {
        if (serial != initial) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(1450, easing = LinearEasing))
        }
    }
    val sprite = ImageBitmap.imageResource(vehicles[streetEpoch(era)])
    Canvas(modifier) {
        val t = progress.value
        if (t >= 1f) return@Canvas
        val y = size.height * (.31f + .38f * t)
        val x = size.width * (.48f + .055f * t)
        val side = (size.minDimension * (.075f + .105f * t)).roundToInt().coerceAtLeast(1)
        val alpha = minOf(1f, t * 9, (1 - t) * 7)
        drawImage(sprite, dstOffset = IntOffset(x.roundToInt() - side / 2, y.roundToInt() - side / 2),
            dstSize = IntSize(side, side), alpha = alpha)
    }
}
