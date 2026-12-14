package com.drdisagree.teledrive.desktop.media.player

import com.drdisagree.teledrive.core.common.SafeLog
import com.sun.jna.NativeLibrary
import com.sun.jna.Platform
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import uk.co.caprica.vlcj.binding.support.runtime.RuntimeUtil
import uk.co.caprica.vlcj.factory.MediaPlayerFactory
import uk.co.caprica.vlcj.factory.discovery.NativeDiscovery

/**
 * Prefers the bundled libVLC (Windows, macOS, Linux AppImage), then the distro or system VLC;
 * without either, previews keep the external player.
 */
object VlcPlayback {

    val factory: MediaPlayerFactory? by lazy {
        runCatching { createFactory() }
            .onFailure { SafeLog.w(TAG, "Inline playback unavailable: ${it.message}") }
            .getOrNull()
    }

    val available: Boolean get() = factory != null

    /** Serializes libVLC stop/release calls off the AWT/Compose EDT so closing a video cannot freeze UI. */
    internal val releaseExecutor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "arzhiva-vlc-release").apply { isDaemon = true }
    }

    private fun createFactory(): MediaPlayerFactory {
        val bundle = bundled()
        val args = libVlcArgs()
        return if (bundle != null) {
            bundle.plugins?.let { setPluginPath(it) }
            NativeLibrary.addSearchPath(
                RuntimeUtil.getLibVlcLibraryName(),
                bundle.libraries.absolutePath
            )
            NativeLibrary.addSearchPath(
                RuntimeUtil.getLibVlcCoreLibraryName(),
                bundle.libraries.absolutePath
            )
            MediaPlayerFactory(null as NativeDiscovery?, args)
        } else {
            MediaPlayerFactory(NativeDiscovery(), args)
        }
    }

    private fun bundled(): VlcBundle? {
        appImageBundle()?.let { return it }
        val root = System.getProperty("compose.application.resources.dir")
            ?.let { File(it, "vlc") }
            ?: return null
        if (File(root, "libvlc.dll").exists()) return VlcBundle(root, null)

        val libraries = File(root, "lib")
        if (!File(libraries, "libvlc.dylib").exists()) return null
        return VlcBundle(libraries, File(root, "plugins").takeIf { it.isDirectory })
    }

    private fun appImageBundle(): VlcBundle? {
        val libraries = System.getenv("APPDIR")?.let { File(it, "usr/lib") } ?: return null
        if (!File(libraries, "libvlc.so.5").exists()) return null
        return VlcBundle(libraries, File(libraries, "vlc/plugins").takeIf { it.isDirectory })
    }

    private fun setPluginPath(plugins: File) {
        runCatching { PosixLibC.INSTANCE.setenv(PLUGIN_ENV_NAME, plugins.absolutePath, 1) }
            .onFailure { SafeLog.w(TAG, "Could not point libVLC at the bundled plugins") }
    }

    private fun libVlcArgs(): List<String> = buildList {
        add("--no-video-title-show")
        add("--quiet")
        // Software decode into RV32 CallbackVideoSurface avoids Linux VAAPI/VDPAU hybrid-GPU probe stalls.
        if (Platform.isLinux()) add("--avcodec-hw=none")
    }

    private const val PLUGIN_ENV_NAME = "VLC_PLUGIN_PATH"
    private const val TAG = "VlcPlayback"
}
