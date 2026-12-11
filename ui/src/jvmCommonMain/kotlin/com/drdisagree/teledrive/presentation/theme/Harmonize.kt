package com.drdisagree.teledrive.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Under dynamic color the primary follows the wallpaper, so the chart re-tints with the system. */
@Composable
fun Color.harmonizedWithPrimary(): Color {
    val primary = MaterialTheme.colorScheme.primary
    return remember(this, primary) {
        Color(harmonizeColor(toArgb(), primary.toArgb()))
    }
}

internal fun harmonizeColor(argb: Int, primaryArgb: Int): Int {
    val (srcH, srcS, srcV) = rgbToHsv(argb)
    val (dstH, _, _) = rgbToHsv(primaryArgb)
    var delta = dstH - srcH
    if (delta > 180f) delta -= 360f
    if (delta < -180f) delta += 360f
    val shiftedHue = (srcH + delta.coerceIn(-MAX_SHIFT_DEGREES, MAX_SHIFT_DEGREES) + 360f) % 360f
    val rgb = hsvToRgb(shiftedHue, srcS, srcV)
    return (argb and ALPHA_MASK) or (rgb and RGB_MASK)
}

private fun rgbToHsv(argb: Int): Triple<Float, Float, Float> {
    val r = ((argb ushr 16) and 0xFF) / 255f
    val g = ((argb ushr 8) and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    val cMax = max(r, max(g, b))
    val cMin = min(r, min(g, b))
    val delta = cMax - cMin
    val h = when {
        delta == 0f -> 0f
        cMax == r -> 60f * (((g - b) / delta) % 6f)
        cMax == g -> 60f * (((b - r) / delta) + 2f)
        else -> 60f * (((r - g) / delta) + 4f)
    }.let { if (it < 0f) it + 360f else it }
    val s = if (cMax == 0f) 0f else delta / cMax
    return Triple(h, s, cMax)
}

private fun hsvToRgb(h: Float, s: Float, v: Float): Int {
    val c = v * s
    val x = c * (1f - abs((h / 60f) % 2f - 1f))
    val m = v - c
    val (r1, g1, b1) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    val r = ((r1 + m) * 255f).roundToInt().coerceIn(0, 255)
    val g = ((g1 + m) * 255f).roundToInt().coerceIn(0, 255)
    val b = ((b1 + m) * 255f).roundToInt().coerceIn(0, 255)
    return (r shl 16) or (g shl 8) or b
}

private const val MAX_SHIFT_DEGREES = 15f
private const val ALPHA_MASK = 0xFF000000.toInt()
private const val RGB_MASK = 0x00FFFFFF
