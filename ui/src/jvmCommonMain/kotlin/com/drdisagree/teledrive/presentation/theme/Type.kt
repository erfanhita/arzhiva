package com.drdisagree.teledrive.presentation.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em

private fun TextStyle.tuned(
    weight: FontWeight? = null,
    trackingEm: TextUnit? = null,
    tabular: Boolean = false
): TextStyle = copy(
    fontWeight = weight ?: fontWeight,
    letterSpacing = trackingEm ?: letterSpacing,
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
