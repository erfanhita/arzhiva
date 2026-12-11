package com.drdisagree.teledrive.presentation.media

import com.drdisagree.teledrive.core.media.ThumbnailModel
import com.drdisagree.teledrive.core.media.ThumbnailStore

import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import okio.Buffer
import okio.FileSystem

class ThumbnailFetcher(
    private val model: ThumbnailModel,
    private val thumbnailStore: ThumbnailStore
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val bytes = thumbnailStore.thumbnailBytes(model.fileId) ?: return null
        return SourceFetchResult(
            source = ImageSource(
                source = Buffer().write(bytes),
                fileSystem = FileSystem.SYSTEM
            ),
            mimeType = "image/jpeg",
            dataSource = DataSource.DISK
        )
    }
}
