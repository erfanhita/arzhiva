package com.arzhiva.core.files

import kotlinx.coroutines.flow.StateFlow

interface PendingShare {

    val uris: StateFlow<List<String>>

    val text: StateFlow<String?>

    val pairingCode: StateFlow<String?>

    val mediaUrl: StateFlow<String?>

    fun offer(incoming: List<String>)

    fun clear()

    fun offerText(incoming: String?)

    fun clearText()

    fun offerPairingCode(incoming: String?)

    fun clearPairingCode()

    fun offerMediaUrl(incoming: String?)

    fun clearMediaUrl()
}
