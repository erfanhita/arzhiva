package com.arzhiva.domain.repository

import androidx.paging.PagingData
import com.arzhiva.core.common.AppResult
import com.arzhiva.core.files.LocalCleanup
import com.arzhiva.core.media.MediaPart
import com.arzhiva.domain.model.DriveFile
import com.arzhiva.domain.model.DriveFolder
import com.arzhiva.domain.model.DriveMetrics
import com.arzhiva.domain.model.FileQuerySpec
import com.arzhiva.domain.model.FileSortField
import com.arzhiva.domain.model.GalleryDay
import com.arzhiva.domain.model.GalleryEntry
import com.arzhiva.domain.model.LinkMetadata
import com.arzhiva.domain.model.MediaAlbum
import com.arzhiva.domain.model.PendingPublishSummary
import com.arzhiva.domain.model.SortDirection
import com.arzhiva.domain.model.StorageSlice
import kotlinx.coroutines.flow.Flow

interface FileRepository {

    fun pagedFiles(spec: FileQuerySpec): Flow<PagingData<DriveFile>>

    fun pagedGallery(spec: FileQuerySpec): Flow<PagingData<GalleryEntry>>

    fun galleryDays(spec: FileQuerySpec): Flow<List<GalleryDay>>

    fun observeFiles(spec: FileQuerySpec): Flow<List<DriveFile>>

    suspend fun fileIdsInTree(folderId: String): List<String>

    /** Ids of every file matching [spec], including pages not loaded yet. */
    suspend fun fileIds(spec: FileQuerySpec): List<String>

    fun observeFile(id: String): Flow<DriveFile?>

    suspend fun getFile(id: String): DriveFile?

    suspend fun getFiles(ids: List<String>): List<DriveFile>

    fun observeRecent(limit: Int): Flow<List<DriveFile>>

    fun observeAlbums(showHidden: Boolean, showArchived: Boolean): Flow<List<MediaAlbum>>

    fun observeFolders(
        parentId: String?,
        showHidden: Boolean,
        showArchived: Boolean,
        sortField: FileSortField = FileSortField.NAME,
        sortDirection: SortDirection = SortDirection.ASCENDING
    ): Flow<List<DriveFolder>>

    fun searchFolders(
        nameQuery: String,
        showHidden: Boolean = false,
        showArchived: Boolean = false
    ): Flow<List<DriveFolder>>

    fun observeStorageByCategory(): Flow<List<StorageSlice>>

    fun observeDriveMetrics(): Flow<DriveMetrics>

    fun observeActiveFilesForInsights(): Flow<List<DriveFile>>

    fun observePendingPublishSummary(): Flow<PendingPublishSummary>

    /**
     * Returns empty list for single-part files, the full ordered part list when every part is
     * remotely available, or null when a split file is missing remote part ids.
     */
    suspend fun getMediaParts(fileId: String): List<MediaPart>?

    fun observeFolder(id: String): Flow<DriveFolder?>

    suspend fun getFolder(id: String): DriveFolder?

    fun observeFavoriteFolders(): Flow<List<DriveFolder>>

    fun observeAvailableOfflineFolders(): Flow<List<DriveFolder>>

    /** Files available offline, directly or through a folder, with no copy on this device. */
    fun observeAvailableOfflineMissingIds(): Flow<List<String>>

    fun observeArchivedFolders(): Flow<List<DriveFolder>>

    fun observeHiddenFolders(): Flow<List<DriveFolder>>

    suspend fun createFolder(parentId: String?, name: String): AppResult<DriveFolder>

    suspend fun folderNamesIn(parentId: String?, targetChatId: Long? = null): List<String>

    suspend fun fileIdsNamed(
        folderId: String?,
        name: String,
        targetChatId: Long? = null
    ): List<String>

    suspend fun renameFile(id: String, newName: String): AppResult<Unit>

    suspend fun renameFolder(id: String, newName: String): AppResult<Unit>

    suspend fun moveFiles(ids: List<String>, targetFolderId: String?): AppResult<Unit>

    /**
     * Backed-up files are copied server side without uploading again; returns how many copies were
     * made.
     */
    suspend fun copyFiles(ids: List<String>, targetFolderId: String?): AppResult<Int>

    suspend fun moveFolder(id: String, targetParentId: String?): AppResult<Unit>

    suspend fun setFilesFavorite(ids: List<String>, favorite: Boolean)

    suspend fun setFilesAvailableOffline(ids: List<String>, available: Boolean)

    suspend fun setFilesHidden(ids: List<String>, hidden: Boolean)

    suspend fun setFilesArchived(ids: List<String>, archived: Boolean)

    suspend fun setFolderFavorite(id: String, favorite: Boolean)

    suspend fun setFolderHidden(id: String, hidden: Boolean)

    suspend fun setFolderArchived(id: String, archived: Boolean)

    suspend fun setFolderAvailableOffline(id: String, available: Boolean)

    suspend fun importLocalFile(
        localPath: String,
        folderId: String?,
        displayName: String? = null,
        targetChatId: Long? = null
    ): AppResult<DriveFile>

    fun observeFilesByIds(ids: List<String>): Flow<List<DriveFile>>

    suspend fun filesByIds(ids: List<String>): List<DriveFile>

    /** So a copy deleted outside the app stops looking downloaded. */
    suspend fun reconcileLocalCopies(ids: List<String>)

    /** Clears broken localPath pointers in the active drive so stale files purge on refresh. */
    suspend fun reconcileActiveLocalCopies() = Unit

    /** Removes a file (or detaches its remote mapping if a local file still exists) after confirming it was deleted on Telegram. */
    suspend fun pruneDeletedRemoteEntry(fileId: String) = Unit

    /**
     * Editing replaces the stored copy and its message, so the upload path keeps owning encryption
     * and manifests.
     */
    suspend fun saveNote(
        fileId: String?,
        folderId: String?,
        title: String,
        body: String
    ): AppResult<String>

    suspend fun readNote(fileId: String): AppResult<String>

    suspend fun linkPreview(url: String): LinkMetadata?

    suspend fun findDuplicate(localPath: String, targetChatId: Long? = null): DriveFile?

    suspend fun sweepImportOrphans()

    suspend fun resolveImportFolder(
        relativePath: String,
        parentId: String?,
        targetChatId: Long? = null
    ): String?

    suspend fun reviveTrashedCopy(
        localPath: String,
        targetChatId: Long? = null,
        folderId: suspend () -> String?
    ): DriveFile?

    /** Removes only the local copy; remote copy must be verified first. */
    suspend fun deleteLocalCopy(ids: List<String>): AppResult<LocalCleanup>

    fun observeReclaimableBytes(): Flow<Long>

    suspend fun freeUpSpace(): AppResult<LocalCleanup>

    fun needsLocalCopyConsent(): Boolean
}
