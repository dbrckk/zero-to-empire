package com.zerotoempire.game

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

/** Strictly reviewed modular terrain from FLUX runs 52, 66, 68 and 69, visible in the active city stage. */
@Composable
internal fun ReviewedTerrainLayer(eraIndex: Int, modifier: Modifier = Modifier) {
    val groups = listOf(
        intArrayOf(R.drawable.zte_terrain_00_final, R.drawable.zte_terrain_01_final, R.drawable.zte_terrain_02_final, R.drawable.zte_terrain_03_final),
        intArrayOf(R.drawable.zte_terrain_04_final, R.drawable.zte_terrain_05_final, R.drawable.zte_terrain_06_final, R.drawable.zte_terrain_07_final),
        intArrayOf(R.drawable.zte_terrain_08_final, R.drawable.zte_terrain_09_final, R.drawable.zte_terrain_10_final, R.drawable.zte_terrain_11_final),
        intArrayOf(R.drawable.zte_terrain_12_final, R.drawable.zte_terrain_13_final),
    )
    val group = when { eraIndex <= 1 -> groups[0]; eraIndex <= 3 -> groups[1]; eraIndex <= 5 -> groups[2]; else -> groups[3] }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val slots = CitySceneLayout.terrainSlots(group.size)
        group.forEachIndexed { index, resId ->
            val slot = slots[index]
            val side = (maxWidth * .24f * slot.scale).coerceIn(56.dp, 110.dp)
            val x = (maxWidth * slot.x - side / 2).coerceIn(0.dp, (maxWidth - side).coerceAtLeast(0.dp))
            val y = (maxHeight * slot.y - side / 2).coerceIn(maxHeight * .34f, (maxHeight - side).coerceAtLeast(maxHeight * .34f))
            Image(
                painter = painterResource(resId),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                alpha = .55f + .35f * slot.scale.coerceIn(0f, 1f),
                modifier = Modifier.offset(x = x, y = y).size(side),
            )
        }
    }
}
