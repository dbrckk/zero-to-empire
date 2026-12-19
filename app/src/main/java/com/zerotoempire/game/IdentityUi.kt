package com.zerotoempire.game

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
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
fun EmpireRoot(vm: GameViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val meta by vm.meta.collectAsStateWithLifecycle()
    val celebration by vm.celebration.collectAsStateWithLifecycle()
    val offlineReward by vm.offlineReward.collectAsStateWithLifecycle()
    val eraIndex = EmpireEras.current(state.lifetimeCash).index
    var previousEra by remember { mutableIntStateOf(eraIndex) }
    var eraTransitionVisible by remember { mutableStateOf(false) }

    LaunchedEffect(eraIndex) {
        if (eraIndex > previousEra && meta.onboardingCompleted) {
            eraTransitionVisible = true
            GameSfxBus.play(PremiumSfxCue.PRESTIGE)
            delay(1550)
            eraTransitionVisible = false
        }
        previousEra = eraIndex
    }

    Box(Modifier.fillMaxSize()) {
        PremiumZeroToEmpireApp(vm)
        if (meta.onboardingCompleted) {
            PremiumMilestoneCelebration(state = state, modifier = Modifier.fillMaxSize())
        }
        if (!meta.onboardingCompleted) {
            OnboardingOverlay(
                onTapSound = { GameSfxBus.play(PremiumSfxCue.UI, .85f) },
                onComplete = { GameSfxBus.play(PremiumSfxCue.REWARD); vm.completeOnboarding() }
            )
        }
        celebration?.let { item ->
            CelebrationOverlay(
                item = item,
                onShown = { GameSfxBus.play(if (item.accent == "PRESTIGE") PremiumSfxCue.PRESTIGE else PremiumSfxCue.MILESTONE) },
                onDismiss = vm::dismissCelebration
            )
        }
        EraTransitionOverlay(eraIndex = eraIndex, visible = eraTransitionVisible, modifier = Modifier.fillMaxSize())
        // The offline reward was calculated and credited by GameViewModel but
        // never surfaced, so the strongest idle return moment stayed silent.
        if (meta.onboardingCompleted) {
            offlineReward?.let { reward ->
                OfflineReturnDialog(
                    reward = reward,
                    onCollect = vm::dismissOfflineReward,
                    onDouble = vm::requestDoubleOfflineAd
                )
            }
        }
    }
}

@Composable
private fun OfflineReturnDialog(reward: OfflineReward, onCollect: () -> Unit, onDouble: () -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        containerColor = EmpireColors.SurfaceHigh,
        title = {
            Column {
                Text("WELCOME BACK", color = EmpireColors.Gold, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Text("Your empire kept working", color = EmpireColors.TextPrimary, fontSize = 21.sp, fontWeight = FontWeight.Black)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("+${moneyV2(reward.cash)}", color = EmpireColors.GoldBright, fontSize = 30.sp, fontWeight = FontWeight.Black)
                Text(
                    "${formatOfflineDuration(reward.paidSeconds)} of automated production collected (away for ${formatOfflineDuration(reward.elapsedSeconds)}).",
                    color = EmpireColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onCollect,
                modifier = Modifier.heightIn(min = 48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmpireColors.Gold, contentColor = EmpireColors.Void)
            ) {
                Text("COLLECT PROFITS", fontWeight = FontWeight.Black)
            }
        },
        dismissButton = {
            TextButton(onClick = onDouble, enabled = reward.eligible, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("WATCH AD ×2", fontWeight = FontWeight.Black)
            }
        }
    )
}

private fun formatOfflineDuration(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val hours = safe / 3600L
    val minutes = (safe % 3600L) / 60L
    return when {
        hours > 0L -> "${hours}h ${minutes.toString().padStart(2, '0')}m"
        minutes > 0L -> "${minutes}m"
        else -> "${safe}s"
    }
}

@Composable
private fun OnboardingOverlay(onTapSound: () -> Unit, onComplete: () -> Unit) {
    var step by remember { mutableIntStateOf(0) }
    val steps = listOf(
        Triple("ZERO", "You start with almost nothing. Tap to create your first capital.", "TAP → EARN"),
        Triple("BUILD", "Buy assets. Every level increases automatic income.", "EARN → INVEST"),
        Triple("SCALE", "Hit power-spike levels to multiply production dramatically.", "10 • 25 • 50 • 100"),
        Triple("AUTOMATE", "Hire managers, stack upgrades and keep earning while offline.", "SYSTEMS → MOMENTUM"),
        Triple("ASCEND", "When growth slows, reset the run for permanent Legacy power.", "RESET → RETURN STRONGER")
    )
    val current = steps[step]
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(EmpireColors.Void, EmpireColors.DeepSpace))), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(28.dp)
                .semantics {
                    stateDescription = "Onboarding step ${step + 1} of ${steps.size}: ${current.first}"
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("ZERO → EMPIRE", color = EmpireColors.Gold, fontSize = 28.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(12.dp)); OnboardingStepArt(step); Spacer(Modifier.height(8.dp))
            Text(current.first, color = EmpireColors.TextPrimary, fontSize = 36.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(10.dp))
            Text(current.second, color = EmpireColors.TextSecondary, fontSize = 16.sp, textAlign = TextAlign.Center, lineHeight = 23.sp)
            Spacer(Modifier.height(14.dp))
            Surface(shape = RoundedCornerShape(50), color = EmpireColors.SurfaceHigh) { Text(current.third, modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp), color = EmpireColors.Cyan, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
            Spacer(Modifier.height(22.dp))
            LinearProgressIndicator(progress = { (step + 1) / steps.size.toFloat() }, modifier = Modifier.fillMaxWidth().height(5.dp), color = EmpireColors.Gold, trackColor = EmpireColors.SurfaceHigh)
            Spacer(Modifier.height(16.dp))
            Button(onClick = { onTapSound(); if (step == steps.lastIndex) onComplete() else step++ }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(16.dp)) {
                Text(if (step == steps.lastIndex) "BUILD MY EMPIRE" else "CONTINUE", fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable
private fun CelebrationOverlay(item: MajorCelebration, onShown: () -> Unit, onDismiss: () -> Unit) {
    var visible by remember(item) { mutableStateOf(true) }
    LaunchedEffect(item) { onShown(); delay(2100); visible = false; delay(280); onDismiss() }
    if (!visible) return
    Box(Modifier.fillMaxSize().background(EmpireColors.Void.copy(alpha = .72f)), contentAlignment = Alignment.Center) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = EmpireColors.SurfaceHigh,
            shadowElevation = 28.dp,
            modifier = Modifier
                .padding(24.dp)
                .semantics {
                    liveRegion = LiveRegionMode.Assertive
                    contentDescription = "${item.accent}. ${item.title}. ${item.subtitle}"
                }
        ) {
            Column(Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                MetaSprite(MetaSpriteKind.ACHIEVEMENT, 76.dp)
                Spacer(Modifier.height(14.dp))
                Text(item.accent, color = EmpireColors.Gold, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Text(item.title, color = EmpireColors.TextPrimary, fontSize = 28.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text(item.subtitle, color = EmpireColors.TextSecondary, fontSize = 13.sp, textAlign = TextAlign.Center)
            }
        }
    }
}