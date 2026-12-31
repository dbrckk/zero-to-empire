package com.zerotoempire.game

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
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

internal fun LazyListScope.premiumUpgradeTree(
    vm: GameViewModel,
    state: GameState,
    nodes: List<UpgradeProgressNode>,
    onEarnGems: (String) -> Unit,
    onOpenPrerequisite: (String) -> Unit,
) {
    item(key = "upgrade-tree-header") {
        val totalRanks = nodes.sumOf { it.maxRank }
        val overall = if (totalRanks > 0) nodes.sumOf { it.rank }.toFloat() / totalRanks else 1f
        val mastered = nodes.count { it.state == UpgradeNodeState.MASTERED }
        val unlockedTier = nodes.lastOrNull { it.state != UpgradeNodeState.LOCKED }?.tier ?: 1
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
                    Text(
                        stringResource(R.string.upgrades_gems, state.gems),
                        color = EmpireColors.GoldBright,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black
                    )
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

    }
    itemsIndexed(nodes, key = { _, node -> node.id }) { index, node ->
        val haptic = rememberHapticPlayer()
        val upgrade = Upgrades.catalog.first { it.id == node.id }
        val forecast = remember(
            node, state.businesses, state.hiredManagerIds, state.upgradeRanks, state.prestigePoints,
            state.transcendenceMultiplier,
        ) { UpgradeProgression.forecast(state, node) }
        val description = if (node.id == "offline") {
            val current = OfflineProgress.capHours(node.rank)
            OfflineProgress.nextCapHours(node.rank)?.let { next ->
                stringResource(R.string.upgrade_offline_cap_preview, current, next)
            } ?: stringResource(R.string.offline_cap_maxed, current)
        } else forecast?.let { preview ->
            val label = when (preview.metric) {
                UpgradeMetric.BASE_TAP -> R.string.upgrade_preview_tap
                UpgradeMetric.BASE_INCOME -> R.string.upgrade_preview_income
                UpgradeMetric.INCOME_FACTOR -> R.string.upgrade_preview_income_factor
                UpgradeMetric.LEGACY -> R.string.upgrade_preview_legacy
                UpgradeMetric.FIRST_LEGACY -> R.string.upgrade_preview_first_legacy
            }
            fun format(value: Double): String = when (preview.metric) {
                UpgradeMetric.BASE_TAP, UpgradeMetric.BASE_INCOME -> EmpireNumberFormat.money(value)
                else -> EmpireNumberFormat.decimal(value, 3)
            }
            stringResource(label, format(preview.before), format(preview.after))
        } ?: upgradeDescription(upgrade)
        val directRequirement = Upgrades.catalog.getOrNull(index - 1)
        val reachable = UpgradeProgression.actionablePrerequisite(nodes, index)
            ?.let { id -> Upgrades.catalog.firstOrNull { it.id == id } }
        Column {
            if (index > 0) UpgradeConnector(active = node.state != UpgradeNodeState.LOCKED)
            UpgradeTreeNode(
                upgradeName = upgradeName(upgrade),
                description = description,
                gemCost = upgrade.gemCost,
                node = node,
                gems = state.gems,
                onUpgrade = {
                    if (vm.buyUpgradeQuote(node.id, node.rank, upgrade.gemCost)) haptic(HapticFeedbackType.LongPress)
                },
                onEarnGems = { onEarnGems(node.id) },
                requirementName = directRequirement?.let { upgradeName(it) },
                routeName = reachable?.let { upgradeName(it) },
                onOpenPrerequisite = { reachable?.let { onOpenPrerequisite(it.id) } },
            )
        }
    }
}

@Composable
private fun UpgradeConnector(active: Boolean) {
    Box(Modifier.fillMaxWidth().height(16.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(48.dp, 16.dp)) {
            val color = if (active) EmpireColors.Cyan else Color(0xFF8FE4F0)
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
    onUpgrade: () -> Unit,
    onEarnGems: () -> Unit,
    requirementName: String?,
    routeName: String?,
    onOpenPrerequisite: () -> Unit,
) {
    val mastered = node.state == UpgradeNodeState.MASTERED
    val locked = node.state == UpgradeNodeState.LOCKED
    val canBuy = !mastered && !locked && gems >= gemCost
    val shortfall = (gemCost - gems).coerceAtLeast(0)
    val lockedInk = Color(0xFFDCE6F2)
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
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        accent = if (locked) accent.copy(alpha = .62f) else accent,
        strong = canBuy,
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
                        maxLines = 2,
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
                        if (requirementName != null) stringResource(R.string.upgrades_requires_named_rank, requirementName)
                        else stringResource(R.string.upgrades_requires_tier, (node.tier - 1).coerceAtLeast(1)),
                        color = Color(0xFFE8F0FA),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (routeName != null) {
                    TextButton(
                        onClick = onOpenPrerequisite,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Text(
                            stringResource(R.string.upgrades_open_named_prerequisite, routeName),
                            color = EmpireColors.Cyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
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
                        color = EmpireColors.TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        when {
                            mastered -> stringResource(R.string.upgrades_complete)
                            shortfall > 0 -> stringResource(R.string.upgrades_gems_progress, gems.coerceAtMost(gemCost), gemCost)
                            else -> stringResource(R.string.upgrades_cost_gems, gemCost)
                        },
                        color = when {
                            canBuy -> EmpireColors.GoldBright
                            mastered -> EmpireColors.TextSecondary
                            else -> EmpireColors.Warning
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                Spacer(Modifier.height(5.dp))
                val needsGems = !mastered && shortfall > 0
                // A pointer held while the wallet or rank changes cannot switch
                // from the free Objectives shortcut to a gem purchase.
                key(node.rank, node.state, needsGems) {
                    EmpireGoldButton(
                        text = when {
                            mastered -> stringResource(R.string.upgrades_mastered)
                            needsGems -> pluralStringResource(R.plurals.upgrades_earn_shortfall, shortfall, shortfall)
                            else -> stringResource(R.string.upgrades_invest, gemCost)
                        },
                        onClick = if (needsGems) onEarnGems else onUpgrade,
                        enabled = canBuy || needsGems,
                        modifier = Modifier.fillMaxWidth(),
                        textSize = 10,
                        minHeight = 48.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }
}
