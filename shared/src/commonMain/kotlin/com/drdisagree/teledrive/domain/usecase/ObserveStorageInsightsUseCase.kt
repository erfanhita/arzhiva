package com.drdisagree.teledrive.domain.usecase

import com.drdisagree.teledrive.domain.insights.StorageInsights
import com.drdisagree.teledrive.domain.insights.StorageInsightsAnalyzer
import com.drdisagree.teledrive.domain.repository.FileRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Computes live storage analytics for the currently active drive. */
class ObserveStorageInsightsUseCase(
    private val fileRepository: FileRepository
) {
    operator fun invoke(): Flow<StorageInsights> =
        fileRepository.observeActiveFilesForInsights()
            .map(StorageInsightsAnalyzer::analyze)
}
