package com.arzhiva.store

import android.app.Activity
import android.content.Context
import com.arzhiva.presentation.platform.system.CoffeePurchaseOutcome
import com.arzhiva.presentation.platform.system.StoreSupportActions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Direct / GitHub APK flavor uses the existing USDT BEP20 support dialog and direct updater.
 */
class FlavorStoreSupportActions(
    @Suppress("UNUSED_PARAMETER") context: Context
) : StoreSupportActions {

    override val supportsStoreIabTipJar: Boolean = false
    override val storeNameFa: String = ""
    override val storeNameEn: String = ""
    override val livePrices: StateFlow<Map<String, String>> = MutableStateFlow(emptyMap())

    fun attachActivity(@Suppress("UNUSED_PARAMETER") activity: Activity?) = Unit
    fun release() = Unit

    override suspend fun purchaseCoffee(productId: String): CoffeePurchaseOutcome =
        CoffeePurchaseOutcome.Canceled

    override fun checkStoreUpdate() = Unit
    override fun openStoreComment() = Unit
    override fun openDeveloperOtherApps() = Unit
}
