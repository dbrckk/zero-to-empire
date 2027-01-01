package com.zerotoempire.game

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.platform.LocalDensity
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

@Composable
fun CommerceRoot(vm: GameViewModel = viewModel()) {
    val startup by vm.startup.collectAsStateWithLifecycle()
    if (startup != StartupState.READY) {
        StartupScreen(startup, vm::startGame)
        return
    }
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val meta by vm.meta.collectAsStateWithLifecycle()
    val billing = remember(context) { PlayBillingGateway(context.applicationContext, vm::persistPurchase) }
    val consent = remember(activity) { activity?.let(::PrivacyConsentManager) }
    var showStore by remember { mutableStateOf(false) }
    var showPrivacyPolicy by remember { mutableStateOf(false) }
    var owned by remember { mutableStateOf<Set<StoreProduct>>(emptySet()) }
    var prices by remember { mutableStateOf<Map<StoreProduct, String>>(emptyMap()) }
    var purchaseInFlight by remember { mutableStateOf<StoreProduct?>(null) }
    var pendingPurchases by remember { mutableStateOf<Set<StoreProduct>>(emptySet()) }
    var status by remember { mutableStateOf<String?>(null) }
    var restoring by remember { mutableStateOf(false) }
    val rewardedInProgress by vm.rewardedInProgress.collectAsStateWithLifecycle()
    val canceledPurchase = campaignText("Achat annulé.", "Purchase canceled.")
    val failedPurchase = campaignText(
        "Achat non confirmé. Si Google Play a débité le paiement, réessaie de restaurer les achats.",
        "Purchase not confirmed. If Google Play charged you, try Restore Purchases.",
    )
    val failedRestore = campaignText("Restauration indisponible. Réessaie lorsque Google Play est accessible.",
        "Restore unavailable. Retry when Google Play is reachable.")
    val adsAllowed by PrivacyConsentManager.adsAllowed.collectAsStateWithLifecycle()
    val boostDuration = if (vm.state.collectAsStateWithLifecycle().value.campaign.completed(4)) 11 else 10
    val inCommerce = showStore || purchaseInFlight != null || status != null || showPrivacyPolicy
    DisposableEffect(vm,inCommerce) {
        vm.inCommerce.value = inCommerce
        onDispose { vm.inCommerce.value = false }
    }
    var privacyOptionsRequired by remember { mutableStateOf(false) }

    DisposableEffect(billing, activity) {
        billing.connect()
        if (activity != null && consent != null) consent.gather { _, _ -> privacyOptionsRequired = consent.isPrivacyOptionsRequired() }
        billing.restore { result -> val restored = result.products; if (result is RestoreResult.Success) owned = restored.filterNot { it.consumable }.toSet() else owned = owned + restored.filterNot { it.consumable }; if (purchaseInFlight == null) pendingPurchases = result.pendingProducts; vm.applyEntitlements(restored.toSet(), authoritativePermanentEntitlements = result is RestoreResult.Success); billing.queryPrices { found -> if (found.isNotEmpty()) prices = found } }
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
                        vm.applyEntitlements(restored.toSet(), authoritativePermanentEntitlements = result is RestoreResult.Success)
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
                privacyOptionsRequired = activeConsent.isPrivacyOptionsRequired()
                if (error != null) status = error
            }
        }
    } else null
    EmpireRoot(vm, onOpenStore = { showStore = true }, commerceActions = {
        if (activity != null && meta.onboardingCompleted) {
            Row(
                modifier = Modifier.fillMaxWidth().background(EmpireColors.Void)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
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
                    label = when {
                        rewardedInProgress != null -> stringResource(R.string.processing)
                        !adsAllowed -> campaignText("Vidéo indisponible", "Video unavailable")
                        else -> "▶ ×2 · $boostDuration min"
                    },
                    onClick = { GameSfxBus.play(PremiumSfxCue.UI, .7f); vm.requestProfitBoostAd() },
                    enabled = adsAllowed && rewardedInProgress == null,
                    highlighted = true,
                    accent = EmpireColors.Cyan,
                    modifier = Modifier.weight(1f),
                ) {
                    MetaSprite(MetaSpriteKind.BOOST, 22.dp, active = adsAllowed)
                }
            }
        }
    })
    status?.let { message -> AlertDialog(onDismissRequest = { status = null }, confirmButton = { TextButton(onClick = { status = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("OK") } }, text = { Text(message) }) }
    val diagnosticsAction = if (BuildConfig.DEBUG) {
        { status = LocalBillingDiagnostics.snapshot().toSupportText() }
    } else null
    if (showStore && activity != null) StoreDialog(
        owned = owned + buildSet { if (meta.adsRemoved) add(StoreProduct.REMOVE_ADS); if (meta.starterPackOwned) add(StoreProduct.STARTER_PACK) },
        prices = prices,
        purchaseInFlight = purchaseInFlight,
        restoring = restoring,
        onReloadPrices = { billing.queryPrices { found -> if (found.isNotEmpty()) prices = found } },
        pendingPurchases = pendingPurchases,
        onDismiss = { showStore = false },
        onPrivacyPolicy = { showPrivacyPolicy = true },
        onPrivacyOptions = openPrivacyOptions,
        onDiagnostics = diagnosticsAction,
        onRestore = restore@{
            if (restoring || purchaseInFlight != null) return@restore
            restoring = true
            billing.restore { result ->
                restoring = false
                val restored = result.products
                if (result is RestoreResult.Success) owned = restored.filterNot { it.consumable }.toSet() else owned = owned + restored.filterNot { it.consumable }
                if (purchaseInFlight == null) pendingPurchases = result.pendingProducts
                vm.applyEntitlements(restored.toSet(), authoritativePermanentEntitlements = result is RestoreResult.Success)
                status = when (result) {
                    is RestoreResult.Success -> when {
                        restored.isNotEmpty() -> context.getString(R.string.store_restore_success)
                        result.pendingProducts.isNotEmpty() -> context.getString(R.string.store_restore_pending)
                        else -> context.getString(R.string.store_restore_empty)
                    }
                    is RestoreResult.Failed -> if (restored.isEmpty()) failedRestore else context.getString(R.string.store_restore_partial, result.reason)
                }
            }
        },
        onPurchase = { product ->
            if (purchaseInFlight != null || restoring || prices[product].isNullOrBlank()) return@StoreDialog
            purchaseInFlight = product
            pendingPurchases = pendingPurchases - product
            billing.purchase(activity, product) { result ->
                when (result) {
                    is PurchaseResult.Success -> {
                        purchaseInFlight = null
                        pendingPurchases = pendingPurchases - result.product
                        if (!result.product.consumable) owned = owned + result.product
                        status = context.getString(R.string.store_purchase_success)
                    }
                    PurchaseResult.Cancelled -> {
                        purchaseInFlight = null
                        pendingPurchases = pendingPurchases - product
                        status = canceledPurchase
                    }
                    PurchaseResult.Pending -> {
                        purchaseInFlight = null
                        pendingPurchases = pendingPurchases + product
                        status = context.getString(R.string.store_purchase_pending)
                    }
                    is PurchaseResult.Failed -> {
                        purchaseInFlight = null
                        pendingPurchases = pendingPurchases - product
                        status = failedPurchase
                    }
                }
            }
        }
    )
    if (showPrivacyPolicy) PrivacyPolicyDialog(onDismiss = { showPrivacyPolicy = false }, onDiagnostics = diagnosticsAction)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StoreDialog(
    owned: Set<StoreProduct>,
    prices: Map<StoreProduct, String>,
    purchaseInFlight: StoreProduct?,
    restoring: Boolean,
    onReloadPrices: () -> Unit,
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
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                MetaSprite(MetaSpriteKind.STORE, 32.dp)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.store_title), color = EmpireColors.Gold,
                    fontFamily = EmpireTitleFont, fontSize = 21.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(stringResource(if (prices.isEmpty()) R.string.store_price_notice else R.string.store_legal),
                    color = EmpireColors.TextSecondary, fontSize = 13.sp)
                TextButton(onClick = onRestore, enabled = !restoring && purchaseInFlight == null,
                    modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (restoring) campaignText("Restauration en cours…", "Restoring purchases…")
                    else stringResource(R.string.restore_purchases), fontWeight = FontWeight.Bold)
                }
                if (prices.size < StoreProduct.entries.size) {
                    TextButton(onClick = onReloadPrices, modifier = Modifier.heightIn(min = 48.dp),
                        enabled = purchaseInFlight == null) {
                        Text(campaignText("Actualiser les prix", "Refresh prices"))
                    }
                }
                if (pendingPurchases.isNotEmpty()) {
                    Text(stringResource(R.string.store_pending_notice),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = EmpireColors.Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                StoreRow(stringResource(R.string.store_remove_ads), stringResource(R.string.store_remove_ads_desc), StoreProduct.REMOVE_ADS in owned, prices[StoreProduct.REMOVE_ADS], purchaseInFlight, pendingPurchases, StoreProduct.REMOVE_ADS, restoring, MetaSpriteKind.LEGACY, iconRes = R.drawable.zte_store_wave2_ad_shield_final) { onPurchase(StoreProduct.REMOVE_ADS) }
                StoreRow(stringResource(R.string.store_starter_pack), stringResource(R.string.store_starter_pack_desc), StoreProduct.STARTER_PACK in owned, prices[StoreProduct.STARTER_PACK], purchaseInFlight, pendingPurchases, StoreProduct.STARTER_PACK, restoring, MetaSpriteKind.BOOST, badge = stringResource(R.string.store_best_value), iconRes = R.drawable.zte_store_wave2_starter_pack_final) { onPurchase(StoreProduct.STARTER_PACK) }
                StoreRow(stringResource(R.string.store_120_gems), stringResource(R.string.store_120_gems_desc), false, prices[StoreProduct.GEM_PACK_SMALL], purchaseInFlight, pendingPurchases, StoreProduct.GEM_PACK_SMALL, restoring, MetaSpriteKind.GEM, iconRes = R.drawable.zte_store_wave2_gems_120_final) { onPurchase(StoreProduct.GEM_PACK_SMALL) }
                StoreRow(stringResource(R.string.store_650_gems), stringResource(R.string.store_650_gems_desc), false, prices[StoreProduct.GEM_PACK_MEDIUM], purchaseInFlight, pendingPurchases, StoreProduct.GEM_PACK_MEDIUM, restoring, MetaSpriteKind.GEM, iconRes = R.drawable.zte_store_wave2_gems_650_final) { onPurchase(StoreProduct.GEM_PACK_MEDIUM) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onPrivacyPolicy, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.privacy_policy))
                    }
                    if (onPrivacyOptions != null) {
                        TextButton(onClick = onPrivacyOptions, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.privacy))
                        }
                    }
                    if (onDiagnostics != null) {
                        TextButton(onClick = onDiagnostics, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(campaignText("Diagnostic Google Play", "Google Play diagnostics"))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.close), color = EmpireColors.GoldBright, fontWeight = FontWeight.Bold)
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
    restoring: Boolean,
    kind: MetaSpriteKind,
    badge: String? = null,
    iconRes: Int? = null,
    purchase: () -> Unit
) {
    val pending = product in pendingPurchases
    val processing = purchaseInFlight == product && !pending
    val enabled = !owned && purchaseInFlight == null && !restoring && !pending && !price.isNullOrBlank()

    EmpirePanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        accent = if (owned) EmpireColors.Cyan else EmpireColors.Gold,
        strong = enabled && badge != null,
    ) {
        val details: @Composable (Modifier) -> Unit = { modifier ->
            Row(modifier, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                if (iconRes != null) Wave2StoreIcon(iconRes, 38.dp) else MetaSprite(kind, 34.dp, active = !owned)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    if (badge != null) Text(badge, color = EmpireColors.GoldBright, fontSize = 12.sp)
                    Text(title, color = EmpireColors.TextPrimary, fontWeight = FontWeight.Black,
                        fontSize = 15.sp, fontFamily = EmpireTitleFont)
                    Text(subtitle, color = EmpireColors.TextSecondary, fontSize = 13.sp)
                }
            }
        }
        val action: @Composable (Modifier) -> Unit = { modifier ->
            val label = when {
                owned -> stringResource(R.string.owned)
                pending -> stringResource(R.string.pending)
                processing -> stringResource(R.string.processing)
                price.isNullOrBlank() -> campaignText("Prix indisponible", "Price unavailable")
                else -> stringResource(R.string.buy) + " · " + price
            }
            EmpireGoldButton(
                text = label, onClick = purchase, enabled = enabled,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = modifier.semantics { contentDescription = "$title · $label" },
            )
        }
        BoxWithConstraints(Modifier.fillMaxWidth().padding(10.dp)) {
            if (maxWidth < 345.dp || LocalDensity.current.fontScale > 1.2f) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    details(Modifier.fillMaxWidth())
                    action(Modifier.fillMaxWidth())
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    details(Modifier.weight(1f))
                    action(Modifier.widthIn(min = 86.dp, max = 140.dp))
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
