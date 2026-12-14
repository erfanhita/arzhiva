package com.arzhiva.data.mapper

import com.arzhiva.data.local.entity.TransferEntity
import com.arzhiva.domain.model.TransferTask

fun TransferEntity.toDomain(): TransferTask = TransferTask(
    id = id,
    type = type,
    fileId = fileId,
    displayName = displayName,
    sizeBytes = sizeBytes,
    transferredBytes = transferredBytes,
    state = state,
    priority = priority,
    errorMessage = errorMessage,
    speedBytesPerSecond = speedBytesPerSecond,
    stage = stage,
    deleteAfterUpload = deleteAfterUpload,
    createdAt = createdAt,
    updatedAt = updatedAt,
    completedAt = completedAt
)
