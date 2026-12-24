package com.zerotoempire.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
    milestoneOnly: Boolean = false,
) {
    if (!enabled) return
    val context = LocalContext.current
    val reduced = MotionQuality.reducedMotion(context)
    var previous by remember { mutableIntStateOf(level) }
    var delta by remember { mutableIntStateOf(0) }
    var serial by remember { mutableIntStateOf(0) }
    var milestoneLabel by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(level) {
        if (level > previous) {
            delta = level - previous
            val crossed = GameEconomy.milestoneLevelsUpTo(level).any { it in (previous + 1)..level }
            milestoneLabel = if (crossed) {
                val mult = GameEconomy.milestoneMultiplier(level)
                if (mult >= 2.0) "×${mult.toInt()}" else null
            } else {
                null
            }
            serial += 1
        }
        previous = level
    }

    if (delta <= 0 || reduced) return
    if (milestoneOnly && milestoneLabel == null) return
    val progress = remember(serial) { Animatable(0f) }
    LaunchedEffect(serial) {
        progress.animateTo(1f, tween(durationMillis = 760, easing = FastOutSlowInEasing))
        delta = 0
    }
    val p = progress.value
    val fade = (1f - p).coerceIn(0f, 1f)
    val coinSheet = remember { ImageBitmap.imageResource(context.resources, R.drawable.zte_fx_wave2_coin_fountain_final) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.graphicsLayer {
            translationY = -p * 30f
            scaleX = 0.82f + 0.32f * (1f - p * 0.6f)
            scaleY = 0.82f + 0.32f * (1f - p * 0.6f)
        },
    ) {
        Canvas(Modifier.size(68.dp)) {
            val frame = (p * (WAVE2_SHEET_FRAMES - 1)).toInt().coerceIn(0, WAVE2_SHEET_FRAMES - 1)
            drawWave2SheetFrame(
                image = coinSheet,
                frame = frame,
                dstTopLeft = Offset.Zero,
                dstSize = Size(size.width, size.height),
                alpha = fade,
            )
        }
        Text(
            text = milestoneLabel ?: "+$delta",
            color = (if (milestoneLabel != null) EmpireColors.GoldBright else color).copy(alpha = fade),
            fontSize = if (milestoneLabel != null) 22.sp else 17.sp,
            fontWeight = FontWeight.Black,
        )
    }
}
