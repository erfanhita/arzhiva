package com.drdisagree.teledrive.presentation.components.collection

internal object KeyboardHandoff {

    var armed = false

    fun take(): Boolean = armed.also { armed = false }
}
