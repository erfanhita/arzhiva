package com.arzhiva.providers.local

import com.arzhiva.core.files.AppStoragePaths
import com.arzhiva.core.files.DeviceFileCategoryMatcher
import com.arzhiva.core.files.MimeTypes
import com.arzhiva.domain.storage.DeviceFileCategory
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Pure JVM NIO / [File] implementation of [LocalFileSystemBridge].
 */
open class JvmLocalFileSystemBridge(
    protected val storagePaths: AppStoragePaths
) : LocalFileSystemBridge {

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
                listOf("Desktop", "Documents", "Downloads", "Pictures", "Videos", "Music").forEach { name ->
                    val dir = File(home, name)
                    if (dir.isDirectory) {
                        entries[dir.absolutePath] = dir.toLocalEntry("")
                    }
                }
                entries.putIfAbsent(home.absolutePath, home.toLocalEntry("").copy(name = "Home (${home.name})"))
            }
            storagePaths.externalStorageRoot?.takeIf { it.isDirectory }?.let { ext ->
                entries.putIfAbsent(ext.absolutePath, ext.toLocalEntry("").copy(name = "Device Storage"))
            }
            File.listRoots().orEmpty().filter { it.exists() }.forEach { root ->
                val label = root.absolutePath.ifBlank { "/" }
                entries.putIfAbsent(
                    root.absolutePath,
                    LocalFileEntry(
                        path = root.absolutePath,
                        parentPath = "",
                        name = label,
                        isDirectory = true,
                        sizeBytes = 0L,
                        modifiedAt = root.lastModified()
                    )
                )
            }
            entries.values.toList()
        }

    override suspend fun list(path: String, includeHidden: Boolean): List<LocalFileEntry> = withContext(Dispatchers.IO) {
        val dir = File(path)
        if (!dir.exists() || !dir.isDirectory) {
            throw IOException("Directory does not exist: $path")
        }
        val children = dir.listFiles().orEmpty()
        children
            .filter { file ->
                includeHidden || (!file.name.startsWith(".") && !file.isHidden)
            }
            .sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase() }))
            .map { it.toLocalEntry(dir.absolutePath) }
    }

    override suspend fun scanByCategory(
        customRootPath: String?,
        category: DeviceFileCategory,
        includeHidden: Boolean,
        limit: Int
    ): List<LocalFileEntry> = withContext(Dispatchers.IO) {
        if (category == DeviceFileCategory.FOLDERS) {
            return@withContext roots(customRootPath, includeHidden)
        }
        val customDir = customRootPath?.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.isDirectory }
        if (customDir != null && !isDefaultUserHome(customDir)) {
            return@withContext scanWithSubtreeFairness(
                primaryRoots = priorityChildrenOf(customDir, category),
                fallbackRoots = listOf(customDir),
                category = category,
                includeHidden = includeHidden,
                limit = limit
            )
        }
        val homeDir = customDir ?: userHomeDir()
        val priorityRoots = categorySearchRoots(category)
        val homeSubdirs = homeDir?.let { dir ->
            dir.listFiles().orEmpty()
                .filter { child ->
                    child.isDirectory &&
                        (includeHidden || (!child.name.startsWith(".") && !child.isHidden)) &&
                        !DeviceFileCategoryMatcher.shouldSkipDirectoryName(child.name, includeHidden) &&
                        !DeviceFileCategoryMatcher.shouldSkipRelativeSubpath(child.absolutePath)
                }
        }.orEmpty()
        scanWithSubtreeFairness(
            primaryRoots = priorityRoots,
            fallbackRoots = listOfNotNull(homeDir) + homeSubdirs + extraSearchRoots(category),
            category = category,
            includeHidden = includeHidden,
            limit = limit,
            shallowRoot = homeDir
        )
    }

    protected open fun extraSearchRoots(category: DeviceFileCategory): List<File> = emptyList()

    private fun isDefaultUserHome(dir: File): Boolean {
        val home = userHomeDir() ?: return false
        val homeCanonical = runCatching { home.canonicalPath }.getOrDefault(home.absolutePath)
        val dirCanonical = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
        return homeCanonical == dirCanonical
    }

    private fun userHomeDir(): File? =
        System.getProperty("user.home")?.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.isDirectory }

    private fun priorityChildrenOf(root: File, category: DeviceFileCategory): List<File> {
        val names = preferredFolderOrder(category)
        val ordered = linkedSetOf<File>()
        names.forEach { name ->
            val sub = File(root, name)
            if (sub.isDirectory) ordered.add(sub)
        }
        return ordered.toList()
    }

    protected fun preferredFolderOrder(category: DeviceFileCategory): List<String> = when (category) {
        DeviceFileCategory.PHOTOS -> listOf("Pictures", "DCIM", "Downloads", "Desktop", "Documents")
        DeviceFileCategory.VIDEOS -> listOf("Videos", "Movies", "DCIM", "Downloads", "Desktop", "Pictures", "Documents")
        DeviceFileCategory.AUDIO -> listOf("Music", "Downloads", "Desktop", "Documents")
        else -> listOf("Downloads", "Documents", "Desktop", "Pictures", "Videos", "Music")
    }

    protected open fun categorySearchRoots(category: DeviceFileCategory): List<File> {
        val dirs = linkedSetOf<File>()
        val home = userHomeDir()
        if (home != null) {
            preferredFolderOrder(category).forEach { name ->
                val dir = File(home, name)
                if (dir.isDirectory) dirs.add(dir)
            }
        }
        storagePaths.externalStorageRoot?.takeIf { it.isDirectory }?.let(dirs::add)
        return dirs.toList()
    }

    /**
     * Scans priority user folders completely first, then scans remaining root subtrees with
     * an isolated per-subtree inspection budget so one large source/code tree never starves
     * documents or PDFs in neighboring folders.
     */
    private fun scanWithSubtreeFairness(
        primaryRoots: List<File>,
        fallbackRoots: List<File>,
        category: DeviceFileCategory,
        includeHidden: Boolean,
        limit: Int,
        shallowRoot: File? = null
    ): List<LocalFileEntry> {
        val visitedDirs = HashSet<String>()
        val seenFiles = HashSet<String>()
        val matched = ArrayList<LocalFileEntry>()
        var totalInspected = 0

        // Pass 1: priority folders (Downloads, Documents, Desktop, etc.)
        for (root in primaryRoots) {
            if (!root.isDirectory) continue
            totalInspected += bfsInto(
                startDir = root,
                visitedDirs = visitedDirs,
                seenFiles = seenFiles,
                matched = matched,
                category = category,
                includeHidden = includeHidden,
                maxMatches = limit * 2,
                maxDepth = DEFAULT_SCAN_DEPTH,
                maxVisited = PER_SUBTREE_MAX_VISITED
            )
            if (totalInspected >= DEFAULT_MAX_VISITED || matched.size >= limit * 2) break
        }

        // Pass 2: if a broad home directory was passed, collect direct files in it first, then sibling folders.
        if (shallowRoot != null && shallowRoot.isDirectory && matched.size < limit * 2) {
            val shallowCanonical = runCatching { shallowRoot.canonicalPath }.getOrDefault(shallowRoot.absolutePath)
            visitedDirs.add(shallowCanonical)
            shallowRoot.listFiles().orEmpty().forEach { child ->
                if (child.isFile && child.canRead()) {
                    val hidden = child.name.startsWith(".") || child.isHidden
                    if ((includeHidden || !hidden) && DeviceFileCategoryMatcher.matches(category, MimeTypes.fromFileName(child.name), child.name)) {
                        val canonical = runCatching { child.canonicalPath }.getOrDefault(child.absolutePath)
                        if (seenFiles.add(canonical)) {
                            matched.add(child.toLocalEntry(shallowRoot.absolutePath))
                        }
                    }
                }
            }
        }

        for (root in fallbackRoots) {
            if (totalInspected >= DEFAULT_MAX_VISITED || matched.size >= limit * 2) break
            if (!root.isDirectory) continue
            totalInspected += bfsInto(
                startDir = root,
                visitedDirs = visitedDirs,
                seenFiles = seenFiles,
                matched = matched,
                category = category,
                includeHidden = includeHidden,
                maxMatches = limit * 2,
                maxDepth = DEFAULT_SCAN_DEPTH,
                maxVisited = PER_SUBTREE_MAX_VISITED
            )
        }

        return matched
            .sortedByDescending { it.modifiedAt }
            .take(limit)
    }

    protected fun scanDirectoriesByCategory(
        roots: List<File>,
        category: DeviceFileCategory,
        includeHidden: Boolean,
        limit: Int,
        maxDepth: Int = DEFAULT_SCAN_DEPTH,
        maxVisitedEntries: Int = DEFAULT_MAX_VISITED
    ): List<LocalFileEntry> {
        val visitedDirs = HashSet<String>()
        val seenFiles = HashSet<String>()
        val matched = ArrayList<LocalFileEntry>()
        var inspected = 0

        for (root in roots) {
            if (!root.isDirectory || inspected >= maxVisitedEntries || matched.size >= limit * 2) continue
            val budget = minOf(PER_SUBTREE_MAX_VISITED, maxVisitedEntries - inspected)
            inspected += bfsInto(
                startDir = root,
                visitedDirs = visitedDirs,
                seenFiles = seenFiles,
                matched = matched,
                category = category,
                includeHidden = includeHidden,
                maxMatches = limit * 2,
                maxDepth = maxDepth,
                maxVisited = budget
            )
        }

        return matched
            .sortedByDescending { it.modifiedAt }
            .take(limit)
    }

    private fun bfsInto(
        startDir: File,
        visitedDirs: MutableSet<String>,
        seenFiles: MutableSet<String>,
        matched: MutableList<LocalFileEntry>,
        category: DeviceFileCategory,
        includeHidden: Boolean,
        maxMatches: Int,
        maxDepth: Int,
        maxVisited: Int
    ): Int {
        val startCanonical = runCatching { startDir.canonicalPath }.getOrDefault(startDir.absolutePath)
        if (!visitedDirs.add(startCanonical)) return 0

        val queue = ArrayDeque<Pair<File, Int>>()
        queue.addLast(startDir to 0)
        var inspected = 0

        while (queue.isNotEmpty() && inspected < maxVisited && matched.size < maxMatches) {
            val (dir, depth) = queue.removeFirst()
            // Inspect newest files first so recently captured photos/files are never starved by caps.
            val children = dir.listFiles().orEmpty()
                .sortedWith(compareBy<File>({ it.isDirectory }, { -it.lastModified() }))
            for (child in children) {
                inspected++
                if (inspected >= maxVisited) break

                val name = child.name
                val hidden = name.startsWith(".") || child.isHidden
                if (!includeHidden && hidden) continue

                if (child.isDirectory) {
                    if (depth >= maxDepth) continue
                    if (DeviceFileCategoryMatcher.shouldSkipDirectoryName(name, includeHidden)) continue
                    if (DeviceFileCategoryMatcher.shouldSkipRelativeSubpath(child.absolutePath)) continue
                    val canonical = runCatching { child.canonicalPath }.getOrDefault(child.absolutePath)
                    if (visitedDirs.add(canonical)) {
                        queue.addLast(child to (depth + 1))
                    }
                } else if (child.isFile && child.canRead()) {
                    val mime = MimeTypes.fromFileName(name)
                    if (DeviceFileCategoryMatcher.matches(category, mime, name)) {
                        val canonical = runCatching { child.canonicalPath }.getOrDefault(child.absolutePath)
                        if (seenFiles.add(canonical)) {
                            matched.add(child.toLocalEntry(dir.absolutePath))
                        }
                    }
                }
            }
        }
        return inspected
    }

    override suspend fun mkdir(parentPath: String, name: String): LocalFileEntry =
        withContext(Dispatchers.IO) {
            val base = resolveWritableDir(parentPath)
            val clean = sanitizeName(name)
            val target = File(base, clean)
            if (!target.exists() && !target.mkdirs()) {
                throw IOException("Unable to create folder: ${target.absolutePath}")
            }
            target.toLocalEntry(base.absolutePath)
        }

    override suspend fun rename(path: String, newName: String): LocalFileEntry =
        withContext(Dispatchers.IO) {
            val source = File(path)
            if (!source.exists()) throw IOException("Not found: $path")
            val parent = source.parentFile ?: throw IOException("Cannot rename root")
            val target = File(parent, sanitizeName(newName))
            Files.move(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            target.toLocalEntry(parent.absolutePath)
        }

    override suspend fun delete(path: String): Boolean = withContext(Dispatchers.IO) {
        val target = File(path)
        if (!target.exists()) return@withContext false
        if (target.isDirectory) target.deleteRecursively() else target.delete()
    }

    override suspend fun move(sourcePath: String, targetParentPath: String): LocalFileEntry =
        withContext(Dispatchers.IO) {
            val source = File(sourcePath)
            if (!source.exists()) throw IOException("Not found: $sourcePath")
            val targetDir = resolveWritableDir(targetParentPath)
            val sourceCanonical = runCatching { source.canonicalPath }.getOrDefault(source.absolutePath)
            val dirCanonical = runCatching { targetDir.canonicalPath }.getOrDefault(targetDir.absolutePath)
            if (source.parentFile?.let { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) } == dirCanonical) {
                return@withContext source.toLocalEntry(targetDir.absolutePath)
            }
            if (source.isDirectory && (dirCanonical == sourceCanonical || dirCanonical.startsWith("$sourceCanonical${File.separator}"))) {
                throw IOException("Cannot move a folder into itself")
            }
            val target = resolveUniqueDestination(targetDir, source.name)
            val movedDirectly = runCatching {
                Files.move(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }.isSuccess
            if (!movedDirectly) {
                copyRecursivelyInternal(source, target)
                if (!source.deleteRecursively()) {
                    throw IOException("Copied to destination, but could not remove original: ${source.name}")
                }
            }
            target.toLocalEntry(targetDir.absolutePath)
        }

    override suspend fun copy(sourcePath: String, targetParentPath: String): LocalFileEntry =
        withContext(Dispatchers.IO) {
            val source = File(sourcePath)
            if (!source.exists()) throw IOException("Not found: $sourcePath")
            val targetDir = resolveWritableDir(targetParentPath)
            val sourceCanonical = runCatching { source.canonicalPath }.getOrDefault(source.absolutePath)
            val dirCanonical = runCatching { targetDir.canonicalPath }.getOrDefault(targetDir.absolutePath)
            if (source.isDirectory && (dirCanonical == sourceCanonical || dirCanonical.startsWith("$sourceCanonical${File.separator}"))) {
                throw IOException("Cannot copy a folder into itself")
            }
            val target = resolveUniqueDestination(targetDir, source.name)
            copyRecursivelyInternal(source, target)
            target.toLocalEntry(targetDir.absolutePath)
        }

    override suspend fun freeAndTotalBytes(path: String?): Pair<Long, Long>? =
        withContext(Dispatchers.IO) {
            val candidates = listOfNotNull(
                path?.takeIf { it.isNotBlank() && !it.startsWith("content://") }?.let(::File),
                storagePaths.externalStorageRoot,
                storagePaths.filesDir,
                System.getProperty("user.home")?.takeIf { it.isNotBlank() }?.let(::File)
            )
            for (raw in candidates) {
                var dir: File? = raw
                while (dir != null && !dir.exists()) {
                    dir = dir.parentFile
                }
                if (dir != null && dir.totalSpace > 0L) {
                    return@withContext dir.usableSpace.coerceAtLeast(0L) to dir.totalSpace
                }
            }
            null
        }

    private fun resolveUniqueDestination(targetDir: File, originalName: String): File {
        var candidate = File(targetDir, originalName)
        if (!candidate.exists()) return candidate
        val dotIdx = originalName.lastIndexOf('.')
        val hasExt = dotIdx > 0 && dotIdx < originalName.length - 1
        val stem = if (hasExt) originalName.substring(0, dotIdx) else originalName
        val ext = if (hasExt) originalName.substring(dotIdx) else ""
        var index = 1
        while (candidate.exists()) {
            candidate = File(targetDir, "$stem ($index)$ext")
            index++
        }
        return candidate
    }

    private fun copyRecursivelyInternal(source: File, target: File) {
        if (source.isDirectory) {
            if (!target.exists() && !target.mkdirs()) {
                throw IOException("Could not create folder: ${target.absolutePath}")
            }
            source.listFiles().orEmpty().forEach { child ->
                copyRecursivelyInternal(child, File(target, child.name))
            }
        } else {
            target.parentFile?.let { parent ->
                if (!parent.exists() && !parent.mkdirs()) {
                    throw IOException("Could not create parent folder: ${parent.absolutePath}")
                }
            }
            source.inputStream().use { input ->
                target.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            target.setLastModified(System.currentTimeMillis())
        }
    }

    override suspend fun openRead(path: String, offset: Long): InputStream =
        withContext(Dispatchers.IO) {
            val file = File(path)
            if (!file.isFile) throw IOException("File not found: $path")
            FileInputStream(file).apply {
                if (offset > 0L) {
                    var remaining = offset
                    while (remaining > 0L) {
                        val skipped = skip(remaining)
                        if (skipped <= 0L) break
                        remaining -= skipped
                    }
                }
            }
        }

    override suspend fun write(
        parentPath: String,
        name: String,
        input: InputStream,
        onProgress: (Long) -> Unit
    ): LocalFileEntry = withContext(Dispatchers.IO) {
        val dir = resolveWritableDir(parentPath)
        val clean = sanitizeName(name)
        val target = uniqueFile(dir, clean)
        val tmp = File(dir, ".${target.name}.arzhiva.tmp")
        var total = 0L
        try {
            tmp.outputStream().buffered(BUFFER_SIZE).use { out ->
                val buf = ByteArray(BUFFER_SIZE)
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    out.write(buf, 0, n)
                    total += n
                    onProgress(total)
                }
            }
            if (!tmp.renameTo(target)) {
                Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
            target.toLocalEntry(dir.absolutePath)
        } catch (t: Throwable) {
            tmp.delete()
            throw t
        }
    }

    override suspend fun exists(path: String): Boolean = withContext(Dispatchers.IO) {
        File(path).exists()
    }

    private fun resolveWritableDir(parentPath: String): File {
        val dir = if (parentPath.isBlank()) {
            storagePaths.externalStorageRoot
                ?: System.getProperty("user.home")?.let(::File)
                ?: storagePaths.filesDir
        } else {
            File(parentPath)
        }
        if (!dir.exists()) dir.mkdirs()
        if (!dir.isDirectory) throw IOException("Not a directory: ${dir.absolutePath}")
        return dir
    }

    private fun uniqueFile(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val dot = name.lastIndexOf('.')
        val stem = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var counter = 1
        while (candidate.exists()) {
            candidate = File(dir, "$stem ($counter)$ext")
            counter++
        }
        return candidate
    }

    private fun sanitizeName(raw: String): String =
        raw.trim().replace('/', '_').replace('\\', '_').ifBlank { "untitled" }

    protected fun File.toLocalEntry(parentPath: String): LocalFileEntry = LocalFileEntry(
        path = absolutePath,
        parentPath = parentPath,
        name = name.ifBlank { absolutePath },
        isDirectory = isDirectory,
        sizeBytes = if (isFile) length() else 0L,
        modifiedAt = lastModified()
    )

    private companion object {
        const val BUFFER_SIZE = 256 * 1024
        const val DEFAULT_SCAN_DEPTH = 14
        const val PER_SUBTREE_MAX_VISITED = 35_000
        const val DEFAULT_MAX_VISITED = 160_000
    }
}
