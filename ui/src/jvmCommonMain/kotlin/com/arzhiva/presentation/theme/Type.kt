package com.arzhiva.presentation.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.arzhiva.resources.Res
import com.arzhiva.resources.vazirmatn_bold
import com.arzhiva.resources.vazirmatn_medium
import com.arzhiva.resources.vazirmatn_regular
import com.arzhiva.resources.vazirmatn_semibold
import org.jetbrains.compose.resources.Font

private fun TextStyle.tuned(
    weight: FontWeight? = null,
    trackingEm: TextUnit? = null,
    tabular: Boolean = false
): TextStyle = copy(
    fontWeight = weight ?: fontWeight,
    letterSpacing = trackingEm ?: letterSpacing,
    fontFeatureSettings = if (tabular) "tnum" else fontFeatureSettings
)

private fun TextStyle.persianTuned(
    fontFamily: FontFamily,
    weight: FontWeight? = null,
    lineHeightSp: TextUnit,
    tabular: Boolean = false
): TextStyle = copy(
    fontFamily = fontFamily,
    fontWeight = weight ?: fontWeight,
    // Mandatory for Persian/Arabic cursive joining: letter-spacing must ALWAYS be 0.sp.
    letterSpacing = 0.sp,
    lineHeight = lineHeightSp,
    textDirection = TextDirection.ContentOrRtl,
    fontFeatureSettings = if (tabular) "tnum" else fontFeatureSettings
)

/**
 * Calibrated product-craft typography scale without M3 Expressive bloat.
 * Optical negative tracking on large display numbers and strict tabular figures (`tnum`) on telemetry.
 */
val ArzhivaTypography: Typography = Typography().let { base ->
    base.copy(
        displayLarge = base.displayLarge.tuned(
            weight = FontWeight.Bold,
            trackingEm = (-0.025).em,
            tabular = true
        ),
        displayMedium = base.displayMedium.tuned(
            weight = FontWeight.Bold,
            trackingEm = (-0.02).em,
            tabular = true
        ),
        displaySmall = base.displaySmall.tuned(
            weight = FontWeight.SemiBold,
            trackingEm = (-0.015).em,
            tabular = true
        ),
        headlineLarge = base.headlineLarge.tuned(
            weight = FontWeight.SemiBold,
            trackingEm = (-0.015).em,
            tabular = true
        ),
        headlineMedium = base.headlineMedium.tuned(
            weight = FontWeight.SemiBold,
            trackingEm = (-0.01).em,
            tabular = true
        ),
        headlineSmall = base.headlineSmall.tuned(
            weight = FontWeight.SemiBold,
            trackingEm = (-0.01).em,
            tabular = true
        ),
        titleLarge = base.titleLarge.tuned(
            weight = FontWeight.SemiBold,
            trackingEm = (-0.005).em,
            tabular = true
        ),
        titleMedium = base.titleMedium.tuned(weight = FontWeight.SemiBold),
        titleSmall = base.titleSmall.tuned(weight = FontWeight.Medium),
        bodyLarge = base.bodyLarge.tuned(),
        bodyMedium = base.bodyMedium.tuned(),
        bodySmall = base.bodySmall.tuned(),
        labelLarge = base.labelLarge.tuned(
            weight = FontWeight.SemiBold,
            trackingEm = 0.01.em,
            tabular = true
        ),
        labelMedium = base.labelMedium.tuned(
            weight = FontWeight.Medium,
            trackingEm = 0.015.em,
            tabular = true
        ),
        labelSmall = base.labelSmall.tuned(
            weight = FontWeight.Medium,
            trackingEm = 0.02.em,
            tabular = true
        )
    )
}

/**
 * Pure builder for Persian typography using [fontFamily], zero letter-spacing across all 15
 * Material3 text styles, generous Persian line heights for tall ascenders/descenders, and `tnum`
 * tabular numerals on numeric/label styles.
 */
fun buildPersianTypography(fontFamily: FontFamily): Typography = Typography().let { base ->
    base.copy(
        displayLarge = base.displayLarge.persianTuned(fontFamily, FontWeight.Bold, 68.sp, tabular = true),
        displayMedium = base.displayMedium.persianTuned(fontFamily, FontWeight.Bold, 56.sp, tabular = true),
        displaySmall = base.displaySmall.persianTuned(fontFamily, FontWeight.SemiBold, 48.sp, tabular = true),
        headlineLarge = base.headlineLarge.persianTuned(fontFamily, FontWeight.SemiBold, 44.sp, tabular = true),
        headlineMedium = base.headlineMedium.persianTuned(fontFamily, FontWeight.SemiBold, 38.sp, tabular = true),
        headlineSmall = base.headlineSmall.persianTuned(fontFamily, FontWeight.SemiBold, 34.sp, tabular = true),
        titleLarge = base.titleLarge.persianTuned(fontFamily, FontWeight.SemiBold, 30.sp, tabular = true),
        titleMedium = base.titleMedium.persianTuned(fontFamily, FontWeight.SemiBold, 26.sp),
        titleSmall = base.titleSmall.persianTuned(fontFamily, FontWeight.Medium, 22.sp),
        bodyLarge = base.bodyLarge.persianTuned(fontFamily, lineHeightSp = 26.sp),
        bodyMedium = base.bodyMedium.persianTuned(fontFamily, lineHeightSp = 24.sp),
        bodySmall = base.bodySmall.persianTuned(fontFamily, lineHeightSp = 20.sp),
        labelLarge = base.labelLarge.persianTuned(fontFamily, FontWeight.SemiBold, 22.sp, tabular = true),
        labelMedium = base.labelMedium.persianTuned(fontFamily, FontWeight.Medium, 18.sp, tabular = true),
        labelSmall = base.labelSmall.persianTuned(fontFamily, FontWeight.Medium, 16.sp, tabular = true)
    )
}

@Composable
fun rememberVazirmatnFontFamily(): FontFamily {
    val regular = Font(Res.font.vazirmatn_regular, FontWeight.Normal)
    val medium = Font(Res.font.vazirmatn_medium, FontWeight.Medium)
    val semiBold = Font(Res.font.vazirmatn_semibold, FontWeight.SemiBold)
    val bold = Font(Res.font.vazirmatn_bold, FontWeight.Bold)
    return remember(regular, medium, semiBold, bold) {
        FontFamily(regular, medium, semiBold, bold)
    }
}

@Composable
fun rememberArzhivaTypography(isPersian: Boolean): Typography {
    if (!isPersian) return ArzhivaTypography
    val vazirmatn = rememberVazirmatnFontFamily()
    return remember(vazirmatn) { buildPersianTypography(vazirmatn) }
}
