package com.drdisagree.teledrive.presentation.platform.qr

import androidx.compose.runtime.Composable
import com.drdisagree.teledrive.presentation.components.qr.QrDecoder
import java.io.File
import javax.imageio.ImageIO

@Composable
actual fun LanDiscoveryLockEffect(active: Boolean) = Unit

actual fun decodeQrFromImagePath(path: String): String? = runCatching {
    val image = ImageIO.read(File(path)) ?: return@runCatching null
    val w = image.width
    val h = image.height
    val pixels = IntArray(w * h)
    image.getRGB(0, 0, w, h, pixels, 0, w)
    QrDecoder.decodeFromArgb(pixels, w, h)
}.getOrNull()
