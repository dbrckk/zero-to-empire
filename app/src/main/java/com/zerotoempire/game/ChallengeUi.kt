package com.zerotoempire.game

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
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate

/** Goals command module: permanent Dynasty campaign rank + rotating weekly challenges. */
@Composable
fun ChallengeDock(vm: GameViewModel, modifier: Modifier = Modifier) {
    val state by vm.state.collectAsStateWithLifecycle()
    val meta by vm.meta.collectAsStateWithLifecycle()
    val currentWeek = ChallengeRotation.weeklyKey()
    LaunchedEffect(currentWeek, meta.challengeWeekKey) {
        if (meta.challengeWeekKey != currentWeek) vm.ensureChallengeWeek()
    }
    val challenges = remember(state, meta, currentWeek) { ChallengeRotation.current(state, meta) }
    val dynasty = remember(state.prestigePoints, meta) { DynastyProgression.status(state, meta) }
    val completed = challenges.count { it.completed }
    val unclaimed = challenges.count { it.completed && !it.claimed }
    var open by remember { mutableStateOf(false) }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(9.dp)) {
        EmpirePanel(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            accent = EmpireColors.Violet,
            strong = true,
        ) {
            Column(Modifier.padding(15.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MetaSprite(MetaSpriteKind.ACHIEVEMENT, 42.dp, active = true, progress = dynasty.progress)
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.dynasty_rank_label, dynasty.rank.level), color = EmpireColors.Violet, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.3.sp)
                        Text(dynasty.rank.title.uppercase(), color = EmpireColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Black)
                        Text(
                            if (dynasty.next == null) stringResource(R.string.dynasty_apex) else stringResource(R.string.dynasty_next, dynasty.next.level, dynasty.next.title),
                            color = EmpireColors.TextSecondary,
                            fontSize = 10.sp
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            stringResource(R.string.goals_rank_fraction, dynasty.rank.level, DynastyProgression.MAX_RANK),
                            color = EmpireColors.Gold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                        )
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
                            color = EmpireColors.TextSecondary,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                EmpireProgressBar(
                    progress = dynasty.progress,
                    modifier = Modifier.fillMaxWidth(),
                    color = EmpireColors.Violet,
                    trackColor = EmpireColors.TrackEmpty,
                    height = 5.dp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.dynasty_renown_hint),
                    color = EmpireColors.TextSecondary,
                    fontSize = 10.sp
                )
            }
        }

        EmpirePanel(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button) { open = true },
            shape = RoundedCornerShape(18.dp),
            accent = if (unclaimed > 0) EmpireColors.Gold else EmpireColors.Cyan,
            strong = unclaimed > 0,
        ) {
            Row(
                Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
            MetaSprite(MetaSpriteKind.MISSION, 25.dp, active = unclaimed > 0)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.weekly_command), fontSize = 11.sp, fontWeight = FontWeight.Black)
                Text(stringResource(R.string.weekly_complete_count, completed, challenges.size), color = EmpireColors.TextSecondary, fontSize = 10.sp)
            }
            Text(if (unclaimed > 0) stringResource(R.string.weekly_claim_count, unclaimed) else stringResource(R.string.open), color = if (unclaimed > 0) EmpireColors.Gold else EmpireColors.Cyan, fontSize = 11.sp, fontWeight = FontWeight.Black)
            }
        }
    }

    if (open) {
        ChallengeDialog(
            challenges = challenges,
            onClaim = { vm.claimChallenge(it) },
            onClaimAll = { vm.claimAllChallenges() },
            onDismiss = { open = false }
        )
    }
}

@Composable
private fun ChallengeDialog(
    challenges: List<TimedChallenge>,
    onClaim: (String) -> Boolean,
    onClaimAll: () -> Int,
    onDismiss: () -> Unit
) {
    val haptic = rememberHapticPlayer()
    val orderedChallenges = remember(challenges) { ChallengeOrdering.forCommandCenter(challenges) }
    val claimable = orderedChallenges.count { it.completed && !it.claimed }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EmpireColors.Void,
        shape = RoundedCornerShape(24.dp),
        title = {
            Column {
                Text(stringResource(R.string.weekly_command), color = EmpireColors.Gold, fontWeight = FontWeight.Black)
                Text(ChallengeRotation.weeklyKey(LocalDate.now()), color = EmpireColors.TextSecondary, fontSize = 11.sp)
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 440.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                if (claimable > 1) {
                    item {
                        EmpireGoldButton(
                            text = stringResource(R.string.goals_claim_all_count, claimable),
                            onClick = { if (onClaimAll() > 0) haptic(HapticFeedbackType.LongPress) },
                            modifier = Modifier.fillMaxWidth(),
                            textSize = 11,
                        )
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
                                modifier = Modifier.fillMaxWidth(),
                                color = if (challenge.completed) EmpireColors.Success else EmpireColors.Cyan,
                                trackColor = EmpireColors.TrackEmpty,
                                height = 4.dp
                            )
                            Spacer(Modifier.height(6.dp))
                            val progressText = when (challenge.metric) {
                                ChallengeMetric.LIFETIME_CASH -> "${EmpireNumberFormat.money(challenge.progress)} / ${EmpireNumberFormat.money(challenge.target)}"
                                else -> "${challenge.progress.toLong()} / ${challenge.target.toLong()}"
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(progressText, color = EmpireColors.TextSecondary, fontSize = 10.sp, modifier = Modifier.weight(1f))
                                Spacer(Modifier.width(8.dp))
                                EmpireGoldButton(
                                    text = when {
                                        challenge.claimed -> stringResource(R.string.goals_done)
                                        challenge.completed -> stringResource(R.string.goals_claim)
                                        else -> stringResource(R.string.in_progress)
                                    },
                                    onClick = { if (onClaim(challenge.id)) haptic(HapticFeedbackType.LongPress) },
                                    enabled = challenge.completed && !challenge.claimed,
                                    textSize = 10,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                )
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
