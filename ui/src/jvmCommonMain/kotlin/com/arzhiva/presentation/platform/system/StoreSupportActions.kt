package com.arzhiva.presentation.platform.system

import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class CoffeeTier(
    val productId: String,
    val titleFa: String,
    val titleEn: String,
    val subtitleFa: String,
    val subtitleEn: String,
    val fallbackPriceFa: String,
    val fallbackPriceEn: String
) {
    companion object {
        const val SKU_SMALL = "coffee_small"
        const val SKU_MEDIUM = "coffee_medium"
        const val SKU_LARGE = "coffee_large"

        val DEFAULT_TIERS: List<CoffeeTier> = listOf(
            CoffeeTier(
                productId = SKU_SMALL,
                titleFa = "یک فنجان قهوه ☕",
                titleEn = "One Coffee ☕",
                subtitleFa = "یه انرژی کوچک برای ادامه توسعه رایگان",
                subtitleEn = "A small boost for free development",
                fallbackPriceFa = "150,000 تومان",
                fallbackPriceEn = "150,000 Toman"
            ),
            CoffeeTier(
                productId = SKU_MEDIUM,
                titleFa = "دو فنجان قهوه ☕☕",
                titleEn = "Two Coffees ☕☕",
                subtitleFa = "حمایت دلگرم‌کننده از به‌روزرسانی‌های بعدی",
                subtitleEn = "Warm support for upcoming updates",
                fallbackPriceFa = "300,000 تومان",
                fallbackPriceEn = "300,000 Toman"
            ),
            CoffeeTier(
                productId = SKU_LARGE,
                titleFa = "حامی ویژه آرژیوا ✨",
                titleEn = "ARZHIVA Champion ✨",
                subtitleFa = "همراهی ویژه در نگهداری و سرور تست",
                subtitleEn = "Extra support for maintenance & testing",
                fallbackPriceFa = "999,000 تومان",
                fallbackPriceEn = "999,000 Toman"
            )
        )

        val DEFAULT_SKUS: List<String> = DEFAULT_TIERS.map { it.productId }
    }
}

sealed interface CoffeePurchaseOutcome {
    data class Success(val productId: String) : CoffeePurchaseOutcome
    data object Canceled : CoffeePurchaseOutcome
    data class Error(val message: String) : CoffeePurchaseOutcome
}

/**
 * Store-specific native integration (Cafe Bazaar Poolakey / Myket Billing Client) for:
 * - Optional consumable "Buy me a coffee" supporter tip jar
 * - Store update check, rating/comment, and developer's other apps page
 */
interface StoreSupportActions {
    val supportsStoreIabTipJar: Boolean
    val storeNameFa: String
    val storeNameEn: String
    val livePrices: StateFlow<Map<String, String>>

    suspend fun purchaseCoffee(productId: String): CoffeePurchaseOutcome
    fun checkStoreUpdate()
    fun openStoreComment()
    fun openDeveloperOtherApps()
}

object NoopStoreSupportActions : StoreSupportActions {
    override val supportsStoreIabTipJar: Boolean = false
    override val storeNameFa: String = ""
    override val storeNameEn: String = ""
    override val livePrices: StateFlow<Map<String, String>> = MutableStateFlow(emptyMap())

    override suspend fun purchaseCoffee(productId: String): CoffeePurchaseOutcome =
        CoffeePurchaseOutcome.Canceled

    override fun checkStoreUpdate() = Unit
    override fun openStoreComment() = Unit
    override fun openDeveloperOtherApps() = Unit
}

val LocalStoreSupportActions = staticCompositionLocalOf<StoreSupportActions> {
    NoopStoreSupportActions
}
