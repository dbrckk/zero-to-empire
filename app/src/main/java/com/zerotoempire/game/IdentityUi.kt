package com.zerotoempire.game

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay

/** Identity/gameplay presentation root. Persistent HUD controls live inside the scroll layout. */
@Composable
fun EmpireRoot(vm: GameViewModel = viewModel(), onOpenStore: () -> Unit = {}) {
    val state by vm.state.collectAsStateWithLifecycle()
    val meta by vm.meta.collectAsStateWithLifecycle()
    val celebration by vm.celebration.collectAsStateWithLifecycle()
    val offlineReward by vm.offlineReward.collectAsStateWithLifecycle()
    val eraIndex = EmpireEras.current(state.eraLifetimeCash).index

    Box(Modifier.fillMaxSize()) {
        PremiumZeroToEmpireApp(vm, onOpenStore = onOpenStore)
        if (!meta.onboardingCompleted) {
            OnboardingOverlay(
                onTapSound = { GameSfxBus.play(PremiumSfxCue.UI, .85f) },
                onComplete = { GameSfxBus.play(PremiumSfxCue.REWARD); vm.completeOnboarding() }
            )
        }
        // A single celebration surface owns major milestone/era feedback. The
        // visual-only CinematicRuntimeTransitionOverlay in GrowthRuntime adds a
        // short, non-blocking punctuation and never duplicates this dialog.
        celebration?.let { item ->
            CelebrationOverlay(
                item = item,
                onDismiss = vm::dismissCelebration
            )
        }
        if (meta.onboardingCompleted) {
            offlineReward?.let { reward ->
                OfflineReturnDialog(
                    reward = reward,
                    offlineRank = state.upgradeRanks["offline"] ?: 0,
                    onCollect = vm::dismissOfflineReward,
                    onDouble = vm::requestDoubleOfflineAd
                )
            }
        }
    }
}

@Composable
private fun OfflineReturnDialog(reward: OfflineReward, offlineRank: Int, onCollect: () -> Unit, onDouble: () -> Unit) {
    val context = LocalContext.current
    val reduced = MotionQuality.reducedMotion(context)
    var revealed by remember { mutableStateOf(reduced) }
    LaunchedEffect(Unit) { revealed = true }
    val reveal by animateFloatAsState(
        targetValue = if (revealed) 1f else .92f,
        animationSpec = tween(if (reduced) 0 else 280),
        label = "offlineReveal",
    )
    val paidLabel = formatOfflineDuration(reward.paidSeconds)
    val awayLabel = formatOfflineDuration(reward.elapsedSeconds)
    AlertDialog(
        onDismissRequest = {},
        containerColor = EmpireColors.Void,
        shape = RoundedCornerShape(24.dp),
        title = {
            Column {
                Text(stringResource(R.string.offline_title), color = EmpireColors.Gold, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.offline_headline), color = EmpireColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Black)
            }
        },
        text = {
            Column(
                Modifier.graphicsLayer {
                    alpha = reveal
                    scaleX = reveal
                    scaleY = reveal
                },
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                EmpirePanel(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    accent = EmpireColors.Gold,
                    strong = true,
                ) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                        AnimatedMoneyText(
                            value = reward.cash,
                            prefix = "+",
                            startFromZero = true,
                            color = EmpireColors.GoldBright,
                            fontSize = 32.sp,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OfflineStat(stringResource(R.string.offline_paid_label), paidLabel, Modifier.weight(1f))
                            OfflineStat(stringResource(R.string.offline_away_label), awayLabel, Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            stringResource(R.string.offline_collected_line, paidLabel, awayLabel),
                            color = EmpireColors.TextSecondary,
                            fontSize = 12.sp,
                        )
                    }
                }
                if (reward.eligible) {
                    Text(
                        stringResource(R.string.offline_double_preview, EmpireNumberFormat.money(reward.cash * 2.0)),
                        color = EmpireColors.GoldBright,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (reward.elapsedSeconds > reward.paidSeconds) {
                    Text(
                        stringResource(R.string.offline_cap, 8 + offlineRank.coerceIn(0, 8)),
                        color = EmpireColors.Cyan,
                        fontSize = 12.sp,
                    )
                }
                Text(
                    stringResource(R.string.offline_manager_note),
                    color = EmpireColors.TextSecondary,
                    fontSize = 12.sp,
                )
            }
        },
        confirmButton = {
            val haptic = rememberHapticPlayer()
            EmpireGoldButton(
                text = stringResource(R.string.offline_collect),
                onClick = {
                    haptic(HapticFeedbackType.LongPress)
                    GameSfxBus.play(PremiumSfxCue.REWARD, .88f)
                    onCollect()
                },
                textSize = 12,
                modifier = Modifier.heightIn(min = 48.dp),
            )
        },
        dismissButton = {
            val haptic = rememberHapticPlayer()
            TextButton(
                onClick = {
                    haptic(HapticFeedbackType.LongPress)
                    onDouble()
                },
                enabled = reward.eligible,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .border(1.dp, EmpireColors.Gold.copy(alpha = if (reward.eligible) .55f else .22f), RoundedCornerShape(14.dp)),
            ) {
                Text(stringResource(R.string.offline_double), color = EmpireColors.Gold, fontWeight = FontWeight.Black, fontSize = 12.sp)
            }
        },
    )
}

@Composable
private fun OfflineStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .background(EmpireColors.Void.copy(alpha = .45f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
    ) {
        Text(label, color = EmpireColors.Cyan, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
        Text(value, color = EmpireColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
private fun formatOfflineDuration(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val hours = safe / 3600L
    val minutes = (safe % 3600L) / 60L
    return when {
        hours > 0L -> stringResource(R.string.offline_duration_hm, hours.toInt(), minutes.toInt())
        minutes > 0L -> stringResource(R.string.offline_duration_m, minutes.toInt())
        else -> stringResource(R.string.offline_duration_s, safe.toInt())
    }
}

@Composable
private fun OnboardingOverlay(onTapSound: () -> Unit, onComplete: () -> Unit) {
    var step by remember { mutableIntStateOf(0) }
    val steps = listOf(
        Triple(stringResource(R.string.onboarding_zero_title), stringResource(R.string.onboarding_zero_text), stringResource(R.string.onboarding_zero_chip)),
        Triple(stringResource(R.string.onboarding_build_title), stringResource(R.string.onboarding_build_text), stringResource(R.string.onboarding_build_chip)),
        Triple(stringResource(R.string.onboarding_ascend_title), stringResource(R.string.onboarding_ascend_text), stringResource(R.string.onboarding_ascend_chip))
    )
    val artSteps = listOf(0, 2, 4)
    val current = steps[step]
    val stepA11y = stringResource(R.string.onboarding_step_a11y, step + 1, steps.size, current.first)
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(EmpireColors.Void, EmpireColors.DeepSpace)))
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(28.dp)
                .semantics {
                    stateDescription = stepA11y
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(stringResource(R.string.onboarding_brand), color = EmpireColors.Gold, fontSize = 28.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(12.dp)); OnboardingStepArt(artSteps[step]); Spacer(Modifier.height(8.dp))
            Text(current.first, color = EmpireColors.TextPrimary, fontSize = 36.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(10.dp))
            Text(current.second, color = EmpireColors.TextSecondary, fontSize = 16.sp, textAlign = TextAlign.Center, lineHeight = 23.sp)
            Spacer(Modifier.height(14.dp))
            EmpirePanel(
                shape = RoundedCornerShape(50),
                accent = EmpireColors.Cyan,
            ) {
                Text(
                    current.third,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                    color = EmpireColors.Cyan,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                )
            }
            Spacer(Modifier.height(22.dp))
            EmpireProgressBar(progress = (step + 1) / steps.size.toFloat(), modifier = Modifier.fillMaxWidth(), color = EmpireColors.Gold, trackColor = EmpireColors.TrackEmpty, height = 5.dp)
            Spacer(Modifier.height(16.dp))
            EmpireGoldButton(
                text = stringResource(if (step == steps.lastIndex) R.string.onboarding_build_empire else R.string.onboarding_continue),
                onClick = { onTapSound(); if (step == steps.lastIndex) onComplete() else step++ },
                modifier = Modifier.fillMaxWidth(),
            )
            TextButton(onClick = { onTapSound(); onComplete() }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.onboarding_skip), color = EmpireColors.TextSecondary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun CelebrationOverlay(item: MajorCelebration, onDismiss: () -> Unit) {
    var visible by remember(item) { mutableStateOf(true) }
    val haptic = rememberHapticPlayer()
    LaunchedEffect(item) {
        haptic(HapticFeedbackType.LongPress)
        delay(1500)
        visible = false
        delay(220)
        onDismiss()
    }
    if (!visible) return
    val title = celebrationTitle(item)
    val subtitle = celebrationSubtitle(item)
    val accentLabel = celebrationAccent(item.accent)
    Box(Modifier.fillMaxSize().background(EmpireColors.Void.copy(alpha = .72f)), contentAlignment = Alignment.Center) {
        EmpirePanel(
            shape = RoundedCornerShape(28.dp),
            accent = EmpireColors.Gold,
            strong = true,
            modifier = Modifier
                .padding(24.dp)
                .semantics {
                    liveRegion = LiveRegionMode.Assertive
                    contentDescription = "$accentLabel. $title. $subtitle"
                },
        ) {
            Column(Modifier.padding(26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Wave2CelebrationSprite(copyId = item.copyId.orEmpty(), size = 86.dp)
                Spacer(Modifier.height(10.dp))
                Text(accentLabel, color = EmpireColors.Gold, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Text(title, color = EmpireColors.TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text(subtitle, color = EmpireColors.TextSecondary, fontSize = 13.sp, textAlign = TextAlign.Center)
            }
        }
    }
}
