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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun CommerceRoot(vm: GameViewModel = viewModel()) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val meta by vm.meta.collectAsStateWithLifecycle()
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
        EmpireRoot(vm)
        if (activity != null) {
            val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                EmpireColors.Void.copy(alpha = .86f),
                                EmpireColors.Void.copy(alpha = .96f),
                            )
                        )
                    )
                    .padding(top = 22.dp)
            ) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 16.dp, end = 16.dp, bottom = 88.dp + navBottom)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalButton(
                    onClick = { showStore = true },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .border(1.dp, EmpireColors.Gold.copy(alpha = .28f), RoundedCornerShape(16.dp)),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(vertical = 9.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = EmpireColors.SurfaceHigh.copy(alpha = .94f),
                        contentColor = EmpireColors.GoldBright,
                    ),
                ) {
                    MetaSprite(MetaSpriteKind.STORE, 23.dp)
                    Spacer(Modifier.width(5.dp))
                    Text(stringResource(R.string.store), fontSize = 11.sp, fontWeight = FontWeight.Black)
                }
                FilledTonalButton(
                    onClick = vm::requestProfitBoostAd,
                    enabled = adsAllowed,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .border(1.dp, EmpireColors.Gold.copy(alpha = .28f), RoundedCornerShape(16.dp)),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(vertical = 9.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = EmpireColors.SurfaceHigh.copy(alpha = .94f),
                        contentColor = EmpireColors.GoldBright,
                    ),
                ) {
                    MetaSprite(MetaSpriteKind.BOOST, 23.dp, active = adsAllowed)
                    Spacer(Modifier.width(5.dp))
                    Text(stringResource(R.string.boost_cta), fontSize = 11.sp, fontWeight = FontWeight.Black)
                }
            }
            }
        }
    }
    status?.let { message -> AlertDialog(onDismissRequest = { status = null }, confirmButton = { TextButton(onClick = { status = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("OK") } }, text = { Text(message) }) }
    if (showStore && activity != null) StoreDialog(
        owned = owned + buildSet { if (meta.adsRemoved) add(StoreProduct.REMOVE_ADS); if (meta.starterPackOwned) add(StoreProduct.STARTER_PACK) },
        prices = prices,
        purchaseInFlight = purchaseInFlight,
        pendingPurchases = pendingPurchases,
        onDismiss = { showStore = false },
        onPrivacyPolicy = { showPrivacyPolicy = true },
        onPrivacyOptions = openPrivacyOptions,
        onDiagnostics = if (BuildConfig.DEBUG) {
            { status = LocalBillingDiagnostics.snapshot().toSupportText() }
        } else null,
        onRestore = { billing.restore { result ->
            val restored = result.products
            if (result is RestoreResult.Success) owned = restored.filterNot { it.consumable }.toSet() else owned = owned + restored.filterNot { it.consumable }
            if (purchaseInFlight == null) pendingPurchases = result.pendingProducts
            vm.applyEntitlements(restored, authoritativePermanentEntitlements = result is RestoreResult.Success)
            status = when (result) {
                is RestoreResult.Success -> when {
                    restored.isNotEmpty() -> "Purchases restored."
                    result.pendingProducts.isNotEmpty() -> "Payment is still pending Google Play confirmation."
                    else -> "No purchases found."
                }
                is RestoreResult.Failed -> if (restored.isEmpty()) result.reason else "${result.reason} Some purchases were restored."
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
                        status = "Purchase completed."
                    }
                    PurchaseResult.Cancelled -> {
                        purchaseInFlight = null
                        pendingPurchases = pendingPurchases - product
                    }
                    PurchaseResult.Pending -> {
                        purchaseInFlight = null
                        pendingPurchases = pendingPurchases + product
                        status = "Purchase pending. You can close the Store; the reward will unlock after Google Play confirms payment."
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
    if (showPrivacyPolicy) PrivacyPolicyDialog(onDismiss = { showPrivacyPolicy = false })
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
        containerColor = EmpireColors.SurfaceHigh,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MetaSprite(MetaSpriteKind.STORE, 34.dp)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.store_title), color = EmpireColors.Gold, fontWeight = FontWeight.Black)
            }
        },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(stringResource(R.string.store_legal), color = EmpireColors.TextSecondary, fontSize = 12.sp)
                if (pendingPurchases.isNotEmpty()) {
                    Text(
                        stringResource(R.string.store_pending_notice),
                        color = EmpireColors.Gold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                StoreRow(stringResource(R.string.store_remove_ads), stringResource(R.string.store_remove_ads_desc), StoreProduct.REMOVE_ADS in owned, prices[StoreProduct.REMOVE_ADS], purchaseInFlight, pendingPurchases, StoreProduct.REMOVE_ADS, MetaSpriteKind.LEGACY) { onPurchase(StoreProduct.REMOVE_ADS) }
                StoreRow(stringResource(R.string.store_starter_pack), stringResource(R.string.store_starter_pack_desc), StoreProduct.STARTER_PACK in owned, prices[StoreProduct.STARTER_PACK], purchaseInFlight, pendingPurchases, StoreProduct.STARTER_PACK, MetaSpriteKind.BOOST) { onPurchase(StoreProduct.STARTER_PACK) }
                StoreRow(stringResource(R.string.store_120_gems), stringResource(R.string.store_gems_desc), false, prices[StoreProduct.GEM_PACK_SMALL], purchaseInFlight, pendingPurchases, StoreProduct.GEM_PACK_SMALL, MetaSpriteKind.GEM) { onPurchase(StoreProduct.GEM_PACK_SMALL) }
                StoreRow(stringResource(R.string.store_650_gems), stringResource(R.string.store_gems_desc), false, prices[StoreProduct.GEM_PACK_MEDIUM], purchaseInFlight, pendingPurchases, StoreProduct.GEM_PACK_MEDIUM, MetaSpriteKind.GEM) { onPurchase(StoreProduct.GEM_PACK_MEDIUM) }
                OutlinedButton(onClick = onRestore, enabled = purchaseInFlight == null, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.restore_purchases)) }
                TextButton(onClick = onPrivacyPolicy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.privacy_policy)) }
                if (onPrivacyOptions != null) {
                    TextButton(onClick = onPrivacyOptions, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.privacy)) }
                }
                if (onDiagnostics != null) {
                    TextButton(onClick = onDiagnostics, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.billing_diagnostics)) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.close)) }
        }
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
    purchase: () -> Unit
) {
    val pending = product in pendingPurchases
    val processing = purchaseInFlight == product && !pending
    val enabled = !owned && purchaseInFlight == null && !pending
    Surface(color = EmpireColors.Surface, shape = RoundedCornerShape(14.dp)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            MetaSprite(kind, 38.dp, active = !owned)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = EmpireColors.TextPrimary, fontWeight = FontWeight.Black)
                Text(subtitle, color = EmpireColors.TextSecondary, fontSize = 11.sp)
                if (!owned && !price.isNullOrBlank()) {
                    Text(price, color = EmpireColors.GoldBright, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = purchase,
                enabled = enabled,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = when { owned -> "$title owned"; pending -> "$title payment pending Google Play confirmation"; processing -> "$title purchase processing"; else -> "Buy $title" } }
            ) {
                Text(when { owned -> stringResource(R.string.owned); pending -> stringResource(R.string.pending); processing -> stringResource(R.string.processing); else -> stringResource(R.string.buy) }, fontSize = 10.sp)
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
