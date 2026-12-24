package com.zerotoempire.game

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlin.math.sin

/**
 * Mouvement ambiant très léger pour les sprites de bâtiments.
 * Le sprite oscille autour de sa base, avec une phase propre à chaque business
 * et une amplitude qui augmente doucement avec le tier.
 */
@Composable
internal fun Modifier.ambientBuildingMotion(
    businessId: Int,
    tier: Int,
): Modifier {
    val context = LocalContext.current
    val reduced = MotionQuality.reducedMotion(context)
    val clock = LocalCityClock.current
    if (reduced || clock == null) return this

    val phase = businessId * .77f + tier * .31f
    val bobAmplitude = 1.15f + (businessId % 3) * .35f
    val tilt = .55f + tier.coerceIn(0, 6) * .08f

    return graphicsLayer {
        val t = clock.smoothFrame.value
        val breath = sin(t * .045f + phase)
        translationY = breath * bobAmplitude.dp.toPx()
        rotationZ = sin(t * .022f + phase * 1.7f) * tilt
        val squash = 1f + breath * .018f
        scaleX = squash
        scaleY = 2f - squash
        transformOrigin = TransformOrigin(.5f, 1f)
    }
}
