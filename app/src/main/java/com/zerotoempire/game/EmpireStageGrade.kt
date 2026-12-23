package com.zerotoempire.game

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

@Composable
internal fun EmpireStageGrade(
    eraIndex: Int,
    modifier: Modifier = Modifier,
    prosperity: Float = 0f,
) {
    val context = LocalContext.current
    val reduced = MotionQuality.reducedMotion(context)
    val lowPower = MotionQuality.lowPowerMode(context)
    val clock = LocalCityClock.current
    val accent = eraSceneAccent(eraIndex)
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val t = if (reduced || clock == null) .25f else (clock.smoothFrame.value % 1000f) / 1000f

        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color.Transparent, accent.copy(alpha = .07f), Color.Transparent),
                startY = h * .25f,
                endY = h * .58f,
            ),
            topLeft = Offset(0f, h * .25f),
            size = Size(w, h * .33f),
        )

        val core = Offset(w * CitySceneLayout.corePlaza.x, h * CitySceneLayout.corePlaza.y)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(EmpireColors.Gold.copy(alpha = .14f), EmpireColors.Cyan.copy(alpha = .05f), Color.Transparent),
                center = core,
                radius = w * .34f,
            ),
            radius = w * .34f,
            center = core,
        )
        // Soft key light over the avenue so workers and vehicles stay readable.
        drawRect(
            brush = Brush.radialGradient(
                listOf(Color(0xFFFFD68A).copy(alpha = .12f), Color(0xFFFFD68A).copy(alpha = .04f), Color.Transparent),
                center = Offset(w * .50f, h * .68f),
                radius = w * .46f,
            ),
            topLeft = Offset(0f, h * .30f),
            size = Size(w, h * .56f),
        )

        val boost = prosperity.coerceIn(0f, 1f)
        val moteCount = if (lowPower) 6 else (14 + (boost * 6f).toInt()).coerceAtMost(20)
        repeat(moteCount) { i ->
            val phase = (t + i * .618f) % 1f
            val x = w * ((i * 41 % 97) / 100f) + sin((phase + i) * 2f * PI.toFloat()) * 10f
            val y = h * (.18f + ((i * 29 % 60) / 100f)) - phase * h * .06f
            val alpha = (0.10f + 0.22f * ((i % 3) / 2f)) *
                (if (reduced) .55f else 1f) * (.70f + .30f * boost)
            drawCircle(
                color = if (i % 3 == 0) EmpireColors.GoldBright else EmpireColors.Cyan,
                radius = if (i % 4 == 0) 2.2f else 1.2f,
                center = Offset(x, y),
                alpha = alpha,
            )
        }

        drawRect(
            brush = Brush.verticalGradient(listOf(Color.Transparent, EmpireColors.Void.copy(alpha = .55f))),
            topLeft = Offset(0f, h * .84f),
            size = Size(w, h * .16f),
        )
        drawRect(
            brush = Brush.verticalGradient(listOf(EmpireColors.Void.copy(alpha = .36f), Color.Transparent)),
            topLeft = Offset(0f, 0f),
            size = Size(w, h * .16f),
        )
        drawRect(
            brush = Brush.horizontalGradient(
                listOf(EmpireColors.Void.copy(alpha = .18f), Color.Transparent, EmpireColors.Void.copy(alpha = .18f))
            ),
            size = Size(w, h),
        )

        val inset = 12.dp.toPx()
        val arm = 22.dp.toPx()
        val corner = EmpireColors.Gold.copy(alpha = .36f)
        val sw = 1.5.dp.toPx()
        drawLine(corner, Offset(inset, inset + arm), Offset(inset, inset), sw, cap = StrokeCap.Round)
        drawLine(corner, Offset(inset, inset), Offset(inset + arm, inset), sw, cap = StrokeCap.Round)
        drawLine(corner, Offset(w - inset - arm, inset), Offset(w - inset, inset), sw, cap = StrokeCap.Round)
        drawLine(corner, Offset(w - inset, inset), Offset(w - inset, inset + arm), sw, cap = StrokeCap.Round)
        drawLine(corner, Offset(inset, h - inset - arm), Offset(inset, h - inset), sw, cap = StrokeCap.Round)
        drawLine(corner, Offset(inset, h - inset), Offset(inset + arm, h - inset), sw, cap = StrokeCap.Round)
        drawLine(corner, Offset(w - inset - arm, h - inset), Offset(w - inset, h - inset), sw, cap = StrokeCap.Round)
        drawLine(corner, Offset(w - inset, h - inset), Offset(w - inset, h - inset - arm), sw, cap = StrokeCap.Round)
    }
}
