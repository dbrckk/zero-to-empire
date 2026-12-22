package com.zerotoempire.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * Compteur de capital lissé : le cash continue d'arriver par paliers de 250 ms,
 * mais l'affichage glisse vers la nouvelle valeur au lieu de sauter.
 * Désactivé en mouvement réduit et en économie d'énergie.
 */
@Composable
internal fun AnimatedMoneyText(
    value: Double,
    modifier: Modifier = Modifier,
    color: Color = EmpireColors.TextPrimary,
    fontSize: TextUnit = 31.sp,
    fontWeight: FontWeight = FontWeight.Black,
) {
    val context = LocalContext.current
    val reduced = MotionQuality.reducedMotion(context)
    val lowPower = MotionQuality.lowPowerMode(context)
    val from = remember { mutableDoubleStateOf(value) }
    val to = remember { mutableDoubleStateOf(value) }
    val progress = remember { Animatable(1f) }

    LaunchedEffect(value, reduced, lowPower) {
        if (reduced || lowPower) {
            from.doubleValue = value
            to.doubleValue = value
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        if (value == to.doubleValue) return@LaunchedEffect
        val current = from.doubleValue + (to.doubleValue - from.doubleValue) * progress.value
        from.doubleValue = current
        to.doubleValue = value
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 220, easing = LinearEasing),
        )
    }

    val displayed = from.doubleValue + (to.doubleValue - from.doubleValue) * progress.value
    Row(modifier = modifier) {
        Text(
            text = moneyV2(displayed),
            color = color,
            fontSize = fontSize,
            fontWeight = fontWeight,
            maxLines = 1,
        )
    }
}
