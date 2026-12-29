package com.zerotoempire.game

/** Pure purchase-recovery rules kept separate so Billing edge cases remain unit-testable. */
object PurchaseRecovery {
    /** Google Play transactions are identified by token; duplicate callbacks must be processed once. */
    fun <T> distinctTransactions(transactions: List<T>, token: (T) -> String): List<T> =
        transactions.distinctBy(token)

    fun extraConsumableGems(products: List<StoreProduct>): Int {
        val extraSmall = (products.count { it == StoreProduct.GEM_PACK_SMALL } - 1).coerceAtLeast(0)
        val extraMedium = (products.count { it == StoreProduct.GEM_PACK_MEDIUM } - 1).coerceAtLeast(0)
        return recoveredConsumableGemValue(extraSmall, extraMedium)
    }

    /** Saturating arithmetic keeps restore compensation representable even for pathological histories. */
    internal fun recoveredConsumableGemValue(extraSmall: Int, extraMedium: Int): Int {
        val recovered = extraSmall.coerceAtLeast(0).toLong() * StoreProduct.GEM_PACK_SMALL.gemAmount +
            extraMedium.coerceAtLeast(0).toLong() * StoreProduct.GEM_PACK_MEDIUM.gemAmount
        return recovered.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }

    /** Consumables are transactional: only one restore waiter may receive them after consumption. */
    fun deliveryForWaiter(products: List<StoreProduct>, waiterIndex: Int): List<StoreProduct> =
        if (waiterIndex == 0) products else products.filterNot { it.consumable }

    /**
     * A complete successful Play restore is authoritative for permanent ownership. A failed or
     * partial restore must remain non-destructive because absence may only reflect a transient
     * Billing failure rather than a revoked entitlement.
     */
    fun permanentOwned(
        product: StoreProduct,
        currentOwned: Boolean,
        restoredProducts: Set<StoreProduct>,
        authoritative: Boolean
    ): Boolean = product in restoredProducts || (!authoritative && currentOwned)

    /**
     * A restore may finish after a more recent PURCHASED callback, especially
     * while its consumables settle. Merge only the permanent confirmations
     * observed during that query; keep duplicate consumable deliveries intact.
     */
    internal fun withConcurrentConfirmations(
        result: RestoreResult,
        confirmedDuringRestore: Set<StoreProduct>,
    ): RestoreResult {
        val permanent = confirmedDuringRestore.filterNot { it.consumable }.toSet()
        if (permanent.isEmpty()) return result
        val products = result.products + permanent.filterNot { it in result.products }
        val pending = result.pendingProducts - permanent
        return when (result) {
            is RestoreResult.Success -> result.copy(products = products, pendingProducts = pending)
            is RestoreResult.Failed -> result.copy(products = products, pendingProducts = pending)
        }
    }
}
