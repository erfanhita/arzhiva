package com.arzhiva.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.designsystem.ArzhivaDarkPalette
import com.arzhiva.presentation.designsystem.ArzhivaLightPalette

@Composable
fun ArzhivaTheme(
    darkTheme: Boolean = systemDarkTheme(),
    dynamicColor: Boolean = false,
    isPersian: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = platformColorScheme(darkTheme, dynamicColor)
        ?: if (darkTheme) ArzhivaDarkColorScheme else ArzhivaLightColorScheme
    val arzhivaPalette = if (darkTheme) ArzhivaDarkPalette else ArzhivaLightPalette
    val typography = rememberArzhivaTypography(isPersian = isPersian)

    PlatformThemeSideEffects(darkTheme)

    CompositionLocalProvider(
        LocalArzhivaPalette provides arzhivaPalette
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = ArzhivaShapes,
            content = content
        )
    }
}
