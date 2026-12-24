package com.solwhalelabs.app.billing

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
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
import java.lang.ref.WeakReference
import java.util.concurrent.ConcurrentHashMap

class BillingManager(context: Context) : PurchasesUpdatedListener {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val productDetailsMap = ConcurrentHashMap<String, ProductDetails>()
    private val mainHandler = Handler(Looper.getMainLooper())

    private var pendingActivityRef: WeakReference<Activity>? = null
    private var pendingProductId: String? = null
    @Volatile private var activePurchaseToken: String? = null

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
                    val pendingSku = pendingProductId
                    val pendingAct = pendingActivityRef?.get()
                    if (pendingSku != null && pendingAct != null && !pendingAct.isFinishing) {
                        pendingProductId = null
                        pendingActivityRef = null
                        queryAndLaunchSubscription(pendingAct, pendingSku)
                        queryActiveSubscriptions(announceRestore = false)
                    } else {
                        queryCatalogAndPurchases(announceRestore = false)
                    }
                } else {
                    val hadPending = pendingProductId != null
                    pendingProductId = null
                    pendingActivityRef = null
                    _state.update {
                        it.copy(
                            billingAvailable = false,
                            isLoading = false,
                            statusMessage = if (hadPending) {
                                "Google Play Billing is unavailable on this device. Check Play Store sign-in and try again."
                            } else {
                                it.statusMessage
                            },
                        )
                    }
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

    private fun querySubscriptionCatalog(onComplete: (() -> Unit)? = null) {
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
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                val detailsList = detailsResult.productDetailsList
                val prices = mutableMapOf<String, String>()
                for (details in detailsList) {
                    productDetailsMap[details.productId] = details
                    val formatted = details.subscriptionOfferDetails
                        ?.firstOrNull()
                        ?.pricingPhases
                        ?.pricingPhaseList
                        ?.lastOrNull()
                        ?.formattedPrice
                    if (!formatted.isNullOrBlank()) {
                        prices[details.productId] = "$formatted/mo"
                    }
                }
                if (prices.isNotEmpty()) {
                    _state.update { it.copy(productPrices = it.productPrices + prices) }
                }
            }
            onComplete?.invoke()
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
            var latestToken: String? = null
            for (purchase in purchases) {
                if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                    activeIds.addAll(purchase.products)
                    latestToken = purchase.purchaseToken
                    acknowledgeIfNeeded(purchase)
                }
            }
            activePurchaseToken = latestToken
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
        val existing = productDetailsMap[productId]
        val hasOffer = existing?.subscriptionOfferDetails?.firstOrNull()?.offerToken?.isNotBlank() == true
        when (BillingProducts.decideTapAction(billingClient.isReady, hasOffer)) {
            BillingTapAction.RECONNECT_AND_LAUNCH -> {
                pendingActivityRef = WeakReference(activity)
                pendingProductId = productId
                _state.update {
                    it.copy(
                        isLoading = true,
                        statusMessage = "Connecting to Google Play…",
                    )
                }
                startConnection()
            }
            BillingTapAction.REQUERY_AND_LAUNCH -> {
                queryAndLaunchSubscription(activity, productId)
            }
            BillingTapAction.LAUNCH_NOW -> {
                launchWithDetails(activity, existing!!)
            }
        }
    }

    private fun queryAndLaunchSubscription(activity: Activity, productId: String) {
        _state.update {
            it.copy(
                isLoading = true,
                statusMessage = "Loading plan from Google Play…",
            )
        }
        querySubscriptionCatalog {
            mainHandler.post {
                if (activity.isFinishing) {
                    _state.update { it.copy(isLoading = false) }
                    return@post
                }
                val details = productDetailsMap[productId]
                val offerToken = details?.subscriptionOfferDetails?.firstOrNull()?.offerToken
                if (details == null || offerToken.isNullOrBlank()) {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            statusMessage = "This plan is not available in Google Play right now. Check Play Store sign-in and try again.",
                        )
                    }
                } else {
                    launchWithDetails(activity, details)
                }
            }
        }
    }

    private fun launchWithDetails(activity: Activity, details: ProductDetails) {
        val offerToken = details.subscriptionOfferDetails?.firstOrNull()?.offerToken
        if (offerToken.isNullOrBlank()) {
            _state.update {
                it.copy(
                    isLoading = false,
                    statusMessage = "This plan offer is unavailable in Google Play right now. Please try again.",
                )
            }
            return
        }
        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .setOfferToken(offerToken)
            .build()
        val flowBuilder = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams))
        val existingToken = activePurchaseToken
        if (!existingToken.isNullOrBlank() && _state.value.activeTier != PlanTier.CORE) {
            val targetTier = PlanTier.entries.firstOrNull { it.productId == details.productId } ?: PlanTier.SHIELD
            val isDowngrade = targetTier.rank < _state.value.activeTier.rank
            val replacementMode = if (isDowngrade) {
                BillingFlowParams.SubscriptionUpdateParams.ReplacementMode.DEFERRED
            } else {
                BillingFlowParams.SubscriptionUpdateParams.ReplacementMode.CHARGE_PRORATED_PRICE
            }
            flowBuilder.setSubscriptionUpdateParams(
                BillingFlowParams.SubscriptionUpdateParams.newBuilder()
                    .setOldPurchaseToken(existingToken)
                    .setSubscriptionReplacementMode(replacementMode)
                    .build(),
            )
        }
        val flowParams = flowBuilder.build()
        _state.update { it.copy(isLoading = false, statusMessage = null) }
        val launchResult = billingClient.launchBillingFlow(activity, flowParams)
        if (launchResult.responseCode != BillingClient.BillingResponseCode.OK) {
            _state.update {
                it.copy(statusMessage = "Could not open Google Play checkout. Please try again.")
            }
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                val activeIds = mutableListOf<String>()
                var hasPending = false
                purchases.orEmpty().forEach { purchase ->
                    when (purchase.purchaseState) {
                        Purchase.PurchaseState.PURCHASED -> {
                            activeIds.addAll(purchase.products)
                            activePurchaseToken = purchase.purchaseToken
                            acknowledgeIfNeeded(purchase)
                        }
                        Purchase.PurchaseState.PENDING -> {
                            hasPending = true
                        }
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
                } else if (hasPending) {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            statusMessage = "Purchase pending with Google Play. Access activates automatically once payment clears.",
                        )
                    }
                } else {
                    _state.update { it.copy(isLoading = false) }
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

    private fun acknowledgeIfNeeded(purchase: Purchase, attempt: Int = 1) {
        if (purchase.isAcknowledged) return
        val params = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(purchase.purchaseToken)
            .build()
        billingClient.acknowledgePurchase(params) { ackResult ->
            if (ackResult.responseCode != BillingClient.BillingResponseCode.OK && attempt < 2) {
                mainHandler.postDelayed({ acknowledgeIfNeeded(purchase, attempt + 1) }, 2000L)
            }
        }
    }

    private fun persistTier(tier: PlanTier) {
        prefs.edit().putString(KEY_ACTIVE_TIER, tier.id).apply()
    }

    fun clearStatus() {
        _state.update { it.copy(statusMessage = null) }
    }

    fun destroy() {
        pendingProductId = null
        pendingActivityRef = null
        if (billingClient.isReady) {
            billingClient.endConnection()
        }
    }

    companion object {
        private const val PREFS_NAME = "solwhale_play_billing"
        private const val KEY_ACTIVE_TIER = "active_tier"
    }
}
