package com.zerotoempire.game

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** A play-through guide in the existing dock, not a blocking tutorial screen. */
@Composable
internal fun FirstEmpireDock(vm: GameViewModel, modifier: Modifier = Modifier) {
    val state by vm.state.collectAsStateWithLifecycle()
    val haptic = rememberHapticPlayer()
    var lastGuideTap by remember { mutableStateOf<Double?>(null) }
    val stand = state.businesses.first { it.id == 0 }
    val maya = Managers.catalog.first { it.businessId == 0 }
    val firstMilestone = GameEconomy.nextMilestoneLevel(0) ?: 10
    val hasMaya = maya.businessId in state.hiredManagerIds
    if (hasMaya && stand.level > 0) {
        LaunchedEffect(vm) { vm.completeOnboarding() }
        return
    }

    val savingForMaya = !hasMaya && stand.level > 0 &&
        (stand.level >= firstMilestone || state.cash >= maya.cost)
    val goalCost = if (savingForMaya) maya.cost else stand.nextCost
    val canAfford = state.cash >= goalCost
    val shortfall = (goalCost - state.cash).coerceAtLeast(0.0)
    val portfolioRate = remember(state.businesses, state.hiredManagerIds) {
        state.businesses.sumOf(state::businessIncome)
    }
    val portfolioDepth = remember(state.businesses) { state.portfolioDepthMultiplier }
    val foregroundIncome = state.ongoingIncomePerSecond(portfolioRate, portfolioDepth)
    val baseIncome = scaledPortfolioIncome(portfolioRate, state.permanentIncomeMultiplierAtDepth(portfolioDepth))
    val tapValue = state.tapValueAtIncome(foregroundIncome)
    val funding = firstEmpireFunding(shortfall, tapValue, baseIncome)
    val fundingHint = when {
        funding.tapCount == 1 -> stringResource(R.string.first_steps_about_one_tap)
        funding.tapCount != null -> stringResource(R.string.first_steps_about_taps, funding.tapCount)
        funding.seconds != null -> stringResource(R.string.first_steps_funding_seconds, funding.seconds)
        funding.minutes != null -> stringResource(R.string.first_steps_maya_passive_minutes, funding.minutes)
        funding.earnsInForeground -> stringResource(R.string.first_steps_maya_passive_foreground)
        else -> null
    }
    val levelsToMilestone = firstMilestone - stand.level
    val milestonePrice = remember(stand, levelsToMilestone) {
        if (stand.level > 0 && levelsToMilestone > 1) BulkPurchase.cost(stand, levelsToMilestone)
        else 0.0
    }
    val showMilestoneShortcut = !savingForMaya && milestonePrice.isFinite() &&
        milestonePrice > 0.0 && state.cash >= milestonePrice
    val shop = state.businesses.firstOrNull { it.id == 1 }
    val shopVisible = shop != null && ContentUnlocks.isBusinessVisible(shop.id, state.eraLifetimeCash)
    val options = remember(
        stand, shop, shopVisible, savingForMaya, state.businesses, state.hiredManagerIds,
        state.upgradeRanks, state.prestigePoints, state.transcendenceMultiplier, baseIncome,
    ) {
        if (savingForMaya && baseIncome > 0) firstManagerInvestmentOptions(state, stand, shop?.takeIf { shopVisible }, baseIncome)
        else emptyList()
    }
    val fastTrack = if (!canAfford && baseIncome > 0) {
        bestFirstManagerInvestment(options, state.cash, shortfall, baseIncome)
    } else null
    val timeSaved = fastTrack?.secondsSaved?.let { seconds ->
        if (seconds < 60) stringResource(R.string.investment_payback_seconds, seconds.toInt())
        else stringResource(R.string.first_steps_shop_saved_minutes, (seconds / 60).toInt())
    }
    val progress = if (savingForMaya) {
        (state.cash / maya.cost).toFloat().coerceIn(0f, 1f)
    } else {
        stand.level.toFloat() / firstMilestone
    }
    val permanentMultiplier = state.permanentIncomeMultiplier
    val mayaOfflinePerMinute = remember(stand, maya, permanentMultiplier) {
        OfflineProgress.managerCashPerMinute(stand, maya, permanentMultiplier)
    }
    val title = when {
        savingForMaya -> stringResource(R.string.first_steps_recruit_maya)
        stand.level == 0 -> stringResource(R.string.first_steps_open_stand)
        else -> stringResource(R.string.first_steps_upgrade_stand)
    }
    val hint = when {
        savingForMaya && canAfford -> stringResource(R.string.first_steps_price, EmpireNumberFormat.compact(maya.cost))
        savingForMaya -> stringResource(R.string.first_steps_maya_remaining, EmpireNumberFormat.compact(shortfall))
        stand.level == 0 && canAfford -> stringResource(R.string.first_steps_price, EmpireNumberFormat.compact(goalCost))
        stand.level == 0 -> stringResource(R.string.first_steps_stand_remaining, EmpireNumberFormat.compact(shortfall))
        canAfford -> stringResource(R.string.first_steps_level_price, stand.level, firstMilestone, EmpireNumberFormat.compact(goalCost))
        else -> stringResource(R.string.first_steps_level_remaining, stand.level, firstMilestone, EmpireNumberFormat.compact(shortfall))
    }
    val milestoneFactor = (GameEconomy.milestoneMultiplier(firstMilestone) /
        GameEconomy.milestoneMultiplier(firstMilestone - 1)).toInt()
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            // A held stand button cannot become a hire or a different level quote.
            key(savingForMaya, if (savingForMaya) null else stand.level) {
                EmpirePanel(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).then(
                        if (canAfford) Modifier.clickable(role = Role.Button) {
                            if (savingForMaya) vm.hireManager(maya.businessId)
                            else vm.buyInvestmentQuote(stand.id, stand.level, 1, goalCost)
                        } else Modifier,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    accent = EmpireColors.Gold,
                    strong = true
                ) {
                    Column(Modifier.padding(horizontal = 11.dp, vertical = 7.dp)) {
                        Text(title, color = EmpireColors.GoldBright, fontSize = 13.sp, fontWeight = FontWeight.Black)
                        Text(hint, color = EmpireColors.TextSecondary, fontSize = 11.sp)
                        if (savingForMaya && mayaOfflinePerMinute > 0.0) {
                            Text(
                                stringResource(R.string.manager_offline_after_hire, EmpireNumberFormat.compact(mayaOfflinePerMinute)),
                                color = EmpireColors.Cyan,
                                fontSize = 11.sp,
                            )
                        }
                        fundingHint?.let { Text(it, color = EmpireColors.Cyan, fontSize = 11.sp) }
                        if (!savingForMaya && milestoneFactor > 1) {
                            Text(
                                stringResource(R.string.first_steps_milestone_reward, firstMilestone, milestoneFactor),
                                color = EmpireColors.Cyan,
                                fontSize = 11.sp,
                            )
                        }
                        if (stand.level > 0) {
                            Box(
                                Modifier.padding(top = 4.dp).fillMaxWidth().height(3.dp)
                                    .progressSemantics(progress)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(EmpireColors.TextSecondary.copy(alpha = .24f))
                            ) {
                                Box(Modifier.fillMaxWidth(progress).height(3.dp).background(EmpireColors.Gold))
                            }
                        }
                    }
                }
            }
            if (showMilestoneShortcut) {
                key(stand.level, levelsToMilestone) {
                    TextButton(
                        onClick = {
                            vm.buyInvestmentQuote(stand.id, stand.level, levelsToMilestone, milestonePrice)
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Text(
                            stringResource(
                                R.string.first_steps_buy_to_milestone,
                                firstMilestone, EmpireNumberFormat.compact(milestonePrice),
                            ),
                            color = EmpireColors.GoldBright,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else if (fastTrack != null && timeSaved != null) {
                val option = fastTrack.option
                val cost = EmpireNumberFormat.compact(option.cost)
                val label = when {
                    option.business.level == 0 -> stringResource(R.string.first_steps_open_shop, cost)
                    option.count > 1 -> stringResource(
                        R.string.first_steps_stand_fast_milestone,
                        option.business.level + option.count, cost,
                    )
                    option.business.id == stand.id -> stringResource(R.string.first_steps_stand_fast_upgrade, cost)
                    else -> stringResource(R.string.first_steps_shop_fast_upgrade, cost)
                }
                // A pointer held while the preferred option changes must not buy a different quote.
                key(option.business.id, option.business.level, option.count) {
                    TextButton(
                        onClick = {
                            vm.buyInvestmentQuote(option.business.id, option.business.level, option.count, option.cost)
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                label,
                                color = EmpireColors.GoldBright,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                stringResource(R.string.first_steps_shop_active_gain, EmpireNumberFormat.compact(option.baseGain)),
                                color = EmpireColors.Cyan, fontSize = 10.sp, textAlign = TextAlign.Center,
                            )
                            Text(
                                stringResource(R.string.first_steps_shop_maya_sooner, timeSaved),
                                color = EmpireColors.TextSecondary, fontSize = 10.sp, textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
        // This target always earns; it never becomes a buy or hire button as money arrives.
        Column(Modifier.weight(.52f), horizontalAlignment = Alignment.CenterHorizontally) {
            val tapReceipt = lastGuideTap?.let { amount ->
                if (amount > 0) stringResource(R.string.power_core_tap_receipt, EmpireNumberFormat.compact(amount))
                else stringResource(R.string.power_core_tap_no_change)
            }
            TextButton(
                onClick = {
                    val received = vm.tap()
                    lastGuideTap = received
                    if (received > 0) haptic(HapticFeedbackType.TextHandleMove)
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .semantics { if (tapReceipt != null) stateDescription = tapReceipt },
            ) {
                Text(
                    stringResource(R.string.first_steps_earn_per_tap, EmpireNumberFormat.compact(tapValue)),
                    color = EmpireColors.GoldBright,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                )
            }
            TextButton(onClick = vm::completeOnboarding, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.first_steps_hide), color = EmpireColors.TextSecondary, fontSize = 12.sp)
            }
        }
    }
}
