package com.arzhiva.store

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Log
import android.widget.Toast
import com.arzhiva.BuildConfig
import com.arzhiva.presentation.platform.system.CoffeePurchaseOutcome
import com.arzhiva.presentation.platform.system.CoffeeTier
import com.arzhiva.presentation.platform.system.StoreSupportActions
import ir.myket.billingclient.IabHelper
import ir.myket.billingclient.util.IabResult
import ir.myket.billingclient.util.Inventory
import ir.myket.billingclient.util.Purchase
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Myket (`myket-billing-client 1.6`) store integration following Babrikhan's battle-tested pattern:
 * - Serializes IAB calls via [billingMutex] to prevent `IabAsyncInProgressException`
 * - Live price fetching + auto-consume for consumable coffee tip-jar SKUs
 * - Native Myket update check, rating/comment, and developer page intents
 * - Neutral network error messages (zero VPN/circumvention references)
 */
class FlavorStoreSupportActions(
    private val context: Context
) : StoreSupportActions {

    override val supportsStoreIabTipJar: Boolean = true
    override val storeNameFa: String = "مایکت"
    override val storeNameEn: String = "Myket"

    private val tag = "ArzhivaMyket"
    private val secureRandom = SecureRandom()
    private val billingMutex = Mutex()
    private var iabHelper: IabHelper? = null
    private var isSetup = false
    private var activityRef: WeakReference<Activity>? = null

    private val _livePrices = MutableStateFlow<Map<String, String>>(emptyMap())
    override val livePrices: StateFlow<Map<String, String>> = _livePrices.asStateFlow()

    init {
        setupBilling()
    }

    fun attachActivity(activity: Activity?) {
        activityRef = activity?.let { WeakReference(it) }
    }

    fun release() {
        runCatching { iabHelper?.dispose() }
        iabHelper = null
        isSetup = false
    }

    private fun setupBilling(onFinished: ((Boolean) -> Unit)? = null) {
        CoroutineScope(Dispatchers.Main).launch {
            runCatching {
                val helper = IabHelper(context, BuildConfig.IAB_PUBLIC_KEY)
                helper.enableDebugLogging(BuildConfig.DEBUG)
                iabHelper = helper
                helper.startSetup { result ->
                    if (result != null && result.isSuccess) {
                        isSetup = true
                        queryPricesAndConsumePending()
                        onFinished?.invoke(true)
                    } else {
                        isSetup = false
                        Log.w(tag, "Myket setup failed: code=${result?.response}, msg=${result?.message}")
                        onFinished?.invoke(false)
                    }
                }
            }.onFailure { err ->
                Log.e(tag, "Error setting up Myket IAB: ${err.message}", err)
                onFinished?.invoke(false)
            }
        }
    }

    private fun queryPricesAndConsumePending() {
        val helper = iabHelper ?: return
        if (!isSetup) return
        CoroutineScope(Dispatchers.Main).launch {
            runCatching {
                billingMutex.withLock {
                    suspendCancellableCoroutine<Unit> { cont ->
                        helper.queryInventoryAsync(true, CoffeeTier.DEFAULT_SKUS) { res: IabResult?, inv: Inventory? ->
                            if (res != null && res.isSuccess && inv != null) {
                                val updated = mutableMapOf<String, String>()
                                CoffeeTier.DEFAULT_SKUS.forEach { sku ->
                                    inv.getSkuDetails(sku)?.price?.takeIf { it.isNotBlank() }?.let {
                                        updated[sku] = it
                                    }
                                    inv.getPurchase(sku)?.let { purchase ->
                                        helper.consumeAsync(purchase) { _, _ -> }
                                    }
                                }
                                if (updated.isNotEmpty()) {
                                    _livePrices.value = updated
                                }
                            }
                            if (cont.isActive) cont.resume(Unit)
                        }
                    }
                }
            }
        }
    }

    override suspend fun purchaseCoffee(productId: String): CoffeePurchaseOutcome =
        withContext(Dispatchers.Main) {
            billingMutex.withLock {
                if (!isNetworkConnected()) {
                    return@withContext CoffeePurchaseOutcome.Error(
                        "اتصال اینترنت برقرار نیست. اینترنت همراه یا وای‌فای را بررسی کرده و دوباره تلاش کنید."
                    )
                }
                if (!isMyketInstalled()) {
                    return@withContext CoffeePurchaseOutcome.Error(
                        "برنامه مایکت روی دستگاه شما نصب نیست. لطفاً ابتدا مایکت را نصب کنید."
                    )
                }
                if (iabHelper == null || !isSetup) {
                    val ok = suspendCancellableCoroutine { cont ->
                        setupBilling { success -> if (cont.isActive) cont.resume(success) }
                    }
                    if (!ok) {
                        return@withContext CoffeePurchaseOutcome.Error(
                            "اتصال به سرویس پرداخت مایکت برقرار نشد. وضعیت اینترنت و برنامه مایکت را بررسی کنید."
                        )
                    }
                }
                val activeHelper = iabHelper
                    ?: return@withContext CoffeePurchaseOutcome.Error("سرویس پرداخت مایکت در دسترس نیست.")
                val targetActivity = activityRef?.get()?.takeIf { !it.isFinishing && !it.isDestroyed }
                    ?: return@withContext CoffeePurchaseOutcome.Error("امکان باز کردن صفحه پرداخت در این لحظه وجود ندارد.")

                suspendCancellableCoroutine<CoffeePurchaseOutcome> { cont ->
                    val payload = generateSecurePayload(productId)
                    runCatching {
                        activeHelper.launchPurchaseFlow(
                            targetActivity,
                            productId,
                            { result: IabResult?, purchase: Purchase? ->
                                if (result != null && result.isSuccess && purchase != null) {
                                    activeHelper.consumeAsync(purchase) { _, _ ->
                                        if (cont.isActive) {
                                            cont.resume(CoffeePurchaseOutcome.Success(purchase.sku))
                                        }
                                    }
                                } else if (result?.response == 7 ||
                                    result?.message?.contains("Already Owned", ignoreCase = true) == true
                                ) {
                                    // Consume lingering purchase so user gets supporter badge and can tip again.
                                    activeHelper.queryInventoryAsync(true, listOf(productId)) { _, inv ->
                                        val existing = inv?.getPurchase(productId)
                                        if (existing != null) {
                                            activeHelper.consumeAsync(existing) { _, _ ->
                                                if (cont.isActive) {
                                                    cont.resume(CoffeePurchaseOutcome.Success(productId))
                                                }
                                            }
                                        } else if (cont.isActive) {
                                            cont.resume(CoffeePurchaseOutcome.Success(productId))
                                        }
                                    }
                                } else {
                                    val raw = result?.message.orEmpty()
                                    val canceled = result?.response == 1 ||
                                        result?.response == -1005 ||
                                        raw.contains("cancel", ignoreCase = true) ||
                                        raw.contains("لغو", ignoreCase = true) ||
                                        raw.contains("انصراف", ignoreCase = true)
                                    if (cont.isActive) {
                                        if (canceled) {
                                            cont.resume(CoffeePurchaseOutcome.Canceled)
                                        } else {
                                            cont.resume(CoffeePurchaseOutcome.Error(toPersianError(result)))
                                        }
                                    }
                                }
                            },
                            payload
                        )
                    }.onFailure { err ->
                        if (cont.isActive) {
                            cont.resume(CoffeePurchaseOutcome.Error(toPersianError(err)))
                        }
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
        if (!isMyketInstalled()) {
            openWeb("https://myket.ir/app/$pkg")
            return
        }
        if (!launchUri("myket://check-update?id=$pkg") &&
            !launchUri("myket://details?id=$pkg")
        ) {
            openWeb("https://myket.ir/app/$pkg")
        }
    }

    override fun openStoreComment() {
        val pkg = context.packageName
        if (!launchUri("myket://comment?id=$pkg")) {
            openWeb("https://myket.ir/app/$pkg")
        }
    }

    override fun openDeveloperOtherApps() {
        if (!launchUri("myket://developer/$DEVELOPER_ANCHOR_PACKAGE")) {
            openWeb("https://myket.ir/developer/$DEVELOPER_ANCHOR_PACKAGE")
        }
    }

    private fun launchUri(uri: String): Boolean =
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).apply {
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

    private fun isMyketInstalled(): Boolean =
        runCatching {
            context.packageManager.getPackageInfo(MYKET_PACKAGE, 0)
            true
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
        return "arz_mk_${productId}_${System.currentTimeMillis()}_$hex"
    }

    private fun toPersianError(result: IabResult?): String {
        if (!isNetworkConnected()) {
            return "اتصال اینترنت برقرار نیست. لطفاً اتصال شبکه خود را بررسی کرده و دوباره تلاش کنید."
        }
        val code = result?.response ?: 0
        val raw = result?.message.orEmpty()
        return when {
            code == 2 || raw.contains("Service Unavailable", ignoreCase = true) ->
                "سرویس شبکه یا پرداخت در دسترس نیست. لطفاً اتصال اینترنت و تنظیمات شبکه را بررسی کنید."
            code == -1006 || raw.contains("IabAsyncInProgressException", ignoreCase = true) ->
                "یک درخواست پرداخت دیگر در حال اجراست. لحظه‌ای صبر کنید و دوباره امتحان نمایید."
            code == 401 || raw.contains("UnAuthorized", ignoreCase = true) ->
                "لطفاً ابتدا وارد حساب کاربری خود در برنامه مایکت شوید."
            code == 500 || raw.contains("InternalError", ignoreCase = true) ->
                "سرور مایکت موقتاً با مشکل مواجه است. دقایقی بعد دوباره تلاش کنید."
            code == 4 || raw.contains("SkuIdNotFound", ignoreCase = true) ||
                raw.contains("Item Unavailable", ignoreCase = true) ->
                "این گزینه حمایتی هنوز در مایکت فعال نشده است."
            code == 3 || code == -1001 || raw.contains("Billing Unavailable", ignoreCase = true) ->
                "اتصال به سرویس پرداخت مایکت برقرار نشد. وضعیت اینترنت و به‌روز بودن مایکت را بررسی کنید."
            code == 5 -> "خطای پیکربندی شناسه محصول در مایکت."
            code == -1003 -> "تایید امضای امنیتی پرداخت ناموفق بود."
            raw.contains("network", ignoreCase = true) ||
                raw.contains("connect", ignoreCase = true) ||
                raw.contains("timeout", ignoreCase = true) ->
                "خطا در برقراری ارتباط با شبکه. لطفاً اتصال اینترنت و تنظیمات شبکه خود را بررسی کنید."
            raw.isNotBlank() -> raw
            else -> "خطا در برقراری ارتباط با مایکت."
        }
    }

    private fun toPersianError(throwable: Throwable?): String {
        if (!isNetworkConnected()) {
            return "اتصال اینترنت برقرار نیست. لطفاً اتصال شبکه خود را بررسی کرده و دوباره تلاش کنید."
        }
        val raw = throwable?.message.orEmpty()
        return if (raw.contains("network", ignoreCase = true) ||
            raw.contains("connect", ignoreCase = true) ||
            raw.contains("timeout", ignoreCase = true)
        ) {
            "خطا در برقراری ارتباط با شبکه. لطفاً اتصال اینترنت و تنظیمات شبکه خود را بررسی کنید."
        } else {
            raw.ifBlank { "خطا در شروع پرداخت مایکت." }
        }
    }

    private companion object {
        const val MYKET_PACKAGE = "ir.mservices.market"
        const val DEVELOPER_ANCHOR_PACKAGE = "ir.hita.rata"
    }
}
