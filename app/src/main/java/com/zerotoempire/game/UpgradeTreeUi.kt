package com.zerotoempire.game

import androidx.compose.ui.res.stringResource
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun PremiumUpgradeTree(
    vm: GameViewModel,
    state: GameState,
    modifier: Modifier = Modifier,
    onOpenStore: () -> Unit = {},
) {
    val nodes = UpgradeProgression.nodes(state)
    val haptic = rememberHapticPlayer()
    val overall = UpgradeProgression.overallProgress(state)
    val mastered = UpgradeProgression.masteredCount(state)
    val unlockedTier = UpgradeProgression.unlockedTier(state)

    Column(modifier, verticalArrangement = Arrangement.spacedBy(0.dp)) {
        EmpirePanel(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            accent = EmpireColors.Violet,
            strong = true,
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.upgrades_lab),
                            color = EmpireColors.Violet,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.7.sp
                        )
                        Text(
                            stringResource(R.string.upgrades_tree),
                            color = EmpireColors.TextPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        MetaSprite(MetaSpriteKind.GEM, 16.dp)
                        Text(
                            stringResource(R.string.upgrades_gems, state.gems),
                            color = EmpireColors.Violet,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
                Spacer(Modifier.height(5.dp))
                EmpireProgressBar(
                    progress = overall,
                    modifier = Modifier.fillMaxWidth(),
                    color = EmpireColors.Violet,
                    trackColor = EmpireColors.TrackEmpty,
                    height = 4.dp
                )
                Spacer(Modifier.height(3.dp))
                Row(Modifier.fillMaxWidth()) {
                    Text(
                        stringResource(R.string.upgrades_tier, unlockedTier, UpgradeProgression.TIER_COUNT),
                        color = EmpireColors.Cyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        stringResource(R.string.upgrades_mastered_progress, mastered, nodes.size, (overall * 100).toInt()),
                        color = EmpireColors.TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        val firstStoreIndex = nodes.indexOfFirst { node ->
            val upgrade = Upgrades.catalog.first { it.id == node.id }
            node.state != UpgradeNodeState.LOCKED &&
                node.state != UpgradeNodeState.MASTERED &&
                state.gems < upgrade.gemCost
        }
        nodes.forEachIndexed { index, node ->
            if (index > 0) UpgradeConnector(active = node.state != UpgradeNodeState.LOCKED)
            val upgrade = Upgrades.catalog.first { it.id == node.id }
            UpgradeTreeNode(
                upgradeName = upgradeName(upgrade),
                description = upgradeDescription(upgrade),
                gemCost = upgrade.gemCost,
                node = node,
                gems = state.gems,
                showStoreCta = index == firstStoreIndex,
                onUpgrade = {
                    haptic(HapticFeedbackType.LongPress)
                    vm.buyUpgrade(node.id)
                },
                onOpenStore = onOpenStore,
            )
        }
    }
}

@Composable
private fun UpgradeConnector(active: Boolean) {
    Box(Modifier.fillMaxWidth().height(16.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(48.dp, 16.dp)) {
            val color = if (active) EmpireColors.Cyan else Color(0xFF8FE4F0)
            if (active) {
                drawLine(
                    color = EmpireColors.Cyan.copy(alpha = .28f),
                    start = Offset(size.width / 2f, 0f),
                    end = Offset(size.width / 2f, size.height),
                    strokeWidth = 11f,
                )
            }
            drawLine(
                color = color.copy(alpha = if (active) .98f else .95f),
                start = Offset(size.width / 2f, 0f),
                end = Offset(size.width / 2f, size.height),
                strokeWidth = if (active) 6.5f else 5.5f,
                pathEffect = if (active) null else PathEffect.dashPathEffect(floatArrayOf(9f, 4f), 0f),
            )
            drawCircle(
                color = if (active) EmpireColors.GoldBright else color,
                radius = if (active) 7.5f else 6.5f,
                center = Offset(size.width / 2f, size.height / 2f)
            )
            // Downward chevron makes the unlock direction explicit on both states.
            val cx = size.width / 2f
            val cy = size.height * .82f
            val chevron = Color(0xFF0A1627)
            drawLine(chevron, Offset(cx - 7f, cy - 4f), Offset(cx, cy + 3f), strokeWidth = 3.4f, cap = StrokeCap.Round)
            drawLine(chevron, Offset(cx + 7f, cy - 4f), Offset(cx, cy + 3f), strokeWidth = 3.4f, cap = StrokeCap.Round)
        }
    }
}

@Composable
internal fun UpgradeLockGlyph(modifier: Modifier = Modifier, color: Color = Color(0xFFC7D5E8)) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawRoundRect(
            color = color,
            topLeft = Offset(w * .16f, h * .44f),
            size = Size(w * .68f, h * .46f),
            cornerRadius = CornerRadius(w * .12f),
        )
        drawArc(
            color = color,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * .29f, h * .10f),
            size = Size(w * .42f, h * .56f),
            style = Stroke(width = w * .12f, cap = StrokeCap.Round),
        )
        drawCircle(Color(0xFF0D192B), w * .075f, Offset(w * .5f, h * .64f))
    }
}

@Composable
private fun UpgradeTreeNode(
    upgradeName: String,
    description: String,
    gemCost: Int,
    node: UpgradeProgressNode,
    gems: Int,
    showStoreCta: Boolean,
    onUpgrade: () -> Unit,
    onOpenStore: () -> Unit,
) {
    val mastered = node.state == UpgradeNodeState.MASTERED
    val locked = node.state == UpgradeNodeState.LOCKED
    val canBuy = !mastered && !locked && gems >= gemCost
    val shortfall = (gemCost - gems).coerceAtLeast(0)
    val lockedInk = Color(0xFFDCE6F2)
    val reduced = MotionQuality.reducedMotion(LocalContext.current)
    val pulse = if (canBuy && !reduced) {
        val transition = rememberInfiniteTransition(label = "upgrade-afford-pulse")
        val value by transition.animateFloat(
            initialValue = .96f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
            label = "upgrade-afford",
        )
        value
    } else {
        1f
    }
    val accent = when (node.state) {
        UpgradeNodeState.MASTERED -> EmpireColors.Cyan
        UpgradeNodeState.IN_PROGRESS -> EmpireColors.Violet
        UpgradeNodeState.AVAILABLE -> EmpireColors.Gold
        UpgradeNodeState.LOCKED -> lockedInk
    }
    val status = when (node.state) {
        UpgradeNodeState.MASTERED -> stringResource(R.string.upgrades_mastered)
        UpgradeNodeState.IN_PROGRESS -> stringResource(R.string.upgrades_in_development)
        UpgradeNodeState.AVAILABLE -> stringResource(R.string.upgrades_available)
        UpgradeNodeState.LOCKED -> stringResource(R.string.upgrades_locked)
    }

    EmpirePanel(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pulse
                scaleY = pulse
            },
        shape = RoundedCornerShape(20.dp),
        accent = if (locked) accent.copy(alpha = .62f) else if (canBuy) EmpireColors.GoldBright else accent,
        strong = canBuy || mastered,
    ) {
        Column(Modifier.padding(horizontal = 11.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(32.dp)
                        .background(accent.copy(alpha = if (locked) .16f else .14f), CircleShape)
                        .border(if (locked) 1.5.dp else 1.dp, accent.copy(alpha = if (locked) .78f else .45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (locked) {
                        UpgradeLockGlyph(Modifier.size(16.dp), color = lockedInk)
                    } else {
                        Text(
                            if (mastered) "✓" else "${node.tier}",
                            color = accent,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
                Spacer(Modifier.size(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.upgrades_node_tier, node.tier, status),
                        color = if (locked) lockedInk else accent,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = .7.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        upgradeName,
                        color = if (locked) Color(0xFFF0F5FC) else EmpireColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        description,
                        color = if (locked) Color(0xFFDDE7F4) else EmpireColors.TextSecondary,
                        fontSize = if (locked) 10.5.sp else 10.5.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (locked) {
                Spacer(Modifier.height(4.dp))
                Row(
                    Modifier.fillMaxWidth().padding(start = 1.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    UpgradeLockGlyph(Modifier.size(12.dp), color = Color(0xFFE8F0FA))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        stringResource(R.string.upgrades_requires_tier, (node.tier - 1).coerceAtLeast(1)),
                        color = Color(0xFFE8F0FA),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (!locked) {
                Spacer(Modifier.height(5.dp))
                val context = LocalContext.current
                val animatedProgress by animateFloatAsState(
                    targetValue = node.progress.coerceIn(0f, 1f),
                    animationSpec = tween(durationMillis = MotionQuality.animationDuration(context, 420)),
                    label = "upgrade-progress",
                )
                EmpireProgressBar(
                    progress = animatedProgress,
                    modifier = Modifier.fillMaxWidth(),
                    color = accent,
                    trackColor = EmpireColors.TrackEmpty,
                    height = 4.dp
                )
                Spacer(Modifier.height(3.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.upgrades_rank, node.rank, node.maxRank),
                        color = EmpireColors.Cyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black
                    )
                    Spacer(Modifier.weight(1f))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (!mastered) MetaSprite(MetaSpriteKind.GEM, 14.dp)
                        Text(
                            when {
                                mastered -> stringResource(R.string.upgrades_complete)
                                shortfall > 0 -> stringResource(R.string.upgrades_need_gems, gemCost)
                                else -> stringResource(R.string.upgrades_cost_gems, gemCost)
                            },
                            color = when {
                                canBuy -> EmpireColors.GoldBright
                                mastered -> EmpireColors.TextSecondary
                                else -> EmpireColors.Warning
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
                Spacer(Modifier.height(5.dp))
                val needsGems = !mastered && shortfall > 0
                val openStore = needsGems && showStoreCta
                EmpireGoldButton(
                    text = when {
                        mastered -> stringResource(R.string.upgrades_mastered)
                        openStore -> stringResource(R.string.upgrades_open_store)
                        needsGems -> stringResource(R.string.upgrades_need_gems, gemCost)
                        else -> stringResource(R.string.upgrades_invest, gemCost)
                    },
                    onClick = if (openStore) onOpenStore else onUpgrade,
                    enabled = canBuy || openStore,
                    modifier = Modifier.fillMaxWidth(),
                    textSize = 10,
                    minHeight = 38.dp,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                    textColor = null,
                    leading = if (openStore) {
                        { MetaSprite(MetaSpriteKind.STORE, 14.dp) }
                    } else null,
                )
            }
        }
    }
}
