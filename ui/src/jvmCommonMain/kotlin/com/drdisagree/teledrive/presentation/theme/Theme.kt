package com.drdisagree.teledrive.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.drdisagree.teledrive.presentation.designsystem.LocalArzhivaPalette
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaDarkPalette
import com.drdisagree.teledrive.presentation.designsystem.ArzhivaLightPalette

@Composable
fun ArzhivaTheme(
    darkTheme: Boolean = systemDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = platformColorScheme(darkTheme, dynamicColor)
        ?: if (darkTheme) ArzhivaDarkColorScheme else ArzhivaLightColorScheme
    val arzhivaPalette = if (darkTheme) ArzhivaDarkPalette else ArzhivaLightPalette

    PlatformThemeSideEffects(darkTheme)

    CompositionLocalProvider(
        LocalArzhivaPalette provides arzhivaPalette
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ArzhivaTypography,
            shapes = ArzhivaShapes,
            content = content
        )
    }
}
