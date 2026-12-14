package com.arzhiva.presentation.settings

import com.arzhiva.core.update.AppRelease
import com.arzhiva.core.update.UpdateSource

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class UpToDate(val latestVersion: String, val source: UpdateSource) : UpdateState
    data class Available(val release: AppRelease) : UpdateState
    data class Failed(val reason: String) : UpdateState
}
