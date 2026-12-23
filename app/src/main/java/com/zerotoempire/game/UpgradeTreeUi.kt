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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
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
    modifier: Modifier = Modifier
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
            Column(Modifier.padding(13.dp)) {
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
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                    Text(
                        stringResource(R.string.upgrades_gems, state.gems),
                        color = EmpireColors.GoldBright,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                Spacer(Modifier.height(8.dp))
                EmpireProgressBar(
                    progress = overall,
                    modifier = Modifier.fillMaxWidth(),
                    color = EmpireColors.Violet,
                    trackColor = EmpireColors.TrackEmpty,
                    height = 5.dp
                )
                Spacer(Modifier.height(5.dp))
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

        nodes.forEachIndexed { index, node ->
            if (index > 0) UpgradeConnector(active = node.state != UpgradeNodeState.LOCKED)
            val upgrade = Upgrades.catalog.first { it.id == node.id }
            UpgradeTreeNode(
                upgradeName = upgradeName(upgrade),
                description = upgradeDescription(upgrade),
                gemCost = upgrade.gemCost,
                node = node,
                gems = state.gems,
                onUpgrade = {
                    haptic(HapticFeedbackType.LongPress)
                    vm.buyUpgrade(node.id)
                }
            )
        }
    }
}

@Composable
private fun UpgradeConnector(active: Boolean) {
    Box(Modifier.fillMaxWidth().height(18.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(18.dp, 18.dp)) {
            val color = if (active) EmpireColors.Violet else EmpireColors.TextSecondary.copy(alpha = .20f)
            drawLine(
                color = color.copy(alpha = if (active) .65f else .22f),
                start = Offset(size.width / 2f, 0f),
                end = Offset(size.width / 2f, size.height),
                strokeWidth = if (active) 4f else 2f
            )
            drawCircle(
                color = color,
                radius = if (active) 5f else 3f,
                center = Offset(size.width / 2f, size.height / 2f)
            )
        }
    }
}

@Composable
private fun UpgradeTreeNode(
    upgradeName: String,
    description: String,
    gemCost: Int,
    node: UpgradeProgressNode,
    gems: Int,
    onUpgrade: () -> Unit
) {
    val mastered = node.state == UpgradeNodeState.MASTERED
    val locked = node.state == UpgradeNodeState.LOCKED
    val canBuy = !mastered && !locked && gems >= gemCost
    val shortfall = (gemCost - gems).coerceAtLeast(0)
    val accent = when (node.state) {
        UpgradeNodeState.MASTERED -> EmpireColors.Cyan
        UpgradeNodeState.IN_PROGRESS -> EmpireColors.Violet
        UpgradeNodeState.AVAILABLE -> EmpireColors.Gold
        UpgradeNodeState.LOCKED -> EmpireColors.TextSecondary
    }
    val status = when (node.state) {
        UpgradeNodeState.MASTERED -> stringResource(R.string.upgrades_mastered)
        UpgradeNodeState.IN_PROGRESS -> stringResource(R.string.upgrades_in_development)
        UpgradeNodeState.AVAILABLE -> stringResource(R.string.upgrades_available)
        UpgradeNodeState.LOCKED -> stringResource(R.string.upgrades_locked)
    }

    EmpirePanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        accent = if (locked) accent.copy(alpha = .25f) else accent,
        strong = canBuy,
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(38.dp)
                        .background(accent.copy(alpha = .14f), CircleShape)
                        .border(1.dp, accent.copy(alpha = .45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (mastered) "✓" else "${node.tier}",
                        color = accent,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                Spacer(Modifier.size(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.upgrades_node_tier, node.tier, status),
                        color = accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = .8.sp
                    )
                    Text(
                        upgradeName,
                        color = if (locked) EmpireColors.TextPrimary.copy(alpha = .84f) else EmpireColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        description,
                        color = if (locked) EmpireColors.TextSecondary.copy(alpha = .96f) else EmpireColors.TextSecondary,
                        fontSize = 11.sp,
                        maxLines = if (locked) 1 else 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (locked) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(R.string.upgrades_invest_tier, (node.tier - 1).coerceAtLeast(1)),
                        color = EmpireColors.TextPrimary.copy(alpha = .82f),
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                    )
                }
            }

            if (!locked) {
                Spacer(Modifier.height(8.dp))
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
                    height = 5.dp
                )
                Spacer(Modifier.height(5.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.upgrades_rank, node.rank, node.maxRank),
                        color = EmpireColors.TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        when {
                            mastered -> stringResource(R.string.upgrades_complete)
                            shortfall > 0 -> stringResource(R.string.upgrades_need_gems, shortfall)
                            else -> stringResource(R.string.upgrades_cost_gems, gemCost)
                        },
                        color = when {
                            canBuy -> EmpireColors.GoldBright
                            mastered -> EmpireColors.TextSecondary
                            else -> EmpireColors.Warning
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                Spacer(Modifier.height(7.dp))
                EmpireGoldButton(
                    text = when {
                        mastered -> stringResource(R.string.upgrades_mastered)
                        else -> stringResource(R.string.upgrades_invest, gemCost)
                    },
                    onClick = onUpgrade,
                    enabled = canBuy,
                    modifier = Modifier.fillMaxWidth(),
                    textSize = 11,
                )
            }
        }
    }
}
