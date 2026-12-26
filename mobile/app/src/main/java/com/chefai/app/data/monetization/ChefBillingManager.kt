package com.chefai.app.data.monetization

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
import com.chefai.app.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class ProPlanTier(val productId: String) {
    MONTHLY(BuildConfig.PRO_MONTHLY_PRODUCT_ID),
    YEARLY(BuildConfig.PRO_YEARLY_PRODUCT_ID)
}

data class BillingUiState(
    val isProActive: Boolean = false,
    val activePurchaseToken: String = "",
    val activeProductId: String? = null,
    val monthlyPriceLabel: String = "Monthly Pro",
    val yearlyPriceLabel: String = "Yearly Pro • Save 33%",
    val isStoreReady: Boolean = false,
    val isLoading: Boolean = false,
    val statusMessage: String? = null
)

/**
 * Google Play Billing Library 8.0.0 subscription manager for Chef Aika Pro.
 *
 * Handles:
 * - Automatic Play Billing service reconnection (`enableAutoServiceReconnection()`)
 * - Monthly & Yearly subscription product queries (`QueryProductDetailsResult`)
 * - Purchase verification, acknowledgment (mandatory within 3 days on Play), and Restore Purchases
 * - Graceful degradation when sideloaded outside Google Play
 */
class ChefBillingManager(
    context: Context,
    private val onProEntitlementChanged: (isPro: Boolean, purchaseToken: String) -> Unit
) : PurchasesUpdatedListener {

    private val appContext = context.applicationContext
    private val _uiState = MutableStateFlow(BillingUiState())
    val uiState: StateFlow<BillingUiState> = _uiState.asStateFlow()

    private val productDetailsMap = mutableMapOf<String, ProductDetails>()

    private val billingClient: BillingClient? = runCatching {
        BillingClient.newBuilder(appContext)
            .setListener(this)
            .enablePendingPurchases(
                PendingPurchasesParams.newBuilder()
                    .enableOneTimeProducts()
                    .enablePrepaidPlans()
                    .build()
            )
            .enableAutoServiceReconnection()
            .build()
    }.getOrNull()

    fun startConnection() {
        val client = billingClient ?: return
        runCatching {
            client.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                        _uiState.update { it.copy(isStoreReady = true) }
                        querySubscriptionProducts()
                        refreshPurchases(silent = true)
                    } else {
                        _uiState.update { it.copy(isStoreReady = false) }
                    }
                }

                override fun onBillingServiceDisconnected() {
                    _uiState.update { it.copy(isStoreReady = false) }
                }
            })
        }
    }

    fun querySubscriptionProducts() {
        val products = listOf(
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(ProPlanTier.MONTHLY.productId)
                .setProductType(BillingClient.ProductType.SUBS)
                .build(),
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(ProPlanTier.YEARLY.productId)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        )
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(products)
            .build()

        val client = billingClient ?: return
        runCatching {
            client.queryProductDetailsAsync(params) { billingResult, queryResult ->
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    val detailsList = queryResult.productDetailsList
                    synchronized(productDetailsMap) {
                        productDetailsMap.clear()
                        detailsList.forEach { productDetailsMap[it.productId] = it }
                    }
                    val monthlyFormatted = extractFormattedPrice(detailsList.firstOrNull {
                        it.productId == ProPlanTier.MONTHLY.productId
                    })
                    val yearlyFormatted = extractFormattedPrice(detailsList.firstOrNull {
                        it.productId == ProPlanTier.YEARLY.productId
                    })
                    _uiState.update {
                        it.copy(
                            isStoreReady = true,
                            monthlyPriceLabel = monthlyFormatted?.let { p -> "$p / month" } ?: it.monthlyPriceLabel,
                            yearlyPriceLabel = yearlyFormatted?.let { p -> "$p / year" } ?: it.yearlyPriceLabel
                        )
                    }
                }
            }
        }
    }

    fun refreshPurchases(silent: Boolean = false) {
        if (!silent) {
            _uiState.update { it.copy(isLoading = true, statusMessage = null) }
        }
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()

        val client = billingClient
        if (client == null) {
            if (!silent) {
                _uiState.update {
                    it.copy(isLoading = false, statusMessage = "Google Play Billing is unavailable on this device.")
                }
            }
            return
        }
        runCatching {
            client.queryPurchasesAsync(params) { billingResult, purchases ->
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    processPurchaseList(purchases, showRestoreMessage = !silent)
                } else if (!silent) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            statusMessage = "Google Play Billing is unavailable on this build. Subscriptions activate once installed from Google Play."
                        )
                    }
                }
            }
        }.onFailure {
            if (!silent) {
                _uiState.update {
                    it.copy(isLoading = false, statusMessage = "Could not connect to Google Play Billing.")
                }
            }
        }
    }

    fun launchSubscriptionFlow(activity: Activity, tier: ProPlanTier) {
        val details = synchronized(productDetailsMap) { productDetailsMap[tier.productId] }
        if (details == null) {
            // Re-query once and give an honest Play Store explanation if SKU isn't active on sideload APK
            querySubscriptionProducts()
            _uiState.update {
                it.copy(
                    statusMessage = "Chef Aika Pro subscriptions (${tier.productId}) activate via Google Play Store once published in Play Console."
                )
            }
            return
        }

        val offerToken = details.subscriptionOfferDetails
            ?.firstOrNull()
            ?.offerToken
        if (offerToken.isNullOrBlank()) {
            _uiState.update { it.copy(statusMessage = "No active subscription offer found in Google Play.") }
            return
        }

        val productDetailsParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .setOfferToken(offerToken)
            .build()

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productDetailsParams))
            .build()

        val client = billingClient
        if (client == null) {
            _uiState.update { it.copy(statusMessage = "Google Play Billing is unavailable on this device.") }
            return
        }
        _uiState.update { it.copy(isLoading = true, statusMessage = null) }
        val result = runCatching { client.launchBillingFlow(activity, flowParams) }.getOrNull()
        if (result == null || result.responseCode != BillingClient.BillingResponseCode.OK) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    statusMessage = result?.debugMessage?.ifBlank { null }
                        ?: "Unable to open Google Play checkout right now."
                )
            }
        }
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: MutableList<Purchase>?) {
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                processPurchaseList(purchases.orEmpty(), showRestoreMessage = false)
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _uiState.update { it.copy(isLoading = false, statusMessage = null) }
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                refreshPurchases(silent = false)
            }
            else -> {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        statusMessage = billingResult.debugMessage.ifBlank { "Purchase could not be completed." }
                    )
                }
            }
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun processPurchaseList(purchases: List<Purchase>, showRestoreMessage: Boolean) {
        val activePro = purchases.firstOrNull { purchase ->
            purchase.purchaseState == Purchase.PurchaseState.PURCHASED &&
                purchase.products.any {
                    it == ProPlanTier.MONTHLY.productId || it == ProPlanTier.YEARLY.productId
                }
        }

        if (activePro != null) {
            if (!activePro.isAcknowledged) {
                val ackParams = AcknowledgePurchaseParams.newBuilder()
                    .setPurchaseToken(activePro.purchaseToken)
                    .build()
                runCatching { billingClient?.acknowledgePurchase(ackParams) { } }
            }
            val productId = activePro.products.firstOrNull()
            _uiState.update {
                it.copy(
                    isProActive = true,
                    activePurchaseToken = activePro.purchaseToken,
                    activeProductId = productId,
                    isLoading = false,
                    statusMessage = if (showRestoreMessage) "Chef Aika Pro restored! Unlimited AI scans active." else "Welcome to Chef Aika Pro! Unlimited AI scans unlocked."
                )
            }
            onProEntitlementChanged(true, activePro.purchaseToken)
        } else {
            _uiState.update {
                it.copy(
                    isProActive = false,
                    activePurchaseToken = "",
                    activeProductId = null,
                    isLoading = false,
                    statusMessage = if (showRestoreMessage) "No active Chef Aika Pro subscription found on this Google account." else it.statusMessage
                )
            }
            onProEntitlementChanged(false, "")
        }
    }

    private fun extractFormattedPrice(details: ProductDetails?): String? {
        return details?.subscriptionOfferDetails
            ?.firstOrNull()
            ?.pricingPhases
            ?.pricingPhaseList
            ?.lastOrNull()
            ?.formattedPrice
    }
}
