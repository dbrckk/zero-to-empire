package com.zerotoempire.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun EmpireTapBurst(
    serial: Int,
    text: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val reduced = MotionQuality.reducedMotion(context)
    val progress = remember { Animatable(1f) }
    val isVisible = remember(progress) { derivedStateOf { progress.value < .999f } }
    LaunchedEffect(serial, reduced) {
        if (serial <= 0 || reduced) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        progress.animateTo(1f, tween(620, easing = FastOutSlowInEasing))
    }
    if (serial <= 0 || reduced || !isVisible.value) return
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            color = accent,
            fontSize = 18.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier.clearAndSetSemantics { }.graphicsLayer {
                // Animation only updates the layer, without measuring text each frame.
                val p = progress.value
                alpha = 1f - p
                translationY = -36.dp.toPx() * p
                scaleX = (1f - p / 6f) * (1f + .10f * (1f - p))
                scaleY = scaleX
            },
        )
    }
}
