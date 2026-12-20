package com.arzhiva.presentation.theme

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import com.arzhiva.domain.model.AppLanguage
import com.arzhiva.presentation.common.isRtlLanguage
import com.arzhiva.presentation.common.resolveJavaLocale
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PersianTypographyAndLocaleTest {

    @Test
    fun `all 15 persian typography styles enforce zero letter spacing and generous line height`() {
        val t = buildPersianTypography(FontFamily.Default)
        val styles = listOf(
            t.displayLarge,
            t.displayMedium,
            t.displaySmall,
            t.headlineLarge,
            t.headlineMedium,
            t.headlineSmall,
            t.titleLarge,
            t.titleMedium,
            t.titleSmall,
            t.bodyLarge,
            t.bodyMedium,
            t.bodySmall,
            t.labelLarge,
            t.labelMedium,
            t.labelSmall
        )
        assertEquals(15, styles.size)
        styles.forEach { style ->
            assertEquals("Persian letterSpacing must be 0.sp to avoid breaking cursive joining", 0.sp, style.letterSpacing)
            assertTrue("Line height must exceed font size for Persian ascenders/descenders", style.lineHeight.value > style.fontSize.value)
        }
        assertEquals("tnum", t.displayLarge.fontFeatureSettings)
        assertEquals("tnum", t.labelMedium.fontFeatureSettings)
    }

    @Test
    fun `locale resolver maps persian to rtl and english to ltr`() {
        val fa = resolveJavaLocale(AppLanguage.PERSIAN, Locale.US)
        assertEquals("fa", fa.language)
        assertTrue(isRtlLanguage(fa))

        val en = resolveJavaLocale(AppLanguage.ENGLISH, Locale.forLanguageTag("fa-IR"))
        assertEquals("en", en.language)
        assertFalse(isRtlLanguage(en))
    }
}
