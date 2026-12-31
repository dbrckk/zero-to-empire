package com.zerotoempire.game

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.TemporalAdjusters

/** Goals command module: permanent Dynasty campaign rank + rotating weekly challenges. */
@Composable
internal fun ChallengeDock(
    vm: GameViewModel,
    modifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now(),
    onOpenRoute: ((MissionRoute) -> Unit)? = null,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val meta by vm.meta.collectAsStateWithLifecycle()
    val currentWeek = ChallengeRotation.weeklyKey(today)
    LaunchedEffect(currentWeek, meta.challengeWeekKey) {
        if (meta.challengeWeekKey != currentWeek) vm.ensureChallengeWeek()
    }
    val challenges = remember(state, meta, currentWeek) { ChallengeRotation.current(state, meta, today) }
    val completed = challenges.count { it.completed }
    val ready = remember(challenges) { challenges.filter { it.completed && !it.claimed } }
    val unclaimed = ready.size
    val collectable = remember(ready, state.gems) {
        affordableGoalRewardQuote(ready.map { it.id to it.rewardGems }, state.gems).size
    }
    val waitingForRoom = unclaimed - collectable
    val nextChallenge = if (unclaimed == 0) ChallengeOrdering.nextInProgress(challenges) else null
    var open by remember { mutableStateOf(false) }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(9.dp)) {
        EmpirePanel(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button) { open = true },
            shape = RoundedCornerShape(18.dp),
            accent = if (collectable > 0) EmpireColors.Gold else EmpireColors.Cyan,
            strong = collectable > 0,
        ) {
            Row(
                Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MetaSprite(MetaSpriteKind.MISSION, 25.dp, active = collectable > 0)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.weekly_command), fontSize = 11.sp, fontWeight = FontWeight.Black)
                    Text(
                        stringResource(R.string.weekly_complete_count, completed, challenges.size),
                        color = EmpireColors.TextSecondary, fontSize = 10.sp,
                    )
                    if (nextChallenge != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            stringResource(R.string.weekly_next_progress, challengeTitle(nextChallenge), nextChallenge.progressLabel()),
                            color = EmpireColors.TextSecondary, fontSize = 10.sp,
                        )
                    } else if (waitingForRoom > 0) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            pluralStringResource(R.plurals.weekly_waiting_for_wallet, waitingForRoom, waitingForRoom),
                            color = EmpireColors.TextSecondary, fontSize = 10.sp,
                        )
                    } else if (completed == challenges.size && unclaimed == 0 && challenges.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(stringResource(R.string.weekly_all_claimed), color = EmpireColors.Success, fontSize = 10.sp)
                    }
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    (if (collectable > 0) stringResource(R.string.weekly_claim_count, collectable) else stringResource(R.string.open)) + "  ›",
                    color = if (collectable > 0) EmpireColors.Gold else EmpireColors.Cyan,
                    fontSize = 11.sp, fontWeight = FontWeight.Black,
                )
            }
        }
    }

    if (open) {
        ChallengeDialog(
            challenges = challenges,
            gems = state.gems,
            today = today,
            onClaim = { vm.claimChallenge(it) },
            onClaimAll = vm::claimAllChallenges,
            onOpenRoute = onOpenRoute?.let { navigate ->
                { route ->
                    open = false
                    navigate(route)
                }
            },
            onDismiss = { open = false }
        )
    }
}

@Composable
private fun ChallengeDialog(
    challenges: List<TimedChallenge>,
    gems: Int,
    today: LocalDate,
    onClaim: (String) -> Boolean,
    onClaimAll: (List<Pair<String, Int>>) -> Int,
    onOpenRoute: ((MissionRoute) -> Unit)?,
    onDismiss: () -> Unit
) {
    val haptic = rememberHapticPlayer()
    val orderedChallenges = remember(challenges) { ChallengeOrdering.forCommandCenter(challenges) }
    val ready = orderedChallenges.filter { it.completed && !it.claimed }
    val claimable = ready.size
    val affordable = remember(orderedChallenges, gems) {
        affordableGoalRewardQuote(ready.map { it.id to it.rewardGems }, gems)
    }
    val affordableTotal = goalRewardTotal(affordable.map { it.second })
    val fitsBundle = claimable == affordable.size
    val compact = compactGoalLayout()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EmpireColors.Void,
        shape = RoundedCornerShape(24.dp),
        title = {
            Column {
                Text(stringResource(R.string.weekly_command), color = EmpireColors.Gold, fontWeight = FontWeight.Black)
                val locale = LocalConfiguration.current.locales[0]
                val dateFormat = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale) }
                val nextMonday = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
                Text(
                    stringResource(R.string.weekly_resets_on, dateFormat.format(nextMonday)),
                    color = EmpireColors.TextSecondary,
                    fontSize = 11.sp,
                )
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 440.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                if (claimable > 0 && !fitsBundle) {
                    item(key = "weekly-wallet-capacity") {
                        Text(
                            stringResource(R.string.weekly_wallet_keeps_unpaid),
                            color = EmpireColors.TextSecondary,
                            fontSize = 12.sp,
                        )
                    }
                }
                if (affordable.size > 1) {
                    item(key = "weekly-claim-quote") {
                        // A changed visible quote gets a new gesture target.
                        key(affordable) {
                            EmpireGoldButton(
                                text = stringResource(
                                    if (fitsBundle) R.string.goals_claim_all_count else R.string.weekly_claim_fit_count,
                                    affordable.size, affordableTotal,
                                ),
                                onClick = {
                                    if (onClaimAll(affordable) > 0) {
                                        haptic(HapticFeedbackType.LongPress)
                                        onDismiss()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                textSize = 11,
                                maxTextLines = 2,
                            )
                        }
                    }
                }
                items(orderedChallenges, key = { it.id }) { challenge ->
                    EmpirePanel(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        accent = if (challenge.completed) EmpireColors.Success else EmpireColors.Cyan,
                        strong = challenge.completed && !challenge.claimed,
                    ) {
                        Column(Modifier.fillMaxWidth().padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(challengeTitle(challenge), color = EmpireColors.TextPrimary, fontWeight = FontWeight.Black)
                                    Text(challengeDescription(challenge), color = EmpireColors.TextSecondary, fontSize = 11.sp)
                                }
                                Spacer(Modifier.width(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    MetaSprite(MetaSpriteKind.GEM, 20.dp)
                                    Text("${challenge.rewardGems}", color = EmpireColors.Violet, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            EmpireProgressBar(
                                progress = challenge.fraction,
                                accessibilityLabel = challengeTitle(challenge),
                                modifier = Modifier.fillMaxWidth(),
                                color = if (challenge.completed) EmpireColors.Success else EmpireColors.Cyan,
                                trackColor = EmpireColors.TrackEmpty,
                                height = 4.dp
                            )
                            Spacer(Modifier.height(6.dp))
                            val status: @Composable (Modifier) -> Unit = { layout ->
                                val missingSpace = (challenge.rewardGems - (Int.MAX_VALUE - gems.coerceAtLeast(0))).coerceAtLeast(0)
                                if (challenge.completed && !challenge.claimed && missingSpace > 0) {
                                    Text(
                                        pluralStringResource(R.plurals.goals_daily_wallet_exact, missingSpace, missingSpace),
                                        modifier = layout,
                                        color = EmpireColors.TextSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                } else if (challenge.completed && !challenge.claimed) {
                                    EmpireGoldButton(
                                        text = stringResource(R.string.goals_claim),
                                        onClick = {
                                            if (onClaim(challenge.id)) {
                                                haptic(HapticFeedbackType.LongPress)
                                                onDismiss()
                                            }
                                        },
                                        modifier = layout.heightIn(min = 48.dp),
                                        textSize = 10,
                                        maxTextLines = 2,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                } else {
                                    Text(
                                        stringResource(if (challenge.claimed) R.string.goals_done else R.string.in_progress),
                                        color = if (challenge.claimed) EmpireColors.Success else EmpireColors.TextSecondary,
                                        fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = layout,
                                    )
                                }
                            }
                            if (compact) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(challenge.progressLabel(), color = EmpireColors.TextSecondary, fontSize = 11.sp)
                                    status(Modifier.fillMaxWidth())
                                }
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(challenge.progressLabel(), color = EmpireColors.TextSecondary, fontSize = 11.sp, modifier = Modifier.weight(1f))
                                    status(Modifier)
                                }
                            }
                            if (!challenge.completed && !challenge.claimed && onOpenRoute != null) {
                                val (route, label) = challenge.metric.weeklyAction()
                                TextButton(
                                    onClick = { onOpenRoute(route) },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                ) {
                                    Text(stringResource(label), color = EmpireColors.Cyan, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text(stringResource(R.string.close)) }
        }
    )
}

private fun TimedChallenge.progressLabel(): String = when (metric) {
    ChallengeMetric.LIFETIME_CASH -> "${EmpireNumberFormat.money(displayProgress)} / ${EmpireNumberFormat.money(target)}"
    else -> "${displayProgress.toLong()} / ${target.toLong()}"
}

/** Navigate only; claiming, purchasing and ascending remain separate explicit actions. */
private fun ChallengeMetric.weeklyAction(): Pair<MissionRoute, Int> = when (this) {
    ChallengeMetric.TAPS -> MissionRoute.CORE to R.string.goals_action_core
    ChallengeMetric.PURCHASES, ChallengeMetric.LIFETIME_CASH ->
        MissionRoute.DISTRICTS to R.string.goals_action_districts
    ChallengeMetric.PRESTIGES -> MissionRoute.ASCENSION to R.string.goals_action_ascension
}
