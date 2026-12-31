package com.zerotoempire.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import kotlin.math.min

private const val CINEMATIC_TRANSITION_END = .985f

internal fun cinematicTransitionDurationMillis(compactScreen: Boolean): Int =
    if (compactScreen) 472 else 552

internal fun shouldRenderCinematicTransition(reducedMotion: Boolean, phase: Float): Boolean =
    !reducedMotion && phase < CINEMATIC_TRANSITION_END

/**
 * Lightweight full-screen punctuation for major era changes.
 * It owns no gameplay state, consumes no input, and is completely disabled
 * when reduced-motion / battery-saver policy is active.
 */
@Composable
fun CinematicRuntimeTransitionOverlay(
    eraIndex: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val reducedMotion = MotionQuality.reducedMotion(context)
    val compactScreen = configuration.screenWidthDp < 360
    val phase = remember { Animatable(1f) }
    var previousEra by remember { mutableIntStateOf(eraIndex) }

    // Size/configuration changes should not cancel an era impact already in flight.
    // The next era change naturally samples the current compact-screen policy.
    LaunchedEffect(eraIndex, reducedMotion) {
        val advanced = eraIndex > previousEra
        previousEra = eraIndex
        if (!advanced || reducedMotion) {
            phase.snapTo(1f)
            return@LaunchedEffect
        }
        phase.snapTo(0f)
        // The final 1.5% is visually negligible; ending there also removes
        // the otherwise invisible animation tail from the composition clock.
        phase.animateTo(
            CINEMATIC_TRANSITION_END,
            animationSpec = tween(durationMillis = cinematicTransitionDurationMillis(compactScreen))
        )
    }

    if (shouldRenderCinematicTransition(reducedMotion, phase.value)) {
        val progress = phase.value.coerceIn(0f, 1f)
        val impact = (1f - progress).coerceIn(0f, 1f)
        val eraTint = eraSceneAccent(eraIndex)
        val warmTint = lerp(eraTint, EmpireColors.GoldBright, .42f)

        Canvas(modifier.fillMaxSize()) {
            val shortest = min(size.width, size.height)
            val center = Offset(size.width * .5f, size.height * .46f)
            val ringRadius = shortest * (.10f + .72f * progress)
            val edgeWidth = shortest * .012f

            drawCircle(
                color = warmTint.copy(alpha = .32f * impact),
                radius = ringRadius,
                center = center,
                style = Stroke(width = edgeWidth * (1.15f - .55f * progress))
            )
            if (!compactScreen) {
                drawCircle(
                    color = eraTint.copy(alpha = .23f * impact),
                    radius = ringRadius * 1.18f,
                    center = center,
                    style = Stroke(width = edgeWidth * .48f)
                )
            }

            if (!compactScreen) {
                val cornerLength = shortest * (.10f + .05f * impact)
                val inset = shortest * .035f
                val cornerAlpha = .30f * impact
                drawLine(warmTint.copy(alpha = cornerAlpha), Offset(inset, inset), Offset(inset + cornerLength, inset), edgeWidth * .32f)
                drawLine(warmTint.copy(alpha = cornerAlpha), Offset(inset, inset), Offset(inset, inset + cornerLength), edgeWidth * .32f)
                drawLine(eraTint.copy(alpha = cornerAlpha), Offset(size.width - inset, size.height - inset), Offset(size.width - inset - cornerLength, size.height - inset), edgeWidth * .32f)
                drawLine(eraTint.copy(alpha = cornerAlpha), Offset(size.width - inset, size.height - inset), Offset(size.width - inset, size.height - inset - cornerLength), edgeWidth * .32f)
            }
        }
    }
}
