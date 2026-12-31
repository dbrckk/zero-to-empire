package com.zerotoempire.game

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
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
    adsAllowed: Boolean = false,
    onRetryRewarded: () -> Unit = {},
    cityCovered: Boolean = false,
    dockContent: @Composable () -> Unit = {},
) {
    val celebration by vm.celebration.collectAsStateWithLifecycle()
    val offlineReceipt by vm.offlineReceipt.collectAsStateWithLifecycle()
    var tab by remember { mutableStateOf(PremiumTab.EMPIRE) }
    var requestedUpgrade by remember { mutableStateOf<String?>(null) }
    var offlineMissionFocusId by remember { mutableStateOf<String?>(null) }
    var offlineDistrictFocusId by remember { mutableStateOf<Int?>(null) }
    var offlineManagerFocusId by remember { mutableStateOf<Int?>(null) }

    Box(Modifier.fillMaxSize()) {
        PremiumZeroToEmpireApp(
            vm, tab, onTabSelected = {
                if (it != PremiumTab.UPGRADES) requestedUpgrade = null
                offlineMissionFocusId = null
                offlineDistrictFocusId = null
                offlineManagerFocusId = null
                tab = it
            },
            requestedUpgradeId = requestedUpgrade,
            offlineMissionFocusId = offlineMissionFocusId,
            requestedDistrictId = offlineDistrictFocusId,
            offlineManagerFocusId = offlineManagerFocusId,
            onDistrictRequestHandled = { offlineDistrictFocusId = null },
            onUpgradeRequestHandled = { requestedUpgrade = null },
            dockContent = {
                SaveRetryStrip(vm)
                if (!cityCovered && celebration == null && offlineReceipt == null) {
                    BriefOfflineCreditStrip(vm)
                }
                dockContent()
            },
            cityCovered = cityCovered || celebration?.let { it.copyId != "new_era" } == true || offlineReceipt != null,
        )
        celebration?.let { item ->
            val era = item.eraIndex?.takeIf { item.copyId == "new_era" }?.let { EmpireEras.catalog.getOrNull(it) }
            if (era != null) {
                // A receipt has priority. The city otherwise stays playable
                // underneath this decorative, non-clickable announcement.
                if (offlineReceipt == null && !cityCovered) {
                    EraArrivalBanner(item, era, onDismiss = vm::dismissCelebration)
                }
            } else {
                CelebrationOverlay(item, onDismiss = vm::dismissCelebration)
            }
        }
        offlineReceipt?.let { receipt ->
            val state by vm.state.collectAsStateWithLifecycle()
            val meta by vm.meta.collectAsStateWithLifecycle()
            val mission = nextCampaignMission(Progression.missions(state, meta), state.gems)
            val receiptDistrict = remember(receipt.readyDistrictId, state.businesses) {
                state.businesses.firstOrNull { it.id == receipt.readyDistrictId && it.level == 0 }
            }
            // Keep the specific read-only shortcuts in place when automatic upgrades
            // use part of the wallet, but show the new funding gap instead.
            val constructionPrice = remember(receiptDistrict) { receiptDistrict?.let { BulkPurchase.cost(it, 1) } }
            val visibility = ContentUnlocks.businessVisibilityBracket(state.eraLifetimeCash)
            val readyDistrict = remember(receiptDistrict, constructionPrice, visibility) {
                receiptDistrict?.takeIf { lot ->
                    constructionPrice != null && constructionPrice.isFinite() && constructionPrice > 0.0 &&
                        ContentUnlocks.isBusinessVisible(lot.id, visibility)
                }
            }
            val readyManager = remember(receipt.readyManagerId, state.hiredManagerIds, state.businesses, visibility) {
                receipt.readyManagerId?.let { offlineManagerPreview(state, it) }
            }
            val districtShortfall = if (readyDistrict != null) ((constructionPrice ?: 0.0) - state.cash).coerceAtLeast(0.0) else 0.0
            val managerShortfall = readyManager?.let { (it.cost - state.cash).coerceAtLeast(0.0) } ?: 0.0
            // The city goal's identity need not be recalculated on each cash tick.
            val districtFirst = remember(readyDistrict?.id, readyManager?.businessId,
                state.businesses, state.hiredManagerIds, state.prestigePoints, visibility) {
                readyDistrict != null && readyManager != null &&
                    (firstIndustrialFrontier(state) as? IndustrialFrontier.Expand)?.nextLot?.id == readyDistrict.id
            }
            val readyManagerBasePerMinute = remember(
                readyManager, state.businesses, state.prestigePoints, state.upgradeRanks, state.transcendenceMultiplier,
            ) {
                readyManager?.let { manager ->
                    OfflineProgress.managerCashPerMinute(
                        state.businesses.firstOrNull { it.id == manager.businessId },
                        manager,
                        state.permanentIncomeMultiplier,
                    )
                } ?: 0.0
            }
            OfflineReturnDialog(
                receipt = receipt,
                readyDistrict = readyDistrict,
                districtFirst = districtFirst,
                districtShortfall = districtShortfall,
                managerShortfall = managerShortfall,
                readyManager = readyManager,
                readyManagerBasePerMinute = readyManagerBasePerMinute,
                onInspectDistrict = { id ->
                    vm.dismissOfflineReward()
                    offlineMissionFocusId = null
                    requestedUpgrade = null
                    offlineManagerFocusId = null
                    offlineDistrictFocusId = id
                    tab = PremiumTab.EMPIRE
                },
                showBonus = adsAllowed && receipt.reward.canDoubleInto(state.cash),
                rewardedReady = rewardedReady,
                offlineRank = state.upgradeRanks["offline"] ?: 0,
                mission = mission,
                missionRewardFits = mission?.let { goalRewardFitsWallet(state.gems, it.rewardGems.toLong()) } == true,
                onOpenGoals = {
                    vm.dismissOfflineReward()
                    requestedUpgrade = null
                    offlineMissionFocusId = mission?.id
                    offlineManagerFocusId = null
                    tab = PremiumTab.GOALS
                },
                onCollect = vm::dismissOfflineReward,
                onOpenManagers = {
                    vm.dismissOfflineReward()
                    offlineMissionFocusId = null
                    offlineDistrictFocusId = null
                    requestedUpgrade = null
                    // The profile remains inspectable even if cash changed; its
                    // own hire control still enforces the live budget.
                    offlineManagerFocusId = readyManager?.businessId?.takeIf {
                        offlineManagerPreview(vm.state.value, it) != null
                    }
                    tab = PremiumTab.MANAGERS
                },
                onOpenOfflineUpgrade = {
                    vm.dismissOfflineReward()
                    offlineMissionFocusId = null
                    offlineManagerFocusId = null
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
private fun BriefOfflineCreditStrip(vm: GameViewModel) {
    val credited by vm.briefOfflineCredit.collectAsStateWithLifecycle()
    val amount = credited ?: return
    EmpirePanel(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 3.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        accent = EmpireColors.Cyan,
    ) {
        Text(
            text = stringResource(R.string.offline_brief_credit, moneyV2(amount)),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            color = EmpireColors.TextPrimary,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SaveRetryStrip(vm: GameViewModel) {
    val retryAvailable by vm.saveRetryAvailable.collectAsStateWithLifecycle()
    if (!retryAvailable) return
    EmpirePanel(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        accent = EmpireColors.GoldBright,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                stringResource(R.string.progress_save_not_confirmed),
                color = EmpireColors.GoldBright,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            Text(
                stringResource(R.string.progress_save_retry_detail),
                color = EmpireColors.TextSecondary,
                fontSize = 11.sp,
            )
            TextButton(
                onClick = vm::retryProgressSave,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.progress_save_retry_action), color = EmpireColors.Cyan)
            }
        }
    }
}

@Composable
private fun OfflineReturnDialog(
    receipt: OfflineReceipt,
    readyDistrict: Business?,
    districtFirst: Boolean,
    districtShortfall: Double,
    managerShortfall: Double,
    readyManager: Manager?,
    readyManagerBasePerMinute: Double,
    onInspectDistrict: (Int) -> Unit,
    showBonus: Boolean,
    rewardedReady: Boolean,
    offlineRank: Int,
    mission: Mission?,
    missionRewardFits: Boolean,
    onOpenGoals: () -> Unit,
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
    var showAllBusinessRates by remember(reward) { mutableStateOf(false) }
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
                            stringResource(
                                R.string.offline_total_credited,
                                EmpireNumberFormat.money(EconomyMath.safeAdd(reward.cash, receipt.additionalCash)),
                            ),
                            color = EmpireColors.GoldBright,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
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
                Text(
                    stringResource(R.string.offline_already_credited),
                    color = EmpireColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                )
                // Give a newly funded route the first action slot. Detailed rates
                // and the optional video must not hide the way back into play.
                if (readyManager != null || readyDistrict != null) {
                    OfflineFundedActions(
                        manager = readyManager,
                        basePerMinute = readyManagerBasePerMinute,
                        district = readyDistrict,
                        districtFirst = districtFirst,
                        districtShortfall = districtShortfall,
                        managerShortfall = managerShortfall,
                        onOpenManager = onOpenManagers,
                        onInspectDistrict = onInspectDistrict,
                    )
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
                if (reward.businessRates.isEmpty()) {
                    Text(sourceLabel, color = EmpireColors.TextSecondary, fontSize = 11.sp)
                } else {
                    TextButton(
                        onClick = {
                            showIncomeDetails = !showIncomeDetails
                            if (!showIncomeDetails) showAllBusinessRates = false
                        },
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
                        val rates = if (showAllBusinessRates) reward.businessRates else reward.businessRates.take(3)
                        rates.forEach { entry ->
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
                        if (reward.businessRates.size > 3) {
                            TextButton(
                                onClick = { showAllBusinessRates = !showAllBusinessRates },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) {
                                Text(
                                    stringResource(
                                        if (showAllBusinessRates) R.string.offline_top_business_rates
                                        else R.string.offline_all_business_rates,
                                    ),
                                    color = EmpireColors.Cyan, fontWeight = FontWeight.Bold,
                                )
                            }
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
                if (readyManager == null) {
                    TextButton(
                        onClick = onOpenManagers,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.offline_open_managers), color = EmpireColors.Cyan, fontWeight = FontWeight.Bold)
                    }
                }
                if (mission != null) {
                    OfflineMissionHandoff(mission, missionRewardFits, onOpenGoals)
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

@Composable
private fun OfflineFundedActions(
    manager: Manager?,
    basePerMinute: Double,
    district: Business?,
    districtFirst: Boolean,
    districtShortfall: Double,
    managerShortfall: Double,
    onOpenManager: () -> Unit,
    onInspectDistrict: (Int) -> Unit,
) {
    EmpirePanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        accent = EmpireColors.Cyan,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp)) {
            Text(
                stringResource(
                    if (districtShortfall > 0.0 || managerShortfall > 0.0) R.string.offline_updated_actions
                    else R.string.offline_funded_actions,
                ),
                color = EmpireColors.Cyan,
                fontWeight = FontWeight.Black,
                fontSize = 11.sp,
            )
            if (districtFirst && district != null) OfflineDistrictPreviewAction(district, districtShortfall, onInspectDistrict)
            if (manager != null) {
                TextButton(
                    onClick = onOpenManager,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(
                        stringResource(
                            R.string.offline_inspect_ready_manager,
                            manager.name,
                            EmpireNumberFormat.money(manager.cost),
                        ),
                        color = EmpireColors.GoldBright,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                }
                OfflineFundingGap(managerShortfall)
                if (basePerMinute > 0.0) {
                    Text(
                        stringResource(R.string.offline_funded_manager_rate, EmpireNumberFormat.money(basePerMinute)),
                        color = EmpireColors.TextSecondary,
                        fontSize = 12.sp,
                    )
                }
            }
            if (!districtFirst && district != null) OfflineDistrictPreviewAction(district, districtShortfall, onInspectDistrict)
        }
    }
}

@Composable
private fun OfflineDistrictPreviewAction(district: Business, shortfall: Double, onInspectDistrict: (Int) -> Unit) {
    TextButton(
        onClick = { onInspectDistrict(district.id) },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        Text(
            stringResource(
                if (shortfall > 0.0) R.string.offline_inspect_district else R.string.offline_inspect_ready_district,
                businessName(district),
                EmpireNumberFormat.money(BulkPurchase.cost(district, 1)),
            ),
            color = EmpireColors.GoldBright,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
    OfflineFundingGap(shortfall)
}

@Composable
private fun OfflineFundingGap(shortfall: Double) {
    if (shortfall > 0.0) {
        Text(
            stringResource(R.string.offline_action_shortfall, EmpireNumberFormat.money(shortfall)),
            color = EmpireColors.TextSecondary,
            fontSize = 12.sp,
        )
    }
}

/** The next step is a shortcut, never a reward claim or a video request. */
@Composable
private fun OfflineMissionHandoff(mission: Mission, rewardFits: Boolean, onOpenGoals: () -> Unit) {
    val ready = mission.completed && rewardFits
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        HorizontalDivider(color = EmpireColors.TextSecondary.copy(alpha = .24f))
        Text(
            stringResource(if (ready) R.string.goals_focus_reward else R.string.offline_mission_heading),
            color = if (ready) EmpireColors.GoldBright else EmpireColors.Cyan,
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
        )
        Text(missionTitle(mission), color = EmpireColors.TextPrimary, fontSize = 12.sp)
        Text(
            when {
                !mission.completed -> missionProgressNote(mission)
                ready -> stringResource(R.string.goals_reward_gems, mission.rewardGems)
                else -> stringResource(R.string.goals_wallet_short)
            },
            color = EmpireColors.TextSecondary,
            fontSize = 11.sp,
        )
        TextButton(
            onClick = onOpenGoals,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.offline_open_goals), color = EmpireColors.Cyan, fontWeight = FontWeight.Bold)
        }
    }
}

/** A recent, read-only record from the current save session. */
@Composable
internal fun OfflineReportDialog(report: OfflineReport, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.offline_report_title)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(R.string.offline_total_credited, EmpireNumberFormat.money(report.totalCash)),
                    fontWeight = FontWeight.Bold,
                )
                Text(stringResource(R.string.offline_paid_duration, formatOfflineDuration(report.paidSeconds)))
                Text(stringResource(R.string.offline_report_read_only))
                if (report.additionalReturns > 0) {
                    HorizontalDivider()
                    Text(stringResource(
                        R.string.offline_report_initial_credit, EmpireNumberFormat.money(report.initialCash),
                    ))
                }
                if (report.initialBoostCash > 0.0) {
                    Text(stringResource(
                        R.string.offline_report_initial_boost, EmpireNumberFormat.money(report.initialBoostCash),
                    ))
                }
                if (report.additionalReturns > 0) {
                    Text(stringResource(
                        R.string.offline_report_later_credit, EmpireNumberFormat.money(report.additionalCash),
                    ))
                    Text(pluralStringResource(
                        R.plurals.offline_additional_returns,
                        report.additionalReturns,
                        report.additionalReturns,
                        formatOfflineDuration(report.additionalPaidSeconds),
                    ))
                }
                if (report.initialBusinessRates.isNotEmpty()) Text(stringResource(R.string.offline_report_initial_rates))
                report.initialBusinessRates.forEach { rate ->
                    Text(stringResource(
                        R.string.offline_breakdown_business_rate,
                        businessName(rate.business), EmpireNumberFormat.money(rate.cashPerMinute),
                    ))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.close))
            }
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
private fun EraArrivalBanner(item: MajorCelebration, era: EmpireEra, onDismiss: () -> Unit) {
    val title = eraName(era)
    val heading = stringResource(R.string.city_era_arrival)
    val message = eraSubtitle(era)
    val accent = eraSceneAccent(era.index)
    val art = shareEraArt(era.index)
    LaunchedEffect(item) {
        delay(5500L)
        onDismiss()
    }
    Box(
        modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(top = 52.dp, start = 16.dp, end = 16.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        EmpirePanel(
            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().clearAndSetSemantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = "$heading. $title. $message"
            },
            shape = RoundedCornerShape(18.dp),
            accent = accent,
            strong = true,
        ) {
            Row(
                Modifier.fillMaxWidth().padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(60.dp).clip(RoundedCornerShape(10.dp))
                        .background(Brush.verticalGradient(listOf(accent.copy(alpha = .26f), Color(0xFF0A1426)))),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painterResource(art.near), contentDescription = null,
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(29.dp),
                        contentScale = ContentScale.Crop, alpha = .62f,
                    )
                    Image(painterResource(art.landmark), contentDescription = null, modifier = Modifier.size(54.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(heading, color = EmpireColors.GoldBright, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    Text(title, color = EmpireColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Black)
                    Text(message, color = EmpireColors.TextSecondary, fontSize = 11.sp)
                }
            }
        }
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
