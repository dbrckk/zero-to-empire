package com.zerotoempire.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

enum class GoldenOrbKind { CASH_SURGE, PROFIT_BOOST, GEM_DROP }

data class GoldenOrb(
    val id: Int,
    val kind: GoldenOrbKind,
    val spot: Int,
)

internal const val GOLDEN_ORB_SPOT_COUNT = 4

internal fun goldenOrbVerticalFraction(spot: Int): Float =
    when (spot.mod(GOLDEN_ORB_SPOT_COUNT)) {
        0 -> .365f
        1 -> .485f
        2 -> .605f
        else -> .725f
    }

data class GoldenOrbReward(
    val kind: GoldenOrbKind,
    val amount: Double = 0.0,
    val gems: Int = 0,
    val minutes: Int = 0,
    val spot: Int = 0,
)

/** Orbe dorée temporaire : récompense le jeu actif (cash, boost ou gemmes). */
@Composable
internal fun GoldenOrbOverlay(
    orb: GoldenOrb?,
    reward: GoldenOrbReward?,
    onClaim: (Int) -> Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val clock = LocalCityClock.current
    val haptic = rememberHapticPlayer()
    val desc = stringResource(R.string.golden_orb_desc)

    BoxWithConstraints(modifier.fillMaxSize()) {
        if (orb != null) {
            val orbY = goldenOrbVerticalFraction(orb.spot)
            val orbSize = (maxWidth * .18f).coerceIn(58.dp, 78.dp)
            val effect = when (orb.kind) {
                GoldenOrbKind.CASH_SURGE -> CanonicalFx.INCOME_PICKUP_SPARKLE
                GoldenOrbKind.PROFIT_BOOST -> CanonicalFx.WARM_ENERGY_PULSE
                GoldenOrbKind.GEM_DROP -> CanonicalFx.CYAN_ENERGY_PULSE
            }
            val accent = when (orb.kind) {
                GoldenOrbKind.CASH_SURGE -> EmpireColors.GoldBright
                GoldenOrbKind.PROFIT_BOOST -> EmpireColors.Gold
                GoldenOrbKind.GEM_DROP -> EmpireColors.Cyan
            }
            val sheet = remember(effect) { SpriteSheets.bitmap(context, canonicalFxRasterRes(effect)) }
            Column(
                modifier = Modifier
                    .offset(
                        x = ((maxWidth - orbSize) / 2).coerceIn(0.dp, (maxWidth - orbSize).coerceAtLeast(0.dp)),
                        y = (maxHeight * orbY - orbSize / 2).coerceIn(0.dp, (maxHeight - orbSize).coerceAtLeast(0.dp)),
                    )
                    .clickable(role = Role.Button) {
                        if (onClaim(orb.id)) {
                            haptic(HapticFeedbackType.LongPress)
                            GameSfxBus.play(PremiumSfxCue.REWARD, .9f)
                        }
                    }
                    .semantics(mergeDescendants = true) { contentDescription = desc },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(orbSize), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val frame = clock?.worldFrame?.value ?: 0
                        val pulse = .5f + .5f * kotlin.math.sin(frame * .16f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    accent.copy(alpha = .50f + .25f * pulse),
                                    accent.copy(alpha = .14f),
                                    Color.Transparent,
                                ),
                                center = center,
                                radius = size.minDimension * .55f,
                            ),
                            radius = size.minDimension * .55f,
                            center = center,
                        )
                        drawCircle(
                            color = accent.copy(alpha = .78f),
                            radius = size.minDimension * .19f,
                            center = center,
                            style = Stroke(width = size.minDimension * .05f),
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = .55f + .25f * pulse),
                            radius = size.minDimension * .07f,
                            center = center,
                        )
                        val progress = (frame % 32) / 32f
                        val frameIndex = canonicalFxFrameIndex(progress)
                        val fw = sheet.width / 4
                        val fh = sheet.height / 2
                        val src = IntOffset((frameIndex % 4) * fw, (frameIndex / 4) * fh)
                        val side = (size.minDimension * (1.05f + .15f * pulse)).roundToInt()
                        drawImage(
                            image = sheet,
                            srcOffset = src,
                            srcSize = IntSize(fw, fh),
                            dstOffset = IntOffset(
                                ((size.width - side) / 2f).roundToInt(),
                                ((size.height - side) / 2f).roundToInt(),
                            ),
                            dstSize = IntSize(side, side),
                            alpha = .92f,
                            filterQuality = FilterQuality.High,
                        )
                    }
                }
                EmpirePanel(
                    modifier = Modifier,
                    shape = RoundedCornerShape(8.dp),
                    accent = accent,
                ) {
                    Text(
                        stringResource(R.string.golden_orb_tap),
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        color = accent,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
            }
        }

        if (reward != null) {
            val rewardText = when (reward.kind) {
                GoldenOrbKind.CASH_SURGE -> if (reward.amount > 0) {
                    stringResource(R.string.golden_orb_cash, moneyV2(reward.amount))
                } else {
                    stringResource(R.string.golden_orb_cash_full)
                }
                GoldenOrbKind.PROFIT_BOOST -> stringResource(R.string.golden_orb_boost, reward.minutes)
                GoldenOrbKind.GEM_DROP -> if (reward.gems > 0) {
                    stringResource(R.string.golden_orb_gems, reward.gems)
                } else {
                    stringResource(R.string.golden_orb_gems_full)
                }
            }
            val orbY = goldenOrbVerticalFraction(reward.spot)
            val receiptOffset = (maxHeight * orbY - 20.dp)
                .coerceIn(0.dp, (maxHeight - 60.dp).coerceAtLeast(0.dp))
            EmpirePanel(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = receiptOffset)
                    .padding(horizontal = 12.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                shape = RoundedCornerShape(14.dp),
                accent = if (reward.kind == GoldenOrbKind.GEM_DROP) EmpireColors.Cyan else EmpireColors.Gold,
                strong = true,
            ) {
                Text(
                    rewardText,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    color = EmpireColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                )
            }
        }
    }
}
