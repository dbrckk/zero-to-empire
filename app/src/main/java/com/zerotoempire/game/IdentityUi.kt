package com.zerotoempire.game

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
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
fun EmpireRoot(
    vm: GameViewModel = viewModel(),
    rewardedReady: Boolean = false,
    onOpenStore: () -> Unit = {},
    adsAllowed: Boolean = false,
    onRetryRewarded: () -> Unit = {},
    cityCovered: Boolean = false,
    dockContent: @Composable () -> Unit = {},
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val celebration by vm.celebration.collectAsStateWithLifecycle()
    val offlineReceipt by vm.offlineReceipt.collectAsStateWithLifecycle()
    var tab by remember { mutableStateOf(PremiumTab.EMPIRE) }
    var requestedUpgrade by remember { mutableStateOf<String?>(null) }

    Box(Modifier.fillMaxSize()) {
        PremiumZeroToEmpireApp(
            vm, tab, onTabSelected = {
                if (it != PremiumTab.UPGRADES) requestedUpgrade = null
                tab = it
            },
            requestedUpgradeId = requestedUpgrade,
            onUpgradeRequestHandled = { requestedUpgrade = null },
            onOpenStore = onOpenStore, dockContent = dockContent,
            cityCovered = cityCovered || celebration != null || offlineReceipt != null,
        )
        // A single celebration surface owns major milestone/era feedback. The
        // visual-only CinematicRuntimeTransitionOverlay in GrowthRuntime adds a
        // short, non-blocking punctuation and never duplicates this dialog.
        celebration?.let { item ->
            CelebrationOverlay(
                item = item,
                onDismiss = vm::dismissCelebration
            )
        }
        offlineReceipt?.let { receipt ->
            OfflineReturnDialog(
                receipt = receipt,
                showBonus = adsAllowed && receipt.reward.canDoubleInto(state.cash),
                rewardedReady = rewardedReady,
                offlineRank = state.upgradeRanks["offline"] ?: 0,
                onCollect = vm::dismissOfflineReward,
                onOpenManagers = {
                    vm.dismissOfflineReward()
                    tab = PremiumTab.MANAGERS
                },
                onOpenOfflineUpgrade = {
                    vm.dismissOfflineReward()
                    requestedUpgrade = "offline"
                    tab = PremiumTab.UPGRADES
                },
                onDouble = vm::requestDoubleOfflineAd,
                onRetryRewarded = onRetryRewarded,
            )
        }
    }
}

@Composable
private fun OfflineReturnDialog(
    receipt: OfflineReceipt,
    showBonus: Boolean,
    rewardedReady: Boolean,
    offlineRank: Int,
    onCollect: () -> Unit,
    onOpenManagers: () -> Unit,
    onOpenOfflineUpgrade: () -> Unit,
    onDouble: () -> Unit,
    onRetryRewarded: () -> Unit,
) {
    val reward = receipt.reward
    val capped = reward.elapsedSeconds > reward.paidSeconds
    val reducedMotion = MotionQuality.reducedMotion(LocalContext.current)
    var showIncomeDetails by remember(reward) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onCollect,
        containerColor = EmpireColors.Void,
        shape = RoundedCornerShape(24.dp),
        title = {
            Column {
                Text(stringResource(R.string.offline_title), color = EmpireColors.Gold, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Text(stringResource(R.string.offline_headline), color = EmpireColors.TextPrimary, fontSize = 21.sp, fontWeight = FontWeight.Black)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                EmpirePanel(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    accent = EmpireColors.Gold,
                    strong = true,
                ) {
                    Column(Modifier.padding(14.dp)) {
                        if (reducedMotion) {
                            Text(
                                "+" + EmpireNumberFormat.money(reward.cash),
                                color = EmpireColors.GoldBright,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Black,
                            )
                        } else {
                            AnimatedMoneyText(
                                value = reward.cash,
                                prefix = "+",
                                startFromZero = true,
                                color = EmpireColors.GoldBright,
                                fontSize = 30.sp,
                            )
                        }
                        Text(
                            if (capped) {
                                stringResource(
                                    R.string.offline_paid_duration_capped,
                                    formatOfflineDuration(reward.paidSeconds),
                                    formatOfflineDuration(reward.elapsedSeconds),
                                )
                            } else {
                                stringResource(R.string.offline_paid_duration, formatOfflineDuration(reward.paidSeconds))
                            },
                            color = EmpireColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
                if (receipt.additionalCash > 0.0) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            stringResource(R.string.offline_additional_credit, EmpireNumberFormat.money(receipt.additionalCash)),
                            color = EmpireColors.TextPrimary,
                            fontSize = 12.sp,
                        )
                        Text(
                            pluralStringResource(
                                R.plurals.offline_additional_returns,
                                receipt.additionalReturns,
                                receipt.additionalReturns,
                                formatOfflineDuration(receipt.additionalPaidSeconds),
                            ),
                            color = EmpireColors.TextSecondary,
                            fontSize = 11.sp,
                        )
                    }
                }
                if (capped) {
                    val nextCap = OfflineProgress.nextCapHours(offlineRank)
                    if (nextCap != null) {
                        TextButton(onClick = onOpenOfflineUpgrade, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Text(
                                stringResource(R.string.offline_open_cap_upgrade, nextCap),
                                color = EmpireColors.Cyan, fontWeight = FontWeight.Bold,
                            )
                        }
                    } else {
                        Text(
                            stringResource(R.string.offline_cap_maxed, OfflineProgress.capHours(offlineRank)),
                            color = EmpireColors.TextSecondary, fontSize = 11.sp,
                        )
                    }
                }
                val sourceLabel = if (reward.managerRunBusinesses == 0) {
                    stringResource(R.string.offline_manager_note)
                } else {
                    pluralStringResource(
                        R.plurals.offline_producing_businesses,
                        reward.managerRunBusinesses,
                        reward.managerRunBusinesses,
                    )
                }
                if (reward.leadingBusinessRates.isEmpty()) {
                    Text(sourceLabel, color = EmpireColors.TextSecondary, fontSize = 11.sp)
                } else {
                    TextButton(
                        onClick = { showIncomeDetails = !showIncomeDetails },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                    ) {
                        Text(
                            stringResource(
                                if (showIncomeDetails) R.string.offline_hide_breakdown
                                else R.string.offline_show_breakdown,
                                sourceLabel,
                            ),
                            color = EmpireColors.Cyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    if (showIncomeDetails) {
                        Text(
                            stringResource(R.string.offline_breakdown_base_note),
                            color = EmpireColors.TextSecondary,
                            fontSize = 11.sp,
                        )
                        reward.leadingBusinessRates.forEach { entry ->
                            Text(
                                stringResource(
                                    R.string.offline_breakdown_business_rate,
                                    businessName(entry.business),
                                    EmpireNumberFormat.money(entry.cashPerMinute),
                                ),
                                color = EmpireColors.TextPrimary,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
                if (reward.temporaryBonusCash > reward.cash * 1e-8) {
                    Text(
                        stringResource(R.string.offline_temporary_bonus, EmpireNumberFormat.money(reward.temporaryBonusCash)),
                        color = EmpireColors.Cyan,
                        fontSize = 11.sp,
                    )
                }
                Text(
                    stringResource(R.string.offline_already_credited),
                    color = EmpireColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                )
                TextButton(
                    onClick = onOpenManagers,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.offline_open_managers), color = EmpireColors.Cyan, fontWeight = FontWeight.Bold)
                }
                if (showBonus) {
                    HorizontalDivider(color = EmpireColors.TextSecondary.copy(alpha = .24f))
                    Text(
                        stringResource(R.string.offline_optional_bonus, EmpireNumberFormat.money(reward.cash)),
                        color = EmpireColors.TextSecondary,
                        fontSize = 11.sp,
                    )
                    // Same button slot before and after the video loads. Retry only
                    // requests inventory; watching still requires a separate tap.
                    TextButton(
                        onClick = if (rewardedReady) onDouble else onRetryRewarded,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Text(
                            stringResource(if (rewardedReady) R.string.offline_double else R.string.offline_video_retry),
                            color = EmpireColors.Gold,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }
            }
        },
        confirmButton = {
            EmpireGoldButton(
                text = stringResource(R.string.offline_continue),
                onClick = onCollect,
                textSize = 12,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            )
        },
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
private fun CelebrationOverlay(item: MajorCelebration, onDismiss: () -> Unit) {
    val reducedMotion = MotionQuality.reducedMotion(LocalContext.current)
    val isGoalReceipt = item.copyId == "goal_batch"
    val compact = reducedMotion || isGoalReceipt
    var visible by remember(item, reducedMotion) { mutableStateOf(true) }
    LaunchedEffect(item, reducedMotion) {
        delay(when {
            isGoalReceipt -> 5500L
            compact -> 3200L
            else -> 1500L
        })
        visible = false
        if (!compact) delay(220L)
        onDismiss()
    }
    if (!visible) return
    val title = celebrationTitle(item)
    val subtitle = celebrationSubtitle(item)
    if (compact) {
        Box(
            modifier = Modifier.fillMaxSize().statusBarsPadding().padding(top = 54.dp, start = 16.dp, end = 16.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            EmpirePanel(
                shape = RoundedCornerShape(14.dp),
                accent = EmpireColors.Gold,
                modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().clearAndSetSemantics {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = "$title. $subtitle"
                },
            ) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text(title, color = EmpireColors.GoldBright, fontSize = 14.sp, fontWeight = FontWeight.Black)
                    Text(subtitle, color = EmpireColors.TextSecondary, fontSize = 12.sp)
                }
            }
        }
        return
    }
    Box(Modifier.fillMaxSize().background(EmpireColors.Void.copy(alpha = .72f)), contentAlignment = Alignment.Center) {
        EmpirePanel(
            shape = RoundedCornerShape(28.dp),
            accent = EmpireColors.Gold,
            strong = true,
            modifier = Modifier
                .padding(24.dp)
                .semantics {
                    liveRegion = LiveRegionMode.Assertive
                    contentDescription = "${item.accent}. $title. $subtitle"
                },
        ) {
            Column(Modifier.padding(26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Wave2CelebrationSprite(copyId = item.copyId.orEmpty(), size = 86.dp)
                Spacer(Modifier.height(10.dp))
                Text(item.accent, color = EmpireColors.Gold, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Text(title, color = EmpireColors.TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text(subtitle, color = EmpireColors.TextSecondary, fontSize = 13.sp, textAlign = TextAlign.Center)
            }
        }
    }
}
