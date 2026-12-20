package com.arzhiva.presentation.common

import androidx.compose.runtime.Composable
import com.arzhiva.domain.model.AppLanguage
import java.util.Locale as JavaLocale

/**
 * Resolves the effective JVM [JavaLocale] for an [AppLanguage] choice.
 */
fun resolveJavaLocale(language: AppLanguage, systemDefault: JavaLocale): JavaLocale =
    when (language) {
        AppLanguage.SYSTEM -> systemDefault
        AppLanguage.ENGLISH -> JavaLocale.forLanguageTag("en")
        AppLanguage.PERSIAN -> JavaLocale.forLanguageTag("fa")
        AppLanguage.RUSSIAN -> JavaLocale.forLanguageTag("ru")
        AppLanguage.PORTUGUESE_BR -> JavaLocale.forLanguageTag("pt-BR")
        AppLanguage.CHINESE_SIMPLIFIED -> JavaLocale.forLanguageTag("zh-CN")
        AppLanguage.SPANISH -> JavaLocale.forLanguageTag("es")
        AppLanguage.INDONESIAN -> JavaLocale.forLanguageTag("id")
        AppLanguage.ITALIAN -> JavaLocale.forLanguageTag("it")
    }

fun isRtlLanguage(locale: JavaLocale): Boolean =
    locale.language.lowercase() in setOf("fa", "ar", "he", "iw", "ur", "ps")

/**
 * Applies the selected [AppLanguage] live across Compose Multiplatform resources, JVM default
 * locale, and `LocalLayoutDirection` (true RTL mirroring for Persian/Arabic), passing `isPersian`
 * to [content] so typography switches to Vazirmatn with `letterSpacing = 0.sp`.
 */
@Composable
expect fun ProvideAppLocale(
    language: AppLanguage,
    content: @Composable (isPersian: Boolean) -> Unit
)
