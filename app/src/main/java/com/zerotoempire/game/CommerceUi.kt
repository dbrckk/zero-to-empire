package com.zerotoempire.game

import androidx.compose.ui.res.stringResource
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay

@Composable
fun CommerceRoot(vm: GameViewModel = viewModel()) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val meta by vm.meta.collectAsStateWithLifecycle()
    val gameState by vm.state.collectAsStateWithLifecycle()
    var boostNow by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(gameState.boostEndsAtMillis) {
        while (gameState.boostEndsAtMillis > System.currentTimeMillis()) {
            boostNow = System.currentTimeMillis()
            delay(1000)
        }
        boostNow = System.currentTimeMillis()
    }
    val boostLeft = (gameState.boostEndsAtMillis - boostNow).coerceAtLeast(0L)
    val boostMinutes = boostLeft / 60_000L
    val boostSeconds = (boostLeft / 1000L) % 60L
    val boostLabel = if (boostLeft > 0L) {
        stringResource(R.string.boost_active_countdown, "%d:%02d".format(boostMinutes, boostSeconds))
    } else {
        stringResource(R.string.boost_cta)
    }
    val billing = remember(context) { PlayBillingGateway(context.applicationContext) }
    val rewarded = remember(context) { AdMobRewardedGateway(context.applicationContext) }
    val consent = remember(activity) { activity?.let(::PrivacyConsentManager) }
    var showStore by remember { mutableStateOf(false) }
    var showPrivacyPolicy by remember { mutableStateOf(false) }
    var owned by remember { mutableStateOf<Set<StoreProduct>>(emptySet()) }
    var prices by remember { mutableStateOf<Map<StoreProduct, String>>(emptyMap()) }
    var purchaseInFlight by remember { mutableStateOf<StoreProduct?>(null) }
    var pendingPurchases by remember { mutableStateOf<Set<StoreProduct>>(emptySet()) }
    var status by remember { mutableStateOf<String?>(null) }
    var adsAllowed by remember { mutableStateOf(false) }
    var privacyOptionsRequired by remember { mutableStateOf(false) }

    DisposableEffect(billing, activity) {
        billing.connect()
        if (activity != null && consent != null) consent.gather { canRequestAds, _ -> adsAllowed = canRequestAds; rewarded.setEnabled(canRequestAds); privacyOptionsRequired = consent.isPrivacyOptionsRequired(); if (canRequestAds) rewarded.preload() }
        billing.restore { result -> val restored = result.products; if (result is RestoreResult.Success) owned = restored.filterNot { it.consumable }.toSet() else owned = owned + restored.filterNot { it.consumable }; if (purchaseInFlight == null) pendingPurchases = result.pendingProducts; vm.applyEntitlements(restored, authoritativePermanentEntitlements = result is RestoreResult.Success); billing.queryPrices { found -> if (found.isNotEmpty()) prices = found } }
        billing.queryPrices { found -> if (found.isNotEmpty()) prices = found }
        onDispose { rewarded.setEnabled(false); billing.disconnect() }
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
                        vm.applyEntitlements(restored, authoritativePermanentEntitlements = result is RestoreResult.Success)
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
                rewarded.setEnabled(adsAllowed)
                privacyOptionsRequired = activeConsent.isPrivacyOptionsRequired()
                if (adsAllowed) rewarded.preload()
                if (error != null) status = error
            }
        }
    } else null
    Box(Modifier.fillMaxSize()) {
        EmpireRoot(vm, onOpenStore = { showStore = true })
        if (activity != null && meta.onboardingCompleted) {
            val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = 56.dp + navBottom)
                    .height(104.dp)
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            .42f to EmpireColors.Void.copy(alpha = .72f),
                            1f to EmpireColors.Void.copy(alpha = .98f),
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 78.dp + navBottom),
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
                EmpireDockButton(
                    label = boostLabel,
                    onClick = { GameSfxBus.play(PremiumSfxCue.UI, .7f); vm.requestProfitBoostAd() },
                    enabled = adsAllowed,
                    highlighted = true,
                    accent = EmpireColors.GoldBright,
                    modifier = Modifier.weight(1f),
                ) {
                    MetaSprite(MetaSpriteKind.BOOST, 22.dp, active = adsAllowed)
                }
            }
        }
    }
    status?.let { message -> AlertDialog(onDismissRequest = { status = null }, confirmButton = { TextButton(onClick = { status = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.close)) } }, text = { Text(message) }) }
    val diagnosticsAction = if (BuildConfig.DEBUG) {
        { status = LocalBillingDiagnostics.snapshot().toSupportText() }
    } else null
    if (showStore && activity != null) StoreDialog(
        owned = owned + buildSet { if (meta.adsRemoved) add(StoreProduct.REMOVE_ADS); if (meta.starterPackOwned) add(StoreProduct.STARTER_PACK) },
        prices = prices,
        purchaseInFlight = purchaseInFlight,
        pendingPurchases = pendingPurchases,
        onDismiss = { showStore = false },
        onPrivacyPolicy = { showPrivacyPolicy = true },
        onPrivacyOptions = openPrivacyOptions,
        onDiagnostics = diagnosticsAction,
        onRestore = { billing.restore { result ->
            val restored = result.products
            if (result is RestoreResult.Success) owned = restored.filterNot { it.consumable }.toSet() else owned = owned + restored.filterNot { it.consumable }
            if (purchaseInFlight == null) pendingPurchases = result.pendingProducts
            vm.applyEntitlements(restored, authoritativePermanentEntitlements = result is RestoreResult.Success)
            status = when (result) {
                is RestoreResult.Success -> when {
                    restored.isNotEmpty() -> context.getString(R.string.store_restore_success)
                    result.pendingProducts.isNotEmpty() -> context.getString(R.string.store_restore_pending)
                    else -> context.getString(R.string.store_restore_empty)
                }
                is RestoreResult.Failed -> if (restored.isEmpty()) result.reason else context.getString(R.string.store_restore_partial, result.reason)
            }
        } },
        onPurchase = { product ->
            if (purchaseInFlight != null) return@StoreDialog
            purchaseInFlight = product
            pendingPurchases = pendingPurchases - product
            billing.purchase(activity, product) { result ->
                when (result) {
                    is PurchaseResult.Success -> {
                        purchaseInFlight = null
                        pendingPurchases = pendingPurchases - result.product
                        if (!result.product.consumable) owned = owned + result.product
                        vm.applyPurchase(result.product, result.transactionId)
                        status = context.getString(R.string.store_purchase_success)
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
    if (showPrivacyPolicy) PrivacyPolicyDialog(onDismiss = { showPrivacyPolicy = false }, onDiagnostics = diagnosticsAction)
}

@Composable
private fun StoreDialog(
    owned: Set<StoreProduct>,
    prices: Map<StoreProduct, String>,
    purchaseInFlight: StoreProduct?,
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
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MetaSprite(MetaSpriteKind.STORE, 32.dp)
                    Text(
                        stringResource(R.string.store_title),
                        color = EmpireColors.Gold,
                        fontWeight = FontWeight.Black,
                        fontSize = 17.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                TextButton(
                    onClick = onRestore,
                    enabled = purchaseInFlight == null,
                    modifier = Modifier
                        .align(Alignment.End)
                        .heightIn(min = 34.dp)
                        .border(1.dp, Color.White.copy(alpha = .30f), RoundedCornerShape(9.dp)),
                    shape = RoundedCornerShape(9.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = EmpireColors.TextPrimary.copy(alpha = .92f),
                        disabledContentColor = EmpireColors.LockedInk,
                    ),
                ) {
                    Text(
                        stringResource(R.string.restore_purchases),
                        fontWeight = FontWeight.Black,
                        fontSize = 8.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        text = {
            Box(Modifier.heightIn(max = 505.dp)) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 8.dp),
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
                StoreRow(stringResource(R.string.store_remove_ads), stringResource(R.string.store_remove_ads_desc), StoreProduct.REMOVE_ADS in owned, prices[StoreProduct.REMOVE_ADS], purchaseInFlight, pendingPurchases, StoreProduct.REMOVE_ADS, MetaSpriteKind.LEGACY, iconRes = R.drawable.zte_store_wave2_ad_shield_final) { onPurchase(StoreProduct.REMOVE_ADS) }
                StoreRow(stringResource(R.string.store_starter_pack), stringResource(R.string.store_starter_pack_desc), StoreProduct.STARTER_PACK in owned, prices[StoreProduct.STARTER_PACK], purchaseInFlight, pendingPurchases, StoreProduct.STARTER_PACK, MetaSpriteKind.BOOST, badge = stringResource(R.string.store_best_value), iconRes = R.drawable.zte_store_wave2_starter_pack_final) { onPurchase(StoreProduct.STARTER_PACK) }
                StoreRow(stringResource(R.string.store_120_gems), stringResource(R.string.store_120_gems_desc), false, prices[StoreProduct.GEM_PACK_SMALL], purchaseInFlight, pendingPurchases, StoreProduct.GEM_PACK_SMALL, MetaSpriteKind.GEM, iconRes = R.drawable.zte_store_wave2_gems_120_final) { onPurchase(StoreProduct.GEM_PACK_SMALL) }
                StoreRow(stringResource(R.string.store_650_gems), stringResource(R.string.store_650_gems_desc), false, prices[StoreProduct.GEM_PACK_MEDIUM], purchaseInFlight, pendingPurchases, StoreProduct.GEM_PACK_MEDIUM, MetaSpriteKind.GEM, iconRes = R.drawable.zte_store_wave2_gems_650_final) { onPurchase(StoreProduct.GEM_PACK_MEDIUM) }
                val linkColors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFBCCBFF))
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                        ) { Text(stringResource(R.string.privacy_policy), fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                        if (onPrivacyOptions != null) {
                            TextButton(
                                onClick = onPrivacyOptions,
                                modifier = linkModifier,
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 5.dp, vertical = 0.dp),
                                colors = linkColors,
                            ) { Text(stringResource(R.string.privacy), fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                        }
                    }
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .border(1.dp, EmpireColors.Gold.copy(alpha = .58f), RoundedCornerShape(12.dp)),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        colors = ButtonDefaults.textButtonColors(contentColor = EmpireColors.GoldBright),
                    ) {
                        Text(stringResource(R.string.close), fontWeight = FontWeight.Black, fontSize = 11.sp)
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
        confirmButton = {}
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
    purchase: () -> Unit
) {
    val pending = product in pendingPurchases
    val processing = purchaseInFlight == product && !pending
    val enabled = !owned && purchaseInFlight == null && !pending

    EmpirePanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        accent = if (owned) EmpireColors.Cyan else EmpireColors.Gold,
        strong = enabled && badge != null,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (iconRes != null) Wave2StoreIcon(iconRes, 38.dp) else MetaSprite(kind, 34.dp, active = !owned)
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                if (badge != null) {
                    Box(
                        Modifier
                            .background(EmpireColors.Gold.copy(alpha = .18f), RoundedCornerShape(6.dp))
                            .border(1.dp, EmpireColors.Gold.copy(alpha = .45f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(badge, color = EmpireColors.GoldBright, fontSize = 8.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.height(2.dp))
                }
                Text(title, color = EmpireColors.TextPrimary, fontWeight = FontWeight.Black, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, color = Color(0xFFD6E1EF), fontSize = 10.5.sp, lineHeight = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                if (!owned && !price.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    EmpireBuyTag(text = price, enabled = enabled)
                }
            }
            Spacer(Modifier.width(8.dp))
            EmpireGoldButton(
                text = when {
                    owned -> stringResource(R.string.owned)
                    pending -> stringResource(R.string.pending)
                    processing -> stringResource(R.string.processing)
                    price.isNullOrBlank() -> stringResource(R.string.store_see_price)
                    else -> stringResource(R.string.buy)
                },
                onClick = purchase,
                enabled = enabled,
                textSize = 10,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .widthIn(min = 86.dp)
                    .semantics {
                        contentDescription = when {
                            owned -> "$title owned"
                            pending -> "$title payment pending Google Play confirmation"
                            processing -> "$title purchase processing"
                            price.isNullOrBlank() -> "See price for $title"
                            else -> "Buy $title"
                        }
                    },
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
