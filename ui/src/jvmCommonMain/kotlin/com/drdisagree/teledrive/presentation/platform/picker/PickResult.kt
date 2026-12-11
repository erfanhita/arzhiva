package com.drdisagree.teledrive.presentation.platform.picker


sealed interface PickResult {

    data object Canceled : PickResult

    data object Unreadable : PickResult

    data class Picked(val path: String) : PickResult
}
