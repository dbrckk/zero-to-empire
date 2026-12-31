package com.zerotoempire.game

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
    frameDelay: Long = 16L,
    adaptive: Boolean = false,
): CityWorldClock {
    val world = remember { mutableIntStateOf(fixedFrame ?: 0) }
    val smooth = remember { mutableFloatStateOf(fixedFrame?.toFloat() ?: 0f) }
    val elapsedBase = remember { mutableLongStateOf(0L) }
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME || event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                resumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(reducedMotion, fixedFrame, resumed, frameDelay, adaptive) {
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
        if (!resumed) return@LaunchedEffect
        val base = elapsedBase.longValue
        val startedAt = android.os.SystemClock.uptimeMillis()
        var interval = frameDelay
        var late = 0
        var sampled = 0
        try {
            while (true) {
                val elapsed = base + (android.os.SystemClock.uptimeMillis() - startedAt)
                // 10_080 = PPCM des boucles 168/180 frames et des atlas 6/8/10 frames.
                smooth.floatValue = ((elapsed / 100f) % 10_080f)
                val stepped = ((elapsed / 100L) % 10_080L).toInt()
                if (stepped != world.intValue) world.intValue = stepped
                delay(interval)
                if (adaptive) {
                    val delta = base + android.os.SystemClock.uptimeMillis() - startedAt - elapsed
                    if (delta > interval + 10) late++
                    if (++sampled == 120) {
                        if (late >= 18) interval = minOf(50L,interval + 17L)
                        else if (late < 4) interval = maxOf(frameDelay,interval - 17L)
                        sampled = 0
                        late = 0
                    }
                }
            }
        } finally {
            elapsedBase.longValue = base + (android.os.SystemClock.uptimeMillis() - startedAt)
        }
    }
    return remember(world, smooth, reducedMotion) {
        CityWorldClock(world, smooth, reducedMotion)
    }
}
