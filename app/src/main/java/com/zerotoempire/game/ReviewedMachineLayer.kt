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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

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
    BoxWithConstraints(modifier.fillMaxSize()) {
        val side = (maxWidth * .13f).coerceIn(36.dp, 56.dp)
        ids.forEachIndexed { index, resId ->
            val depth = if (ids.size <= 1) .5f else index / (ids.size - 1f)
            val yFraction = .38f + .50f * depth
            val edges = CitySceneLayout.roadEdges(yFraction)
            val onLeft = index % 2 == 0
            val scale = .84f + .20f * depth
            val sprite = side * scale
            val x = if (onLeft) {
                (maxWidth * edges.start - sprite - 6.dp).coerceAtLeast(6.dp)
            } else {
                (maxWidth * edges.endInclusive + 6.dp).coerceAtMost((maxWidth - sprite - 6.dp).coerceAtLeast(6.dp))
            }
            val y = (maxHeight * yFraction - sprite * .78f).coerceIn(0.dp, (maxHeight - sprite).coerceAtLeast(0.dp))
            Box(Modifier.offset(x = x, y = y).size(sprite)) {
                Canvas(Modifier.align(Alignment.BottomCenter).size(width = sprite * .82f, height = sprite * .26f)) {
                    drawOval(
                        color = Color.Black.copy(alpha = .30f),
                        topLeft = Offset.Zero,
                        size = Size(size.width, size.height),
                    )
                }
                Image(
                    painter = painterResource(resId),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
