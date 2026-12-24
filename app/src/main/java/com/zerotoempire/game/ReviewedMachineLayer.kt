package com.zerotoempire.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import kotlin.math.sin

private val MACHINE_SHADOW = Color(0xFF1A2430)
private val MACHINE_SHADOW_DEEP = Color(0xFF121820)
private val MACHINE_SPARK = Color(0xFFFFC978)
private val MACHINE_PUFF = Color(0xFFD5E2EC)

/** Semantically reviewed FLUX machine masters, including run 68 stragglers, visible as era-specific production machinery. */
@Composable
internal fun ReviewedMachineLayer(eraIndex: Int, modifier: Modifier = Modifier) {
    val groups = listOf(
        intArrayOf(R.drawable.zte_machine_00_0_final, R.drawable.zte_machine_00_1_final, R.drawable.zte_machine_01_0_final, R.drawable.zte_machine_01_1_final),
        intArrayOf(R.drawable.zte_machine_02_0_final, R.drawable.zte_machine_02_1_final, R.drawable.zte_machine_03_0_final, R.drawable.zte_machine_03_1_final),
        intArrayOf(R.drawable.zte_machine_04_1_final, R.drawable.zte_machine_05_0_final, R.drawable.zte_machine_05_1_final, R.drawable.zte_machine_06_0_final, R.drawable.zte_machine_06_1_final),
        intArrayOf(R.drawable.zte_machine_07_0_final, R.drawable.zte_machine_07_1_final, R.drawable.zte_machine_08_0_final, R.drawable.zte_machine_08_1_final),
        intArrayOf(R.drawable.zte_machine_09_0_final, R.drawable.zte_machine_09_1_final, R.drawable.zte_machine_10_0_final),
        intArrayOf(R.drawable.zte_machine_10_1_final, R.drawable.zte_machine_11_0_final, R.drawable.zte_machine_11_1_final, R.drawable.zte_machine_12_1_final),
        intArrayOf(R.drawable.zte_machine_12_0_final, R.drawable.zte_machine_13_0_final, R.drawable.zte_machine_13_1_final),
    )
    val ids = groups[eraIndex.coerceIn(0, groups.lastIndex)]
    val context = LocalContext.current
    val reduced = MotionQuality.reducedMotion(context)
    val clock = LocalCityClock.current
    BoxWithConstraints(modifier.fillMaxSize()) {
        val base = (maxWidth * .105f).coerceIn(28.dp, 44.dp)
        ids.forEachIndexed { index, resId ->
            val depth = if (ids.size <= 1) .5f else index / (ids.size - 1f)
            val yFraction = .72f + .16f * depth
            val edges = CitySceneLayout.roadEdges(yFraction)
            val onLeft = index % 2 == 0
            val scale = .82f + .16f * depth
            val sprite = base * scale
            val x = if (onLeft) {
                (maxWidth * edges.start - sprite - 4.dp).coerceAtLeast(4.dp)
            } else {
                (maxWidth * edges.endInclusive + 4.dp).coerceAtMost((maxWidth - sprite - 4.dp).coerceAtLeast(4.dp))
            }
            val y = (maxHeight * yFraction - sprite * .78f).coerceIn(maxHeight * .62f, (maxHeight - sprite).coerceAtLeast(maxHeight * .62f))
            Box(Modifier.offset(x = x, y = y).size(sprite)) {
                Canvas(Modifier.align(Alignment.BottomCenter).size(width = sprite * .82f, height = sprite * .24f)) {
                    drawOval(
                        color = MACHINE_SHADOW.copy(alpha = .08f),
                        topLeft = Offset(size.width * .04f, size.height * .08f),
                        size = Size(size.width * .92f, size.height * .92f),
                    )
                    drawOval(
                        color = MACHINE_SHADOW_DEEP.copy(alpha = .14f),
                        topLeft = Offset(size.width * .16f, size.height * .28f),
                        size = Size(size.width * .68f, size.height * .62f),
                    )
                }
                Image(
                    painter = painterResource(resId),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            if (!reduced && clock != null) {
                                val t = clock.smoothFrame.value
                                val phase = index * .91f
                                translationY = sin(t * .07f + phase) * 1.4.dp.toPx()
                                rotationZ = sin(t * .045f + phase) * 1.6f
                                val squash = 1f + sin(t * .09f + phase) * .025f
                                scaleX = squash
                                scaleY = 2f - squash
                                transformOrigin = TransformOrigin(.5f, 1f)
                            }
                        },
                )
                Canvas(Modifier.fillMaxSize()) {
                    if (reduced || clock == null) return@Canvas
                    val t = clock.smoothFrame.value
                    val spark = (sin(t * .21f + index) * .5f + .5f)
                    if (spark > .72f) {
                        drawCircle(
                            color = MACHINE_SPARK.copy(alpha = (spark - .72f) * 1.6f),
                            radius = size.minDimension * .06f,
                            center = Offset(size.width * .62f, size.height * .38f),
                        )
                    }
                    val puff = ((t * .03f + index * .17f) % 1f)
                    drawCircle(
                        color = MACHINE_PUFF.copy(alpha = (1f - puff) * .22f),
                        radius = size.minDimension * (.05f + puff * .08f),
                        center = Offset(size.width * .48f, size.height * (.28f - puff * .22f)),
                    )
                }
            }
        }
    }
}
