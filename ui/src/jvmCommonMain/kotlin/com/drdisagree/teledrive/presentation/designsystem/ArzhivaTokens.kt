package com.drdisagree.teledrive.presentation.designsystem

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

/**
 * Arzhiva Glass Atelier Design Tokens:
 * Evolved Obsidian Prism (Dark) & Mineral Alabaster (Light) paired with optical Liquid Glass chrome.
 */
@Immutable
data class ArzhivaPalette(
    val bgCanvas: Color,
    val bgSubtle: Color,
    val surfacePrimary: Color,
    val surfaceElevated: Color,
    val surfaceOverlay: Color,
    val glassFillTop: Color,
    val glassFillBottom: Color,
    val glassChromeTop: Color,
    val glassChromeBottom: Color,
    val glassSpecularRim: Color,
    val glassBorderBottom: Color,
    val glassScrim: Color,
    val ambientAuraPrimary: Color,
    val ambientAuraSecondary: Color,
    val borderHairline: Color,
    val borderStrong: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkTertiary: Color,
    val accentPrimary: Color,
    val accentPressed: Color,
    val onAccentPrimary: Color,
    val accentSubtle: Color,
    val accentGlow: Color,
    val vaultAmber: Color,
    val vaultAmberSubtle: Color,
    val telemetryCobalt: Color,
    val telemetryCobaltSubtle: Color,
    val statusSuccess: Color,
    val statusSuccessSubtle: Color,
    val statusDanger: Color,
    val statusDangerSubtle: Color,
    val isDark: Boolean
)

val ArzhivaDarkPalette = ArzhivaPalette(
    bgCanvas = Color(0xFF080B10),
    bgSubtle = Color(0xFF0C1118),
    surfacePrimary = Color(0xFF101620),
    surfaceElevated = Color(0xFF161E2B),
    surfaceOverlay = Color(0xFF1D2736),
    glassFillTop = Color(0xCC182230),
    glassFillBottom = Color(0xB30E141D),
    glassChromeTop = Color(0xEC141C28),
    glassChromeBottom = Color(0xE00C1119),
    glassSpecularRim = Color(0x36FFFFFF),
    glassBorderBottom = Color(0x14FFFFFF),
    glassScrim = Color(0x9904070C),
    ambientAuraPrimary = Color(0x222DD4BF),
    ambientAuraSecondary = Color(0x1A2563EB),
    borderHairline = Color(0xFF222D3C),
    borderStrong = Color(0xFF334358),
    inkPrimary = Color(0xFFF1F5F9),
    inkSecondary = Color(0xFF9AA7B8),
    inkTertiary = Color(0xFF6B788B),
    accentPrimary = Color(0xFF2DD4BF),
    accentPressed = Color(0xFF14B8A6),
    onAccentPrimary = Color(0xFF032826),
    accentSubtle = Color(0x262DD4BF),
    accentGlow = Color(0x402DD4BF),
    vaultAmber = Color(0xFFFBBF24),
    vaultAmberSubtle = Color(0x26F59E0B),
    telemetryCobalt = Color(0xFF60A5FA),
    telemetryCobaltSubtle = Color(0x263B82F6),
    statusSuccess = Color(0xFF34D399),
    statusSuccessSubtle = Color(0x2410B981),
    statusDanger = Color(0xFFF87171),
    statusDangerSubtle = Color(0x2AEF4444),
    isDark = true
)

val ArzhivaLightPalette = ArzhivaPalette(
    bgCanvas = Color(0xFFF4F3EE),
    bgSubtle = Color(0xFFECEAE3),
    surfacePrimary = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFF7F6F2),
    surfaceOverlay = Color(0xFFECE9E1),
    glassFillTop = Color(0xE0FFFFFF),
    glassFillBottom = Color(0xC7F6F4EE),
    glassChromeTop = Color(0xF5FFFFFF),
    glassChromeBottom = Color(0xEAEDE9DF),
    glassSpecularRim = Color(0xF5FFFFFF),
    glassBorderBottom = Color(0x1F141920),
    glassScrim = Color(0x52111620),
    ambientAuraPrimary = Color(0x1E0D9488),
    ambientAuraSecondary = Color(0x142563EB),
    borderHairline = Color(0xFFDDD9CE),
    borderStrong = Color(0xFFC2BDB0),
    inkPrimary = Color(0xFF11161F),
    inkSecondary = Color(0xFF4F5A69),
    inkTertiary = Color(0xFF778394),
    accentPrimary = Color(0xFF0D9488),
    accentPressed = Color(0xFF0F766E),
    onAccentPrimary = Color(0xFFFFFFFF),
    accentSubtle = Color(0x1F0D9488),
    accentGlow = Color(0x330D9488),
    vaultAmber = Color(0xFFB45309),
    vaultAmberSubtle = Color(0x24D97706),
    telemetryCobalt = Color(0xFF2563EB),
    telemetryCobaltSubtle = Color(0x1F2563EB),
    statusSuccess = Color(0xFF059669),
    statusSuccessSubtle = Color(0x1F10B981),
    statusDanger = Color(0xFFDC2626),
    statusDangerSubtle = Color(0x1FE11D48),
    isDark = false
)

val LocalArzhivaPalette = staticCompositionLocalOf { ArzhivaDarkPalette }

enum class ArzhivaViewportClass {
    COMPACT,
    MEDIUM,
    EXPANDED
}

object ArzhivaSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp

    val SidebarWidth = 252.dp
    val InspectorWidth = 312.dp
    val FloatingDockHeight = 68.dp
    val TouchMin = 48.dp

    val RadiusChip = 10.dp
    val RadiusControl = 12.dp
    val RadiusCard = 16.dp
    val RadiusSheet = 24.dp
    val RadiusGlassPill = 28.dp

    val MaxDashboardWidth = 1180.dp
    val MaxContentWidth = 960.dp
    val MaxCompactFormWidth = 500.dp
}

object ArzhivaMotion {
    const val PRESS_SCALE = 0.97f
    const val HOVER_SCALE = 1.015f
    const val MICRO_MS = 140
    const val SHEET_MS = 240
    const val OVERLAY_BLUR_RADIUS = 14

    val FastOutEase = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val SheetEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

    fun <T> microTween() = tween<T>(durationMillis = MICRO_MS, easing = FastOutEase)

    fun <T> detentSpring() = spring<T>(
        dampingRatio = 0.88f,
        stiffness = Spring.StiffnessMedium
    )

    fun <T> sheetSpring() = spring<T>(
        dampingRatio = 0.86f,
        stiffness = 400f
    )

    fun slideOffsetTween() = tween<IntOffset>(durationMillis = SHEET_MS, easing = SheetEase)
}
