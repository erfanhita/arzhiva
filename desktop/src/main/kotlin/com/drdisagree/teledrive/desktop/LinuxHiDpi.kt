package com.drdisagree.teledrive.desktop

import java.awt.GraphicsEnvironment
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * OpenJDK on Linux X11/XWayland ignores `Xft.dpi` unless `sun.java2d.uiScale` is set before AWT
 * initializes. On a 3072×1728 / 4K display (`Xft.dpi: 192`), leaving it unset renders the UI at
 * half physical size (1.0x instead of 2.0x).
 */
object LinuxHiDpi {

    private val XFT_DPI_REGEX = Regex("""Xft\.dpi:\s*([0-9]+(?:\.[0-9]+)?)""")

    fun parseXrdbScale(xrdbOutput: String): Double? {
        val match = XFT_DPI_REGEX.find(xrdbOutput) ?: return null
        val dpi = match.groupValues[1].toDoubleOrNull() ?: return null
        if (dpi <= 0.0) return null
        return (dpi / 96.0).coerceIn(1.0, 3.0)
    }

    fun detectScale(): Double? {
        val envScale = (System.getenv("GDK_SCALE") ?: System.getenv("QT_SCALE_FACTOR"))
            ?.trim()
            ?.toDoubleOrNull()
            ?.takeIf { it in 1.0..3.0 }
        if (envScale != null) return envScale

        return runCatching {
            val process = ProcessBuilder("xrdb", "-query")
                .redirectErrorStream(true)
                .start()
            if (!process.waitFor(1500, TimeUnit.MILLISECONDS)) {
                process.destroyForcibly()
                return@runCatching null
            }
            val output = process.inputStream.bufferedReader().readText()
            parseXrdbScale(output)
        }.getOrNull()
    }

    fun formatScaleProperty(scale: Double): String {
        val roundedInt = kotlin.math.round(scale).toInt()
        return if (kotlin.math.abs(scale - roundedInt) < 0.05) {
            roundedInt.toString()
        } else {
            String.format(Locale.US, "%.2f", scale)
        }
    }

    fun configureAppIdentity(appClassName: String = "Arzhiva") {
        val os = System.getProperty("os.name").orEmpty().lowercase(Locale.ROOT)
        if (!os.contains("linux")) return
        runCatching {
            val toolkit = java.awt.Toolkit.getDefaultToolkit()
            val field = toolkit.javaClass.getDeclaredField("awtAppClassName")
            field.isAccessible = true
            field.set(toolkit, appClassName)
            println("I/LinuxHiDpi: Applied X11 awtAppClassName=$appClassName")
        }.onFailure { error ->
            println("W/LinuxHiDpi: Failed to apply X11 awtAppClassName: ${error.message}")
        }
    }

    fun configureIfUnset() {
        val os = System.getProperty("os.name").orEmpty().lowercase(Locale.ROOT)
        if (!os.contains("linux")) return
        if (System.getProperty("sun.java2d.uiScale").isNullOrBlank()) {
            val scale = detectScale()
            if (scale != null && scale > 1.05) {
                val formatted = formatScaleProperty(scale)
                System.setProperty("sun.java2d.uiScale.enabled", "true")
                System.setProperty("sun.java2d.uiScale", formatted)
                val activeTransformScale = runCatching {
                    GraphicsEnvironment.getLocalGraphicsEnvironment()
                        .defaultScreenDevice
                        .defaultConfiguration
                        .defaultTransform
                        .scaleX
                }.getOrNull()
                println("I/LinuxHiDpi: Applied sun.java2d.uiScale=$formatted (transformScale=$activeTransformScale)")
            }
        }
        configureAppIdentity()
    }
}
