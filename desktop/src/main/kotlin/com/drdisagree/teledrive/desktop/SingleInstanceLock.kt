package com.drdisagree.teledrive.desktop

import java.io.File
import java.nio.channels.FileChannel
import java.nio.channels.FileLock
import java.nio.channels.OverlappingFileLockException
import java.nio.file.StandardOpenOption

/**
 * Two instances sharing the database and TDLib session deadlock; retains both the [FileChannel]
 * and [FileLock] for the lifetime of the process so GC never closes `app.lock` prematurely.
 */
class SingleInstanceLock(private val directory: File) {

    @Volatile
    private var channel: FileChannel? = null

    @Volatile
    private var lock: FileLock? = null

    fun acquire(): Boolean {
        var opened: FileChannel? = null
        return try {
            directory.mkdirs()
            opened = FileChannel.open(
                File(directory, LOCK_FILE).toPath(),
                StandardOpenOption.CREATE,
                StandardOpenOption.WRITE
            )
            val acquired = opened.tryLock()
            if (acquired == null) {
                opened.close()
                false
            } else {
                channel = opened
                lock = acquired
                true
            }
        } catch (_: OverlappingFileLockException) {
            runCatching { opened?.close() }
            false
        } catch (_: Throwable) {
            runCatching { opened?.close() }
            true
        }
    }

    fun release() {
        runCatching { lock?.release() }
        runCatching { channel?.close() }
        lock = null
        channel = null
    }

    private companion object {
        const val LOCK_FILE = "app.lock"
    }
}
