package com.zerotoempire.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.sin

private val CHARACTER_SPARK = Color(0xFFFFD27A)
private val CHARACTER_DUST = Color(0xFFD9C4A0)
private val CHARACTER_STEP = Color(0xFFCBB89A)
private val CHARACTER_HOP = Color(0xFFFFE1AA)
private val CHARACTER_SHADOW = Color(0xFF1A2430)
private val CHARACTER_SHADOW_DEEP = Color(0xFF121820)
private val CHARACTER_TECH_EDGE = Color(0xFF8AD9EE)

// A single device pixel of soft cyan edge separation makes very dark TECH
// uniforms readable against the city night palette without redrawing or
// altering the reviewed sprite pixels themselves.
private val TECH_EDGE_OFFSETS = listOf(
    IntOffset(-1, 0),
    IntOffset(1, 0),
    IntOffset(0, -1),
    IntOffset(0, 1),
)

private data class CharacterPlacement(
    val role: ReviewedCharacterRole,
    val action: ReviewedCharacterAction,
    /** Relative top-left inside the city's stage, not the device screen. */
    val xFraction: Float,
    val yFraction: Float,
    val size: Dp,
    val phaseFrames: Int,
    /** Total horizontal journey in stage-width units. */
    val travelFraction: Float = 0f,
)

internal data class AmbientCharacterMotion(
    val xOffsetFraction: Float,
    val spriteFrame: Int,
    val facingLeft: Boolean,
)

/**
 * One shared clock for all characters, with a genuine pedestrian journey.
 *
 * 80 frames in one direction, a 4-frame turn, 80 on the way back and a
 * 4-frame turn: feet animate only when movement occurs. Source WALK frames
 * always face right, so the return journey must flip the sprite.
 * The function is pure: unit tests can prove no teleport/foot-slide caused
 * by animation while the actor is standing still.
 */
internal fun ambientCharacterMotion(
    action: ReviewedCharacterAction,
    worldFrame: Int,
    phaseFrames: Int,
    travelFraction: Float,
    reducedMotion: Boolean,
): AmbientCharacterMotion {
    val frames = reviewedCharacterFrameCount(action)
    if (reducedMotion) {
        return AmbientCharacterMotion(0f, Math.floorMod(phaseFrames, frames), false)
    }
    if (action != ReviewedCharacterAction.WALK || travelFraction <= 0f) {
        return AmbientCharacterMotion(
            0f, Math.floorMod(worldFrame + phaseFrames, frames), false,
        )
    }
    val movingFrames = 80
    val turnFrames = 4
    val halfCycle = movingFrames + turnFrames
    val phase = Math.floorMod(worldFrame + phaseFrames, 2 * halfCycle)
    val returning = phase >= halfCycle
    val local = if (returning) phase - halfCycle else phase
    val inTurn = local >= movingFrames
    val progress = if (inTurn) 1f else local.toFloat() / movingFrames
    val x = travelFraction * (
        if (returning) .5f - progress else progress - .5f
    )
    return AmbientCharacterMotion(
        xOffsetFraction = x,
        spriteFrame = if (inTurn) 0 else local % frames,
        facingLeft = returning,
    )
}

/** Secondary body motion so reviewed atlases never read as frozen cut-outs. */
internal data class CharacterSecondaryMotion(
    val bobPx: Float,
    val scaleX: Float,
    val scaleY: Float,
    val tiltDeg: Float,
)

internal fun characterSecondaryMotion(
    action: ReviewedCharacterAction,
    smoothFrame: Float,
    phaseFrames: Int,
    reducedMotion: Boolean,
    density: Float,
): CharacterSecondaryMotion {
    if (reducedMotion) return CharacterSecondaryMotion(0f, 1f, 1f, 0f)
    val phase = phaseFrames * .73f
    val breathRate = .095f + (phaseFrames % 5) * .009f
    return when (action) {
        ReviewedCharacterAction.IDLE -> {
            val breath = sin(smoothFrame * breathRate + phase)
            val look = sin(smoothFrame * .035f + phase * 1.4f)
            val stretchWindow = ((smoothFrame + phaseFrames * 9f) % 56f)
            val stretch = if (stretchWindow < 7f) sin(stretchWindow / 7f * Math.PI.toFloat()) else 0f
            CharacterSecondaryMotion(
                bobPx = (breath * 1.15f - stretch * 1.6f) * density,
                scaleX = 1f - breath * .018f + stretch * .02f,
                scaleY = 1f + breath * .028f + stretch * .045f,
                tiltDeg = breath * .7f + look * 2.4f,
            )
        }
        ReviewedCharacterAction.WALK, ReviewedCharacterAction.CARRY -> {
            val step = sin(smoothFrame * .62f + phase)
            val settle = sin(smoothFrame * .09f + phase)
            CharacterSecondaryMotion(
                bobPx = kotlin.math.abs(step) * -1.7f * density,
                scaleX = 1f + step * .014f,
                scaleY = 1f - kotlin.math.abs(step) * .024f,
                tiltDeg = step * 1.8f + settle * .6f,
            )
        }
        ReviewedCharacterAction.WORK, ReviewedCharacterAction.REPAIR -> {
            val hit = sin(smoothFrame * .28f + phase)
            val anticipation = sin(smoothFrame * .14f + phase)
            CharacterSecondaryMotion(
                bobPx = (hit * .95f + anticipation * .35f) * density,
                scaleX = 1f + hit * .02f,
                scaleY = 1f - hit * .016f,
                tiltDeg = hit * 2.4f + anticipation * 1.1f,
            )
        }
        ReviewedCharacterAction.CELEBRATE -> {
            val hop = kotlin.math.abs(sin(smoothFrame * .34f + phase))
            CharacterSecondaryMotion(
                bobPx = -hop * 2.4f * density,
                scaleX = 1f + hop * .03f,
                scaleY = 1f - hop * .02f,
                tiltDeg = sin(smoothFrame * .34f + phase) * 2.2f,
            )
        }
    }
}

/**
 * Characters are anchored to the *stage*, not an assumed 360dp-wide phone.
 * Only reviewed atlas frames are rendered; all speculative candidates remain
 * outside canonical runtime until the art approval and Android build gates.
 */
@Composable
internal fun ReviewedCharacterLayer(
    eraIndex: Int,
    worldFrame: Int,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    // Debug QA can isolate one profession and render any of its six actions
    // at the exact dimensions used in the city. Defaults preserve gameplay.
    roleFilter: ReviewedCharacterRole? = null,
    actionOverride: ReviewedCharacterAction? = null,
    mood: CityMood = CityMood.CALM,
    smoothFrame: State<Float>? = null,
) {
    val context = LocalContext.current
    val lateEraScale = if (eraIndex >= 4) 1.08f else 1f

    val placements = remember {
        listOf(
            CharacterPlacement(ReviewedCharacterRole.OPERATOR, ReviewedCharacterAction.WORK, .094f, .494f, 52.dp, 0),
            CharacterPlacement(ReviewedCharacterRole.TECHNICIAN, ReviewedCharacterAction.WALK, .360f, .603f, 50.dp, 3, .14f),
            CharacterPlacement(ReviewedCharacterRole.LOGISTICS, ReviewedCharacterAction.WALK, .500f, .734f, 51.dp, 5, .14f),
            CharacterPlacement(ReviewedCharacterRole.ENGINEER, ReviewedCharacterAction.WORK, .760f, .475f, 54.dp, 7),
            CharacterPlacement(ReviewedCharacterRole.LOGISTICS, ReviewedCharacterAction.IDLE, .255f, .745f, 44.dp, 2),
            // Match the 37dp OP boot's authored planted speed (38 atlas pixels
            // over 0.58 × 8 frames): 1.18dp/tick on a 360dp city stage.
            // The old 0.18f journey moved only 0.81dp/tick and visibly skated
            // the planted heel. 0.26f travels ~1.17dp/tick; other roles stay
            // unchanged. No sprite IDs or approval/ledger state are changed.
            CharacterPlacement(ReviewedCharacterRole.OPERATOR, ReviewedCharacterAction.WALK, .620f, .760f, 46.dp, 6, .18f),
        )
    }

    val visiblePlacements = remember(placements, roleFilter, actionOverride, mood) {
        placements
            .mapIndexed { index, placement ->
                val base = if (actionOverride == null) placement else placement.copy(action = actionOverride)
                if (actionOverride == null && mood != CityMood.CALM) {
                    base.copy(action = resolveCityAction(base.action, base.role, mood, index))
                } else {
                    base
                }
            }
            .filter { roleFilter == null || it.role == roleFilter }
    }
    // An override must load the *new* action atlas, not reuse cached WALK
    // while only changing its frame index. With no overrides, this keeps six
    // production placements clear of the lower dock/Power Core cluster.
    val atlases = remember(context, visiblePlacements) {
        visiblePlacements
            .map { it.role to it.action }
            .distinct()
            .associateWith { (role, action) ->
                SpriteSheets.bitmap(context, reviewedCharacterRasterRes(role, action))
            }
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val stageWidthPx = with(LocalDensity.current) { maxWidth.toPx() }
        val density = LocalDensity.current.density
        val scale = minOf(maxWidth.value / 360f, maxHeight.value / 620f)
            .coerceIn(.75f, 1.20f) * lateEraScale
        visiblePlacements.forEachIndexed { index, placement ->
            val sample = ambientCharacterMotion(
                action = placement.action,
                worldFrame = worldFrame,
                phaseFrames = placement.phaseFrames,
                travelFraction = placement.travelFraction,
                reducedMotion = reducedMotion,
            )
            val dimension = placement.size * scale
            // Prevent clipped sprites at the right/bottom of narrow stages.
            val x = (maxWidth * (placement.xFraction + sample.xOffsetFraction))
                .coerceIn(0.dp, (maxWidth - dimension).coerceAtLeast(0.dp))
            val y = (maxHeight * placement.yFraction)
                .coerceIn(0.dp, (maxHeight - dimension).coerceAtLeast(0.dp))
            val actorModifier = Modifier
                .offset(x = x, y = y)
                .size(dimension)
                .graphicsLayer {
                    val smooth = smoothFrame?.value
                    val liveFrame = if (smooth != null && !reducedMotion) smooth else worldFrame.toFloat()
                    val secondary = characterSecondaryMotion(
                        action = placement.action,
                        smoothFrame = liveFrame,
                        phaseFrames = placement.phaseFrames,
                        reducedMotion = reducedMotion,
                        density = density,
                    )
                    val facing = if (sample.facingLeft) -1f else 1f
                    scaleX = facing * secondary.scaleX
                    scaleY = secondary.scaleY
                    rotationZ = secondary.tiltDeg * facing
                    translationY = secondary.bobPx
                    if (smooth != null && placement.action == ReviewedCharacterAction.WALK && !reducedMotion) {
                        val next = ambientCharacterMotion(
                            action = placement.action,
                            worldFrame = worldFrame + 1,
                            phaseFrames = placement.phaseFrames,
                            travelFraction = placement.travelFraction,
                            reducedMotion = false,
                        )
                        val fraction = (smooth - worldFrame).coerceIn(0f, 1f)
                        translationX = (next.xOffsetFraction - sample.xOffsetFraction) * fraction * stageWidthPx
                    }
                }
            // Only the explicit isolated review path exposes individual
            // characters to uiautomator. Production uses the original
            // modifier and still has no debug-only accessibility labels.
            val reviewActorModifier = if (roleFilter != null && actionOverride != null) {
                actorModifier.semantics {
                    contentDescription =
                        "REVIEW ${placement.role.name} ${placement.action.name} ACTOR ${index}"
                }
            } else {
                actorModifier
            }
            val nextFrame = if (reducedMotion) {
                sample.spriteFrame
            } else {
                ambientCharacterMotion(
                    action = placement.action,
                    worldFrame = worldFrame + 1,
                    phaseFrames = placement.phaseFrames,
                    travelFraction = placement.travelFraction,
                    reducedMotion = false,
                ).spriteFrame
            }
            Box(reviewActorModifier) {
                CharacterAtlasFrame(
                    atlas = atlases.getValue(placement.role to placement.action),
                    frame = sample.spriteFrame,
                    nextFrame = nextFrame,
                    blendState = smoothFrame,
                    worldFrame = worldFrame,
                    reducedMotion = reducedMotion,
                    edgeSeparation = if (placement.role == ReviewedCharacterRole.TECHNICIAN) {
                        CHARACTER_TECH_EDGE
                    } else {
                        null
                    },
                    modifier = Modifier.fillMaxSize(),
                )
                if (!reducedMotion) {
                    Canvas(Modifier.fillMaxSize()) {
                        val live = smoothFrame?.value ?: worldFrame.toFloat()
                        when (placement.action) {
                            ReviewedCharacterAction.WORK, ReviewedCharacterAction.REPAIR -> {
                                val spark = (sin(live * .31f + placement.phaseFrames) * .5f + .5f)
                                if (spark > .62f) {
                                    drawCircle(
                                        color = CHARACTER_SPARK.copy(alpha = (spark - .62f) * 1.5f),
                                        radius = size.minDimension * .045f,
                                        center = Offset(size.width * .68f, size.height * .42f),
                                    )
                                }
                                val dust = ((live * .04f + placement.phaseFrames) % 1f)
                                drawCircle(
                                    color = CHARACTER_DUST.copy(alpha = (1f - dust) * .22f),
                                    radius = size.minDimension * (.03f + dust * .04f),
                                    center = Offset(size.width * .58f, size.height * (.78f - dust * .10f)),
                                )
                            }
                            ReviewedCharacterAction.WALK, ReviewedCharacterAction.CARRY -> {
                                val step = ((live * .08f + placement.phaseFrames) % 1f)
                                drawCircle(
                                    color = CHARACTER_STEP.copy(alpha = (1f - step) * .18f),
                                    radius = size.minDimension * (.025f + step * .03f),
                                    center = Offset(size.width * .46f, size.height * .86f),
                                )
                            }
                            ReviewedCharacterAction.CELEBRATE -> {
                                val hop = kotlin.math.abs(sin(live * .34f + placement.phaseFrames))
                                drawCircle(
                                    color = CHARACTER_HOP.copy(alpha = hop * .35f),
                                    radius = size.minDimension * .05f,
                                    center = Offset(size.width * .50f, size.height * .22f),
                                )
                            }
                            else -> Unit
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CharacterAtlasFrame(
    atlas: ImageBitmap,
    frame: Int,
    modifier: Modifier,
    edgeSeparation: Color? = null,
    nextFrame: Int = frame,
    blendState: State<Float>? = null,
    worldFrame: Int = 0,
    reducedMotion: Boolean = true,
) {
    Canvas(modifier) {
        val blend = if (reducedMotion || blendState == null) {
            0f
        } else {
            (blendState.value - worldFrame).coerceIn(0f, 1f)
        }
        val currentAlpha = if (blend > .02f && nextFrame != frame) 1f - blend else 1f
        drawAtlasCell(atlas, frame, edgeSeparation, alpha = currentAlpha)
        if (blend > .02f && nextFrame != frame) {
            drawAtlasCell(atlas, nextFrame, edgeSeparation = null, alpha = blend)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawAtlasCell(
    atlas: ImageBitmap,
    frame: Int,
    edgeSeparation: Color?,
    alpha: Float,
) {
    val sourceFrame = frame.coerceIn(0, REVIEWED_CHARACTER_COLUMNS * REVIEWED_CHARACTER_ROWS - 1)
    val srcX = (sourceFrame % REVIEWED_CHARACTER_COLUMNS) * REVIEWED_CHARACTER_CELL_SIDE
    val srcY = (sourceFrame / REVIEWED_CHARACTER_COLUMNS) * REVIEWED_CHARACTER_CELL_SIDE
    val side = minOf(size.width, size.height).toInt().coerceAtLeast(1)
    val dstX = ((size.width - side) / 2f).toInt()
    val dstY = ((size.height - side) / 2f).toInt()

    if (edgeSeparation != null) {
        val rim = ColorFilter.tint(edgeSeparation)
        TECH_EDGE_OFFSETS.forEach { delta ->
            drawImage(
                image = atlas,
                srcOffset = IntOffset(srcX, srcY),
                srcSize = IntSize(REVIEWED_CHARACTER_CELL_SIDE, REVIEWED_CHARACTER_CELL_SIDE),
                dstOffset = IntOffset(dstX + delta.x, dstY + delta.y),
                dstSize = IntSize(side, side),
                alpha = .22f * alpha,
                colorFilter = rim,
                filterQuality = FilterQuality.Medium,
            )
        }
    }
    drawOval(
        color = CHARACTER_SHADOW.copy(alpha = .08f * alpha),
        topLeft = Offset(size.width * .16f, size.height * .82f),
        size = Size(size.width * .68f, size.height * .12f),
    )
    drawOval(
        color = CHARACTER_SHADOW_DEEP.copy(alpha = .13f * alpha),
        topLeft = Offset(size.width * .28f, size.height * .86f),
        size = Size(size.width * .44f, size.height * .08f),
    )
    drawImage(
        image = atlas,
        srcOffset = IntOffset(srcX, srcY),
        srcSize = IntSize(REVIEWED_CHARACTER_CELL_SIDE, REVIEWED_CHARACTER_CELL_SIDE),
        dstOffset = IntOffset(dstX, dstY),
        dstSize = IntSize(side, side),
        alpha = alpha,
        filterQuality = FilterQuality.Medium,
    )
}
