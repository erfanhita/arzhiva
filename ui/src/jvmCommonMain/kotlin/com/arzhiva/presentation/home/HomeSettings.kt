package com.arzhiva.presentation.home

import com.arzhiva.domain.model.DriveChannel
import com.arzhiva.domain.model.UserPreferences

internal data class HomeSettings(
    val prefs: UserPreferences,
    val syncing: Boolean,
    val activeDrive: DriveChannel?,
    val charging: Boolean
)
