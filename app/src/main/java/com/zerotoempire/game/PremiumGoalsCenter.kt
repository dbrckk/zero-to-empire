package com.zerotoempire.game

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import java.text.NumberFormat

internal enum class MissionRoute { CORE, DISTRICTS, MANAGERS, ASCENSION }

private fun Mission.nextAction(): Pair<MissionRoute, Int>? = when (id.substringBefore('_')) {
    "tap" -> MissionRoute.CORE to R.string.goals_action_core
    "buy", "levels" -> MissionRoute.DISTRICTS to R.string.goals_action_districts
    "hired" -> MissionRoute.MANAGERS to R.string.goals_action_managers
    "prestige" -> MissionRoute.ASCENSION to R.string.goals_action_ascension
    else -> null // Accumulation and era objectives don't have a single required action.
}

@Composable
private fun UpgradeGemTargetCard(
    target: Upgrade,
    gems: Int,
    readyGems: Int,
    onCollect: () -> Unit,
    onReturn: () -> Unit,
    onStop: () -> Unit,
) {
    val missing = (target.gemCost - gems).coerceAtLeast(0)
    EmpirePanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        accent = EmpireColors.Violet,
    ) {
        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                stringResource(R.string.goals_upgrade_target, upgradeName(target)),
                color = EmpireColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Black,
            )
            Text(
                if (missing > 0) pluralStringResource(R.plurals.goals_upgrade_missing_gems, missing, missing)
                else stringResource(R.string.goals_upgrade_enough_gems),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = if (missing > 0) EmpireColors.TextSecondary else EmpireColors.Cyan,
                fontSize = 12.sp,
            )
            EmpireProgressBar(
                progress = gems.coerceIn(0, target.gemCost).toFloat() / target.gemCost.coerceAtLeast(1),
                accessibilityLabel = stringResource(R.string.goals_upgrade_target, upgradeName(target)),
                modifier = Modifier.fillMaxWidth(),
                color = if (missing > 0) EmpireColors.Violet else EmpireColors.Cyan,
                trackColor = EmpireColors.TrackEmpty,
                height = 4.dp,
            )
            if (missing > 0 && readyGems > 0) {
                Text(
                    pluralStringResource(R.plurals.goals_upgrade_ready_gems, readyGems, readyGems),
                    color = EmpireColors.GoldBright, fontSize = 11.sp,
                )
                EmpireGoldButton(
                    text = pluralStringResource(R.plurals.goals_upgrade_collect_gems, readyGems, readyGems),
                    onClick = onCollect,
                    modifier = Modifier.fillMaxWidth(),
                    textSize = 11,
                    maxTextLines = 2,
                )
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onReturn, modifier = Modifier.weight(1.6f).heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.goals_upgrade_return), color = EmpireColors.Cyan, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = onStop, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.goals_upgrade_stop), color = EmpireColors.TextSecondary)
                }
            }
        }
    }
}

/**
 * A career record survives Ascension, but the next record must be reached
 * from this run's total. No wallet balance or temporary multiplier is used.
 */
@Composable
private fun EarnMissionReadout(mission: Mission, state: GameState) {
    val permanent = state.permanentIncomeMultiplier
    val currentRate = remember(state.businesses, state.hiredManagerIds, permanent) {
        baseInvestmentInGameRate(state)
    }
    val offlineRate = remember(state.businesses, state.hiredManagerIds, permanent) {
        OfflineProgress.cashAtRate(state.automatedBaseIncomePerSecond, 1.0)
    }
    val remaining = (mission.target - state.lifetimeCash).coerceAtLeast(0.0)
    val inGameEta = if (currentRate > 0.0) investmentDuration(remaining / currentRate) else null
    val offlineCap = OfflineProgress.capHours(state.upgradeRanks["offline"] ?: 0) * 3600.0
    val offlineEta = if (offlineRate > 0.0) {
        (remaining / offlineRate).takeIf { it <= offlineCap }?.let { investmentDuration(it) }
    } else null
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (state.allTimeCash > state.lifetimeCash) {
            Text(
                stringResource(R.string.goals_earn_current_run_needed, EmpireNumberFormat.money(remaining)),
                color = EmpireColors.TextSecondary, fontSize = 11.sp,
            )
        }
        if (inGameEta != null) {
            Text(
                stringResource(R.string.goals_earn_open_game_eta, inGameEta),
                color = EmpireColors.TextPrimary, fontSize = 11.sp,
            )
        }
        if (offlineEta != null) {
            Text(
                stringResource(R.string.goals_earn_next_return_eta, offlineEta),
                color = EmpireColors.TextSecondary, fontSize = 11.sp,
            )
        } else if (offlineRate > 0.0 && remaining / offlineRate > offlineCap) {
            Text(
                stringResource(
                    R.string.goals_earn_next_return_cap,
                    EmpireNumberFormat.money(offlineRate * offlineCap),
                ),
                color = EmpireColors.TextSecondary, fontSize = 11.sp,
            )
        }
    }
}

@Composable
internal fun PremiumGoalsCenter(
    vm: GameViewModel,
    campaignDate: LocalDate,
    modifier: Modifier = Modifier,
    onOpenMission: ((MissionRoute, String?) -> Unit)? = null,
    gemTarget: Upgrade? = null,
    onReturnToUpgrade: () -> Unit = {},
    onStopTrackingUpgrade: () -> Unit = {},
    offlineMissionFocusId: String? = null,
    resumedInvestmentMissionId: String? = null,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val meta by vm.meta.collectAsStateWithLifecycle()
    val haptic = rememberHapticPlayer()
    val offlineReport by vm.lastOfflineReport.collectAsStateWithLifecycle()
    val openOfflineReceipt by vm.offlineReceipt.collectAsStateWithLifecycle()
    var reviewedOfflineReport by remember { mutableStateOf<OfflineReport?>(null) }
    if (openOfflineReceipt == null && offlineReport != null) {
        reviewedOfflineReport?.let { report -> OfflineReportDialog(report) { reviewedOfflineReport = null } }
    }
    LaunchedEffect(openOfflineReceipt, offlineReport) {
        // A fresh live receipt or save replacement takes precedence over history.
        if (openOfflineReceipt != null || offlineReport == null) reviewedOfflineReport = null
    }
    val campaignDay = campaignDate.toEpochDay()
    val activeStreak = meta.activeStreakOn(campaignDay)
    val dailyOffer = dailyRewardOffer(meta, state.gems, campaignDay)
    var quickDailyClaim by rememberSaveable { mutableStateOf<Long?>(null) }
    // Use the same render snapshot for the wallet, completed goals and preview.
    val missions = Progression.missions(state, meta)
    val achievements = Progression.achievements(state, meta)
    val bundle = readyGoalBundle(missions, achievements, ChallengeRotation.current(state, meta, campaignDate))
    val collectible = bundle.fittingWallet(state.gems)
    val partialCampaign = collectible.count < bundle.count
    var showCompletedMissions by rememberSaveable { mutableStateOf(false) }
    val readyMissions = missions.filter { it.completed && !it.claimed }
    // A linked return stays on its exact task, even if new rewards came in.
    // The last offline receipt takes priority when the player opens it explicitly.
    val receiptMission = missions.firstOrNull { it.id == offlineMissionFocusId && !it.claimed }
    val investmentMission = missions.firstOrNull { it.id == resumedInvestmentMissionId && !it.claimed }
    val returnMission = receiptMission ?: investmentMission
    val nextMission = returnMission ?: nextCampaignMission(missions, state.gems)
    val visibleMissions = missions
        .filter { it.id != nextMission?.id && (showCompletedMissions || !it.claimed) }
        .sortedBy { mission ->
            when {
                mission.completed && !mission.claimed -> 0
                !mission.claimed -> 1
                else -> 2
            }
        }
    val visibleAchievements = achievements.sortedBy { achievement ->
        when {
            achievement.unlocked && !achievement.claimed -> 0
            !achievement.claimed -> 1
            else -> 2
        }
    }
    val missionDone = missions.count { it.claimed }
    val missionReady = readyMissions.size
    val achievementDone = achievements.count { it.claimed }
    val readyAchievements = achievements.filter { it.unlocked && !it.claimed }
    val achievementReady = readyAchievements.size
    val missionTotal = goalRewardTotal(readyMissions.map { it.rewardGems })
    val achievementTotal = goalRewardTotal(readyAchievements.map { it.rewardGems })
    val pastWeekly = remember(meta.unclaimedPastChallengeIds, meta.claimedChallengeIds) {
        ChallengeRotation.pastRewards(meta)
    }
    val pastWeeklyQuote = remember(pastWeekly, state.gems) {
        ChallengeRotation.pastRewardQuote(pastWeekly, state.gems)
    }
    val pastWeeklyTotal = goalRewardTotal(pastWeekly.map { it.second })
    val pastWeeklyPayable = goalRewardTotal(pastWeeklyQuote.map { it.second })
    val dynasty = DynastyProgression.status(state, meta)

    val missionFocus: @Composable () -> Unit = {
        if (nextMission != null) {
            val rewardReady = nextMission.completed
            val claimable = rewardReady && goalRewardFitsWallet(state.gems, nextMission.rewardGems.toLong())
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(when {
                        rewardReady -> R.string.goals_focus_reward
                        receiptMission == null && investmentMission != null -> R.string.goals_focus_resumed_mission
                        else -> R.string.goals_focus_next
                    }),
                    color = if (claimable) EmpireColors.GoldBright else EmpireColors.Cyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp,
                )
                PremiumGoalCard(
                    title = missionTitle(nextMission),
                    subtitle = stringResource(R.string.goals_reward_gems, nextMission.rewardGems),
                    progress = nextMission.fraction,
                    stateLabel = if (rewardReady) stringResource(
                        if (claimable) R.string.goals_claim else R.string.goals_wallet_short,
                    ) else null,
                    progressNote = if (rewardReady) null else missionProgressNote(nextMission),
                    enabled = claimable,
                    accent = if (claimable) EmpireColors.Gold else EmpireColors.Cyan,
                    maxTitleLines = 2,
                    onClick = {
                        if (vm.claimMission(nextMission.id)) haptic(HapticFeedbackType.LongPress)
                    },
                )
                if (!rewardReady && nextMission.id.startsWith("earn_")) {
                    EarnMissionReadout(nextMission, state)
                }
                if (!rewardReady && onOpenMission != null) {
                    nextMission.nextAction()?.let { (route, label) ->
                        TextButton(
                            onClick = { onOpenMission(route, nextMission.id) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(label), color = EmpireColors.Cyan, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (missionReady > 1 && goalRewardFitsWallet(state.gems, missionTotal)) {
                    EmpireGoldButton(
                        text = stringResource(
                            R.string.goals_claim_all_count, missionReady,
                            missionTotal,
                        ),
                        onClick = {
                            if (vm.claimAllMissions(readyMissions.map { it.id to it.rewardGems }) > 0) haptic(HapticFeedbackType.LongPress)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        textSize = 11,
                        maxTextLines = 2,
                    )
                }
            }
        }
    }

    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 10.dp, 16.dp, 148.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            val compact = compactGoalLayout()
            val heading: @Composable (Modifier) -> Unit = { layout ->
                Column(layout) {
                    Text(stringResource(R.string.goals_title), color = EmpireColors.TextPrimary, fontSize = 25.sp, fontWeight = FontWeight.Black)
                    Text(stringResource(R.string.goals_subtitle), color = EmpireColors.TextSecondary, fontSize = 11.sp)
                }
            }
            if (compact) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    heading(Modifier.fillMaxWidth())
                    ViralShareChip(state, meta, compact = true)
                }
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    heading(Modifier.weight(1f))
                    ViralShareChip(state, meta, compact = true)
                }
            }
        }

        // A daily shortcut must not compete with a deliberately opened objective.
        if (returnMission == null && gemTarget == null &&
            (dailyOffer?.claimable == true || quickDailyClaim == campaignDay)
        ) {
            item(key = "daily-drop-shortcut") {
                val offer = dailyOffer?.takeIf { it.claimable }
                if (offer != null) {
                    val reward = offer.reward
                    val label = if (reward.multiplierMinutes > 0) {
                        stringResource(R.string.goals_daily_quick_boost, reward.gems, reward.multiplierMinutes)
                    } else {
                        stringResource(R.string.goals_daily_quick, reward.gems)
                    }
                    EmpireGoldButton(
                        text = label,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        maxTextLines = 2,
                        textSize = 11,
                        onClick = {
                            if (vm.claimDailyQuote(campaignDay, offer) != null) {
                                quickDailyClaim = campaignDay
                                haptic(HapticFeedbackType.LongPress)
                            }
                        },
                    )
                } else if (meta.lastDailyClaimEpochDay == campaignDay) {
                    val next = LoginCalendar.rewardFor(meta.nextDailyStreakOn(campaignDay + 1L))
                    Text(
                        text = stringResource(R.string.goals_daily_done) + " " + if (next.multiplierMinutes > 0) {
                            stringResource(R.string.goals_daily_tomorrow_boost, next.gems, next.multiplierMinutes)
                        } else {
                            stringResource(R.string.goals_daily_tomorrow, next.gems)
                        },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).semantics {
                            liveRegion = LiveRegionMode.Polite
                        },
                        color = EmpireColors.Cyan,
                        fontSize = 12.sp,
                    )
                }
            }
        }

        if (returnMission != null) {
            item(key = "mission-focus", content = { missionFocus() })
        }

        if (gemTarget != null) {
            item(key = "upgrade-gem-target") {
                val funding = upgradeFundingQuote(bundle, pastWeekly, state.gems)
                UpgradeGemTargetCard(
                    target = gemTarget,
                    gems = state.gems,
                    readyGems = funding.gems,
                    onCollect = {
                        if (vm.claimTrackedUpgradeFunding(funding)) haptic(HapticFeedbackType.LongPress)
                    },
                    onReturn = onReturnToUpgrade,
                    onStop = onStopTrackingUpgrade,
                )
            }
        }

        if (bundle.hasMultipleCategories && collectible.count > 0) {
            item(key = "claim-ready-campaign") {
                key(collectible.ascensionRewardLoss()) {
                    EmpireGoldButton(
                        text = stringResource(
                            if (partialCampaign) R.string.goals_collect_fitting else R.string.goals_collect_categories,
                            collectible.count, collectible.gemTotal,
                        ),
                        onClick = { if (vm.claimAllGoals(collectible) > 0) haptic(HapticFeedbackType.LongPress) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        textSize = 11,
                        maxTextLines = 2,
                    )
                }
            }
        }

        if (partialCampaign) {
            item(key = "reward-wallet-capacity") {
                Text(
                    if (bundle.hasMultipleCategories && collectible.count > 0) {
                        stringResource(R.string.goals_collect_fitting_pending, bundle.gemTotal - collectible.gemTotal)
                    } else {
                        stringResource(R.string.goals_wallet_capacity)
                    },
                    color = EmpireColors.TextSecondary,
                    modifier = Modifier.padding(vertical = 4.dp),
                    fontSize = 12.sp,
                )
            }
        }

        if (pastWeekly.isNotEmpty()) {
            item(key = "past-weekly-rewards") {
                EmpirePanel(modifier = Modifier.fillMaxWidth(), accent = EmpireColors.Gold) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            stringResource(R.string.goals_past_weekly_title),
                            color = EmpireColors.TextPrimary,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            stringResource(R.string.goals_past_weekly_saved, pastWeeklyTotal),
                            color = EmpireColors.TextSecondary,
                            fontSize = 12.sp,
                        )
                        if (pastWeeklyQuote.isNotEmpty()) {
                            EmpireGoldButton(
                                text = stringResource(R.string.goals_past_weekly_claim, pastWeeklyPayable),
                                onClick = {
                                    if (vm.claimPastWeeklyRewards(pastWeeklyQuote) > 0) {
                                        haptic(HapticFeedbackType.LongPress)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                maxTextLines = 2,
                            )
                        } else {
                            Text(
                                stringResource(R.string.goals_wallet_capacity),
                                color = EmpireColors.TextSecondary,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }
        }

        if (nextMission != null && returnMission == null) {
            item(key = "mission-focus", content = { missionFocus() })
        }

        item { PremiumProgressionStrip(state) }

        item {
            EmpirePanel(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                accent = EmpireColors.Cyan,
                strong = true,
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.goals_campaign_status), color = EmpireColors.Cyan, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 1.4.sp)
                            Spacer(Modifier.height(3.dp))
                            Text(stringResource(R.string.goals_dynasty_rank, dynasty.rank.level), color = EmpireColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Black)
                            Text(dynasty.rank.title, color = EmpireColors.GoldBright, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            val nextRenown = dynasty.next
                            Text(
                                if (nextRenown == null) {
                                    stringResource(R.string.goals_renown_apex)
                                } else {
                                    stringResource(
                                        R.string.goals_renown_progress,
                                        EmpireNumberFormat.compact(dynasty.renown),
                                        EmpireNumberFormat.compact(nextRenown.renownRequired),
                                    )
                                },
                                color = EmpireColors.Gold,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    EmpireProgressBar(
                        progress = dynasty.progress,
                        modifier = Modifier.fillMaxWidth(),
                        color = EmpireColors.Cyan,
                        trackColor = EmpireColors.TrackEmpty,
                        height = 5.dp
                    )
                    Spacer(Modifier.height(6.dp))
                    val compact = compactGoalLayout()
                    val summaries = listOf(
                        Triple(stringResource(R.string.goals_missions_stat), "$missionDone/${missions.size}", missionReady),
                        Triple(stringResource(R.string.goals_achievements_stat), "$achievementDone/${achievements.size}", achievementReady),
                        Triple(stringResource(R.string.goals_streak_stat), stringResource(R.string.goals_streak_days, activeStreak), 0),
                    )
                    if (compact) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            summaries.forEach { (label, value, ready) -> GoalStat(label, value, ready, wide = true) }
                        }
                    } else {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            summaries.forEach { (label, value, ready) -> GoalStat(label, value, ready, modifier = Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }

        item {
            val offer = dailyOffer
            val rewardReady = offer != null
            val reward = offer?.reward ?: LoginCalendar.rewardFor(meta.streakDays)
            val claimable = offer?.claimable == true
            val tomorrow = if (meta.lastDailyClaimEpochDay == campaignDay) {
                LoginCalendar.rewardFor(meta.nextDailyStreakOn(campaignDay + 1L))
            } else null
            EmpirePanel(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                accent = EmpireColors.Gold,
                strong = claimable,
                shimmer = claimable,
            ) {
                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                    val stackClaim = compactGoalLayout()
                    val claim: @Composable (Modifier) -> Unit = { buttonModifier ->
                        EmpireGoldButton(
                            text = stringResource(when {
                                claimable -> R.string.goals_daily_claim_action
                                rewardReady -> R.string.goals_wallet_short
                                else -> R.string.goals_claimed_short
                            }),
                            onClick = {
                                if (offer != null && vm.claimDailyQuote(campaignDay, offer) != null) {
                                    haptic(HapticFeedbackType.LongPress)
                                }
                            },
                            enabled = claimable,
                            modifier = buttonModifier.heightIn(min = 48.dp),
                            maxTextLines = 2,
                            textSize = 9,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Wave2ChestIcon(size = 46.dp)
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.goals_daily_drop), color = EmpireColors.Gold, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 1.4.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                if (activeStreak <= 0) stringResource(R.string.goals_start_streak) else stringResource(R.string.goals_day_streak, activeStreak),
                                color = EmpireColors.TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                            )
                            Text(
                                when {
                                    offer == null -> stringResource(R.string.goals_daily_done)
                                    !offer.claimable -> pluralStringResource(
                                        R.plurals.goals_daily_wallet_exact, offer.missingGemSpace, offer.missingGemSpace,
                                    )
                                    reward.multiplierMinutes > 0 -> stringResource(
                                        R.string.goals_daily_preview_boost, reward.gems, reward.multiplierMinutes,
                                    )
                                    else -> stringResource(R.string.goals_daily_preview, reward.gems)
                                },
                                color = if (claimable) EmpireColors.GoldBright else EmpireColors.TextSecondary,
                                fontSize = 10.sp,
                                fontWeight = if (claimable) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                        if (!stackClaim) claim(Modifier.width(100.dp))
                    }
                    if (stackClaim) {
                        Spacer(Modifier.height(6.dp))
                        claim(Modifier.fillMaxWidth())
                    }
                    tomorrow?.let { next ->
                        Text(
                            if (next.multiplierMinutes > 0) stringResource(
                                R.string.goals_daily_tomorrow_boost, next.gems, next.multiplierMinutes,
                            ) else stringResource(R.string.goals_daily_tomorrow, next.gems),
                            color = EmpireColors.Cyan,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    val record = meta.dailyStreakRecord
                    if (record > activeStreak) {
                        Text(
                            stringResource(R.string.goals_daily_best_streak, record),
                            color = EmpireColors.TextSecondary,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    DailyStreakStrip(meta = meta, offer = offer, today = campaignDay)
                }
            }
        }

        offlineReport?.let { report ->
            item(key = "last-offline-report") {
                TextButton(
                    onClick = { reviewedOfflineReport = report },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.offline_report_open), color = EmpireColors.Cyan)
                }
            }
        }

        item {
            ChallengeDock(
                vm, Modifier.fillMaxWidth(), today = campaignDate,
                onOpenRoute = onOpenMission?.let { open -> { route -> open(route, null) } },
            )
        }

        item { Spacer(Modifier.height(24.dp)) }
        item {
            GoalSectionHeader(stringResource(R.string.goals_missions), if (missionReady > 0) stringResource(if (missionReady == 1) R.string.goals_missions_ready else R.string.goals_missions_ready_plural, missionReady) else stringResource(R.string.goals_missions_short))
        }
        if (missionDone > 0) {
            item(key = "mission-history-toggle") {
                TextButton(
                    onClick = { showCompletedMissions = !showCompletedMissions },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(
                        if (showCompletedMissions) stringResource(R.string.goals_hide_completed)
                        else stringResource(R.string.goals_show_completed, missionDone),
                        color = EmpireColors.Cyan,
                    )
                }
            }
        }
        items(visibleMissions, key = { it.id }) { mission ->
            val fitsWallet = goalRewardFitsWallet(state.gems, mission.rewardGems.toLong())
            PremiumGoalCard(
                title = missionTitle(mission),
                subtitle = stringResource(R.string.goals_reward_gems, mission.rewardGems),
                progress = mission.fraction,
                stateLabel = when {
                    mission.claimed -> stringResource(R.string.goals_done)
                    mission.completed && !fitsWallet -> stringResource(R.string.goals_wallet_short)
                    mission.completed -> stringResource(R.string.goals_claim)
                    else -> null
                },
                progressNote = if (mission.claimed || mission.completed) null else missionProgressNote(mission),
                enabled = mission.completed && !mission.claimed && fitsWallet,
                accent = if (mission.completed && !mission.claimed) EmpireColors.Gold else EmpireColors.Cyan,
                onClick = {
                    if (vm.claimMission(mission.id)) haptic(HapticFeedbackType.LongPress)
                }
            )
        }

        item {
            GoalSectionHeader(
                stringResource(R.string.goals_achievements),
                if (achievementReady > 0) stringResource(if (achievementReady == 1) R.string.goals_achievements_ready else R.string.goals_achievements_ready_plural, achievementReady) else stringResource(R.string.goals_achievements_short)
            )
        }
        if (achievementReady > 1 && goalRewardFitsWallet(state.gems, achievementTotal)) {
            item {
                EmpireGoldButton(
                    text = stringResource(
                        R.string.goals_claim_all_count, achievementReady,
                        achievementTotal,
                    ),
                    onClick = {
                        if (vm.claimAllAchievements(readyAchievements.map { it.id to it.rewardGems }) > 0) haptic(HapticFeedbackType.LongPress)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    textSize = 11,
                    maxTextLines = 2,
                )
            }
        }
        items(visibleAchievements, key = { it.id }) { achievement ->
            val fitsWallet = goalRewardFitsWallet(state.gems, achievement.rewardGems.toLong())
            PremiumGoalCard(
                title = achievementTitle(achievement),
                subtitle = achievementDescription(achievement),
                progress = if (achievement.unlocked) 1f else 0f,
                stateLabel = when {
                    achievement.claimed -> stringResource(R.string.goals_done)
                    achievement.unlocked && !fitsWallet -> stringResource(R.string.goals_wallet_short)
                    achievement.unlocked -> stringResource(R.string.goals_reward_gems, achievement.rewardGems)
                    else -> stringResource(R.string.goals_locked)
                },
                enabled = achievement.unlocked && !achievement.claimed && fitsWallet,
                accent = if (achievement.unlocked) EmpireColors.Violet else EmpireColors.TextSecondary,
                onClick = {
                    if (vm.claimAchievement(achievement.id)) haptic(HapticFeedbackType.LongPress)
                }
            )
        }
    }
}

@Composable
private fun DailyStreakStrip(meta: PlayerMeta, offer: DailyRewardOffer?, today: Long) {
    val claimedToday = !meta.canClaimDailyOn(today)
    val currentDay = if (claimedToday) {
        ((meta.streakDays.coerceAtLeast(1) - 1) % 7) + 1
    } else {
        LoginCalendar.rewardFor(meta.nextDailyStreakOn(today)).day
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val compact = maxWidth < 300.dp || LocalDensity.current.fontScale >= 1.15f
            val perRow = if (compact) 4 else 7
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LoginCalendar.sevenDay.chunked(perRow).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEach { reward ->
                            val day = reward.day
                            val claimed = day < currentDay || (claimedToday && day == currentDay)
                            val active = offer?.claimable == true && day == currentDay
                            val blocked = offer != null && !offer.claimable && day == currentDay
                            val accent = when {
                                active -> EmpireColors.GoldBright
                                claimed -> EmpireColors.Success
                                else -> EmpireColors.TextSecondary
                            }
                            val status = when {
                                active -> stringResource(R.string.goals_daily_available_today)
                                blocked -> stringResource(R.string.goals_wallet_short)
                                claimed -> stringResource(R.string.goals_daily_collected)
                                else -> stringResource(R.string.goals_daily_upcoming)
                            }
                            val dayText = stringResource(R.string.goals_daily_day_details, day, status, reward.gems)
                            val spoken = if (reward.multiplierMinutes > 0) {
                                dayText + " " + stringResource(R.string.goals_daily_boost_details, reward.multiplierMinutes)
                            } else dayText
                            Column(
                                modifier = Modifier.weight(1f).clearAndSetSemantics { contentDescription = spoken },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 27.dp)
                                        .background(
                                            accent.copy(alpha = if (active) .20f else .10f),
                                            RoundedCornerShape(9.dp),
                                        )
                                        .border(1.dp, accent.copy(alpha = if (active) .75f else .26f), RoundedCornerShape(9.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        when {
                                            active -> "★$day"
                                            claimed -> "✓$day"
                                            else -> "$day"
                                        },
                                        color = accent,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black,
                                    )
                                }
                                Text(
                                    "+${reward.gems}",
                                    color = accent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                )
                                if (reward.multiplierMinutes > 0) {
                                    Text(
                                        if (compact) "×2 · ${reward.multiplierMinutes} min" else "×2",
                                        color = EmpireColors.Cyan,
                                        fontSize = if (compact) 9.sp else 8.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                        repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        val hint = stringResource(R.string.goals_daily_strip_hint, currentDay)
        Text(
            buildAnnotatedString {
                val marker = hint.indexOf("×2")
                if (marker >= 0) {
                    append(hint.substring(0, marker))
                    withStyle(SpanStyle(color = EmpireColors.Cyan, fontWeight = FontWeight.Black)) { append("×2") }
                    append(hint.substring(marker + 2))
                } else {
                    append(hint)
                }
            },
            color = Color(0xFFE6EFF9),
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
internal fun compactGoalLayout(): Boolean =
    LocalDensity.current.fontScale >= 1.2f || LocalConfiguration.current.screenWidthDp < 360

@Composable
private fun GoalStat(label: String, value: String, ready: Int, modifier: Modifier = Modifier, wide: Boolean = false) {
    val number: @Composable () -> Unit = {
        Text(value, color = if (ready > 0) EmpireColors.GoldBright else EmpireColors.TextPrimary,
            fontSize = 14.sp, fontWeight = FontWeight.Black)
    }
    val caption: @Composable () -> Unit = {
        Text(label, color = EmpireColors.TextSecondary, fontSize = if (wide) 12.sp else 10.sp, fontWeight = FontWeight.Bold)
        if (ready > 0) Text(stringResource(R.string.goals_ready, ready), color = EmpireColors.GoldBright, fontSize = 10.sp, fontWeight = FontWeight.Black)
    }
    if (wide) {
        Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { caption() }
            number()
        }
    } else {
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            number()
            caption()
        }
    }
}

@Composable
private fun GoalSectionHeader(title: String, subtitle: String) {
    Column {
        Text(title, color = EmpireColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
        Text(subtitle, color = EmpireColors.TextSecondary, fontSize = 11.sp)
    }
}

@Composable
internal fun missionProgressNote(mission: Mission): String {
    val locale = LocalConfiguration.current.locales[0]
    val number = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    val eraOffset = if (mission.id.startsWith("era_")) 1L else 0L
    val current = mission.progress.toLong().coerceIn(0L, mission.target.toLong()) + eraOffset
    val target = mission.target.toLong() + eraOffset
    val copy = if (mission.id.startsWith("earn_")) R.string.goals_mission_cash_progress
        else R.string.goals_mission_count_progress
    return stringResource(copy, number.format(current), number.format(target))
}

@Composable
private fun PremiumGoalCard(
    title: String,
    subtitle: String,
    progress: Float,
    stateLabel: String?,
    progressNote: String? = null,
    enabled: Boolean,
    accent: Color,
    maxTitleLines: Int = 1,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val compact = compactGoalLayout()
    val actionModifier = if (enabled) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier
    val animatedProgress = animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = MotionQuality.animationDuration(context, 420)),
        label = "goal-progress",
    )
    EmpirePanel(
        modifier = Modifier
            .fillMaxWidth()
            .then(actionModifier),
        shape = RoundedCornerShape(18.dp),
        accent = if (enabled) accent else Color.White.copy(alpha = .18f),
        strong = enabled,
    ) {
        Column(Modifier.padding(14.dp)) {
            val copy: @Composable (Modifier) -> Unit = { layout ->
                Column(layout) {
                    Text(title, color = EmpireColors.TextPrimary, fontWeight = FontWeight.Black, fontSize = 14.sp,
                        maxLines = if (compact) Int.MAX_VALUE else maxTitleLines.coerceAtLeast(2),
                        overflow = TextOverflow.Ellipsis)
                    Text(subtitle, color = EmpireColors.TextSecondary, fontSize = 11.sp,
                        maxLines = if (compact) Int.MAX_VALUE else 3, overflow = TextOverflow.Ellipsis)
                }
            }
            val status: @Composable () -> Unit = {
                if (stateLabel != null) {
                    if (enabled) EmpireBuyTag(text = stateLabel, enabled = true)
                    else Text(stateLabel, color = EmpireColors.TextSecondary, fontWeight = FontWeight.Black, fontSize = 10.sp)
                }
            }
            if (compact) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    copy(Modifier.fillMaxWidth())
                    status()
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    copy(Modifier.weight(1f))
                    status()
                }
            }
            Spacer(Modifier.height(6.dp))
            EmpireProgressBar(
                progress = progress,
                animatedFill = animatedProgress,
                accessibilityLabel = title,
                modifier = Modifier.fillMaxWidth(),
                color = accent,
                trackColor = EmpireColors.TrackEmpty,
                height = 5.dp
            )
            progressNote?.let {
                Spacer(Modifier.height(4.dp))
                Text(it, color = EmpireColors.TextSecondary, fontSize = 11.sp)
            }
        }
    }
}
