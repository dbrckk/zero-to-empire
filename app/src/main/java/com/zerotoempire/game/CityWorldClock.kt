package com.zerotoempire.game

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay

/** Horloge unique de la ville. `smoothFrame` ne doit être lu que dans un lambda de dessin/graphicsLayer. */
@Stable
internal class CityWorldClock(
    val worldFrame: State<Int>,
    val smoothFrame: State<Float>,
    val reducedMotion: Boolean,
)

internal val LocalCityClock = compositionLocalOf<CityWorldClock?> { null }

@Composable
internal fun rememberCityWorldClock(
    reducedMotion: Boolean,
    fixedFrame: Int? = null,
): CityWorldClock {
    val world = remember { mutableIntStateOf(fixedFrame ?: 0) }
    val smooth = remember { mutableFloatStateOf(fixedFrame?.toFloat() ?: 0f) }
    LaunchedEffect(reducedMotion, fixedFrame) {
        if (fixedFrame != null) {
            world.intValue = fixedFrame
            smooth.floatValue = fixedFrame.toFloat()
            return@LaunchedEffect
        }
        if (reducedMotion) {
            world.intValue = 0
            smooth.floatValue = 0f
            return@LaunchedEffect
        }
        val startedAt = android.os.SystemClock.uptimeMillis()
        while (true) {
            val elapsed = android.os.SystemClock.uptimeMillis() - startedAt
            // 10_080 = PPCM des boucles 168/180 frames et des atlas 6/8/10 frames.
            smooth.floatValue = ((elapsed / 100f) % 10_080f)
            val stepped = ((elapsed / 100L) % 10_080L).toInt()
            if (stepped != world.intValue) world.intValue = stepped
            delay(16L)
        }
    }
    return remember(world, smooth) {
        CityWorldClock(world, smooth, reducedMotion)
    }
}
