package com.northfield.echoroom.billing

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
import com.northfield.echoroom.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ProPlanTier(
    val productId: String,
    val title: String,
    val fallbackPrice: String,
    val cadenceLabel: String,
    val isSubscription: Boolean,
    val isHighlighted: Boolean = false,
) {
    MONTHLY(
        productId = "echoroom_pro_monthly",
        title = "Studio Monthly",
        fallbackPrice = "$5.99",
        cadenceLabel = "/ month",
        isSubscription = true,
    ),
    YEARLY(
        productId = "echoroom_pro_yearly",
        title = "Studio Annual",
        fallbackPrice = "$34.99",
        cadenceLabel = "/ year • Best Value",
        isSubscription = true,
        isHighlighted = true,
    ),
    LIFETIME(
        productId = "echoroom_pro_lifetime",
        title = "Lifetime Studio",
        fallbackPrice = "$69.99",
        cadenceLabel = "one-time",
        isSubscription = false,
    ),
}

data class ProProductUi(
    val tier: ProPlanTier,
    val formattedPrice: String,
    val isAvailableInStore: Boolean,
)

data class EntitlementState(
    val isPaidPro: Boolean = false,
    val isPreviewPro: Boolean = false,
    val isPendingPurchase: Boolean = false,
    val isBillingConnected: Boolean = false,
    val isBusy: Boolean = false,
    val activePlanLabel: String = "Free Tier",
    val statusMessage: String? = null,
    val products: List<ProProductUi> =
        ProPlanTier.entries.map { ProProductUi(it, it.fallbackPrice, isAvailableInStore = false) },
) {
    val isProActive: Boolean get() = isPaidPro || isPreviewPro
}

interface BillingController {
    val state: StateFlow<EntitlementState>

    fun start()

    fun onResumeRefresh()

    fun launchPurchase(
        activity: Activity,
        tier: ProPlanTier,
    )

    fun restorePurchases()

    fun setPreviewPro(enabled: Boolean)
}

class BillingEntitlementManager(
    context: Context,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) : BillingController {
    private val appContext = context.applicationContext
    private val _state = MutableStateFlow(EntitlementState())
    override val state: StateFlow<EntitlementState> = _state.asStateFlow()

    private val cachedDetails = mutableMapOf<String, ProductDetails>()
    private var billingClient: BillingClient? = null

    private val purchasesUpdatedListener =
        PurchasesUpdatedListener { billingResult, purchases ->
            when (billingResult.responseCode) {
                BillingClient.BillingResponseCode.OK -> {
                    handlePurchases(purchases.orEmpty(), fromRestore = false)
                }
                BillingClient.BillingResponseCode.USER_CANCELED -> {
                    _state.update { it.copy(isBusy = false, statusMessage = "Purchase canceled.") }
                }
                BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                    onResumeRefresh()
                }
                else -> {
                    _state.update {
                        it.copy(
                            isBusy = false,
                            statusMessage = "Play Billing unavailable (${billingResult.debugMessage}).",
                        )
                    }
                }
            }
        }

    override fun start() {
        if (!BuildConfig.BILLING_ENABLED || billingClient != null) return
        val client =
            runCatching {
                BillingClient.newBuilder(appContext)
                    .setListener(purchasesUpdatedListener)
                    .enablePendingPurchases(
                        PendingPurchasesParams.newBuilder()
                            .enableOneTimeProducts()
                            .enablePrepaidPlans()
                            .build(),
                    )
                    .build()
            }.getOrNull() ?: return

        billingClient = client
        connectAndQuery(client)
    }

    override fun onResumeRefresh() {
        val client = billingClient ?: return
        if (!client.isReady) {
            connectAndQuery(client)
            return
        }
        queryActivePurchases(client, fromRestore = false)
    }

    override fun restorePurchases() {
        val client = billingClient
        when {
            client == null ->
                _state.update { it.copy(statusMessage = "Google Play Store connection unavailable offline.") }
            !client.isReady -> {
                _state.update { it.copy(isBusy = true, statusMessage = "Connecting to Google Play Store...") }
                connectAndQuery(client)
            }
            else -> {
                _state.update { it.copy(isBusy = true, statusMessage = "Checking Play Store purchases...") }
                queryActivePurchases(client, fromRestore = true)
            }
        }
    }

    override fun launchPurchase(
        activity: Activity,
        tier: ProPlanTier,
    ) {
        val client = billingClient
        val details = cachedDetails[tier.productId]
        if (client == null || !client.isReady || details == null) {
            _state.update {
                it.copy(
                    statusMessage = "Play Billing catalog unavailable offline. Please check Play Store connection.",
                )
            }
            return
        }

        val productParamsBuilder =
            BillingFlowParams.ProductDetailsParams.newBuilder()
                .setProductDetails(details)

        if (tier.isSubscription) {
            val offerToken = details.subscriptionOfferDetails?.firstOrNull()?.offerToken
            if (offerToken.isNullOrBlank()) {
                _state.update { it.copy(statusMessage = "No active subscription offer found.") }
                return
            }
            productParamsBuilder.setOfferToken(offerToken)
        }

        val flowParams =
            BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(listOf(productParamsBuilder.build()))
                .build()

        _state.update { it.copy(isBusy = true, statusMessage = null) }
        val result = client.launchBillingFlow(activity, flowParams)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            _state.update {
                it.copy(isBusy = false, statusMessage = "Could not launch Play purchase (${result.debugMessage}).")
            }
        }
    }

    override fun setPreviewPro(enabled: Boolean) {
        if (!BuildConfig.DEBUG && BuildConfig.BILLING_ENABLED) return
        _state.update { current ->
            current.copy(
                isPreviewPro = enabled,
                activePlanLabel = resolvePlanLabel(current.isPaidPro, enabled, current.isPendingPurchase),
                statusMessage =
                    if (enabled) {
                        "Test Pro Preview enabled for evaluation."
                    } else {
                        "Returned to Free Tier."
                    },
            )
        }
    }

    private fun connectAndQuery(client: BillingClient) {
        client.startConnection(
            object : BillingClientStateListener {
                override fun onBillingSetupFinished(billingResult: BillingResult) {
                    if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                        _state.update { it.copy(isBillingConnected = true) }
                        queryProductCatalog(client)
                        queryActivePurchases(client, fromRestore = false)
                    } else {
                        _state.update { it.copy(isBillingConnected = false) }
                    }
                }

                override fun onBillingServiceDisconnected() {
                    _state.update { it.copy(isBillingConnected = false) }
                }
            },
        )
    }

    private fun queryProductCatalog(client: BillingClient) {
        val subsList =
            ProPlanTier.entries
                .filter { it.isSubscription }
                .map {
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(it.productId)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build()
                }
        val inAppList =
            ProPlanTier.entries
                .filter { !it.isSubscription }
                .map {
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(it.productId)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build()
                }

        client.queryProductDetailsAsync(
            QueryProductDetailsParams.newBuilder().setProductList(subsList).build(),
        ) { result, detailsResult ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                detailsResult.productDetailsList.forEach { cachedDetails[it.productId] = it }
                publishCatalog()
            }
        }

        client.queryProductDetailsAsync(
            QueryProductDetailsParams.newBuilder().setProductList(inAppList).build(),
        ) { result, detailsResult ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                detailsResult.productDetailsList.forEach { cachedDetails[it.productId] = it }
                publishCatalog()
            }
        }
    }

    private fun publishCatalog() {
        val uiList =
            ProPlanTier.entries.map { tier ->
                val d = cachedDetails[tier.productId]
                val price =
                    if (tier.isSubscription) {
                        d?.subscriptionOfferDetails
                            ?.firstOrNull()
                            ?.pricingPhases
                            ?.pricingPhaseList
                            ?.firstOrNull()
                            ?.formattedPrice
                    } else {
                        d?.oneTimePurchaseOfferDetails?.formattedPrice
                    }
                ProProductUi(
                    tier = tier,
                    formattedPrice = price ?: tier.fallbackPrice,
                    isAvailableInStore = d != null,
                )
            }
        _state.update { it.copy(products = uiList) }
    }

    private fun queryActivePurchases(
        client: BillingClient,
        fromRestore: Boolean,
    ) {
        val collected = mutableListOf<Purchase>()
        client.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build(),
        ) { subRes, subPurchases ->
            val subOk = subRes.responseCode == BillingClient.BillingResponseCode.OK
            if (subOk) {
                collected += subPurchases
            }
            client.queryPurchasesAsync(
                QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build(),
            ) { inAppRes, inAppPurchases ->
                val inAppOk = inAppRes.responseCode == BillingClient.BillingResponseCode.OK
                if (inAppOk) {
                    collected += inAppPurchases
                }
                if (!subOk && !inAppOk) {
                    _state.update {
                        it.copy(
                            isBusy = false,
                            statusMessage = "Unable to verify Play Store purchases right now. Preserving cached tier.",
                        )
                    }
                } else {
                    handlePurchases(collected, fromRestore = fromRestore)
                }
            }
        }
    }

    internal fun handlePurchases(
        purchases: List<Purchase>,
        fromRestore: Boolean,
    ) {
        var hasPurchased = false
        var hasPending = false
        val validIds = ProPlanTier.entries.map { it.productId }.toSet()

        for (purchase in purchases) {
            if (purchase.products.none { it in validIds }) continue
            when (purchase.purchaseState) {
                Purchase.PurchaseState.PURCHASED -> {
                    hasPurchased = true
                    if (!purchase.isAcknowledged) {
                        acknowledgePurchase(purchase)
                    }
                }
                Purchase.PurchaseState.PENDING -> {
                    hasPending = true
                }
                else -> Unit
            }
        }

        scope.launch {
            _state.update { current ->
                val msg =
                    when {
                        hasPurchased && fromRestore -> "Pro purchase restored."
                        hasPurchased -> "EchoRoom Pro unlocked."
                        hasPending -> "Purchase pending store confirmation. Pro unlocks once settled."
                        fromRestore -> "No previous Pro purchases found for this Google account."
                        else -> current.statusMessage
                    }
                current.copy(
                    isPaidPro = hasPurchased,
                    isPendingPurchase = hasPending,
                    isBusy = false,
                    activePlanLabel = resolvePlanLabel(hasPurchased, current.isPreviewPro, hasPending),
                    statusMessage = msg,
                )
            }
        }
    }

    private fun acknowledgePurchase(purchase: Purchase) {
        val client = billingClient ?: return
        val params = AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build()
        client.acknowledgePurchase(params) { /* handled silently; state already updated */ }
    }

    private fun resolvePlanLabel(
        isPaid: Boolean,
        isPreview: Boolean,
        isPending: Boolean,
    ): String =
        when {
            isPaid -> "EchoRoom Pro (Active)"
            isPreview -> "EchoRoom Pro (Preview)"
            isPending -> "Pending Confirmation"
            else -> "Free Tier"
        }
}
