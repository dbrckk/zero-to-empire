package com.zerotoempire.game

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.Purchase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class PlayBillingGateway(
    private val context: Context,
    private val persistConsumable: suspend (StoreProduct, String) -> Boolean,
    private val diagnostics: BillingDiagnostics = if (BuildConfig.DEBUG) LocalBillingDiagnostics else NoOpBillingDiagnostics
) : PurchaseGateway {
    private data class DeferredPurchase(
        val product: StoreProduct,
        val callback: (PurchaseResult) -> Unit
    )

    private var pendingResult: ((PurchaseResult) -> Unit)? = null
    private var pendingProduct: StoreProduct? = null
    private val deferredPurchases = mutableMapOf<String, DeferredPurchase>()
    private val restoreCallbacks = mutableListOf<(RestoreResult) -> Unit>()
    private var connecting = false
    private var restoreInFlight = false
    private var restoreRunId = 0L
    private var confirmedDuringRestore: MutableSet<StoreProduct>? = null
    private val settlementScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val settlementsInFlight = mutableSetOf<String>()

    private val billingClient = BillingClient.newBuilder(context)
        .setListener { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.USER_CANCELED) {
                finishPending(PurchaseResult.Cancelled)
                return@setListener
            }
            if (result.responseCode != BillingClient.BillingResponseCode.OK || purchases == null) {
                finishPending(billingFailure(result, BillingOperation.PURCHASE_UPDATE, "Google Play purchase failed"))
                return@setListener
            }
            if (purchases.isEmpty()) {
                finishPending(PurchaseResult.Failed("Google Play returned no purchase to process"))
                return@setListener
            }

            // A launch callback must only be completed by the product that was actually launched.
            // Updates for older pending transactions may arrive while a different purchase flow is
            // active, so process those independently instead of failing or hijacking the new flow.
            // A token already deferred belongs to an older flow, even if it has the same product ID.
            val target = pendingProduct
            val activePurchase = if (pendingResult != null && target != null) {
                purchases.firstOrNull { target.productId in it.products && it.purchaseToken !in deferredPurchases }
            } else null
            if (activePurchase != null && target != null) {
                processPurchase(activePurchase, target)
            }
            val activeToken = activePurchase?.purchaseToken
            purchases.filter { it.purchaseToken != activeToken }.forEach { processPurchase(it) }
        }
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    override fun connect() {
        if (billingClient.isReady || connecting) return
        connecting = true
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                connecting = false
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    if (restoreCallbacks.isNotEmpty()) startRestoreQuery()
                } else {
                    failAllRestores(restoreFailure(result, BillingOperation.CONNECT, "Google Play Billing could not connect"))
                }
            }

            override fun onBillingServiceDisconnected() {
                connecting = false
                // Invalidate the older snapshot and release manual waiters;
                // otherwise the UI can stay locked until another lifecycle event.
                failAllRestores(context.getString(R.string.store_restore_connection_lost))
            }
        })
    }

    override fun disconnect() {
        settlementScope.cancel()
        settlementsInFlight.clear()
        restoreRunId++
        confirmedDuringRestore = null
        restoreCallbacks.clear()
        restoreInFlight = false
        connecting = false
        // Never retain Activity/UI callbacks beyond the gateway lifecycle.
        clearPending()
        deferredPurchases.clear()
        // End even an in-progress connection so a late setup callback cannot leave BillingClient
        // connected after the owning screen/gateway has already been disposed.
        billingClient.endConnection()
    }

    override fun purchase(activity: Activity, product: StoreProduct, onResult: (PurchaseResult) -> Unit) {
        if (pendingResult != null) {
            onResult(PurchaseResult.Failed("Another Google Play purchase is still being processed"))
            return
        }
        if (!billingClient.isReady) {
            onResult(PurchaseResult.Failed("Google Play Billing is not ready"))
            connect()
            return
        }
        // Reserve the complete query + launch cycle before starting asynchronous product lookup.
        // Without this guard, two rapid taps can both pass the initial check and open competing
        // Google Play flows before either query returns.
        pendingResult = onResult
        pendingProduct = product
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(listOf(QueryProductDetailsParams.Product.newBuilder().setProductId(product.productId).setProductType(BillingClient.ProductType.INAPP).build()))
            .build()
        billingClient.queryProductDetailsAsync(params) { result, detailsResult ->
            // Ignore a stale lookup that completed after disconnect or another terminal result.
            if (pendingResult !== onResult || pendingProduct != product) return@queryProductDetailsAsync
            if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                completePending(onResult, billingFailure(result, BillingOperation.PRODUCT_LOOKUP, "Google Play product lookup failed"))
                return@queryProductDetailsAsync
            }
            val details = detailsResult.productDetailsList.firstOrNull { it.productId == product.productId }
            if (details == null) {
                completePending(onResult, PurchaseResult.Failed("Product is unavailable in Google Play"))
                return@queryProductDetailsAsync
            }
            launch(activity, details, onResult)
        }
    }

    private fun launch(activity: Activity, details: ProductDetails, onResult: (PurchaseResult) -> Unit) {
        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(details).build()
        val flowParams = BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(productParams)).build()
        val result = billingClient.launchBillingFlow(activity, flowParams)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            completePending(onResult, billingFailure(result, BillingOperation.LAUNCH, "Google Play could not start the purchase"))
        }
    }

    override fun restore(onResult: (RestoreResult) -> Unit) {
        restoreCallbacks += onResult
        if (restoreInFlight) return
        if (!billingClient.isReady) {
            connect()
            return
        }
        startRestoreQuery()
    }

    override fun queryPrices(onResult: (Map<StoreProduct, String>) -> Unit) {
        if (!billingClient.isReady) {
            connect()
            onResult(emptyMap())
            return
        }
        val products = StoreProduct.entries.map { product ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(product.productId)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder().setProductList(products).build()
        billingClient.queryProductDetailsAsync(params) { result, detailsResult ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                onResult(emptyMap())
                return@queryProductDetailsAsync
            }
            val prices = mutableMapOf<StoreProduct, String>()
            detailsResult.productDetailsList.forEach { details ->
                val product = StoreProductResolver.resolve(listOf(details.productId)) ?: return@forEach
                val offer = details.oneTimePurchaseOfferDetails ?: details.oneTimePurchaseOfferDetailsList?.firstOrNull()
                offer?.formattedPrice?.takeIf { it.isNotBlank() }?.let { prices[product] = it }
            }
            onResult(prices)
        }
    }

    private fun startRestoreQuery() {
        if (restoreInFlight || restoreCallbacks.isEmpty()) return
        if (!billingClient.isReady) {
            connect()
            return
        }
        restoreInFlight = true
        confirmedDuringRestore = mutableSetOf()
        val runId = ++restoreRunId
        val params = QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
        billingClient.queryPurchasesAsync(params) { result, purchases ->
            if (runId != restoreRunId) return@queryPurchasesAsync
            if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                reconnectIfTransient(result)
                finishRestore(runId, RestoreResult.Failed(restoreFailure(result, BillingOperation.RESTORE, "Google Play could not restore purchases")))
                return@queryPurchasesAsync
            }
            val transactions = PurchaseRecovery.distinctTransactions(
                purchases,
                { it.purchaseToken }
            )
            val pendingProducts = transactions
                .filter { it.purchaseState == Purchase.PurchaseState.PENDING }
                .mapNotNull { StoreProductResolver.resolve(it.products) }
                .toSet()
            val purchased = transactions.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }
            val resolvedPurchases = purchased.mapNotNull { purchase ->
                StoreProductResolver.resolve(purchase.products)?.let { purchase to it }
            }
            val ambiguousPurchases = purchased.size - resolvedPurchases.size
            val permanentOwned = resolvedPurchases.map { it.second }
                .filterNot { it.consumable }
                .distinct()
            resolvedPurchases.filterNot { it.second.consumable }.forEach { (purchase, _) ->
                acknowledge(purchase) { }
            }
            val recoverable = resolvedPurchases.filter { it.second.consumable }
            if (recoverable.isEmpty()) {
                val restoreResult = if (ambiguousPurchases == 0) {
                    RestoreResult.Success(permanentOwned, pendingProducts)
                } else {
                    RestoreResult.Failed(
                        "An ambiguous Google Play transaction was not restored. Contact support if it remains unresolved.",
                        permanentOwned,
                        pendingProducts
                    )
                }
                finishRestore(runId, restoreResult)
                return@queryPurchasesAsync
            }

            val recovered = mutableListOf<StoreProduct>()
            var failedConsumables = 0
            var remaining = recoverable.size
            recoverable.forEach { (purchase, product) ->
                consumeRecovered(purchase, product) { success ->
                    if (runId != restoreRunId) return@consumeRecovered
                    if (success) recovered += product
                    else failedConsumables++
                    remaining--
                    if (remaining == 0) {
                        val products = permanentOwned + recovered
                        val restoreResult = if (failedConsumables == 0 && ambiguousPurchases == 0) {
                            RestoreResult.Success(products, pendingProducts)
                        } else {
                            val reason = if (ambiguousPurchases > 0) {
                                "An ambiguous Google Play transaction was not restored. Contact support if it remains unresolved."
                            } else {
                                "Some purchases could not be restored. Check your connection and try again."
                            }
                            RestoreResult.Failed(
                                reason,
                                products,
                                pendingProducts
                            )
                        }
                        finishRestore(runId, restoreResult)
                    }
                }
            }
        }
    }

    private fun finishRestore(runId: Long, result: RestoreResult) {
        if (runId != restoreRunId) return
        val merged = PurchaseRecovery.withConcurrentConfirmations(result, confirmedDuringRestore.orEmpty())
        confirmedDuringRestore = null
        val callbacks = restoreCallbacks.toList()
        restoreCallbacks.clear()
        restoreInFlight = false
        callbacks.forEachIndexed { index, callback ->
            val products = PurchaseRecovery.deliveryForWaiter(merged.products, index)
            callback(when (merged) {
                is RestoreResult.Success -> merged.copy(products = products)
                is RestoreResult.Failed -> merged.copy(products = products)
            })
        }
    }

    private fun failAllRestores(reason: String) {
        restoreRunId++
        confirmedDuringRestore = null
        val callbacks = restoreCallbacks.toList()
        restoreCallbacks.clear()
        restoreInFlight = false
        callbacks.forEach { it(RestoreResult.Failed(reason)) }
    }

    private fun processPurchase(purchase: Purchase, expectedProduct: StoreProduct? = null) {
        val product = StoreProductResolver.resolve(purchase.products)
        if (product == null || expectedProduct != null && product != expectedProduct) {
            if (expectedProduct != null && pendingResult != null) {
                finishPending(PurchaseResult.Failed("Google Play returned an ambiguous or unexpected product"))
            }
            return
        }

        when (purchase.purchaseState) {
            Purchase.PurchaseState.PENDING -> {
                // A pending transaction can remain unresolved for hours or days. Release the active
                // store slot immediately, but retain this callback by purchase token so a later
                // PURCHASED update can still deliver the entitlement during the same app session.
                val callback = if (expectedProduct != null) pendingResult else null
                if (callback != null) {
                    deferredPurchases[purchase.purchaseToken] = DeferredPurchase(product, callback)
                    clearPending()
                    callback(PurchaseResult.Pending)
                }
            }
            Purchase.PurchaseState.PURCHASED -> {
                if (!product.consumable && purchase.purchaseToken.isNotBlank()) {
                    confirmedDuringRestore?.add(product)
                }
                val deferred = deferredPurchases[purchase.purchaseToken]?.takeIf { it.product == product }
                val activeCallback = if (expectedProduct != null) pendingResult else null
                when {
                    deferred != null && product.consumable -> consumeDeferred(purchase, product, deferred.callback)
                    deferred != null -> acknowledge(purchase) { result ->
                        val purchaseResult = if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                            PurchaseResult.Success(product, purchase.purchaseToken)
                        } else {
                            billingFailure(result, BillingOperation.ACKNOWLEDGE, "Google Play could not confirm the purchase", record = false)
                        }
                        completeDeferred(purchase.purchaseToken, deferred.callback, purchaseResult)
                    }
                    activeCallback != null && product.consumable -> consume(purchase, product, activeCallback)
                    activeCallback != null -> acknowledge(purchase) { result ->
                        val purchaseResult = if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                            PurchaseResult.Success(product, purchase.purchaseToken)
                        } else {
                            billingFailure(result, BillingOperation.ACKNOWLEDGE, "Google Play could not confirm the purchase", record = false)
                        }
                        completePending(activeCallback, purchaseResult)
                    }
                    product.consumable -> {
                        // No live UI callback exists (for example after process recreation). Keep the
                        // purchase unconsumed so Restore Purchases / next launch can recover it safely.
                    }
                    else -> {
                        // Permanent purchases may complete after process recreation. Restore remains
                        // the entitlement source; acknowledge promptly to prevent automatic refund.
                        acknowledge(purchase) { }
                    }
                }
            }
            else -> {
                if (expectedProduct != null && pendingResult != null) {
                    finishPending(PurchaseResult.Failed("Google Play returned an unsupported purchase state: ${purchase.purchaseState}"))
                }
            }
        }
    }

    private fun clearPending() {
        pendingResult = null
        pendingProduct = null
    }

    private fun finishPending(result: PurchaseResult) {
        val callback = pendingResult ?: return
        clearPending()
        callback(result)
    }

    private fun completePending(callback: (PurchaseResult) -> Unit, result: PurchaseResult) {
        if (pendingResult !== callback) return
        clearPending()
        callback(result)
    }

    private fun completeDeferred(token: String, callback: (PurchaseResult) -> Unit, result: PurchaseResult) {
        val deferred = deferredPurchases[token] ?: return
        if (deferred.callback !== callback) return
        deferredPurchases.remove(token)
        callback(result)
    }

    private fun acknowledge(purchase: Purchase, onResult: (BillingResult) -> Unit) {
        if (purchase.isAcknowledged) {
            onResult(BillingResult.newBuilder().setResponseCode(BillingClient.BillingResponseCode.OK).build())
            return
        }
        val params = AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build()
        billingClient.acknowledgePurchase(params) { result ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) recordFailure(result, BillingOperation.ACKNOWLEDGE)
            onResult(result)
        }
    }

    private fun settleConsumable(
        purchase: Purchase,
        product: StoreProduct,
        operation: BillingOperation,
        done: (BillingResult?) -> Unit
    ) {
        settlementScope.launch {
            val token = purchase.purchaseToken
            if (token.isBlank() || !settlementsInFlight.add(token)) {
                done(null)
                return@launch
            }
            if (!persistConsumable(product, token)) {
                settlementsInFlight.remove(token)
                // No consume request: Google Play can deliver this purchase again.
                done(null)
                return@launch
            }
            val params = ConsumeParams.newBuilder().setPurchaseToken(token).build()
            billingClient.consumeAsync(params) { result, _ ->
                settlementScope.launch {
                    settlementsInFlight.remove(token)
                    if (operation == BillingOperation.RECOVER_CONSUMABLE) {
                        if (result.responseCode != BillingClient.BillingResponseCode.OK) recordFailure(result, operation)
                        reconnectIfTransient(result)
                    }
                    done(result)
                }
            }
        }
    }

    private fun consumableResult(result: BillingResult?, purchase: Purchase, product: StoreProduct): PurchaseResult =
        when {
            result == null -> PurchaseResult.Failed(context.getString(R.string.store_purchase_settlement_pending))
            result.responseCode == BillingClient.BillingResponseCode.OK ->
                PurchaseResult.Success(product, purchase.purchaseToken)
            else -> billingFailure(result, BillingOperation.CONSUME, "Google Play could not finalize the purchase")
        }

    private fun consume(purchase: Purchase, product: StoreProduct, callback: (PurchaseResult) -> Unit) {
        settleConsumable(purchase, product, BillingOperation.CONSUME) { result ->
            completePending(callback, consumableResult(result, purchase, product))
        }
    }

    private fun consumeDeferred(purchase: Purchase, product: StoreProduct, callback: (PurchaseResult) -> Unit) {
        settleConsumable(purchase, product, BillingOperation.CONSUME) { result ->
            completeDeferred(purchase.purchaseToken, callback, consumableResult(result, purchase, product))
        }
    }

    private fun consumeRecovered(purchase: Purchase, product: StoreProduct, done: (Boolean) -> Unit) {
        settleConsumable(purchase, product, BillingOperation.RECOVER_CONSUMABLE) { result ->
            done(result?.responseCode == BillingClient.BillingResponseCode.OK)
        }
    }

    private fun billingFailure(
        result: BillingResult,
        operation: BillingOperation,
        fallback: String,
        record: Boolean = true
    ): PurchaseResult.Failed {
        if (record) recordFailure(result, operation)
        val failure = BillingFailurePolicy.resolve(result.failureKind(), result.debugMessage, fallback)
        if (failure.shouldReconnect) connect()
        return PurchaseResult.Failed(failure.message)
    }

    private fun reconnectIfTransient(result: BillingResult) {
        if (BillingFailurePolicy.resolve(result.failureKind(), result.debugMessage, "").shouldReconnect) connect()
    }

    private fun restoreFailure(result: BillingResult, operation: BillingOperation, fallback: String): String {
        recordFailure(result, operation)
        return BillingFailurePolicy.resolve(result.failureKind(), result.debugMessage, fallback).message
    }

    private fun recordFailure(result: BillingResult, operation: BillingOperation) {
        diagnostics.record(BillingDiagnostic(operation, result.responseCode, result.failureKind()))
    }

    private fun BillingResult.failureKind(): BillingFailureKind = when (responseCode) {
        BillingClient.BillingResponseCode.SERVICE_DISCONNECTED -> BillingFailureKind.SERVICE_DISCONNECTED
        BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE -> BillingFailureKind.SERVICE_UNAVAILABLE
        BillingClient.BillingResponseCode.NETWORK_ERROR -> BillingFailureKind.NETWORK_ERROR
        else -> BillingFailureKind.OTHER
    }
}
