package com.drdisagree.teledrive.core.localsend

/**
 * Platform multicast lock abstraction (Android acquires `WifiManager.MulticastLock` while
 * LocalSend discovery or server is active; Desktop is a no-op).
 */
interface MulticastLockController {
    fun acquire()
    fun release()

    object Noop : MulticastLockController {
        override fun acquire() = Unit
        override fun release() = Unit
    }
}
