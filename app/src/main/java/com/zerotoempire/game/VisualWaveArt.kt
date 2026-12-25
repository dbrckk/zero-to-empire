package com.zerotoempire.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlin.math.sin

/** Authored visual wave 02 sprite sheets (4 columns x 2 rows, 8 frames each). */
internal val wave2VehicleSheets = intArrayOf(
    R.drawable.zte_vehicle_wave2_van_final,
    R.drawable.zte_vehicle_wave2_taxi_final,
    R.drawable.zte_vehicle_wave2_truck_final,
    R.drawable.zte_vehicle_wave2_scooter_final,
    R.drawable.zte_vehicle_wave2_bus_final,
)

private val wave2Landmarks = intArrayOf(
    R.drawable.zte_landmark_era00_final, R.drawable.zte_landmark_era01_final,
    R.drawable.zte_landmark_era02_final, R.drawable.zte_landmark_era03_final,
    R.drawable.zte_landmark_era04_final, R.drawable.zte_landmark_era05_final,
    R.drawable.zte_landmark_era06_final, R.drawable.zte_landmark_era07_final,
    R.drawable.zte_landmark_era08_final, R.drawable.zte_landmark_era09_final,
    R.drawable.zte_landmark_era10_final,
)

private val wave2LandmarkGlow = intArrayOf(
    0xFFFFB060.toInt(), 0xFFFFB96E.toInt(), 0xFFFFC478.toInt(), 0xFFFFB775.toInt(),
    0xFF68DCFF.toInt(), 0xFFEC75FF.toInt(), 0xFF6CB4FF.toInt(), 0xFFFFC570.toInt(),
    0xFF77EEDD.toInt(), 0xFFB794FF.toInt(), 0xFFFFE08A.toInt(),
)

private val wave2SkylineFar = intArrayOf(
    R.drawable.zte_skyline_far_era00_final, R.drawable.zte_skyline_far_era01_final,
    R.drawable.zte_skyline_far_era02_final, R.drawable.zte_skyline_far_era03_final,
    R.drawable.zte_skyline_far_era04_final, R.drawable.zte_skyline_far_era05_final,
    R.drawable.zte_skyline_far_era06_final, R.drawable.zte_skyline_far_era07_final,
    R.drawable.zte_skyline_far_era08_final, R.drawable.zte_skyline_far_era09_final,
    R.drawable.zte_skyline_far_era10_final,
)

private val wave2SkylineNear = intArrayOf(
    R.drawable.zte_skyline_near_era00_final, R.drawable.zte_skyline_near_era01_final,
    R.drawable.zte_skyline_near_era02_final, R.drawable.zte_skyline_near_era03_final,
    R.drawable.zte_skyline_near_era04_final, R.drawable.zte_skyline_near_era05_final,
    R.drawable.zte_skyline_near_era06_final, R.drawable.zte_skyline_near_era07_final,
    R.drawable.zte_skyline_near_era08_final, R.drawable.zte_skyline_near_era09_final,
    R.drawable.zte_skyline_near_era10_final,
)

@Composable
internal fun Wave2StoreIcon(resId: Int, size: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap = remember(resId) { ImageBitmap.imageResource(context.resources, resId) }
    Image(
        bitmap = bitmap,
        contentDescription = null,
        modifier = modifier.size(size),
        filterQuality = FilterQuality.High,
    )
}

internal const val WAVE2_SHEET_COLUMNS = 4
internal const val WAVE2_SHEET_ROWS = 2
internal const val WAVE2_SHEET_FRAMES = 8

/** Frame index for 8-frame sheets driven by the shared 10 Hz city clock (not per-frame recomposition). */
internal fun wave2FrameIndex(clock: CityWorldClock?, fps: Float, phase: Int = 0): Int {
    if (clock == null || clock.reducedMotion) return 0
    val seconds = clock.smoothFrame.value / 10f
    return ((seconds * fps).toInt() + phase).mod(WAVE2_SHEET_FRAMES)
}

internal fun DrawScope.drawWave2SheetFrame(
    image: ImageBitmap,
    frame: Int,
    dstTopLeft: Offset,
    dstSize: Size,
    alpha: Float = 1f,
) {
    val cellW = image.width / WAVE2_SHEET_COLUMNS
    val cellH = image.height / WAVE2_SHEET_ROWS
    if (cellW <= 0 || cellH <= 0) return
    val safeFrame = frame.mod(WAVE2_SHEET_FRAMES)
    drawImage(
        image = image,
        srcOffset = IntOffset((safeFrame % WAVE2_SHEET_COLUMNS) * cellW, (safeFrame / WAVE2_SHEET_COLUMNS) * cellH),
        srcSize = IntSize(cellW, cellH),
        dstOffset = IntOffset(dstTopLeft.x.roundToInt(), dstTopLeft.y.roundToInt()),
        dstSize = IntSize(dstSize.width.roundToInt().coerceAtLeast(1), dstSize.height.roundToInt().coerceAtLeast(1)),
        alpha = alpha,
        filterQuality = FilterQuality.Medium,
    )
}

/**
 * Painted era skylines (far + near) behind the street. Replaces the old rectangular
 * procedural silhouettes while keeping the existing ground/road layer as the base.
 */
@Composable
internal fun PaintedSkylineLayer(
    eraIndex: Int,
    clock: CityWorldClock,
    modifier: Modifier = Modifier,
    boosted: Boolean = false,
) {
    val context = LocalContext.current
    val era = eraIndex.coerceIn(0, 10)
    val far = remember(era) { ImageBitmap.imageResource(context.resources, wave2SkylineFar[era]) }
    val near = remember(era) { ImageBitmap.imageResource(context.resources, wave2SkylineNear[era]) }
    val landmark = remember(era) { ImageBitmap.imageResource(context.resources, wave2Landmarks[era]) }
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val horizon = h * CitySceneLayout.HORIZON_Y
        val smooth = if (clock.reducedMotion) 0f else clock.smoothFrame.value
        // Very gentle horizontal parallax (max ~1.4 dp on compact widths), far moves less than near.
        val drift = sin(smooth * .011f)
        val farW = w.toInt()
        val farH = (farW * (far.height.toFloat() / far.width.toFloat())).toInt()
        val farX = 0f
        val farY = horizon - farH - h * .012f
        drawImage(
            image = far,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(far.width, far.height),
            dstOffset = IntOffset(farX.roundToInt(), farY.roundToInt()),
            dstSize = IntSize(farW, farH),
            filterQuality = FilterQuality.Medium,
        )
        // Keep the near skyline inside the stage so edge facades are not sliced by the screen.
        val nearW = w.toInt()
        val nearH = (nearW * (near.height.toFloat() / near.width.toFloat())).toInt()
        val nearX = 0f
        val nearY = horizon - nearH - h * .004f
        drawImage(
            image = near,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(near.width, near.height),
            dstOffset = IntOffset(nearX.roundToInt(), nearY.roundToInt()),
            dstSize = IntSize(nearW, nearH),
            filterQuality = FilterQuality.Medium,
        )
        // Era landmark (authored silhouette) rising above the near skyline; gentle glow pulse only.
        val lmW = w * .46f
        val lmH = lmW
        val lmX = w * .60f - lmW * .5f + drift * w * .004f
        val lmBaseY = horizon - h * .004f
        val lmY = lmBaseY - lmH * .9082f
        val glowColor = Color(wave2LandmarkGlow[era])
        val pulse = if (clock.reducedMotion) 1f else .86f + .14f * sin(smooth * .018f + era).toFloat()
        val glowCenter = Offset(lmX + lmW * .5f, lmY + lmH * .60f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glowColor.copy(alpha = .16f * pulse), glowColor.copy(alpha = .06f * pulse), Color.Transparent),
                center = glowCenter,
                radius = lmW * .60f,
            ),
            radius = lmW * .60f,
            center = glowCenter,
        )
        drawImage(
            image = landmark,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(landmark.width, landmark.height),
            dstOffset = IntOffset(lmX.roundToInt(), lmY.roundToInt()),
            dstSize = IntSize(lmW.roundToInt().coerceAtLeast(1), lmH.roundToInt().coerceAtLeast(1)),
            alpha = .96f,
            filterQuality = FilterQuality.High,
        )
        val clockBreath = if (clock.reducedMotion) .55f else .42f + .28f * (0.5f + 0.5f * sin(smooth * .03f))
        drawCircle(
            color = Color(0xFFFFF1CE).copy(alpha = .28f * clockBreath),
            radius = lmW * .045f,
            center = Offset(lmX + lmW * .50f, lmY + lmH * .42f),
        )
        drawCircle(
            color = Color(0xFFB9D7FF).copy(alpha = .16f * clockBreath),
            radius = lmW * .09f,
            center = Offset(lmX + lmW * .62f, lmY + lmH * .18f),
        )
        if (!clock.reducedMotion) {
            val chimneyX = lmX + lmW * .78f
            val chimneyY = lmY + lmH * .22f
            repeat(6) { puff ->
                val life = ((smooth * .013f + puff * .16f) % 1f)
                val px = chimneyX + sin(smooth * .028f + puff) * lmW * (.018f + life * .03f)
                val py = chimneyY - life * lmH * .20f
                val rx = lmW * (.016f + life * .038f)
                val ry = lmH * (.012f + life * .028f)
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFE4EEF6).copy(alpha = (1f - life) * .24f),
                            Color.Transparent,
                        ),
                        center = Offset(px, py),
                        radius = rx * 1.5f,
                    ),
                    topLeft = Offset(px - rx, py - ry),
                    size = Size(rx * 2f, ry * 2f),
                )
            }
        }
        // Low warm mist at the landmark foot fuses the silhouette into the avenue horizon.
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color.Transparent, glowColor.copy(alpha = .16f), Color.Transparent),
                startY = lmBaseY - h * .022f,
                endY = lmBaseY + h * .030f,
            ),
            topLeft = Offset(lmX - lmW * .04f, lmBaseY - h * .022f),
            size = Size(lmW * 1.08f, h * .052f),
        )
        // Warm horizon seam so the skylines sit in the avenue haze instead of floating above it.
        val horizonWarmth = eraAtmosphere(era).warmLight
        val horizonAlpha = (.06f + era * .004f).coerceAtMost(.10f)
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color.Transparent, horizonWarmth.copy(alpha = horizonAlpha), Color.Transparent),
                startY = horizon - h * .035f,
                endY = horizon + h * .022f,
            ),
            topLeft = Offset(0f, horizon - h * .035f),
            size = Size(w, h * .057f),
        )
        if (boosted) {
            val aura = if (clock.reducedMotion) .55f else .42f + .28f * (0.5f + 0.5f * sin(smooth * .07f))
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(
                        Color(0xFFFFE08A).copy(alpha = .16f * aura),
                        Color(0xFFFFC978).copy(alpha = .08f * aura),
                        Color.Transparent,
                    ),
                    startY = 0f,
                    endY = horizon + h * .08f,
                ),
                topLeft = Offset.Zero,
                size = Size(w, horizon + h * .08f),
            )
        }
    }
}

/** Static authored UI sprite (e.g. the daily chest) with a soft radial halo. */
@Composable
internal fun Wave2StaticSprite(
    imageRes: Int,
    size: Dp,
    modifier: Modifier = Modifier,
    halo: Color = Color(0xFFFFD68A),
) {
    val context = LocalContext.current
    val bitmap = remember(imageRes) { ImageBitmap.imageResource(context.resources, imageRes) }
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension
        drawCircle(
            brush = Brush.radialGradient(
                listOf(halo.copy(alpha = .22f), Color.Transparent),
                center = Offset(s * .5f, s * .56f),
                radius = s * .52f,
            ),
            radius = s * .5f,
            center = Offset(s * .5f, s * .56f),
        )
        drawImage(
            image = bitmap,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(bitmap.width, bitmap.height),
            dstOffset = IntOffset(0, 0),
            dstSize = IntSize(s.roundToInt(), s.roundToInt()),
            filterQuality = FilterQuality.High,
        )
    }
}

@Composable
internal fun Wave2ChestIcon(size: Dp, modifier: Modifier = Modifier) {
    Wave2StaticSprite(R.drawable.zte_ui_wave2_daily_chest_final, size, modifier)
}

/**
 * Animated authored reward FX inside MajorCelebration. Plays all 8 frames during the
 * overlay's 1.5 s lifetime; honours reduced motion with a static readable frame.
 */
@Composable
internal fun Wave2CelebrationSprite(copyId: String, size: Dp, modifier: Modifier = Modifier) {
    val res = when (copyId) {
        "daily_drop", "chest_reward" -> R.drawable.zte_fx_wave2_chest_open_final
        "new_era" -> R.drawable.zte_fx_wave2_level_burst_final
        "milestone", "challenge_complete" -> R.drawable.zte_fx_wave2_coin_fountain_final
        "purchase_complete", "purchase_recovered", "starter_pack" -> R.drawable.zte_fx_wave2_hire_beam_final
        "boost", "offline_double", "overdrive" -> R.drawable.zte_fx_wave2_boost_ignite_final
        else -> R.drawable.zte_fx_wave2_level_burst_final
    }
    val context = LocalContext.current
    val reduced = MotionQuality.reducedMotion(context)
    val bitmap = remember(res) { ImageBitmap.imageResource(context.resources, res) }
    val progress = remember(copyId) { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(copyId) {
        if (!reduced) progress.animateTo(1f, tween(1350, easing = FastOutSlowInEasing))
    }
    Canvas(modifier.size(size)) {
        val p = progress.value
        val frame = (p * (WAVE2_SHEET_FRAMES - 1)).roundToInt().coerceIn(0, WAVE2_SHEET_FRAMES - 1)
        val s = this.size.minDimension
        val grow = if (reduced) 1f else .88f + .18f * p
        val dstW = s * grow
        val dx = (s - dstW) / 2f
        val dy = (s - dstW) / 2f
        drawWave2SheetFrame(
            image = bitmap,
            frame = frame,
            dstTopLeft = Offset(dx, dy),
            dstSize = Size(dstW, dstW),
            alpha = 1f,
        )
    }
}

/** Animated boost flame for earned/large icons (dock keeps the compact static glyph). */
@Composable
internal fun Wave2BoostFlameIcon(active: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val clock = LocalCityClock.current
    val lowPower = MotionQuality.lowPowerMode(context)
    val bitmap = remember { ImageBitmap.imageResource(context.resources, R.drawable.zte_ui_wave2_boost_flame_final) }
    Canvas(modifier.fillMaxSize()) {
        val frame = wave2FrameIndex(clock, fps = if (lowPower) 3f else 8f)
        drawWave2SheetFrame(
            image = bitmap,
            frame = frame,
            dstTopLeft = Offset.Zero,
            dstSize = Size(size.width, size.height),
            alpha = if (active) 1f else .45f,
        )
    }
}
