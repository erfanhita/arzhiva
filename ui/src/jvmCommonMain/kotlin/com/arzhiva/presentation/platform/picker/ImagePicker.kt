package com.arzhiva.presentation.platform.picker

import androidx.compose.runtime.staticCompositionLocalOf

fun interface ImagePicker {

    fun pick(onPicked: (PickResult) -> Unit)
}

val LocalImagePicker = staticCompositionLocalOf<ImagePicker> {
    error("ImagePicker is not provided")
}
