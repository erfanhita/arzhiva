package com.arzhiva.presentation.common

import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList as AndroidLocaleList
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLocaleList
import androidx.compose.ui.text.intl.Locale as ComposeLocale
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.arzhiva.domain.model.AppLanguage
import java.util.Locale as JavaLocale

/** Captured once per process before in-app overrides mutate JVM / Android default locales. */
private val initialSystemLocale: JavaLocale by lazy { JavaLocale.getDefault() }

@Composable
actual fun ProvideAppLocale(
    language: AppLanguage,
    content: @Composable (isPersian: Boolean) -> Unit
) {
    val baseConfig = LocalConfiguration.current
    val baseContext = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val resolvedLocale = remember(language) {
        resolveJavaLocale(language, initialSystemLocale)
    }
    val languageTag = remember(resolvedLocale) { resolvedLocale.toLanguageTag() }
    val isRtl = remember(resolvedLocale) { isRtlLanguage(resolvedLocale) }
    val isPersian = resolvedLocale.language.equals("fa", ignoreCase = true)

    // Synchronously set BOTH java.util.Locale and android.os.LocaleList BEFORE children call stringResource().
    // Compose Multiplatform's DefaultComposeEnvironment reads AndroidLocaleDelegateAPI24 -> android.os.LocaleList.getDefault().
    remember(languageTag) {
        syncAndroidDefaultLocale(resolvedLocale, languageTag)
        true
    }
    SideEffect {
        syncAndroidDefaultLocale(resolvedLocale, languageTag)
    }
    DisposableEffect(lifecycleOwner, resolvedLocale, languageTag) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START || event == Lifecycle.Event.ON_RESUME) {
                syncAndroidDefaultLocale(resolvedLocale, languageTag)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val localizedConfig = remember(baseConfig, languageTag) {
        Configuration(baseConfig).apply {
            setLocale(resolvedLocale)
            setLocales(AndroidLocaleList(resolvedLocale))
            setLayoutDirection(resolvedLocale)
        }
    }
    val localizedContext = remember(baseContext, localizedConfig) {
        val rawBase = if (baseContext is LocalizedContextWrapper) baseContext.baseContext else baseContext
        val resContext = rawBase.createConfigurationContext(localizedConfig)
        LocalizedContextWrapper(
            base = rawBase,
            localizedResources = resContext.resources,
            localizedAssets = resContext.assets
        )
    }
    val localeList = remember(languageTag) {
        LocaleList(ComposeLocale(languageTag))
    }
    val layoutDirection = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalConfiguration provides localizedConfig,
        LocalContext provides localizedContext,
        LocalLayoutDirection provides layoutDirection,
        (LocalLocaleList as ProvidableCompositionLocal<LocaleList>) provides localeList
    ) {
        key(languageTag) {
            content(isPersian)
        }
    }
}

private class LocalizedContextWrapper(
    base: Context,
    private val localizedResources: Resources,
    private val localizedAssets: AssetManager
) : ContextWrapper(base) {
    override fun getResources(): Resources = localizedResources
    override fun getAssets(): AssetManager = localizedAssets
}

private fun syncAndroidDefaultLocale(locale: JavaLocale, languageTag: String) {
    if (JavaLocale.getDefault().toLanguageTag() != languageTag) {
        JavaLocale.setDefault(locale)
    }
    val currentPrimary = AndroidLocaleList.getDefault().takeIf { !it.isEmpty }?.get(0)
    if (currentPrimary?.toLanguageTag() != languageTag) {
        AndroidLocaleList.setDefault(AndroidLocaleList(locale))
    }
}
