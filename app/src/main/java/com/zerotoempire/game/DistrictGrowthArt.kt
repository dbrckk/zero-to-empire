package com.zerotoempire.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Frame the real built tier without adding animation or new texture passes. */
@Composable
internal fun DistrictPortraitScene(district: Business, eraIndex: Int, managed: Boolean, newlyBuilt: Boolean = false) {
    val context = LocalContext.current
    val animateReveal = newlyBuilt && !MotionQuality.reducedMotion(context)
    val motion = if (animateReveal) {
        val progress = remember(district.id) { Animatable(0f) }
        LaunchedEffect(progress) {
            progress.animateTo(1f, tween(durationMillis = 340, easing = FastOutSlowInEasing))
        }
        progress
    } else null
    val raster = canonicalBusinessRasterRes(district.id, district.level)
    val hue = when (eraIndex) {
        0, 1 -> Color(0xFFFFB77A)
        2 -> Color(0xFFFF9E71)
        3 -> Color(0xFF80D6EF)
        4 -> Color(0xFF92AFFF)
        else -> Color(0xFFB4A9FF)
    }
    val shape = RoundedCornerShape(15.dp)
    Box(
        modifier = Modifier.fillMaxWidth().height(102.dp).clip(shape)
            .border(1.dp, hue.copy(alpha = .44f), shape)
            .drawWithCache {
                val w = size.width
                val h = size.height
                val horizon = h * .69f
                val sky = Brush.verticalGradient(
                    listOf(Color(0xFF081425), hue.copy(alpha = .19f), Color(0xFF152A41), Color(0xFF091728)),
                    startY = 0f, endY = h,
                )
                val light = Brush.radialGradient(
                    listOf(hue.copy(alpha = .32f), hue.copy(alpha = .05f), Color.Transparent),
                    center = Offset(w * .50f, horizon), radius = (w * .43f).coerceAtLeast(1f),
                )
                val apron = Path().apply {
                    moveTo(w * .50f, h * .53f)
                    lineTo(w * .81f, h * .78f)
                    lineTo(w * .50f, h * .98f)
                    lineTo(w * .19f, h * .78f)
                    close()
                }
                val rail = w * .004f
                val lamp = if (managed) EmpireColors.Success else hue
                val sides = listOf(.04f, .73f)
                val lampPositions = listOf(.25f, .75f)
                onDrawBehind {
                    drawRect(sky)
                    drawCircle(light, radius = (w * .43f).coerceAtLeast(1f), center = Offset(w * .50f, horizon))
                    // Keep the side silhouettes well away from the readable hero sprite.
                    for (side in sides) {
                        for (i in 0..3) {
                            val x = w * (side + i * .055f)
                            val roof = horizon - (.08f + ((i + eraIndex) % 4) * .046f) * h
                            drawRect(
                                Color(0xFF101F34),
                                topLeft = Offset(x, roof),
                                size = Size(w * .042f, horizon - roof),
                            )
                            drawLine(
                                hue.copy(alpha = .21f), Offset(x, roof),
                                Offset(x + w * .042f, roof), strokeWidth = rail,
                            )
                        }
                    }
                    drawLine(hue.copy(alpha = .27f), Offset(0f, horizon), Offset(w, horizon), strokeWidth = rail)
                    drawPath(apron, Color(0xFF213851))
                    drawPath(apron, hue.copy(alpha = .46f), style = Stroke(rail))
                    drawLine(hue.copy(alpha = .14f), Offset(w * .21f, h * .78f), Offset(w * .79f, h * .78f), strokeWidth = rail)
                    for (x in lampPositions) {
                        drawCircle(lamp.copy(alpha = .16f), radius = h * .046f, center = Offset(w * x, h * .78f))
                        drawCircle(lamp, radius = h * .016f, center = Offset(w * x, h * .78f))
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (raster != null) {
            Image(
                painterResource(raster),
                contentDescription = null,
                modifier = Modifier.size(91.dp).then(
                    if (motion != null) Modifier.graphicsLayer {
                        val t = motion.value
                        val scale = .94f + .06f * t
                        scaleX = scale
                        scaleY = scale
                        alpha = .78f + .22f * t
                        translationY = size.height * .075f * (1f - t)
                    } else Modifier,
                ),
            )
        } else {
            WorldBusinessVisual(district.id, district.level, 76.dp)
        }
    }
}

/** An unbuilt lot should read as a foundation, not a fully operating shop. */
@Composable
internal fun DistrictFoundation(modifier: Modifier = Modifier) {
    Box(modifier.drawWithCache {
        val w = size.width
        val h = size.height
        fun p(x: Float, y: Float) = Offset(w * x, h * y)
        fun polygon(first: Offset, rest: List<Offset>) = Path().apply {
            moveTo(first.x, first.y)
            for (point in rest) lineTo(point.x, point.y)
            close()
        }
        val front = p(.50f, .78f)
        val left = p(.08f, .57f)
        val back = p(.50f, .35f)
        val right = p(.92f, .57f)
        val slab = polygon(front, listOf(left, back, right))
        val face = polygon(left, listOf(front, right, p(.92f, .64f), p(.50f, .86f), p(.08f, .64f)))
        val mark = polygon(p(.50f, .69f), listOf(p(.26f, .57f), p(.50f, .45f), p(.74f, .57f)))
        val finish = Brush.verticalGradient(listOf(Color(0xFF53687A), Color(0xFF203449)), h * .35f, h * .78f)
        val lamps = listOf(p(.18f, .57f), p(.82f, .57f))
        val line = w * .021f
        onDrawBehind {
            drawOval(Color(0x68030813), p(.06f, .68f), Size(w * .88f, h * .24f))
            drawPath(face, Color(0xFF172235))
            drawPath(slab, finish)
            drawPath(slab, Color(0xFF728B9C), style = Stroke(line))
            drawPath(mark, Color(0xFF8DA8B7).copy(alpha = .62f), style = Stroke(line))
            lamps.forEach { drawCircle(EmpireColors.GoldBright, w * .032f, it) }
        }
    })
}

/** Only show an illustration when the exact offered purchase changes it. */
@Composable
internal fun DistrictGrowthPreview(business: Business, afterLevel: Int, modifier: Modifier = Modifier) {
    if (afterLevel <= business.level) return
    val after = canonicalBusinessRasterRes(business.id, afterLevel) ?: return
    val before = canonicalBusinessRasterRes(business.id, business.level).takeIf { business.level > 0 }
    if (before == after) return
    val title = stringResource(R.string.city_growth_preview)
    val levels = stringResource(R.string.city_level_transition, business.level, afterLevel)
    Row(
        modifier
            .fillMaxWidth()
            .background(EmpireColors.Void.copy(alpha = .76f), RoundedCornerShape(12.dp))
            .clearAndSetSemantics { contentDescription = "$title. $levels" }
            .padding(start = 9.dp, end = 7.dp, top = 2.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, modifier = Modifier.weight(1f), color = EmpireColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        if (before == null) DistrictFoundation(Modifier.size(32.dp))
        else Image(painterResource(before), contentDescription = null, modifier = Modifier.size(32.dp))
        Text("→", color = EmpireColors.GoldBright, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Image(painterResource(after), contentDescription = null, modifier = Modifier.size(38.dp))
    }
}
