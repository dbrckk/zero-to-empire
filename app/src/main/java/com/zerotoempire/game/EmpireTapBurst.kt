package com.zerotoempire.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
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
    LaunchedEffect(serial, reduced) {
        if (serial <= 0 || reduced) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        progress.animateTo(1f, tween(620, easing = FastOutSlowInEasing))
    }
    if (serial <= 0 || reduced || progress.value >= .999f) return
    val p = progress.value
    val stagger = ((serial % 3) - 1) * 10f
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                color = accent.copy(alpha = (1f - p) * .28f),
                radius = size.minDimension * (.18f + .10f * (1f - p)),
                center = Offset(size.width * .5f + stagger, size.height * .42f - p * 28f),
            )
        }
        Text(
            text = text,
            color = accent.copy(alpha = (1f - p).coerceIn(0f, 1f)),
            fontSize = (19 - 3 * p).sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier
                .graphicsLayer {
                    translationX = stagger
                    translationY = -36.dp.toPx() * p
                    scaleX = 1f + .10f * (1f - p)
                    scaleY = scaleX
                }
                .background(Color(0xCC08111C), RoundedCornerShape(8.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}
