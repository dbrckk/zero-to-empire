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

class PlayBillingGateway(
    private val context: Context,
    private val persistCredit: (StoreProduct, String, (Boolean) -> Unit) -> Unit,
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
                restoreInFlight = false
            }
        })
    }

    override fun disconnect() {
        restoreRunId++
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
            val recovered = mutableListOf<StoreProduct>()
            var failures = ambiguousPurchases
            var remaining = resolvedPurchases.size
            fun finishIfReady() {
                if (remaining != 0 || runId != restoreRunId) return
                finishRestore(runId, if (failures == 0) RestoreResult.Success(recovered, pendingProducts)
                    else RestoreResult.Failed("Some purchases could not be restored. Please retry.", recovered, pendingProducts))
            }
            finishIfReady()
            resolvedPurchases.forEach { (purchase, product) ->
                deliver(purchase, product) { success ->
                    if (success) recovered += product else failures++
                    remaining--
                    finishIfReady()
                }
            }
        }
    }

    private val delivering = mutableMapOf<String, MutableList<(Boolean) -> Unit>>()

    private fun deliver(purchase: Purchase, product: StoreProduct, callback: (Boolean) -> Unit) {
        val token = purchase.purchaseToken
        delivering[token]?.let { it.add(callback); return }
        delivering[token] = mutableListOf(callback)
        fun finish(ok: Boolean) { delivering.remove(token)?.forEach { it(ok) } }
        persistCredit(product, token) { saved ->
            when {
                !saved -> finish(false)
                product.consumable -> consumeRecovered(purchase, ::finish)
                else -> acknowledge(purchase) { finish(it.responseCode == BillingClient.BillingResponseCode.OK) }
            }
        }
    }

    private fun finishRestore(runId: Long, result: RestoreResult) {
        if (runId != restoreRunId) return
        val callbacks = restoreCallbacks.toList()
        restoreCallbacks.clear()
        restoreInFlight = false
        callbacks.forEachIndexed { index, callback ->
            val products = PurchaseRecovery.deliveryForWaiter(result.products, index)
            callback(when (result) {
                is RestoreResult.Success -> result.copy(products = products)
                is RestoreResult.Failed -> result.copy(products = products)
            })
        }
    }

    private fun failAllRestores(reason: String) {
        restoreRunId++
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
                val deferred = deferredPurchases[purchase.purchaseToken]?.takeIf { it.product == product }
                val activeCallback = if (expectedProduct != null) pendingResult else null
                deliver(purchase, product) { success ->
                    val result = if (success) PurchaseResult.Success(product, purchase.purchaseToken)
                        else PurchaseResult.Failed("Purchase confirmation pending. Retry Restore Purchases.")
                    if (deferred != null) completeDeferred(purchase.purchaseToken, deferred.callback, result)
                    else if (activeCallback != null) completePending(activeCallback, result)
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

    private fun consumeRecovered(purchase: Purchase, done: (Boolean) -> Unit) {
        val params = ConsumeParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build()
        billingClient.consumeAsync(params) { result, _ ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) recordFailure(result, BillingOperation.RECOVER_CONSUMABLE)
            reconnectIfTransient(result)
            done(result.responseCode == BillingClient.BillingResponseCode.OK)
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
