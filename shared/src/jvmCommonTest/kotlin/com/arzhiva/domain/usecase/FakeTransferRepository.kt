package com.arzhiva.domain.usecase

import com.arzhiva.core.common.AppResult
import com.arzhiva.domain.repository.TransferRepository
import com.arzhiva.testing.unused

internal class FakeTransferRepository : TransferRepository by unused() {
    val downloads = mutableListOf<String>()

    override suspend fun enqueueDownload(fileId: String, priority: Int): AppResult<String> {
        downloads += fileId
        return AppResult.Success(fileId)
    }
}
