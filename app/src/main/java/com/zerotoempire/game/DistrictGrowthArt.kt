package com.zerotoempire.game

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
