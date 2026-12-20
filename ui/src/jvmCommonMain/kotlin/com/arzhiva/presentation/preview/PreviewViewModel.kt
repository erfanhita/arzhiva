package com.arzhiva.presentation.preview

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.arzhiva.core.common.AppResult
import com.arzhiva.core.files.DeleteConsentRequest
import com.arzhiva.core.media.LocalStreamServer
import com.arzhiva.core.media.MediaSourceFactory
import com.arzhiva.core.files.MimeTypes
import com.arzhiva.domain.model.BackupState
import com.arzhiva.domain.model.DriveFile
import java.io.File
import com.arzhiva.domain.model.FileCategory
import com.arzhiva.domain.model.FileQuerySpec
import com.arzhiva.domain.model.FileSortField
import com.arzhiva.domain.model.LinkMetadata
import com.arzhiva.domain.model.SortDirection
import com.arzhiva.domain.repository.FileRepository
import com.arzhiva.domain.repository.SettingsRepository
import com.arzhiva.domain.repository.StorageSourceRepository
import com.arzhiva.domain.repository.TransferRepository
import com.arzhiva.domain.repository.TrashRepository
import com.arzhiva.presentation.common.UiText
import com.arzhiva.presentation.common.toUiText
import com.arzhiva.presentation.navigation.Route
import com.arzhiva.resources.Res
import com.arzhiva.resources.message_download_queued
import com.arzhiva.resources.message_moved_to_trash
import com.arzhiva.resources.message_renamed
import com.arzhiva.resources.message_upload_queued
import com.arzhiva.resources.preview_added_favorites
import com.arzhiva.resources.preview_archived
import com.arzhiva.resources.preview_hidden
import com.arzhiva.resources.preview_local_copy_removed
import com.arzhiva.resources.preview_nothing_to_remove
import com.arzhiva.resources.preview_removed_favorites
import com.arzhiva.resources.preview_unarchived
import com.arzhiva.resources.preview_unhidden
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalCoroutinesApi::class)
class PreviewViewModel(
    savedStateHandle: SavedStateHandle,
    private val fileRepository: FileRepository,
    private val trashRepository: TrashRepository,
    private val transferRepository: TransferRepository,
    private val settingsRepository: SettingsRepository,
    private val contentResolver: PreviewContentResolver,
    private val mediaSourceFactory: MediaSourceFactory,
    private val localStreamServer: LocalStreamServer,
    private val storageSourceRepository: StorageSourceRepository
) : ViewModel() {

    private val route: Route.Preview = savedStateHandle.toRoute()

    private val _uiState = MutableStateFlow(PreviewUiState())
    val uiState: StateFlow<PreviewUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<UiText>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private val _infoTarget = MutableStateFlow<DriveFile?>(null)
    val infoTarget: StateFlow<DriveFile?> = _infoTarget.asStateFlow()

    private val contentCache = mutableMapOf<String, StateFlow<PreviewContent>>()
    private val retryNonces = MutableStateFlow<Map<String, Int>>(emptyMap())

    init {
        viewModelScope.launch {
            val target = fileRepository.getFile(route.fileId) ?: localFallback(route.localPath)
            if (target == null) {
                _uiState.update { it.copy(closed = true) }
                return@launch
            }
            if (route.localPath != null && fileRepository.getFile(route.fileId) == null) {
                _uiState.update {
                    it.copy(files = listOf(target), initialIndex = 0, ready = true)
                }
                return@launch
            }
            val prefs = settingsRepository.preferences.first()
            val categories = route.categories
                ?.split(CATEGORY_SEPARATOR)
                ?.mapNotNull { name -> runCatching { FileCategory.valueOf(name) }.getOrNull() }
                .orEmpty()
            val sortField = route.sortField
                ?.let { name -> runCatching { FileSortField.valueOf(name) }.getOrNull() }
            val spec = when {
                sortField != null -> FileQuerySpec(
                    folderId = route.folderId,
                    filterByFolder = route.filterByFolder,
                    categories = categories,
                    nameQuery = route.nameQuery,
                    favoritesOnly = route.favoritesOnly,
                    availableOfflineOnly = route.availableOfflineOnly,
                    hiddenOnly = route.hiddenOnly,
                    archivedOnly = route.archivedOnly,
                    showHidden = route.hiddenOnly || target.isHidden,
                    showArchived = route.archivedOnly || target.isArchived,
                    sortField = sortField,
                    sortDirection = if (route.sortDescending) {
                        SortDirection.DESCENDING
                    } else {
                        SortDirection.ASCENDING
                    }
                )

                route.mediaOnly -> FileQuerySpec(
                    categories = listOf(FileCategory.IMAGE, FileCategory.VIDEO),
                    showHidden = target.isHidden,
                    showArchived = target.isArchived,
                    sortField = prefs.sortField,
                    sortDirection = prefs.sortDirection
                )

                else -> FileQuerySpec(
                    folderId = target.folderId,
                    filterByFolder = true,
                    showHidden = target.isHidden,
                    showArchived = target.isArchived,
                    sortField = prefs.sortField,
                    sortDirection = prefs.sortDirection
                )
            }
            val siblings = fileRepository.observeFiles(spec).first()
            val files = if (siblings.any { it.id == target.id }) siblings else listOf(target)
            _uiState.update {
                it.copy(
                    files = files,
                    initialIndex = files.indexOfFirst { file -> file.id == target.id }
                        .coerceAtLeast(0),
                    ready = true
                )
            }
        }
    }

    private fun localFallback(localPath: String?): DriveFile? {
        val path = localPath ?: return null
        val file = File(path)
        if (!file.isFile) return null
        val mime = MimeTypes.fromFileName(file.name)
        val now = file.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis()
        val category = when {
            MimeTypes.isRawImage(mime, file.name) || MimeTypes.isImage(mime, file.name) -> FileCategory.IMAGE
            MimeTypes.isVideo(mime, file.name) -> FileCategory.VIDEO
            MimeTypes.isAudio(mime, file.name) -> FileCategory.AUDIO
            MimeTypes.isPdf(mime, file.name) || MimeTypes.isRichDocument(mime, file.name) || MimeTypes.isSpreadsheet(mime, file.name) -> FileCategory.DOCUMENT
            MimeTypes.isArchive(mime, file.name) -> FileCategory.ARCHIVE
            else -> FileCategory.fromMimeType(mime)
        }
        return DriveFile(
            id = "local:${file.absolutePath}",
            folderId = null,
            name = file.name,
            sizeBytes = file.length(),
            mimeType = mime,
            category = category,
            localPath = file.absolutePath,
            contentHash = null,
            chatId = null,
            messageId = null,
            remoteFileId = null,
            remoteUniqueId = null,
            backupState = BackupState.NONE,
            isHidden = false,
            isArchived = false,
            isFavorite = false,
            isAvailableOffline = true,
            isEncrypted = false,
            width = null,
            height = null,
            durationMs = null,
            trashedAt = null,
            createdAt = now,
            modifiedAt = now,
            addedAt = now
        )
    }

    val backgroundPlayback: StateFlow<Boolean> = settingsRepository.preferences
        .map { it.backgroundPlayback }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val preferredAudioLanguage: StateFlow<String> = settingsRepository.preferences
        .map { it.preferredAudioLanguage }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    val preferredSubtitleLanguage: StateFlow<String> = settingsRepository.preferences
        .map { it.preferredSubtitleLanguage }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    fun setPreferredAudioLanguage(language: String) {
        viewModelScope.launch {
            settingsRepository.update { it.copy(preferredAudioLanguage = language) }
        }
    }

    fun setPreferredSubtitleLanguage(language: String) {
        viewModelScope.launch {
            settingsRepository.update { it.copy(preferredSubtitleLanguage = language) }
        }
    }

    /**
     * Follows the row and transfer queue, so a started download shows progress and the viewer
     * switches when it lands.
     */
    fun contentFor(file: DriveFile): StateFlow<PreviewContent> =
        contentCache.getOrPut(file.id) {
            combine(
                fileRepository.observeFile(file.id),
                transferRepository.observeActiveForFile(file.id),
                retryNonces.map { it[file.id] ?: 0 }.distinctUntilChanged()
            ) { latest, transfer, nonce ->
                val incoming = transfer?.takeIf { it.type.isIncoming }
                Triple(latest ?: file, incoming, nonce)
            }
                .distinctUntilChanged()
                .flatMapLatest { (latest, incoming, _) ->
                    if (incoming != null) {
                        flowOf(
                            PreviewContent.DownloadProgress(
                                transferred = incoming.transferredBytes,
                                total = incoming.sizeBytes
                            )
                        )
                    } else {
                        contentResolver.resolve(latest)
                    }
                }
                .stateIn(
                    viewModelScope,
                    SharingStarted.Lazily,
                    PreviewContent.Loading
                )
        }

    fun retry(file: DriveFile) {
        viewModelScope.launch {
            fileRepository.reconcileLocalCopies(listOf(file.id))
            val latest = fileRepository.getFile(file.id) ?: file
            if (contentResolver.pruneIfDeletedRemotely(latest)) {
                transferRepository.cancelForFiles(listOf(latest.id))
                fileRepository.pruneDeletedRemoteEntry(latest.id)
                _messages.tryEmit(UiText.Plain("${latest.name} was deleted from Telegram and removed"))
                val remaining = _uiState.value.files.filterNot { it.id == latest.id }
                if (remaining.isEmpty()) {
                    _uiState.update { it.copy(closed = true) }
                } else {
                    _uiState.update { it.copy(files = remaining) }
                }
            } else {
                retryNonces.update { map -> map + (file.id to ((map[file.id] ?: 0) + 1)) }
            }
        }
    }

    suspend fun externalStreamUrl(file: DriveFile): String? {
        val source = mediaSourceFactory.sourceFor(file) ?: return null
        return localStreamServer.serve(file.name, file.mimeType, source)
    }

    fun observeFile(fileId: String): Flow<DriveFile?> = flow {
        fileRepository.reconcileLocalCopies(listOf(fileId))
        emitAll(fileRepository.observeFile(fileId))
    }

    fun download(file: DriveFile) {
        viewModelScope.launch {
            when (val result = transferRepository.enqueueDownload(file.id)) {
                is AppResult.Success -> _messages.tryEmit(UiText.Resource(Res.string.message_download_queued))
                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }

    fun upload(file: DriveFile) {
        viewModelScope.launch {
            when (val result = transferRepository.enqueueUpload(file.id)) {
                is AppResult.Success -> _messages.tryEmit(UiText.Resource(Res.string.message_upload_queued))
                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }

    private val _deleteConsentRequests =
        MutableSharedFlow<DeleteConsentRequest>(extraBufferCapacity = 1)
    val deleteConsentRequests = _deleteConsentRequests.asSharedFlow()
    private var pendingLocalCopyId: String? = null

    fun freeUpSpace(file: DriveFile) {
        removeLocalCopy(file.id)
    }

    fun retryLocalCopyRemoval() {
        pendingLocalCopyId?.let(::removeLocalCopy)
    }

    private suspend fun refreshFile(fileId: String) {
        val updated = fileRepository.getFiles(listOf(fileId)).firstOrNull() ?: return
        _uiState.update { state ->
            state.copy(files = state.files.map { if (it.id == fileId) updated else it })
        }
    }

    private fun removeLocalCopy(fileId: String) {
        viewModelScope.launch {
            when (val result = fileRepository.deleteLocalCopy(listOf(fileId))) {
                is AppResult.Success -> {
                    val consent = result.value.consentRequest
                    if (consent != null) {
                        pendingLocalCopyId = fileId
                        _deleteConsentRequests.tryEmit(consent)
                    } else {
                        pendingLocalCopyId = null
                        _messages.tryEmit(
                            if (result.value.deletedCount > 0) {
                                UiText.Resource(Res.string.preview_local_copy_removed)
                            } else {
                                UiText.Resource(Res.string.preview_nothing_to_remove)
                            }
                        )
                    }
                    refreshFile(fileId)
                }

                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }

    fun setFavorite(file: DriveFile, favorite: Boolean) {
        viewModelScope.launch {
            fileRepository.setFilesFavorite(listOf(file.id), favorite)
            refreshFile(file.id)
            _messages.tryEmit(
                if (favorite) UiText.Resource(Res.string.preview_added_favorites) else UiText.Resource(
                    Res.string.preview_removed_favorites
                )
            )
        }
    }

    fun setHidden(file: DriveFile, hidden: Boolean) {
        viewModelScope.launch {
            fileRepository.setFilesHidden(listOf(file.id), hidden)
            refreshFile(file.id)
            _messages.tryEmit(
                if (hidden) UiText.Resource(Res.string.preview_hidden) else UiText.Resource(
                    Res.string.preview_unhidden
                )
            )
        }
    }

    fun setArchived(file: DriveFile, archived: Boolean) {
        viewModelScope.launch {
            fileRepository.setFilesArchived(listOf(file.id), archived)
            refreshFile(file.id)
            _messages.tryEmit(
                if (archived) UiText.Resource(Res.string.preview_archived) else UiText.Resource(
                    Res.string.preview_unarchived
                )
            )
        }
    }

    fun rename(file: DriveFile, newName: String) {
        viewModelScope.launch {
            when (val result = fileRepository.renameFile(file.id, newName)) {
                is AppResult.Success -> {
                    refreshFile(file.id)
                    _messages.tryEmit(UiText.Resource(Res.string.message_renamed))
                }

                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }

    fun moveToTrash(file: DriveFile) {
        if (file.id.startsWith("local:") || !file.hasRemoteCopy) {
            deletePermanently(file)
            return
        }
        viewModelScope.launch {
            trashRepository.moveFilesToTrash(listOf(file.id))
            _messages.tryEmit(UiText.Resource(Res.string.message_moved_to_trash))
            val remaining = _uiState.value.files.filterNot { it.id == file.id }
            if (remaining.isEmpty()) {
                _uiState.update { it.copy(closed = true) }
            } else {
                _uiState.update { it.copy(files = remaining) }
            }
        }
    }

    fun deletePermanently(file: DriveFile) {
        viewModelScope.launch {
            if (file.id.startsWith("local:")) {
                val path = file.localPath ?: file.id.removePrefix("local:")
                withContext(NonCancellable) {
                    runCatching { storageSourceRepository.deleteEntry(LOCAL_SOURCE_ID, path) }
                }
                val removed = withContext(NonCancellable + Dispatchers.IO) {
                    val target = File(path)
                    !target.exists() || target.delete()
                }
                if (!removed) {
                    _messages.tryEmit(UiText.Plain("Could not delete ${file.name}"))
                    return@launch
                }
                _messages.tryEmit(UiText.Plain("Deleted ${file.name}"))
            } else {
                val hadRemoteCopy = file.hasRemoteCopy
                val localPath = file.localPath
                val result = withContext(NonCancellable) {
                    trashRepository.deleteFilesPermanently(listOf(file.id))
                }
                if (result is AppResult.Failure) {
                    _messages.tryEmit(result.error.toUiText())
                    return@launch
                }
                if (!hadRemoteCopy && !localPath.isNullOrBlank()) {
                    withContext(NonCancellable) {
                        runCatching { storageSourceRepository.deleteEntry(LOCAL_SOURCE_ID, localPath) }
                    }
                    withContext(NonCancellable + Dispatchers.IO) {
                        val localTarget = File(localPath)
                        if (localTarget.exists()) localTarget.delete()
                    }
                }
                _messages.tryEmit(
                    UiText.Plain(
                        if (hadRemoteCopy) {
                            "Deleted ${file.name} from app & Telegram"
                        } else {
                            "Deleted ${file.name}"
                        }
                    )
                )
            }
            val remaining = _uiState.value.files.filterNot { it.id == file.id }
            if (remaining.isEmpty()) {
                _uiState.update { it.copy(closed = true) }
            } else {
                _uiState.update { it.copy(files = remaining) }
            }
        }
    }

    companion object {
        private const val LOCAL_SOURCE_ID = "local:device"
    }

    val textScale: StateFlow<Float> = settingsRepository.preferences
        .map { it.textPreviewScale }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 1f)

    fun setTextScale(scale: Float) {
        viewModelScope.launch {
            settingsRepository.update { it.copy(textPreviewScale = scale) }
        }
    }

    private val linkCache = mutableMapOf<String, LinkMetadata?>()

    suspend fun linkPreview(url: String): LinkMetadata? =
        linkCache.getOrPut(url) { fileRepository.linkPreview(url) }

    fun showInfo(file: DriveFile) {
        viewModelScope.launch {
            _infoTarget.update { fileRepository.getFile(file.id) ?: file }
        }
    }

    fun dismissInfo() = _infoTarget.update { null }
}
