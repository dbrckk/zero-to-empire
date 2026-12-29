package com.zerotoempire.game

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Composable
fun CommerceRoot(
    vm: GameViewModel = viewModel(),
    rewardedReady: Boolean = false,
    onRetryRewarded: () -> Unit = {},
) {
    // Restore must not deliver into default state while DataStore is still loading.
    val ready by vm.ready.collectAsStateWithLifecycle()
    if (!ready) return
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val meta by vm.meta.collectAsStateWithLifecycle()
    val billing = remember(context, vm) { PlayBillingGateway(context.applicationContext, vm::persistConsumablePurchase) }
    val consent = remember(activity) { activity?.let(::PrivacyConsentManager) }
    var showStore by remember { mutableStateOf(false) }
    var showPrivacyPolicy by remember { mutableStateOf(false) }
    var owned by remember { mutableStateOf<Set<StoreProduct>>(emptySet()) }
    var prices by remember { mutableStateOf<Map<StoreProduct, String>>(emptyMap()) }
    var purchaseInFlight by remember { mutableStateOf<StoreProduct?>(null) }
    var restoringManually by remember { mutableStateOf(false) }
    var pendingPurchases by remember { mutableStateOf<Set<StoreProduct>>(emptySet()) }
    var status by remember { mutableStateOf<String?>(null) }
    var adsAllowed by remember { mutableStateOf(false) }
    var privacyOptionsRequired by remember { mutableStateOf(false) }
    val boostToast = remember { mutableStateOf<Toast?>(null) }
    DisposableEffect(Unit) { onDispose { boostToast.value?.cancel() } }

    DisposableEffect(billing, activity) {
        billing.connect()
        if (activity != null && consent != null) consent.gather { canRequestAds, _ -> adsAllowed = canRequestAds; privacyOptionsRequired = consent.isPrivacyOptionsRequired() }
        billing.restore { result -> val restored = result.products; if (result is RestoreResult.Success) owned = restored.filterNot { it.consumable }.toSet() else owned = owned + restored.filterNot { it.consumable }; if (purchaseInFlight == null) pendingPurchases = result.pendingProducts; vm.applyEntitlements(restored.filterNot { it.consumable }.toSet(), authoritativePermanentEntitlements = result is RestoreResult.Success); billing.queryPrices { found -> if (found.isNotEmpty()) prices = found } }
        billing.queryPrices { found -> if (found.isNotEmpty()) prices = found }
        onDispose { billing.disconnect() }
    }
    DisposableEffect(lifecycleOwner, billing) {
        var leftForeground = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> leftForeground = true
                Lifecycle.Event.ON_RESUME -> if (leftForeground) {
                    leftForeground = false
                    billing.restore { result ->
                        val restored = result.products
                        if (result is RestoreResult.Success) owned = restored.filterNot { it.consumable }.toSet() else owned = owned + restored.filterNot { it.consumable }
                        if (purchaseInFlight == null) pendingPurchases = result.pendingProducts
                        vm.applyEntitlements(restored.filterNot { it.consumable }.toSet(), authoritativePermanentEntitlements = result is RestoreResult.Success)
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer); onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val activeConsent = consent
    val openPrivacyOptions: (() -> Unit)? = if (privacyOptionsRequired && activeConsent != null) {
        {
            activeConsent.showPrivacyOptions { error ->
                adsAllowed = activeConsent.canRequestAds()
                privacyOptionsRequired = activeConsent.isPrivacyOptionsRequired()
                if (error != null) status = error
            }
        }
    } else null
    EmpireRoot(
        vm,
        rewardedReady = rewardedReady,
        onOpenStore = { showStore = true },
        adsAllowed = adsAllowed && BuildConfig.REWARDED_AD_UNIT_ID.isNotBlank(),
        onRetryRewarded = onRetryRewarded,
        cityCovered = showStore || showPrivacyPolicy || status != null,
        dockContent = {
            if (activity != null) {
                val dock = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(EmpireColors.Void.copy(alpha = .94f), EmpireColors.Void)
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                if (!meta.onboardingCompleted) {
                    FirstEmpireDock(vm, dock)
                } else {
                    Row(
                        modifier = dock,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        EmpireDockButton(
                            label = stringResource(R.string.store),
                            onClick = { GameSfxBus.play(PremiumSfxCue.UI, .7f); showStore = true },
                            modifier = Modifier.weight(1f),
                        ) {
                            MetaSprite(MetaSpriteKind.STORE, 22.dp)
                        }
                        val boostReady = adsAllowed && rewardedReady
                        EmpireDockButton(
                            label = stringResource(when {
                                boostReady -> R.string.boost_cta
                                adsAllowed -> R.string.boost_check
                                else -> R.string.boost_unavailable
                            }),
                            onClick = {
                                if (boostReady) {
                                    GameSfxBus.play(PremiumSfxCue.UI, .7f)
                                    vm.requestProfitBoostAd()
                                } else if (adsAllowed) {
                                    // A retry only loads the offer; it never schedules a video to open later.
                                    onRetryRewarded()
                                    boostToast.value?.cancel()
                                    boostToast.value = Toast.makeText(context, R.string.boost_check_message, Toast.LENGTH_SHORT)
                                        .also { it.show() }
                                }
                            },
                            enabled = adsAllowed,
                            highlighted = boostReady,
                            accent = EmpireColors.Cyan,
                            modifier = Modifier.weight(1f),
                        ) {
                            MetaSprite(MetaSpriteKind.BOOST, 22.dp, active = boostReady)
                        }
                    }
                }
            }
        },
    )
    status?.let { message -> AlertDialog(onDismissRequest = { status = null }, confirmButton = { TextButton(onClick = { status = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("OK") } }, text = { Text(message) }) }
    val diagnosticsAction = if (BuildConfig.DEBUG) {
        { status = LocalBillingDiagnostics.snapshot().toSupportText() }
    } else null
    if (showStore && activity != null) {
        val gemFlow = remember(vm) { vm.state.map { it.gems }.distinctUntilChanged() }
        // Wait for the first lifecycle-aware balance instead of presenting a guessed wallet.
        val gems = gemFlow.collectAsStateWithLifecycle<Int?>(initialValue = null).value
        if (gems != null) StoreDialog(
            gems = gems,
            starterCreditWaiting = StoreProduct.STARTER_PACK in owned && !meta.starterPackOwned,
            owned = owned + buildSet { if (meta.adsRemoved) add(StoreProduct.REMOVE_ADS); if (meta.starterPackOwned) add(StoreProduct.STARTER_PACK) },
            prices = prices,
            purchaseInFlight = purchaseInFlight,
            restoringManually = restoringManually,
            pendingPurchases = pendingPurchases,
            onDismiss = { showStore = false },
            onPrivacyPolicy = { showPrivacyPolicy = true },
            onPrivacyOptions = openPrivacyOptions,
            onDiagnostics = diagnosticsAction,
            onRestore = {
                if (restoringManually || purchaseInFlight != null) return@StoreDialog
                restoringManually = true
                billing.restore { result ->
                    restoringManually = false
                    val restored = result.products
                    if (result is RestoreResult.Success) owned = restored.filterNot { it.consumable }.toSet() else owned = owned + restored.filterNot { it.consumable }
                    if (purchaseInFlight == null) pendingPurchases = result.pendingProducts
                    val missingStarterSpace = vm.applyEntitlements(
                        restored.filterNot { it.consumable }.toSet(),
                        authoritativePermanentEntitlements = result is RestoreResult.Success,
                    )
                    status = when (result) {
                        is RestoreResult.Success -> when {
                            missingStarterSpace > 0 -> context.resources.getQuantityString(
                                R.plurals.store_starter_credit_waiting, missingStarterSpace, missingStarterSpace,
                            )
                            restored.isNotEmpty() -> context.getString(R.string.store_restore_success)
                            result.pendingProducts.isNotEmpty() -> context.getString(R.string.store_restore_pending)
                            else -> context.getString(R.string.store_restore_empty)
                        }
                        is RestoreResult.Failed -> if (restored.isEmpty()) result.reason else context.getString(R.string.store_restore_partial, result.reason)
                    }
                }
            },
            onPurchase = { product ->
                if (purchaseInFlight != null || restoringManually) return@StoreDialog
                val missingSpace = product.missingGemWalletSpace(vm.state.value.gems)
                if (missingSpace > 0) {
                    status = context.resources.getQuantityString(R.plurals.store_gem_space_required, missingSpace, missingSpace)
                    return@StoreDialog
                }
                purchaseInFlight = product
                pendingPurchases = pendingPurchases - product
                billing.purchase(activity, product) { result ->
                    when (result) {
                        is PurchaseResult.Success -> {
                            purchaseInFlight = null
                            pendingPurchases = pendingPurchases - result.product
                            val missingStarterSpace = if (!result.product.consumable) {
                                owned = owned + result.product
                                vm.applyPurchase(result.product, result.transactionId)
                            } else 0
                            status = if (missingStarterSpace > 0) {
                                context.resources.getQuantityString(
                                    R.plurals.store_starter_credit_waiting, missingStarterSpace, missingStarterSpace,
                                )
                            } else context.getString(R.string.store_purchase_success)
                        }
                        PurchaseResult.Cancelled -> {
                            purchaseInFlight = null
                            pendingPurchases = pendingPurchases - product
                        }
                        PurchaseResult.Pending -> {
                            purchaseInFlight = null
                            pendingPurchases = pendingPurchases + product
                            status = context.getString(R.string.store_purchase_pending)
                        }
                        is PurchaseResult.Failed -> {
                            purchaseInFlight = null
                            pendingPurchases = pendingPurchases - product
                            status = result.reason
                        }
                    }
                }
            }
        )
    }
    if (showPrivacyPolicy) PrivacyPolicyDialog(onDismiss = { showPrivacyPolicy = false }, onDiagnostics = diagnosticsAction)
}

@Composable
private fun StoreDialog(
    gems: Int,
    starterCreditWaiting: Boolean,
    owned: Set<StoreProduct>,
    prices: Map<StoreProduct, String>,
    purchaseInFlight: StoreProduct?,
    restoringManually: Boolean,
    pendingPurchases: Set<StoreProduct>,
    onDismiss: () -> Unit,
    onPrivacyPolicy: () -> Unit,
    onPrivacyOptions: (() -> Unit)? = null,
    onDiagnostics: (() -> Unit)?,
    onRestore: () -> Unit,
    onPurchase: (StoreProduct) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EmpireColors.Void,
        shape = RoundedCornerShape(24.dp),
        title = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MetaSprite(MetaSpriteKind.STORE, 32.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.store_title), color = EmpireColors.Gold, fontWeight = FontWeight.Black, fontSize = 17.sp)
                }
                TextButton(
                    onClick = onRestore,
                    enabled = purchaseInFlight == null && !restoringManually,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .border(1.dp, Color.White.copy(alpha = .30f), RoundedCornerShape(9.dp)),
                    shape = RoundedCornerShape(9.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = EmpireColors.TextPrimary.copy(alpha = .92f),
                        disabledContentColor = EmpireColors.LockedInk,
                    ),
                ) {
                    Text(
                        stringResource(if (restoringManually) R.string.store_restore_working else R.string.restore_purchases),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        fontWeight = FontWeight.Bold, fontSize = 11.sp,
                    )
                }
            }
        },
        text = {
            Box(Modifier.heightIn(max = 505.dp)) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    stringResource(if (prices.isEmpty()) R.string.store_price_notice else R.string.store_legal),
                    color = EmpireColors.TextSecondary,
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp,
                )
                if (pendingPurchases.isNotEmpty()) {
                    Text(
                        stringResource(R.string.store_pending_notice),
                        color = EmpireColors.Gold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                StoreRow(stringResource(R.string.store_remove_ads), stringResource(R.string.store_remove_ads_desc), StoreProduct.REMOVE_ADS in owned, prices[StoreProduct.REMOVE_ADS], purchaseInFlight, pendingPurchases, StoreProduct.REMOVE_ADS, MetaSpriteKind.LEGACY, iconRes = R.drawable.zte_store_wave2_ad_shield_final, restoreBusy = restoringManually) { onPurchase(StoreProduct.REMOVE_ADS) }
                StoreRow(stringResource(R.string.store_starter_pack), stringResource(R.string.store_starter_pack_desc), StoreProduct.STARTER_PACK in owned, prices[StoreProduct.STARTER_PACK], purchaseInFlight, pendingPurchases, StoreProduct.STARTER_PACK, MetaSpriteKind.BOOST, badge = stringResource(R.string.store_best_value), iconRes = R.drawable.zte_store_wave2_starter_pack_final, missingWalletSpace = StoreProduct.STARTER_PACK.missingGemWalletSpace(gems), awaitingCredit = starterCreditWaiting, restoreBusy = restoringManually) { onPurchase(StoreProduct.STARTER_PACK) }
                StoreRow(stringResource(R.string.store_120_gems), stringResource(R.string.store_120_gems_desc), false, prices[StoreProduct.GEM_PACK_SMALL], purchaseInFlight, pendingPurchases, StoreProduct.GEM_PACK_SMALL, MetaSpriteKind.GEM, iconRes = R.drawable.zte_store_wave2_gems_120_final, missingWalletSpace = StoreProduct.GEM_PACK_SMALL.missingGemWalletSpace(gems), restoreBusy = restoringManually) { onPurchase(StoreProduct.GEM_PACK_SMALL) }
                StoreRow(stringResource(R.string.store_650_gems), stringResource(R.string.store_650_gems_desc), false, prices[StoreProduct.GEM_PACK_MEDIUM], purchaseInFlight, pendingPurchases, StoreProduct.GEM_PACK_MEDIUM, MetaSpriteKind.GEM, iconRes = R.drawable.zte_store_wave2_gems_650_final, missingWalletSpace = StoreProduct.GEM_PACK_MEDIUM.missingGemWalletSpace(gems), restoreBusy = restoringManually) { onPurchase(StoreProduct.GEM_PACK_MEDIUM) }
                val linkColors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFBCCBFF))
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val linkModifier = Modifier
                            .heightIn(min = 32.dp)
                            .background(EmpireColors.SurfaceHigh.copy(alpha = .62f), RoundedCornerShape(8.dp))
                            .border(1.dp, Color.White.copy(alpha = .12f), RoundedCornerShape(8.dp))
                        TextButton(
                            onClick = onPrivacyPolicy,
                            modifier = linkModifier,
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 5.dp, vertical = 0.dp),
                            colors = linkColors,
                        ) { Text(stringResource(R.string.privacy_policy), fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
                        if (onPrivacyOptions != null) {
                            TextButton(
                                onClick = onPrivacyOptions,
                                modifier = linkModifier,
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 5.dp, vertical = 0.dp),
                                colors = linkColors,
                            ) { Text(stringResource(R.string.privacy), fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
                        }
                    }
                }
            }
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(26.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, EmpireColors.Void)
                        )
                    )
            )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .border(1.dp, EmpireColors.Gold.copy(alpha = .58f), RoundedCornerShape(12.dp)),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = EmpireColors.GoldBright),
            ) {
                Text(stringResource(R.string.close), fontWeight = FontWeight.Black, fontSize = 12.sp)
            }
        },
    )
}

@Composable
private fun StoreRow(
    title: String,
    subtitle: String,
    owned: Boolean,
    price: String?,
    purchaseInFlight: StoreProduct?,
    pendingPurchases: Set<StoreProduct>,
    product: StoreProduct,
    kind: MetaSpriteKind,
    badge: String? = null,
    iconRes: Int? = null,
    missingWalletSpace: Int = 0,
    awaitingCredit: Boolean = false,
    restoreBusy: Boolean = false,
    purchase: () -> Unit
) {
    val pending = product in pendingPurchases
    val processing = purchaseInFlight == product && !pending
    val fitsWallet = missingWalletSpace == 0
    val enabled = !owned && !awaitingCredit && purchaseInFlight == null && !pending && fitsWallet && !restoreBusy
    val actionLabel = when {
        awaitingCredit -> stringResource(R.string.store_starter_credit_label)
        owned -> stringResource(R.string.owned)
        pending -> stringResource(R.string.pending)
        processing -> stringResource(R.string.processing)
        !fitsWallet -> stringResource(R.string.goals_wallet_short)
        price.isNullOrBlank() -> stringResource(R.string.store_see_price)
        else -> stringResource(R.string.buy)
    }
    val talkbackLabel = if (enabled && !price.isNullOrBlank()) {
        stringResource(R.string.store_action_with_price, title, actionLabel, price)
    } else {
        stringResource(R.string.store_action_description, title, actionLabel)
    }
    val fontScale = LocalDensity.current.fontScale

    EmpirePanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        accent = if (owned) EmpireColors.Cyan else EmpireColors.Gold,
        strong = enabled && badge != null,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(10.dp)) {
            val stacked = maxWidth < 276.dp || fontScale >= 1.20f
            val details: @Composable (Modifier) -> Unit = { detailsModifier ->
                Column(detailsModifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    if (badge != null) {
                        Box(
                            Modifier
                                .background(EmpireColors.Gold.copy(alpha = .18f), RoundedCornerShape(6.dp))
                                .border(1.dp, EmpireColors.Gold.copy(alpha = .45f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(badge, color = EmpireColors.GoldBright, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        }
                    }
                    Text(title, color = EmpireColors.TextPrimary, fontWeight = FontWeight.Black, fontSize = 13.sp)
                    Text(subtitle, color = Color(0xFFD6E1EF), fontSize = 11.sp, lineHeight = 15.sp)
                    if (awaitingCredit) {
                        Text(
                            if (fitsWallet) stringResource(R.string.store_starter_credit_ready)
                            else pluralStringResource(R.plurals.store_starter_credit_waiting, missingWalletSpace, missingWalletSpace),
                            color = EmpireColors.TextSecondary, fontSize = 11.sp,
                        )
                    } else if (!owned && !pending && !processing && !fitsWallet) {
                        Text(
                            pluralStringResource(R.plurals.store_gem_space_required, missingWalletSpace, missingWalletSpace),
                            color = EmpireColors.TextSecondary, fontSize = 11.sp,
                        )
                    }
                    if (!owned && !price.isNullOrBlank()) {
                        Text(price, color = EmpireColors.GoldBright, fontSize = 13.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
            val icon: @Composable () -> Unit = {
                if (iconRes != null) Wave2StoreIcon(iconRes, 38.dp) else MetaSprite(kind, 34.dp, active = !owned)
            }
            val action: @Composable (Modifier) -> Unit = { actionModifier ->
                EmpireGoldButton(
                    text = actionLabel,
                    onClick = purchase,
                    enabled = enabled,
                    textSize = 11,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = actionModifier.semantics { contentDescription = talkbackLabel },
                    maxTextLines = 2,
                )
            }
            if (stacked) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        icon()
                        details(Modifier.weight(1f))
                    }
                    action(Modifier.fillMaxWidth())
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    icon()
                    details(Modifier.weight(1f))
                    action(Modifier.widthIn(min = 88.dp, max = 118.dp))
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
