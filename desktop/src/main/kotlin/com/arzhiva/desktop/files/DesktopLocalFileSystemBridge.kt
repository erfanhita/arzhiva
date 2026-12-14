package com.arzhiva.desktop.files

import com.arzhiva.core.files.AppStoragePaths
import com.arzhiva.domain.storage.DeviceFileCategory
import com.arzhiva.providers.local.JvmLocalFileSystemBridge
import com.arzhiva.providers.local.LocalFileEntry
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Desktop (Windows / Linux / macOS) local filesystem bridge exposing standard user folders,
 * OS drive letters (`C:\`, `D:\`), and mounted volumes (`/media`, `/mnt`, `/Volumes`).
 */
class DesktopLocalFileSystemBridge(
    storagePaths: AppStoragePaths
) : JvmLocalFileSystemBridge(storagePaths) {

    override suspend fun roots(customRootPath: String?, includeHidden: Boolean): List<LocalFileEntry> =
        withContext(Dispatchers.IO) {
            if (!customRootPath.isNullOrBlank()) {
                val custom = File(customRootPath)
                if (custom.isDirectory) {
                    return@withContext list(custom.absolutePath, includeHidden)
                }
            }
            val entries = linkedMapOf<String, LocalFileEntry>()
            val home = System.getProperty("user.home")?.takeIf { it.isNotBlank() }?.let(::File)
            if (home != null && home.isDirectory) {
                listOf("Downloads", "Documents", "Pictures", "Desktop", "Videos", "Music").forEach { name ->
                    val dir = File(home, name)
                    if (dir.isDirectory) {
                        entries[dir.absolutePath] = dir.toLocalEntry("")
                    }
                }
                entries.putIfAbsent(home.absolutePath, home.toLocalEntry("").copy(name = "Home (${home.name})"))
            }
            // Linux / macOS removable mounts
            listOf("/media", "/mnt", "/Volumes").forEach { mountBase ->
                val baseDir = File(mountBase)
                if (baseDir.isDirectory) {
                    baseDir.listFiles().orEmpty().filter { it.isDirectory }.forEach { vol ->
                        entries.putIfAbsent(vol.absolutePath, vol.toLocalEntry(""))
                    }
                }
            }
            File.listRoots().orEmpty().filter { it.exists() }.forEach { root ->
                entries.putIfAbsent(
                    root.absolutePath,
                    LocalFileEntry(
                        path = root.absolutePath,
                        parentPath = "",
                        name = root.absolutePath.ifBlank { "/" },
                        isDirectory = true,
                        sizeBytes = 0L,
                        modifiedAt = root.lastModified()
                    )
                )
            }
            entries.values.toList()
        }

    override fun categorySearchRoots(category: DeviceFileCategory): List<File> {
        val dirs = linkedSetOf<File>()
        dirs.addAll(super.categorySearchRoots(category))
        xdgUserDirs(category).forEach(dirs::add)
        dirs.addAll(mountedVolumeRoots())
        return dirs.toList()
    }

    override fun extraSearchRoots(category: DeviceFileCategory): List<File> =
        mountedVolumeRoots()

    private fun mountedVolumeRoots(): List<File> {
        val dirs = linkedSetOf<File>()
        val userName = System.getProperty("user.name")?.takeIf { it.isNotBlank() }
        val bases = buildList {
            add("/media")
            add("/mnt")
            add("/Volumes")
            add("/run/media")
            if (userName != null) {
                add("/media/$userName")
                add("/run/media/$userName")
            }
        }
        bases.forEach { mountBase ->
            val baseDir = File(mountBase)
            if (baseDir.isDirectory && baseDir.canRead()) {
                baseDir.listFiles().orEmpty()
                    .filter { vol ->
                        vol.isDirectory &&
                            vol.canRead() &&
                            !vol.name.startsWith(".") &&
                            runCatching { vol.canonicalPath }.getOrDefault(vol.absolutePath) != "/"
                    }
                    .forEach(dirs::add)
            }
        }
        // Secondary OS partitions on Windows (D:\, E:\, ...) outside main home partition "/" or C:\
        val homeCanonical = System.getProperty("user.home")?.let { runCatching { File(it).canonicalPath }.getOrNull() }
        File.listRoots().orEmpty().forEach { root ->
            val path = root.absolutePath
            val isUnixSystemRoot = path == "/"
            val homeOnThisRoot = homeCanonical != null &&
                path.length > 1 &&
                homeCanonical.startsWith(path, ignoreCase = true)
            if (!isUnixSystemRoot && !homeOnThisRoot && root.isDirectory && root.canRead()) {
                dirs.add(root)
            }
        }
        return dirs.toList()
    }

    private fun xdgUserDirs(category: DeviceFileCategory): List<File> {
        val home = System.getProperty("user.home")?.takeIf { it.isNotBlank() } ?: return emptyList()
        val xdgFile = File(home, ".config/user-dirs.dirs")
        if (!xdgFile.isFile || !xdgFile.canRead()) return emptyList()
        val wantedKeys = when (category) {
            DeviceFileCategory.PHOTOS -> listOf("XDG_PICTURES_DIR", "XDG_DOWNLOAD_DIR", "XDG_DESKTOP_DIR")
            DeviceFileCategory.VIDEOS -> listOf("XDG_VIDEOS_DIR", "XDG_DOWNLOAD_DIR", "XDG_DESKTOP_DIR")
            DeviceFileCategory.AUDIO -> listOf("XDG_MUSIC_DIR", "XDG_DOWNLOAD_DIR", "XDG_DESKTOP_DIR")
            else -> listOf("XDG_DOCUMENTS_DIR", "XDG_DOWNLOAD_DIR", "XDG_DESKTOP_DIR")
        }
        val mapped = mutableMapOf<String, File>()
        runCatching {
            xdgFile.forEachLine { raw ->
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith("#")) return@forEachLine
                val eq = line.indexOf('=')
                if (eq <= 0) return@forEachLine
                val key = line.substring(0, eq).trim()
                if (key !in wantedKeys) return@forEachLine
                val value = line.substring(eq + 1).trim().trim('"')
                    .replace("\$HOME", home)
                val dir = File(value)
                if (dir.isDirectory && dir.canRead()) {
                    mapped[key] = dir
                }
            }
        }
        return wantedKeys.mapNotNull(mapped::get)
    }
}
