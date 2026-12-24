package com.solwhalelabs.app.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.ConcurrentHashMap

class BillingManager(context: Context) : PurchasesUpdatedListener {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val productDetailsMap = ConcurrentHashMap<String, ProductDetails>()

    private val _state = MutableStateFlow(
        BillingState(
            activeTier = PlanTier.fromId(prefs.getString(KEY_ACTIVE_TIER, PlanTier.CORE.id)),
        ),
    )
    val state: StateFlow<BillingState> = _state.asStateFlow()

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build(),
        )
        .enableAutoServiceReconnection()
        .build()

    fun startConnection() {
        if (billingClient.isReady) {
            queryCatalogAndPurchases(announceRestore = false)
            return
        }
        _state.update { it.copy(isLoading = true) }
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    _state.update { it.copy(billingAvailable = true, isLoading = false) }
                    queryCatalogAndPurchases(announceRestore = false)
                } else {
                    _state.update { it.copy(billingAvailable = false, isLoading = false) }
                }
            }

            override fun onBillingServiceDisconnected() {
                _state.update { it.copy(billingAvailable = false, isLoading = false) }
            }
        })
    }

    private fun queryCatalogAndPurchases(announceRestore: Boolean) {
        querySubscriptionCatalog()
        queryActiveSubscriptions(announceRestore = announceRestore)
    }

    private fun querySubscriptionCatalog() {
        val products = BillingProducts.ALL_SUBSCRIPTION_IDS.map { productId ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(productId)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(products)
            .build()

        billingClient.queryProductDetailsAsync(params) { result, detailsResult ->
            val detailsList = detailsResult.productDetailsList
            if (result.responseCode != BillingClient.BillingResponseCode.OK) return@queryProductDetailsAsync
            val prices = mutableMapOf<String, String>()
            for (details in detailsList) {
                productDetailsMap[details.productId] = details
                val formatted = details.subscriptionOfferDetails
                    ?.firstOrNull()
                    ?.pricingPhases
                    ?.pricingPhaseList
                    ?.firstOrNull()
                    ?.formattedPrice
                if (!formatted.isNullOrBlank()) {
                    prices[details.productId] = "$formatted/mo"
                }
            }
            if (prices.isNotEmpty()) {
                _state.update { it.copy(productPrices = it.productPrices + prices) }
            }
        }
    }

    fun restorePurchases() {
        if (!billingClient.isReady) {
            _state.update {
                it.copy(
                    statusMessage = "Connecting to Google Play…",
                    isLoading = true,
                )
            }
            billingClient.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                        _state.update { it.copy(billingAvailable = true) }
                        queryCatalogAndPurchases(announceRestore = true)
                    } else {
                        _state.update {
                            it.copy(
                                billingAvailable = false,
                                isLoading = false,
                                statusMessage = "Google Play is unavailable on this device. Check Play Store sign-in and try again.",
                            )
                        }
                    }
                }

                override fun onBillingServiceDisconnected() {
                    _state.update { it.copy(billingAvailable = false, isLoading = false) }
                }
            })
            return
        }
        _state.update { it.copy(isLoading = true, statusMessage = null) }
        queryActiveSubscriptions(announceRestore = true)
    }

    private fun queryActiveSubscriptions(announceRestore: Boolean) {
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()

        billingClient.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        statusMessage = if (announceRestore) "Could not reach Google Play. Try again shortly." else it.statusMessage,
                    )
                }
                return@queryPurchasesAsync
            }

            val activeIds = mutableListOf<String>()
            for (purchase in purchases) {
                if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                    activeIds.addAll(purchase.products)
                    acknowledgeIfNeeded(purchase)
                }
            }
            val tier = BillingProducts.resolveHighestTier(activeIds)
            persistTier(tier)
            val msg = if (announceRestore) {
                if (tier == PlanTier.CORE) {
                    "No active Google Play subscriptions found."
                } else {
                    "Restored ${tier.displayName} plan from Google Play."
                }
            } else {
                null
            }
            _state.update {
                it.copy(
                    activeTier = tier,
                    isLoading = false,
                    statusMessage = msg ?: it.statusMessage,
                )
            }
        }
    }

    fun launchSubscription(activity: Activity, productId: String) {
        if (!billingClient.isReady) {
            _state.update {
                it.copy(
                    statusMessage = "Google Play Billing is not ready yet. Check Play Store sign-in and try again.",
                )
            }
            startConnection()
            return
        }
        val details = productDetailsMap[productId]
        val offerToken = details?.subscriptionOfferDetails?.firstOrNull()?.offerToken
        if (details == null || offerToken.isNullOrBlank()) {
            _state.update {
                it.copy(
                    statusMessage = "Plan pricing is loading from Google Play. Please try again in a moment.",
                )
            }
            querySubscriptionCatalog()
            return
        }
        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .setOfferToken(offerToken)
            .build()
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams))
            .build()
        val launchResult = billingClient.launchBillingFlow(activity, flowParams)
        if (launchResult.responseCode != BillingClient.BillingResponseCode.OK) {
            _state.update {
                it.copy(statusMessage = "Could not open Google Play checkout (${launchResult.debugMessage}).")
            }
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                val activeIds = mutableListOf<String>()
                purchases.orEmpty().forEach { purchase ->
                    if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                        activeIds.addAll(purchase.products)
                        acknowledgeIfNeeded(purchase)
                    }
                }
                if (activeIds.isNotEmpty()) {
                    val tier = BillingProducts.resolveHighestTier(activeIds)
                    persistTier(tier)
                    _state.update {
                        it.copy(
                            activeTier = tier,
                            isLoading = false,
                            statusMessage = "Subscribed to ${tier.displayName} via Google Play.",
                        )
                    }
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _state.update { it.copy(isLoading = false, statusMessage = null) }
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                queryActiveSubscriptions(announceRestore = true)
            }
            else -> {
                _state.update {
                    it.copy(
                        isLoading = false,
                        statusMessage = "Google Play could not complete the purchase. Please try again.",
                    )
                }
            }
        }
    }

    private fun acknowledgeIfNeeded(purchase: Purchase) {
        if (purchase.isAcknowledged) return
        val params = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(purchase.purchaseToken)
            .build()
        billingClient.acknowledgePurchase(params) { /* Acknowledged asynchronously */ }
    }

    private fun persistTier(tier: PlanTier) {
        prefs.edit().putString(KEY_ACTIVE_TIER, tier.id).apply()
    }

    fun clearStatus() {
        _state.update { it.copy(statusMessage = null) }
    }

    fun destroy() {
        if (billingClient.isReady) {
            billingClient.endConnection()
        }
    }

    companion object {
        private const val PREFS_NAME = "solwhale_play_billing"
        private const val KEY_ACTIVE_TIER = "active_tier"
    }
}
