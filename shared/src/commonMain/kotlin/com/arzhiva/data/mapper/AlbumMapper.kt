package com.arzhiva.data.mapper

import com.arzhiva.data.local.entity.AlbumSummary
import com.arzhiva.domain.model.MediaAlbum

fun AlbumSummary.toDomain(): MediaAlbum = MediaAlbum(
    folderId = folderId,
    name = name,
    itemCount = itemCount,
    coverFileId = coverFileId,
    latestAt = latestAt
)
