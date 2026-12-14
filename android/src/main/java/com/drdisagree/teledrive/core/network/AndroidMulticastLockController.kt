package com.drdisagree.teledrive.core.network

import android.content.Context
import android.net.wifi.WifiManager
import com.drdisagree.teledrive.core.localsend.MulticastLockController

class AndroidMulticastLockController(
    private val context: Context
) : MulticastLockController {

    private var lock: WifiManager.MulticastLock? = null

    @Synchronized
    override fun acquire() {
        runCatching {
            val existing = lock
            if (existing != null && existing.isHeld) return
            val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                ?: return
            lock = wifi.createMulticastLock("arzhiva-localsend").apply {
                setReferenceCounted(false)
                acquire()
            }
        }
    }

    @Synchronized
    override fun release() {
        runCatching {
            lock?.takeIf { it.isHeld }?.release()
            lock = null
        }
    }
}
