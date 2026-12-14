package com.drdisagree.teledrive.domain.usecase

import com.drdisagree.teledrive.domain.insights.StorageInsights
import com.drdisagree.teledrive.domain.insights.StorageInsightsAnalyzer
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.StorageSourceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** Computes live storage analytics for the active drive plus cross-source SHA-256 mirrors. */
class ObserveStorageInsightsUseCase(
    private val fileRepository: FileRepository,
    private val storageSourceRepository: StorageSourceRepository? = null
) {
    operator fun invoke(): Flow<StorageInsights> {
        val baseFlow = fileRepository.observeActiveFilesForInsights()
            .map(StorageInsightsAnalyzer::analyze)
        val mirrorsFlow = storageSourceRepository?.observeCrossSourceMirrors() ?: flowOf(emptyList())
        return combine(baseFlow, mirrorsFlow) { base, mirrors ->
            base.copy(
                crossSourceMirrors = mirrors,
                reclaimableLocalMirrorBytes = mirrors.sumOf { it.reclaimableLocalBytes }
            )
        }
    }
}
