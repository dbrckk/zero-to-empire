package com.zerotoempire.game

import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun ManagerPortrait(businessId: Int, size: Dp = 58.dp, modifier: Modifier = Modifier) {
    androidx.compose.foundation.Image(
        painter = androidx.compose.ui.res.painterResource(CityArt.portraits[businessId.coerceIn(0, 13)]),
        contentDescription = null,
        modifier = modifier.size(size).clip(androidx.compose.foundation.shape.CircleShape)
            .border(1.dp, EmpireColors.Gold, androidx.compose.foundation.shape.CircleShape),
        contentScale = androidx.compose.ui.layout.ContentScale.Crop
    )
}

@Composable
fun EraVista(eraIndex: Int, modifier: Modifier = Modifier) {
    Box(modifier = modifier) {
        EraVistaAAA(eraIndex = eraIndex, modifier = Modifier.fillMaxSize())
        EraVistaCinematicOverlay(eraIndex = eraIndex, modifier = Modifier.fillMaxSize())
    }
}
