package com.zerotoempire.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Petit « +N » doré qui s'élève quand un lot vient d'être amélioré.
 * Le niveau est la source de vérité : aucun callback n'est nécessaire.
 */
@Composable
internal fun PurchaseDeltaBurst(
    level: Int,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = EmpireColors.GoldBright,
) {
    if (!enabled) return
    val context = LocalContext.current
    val reduced = MotionQuality.reducedMotion(context)
    var previous by remember { mutableIntStateOf(level) }
    var delta by remember { mutableIntStateOf(0) }
    var serial by remember { mutableIntStateOf(0) }

    LaunchedEffect(level) {
        if (level > previous) {
            delta = level - previous
            serial += 1
        }
        previous = level
    }

    if (delta <= 0 || reduced) return
    val progress = remember(serial) { Animatable(0f) }
    LaunchedEffect(serial) {
        progress.animateTo(1f, tween(durationMillis = 760, easing = FastOutSlowInEasing))
        delta = 0
    }
    val p = progress.value
    val fade = (1f - p).coerceIn(0f, 1f)
    Text(
        text = "+$delta",
        color = color.copy(alpha = fade),
        fontSize = 17.sp,
        fontWeight = FontWeight.Black,
        modifier = modifier.graphicsLayer {
            translationY = -p * 30f
            scaleX = 0.82f + 0.32f * (1f - p * 0.6f)
            scaleY = 0.82f + 0.32f * (1f - p * 0.6f)
        },
    )
}
