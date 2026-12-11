package com.drdisagree.teledrive.presentation.platform.qr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.wifi.WifiManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import com.drdisagree.teledrive.presentation.components.qr.QrDecoder

@Composable
actual fun LanDiscoveryLockEffect(active: Boolean) {
    if (!active) return
    val context = LocalContext.current.applicationContext
    DisposableEffect(context) {
        val lock = runCatching {
            val wifi = context.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            wifi?.createMulticastLock("arzhiva-pair")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }.getOrNull()
        onDispose {
            runCatching {
                if (lock?.isHeld == true) lock.release()
            }
        }
    }
}

actual fun decodeQrFromImagePath(path: String): String? = runCatching {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, opts)
    var sample = 1
    while (opts.outWidth / sample > 1600 || opts.outHeight / sample > 1600) {
        sample *= 2
    }
    val decodeOpts = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val bitmap = BitmapFactory.decodeFile(path, decodeOpts) ?: return@runCatching null
    try {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        QrDecoder.decodeFromArgb(pixels, w, h)
    } finally {
        bitmap.recycle()
    }
}.getOrNull()
