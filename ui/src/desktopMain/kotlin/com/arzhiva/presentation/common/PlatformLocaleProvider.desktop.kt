package com.arzhiva.presentation.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLocaleList
import androidx.compose.ui.text.intl.Locale as ComposeLocale
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.LayoutDirection
import com.arzhiva.domain.model.AppLanguage
import java.util.Locale as JavaLocale

private val initialSystemLocale: JavaLocale by lazy { JavaLocale.getDefault() }

@Composable
actual fun ProvideAppLocale(
    language: AppLanguage,
    content: @Composable (isPersian: Boolean) -> Unit
) {
    val resolvedLocale = remember(language) {
        resolveJavaLocale(language, initialSystemLocale)
    }
    val languageTag = remember(resolvedLocale) { resolvedLocale.toLanguageTag() }
    val isRtl = remember(resolvedLocale) { isRtlLanguage(resolvedLocale) }
    val isPersian = resolvedLocale.language.equals("fa", ignoreCase = true)

    remember(languageTag) {
        if (JavaLocale.getDefault().toLanguageTag() != languageTag) {
            JavaLocale.setDefault(resolvedLocale)
        }
        true
    }
    SideEffect {
        if (JavaLocale.getDefault().toLanguageTag() != languageTag) {
            JavaLocale.setDefault(resolvedLocale)
        }
    }

    val localeList = remember(languageTag) {
        LocaleList(ComposeLocale(languageTag))
    }
    val layoutDirection = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalLayoutDirection provides layoutDirection,
        (LocalLocaleList as ProvidableCompositionLocal<LocaleList>) provides localeList
    ) {
        key(languageTag) {
            content(isPersian)
        }
    }
}
