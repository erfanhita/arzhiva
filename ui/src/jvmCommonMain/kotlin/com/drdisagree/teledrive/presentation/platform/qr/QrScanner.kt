package com.drdisagree.teledrive.presentation.platform.qr

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

interface QrScanner {
    val supportsCameraScan: Boolean
    fun scan(onResult: (QrScanResult) -> Unit)
}

sealed interface QrScanResult {
    data class Scanned(val value: String) : QrScanResult
    data object Canceled : QrScanResult
    data class Error(val message: String) : QrScanResult
}

val LocalQrScanner = staticCompositionLocalOf<QrScanner> {
    object : QrScanner {
        override val supportsCameraScan: Boolean = false
        override fun scan(onResult: (QrScanResult) -> Unit) {
            onResult(QrScanResult.Canceled)
        }
    }
}

@Composable
expect fun LanDiscoveryLockEffect(active: Boolean)
