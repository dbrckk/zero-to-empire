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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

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
    stageVisible: Boolean = true,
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
    LaunchedEffect(reducedMotion, fixedFrame, resumed, stageVisible) {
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
        if (!resumed || !stageVisible) return@LaunchedEffect
        val base = elapsedBase.longValue
        val startedAt = withFrameNanos { it }
        var lastElapsed = base
        var lastTick = -1L
        try {
            while (true) {
                val frameTime = withFrameNanos { it }
                lastElapsed = base + (frameTime - startedAt).coerceAtLeast(0L)
                // Clock to the real display. On fast panels don't invalidate
                // these decorative layers more than 60 times a second.
                val tick = lastElapsed / 16_666_666L
                if (tick != lastTick) {
                    lastTick = tick
                    val loopNanos = lastElapsed % 1_008_000_000_000L
                    smooth.floatValue = loopNanos / 100_000_000f
                    val stepped = (loopNanos / 100_000_000L).toInt()
                    if (stepped != world.intValue) world.intValue = stepped
                }
            }
        } finally {
            // Modal/offscreen/background time never advances a decorative actor.
            elapsedBase.longValue = lastElapsed
        }
    }
    return remember(world, smooth, reducedMotion) {
        CityWorldClock(world, smooth, reducedMotion)
    }
}
