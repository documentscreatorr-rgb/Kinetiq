package com.example.billing

import android.app.Activity
import android.content.Context
import android.util.Log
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

sealed interface BillingUiState {
    data object Idle : BillingUiState
    data object Connecting : BillingUiState
    data class Ready(
        val products: List<ProductDetails>,
        val activePurchaseProductIds: Set<String>
    ) : BillingUiState
    data class Unavailable(val reason: String) : BillingUiState
    data class Error(val message: String) : BillingUiState
}

/**
 * Real Google Play Billing Library wrapper.
 * Does NOT simulate or fake purchase success.
 * Requires Play Console subscription products:
 *  - kinetiq_premium_monthly
 *  - kinetiq_premium_annual
 */
class BillingManager(context: Context) : PurchasesUpdatedListener {
    companion object {
        const val SKU_MONTHLY = "kinetiq_premium_monthly"
        const val SKU_ANNUAL = "kinetiq_premium_annual"
    }

    private val _state = MutableStateFlow<BillingUiState>(BillingUiState.Idle)
    val state: StateFlow<BillingUiState> = _state.asStateFlow()

    private val _lastPurchaseMessage = MutableStateFlow<String?>(null)
    val lastPurchaseMessage: StateFlow<String?> = _lastPurchaseMessage.asStateFlow()

    private val billingClient: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()
        )
        .build()

    private var cachedProducts: List<ProductDetails> = emptyList()
    private var activeIds: Set<String> = emptySet()

    fun connect() {
        if (billingClient.isReady) {
            queryProductsAndPurchases()
            return
        }
        _state.value = BillingUiState.Connecting
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    queryProductsAndPurchases()
                } else {
                    Log.w("Billing", "Play Billing unavailable: ${result.debugMessage}")
                    _state.value = BillingUiState.Unavailable(
                        "Google Play Billing is unavailable on this device (${result.debugMessage.ifBlank { "code ${result.responseCode}" }})."
                    )
                }
            }

            override fun onBillingServiceDisconnected() {
                _state.value = BillingUiState.Unavailable("Google Play Billing service disconnected. Retry to reconnect.")
            }
        })
    }

    private fun queryProductsAndPurchases() {
        val productList = listOf(
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(SKU_MONTHLY)
                .setProductType(BillingClient.ProductType.SUBS)
                .build(),
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(SKU_ANNUAL)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        )
        val params = QueryProductDetailsParams.newBuilder().setProductList(productList).build()
        billingClient.queryProductDetailsAsync(params) { billingResult, detailsList ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                cachedProducts = detailsList
                queryActivePurchases()
            } else {
                _state.value = BillingUiState.Error("Failed to query plans: ${billingResult.debugMessage}")
            }
        }
    }

    private fun queryActivePurchases() {
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()
        billingClient.queryPurchasesAsync(params) { billingResult, purchases ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                activeIds = purchases
                    .filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }
                    .flatMap { it.products }
                    .toSet()
                _state.value = BillingUiState.Ready(cachedProducts, activeIds)
            } else {
                _state.value = BillingUiState.Ready(cachedProducts, emptySet())
            }
        }
    }

    fun launchSubscriptionFlow(activity: Activity, productDetails: ProductDetails) {
        val offerToken = productDetails.subscriptionOfferDetails?.firstOrNull()?.offerToken
        if (offerToken.isNullOrBlank()) {
            _lastPurchaseMessage.value = "No active subscription offer found in Google Play Console for ${productDetails.productId}."
            return
        }
        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(productDetails)
            .setOfferToken(offerToken)
            .build()
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams))
            .build()
        val result = billingClient.launchBillingFlow(activity, flowParams)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            _lastPurchaseMessage.value = "Could not start purchase: ${result.debugMessage}"
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                purchases?.forEach { purchase ->
                    if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED && !purchase.isAcknowledged) {
                        val ackParams = AcknowledgePurchaseParams.newBuilder()
                            .setPurchaseToken(purchase.purchaseToken)
                            .build()
                        billingClient.acknowledgePurchase(ackParams) { ackResult ->
                            if (ackResult.responseCode == BillingClient.BillingResponseCode.OK) {
                                _lastPurchaseMessage.value = "Purchase acknowledged by Google Play. Server-side verification recommended before unlocking entitlements."
                                queryActivePurchases()
                            } else {
                                _lastPurchaseMessage.value = "Purchase acknowledgement failed: ${ackResult.debugMessage}"
                            }
                        }
                    }
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _lastPurchaseMessage.value = "Purchase cancelled."
            }
            else -> {
                _lastPurchaseMessage.value = "Billing error: ${result.debugMessage.ifBlank { "code ${result.responseCode}" }}"
            }
        }
    }

    fun clearMessage() {
        _lastPurchaseMessage.value = null
    }

    fun release() {
        billingClient.endConnection()
    }
}
