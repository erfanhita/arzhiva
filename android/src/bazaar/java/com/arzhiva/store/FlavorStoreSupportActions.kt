package com.arzhiva.store

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.result.ActivityResultRegistryOwner
import com.arzhiva.BuildConfig
import com.arzhiva.presentation.platform.system.CoffeePurchaseOutcome
import com.arzhiva.presentation.platform.system.CoffeeTier
import com.arzhiva.presentation.platform.system.StoreSupportActions
import ir.cafebazaar.poolakey.Connection
import ir.cafebazaar.poolakey.Payment
import ir.cafebazaar.poolakey.config.PaymentConfiguration
import ir.cafebazaar.poolakey.config.SecurityCheck
import ir.cafebazaar.poolakey.entity.SkuDetails
import ir.cafebazaar.poolakey.exception.BazaarNotFoundException
import ir.cafebazaar.poolakey.exception.BazaarNotSupportedException
import ir.cafebazaar.poolakey.exception.DisconnectException
import ir.cafebazaar.poolakey.request.PurchaseRequest
import java.lang.ref.WeakReference
import java.security.SecureRandom
import kotlin.coroutines.resume
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * Cafe Bazaar (`Poolakey 2.2.0`) store integration following Babrikhan's battle-tested pattern:
 * - RSA signature verification from `BuildConfig.IAB_PUBLIC_KEY`
 * - Live price fetching + auto-consume for consumable coffee tip-jar SKUs
 * - Native Bazaar update modal, rating/comment, and developer's other apps links
 * - Neutral network error messages (zero VPN/circumvention references)
 */
class FlavorStoreSupportActions(
    private val context: Context
) : StoreSupportActions {

    override val supportsStoreIabTipJar: Boolean = true
    override val storeNameFa: String = "کافه‌بازار"
    override val storeNameEn: String = "Cafe Bazaar"

    private val tag = "ArzhivaBazaar"
    private val secureRandom = SecureRandom()
    private var payment: Payment? = null
    private var paymentConnection: Connection? = null
    private var isConnected = false
    private var activityRef: WeakReference<Activity>? = null

    private val _livePrices = MutableStateFlow<Map<String, String>>(emptyMap())
    override val livePrices: StateFlow<Map<String, String>> = _livePrices.asStateFlow()

    init {
        setupPayment()
    }

    fun attachActivity(activity: Activity?) {
        activityRef = activity?.let { WeakReference(it) }
    }

    fun release() {
        runCatching { paymentConnection?.disconnect() }
        paymentConnection = null
        isConnected = false
    }

    private fun setupPayment() {
        runCatching {
            val key = BuildConfig.IAB_PUBLIC_KEY
            val securityCheck = if (key.isNotBlank()) {
                SecurityCheck.Enable(rsaPublicKey = key)
            } else {
                SecurityCheck.Disable
            }
            payment = Payment(
                context = context,
                config = PaymentConfiguration(localSecurityCheck = securityCheck)
            )
            connectToBazaar()
        }.onFailure { err ->
            Log.e(tag, "Error initializing Poolakey: ${err.message}", err)
        }
    }

    private fun connectToBazaar(onFinished: ((Boolean) -> Unit)? = null) {
        val paymentInstance = payment ?: run {
            onFinished?.invoke(false)
            return
        }
        runCatching {
            paymentConnection = paymentInstance.connect {
                connectionSucceed {
                    isConnected = true
                    queryPricesAndConsumePending()
                    onFinished?.invoke(true)
                }
                connectionFailed { throwable ->
                    isConnected = false
                    Log.w(tag, "Bazaar connection failed: ${throwable.message}")
                    onFinished?.invoke(false)
                }
                disconnected {
                    isConnected = false
                }
            }
        }.onFailure { err ->
            Log.e(tag, "Exception connecting to Bazaar: ${err.message}", err)
            onFinished?.invoke(false)
        }
    }

    private fun queryPricesAndConsumePending() {
        val paymentInstance = payment ?: return
        if (!isConnected) return
        CoroutineScope(Dispatchers.Main).launch {
            runCatching {
                paymentInstance.getInAppSkuDetails(CoffeeTier.DEFAULT_SKUS) {
                    getSkuDetailsSucceed { skuList: List<SkuDetails> ->
                        val updated = mutableMapOf<String, String>()
                        skuList.forEach { sku ->
                            if (!sku.price.isNullOrBlank()) {
                                updated[sku.sku] = sku.price
                            }
                        }
                        if (updated.isNotEmpty()) {
                            _livePrices.value = updated
                        }
                    }
                    getSkuDetailsFailed { throwable ->
                        Log.w(tag, "Failed querying Bazaar SKUs: ${throwable.message}")
                    }
                }
                // Ensure any interrupted consumable tip purchases are consumed so users can retry cleanly.
                paymentInstance.getPurchasedProducts {
                    querySucceed { list ->
                        list.filter { it.productId in CoffeeTier.DEFAULT_SKUS }
                            .forEach { purchase ->
                                paymentInstance.consumeProduct(purchase.purchaseToken) {
                                    consumeSucceed {}
                                    consumeFailed {}
                                }
                            }
                    }
                    queryFailed {}
                }
            }
        }
    }

    override suspend fun purchaseCoffee(productId: String): CoffeePurchaseOutcome =
        withContext(Dispatchers.Main) {
            if (!isNetworkConnected()) {
                return@withContext CoffeePurchaseOutcome.Error(
                    "اتصال اینترنت برقرار نیست. اینترنت همراه یا وای‌فای را بررسی کرده و دوباره تلاش کنید."
                )
            }
            val paymentInstance = payment
                ?: return@withContext CoffeePurchaseOutcome.Error("سرویس پرداخت کافه‌بازار در دسترس نیست.")

            if (!isConnected) {
                val ok = suspendCancellableCoroutine { cont ->
                    connectToBazaar { success -> if (cont.isActive) cont.resume(success) }
                }
                if (!ok) {
                    return@withContext CoffeePurchaseOutcome.Error(
                        "اتصال به کافه‌بازار برقرار نشد. از نصب و فعال بودن برنامه کافه‌بازار اطمینان حاصل کنید."
                    )
                }
            }

            val registryOwner = activityRef?.get()
                ?.takeIf { !it.isFinishing && !it.isDestroyed } as? ActivityResultRegistryOwner
                ?: return@withContext CoffeePurchaseOutcome.Error("امکان باز کردن صفحه پرداخت در این لحظه وجود ندارد.")

            suspendCancellableCoroutine<CoffeePurchaseOutcome> { cont ->
                val payload = generateSecurePayload(productId)
                val request = PurchaseRequest(productId = productId, payload = payload)
                runCatching {
                    paymentInstance.purchaseProduct(
                        registry = registryOwner.activityResultRegistry,
                        request = request
                    ) {
                        purchaseFlowBegan {}
                        failedToBeginFlow { throwable ->
                            if (cont.isActive) {
                                cont.resume(CoffeePurchaseOutcome.Error(toPersianError(throwable)))
                            }
                        }
                        purchaseSucceed { purchaseEntity ->
                            // Consume immediately so user can support again anytime.
                            paymentInstance.consumeProduct(purchaseEntity.purchaseToken) {
                                consumeSucceed {
                                    if (cont.isActive) {
                                        cont.resume(CoffeePurchaseOutcome.Success(purchaseEntity.productId))
                                    }
                                }
                                consumeFailed {
                                    // Payment still succeeded; report success so supporter badge unlocks.
                                    if (cont.isActive) {
                                        cont.resume(CoffeePurchaseOutcome.Success(purchaseEntity.productId))
                                    }
                                }
                            }
                        }
                        purchaseCanceled {
                            if (cont.isActive) cont.resume(CoffeePurchaseOutcome.Canceled)
                        }
                        purchaseFailed { throwable ->
                            val raw = throwable.message.orEmpty()
                            val canceled = raw.contains("cancel", ignoreCase = true) ||
                                raw.contains("لغو", ignoreCase = true) ||
                                raw.contains("انصراف", ignoreCase = true)
                            if (cont.isActive) {
                                if (canceled) {
                                    cont.resume(CoffeePurchaseOutcome.Canceled)
                                } else {
                                    cont.resume(CoffeePurchaseOutcome.Error(toPersianError(throwable)))
                                }
                            }
                        }
                    }
                }.onFailure { err ->
                    if (cont.isActive) {
                        cont.resume(CoffeePurchaseOutcome.Error(toPersianError(err)))
                    }
                }
            }
        }

    override fun checkStoreUpdate() {
        if (!isNetworkConnected()) {
            Toast.makeText(
                context,
                "اتصال اینترنت برقرار نیست. لطفاً اتصال شبکه خود را بررسی کنید.",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        val pkg = context.packageName
        if (!isBazaarInstalled()) {
            openWeb("https://cafebazaar.ir/app/$pkg")
            return
        }
        val openedModal = launchStoreIntent(Intent.ACTION_VIEW, "bazaar://details/modal?id=$pkg")
        if (!openedModal && !launchStoreIntent(Intent.ACTION_VIEW, "bazaar://details?id=$pkg")) {
            openWeb("https://cafebazaar.ir/app/$pkg")
        }
    }

    override fun openStoreComment() {
        val pkg = context.packageName
        val openedEdit = launchStoreIntent(Intent.ACTION_EDIT, "bazaar://details?id=$pkg")
        if (!openedEdit && !launchStoreIntent(Intent.ACTION_VIEW, "bazaar://details?id=$pkg")) {
            openWeb("https://cafebazaar.ir/app/$pkg")
        }
    }

    override fun openDeveloperOtherApps() {
        val targetPackage = DEVELOPER_ANCHOR_PACKAGE
        val openedDev = launchStoreIntent(Intent.ACTION_VIEW, "bazaar://collection?slug=by_author&aid=$targetPackage")
        if (!openedDev && !launchStoreIntent(Intent.ACTION_VIEW, "bazaar://details?id=$targetPackage")) {
            openWeb("https://cafebazaar.ir/app/$targetPackage")
        }
    }

    private fun launchStoreIntent(action: String, uri: String): Boolean =
        runCatching {
            val intent = Intent(action, Uri.parse(uri)).apply {
                setPackage(BAZAAR_PACKAGE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)

    private fun openWeb(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    private fun isBazaarInstalled(): Boolean =
        runCatching {
            context.packageManager.getLaunchIntentForPackage(BAZAAR_PACKAGE) != null
        }.getOrDefault(false)

    private fun isNetworkConnected(): Boolean =
        runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val active = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(active) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(true)

    private fun generateSecurePayload(productId: String): String {
        val bytes = ByteArray(16)
        secureRandom.nextBytes(bytes)
        val hex = bytes.joinToString("") { "%02x".format(it) }
        return "arz_bz_${productId}_${System.currentTimeMillis()}_$hex"
    }

    private fun toPersianError(throwable: Throwable?): String {
        if (!isNetworkConnected()) {
            return "اتصال اینترنت برقرار نیست. لطفاً اتصال شبکه خود را بررسی کرده و دوباره تلاش کنید."
        }
        val raw = throwable?.message.orEmpty()
        return when {
            throwable is BazaarNotFoundException ->
                "برنامه کافه‌بازار روی دستگاه شما نصب نیست. لطفاً ابتدا کافه‌بازار را نصب کنید."
            throwable is BazaarNotSupportedException ->
                "نسخه کافه‌بازار شما قدیمی است. لطفاً آن را به‌روزرسانی کنید."
            throwable is DisconnectException ->
                "اتصال به کافه‌بازار قطع شد. لطفاً دوباره تلاش کنید."
            raw.contains("Already Owned", ignoreCase = true) ->
                "این حمایت قبلاً ثبت شده است؛ از همراهی شما سپاسگزاریم!"
            raw.contains("Billing Unavailable", ignoreCase = true) ->
                "سرویس پرداخت کافه‌بازار در دسترس نیست. حساب کاربری بازار و اتصال اینترنت را بررسی کنید."
            raw.contains("Item Unavailable", ignoreCase = true) ->
                "این گزینه حمایتی هنوز در کافه‌بازار فعال نشده است."
            raw.contains("Developer Error", ignoreCase = true) ->
                "خطای پیکربندی شناسه محصول در کافه‌بازار."
            raw.contains("network", ignoreCase = true) ||
                raw.contains("connect", ignoreCase = true) ||
                raw.contains("timeout", ignoreCase = true) ->
                "خطا در برقراری ارتباط با شبکه. لطفاً اتصال اینترنت و تنظیمات شبکه خود را بررسی کنید."
            raw.isNotBlank() -> raw
            else -> "خطا در برقراری ارتباط با کافه‌بازار."
        }
    }

    private companion object {
        const val BAZAAR_PACKAGE = "com.farsitel.bazaar"
        const val DEVELOPER_ANCHOR_PACKAGE = "ir.hita.rata"
    }
}
